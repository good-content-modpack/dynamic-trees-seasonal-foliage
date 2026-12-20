package com.bettercontent.seasonaltrees.network;

import com.bettercontent.seasonaltrees.scheduler.SeasonClock;
import com.bettercontent.seasonaltrees.catalogue.SeasonalCatalogue;
import com.bettercontent.seasonaltrees.catalogue.SpeciesProfile;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.List;
import java.util.ArrayList;
import java.util.function.Supplier;
import java.util.Map;

/** Small authoritative calendar sync; callers publish at login, dimension change and visual transitions. */
public final class SeasonalNetwork {
    private static final String PROTOCOL = "5";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("better_seasonal_trees", "calendar"), () -> PROTOCOL,
            PROTOCOL::equals, PROTOCOL::equals);

    private SeasonalNetwork() {}

    public static void register() {
        CHANNEL.registerMessage(0, CalendarPacket.class, CalendarPacket::encode,
                CalendarPacket::decode, CalendarPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(1, VisualProfilesPacket.class, VisualProfilesPacket::encode,
                VisualProfilesPacket::decode, VisualProfilesPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        MinecraftForge.EVENT_BUS.addListener(SeasonalNetwork::onDatapackSync);
    }

    public static void sendCalendar(ServerPlayer player, SeasonClock.Reading reading) {
        sendVisualProfiles(player);
        sendDayUpdate(player, reading);
    }

    /** Profiles are sent on login, dimension changes and datapack sync, not every morning. */
    public static void sendDayUpdate(ServerPlayer player, SeasonClock.Reading reading) {
        boolean enabled = reading != null;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new CalendarPacket(player.serverLevel().dimension().location(),
                        enabled, enabled ? reading.phase() : 0,
                        enabled ? reading.cycleTick() : 0,
                        enabled ? reading.cycleDuration() : 1));
    }

    private static void onDatapackSync(OnDatapackSyncEvent event) {
        for (ServerPlayer player : event.getPlayers()) sendVisualProfiles(player);
    }

    private static void sendVisualProfiles(ServerPlayer player) {
        ProfileSnapshot snapshot = publishedProfiles();
        List<VisualProfile> profiles = snapshot.profiles().values().stream()
                .filter(profile -> profile.habit() != SpeciesProfile.Habit.UNCHANGED)
                .sorted(java.util.Comparator.comparing(SpeciesProfile::speciesId)).map(profile -> {
            return new VisualProfile(profile.speciesId(), profile.leafOutStart(), profile.leafOutDuration(),
                    profile.shedStart(), profile.shedEnd(), profile.bloomStart(), profile.bloomEnd(),
                    profile.autumnColor(), profile.bloomVisual(), profile.habit());
        }).toList();
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new VisualProfilesPacket(snapshot.revision(), profiles));
    }

    private static ProfileSnapshot publishedProfiles() {
        for (int attempt = 0; attempt < 8; attempt++) {
            long before = SeasonalCatalogue.revision();
            Map<ResourceLocation, SpeciesProfile> profiles = SeasonalCatalogue.all();
            long after = SeasonalCatalogue.revision();
            if (before == after) return new ProfileSnapshot(after, profiles);
        }
        throw new IllegalStateException("Seasonal catalogue changed repeatedly during visual profile sync");
    }

    private record ProfileSnapshot(long revision, Map<ResourceLocation, SpeciesProfile> profiles) {}

    public record CalendarPacket(ResourceLocation dimension, boolean enabled,
                                 double phase, int cycleTick, int cycleDuration) {
        static void encode(CalendarPacket packet, FriendlyByteBuf buffer) {
            buffer.writeResourceLocation(packet.dimension);
            buffer.writeBoolean(packet.enabled);
            buffer.writeDouble(packet.phase);
            buffer.writeVarInt(packet.cycleTick);
            buffer.writeVarInt(packet.cycleDuration);
        }

        static CalendarPacket decode(FriendlyByteBuf buffer) {
            return new CalendarPacket(buffer.readResourceLocation(), buffer.readBoolean(), buffer.readDouble(),
                    buffer.readVarInt(), buffer.readVarInt());
        }

        static void handle(CalendarPacket packet, Supplier<NetworkEvent.Context> context) {
            context.get().enqueueWork(() ->
                    com.bettercontent.seasonaltrees.client.ClientCalendar.acceptCalendar(packet));
            context.get().setPacketHandled(true);
        }
    }

    public record VisualProfile(ResourceLocation speciesId, double leafOutStart, double leafOutDuration,
                                double shedStart, double shedEnd, double bloomStart, double bloomEnd,
                                int autumnColor, String bloomVisual, SpeciesProfile.Habit habit) {
        private static void encode(VisualProfile profile, FriendlyByteBuf buffer) {
            buffer.writeResourceLocation(profile.speciesId());
            buffer.writeDouble(profile.leafOutStart());
            buffer.writeDouble(profile.leafOutDuration());
            buffer.writeDouble(profile.shedStart());
            buffer.writeDouble(profile.shedEnd());
            buffer.writeDouble(profile.bloomStart());
            buffer.writeDouble(profile.bloomEnd());
            buffer.writeInt(profile.autumnColor());
            buffer.writeUtf(profile.bloomVisual(), 64);
            buffer.writeEnum(profile.habit());
        }

        private static VisualProfile decode(FriendlyByteBuf buffer) {
            return new VisualProfile(buffer.readResourceLocation(), buffer.readDouble(), buffer.readDouble(),
                    buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble(),
                    buffer.readInt(), buffer.readUtf(64), buffer.readEnum(SpeciesProfile.Habit.class));
        }
    }

    public record VisualProfilesPacket(long revision, List<VisualProfile> profiles) {
        // The RU catalogue has 68 profiles. Bound the same snapshot on both sides of login.
        private static final int MAX_PROFILES = 128;

        static void encode(VisualProfilesPacket packet, FriendlyByteBuf buffer) {
            if (packet.revision() < 0 || packet.profiles().size() > MAX_PROFILES)
                throw new IllegalArgumentException("Invalid seasonal visual profile payload");
            buffer.writeVarLong(packet.revision());
            buffer.writeVarInt(packet.profiles().size());
            for (VisualProfile profile : packet.profiles()) VisualProfile.encode(profile, buffer);
        }

        static VisualProfilesPacket decode(FriendlyByteBuf buffer) {
            long revision = buffer.readVarLong();
            int count = buffer.readVarInt();
            if (revision < 0 || count < 0 || count > MAX_PROFILES)
                throw new IllegalArgumentException("Invalid seasonal visual profile payload");
            List<VisualProfile> profiles = new ArrayList<>(count);
            for (int index = 0; index < count; index++) profiles.add(VisualProfile.decode(buffer));
            return new VisualProfilesPacket(revision, List.copyOf(profiles));
        }

        static void handle(VisualProfilesPacket packet, Supplier<NetworkEvent.Context> context) {
            context.get().enqueueWork(() ->
                    com.bettercontent.seasonaltrees.client.ClientCalendar.acceptProfiles(packet));
            context.get().setPacketHandled(true);
        }
    }

}
