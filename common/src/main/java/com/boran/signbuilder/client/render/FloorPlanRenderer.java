package com.boran.signbuilder.client.render;

import com.boran.signbuilder.block.FacilityDirectoryBlock;
import com.boran.signbuilder.block.entity.SignpostArmEntity.Mark;
import com.boran.signbuilder.block.entity.FloorPlanDesign;
import com.boran.signbuilder.block.entity.FloorPlanDesign.Feature;
import com.boran.signbuilder.block.entity.FloorPlanDesign.Kind;
import com.boran.signbuilder.block.entity.FloorPlanDesign.Point;
import com.boran.signbuilder.block.entity.FloorPlanEntity;
import com.boran.signbuilder.client.SignpostSymbols;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import static com.boran.signbuilder.client.render.SignDisplayGeometry.vertex;

public final class FloorPlanRenderer implements BlockEntityRenderer<FloorPlanEntity> {
    public static final int CELL = 3;
    public static final int PLAN = FloorPlanDesign.GRID * CELL;
    private static final int WIDTH = 320;
    private static final int LEGACY_WIDTH = 248;
    private static final int HEIGHT = 234;
    private static final int LEGEND_ICON_SIZE = 6;
    public static final int MAP_MARKER_SIZE = LEGEND_ICON_SIZE;
    private static final String[] MARKER_SPRITE = {
            "  ##  ",
            " #Rr# ",
            "#RRrr#",
            "#RRrr#",
            "#R##r#",
            "##  ##"
    };
    private static final int INK = 0xF2F6F8;
    private static final int MUTED = 0xA7C3CA;
    private static final int WALL = 0x535F63;
    private static final int PLAN_INK = 0x172D34;
    private static final WeakHashMap<List<Feature>, FloorPlanLayout> FLOOR_CACHE = new WeakHashMap<>();
    private final Font font;
    private static final WeakHashMap<List<Feature>, List<FloorPlanRouteLanes.Stroke>> ROUTE_CACHE = new WeakHashMap<>();

    public FloorPlanRenderer(BlockEntityRendererProvider.Context context) { font = context.getFont(); }

    @Override
    public void render(FloorPlanEntity map, float tick, PoseStack pose, MultiBufferSource source, int light, int overlay) {
        // The shared world pass renders the whole board, even if its anchor section is culled.
    }

    static AABB bounds(FloorPlanEntity map) {
        var pos = map.getBlockPos();
        var facing = map.getBlockState().getValue(FacilityDirectoryBlock.FACING);
        int columns = map.getBlockState().getValue(FacilityDirectoryBlock.PART).extendedMap() ? 2 : 1;
        return new AABB(pos).minmax(new AABB(pos.relative(facing.getCounterClockWise(), columns).above()));
    }

    void renderSurface(FloorPlanEntity map, PoseStack pose, MultiBufferSource source, int light, int overlay) {
        boolean expanded = map.getBlockState().getValue(FacilityDirectoryBlock.PART).extendedMap();
        pose.pushPose();
        try {
            pose.translate(0.5, 245 / 128F, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(-map.getBlockState().getValue(FacilityDirectoryBlock.FACING).toYRot()));
            pose.translate(expanded ? -0.25F : -60 / 128F, 0, -0.405F);
            pose.scale(1 / 128F, -1 / 128F, 1 / 128F);
            var vertices = source.getBuffer(SignDisplayGeometry.PAINT);
            var labels = new ArrayList<Label>();
            board(map.design(), font, expanded ? WIDTH : LEGACY_WIDTH, new Canvas() {
                @Override public void fill(int x, int y, int w, int h, int rgb, int layer) {
                    var matrix = pose.last();
                    float z = layer * 0.1F;
                    vertex(matrix, vertices, x, y, z, 0, 0, rgb, light, overlay, 0, 0, 1);
                    vertex(matrix, vertices, x, y + h, z, 0, 1, rgb, light, overlay, 0, 0, 1);
                    vertex(matrix, vertices, x + w, y + h, z, 1, 1, rgb, light, overlay, 0, 0, 1);
                    vertex(matrix, vertices, x + w, y, z, 1, 0, rgb, light, overlay, 0, 0, 1);
                }

                @Override public void text(Component text, int x, int y, int max, float scale, int rgb, int layer) {
                    labels.add(new Label(text, x, y, max, scale, rgb, layer));
                }
            });
            for (Label label : labels) {
                float scale = scale(font, label.text, label.max, label.scale);
                if (scale == 0) continue;
                pose.pushPose();
                pose.translate(label.x, label.y, label.layer * 0.1F);
                pose.scale(scale, scale, 1);
                font.drawInBatch(label.text.getVisualOrderText(), 0, 0, 0xFF000000 | label.rgb, false,
                        pose.last().pose(), source, Font.DisplayMode.NORMAL, 0, light);
                pose.popPose();
            }
        } finally {
            pose.popPose();
        }
    }

