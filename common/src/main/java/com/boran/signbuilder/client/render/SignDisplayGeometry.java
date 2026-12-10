package com.boran.signbuilder.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;

final class SignDisplayGeometry {
    static final RenderType PAINT = RenderType.entityCutoutNoCull(
            new ResourceLocation("signbuilder", "textures/block/display_white.png"));
    static final RenderType BOARD_PAINT = RenderType.text(
            new ResourceLocation("signbuilder", "textures/block/display_white.png"));

    private SignDisplayGeometry() {}

    static void boardQuad(PoseStack.Pose pose, VertexConsumer out, int x, int y, int width, int height, int rgb, int layer) {
        float z = layer * 0.1F;
        int color = 0xFF000000 | rgb;
        out.vertex(pose.pose(), x, y, z).color(color).uv(0, 0).uv2(LightTexture.FULL_BRIGHT).endVertex();
        out.vertex(pose.pose(), x, y + height, z).color(color).uv(0, 1).uv2(LightTexture.FULL_BRIGHT).endVertex();
        out.vertex(pose.pose(), x + width, y + height, z).color(color).uv(1, 1).uv2(LightTexture.FULL_BRIGHT).endVertex();
        out.vertex(pose.pose(), x + width, y, z).color(color).uv(1, 0).uv2(LightTexture.FULL_BRIGHT).endVertex();
    }

    static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float u, float v,
                       int color, int light, int overlay, float nx, float ny, float nz) {
        out.vertex(pose.pose(), x, y, z).color(0xFF000000 | color).uv(u, v)
                .overlayCoords(overlay).uv2(light).normal(pose.normal(), nx, ny, nz).endVertex();
    }

    static void horizontal(PoseStack.Pose pose, VertexConsumer out, float x1, float z1, float x2, float z2, float y,
                           int color, int light, int overlay) {
        vertex(pose, out, x1, y, z1, 0, 0, color, light, overlay, 0, 1, 0);
        vertex(pose, out, x1, y, z2, 0, 1, color, light, overlay, 0, 1, 0);
        vertex(pose, out, x2, y, z2, 1, 1, color, light, overlay, 0, 1, 0);
        vertex(pose, out, x2, y, z1, 1, 0, color, light, overlay, 0, 1, 0);
    }

    static void box(PoseStack.Pose pose, VertexConsumer out, float x1, float y1, float z1, float x2, float y2,
                    float z2, int color, int light, int overlay) {
        for (int side = -1; side <= 1; side += 2) {
            float z = side < 0 ? z1 : z2;
            vertex(pose, out, x1, y1, z, 0, 0, color, light, overlay, 0, 0, side);
            vertex(pose, out, x2, y1, z, 0, 0, color, light, overlay, 0, 0, side);
            vertex(pose, out, x2, y2, z, 0, 0, color, light, overlay, 0, 0, side);
            vertex(pose, out, x1, y2, z, 0, 0, color, light, overlay, 0, 0, side);
            float x = side < 0 ? x1 : x2;
            vertex(pose, out, x, y1, z1, 0, 0, color, light, overlay, side, 0, 0);
            vertex(pose, out, x, y1, z2, 0, 0, color, light, overlay, side, 0, 0);
            vertex(pose, out, x, y2, z2, 0, 0, color, light, overlay, side, 0, 0);
            vertex(pose, out, x, y2, z1, 0, 0, color, light, overlay, side, 0, 0);
            float y = side < 0 ? y1 : y2;
            vertex(pose, out, x1, y, z1, 0, 0, color, light, overlay, 0, side, 0);
            vertex(pose, out, x1, y, z2, 0, 0, color, light, overlay, 0, side, 0);
            vertex(pose, out, x2, y, z2, 0, 0, color, light, overlay, 0, side, 0);
            vertex(pose, out, x2, y, z1, 0, 0, color, light, overlay, 0, side, 0);
        }
    }
}
