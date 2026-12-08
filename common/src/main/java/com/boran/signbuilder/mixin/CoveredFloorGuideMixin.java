package com.boran.signbuilder.mixin;

import com.boran.signbuilder.block.entity.CoveredFloorGuides;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
abstract class CoveredFloorGuideMixin {
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("RETURN"))
    private void signbuilder$uncoverFloorGuide(BlockPos pos, BlockState state, int flags, int recursion,
                                              CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValue() && (Object) this instanceof ServerLevel level) {
            CoveredFloorGuides.supportChanged(level, pos, level.getBlockState(pos));
        }
    }
}