    public static void preview(GuiGraphics graphics, Font font, FloorPlanDesign design, int x, int y, int size) {
        var pose = graphics.pose();
        pose.pushPose();
        try {
            pose.translate(x, y, 0);
            pose.scale(size / (float) WIDTH, size / (float) WIDTH, 1);
            board(design, font, WIDTH, gui(graphics, font));
        } finally {
            pose.popPose();
        }
    }

    public static void editor(GuiGraphics graphics, Font font, FloorPlanDesign design, Feature selected, Feature ghost, boolean markerSelected, boolean detailed) {
        graphics.drawManaged(() -> drawEditor(gui(graphics, font), font, design, selected, ghost, markerSelected, detailed));
    }

    private static void drawEditor(Canvas canvas, Font font, FloorPlanDesign design, Feature selected, Feature ghost,
                                   boolean markerSelected, boolean detailed) {
        plan(design, font, 0, 0, 0, detailed ? 1 : 4, canvas);
        if (selected != null) {
            if (selected.kind() == Kind.SYMBOL) {
                var bounds = symbolBounds(ghost != null && ghost.kind() == Kind.SYMBOL ? ghost : selected);
                selection(canvas, bounds.x, bounds.y, bounds.size, bounds.size);
                for (int i = 0; i < 4; i++) canvas.fill(bounds.cornerX(i) - 1, bounds.cornerY(i) - 1, 3, 3, 0xFFC857, 19);
            } else {
                Point start = selected.start(), end = selected.end();
                selection(canvas, Math.min(start.x(), end.x()) * CELL, Math.min(start.y(), end.y()) * CELL,
                        (Math.abs(start.x() - end.x()) + 1) * CELL, (Math.abs(start.y() - end.y()) + 1) * CELL);
            }
        }
        if (markerSelected && design.marker() != null) {
            int x = markerStart(design.marker().x());
            int y = markerStart(design.marker().y());
            selection(canvas, x, y, MAP_MARKER_SIZE, MAP_MARKER_SIZE);
        }
        if (ghost != null) geometry(ghost, font, 0, 0, 0, 16, canvas, null);
    }

    public static int markerStart(int cell) {
        return net.minecraft.util.Mth.clamp(center(0, cell) - MAP_MARKER_SIZE / 2, 0, PLAN - MAP_MARKER_SIZE);
    }

    private static void selection(Canvas canvas, int x, int y, int w, int h) {
        canvas.fill(x, y, w, 1, 0xFFC857, 19);
        canvas.fill(x, y + h - 1, w, 1, 0xFFC857, 19);
        canvas.fill(x, y, 1, h, 0xFFC857, 19);
        canvas.fill(x + w - 1, y, 1, h, 0xFFC857, 19);
    }

    public record SymbolBounds(int x, int y, int size) {
        public int cornerX(int corner) { return x + ((corner & 1) == 0 ? 0 : size - 1); }
        public int cornerY(int corner) { return y + ((corner & 2) == 0 ? 0 : size - 1); }
    }

