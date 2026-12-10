package com.boran.signbuilder.client.render;

import com.boran.signbuilder.block.StorefrontSignBlock;
import com.boran.signbuilder.block.StorefrontSignBlock.Kind;
import com.boran.signbuilder.block.entity.StorefrontDesign;
import com.boran.signbuilder.block.entity.StorefrontSignEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import net.minecraft.client.gui.Font;
import com.boran.signbuilder.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;

import static com.boran.signbuilder.client.render.SignDisplayGeometry.box;
import static com.boran.signbuilder.client.render.SignDisplayGeometry.vertex;

public final class StorefrontSignRenderer implements BlockEntityRenderer<StorefrontSignEntity> {
    private static final int METAL = 0x353B40;
    private static final int BOLT = 0x7D868D;
    private static final float BODY = StorefrontSignBlock.THICKNESS / 2;
    private static final java.util.Map<Kind, float[][]> OUTLINES = new java.util.EnumMap<>(Kind.class);
    static {
        for (Kind kind : Kind.values()) OUTLINES.put(kind, outline(kind));
    }
    private final Font font;

    public StorefrontSignRenderer(BlockEntityRendererProvider.Context context) { font = context.getFont(); }

    public static final float FACE_INSET = 0.888F;

    public record LogoPlacement(float halfWidth, float halfHeight, float y, boolean fill) {}

    public record Layout(float titleY, float subtitleY, LogoPlacement logo) {
        public static Layout forDesign(Kind kind, StorefrontDesign design) {
            float half = kind.halfHeight;
            boolean hasText = !design.title().isBlank() || !design.subtitle().isBlank();
            float title = design.subtitle().isBlank() ? 0 : half * 0.23F;
            float subtitle = design.title().isBlank() ? 0 : -half * 0.23F;
            LogoPlacement logo = null;
            if (!design.logo().isEmpty()) {
                if (hasText) {
                    title = -half * 0.31F;
                    subtitle = design.title().isBlank() ? -half * 0.31F : -half * 0.55F;
                }
                if (design.logo().imported() && !hasText) {
                    logo = new LogoPlacement(kind.halfWidth * FACE_INSET, half * FACE_INSET, 0, true);
                } else {
                    float aspect = design.logo().width() / (float) design.logo().height();
                    float y = hasText ? half * 0.33F : 0;
                    float h = Math.min(half, kind.halfWidth / aspect) * (hasText ? 0.43F : 0.63F);
                    while (h > 0.005F && (y + h > half * FACE_INSET
                            || h * aspect > FACE_INSET * Math.min(kind.halfWidthAt((y + h) / (half * FACE_INSET)),
                                    kind.halfWidthAt((y - h) / (half * FACE_INSET))))) h *= 0.90F;
                    logo = new LogoPlacement(h * aspect, h, y, false);
                }
            }
            return new Layout(title, subtitle, logo);
        }
    }

    public record LogoUv(float left, float right, float top, float bottom) {}

    public static LogoUv logoUv(StorefrontDesign.Logo logo, LogoPlacement area) {
        float aspect = logo.width() / (float) logo.height();
        float face = area.halfWidth / area.halfHeight;
        float scaleX = Math.min(1, face / aspect);
        float scaleY = Math.min(1, aspect / face);
        int size = logo.size();
        float centerX = ((size - logo.width()) / 2 + logo.width() / 2F) / size;
        float centerY = ((size - logo.height()) / 2 + logo.height() / 2F) / size;
        float radiusX = (logo.width() - 1) * scaleX / (2 * size);
        float radiusY = (logo.height() - 1) * scaleY / (2 * size);
        return new LogoUv(centerX - radiusX, centerX + radiusX, centerY - radiusY, centerY + radiusY);
    }

    @FunctionalInterface
    private interface LogoVertex {
        void add(float x, float y, float u, float v);
    }

