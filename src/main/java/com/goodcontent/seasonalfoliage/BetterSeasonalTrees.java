package com.goodcontent.seasonalfoliage;

import com.goodcontent.seasonalfoliage.catalogue.SeasonalCatalogue;
import com.goodcontent.seasonalfoliage.runtime.SeasonalRuntime;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.fml.common.Mod;

@Mod(BetterSeasonalTrees.MOD_ID)
public final class BetterSeasonalTrees {
    public static final String MOD_ID = "seasonal_foliage";
    public BetterSeasonalTrees() {
        MinecraftForge.EVENT_BUS.addListener(this::reloadListeners);
        com.goodcontent.seasonalfoliage.network.SeasonalNetwork.register();
        SeasonalRuntime.register();
    }
    private void reloadListeners(AddReloadListenerEvent event) {
        event.addListener(SeasonalCatalogue.INSTANCE);
    }
}