    public static SymbolBounds symbolBounds(Feature symbol) {
        return symbolBounds(symbol, symbol.start());
    }

    private static SymbolBounds symbolBounds(Feature symbol, Point anchor) {
        int size = 3 + symbol.symbolSize() * 4;
        return new SymbolBounds(net.minecraft.util.Mth.clamp(center(0, anchor.x()) - size / 2, 0, PLAN - size),
                net.minecraft.util.Mth.clamp(center(0, anchor.y()) - size / 2, 0, PLAN - size), size);
    }

    private record Label(Component text, int x, int y, int max, float scale, int rgb, int layer) {}

    private interface Canvas {
        void fill(int x, int y, int w, int h, int rgb, int layer);
        void text(Component text, int x, int y, int max, float scale, int rgb, int layer);
    }

    private static float scale(Font font, Component text, int max, float preferred) {
        int width = font.width(text);
        return width > 0 ? Math.min(preferred, max / (float) width) : 0;
    }

    private static Canvas gui(GuiGraphics graphics, Font font) {
        return new Canvas() {
            @Override public void fill(int x, int y, int w, int h, int rgb, int layer) {
                graphics.fill(x, y, x + w, y + h, layer, 0xFF000000 | rgb);
            }

            @Override public void text(Component text, int x, int y, int max, float preferred, int rgb, int layer) {
                float scale = scale(font, text, max, preferred);
                if (scale == 0) return;
                var pose = graphics.pose();
                pose.pushPose();
                pose.translate(x, y, layer);
                pose.scale(scale, scale, 1);
                graphics.drawString(font, text.getVisualOrderText(), 0, 0, 0xFF000000 | rgb, false);
                pose.popPose();
            }
        };
    }

    private static void board(FloorPlanDesign design, Font font, int width, Canvas canvas) {
        canvas.fill(0, 0, width, HEIGHT, 0x415460, 0);
        canvas.fill(2, 2, width - 4, HEIGHT - 4, 0x18262F, 1);
        canvas.fill(5, 5, width - 10, 20, 0x263E4A, 2);
        canvas.fill(5, 24, width - 10, 1, 0x69D3CF, 3);
        Component title = design.heading().isBlank() ? Component.translatable("block.signbuilder.wayfinding_map")
                : Component.literal(design.heading());
        canvas.text(title, 10, 10, 161, 1.4F, INK, 10);
        canvas.text(Component.literal(design.floor()), width - 69, 12, 61, 0.9F, MUTED, 10);
        plan(design, font, 6, 29, design.rotation(), 0, canvas);
        int legendX = 205;
        int y = 34;
        if (design.marker() != null) {
            drawMarker(canvas, legendX, y, 1, 0);
            canvas.text(Component.translatable("gui.signbuilder.wayfinding_map.marker"),
                    legendX + 10, y, width - legendX - 17, 0.82F, INK, 10);
            y += 12;
        }
        int textWidth = width - legendX - 17;
        for (var route : routeNames(design.features()).entrySet()) {
            var lines = font.getSplitter().splitLines(route.getValue(), (int) (textWidth / 0.82F), net.minecraft.network.chat.Style.EMPTY);
            if (y + lines.size() * 8 > 218) break;
            canvas.fill(legendX, y, LEGEND_ICON_SIZE, LEGEND_ICON_SIZE, route.getKey(), 4);
            for (var line : lines) {
                canvas.text(Component.literal(line.getString()), legendX + 10, y, textWidth, 0.82F, INK, 10);
                y += 8;
            }
            y += 4;
        }
    }

    public static Map<Integer, String> routeNames(List<Feature> features) {
        var routes = new LinkedHashMap<Integer, String>();
        for (Feature feature : features) {
            if (feature.kind() == Kind.ROUTE && !feature.label().isBlank()) routes.putIfAbsent(feature.rgb(), feature.label());
        }
        return routes;
    }