    private static void logoGeometry(Kind kind, StorefrontDesign.Logo logo, LogoPlacement area, LogoVertex vertices) {
        LogoUv uv = logoUv(logo, area);
        if (!area.fill) {
            vertices.add(-area.halfWidth, area.y - area.halfHeight, uv.left, uv.bottom);
            vertices.add(area.halfWidth, area.y - area.halfHeight, uv.right, uv.bottom);
            vertices.add(area.halfWidth, area.y + area.halfHeight, uv.right, uv.top);
            vertices.add(-area.halfWidth, area.y + area.halfHeight, uv.left, uv.top);
            return;
        }
        float[][] outline = OUTLINES.get(kind);
        float uCenter = (uv.left + uv.right) / 2;
        float vCenter = (uv.top + uv.bottom) / 2;
        float uHalf = (uv.right - uv.left) / 2;
        float vHalf = (uv.bottom - uv.top) / 2;
        // Clip with the same polygon used by the face so edge pixels never get cut by a second raster mask.
        for (int i = 0; i < outline.length; i++) {
            float[] a = outline[i], b = outline[(i + 1) % outline.length];
            vertices.add(a[0] * area.halfWidth, a[1] * area.halfHeight, uCenter + a[0] * uHalf, vCenter - a[1] * vHalf);
            vertices.add(b[0] * area.halfWidth, b[1] * area.halfHeight, uCenter + b[0] * uHalf, vCenter - b[1] * vHalf);
            vertices.add(0, 0, uCenter, vCenter);
            vertices.add(0, 0, uCenter, vCenter);
        }
    }

    public static void renderLogoPreview(GuiGraphics graphics, Kind kind, StorefrontDesign.Logo logo, LogoPlacement area,
                                         float centerX, float centerY, float scale) {
        var texture = StorefrontLogoTextures.get(logo);
        graphics.flush();
        var out = graphics.bufferSource().getBuffer(RenderType.text(texture));
        var matrix = graphics.pose().last().pose();
        logoGeometry(kind, logo, area, (x, y, u, v) ->
                out.vertex(matrix, centerX + x * scale, centerY - y * scale, 0)
                        .color(0xFFFFFFFF).uv(u, v).uv2(0xF000F0).endVertex());
        graphics.flush();
    }

    public static float textWidth(Kind kind, float y, boolean title) {
        float margin = title ? 0.045F : 0.032F;
        return 1.55F * Math.min(kind.halfWidthAt((y + margin) / kind.halfHeight),
                kind.halfWidthAt((y - margin) / kind.halfHeight));
    }

    @Override
    public void render(StorefrontSignEntity sign, float tick, PoseStack pose, MultiBufferSource source, int light, int overlay) {
        var state = sign.getBlockState();
        Kind kind = state.getValue(StorefrontSignBlock.KIND);
        boolean hanging = state.getValue(StorefrontSignBlock.HANGING);
        var facing = state.getValue(StorefrontSignBlock.FACING);
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Vector3f.YP.rotationDegrees(270 - facing.toYRot()));
        pose.translate(-0.5, 0, -0.5);

