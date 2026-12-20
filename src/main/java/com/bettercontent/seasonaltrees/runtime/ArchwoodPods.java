package com.bettercontent.seasonaltrees.runtime;

import com.bettercontent.seasonaltrees.scheduler.ArchwoodCalendar;
import com.bettercontent.seasonaltrees.scheduler.SeasonClock;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.concurrent.ConcurrentHashMap;

@Mod.EventBusSubscriber(modid = "better_seasonal_trees")
public final class ArchwoodPods {
    // WorldGenRegion workers must not query Serene Seasons' saved state off-thread.
    private static final ConcurrentHashMap<ServerLevel, SeasonClock.Reading> CLOCKS = new ConcurrentHashMap<>();

    private static void publish(ServerLevel level) {
        var reading = SeasonClock.read(level);
        if (reading == null) CLOCKS.remove(level);
        else CLOCKS.put(level, reading);
    }

    @SubscribeEvent public static void load(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) publish(level);
    }

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.START && event.level instanceof ServerLevel level) publish(level);
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) CLOCKS.remove(level);
    }

    public static boolean allows(ResourceLocation id, LevelAccessor world) {
        if (id == null || !id.getNamespace().equals("dtarsnouveau") || !(world instanceof ServerLevelAccessor server)) return true;
        var reading = CLOCKS.get(server.getLevel());
        return reading == null || ArchwoodCalendar.canForm(id.getPath(), reading.phase());
    }
}