    private static void plan(FloorPlanDesign design, Font font, int x, int y, int rotation, int gridStep, Canvas canvas) {
        canvas.fill(x, y, PLAN, PLAN, 0xF5F4EB, 2);
        if (gridStep > 0) {
            for (int i = 0; i < PLAN; i += CELL * gridStep) {
                canvas.fill(x + i, y, 1, PLAN, 0xDDDFD8, 3);
                canvas.fill(x, y + i, PLAN, 1, 0xDDDFD8, 3);
            }
        }
        var layout = FLOOR_CACHE.computeIfAbsent(design.features(), FloorPlanLayout::new);
        drawStructure(layout, x, y, rotation, canvas);
        for (Feature feature : design.features()) {
            if (feature.kind() == Kind.ROUTE) continue;
            geometry(feature, font, x, y, rotation, 8, canvas, layout);
        }
        drawLanes(design.features(), x, y, rotation, canvas);
        if (design.marker() != null) {
            Point p = design.marker().rotate(rotation);
            int left = x + markerStart(p.x());
            int top = y + markerStart(p.y());
            drawMarker(canvas, left, top, 1, (design.markerDirection() + rotation) & 3);
        }
    }

    private static void drawStructure(FloorPlanLayout layout, int x, int y, int rotation, Canvas canvas) {
        for (var area : layout.surfaces()) {
            int shade = tint(area.color(), area.corridor() ? 5 : 3);
            planRect(canvas, x, y, area.from() * CELL, area.row() * CELL, area.to() * CELL - 1, (area.row() + 1) * CELL - 1,
                    rotation, shade, 4);
        }
        for (var wall : layout.walls()) {
            int fixed = Math.min(PLAN - 1, wall.fixed() * CELL);
            int start = wall.from() * CELL, end = wall.to() * CELL - 1;
            if (wall.vertical()) planRect(canvas, x, y, fixed, start, fixed, end, rotation, WALL, 6);
            else planRect(canvas, x, y, start, fixed, end, fixed, rotation, WALL, 6);
        }
    }

