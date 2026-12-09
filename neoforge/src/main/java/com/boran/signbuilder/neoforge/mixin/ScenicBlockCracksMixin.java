package com.boran.signbuilder.neoforge.mixin;

import com.boran.signbuilder.block.ArchPanelBlock;
import com.boran.signbuilder.block.FacilityDirectoryBlock;
import com.boran.signbuilder.block.SignpostArmBlock;
import com.boran.signbuilder.client.render.ScenicBlockCracks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LevelRenderer.class)
abstract class ScenicBlockCracksMixin {
    @Redirect(method = "renderBlockDestroyAnimation", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/block/BlockRenderDispatcher;renderBreakingTexture(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/BlockAndTintGetter;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/neoforged/neoforge/client/model/data/ModelData;)V"))
    private void signbuilder$renderScenicCracks(BlockRenderDispatcher dispatcher, BlockState state, BlockPos pos,
            BlockAndTintGetter level, PoseStack pose, VertexConsumer out, ModelData modelData) {
        if (state.getBlock() instanceof SignpostArmBlock || state.getBlock() instanceof ArchPanelBlock
                || state.getBlock() instanceof FacilityDirectoryBlock) {
            ScenicBlockCracks.draw(state.getShape(level, pos), pose.last(), out);
        } else {
            dispatcher.renderBreakingTexture(state, pos, level, pose, out, modelData);
        }
    }
}
