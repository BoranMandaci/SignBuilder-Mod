package com.boran.signbuilder.client.render;

import com.boran.signbuilder.block.FacilityDirectoryBlock;
import com.boran.signbuilder.block.FacilityDirectoryBlock.Part;
import com.boran.signbuilder.block.entity.FacilityDirectoryDesign;
import com.boran.signbuilder.block.entity.FacilityDirectoryDesign.Arrow;
import com.boran.signbuilder.block.entity.FacilityDirectoryDesign.Row;
import com.boran.signbuilder.block.entity.FacilityDirectoryEntity;
import com.boran.signbuilder.block.entity.SignpostArmEntity.Mark;
import com.boran.signbuilder.client.SignpostSymbols;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;

import static com.boran.signbuilder.client.render.SignDisplayGeometry.vertex;

public final class FacilityDirectoryRenderer implements BlockEntityRenderer<FacilityDirectoryEntity> {
    private static final int WIDTH = 248;
    private static final int LEGACY_WIDTH = 120;
    private static final int WIDE_HEIGHT = FacilityDirectoryBlock.HORIZONTAL_HEIGHT;
    private static final int TALL_HEIGHT = 234;
    private static final int EDGE = 0x404E59;
    private static final int FACE = 0x18242E;
    private static final int HEADER = 0x243B48;
    private static final int TITLE = 0xF3F7F8;
    private static final int MUTED = 0xB6CCD1;
    private static final int ACCENT = 0x69D3CF;
    private final Font font;

    public FacilityDirectoryRenderer(BlockEntityRendererProvider.Context context) { font = context.getFont(); }

    static boolean spansMultipleBlocks(FacilityDirectoryEntity directory) {
        Part part = directory.getBlockState().getValue(FacilityDirectoryBlock.PART);
        return part.wide() || part.tall();
    }

    static AABB bounds(FacilityDirectoryEntity directory) {
        var state = directory.getBlockState();
        Part part = state.getValue(FacilityDirectoryBlock.PART);
        var anchor = directory.getBlockPos();
        var end = anchor.relative(state.getValue(FacilityDirectoryBlock.FACING).getCounterClockWise(), part.wide() ? 1 : 0)
                .above(part.tall() ? 1 : 0);
        return new AABB(anchor).minmax(new AABB(end));
    }

    @Override
    public void render(FacilityDirectoryEntity directory, float tick, PoseStack pose,
                       MultiBufferSource source, int light, int overlay) {
        if (!spansMultipleBlocks(directory)) renderSurface(directory, pose, source, light, overlay);
    }

    void renderSurface(FacilityDirectoryEntity directory, PoseStack pose, MultiBufferSource source, int light, int overlay) {
        var state = directory.getBlockState();
        Part part = state.getValue(FacilityDirectoryBlock.PART);
        boolean tall = part.tall();
        int panelWidth = part.wide() ? WIDTH : LEGACY_WIDTH;
        pose.pushPose();
        try {
            pose.translate(0.5, tall ? 245 / 128F : 0.5F + WIDE_HEIGHT / 256F, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(-state.getValue(FacilityDirectoryBlock.FACING).toYRot()));
            pose.translate(-LEGACY_WIDTH / 256F, 0, -0.405F);
            pose.scale(1 / 128F, -1 / 128F, 1 / 128F);
            var paint = source.getBuffer(SignDisplayGeometry.PAINT);
            var labels = new ArrayList<Label>();
            paint(font, directory.design(), tall, panelWidth, new Canvas() {
                @Override
                public void fill(int x, int y, int w, int h, int rgb, int layer) {
                    var matrix = pose.last();
                    float z = layer * 0.1F;
                    vertex(matrix, paint, x, y, z, 0, 0, rgb, light, overlay, 0, 0, 1);
                    vertex(matrix, paint, x, y + h, z, 0, 1, rgb, light, overlay, 0, 0, 1);
                    vertex(matrix, paint, x + w, y + h, z, 1, 1, rgb, light, overlay, 0, 0, 1);
                    vertex(matrix, paint, x + w, y, z, 1, 0, rgb, light, overlay, 0, 0, 1);
                }

                @Override
                public void text(FormattedCharSequence text, float x, float y, float scale, int rgb) {
                    labels.add(new Label(text, x, y, scale, rgb));
                }
            });
            for (Label label : labels) {
                pose.pushPose();
                pose.translate(label.x(), label.y(), 0.6F);
                pose.scale(label.scale(), label.scale(), 1);
                font.drawInBatch(label.text(), 0, 0, 0xFF000000 | label.rgb(), false, pose.last().pose(), source,
                        Font.DisplayMode.NORMAL, 0, light);
                pose.popPose();
            }
        } finally {
            pose.popPose();
        }
    }

    public static void preview(GuiGraphics graphics, Font font, FacilityDirectoryDesign design, boolean tall,
                               int x, int y, int width, int height) {
        int panelHeight = tall ? TALL_HEIGHT : WIDE_HEIGHT;
        float scale = Math.min(width / (float) WIDTH, height / (float) panelHeight);
        var pose = graphics.pose();
        pose.pushPose();
        try {
            pose.translate(x + (width - WIDTH * scale) / 2, y + (height - panelHeight * scale) / 2, 0);
            pose.scale(scale, scale, 1);
            paint(font, design, tall, WIDTH, new Canvas() {
                @Override
                public void fill(int rx, int ry, int w, int h, int rgb, int layer) {
                    graphics.fill(rx, ry, rx + w, ry + h, layer, 0xFF000000 | rgb);
                }

                @Override
                public void text(FormattedCharSequence text, float tx, float ty, float textScale, int rgb) {
                    pose.pushPose();
                    pose.translate(tx, ty, 6);
                    pose.scale(textScale, textScale, 1);
                    graphics.drawString(font, text, 0, 0, 0xFF000000 | rgb, false);
                    pose.popPose();
                }
            });
        } finally {
            pose.popPose();
        }
    }