    private static int tint(int rgb, int emphasis) {
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int channel = rgb >> shift & 255;
            result |= ((channel + 245 * emphasis) / (emphasis + 1)) << shift;
        }
        return result;
    }

    public static void markerIcon(GuiGraphics graphics, Font font, int x, int y, int direction) {
        drawMarker(gui(graphics, font), x, y, 1, direction);
    }

    private static void drawMarker(Canvas canvas, int x, int y, int scale, int direction) {
        int end = LEGEND_ICON_SIZE - 1;
        for (int row = 0; row < LEGEND_ICON_SIZE; row++) {
            for (int column = 0; column < LEGEND_ICON_SIZE; column++) {
                char pixel = MARKER_SPRITE[row].charAt(column);
                if (pixel == ' ') continue;
                int color = switch (pixel) {
                    case 'R' -> 0xF64451;
                    case 'r' -> 0xBF1E32;
                    default -> 0xFFFFFF;
                };
                int dx = switch (direction) { case 1 -> end - row; case 2 -> end - column; case 3 -> row; default -> column; };
                int dy = switch (direction) { case 1 -> column; case 2 -> end - row; case 3 -> end - column; default -> row; };
                canvas.fill(x + dx * scale, y + dy * scale, scale, scale, color, 14);
            }
        }
    }

    private static void drawLanes(List<Feature> features, int x, int y, int rotation, Canvas canvas) {
        var strokes = ROUTE_CACHE.computeIfAbsent(features, items -> FloorPlanRouteLanes.build(items, CELL));
        for (var stroke : strokes) {
            int x1 = rotateX(stroke.x1(), stroke.y1(), rotation), x2 = rotateX(stroke.x2(), stroke.y2(), rotation);
            int y1 = rotateY(stroke.x1(), stroke.y1(), rotation), y2 = rotateY(stroke.x2(), stroke.y2(), rotation);
            int left = Math.max(0, Math.min(x1, x2)), right = Math.min(PLAN - 1, Math.max(x1, x2));
            int top = Math.max(0, Math.min(y1, y2)), bottom = Math.min(PLAN - 1, Math.max(y1, y2));
            if (left <= right && top <= bottom) canvas.fill(x + left, y + top, right - left + 1, bottom - top + 1, stroke.color(), 10);
        }
    }

    private static int rotateX(int x, int y, int turns) {
        return switch (turns) { case 1 -> PLAN - 1 - y; case 2 -> PLAN - 1 - x; case 3 -> y; default -> x; };
    }

    private static int rotateY(int x, int y, int turns) {
        return switch (turns) { case 1 -> x; case 2 -> PLAN - 1 - y; case 3 -> PLAN - 1 - x; default -> y; };
    }

    private static int center(int origin, int cell) { return origin + cell * CELL + CELL / 2; }

    private static void geometry(Feature feature, Font font, int x, int y, int rotation, int layer, Canvas canvas,
                                 FloorPlanLayout layout) {
        Point a = feature.start().rotate(rotation), b = feature.end().rotate(rotation);
        int ax = center(x, a.x()), ay = center(y, a.y());
        int bx = center(x, b.x()), by = center(y, b.y());
        int color = feature.rgb();
        switch (feature.kind()) {
            case ROOM -> {
                int left = Math.min(ax, bx) - CELL / 2, top = Math.min(ay, by) - CELL / 2;
                int width = Math.abs(ax - bx) + CELL, height = Math.abs(ay - by) + CELL;
                if (layout == null) canvas.fill(left, top, width, height, tint(color, 3), layer);
                Component title = Component.literal(feature.label());
                int measured = font.width(title);
                if (measured > 0) {
                    int padding = width >= 8 && height >= 8 ? 2 : 1;
                    int available = width - padding * 2;
                    float scale = Math.min(0.9F, Math.min(available / (float) measured, (height - padding * 2) / 9F));
                    int textX = left + Math.max(padding, (int) ((width - measured * scale) / 2));
                    int textY = top + Math.max(padding, (int) ((height - 9 * scale) / 2));
                    canvas.text(title, textX, textY, left + width - padding - textX, scale, PLAN_INK, layer + 3);
                }
            }
            case CORRIDOR, ROUTE -> {
                Point corner = new Point(feature.end().x(), feature.start().y()).rotate(rotation);
                int cx = center(x, corner.x()), cy = center(y, corner.y());
                if (layout == null) {
                    int radius = feature.kind() == Kind.CORRIDOR ? CELL + CELL / 2 : 0;
                    segment(canvas, ax, ay, cx, cy, radius, tint(color, 2), layer);
                    segment(canvas, cx, cy, bx, by, radius, tint(color, 2), layer);
                }
            }
            case DOOR -> {
                var door = layout == null ? null : layout.door(feature);
                if (door == null) {
                    int px = feature.start().x() * CELL + CELL / 2, py = feature.start().y() * CELL + CELL / 2;
                    drawDoor(canvas, x, y, px, py, feature.vertical(), true, rotation, layer);
                } else {
                    var wall = door.wall();
                    int px = wall.x() * CELL + (wall.vertical() ? 0 : CELL / 2);
                    int py = wall.y() * CELL + (wall.vertical() ? CELL / 2 : 0);
                    drawDoor(canvas, x, y, px, py, wall.vertical(), door.towardNegative(), rotation, layer);
                }
            }
            case STAIR -> {
                int left = Math.min(ax, bx) - CELL / 2, top = Math.min(ay, by) - CELL / 2;
                int width = Math.abs(ax - bx) + CELL, height = Math.abs(ay - by) + CELL;
                boolean originalVertical = Math.abs(feature.end().y() - feature.start().y()) >= Math.abs(feature.end().x() - feature.start().x());
                boolean upright = originalVertical ^ ((rotation & 1) != 0);
                stairs(canvas, left, top, width, height, upright, upright ? by >= ay : bx >= ax, layer);
            }
            case SYMBOL -> {
                var box = symbolBounds(feature, a);
                int size = box.size, left = x + box.x, top = y + box.y;
                if (feature.mark() == Mark.STAIRS) {
                    stairs(canvas, left, top, size, size, (rotation & 1) == 0, rotation == 1 || rotation == 2, layer);
                } else {
                    canvas.fill(left, top, size, size, 0x54727E, layer);
                    canvas.fill(left + 1, top + 1, size - 2, size - 2, 0x16242D, layer + 1);
                    canvas.text(SignpostSymbols.icon(feature.mark()), left + 1, top + 1, size - 2,
                            (size - 2) / 11F, color, layer + 2);
                }
            }
        }
    }

    private static void drawDoor(Canvas canvas, int x, int y, int cx, int cy, boolean vertical, boolean negative, int rotation, int layer) {
        int sign = negative ? -1 : 1;
        int radius = 8;
        for (int step = 0; step <= 32; step++) {
            double rad = step * Math.PI / 64;
            int u = -4 + (int) Math.round(Math.cos(rad) * radius);
            int v = sign * (int) Math.round(Math.sin(rad) * radius);
            doorDot(canvas, x, y, cx, cy, vertical, u, v, rotation, 0x7A8B8C, layer);
        }
        for (int i = 0; i <= radius; i++) doorDot(canvas, x, y, cx, cy, vertical, -4, i * sign, rotation, WALL, layer + 1);
        doorDot(canvas, x, y, cx, cy, vertical, 4, 0, rotation, WALL, layer + 1);
    }

    private static void doorDot(Canvas canvas, int x, int y, int cx, int cy, boolean vertical,
                                int along, int across, int rotation, int color, int layer) {
        int px = cx + (vertical ? across : along), py = cy + (vertical ? along : across);
        if (px >= 0 && py >= 0 && px < PLAN && py < PLAN) planRect(canvas, x, y, px, py, px, py, rotation, color, layer);
    }

    private static void stairs(Canvas canvas, int x, int y, int width, int height, boolean vertical, boolean positive, int layer) {
        canvas.fill(x, y, width, height, WALL, layer);
        canvas.fill(x + 1, y + 1, width - 2, height - 2, 0xE8EEE8, layer + 1);
        int length = vertical ? height : width, across = vertical ? width : height;
        for (int i = 3; i < length - 1; i += 3) {
            if (vertical) canvas.fill(x + 1, y + i, width - 2, 1, 0x879696, layer + 2);
            else canvas.fill(x + i, y + 1, 1, height - 2, 0x879696, layer + 2);
        }
        if (length < 7 || across < 5) return;
        int tip = positive ? length - 2 : 1;
        for (int i = 2; i < length - 2; i++) stairDot(canvas, x, y, vertical, i, across / 2, layer + 3);
        for (int i = 0; i < 3; i++) {
            int at = tip + (positive ? -i : i);
            stairDot(canvas, x, y, vertical, at, across / 2 - i, layer + 3);
            stairDot(canvas, x, y, vertical, at, across / 2 + i, layer + 3);
        }
    }

    private static void stairDot(Canvas canvas, int x, int y, boolean vertical, int along, int across, int layer) {
        canvas.fill(x + (vertical ? across : along), y + (vertical ? along : across), 1, 1, 0x127C58, layer);
    }

    private static void planRect(Canvas canvas, int x, int y, int x1, int y1, int x2, int y2, int rotation, int color, int layer) {
        int ax = rotateX(x1, y1, rotation), bx = rotateX(x2, y2, rotation);
        int ay = rotateY(x1, y1, rotation), by = rotateY(x2, y2, rotation);
        canvas.fill(x + Math.min(ax, bx), y + Math.min(ay, by), Math.abs(ax - bx) + 1, Math.abs(ay - by) + 1, color, layer);
    }

    private static void segment(Canvas canvas, int x1, int y1, int x2, int y2, int r, int color, int layer) {
        canvas.fill(Math.min(x1, x2) - r, Math.min(y1, y2) - r,
                Math.abs(x1 - x2) + 2 * r + 1, Math.abs(y1 - y2) + 2 * r + 1, color, layer);
    }
}