        float center = StorefrontSignBlock.centerX(hanging);
        var paint = source.getBuffer(SignDisplayGeometry.PAINT);
        mount(pose.last(), paint, kind, center, hanging, light, overlay);
        pose.translate(center, StorefrontSignBlock.CENTER_Y, 0.5F);
        float[][] outline = OUTLINES.get(kind);
        edge(pose.last(), paint, outline, kind, light, overlay);
        face(pose, source, outline, kind, sign.design(false), light, overlay);
        pose.mulPose(Vector3f.YP.rotationDegrees(180));
        face(pose, source, outline, kind, sign.design(true), light, overlay);
        pose.popPose();
    }

    private void mount(PoseStack.Pose pose, VertexConsumer paint, Kind kind, float center, boolean hanging, int light, int overlay) {
        if (!hanging) box(pose, paint, 0, 0.26F, 0.414F, 0.035F, 0.66F, 0.586F, METAL, light, overlay);
        for (int side = -1; side <= 1; side += 2) {
            if (hanging) {
                float x = center + side * 0.16F;
                box(pose, paint, x - 0.041F, 0.974F, 0.444F, x + 0.041F, 1, 0.556F, METAL, light, overlay);
                float tip = kind.mountHeight(0.16F);
                box(pose, paint, x - 0.018F, tip - 0.016F, 0.481F, x + 0.018F, 0.975F, 0.519F, METAL, light, overlay);
            } else {
                float y = StorefrontSignBlock.CENTER_Y + side * 0.14F;
                box(pose, paint, 0.03F, y - 0.025F, 0.47F, center - kind.halfWidthAt(side * 0.14F / kind.halfHeight) + 0.075F, y + 0.025F, 0.53F, METAL, light, overlay);
                box(pose, paint, 0.035F, y - 0.009F, 0.432F, 0.042F, y + 0.009F, 0.453F, BOLT, light, overlay);
                box(pose, paint, 0.035F, y - 0.009F, 0.547F, 0.042F, y + 0.009F, 0.568F, BOLT, light, overlay);
            }
        }
    }

    private static void edge(PoseStack.Pose pose, VertexConsumer out, float[][] shape, Kind kind, int light, int overlay) {
        for (int i = 0; i < shape.length; i++) {
            float[] a = shape[i];
            float[] b = shape[(i + 1) % shape.length];
            float dx = (b[0] - a[0]) * kind.halfWidth;
            float dy = (b[1] - a[1]) * kind.halfHeight;
            float length = (float) Math.hypot(dx, dy);
            if (length < 0.0001F) continue;
            float nx = dy / length, ny = -dx / length;
            point(pose, out, kind, a, 1, -BODY, METAL, light, overlay, nx, ny, 0);
            point(pose, out, kind, b, 1, -BODY, METAL, light, overlay, nx, ny, 0);
            point(pose, out, kind, b, 1, BODY, METAL, light, overlay, nx, ny, 0);
            point(pose, out, kind, a, 1, BODY, METAL, light, overlay, nx, ny, 0);
        }
    }

    private void face(PoseStack pose, MultiBufferSource source, float[][] shape, Kind kind, StorefrontDesign design,
                      int light, int overlay) {
        var paint = source.getBuffer(SignDisplayGeometry.PAINT);
        disc(pose.last(), paint, shape, kind, 1, BODY, design.frame(), light, overlay);
        disc(pose.last(), paint, shape, kind, 0.922F, BODY + 0.001F, METAL, light, overlay);
        disc(pose.last(), paint, shape, kind, FACE_INSET, BODY + 0.002F, design.background(), light, overlay);

        Layout layout = Layout.forDesign(kind, design);
        if (layout.logo() != null) {
            VertexConsumer logo = source.getBuffer(RenderType.entityCutoutNoCull(StorefrontLogoTextures.get(design.logo())));
            var matrix = pose.last();
            logoGeometry(kind, design.logo(), layout.logo(), (x, y, u, v) -> vertex(matrix, logo, x, y,
                    BODY + 0.003F, u, v, 0xFFFFFF, light, overlay, 0, 0, 1));
        }

        text(pose, source, design.title(), layout.titleY(), textWidth(kind, layout.titleY(), true), 0.012F, design.textColor(), light);
        text(pose, source, design.subtitle(), layout.subtitleY(), textWidth(kind, layout.subtitleY(), false), 0.0085F, design.textColor(), light);
    }

    private void text(PoseStack pose, MultiBufferSource source, String text, float y, float width, float maxScale,
                      int color, int light) {
        if (text.isBlank()) return;
        Component label = Component.literal(text);
        int pixels = font.width(label);
        float scale = Math.min(maxScale, width / Math.max(1, pixels));
        pose.pushPose();
        pose.translate(0, y, BODY + 0.004F);
        pose.scale(scale, -scale, scale);
        font.drawInBatch(label.getVisualOrderText(), -pixels / 2F, -4.5F, 0xFF000000 | color, false,
                pose.last().pose(), source, false, 0, light);
        pose.popPose();
    }

    private static void disc(PoseStack.Pose pose, VertexConsumer out, float[][] shape, Kind kind, float scale, float z,
                             int color, int light, int overlay) {
        for (int i = 0; i < shape.length; i++) {
            point(pose, out, kind, shape[i], scale, z, color, light, overlay, 0, 0, 1);
            point(pose, out, kind, shape[(i + 1) % shape.length], scale, z, color, light, overlay, 0, 0, 1);
            vertex(pose, out, 0, 0, z, 0, 0, color, light, overlay, 0, 0, 1);
            vertex(pose, out, 0, 0, z, 0, 0, color, light, overlay, 0, 0, 1);
        }
    }

    private static void point(PoseStack.Pose pose, VertexConsumer out, Kind kind, float[] p, float scale, float z,
                              int color, int light, int overlay, float nx, float ny, float nz) {
        vertex(pose, out, p[0] * kind.halfWidth * scale, p[1] * kind.halfHeight * scale, z,
                0, 0, color, light, overlay, nx, ny, nz);
    }

    private static float[][] outline(Kind kind) {
        int samples = kind == Kind.SQUARE || kind == Kind.RECTANGLE ? 2 : 33;
        float[][] points = new float[samples * 2][2];
        for (int i = 0; i < samples; i++) {
            float y = -1F + 2F * i / (samples - 1);
            float x = kind.halfWidthAt(y) / kind.halfWidth;
            points[i][0] = x;
            points[i][1] = y;
            points[points.length - 1 - i][0] = -x;
            points[points.length - 1 - i][1] = y;
        }
        return points;
    }
}
