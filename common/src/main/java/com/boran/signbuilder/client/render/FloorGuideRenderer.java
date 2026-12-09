package com.boran.signbuilder.client.render;

import com.boran.signbuilder.block.entity.FloorGuideEntity;
import com.boran.signbuilder.block.entity.FloorGuideEntity.Link;
import com.boran.signbuilder.block.entity.SignpostArmEntity.Arrow;
import com.boran.signbuilder.client.SignpostSymbols;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

import java.util.List;

import static com.boran.signbuilder.client.render.SignDisplayGeometry.horizontal;
import static com.boran.signbuilder.client.render.SignDisplayGeometry.vertex;

public final class FloorGuideRenderer implements BlockEntityRenderer<FloorGuideEntity> {
    private static final float HALF = 0.121F;
    private static final float SURFACE = 0.009F;
    private final Font font;

    public FloorGuideRenderer(BlockEntityRendererProvider.Context context) { this(context.getFont()); }
    public FloorGuideRenderer(Font font) { this.font = font; }

    private record Point(float x, float z) {}

    @Override
    public void render(FloorGuideEntity guide, float tick, PoseStack stack, MultiBufferSource source, int light, int overlay) {
        if (!guide.hasLoadedDesign() && guide.getLevel() instanceof net.minecraft.client.multiplayer.ClientLevel level
                && CoveredFloorGuideRenderer.lookup(level, guide.getBlockPos()) != null) return;
        renderAt(guide, stack, source, light, overlay);
    }

    void renderAt(FloorGuideEntity guide, PoseStack stack, MultiBufferSource source, int light, int overlay) {
        renderLayout(guide, null, guide.laneCount(), stack, source, light, overlay);
    }