    private record Label(FormattedCharSequence text, float x, float y, float scale, int rgb) {}

    private interface Canvas {
        void fill(int x, int y, int width, int height, int rgb, int layer);
        void text(FormattedCharSequence text, float x, float y, float scale, int rgb);
    }

    private static void paint(Font font, FacilityDirectoryDesign design, boolean tall, int panelWidth, Canvas canvas) {
        int panelHeight = tall ? TALL_HEIGHT : WIDE_HEIGHT;
        boolean hasLocation = !design.location().isBlank();
        int header = tall ? (hasLocation ? 31 : 23) : (hasLocation ? 22 : 15);
        canvas.fill(0, 0, panelWidth, panelHeight, EDGE, 0);
        canvas.fill(2, 2, panelWidth - 4, panelHeight - 4, FACE, 1);
        canvas.fill(2, 2, panelWidth - 4, header, HEADER, 2);
        canvas.fill(2, 2 + header, panelWidth - 4, 1, ACCENT, 3);
        fitted(font, canvas, Component.literal(design.title()), 7, tall ? 7 : 4, panelWidth - 14, tall ? 1.4F : 1, TITLE);
        if (hasLocation) fitted(font, canvas, Component.literal(design.location()), 7, tall ? 20 : 13, panelWidth - 14, tall ? 0.88F : 0.72F, MUTED);

        int count = design.rows().size();
        if (count == 0) return;
        int perColumn = tall ? count : Math.min(4, count);
        int columnWidth = count > perColumn ? (panelWidth - 11) / 2 : panelWidth - 8;
        int top = header + 5;
        int rowHeight = Math.min(tall ? 26 : 14, (panelHeight - top - 4) / perColumn);
        for (int i = 0; i < count; i++) {
            drawRow(font, canvas, design.rows().get(i), 4 + (i / perColumn) * (columnWidth + 3),
                    top + i % perColumn * rowHeight, columnWidth, rowHeight, tall);
        }
    }

    private static void drawRow(Font font, Canvas canvas, Row row, int x, int y, int width, int height, boolean tall) {
        int mid = y + height / 2;
        canvas.fill(x, y, width, height - 1, 0x202F3A, 2);
        if (row.route() != Row.NO_ROUTE) canvas.fill(x, y, 3, height - 1, row.route(), 3);

        int left = x + 5, right = x + width - 3;
        if (row.symbol() != Mark.NONE) {
            fitted(font, canvas, SignpostSymbols.icon(row.symbol()), left, mid - 4, 9, 0.83F, MUTED);
            left += 10;
        }
        if (row.arrow() != Arrow.NONE) {
            right -= 9;
            fitted(font, canvas, arrow(row.arrow()), right, mid - 4, 8, 0.83F, ACCENT);
        }
        if (!row.floor().isBlank()) {
            int floorWidth = Math.min(tall ? 31 : (width >= 110 ? 26 : 13), (int) Math.ceil(font.width(row.floor()) * 0.7));
            right -= floorWidth;
            fitted(font, canvas, Component.literal(row.floor()), right, mid - 3, floorWidth, 0.70F, MUTED);
            right -= 3;
        }

        var target = Component.literal(row.target());
        int available = Math.max(1, right - left);
        float oneLine = tall ? 1.12F : 0.87F;
        float twoLines = Math.min(oneLine, (height - 1) / (2F * font.lineHeight));
        if (font.width(target) * oneLine > available && twoLines >= 0.48F) {
            var lines = font.split(target, (int) (available / twoLines));
            while (lines.size() > 2) {
                twoLines *= 0.87F;
                lines = font.split(target, (int) (available / twoLines));
            }
            if (lines.size() == 2) {
                canvas.text(lines.get(0), left, mid - font.lineHeight * twoLines, twoLines, TITLE);
                canvas.text(lines.get(lines.size() - 1), left, mid, twoLines, TITLE);
                return;
            }
        }
        fitted(font, canvas, target, left, mid - font.lineHeight * oneLine / 2, available, oneLine, TITLE);
    }

    private static void fitted(Font font, Canvas canvas, Component label, float x, float y, int width, float maxScale, int rgb) {
        int textWidth = font.width(label);
        if (textWidth == 0) return;
        float scale = Math.min(maxScale, width / (float) textWidth);
        canvas.text(label.getVisualOrderText(), x, y + (maxScale - scale) * font.lineHeight / 2, scale, rgb);
    }

    public static Component arrow(Arrow arrow) {
        return switch (arrow) {
            case NONE -> SignpostSymbols.icon(Mark.NONE);
            case LEFT -> SignpostSymbols.icon(Mark.LEFT);
            case STRAIGHT -> SignpostSymbols.icon(Mark.STRAIGHT);
            case RIGHT -> SignpostSymbols.icon(Mark.RIGHT);
            case DOWN -> SignpostSymbols.downArrow();
        };
    }
}
