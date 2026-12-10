package com.boran.signbuilder.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import com.boran.signbuilder.block.ArchPanelBlock;
import com.boran.signbuilder.block.entity.ArchPanelEntity;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ScenicBlockCracks {
    private ScenicBlockCracks() {}

    public static void draw(BlockState state, BlockAndTintGetter level, BlockPos pos, PoseStack pose, VertexConsumer out) {
        if (state.getBlock() instanceof ArchPanelBlock) {
            if (level.getBlockEntity(pos) instanceof ArchPanelEntity panel) {
                ArchitecturalSignRenderer.drawArchCracks(panel, pose, out);
            }
            return;
        }
        draw(state.getShape(level, pos), pose.last(), out);
    }

    private static void draw(VoxelShape shape, PoseStack.Pose pose, VertexConsumer out) {
        // Use the vanilla breaking-stage decal consumer on the dynamically rendered outline.
        shape.forAllBoxes((x1, y1, z1, x2, y2, z2) -> {
            float pad = 0.008F;
            float l = (float) x1 - pad, r = (float) x2 + pad;
            float b = (float) y1 - pad, t = (float) y2 + pad;
            float n = (float) z1 - pad, s = (float) z2 + pad;
            face(pose, out, Direction.NORTH, r,b,n, l,b,n, l,t,n, r,t,n);
            face(pose, out, Direction.SOUTH, l,b,s, r,b,s, r,t,s, l,t,s);
            face(pose, out, Direction.WEST, l,b,n, l,b,s, l,t,s, l,t,n);
            face(pose, out, Direction.EAST, r,b,s, r,b,n, r,t,n, r,t,s);
            face(pose, out, Direction.DOWN, l,b,n, r,b,n, r,b,s, l,b,s);
            face(pose, out, Direction.UP, l,t,s, r,t,s, r,t,n, l,t,n);
        });
    }

    private static void face(PoseStack.Pose pose, VertexConsumer out, Direction normal, float... xyz) {
        for (int i = 0; i < xyz.length; i += 3) {
            SignDisplayGeometry.vertex(pose, out, xyz[i], xyz[i + 1], xyz[i + 2], 0, 0,
                    0xFFFFFF, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    normal.getStepX(), normal.getStepY(), normal.getStepZ());
        }
    }
}
