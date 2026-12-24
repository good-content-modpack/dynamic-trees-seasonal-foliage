package com.goodcontent.seasonalfoliage.mixin.client;

import com.goodcontent.seasonalfoliage.client.DhSeasonalLeaves;
import com.seibel.distanthorizons.core.dataObjects.fullData.FullDataPointIdMap;
import com.seibel.distanthorizons.core.wrapperInterfaces.IWrapperFactory;
import com.seibel.distanthorizons.core.wrapperInterfaces.block.IBlockStateWrapper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Substitute only during render conversion, never when recording or downsampling full data. */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.dataObjects.transformers.FullDataToRenderDataTransformer", remap = false)
abstract class DhSeasonalLeavesMixin {
    // The multi-loader jar's top-level BlockStateWrapper references Fabric classes.
    // Use the same loader-specific air wrapper as the active DH transformer.
    @Shadow @Final private static IWrapperFactory WRAPPER_FACTORY;

    @Redirect(method = {"setRenderColumnView", "applyTopBlockData", "getBlockAtY", "isReplacedWithWater"},
            at = @At(value = "INVOKE", target = "Lcom/seibel/distanthorizons/core/dataObjects/fullData/FullDataPointIdMap;"
                    + "getBlockStateWrapper(I)Lcom/seibel/distanthorizons/core/wrapperInterfaces/block/IBlockStateWrapper;"),
            require = 0, expect = 6)
    private static IBlockStateWrapper seasonalTrees$renderLeaves(FullDataPointIdMap map, int id) {
        IBlockStateWrapper original = map.getBlockStateWrapper(id);
        return DhSeasonalLeaves.hide(original.getWrappedMcObject()) ? WRAPPER_FACTORY.getAirBlockStateWrapper() : original;
    }
}