    public void renderPreview(FloorGuideEntity guide, FloorGuideEntity.Lane[] drafts, int count,
                              PoseStack stack, MultiBufferSource source) {
        renderLayout(guide, drafts, count, stack, source, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT,
                net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
    }

    private void renderLayout(FloorGuideEntity guide, FloorGuideEntity.Lane[] drafts, int count, PoseStack stack,
                              MultiBufferSource source, int light, int overlay) {
        var support = guide.surface();
        Direction uphill = support.uphill();
        Direction.Axis axis = guide.axis();
        if (guide.isSurfaceMounted() && support.lowEdge() == 0) return;
        for (int index = 0; index < count; index++) {
            var lane = drafts == null ? guide.lane(index) : drafts[index];
            List<Link> links = drafts == null ? guide.links(index) : guide.links(index, drafts, count);
            float offset = (index - (count - 1) / 2F) * FloorGuideEntity.LANE_SPACING;
            Point anchor = new Point(0.5F + (axis == Direction.Axis.Z ? offset : 0),
                    0.5F + (axis == Direction.Axis.X ? offset : 0));
            boolean vertical = links.stream().anyMatch(link -> link.side().getAxis() == Direction.Axis.Z);
            boolean horizontal = links.stream().anyMatch(link -> link.side().getAxis() == Direction.Axis.X);
            boolean bend = vertical && horizontal && links.size() == 2;
            if (bend) {
                float x = 0.5F, z = 0.5F;
                for (Link link : links) {
                    if (link.side().getAxis() == Direction.Axis.Z) x = link.cross();
                    else z = link.cross();
                }
                anchor = new Point(x, z);
            }
            float surface = SURFACE + index * 0.0002F;
            var paint = source.getBuffer(SignDisplayGeometry.PAINT);
            var pose = stack.last();
            for (Link link : links) {
                Point edge = edge(link);
                float height = surface + support.edge(link.side()) * 0.5F;
                if (link.stepDown() > 0) {
                    riser(pose, paint, edge, link.side(), height, height - link.stepDown() * 0.5F, lane.lineColor(), light, overlay);
                }
                Point inset = bend ? anchor : new Point(edge.x - link.side().getStepX() * 0.19F, edge.z - link.side().getStepZ() * 0.19F);
                Point elbow = bend ? anchor : new Point(anchor.x + link.side().getStepX() * 0.12F, anchor.z + link.side().getStepZ() * 0.12F);
                ribbon(pose, paint, edge, inset, height, lane.lineColor(), light, overlay);
                ribbon(pose, paint, inset, elbow, height, lane.lineColor(), light, overlay);
                ribbon(pose, paint, elbow, anchor, height, lane.lineColor(), light, overlay);
                if (!bend && Math.abs(edge.x - anchor.x) > 0.001F && Math.abs(edge.z - anchor.z) > 0.001F) {
                    fillJoint(pose, paint, inset, height, lane.lineColor(), light, overlay);
                    fillJoint(pose, paint, elbow, height, lane.lineColor(), light, overlay);
                }
            }
            if (uphill == null) {
                horizontal(pose, paint, anchor.x - HALF, anchor.z - HALF, anchor.x + HALF, anchor.z + HALF,
                        surface + support.lowEdge() * 0.5F, lane.lineColor(), light, overlay);
            } else if (links.size() == 2) {
                riser(pose, paint, anchor, uphill.getOpposite(), surface + 1, surface + 0.5F, lane.lineColor(), light, overlay);
            }

            Component label = SignpostSymbols.label(lane.text(), lane.mark(), Arrow.NONE, false, false);
            if (font.width(label) > 0) {
                Direction.Axis labelAxis = horizontal && !vertical ? Direction.Axis.X : vertical && !horizontal ? Direction.Axis.Z : axis;
                Direction facing = lane.direction().getClockWise();
                if (count == 1 && lane.direction().getAxis() != labelAxis) facing = lane.direction();
                float maxWidth = bend ? 0.23F : count == 1 || lane.direction().getAxis() == axis ? 0.58F : 0.23F;
                Point labelPosition = anchor;
                float labelHeight = surface + support.lowEdge() * 0.5F;
                if (uphill != null) {
                    Direction tread = links.getFirst().side();
                    if (links.size() == 2) tread = uphill;
                    if (count == 1) facing = lane.direction().getAxis() == tread.getAxis()
                            ? lane.direction().getClockWise() : lane.direction();
                    labelPosition = new Point(anchor.x + tread.getStepX() * 0.24F, anchor.z + tread.getStepZ() * 0.24F);
                    labelHeight = surface + support.edge(tread) * 0.5F;
                    maxWidth = 0.23F;
                }
                text(stack, source, labelPosition, facing, labelHeight, label, lane.textColor(), maxWidth, light);
            }
            for (Link link : links) {
                Direction side = link.side();
                if ((lane.arrows() & FloorGuideEntity.bit(side)) == 0) continue;
                Point end = edge(link);
                Point arrow = new Point(end.x - side.getStepX() * 0.115F, end.z - side.getStepZ() * 0.115F);
                float height = surface + support.edge(side) * 0.5F;
                text(stack, source, arrow, side, height, SignpostSymbols.icon(Arrow.STRAIGHT, false), lane.textColor(), 0.115F, light);
            }
        }
    }

    private static void riser(PoseStack.Pose pose, VertexConsumer paint, Point edge, Direction out,
                              float top, float bottom, int color, int light, int overlay) {
        float nx = out.getStepX(), nz = out.getStepZ();
        float x = edge.x + nx * 0.003F, z = edge.z + nz * 0.003F;
        float dx = -nz * HALF, dz = nx * HALF;
        vertex(pose, paint, x - dx, top, z - dz, 0, 0, color, light, overlay, nx, 0, nz);
        vertex(pose, paint, x + dx, top, z + dz, 1, 0, color, light, overlay, nx, 0, nz);
        vertex(pose, paint, x + dx, bottom, z + dz, 1, 1, color, light, overlay, nx, 0, nz);
        vertex(pose, paint, x - dx, bottom, z - dz, 0, 1, color, light, overlay, nx, 0, nz);
    }

    private static Point edge(Link link) {
        float cross = link.cross(), trim = link.trim();
        return switch (link.side()) {
            case NORTH -> new Point(cross, trim);
            case SOUTH -> new Point(cross, 1 - trim);
            case EAST -> new Point(1 - trim, cross);
            default -> new Point(trim, cross);
        };
    }

    private static void ribbon(PoseStack.Pose pose, VertexConsumer paint, Point from, Point to, float y, int color, int light, int overlay) {
        float dx = to.x - from.x, dz = to.z - from.z;
        float length = (float) Math.hypot(dx, dz);
        if (length < 0.0001F) return;
        float x = -dz * HALF / length, z = dx * HALF / length;
        vertex(pose, paint, from.x + x, y, from.z + z, 0, 0, color, light, overlay, 0, 1, 0);
        vertex(pose, paint, from.x - x, y, from.z - z, 0, 1, color, light, overlay, 0, 1, 0);
        vertex(pose, paint, to.x - x, y, to.z - z, 1, 1, color, light, overlay, 0, 1, 0);
        vertex(pose, paint, to.x + x, y, to.z + z, 1, 0, color, light, overlay, 0, 1, 0);
    }

    private static void fillJoint(PoseStack.Pose pose, VertexConsumer paint, Point point, float y, int color, int light, int overlay) {
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4, b = (i + 1) * Math.PI / 4;
            vertex(pose, paint, point.x, y, point.z, 0, 0, color, light, overlay, 0, 1, 0);
            vertex(pose, paint, point.x + HALF * (float) Math.cos(a), y, point.z + HALF * (float) Math.sin(a),
                    0, 0, color, light, overlay, 0, 1, 0);
            vertex(pose, paint, point.x + HALF * (float) Math.cos(b), y, point.z + HALF * (float) Math.sin(b),
                    0, 0, color, light, overlay, 0, 1, 0);
            vertex(pose, paint, point.x, y, point.z, 0, 0, color, light, overlay, 0, 1, 0);
        }
    }

    private void text(PoseStack stack, MultiBufferSource source, Point position, Direction direction, float height,
                      Component label, int color, float maxWidth, int light) {
        int width = font.width(label);
        if (width == 0) return;
        stack.pushPose();
        stack.translate(position.x, height + 0.005F, position.z);
        stack.mulPose(Axis.YP.rotationDegrees(180 - direction.toYRot()));
        stack.mulPose(Axis.XP.rotationDegrees(90));
        float scale = Math.min(0.016F, maxWidth / width);
        stack.scale(scale, scale, scale);
        font.drawInBatch(label.getVisualOrderText(), -width / 2F, -4.5F, 0xFF000000 | color, false,
                stack.last().pose(), source, Font.DisplayMode.NORMAL, 0, light);
        stack.popPose();
    }
}
