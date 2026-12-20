package com.bettercontent.seasonaltrees.mixin;

import com.bettercontent.seasonaltrees.runtime.ArchwoodPods;
import com.ferreusveritas.dynamictrees.systems.pod.Pod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gate new fruit only. Native age, harvest and drops are deliberately untouched. */
@Mixin(value = Pod.class, remap = false)
public abstract class PodFormationMixin {
    @Inject(method = {"place", "placeDuringWorldGen"}, at = @At("HEAD"), cancellable = true, require = 2)
    private void seasonalTrees$checkFormation(LevelAccessor world, BlockPos pos, Float season,
                                              Direction facing, int radius, CallbackInfo ci) {
        if (!ArchwoodPods.allows(((Pod)(Object)this).getRegistryName(), world)) ci.cancel();
    }
}
