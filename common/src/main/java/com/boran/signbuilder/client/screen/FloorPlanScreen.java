package com.boran.signbuilder.client.screen;

import com.boran.signbuilder.block.entity.SignpostArmEntity.Mark;
import com.boran.signbuilder.block.entity.FloorPlanDesign;
import com.boran.signbuilder.block.entity.FloorPlanDesign.Feature;
import com.boran.signbuilder.block.entity.FloorPlanDesign.Kind;
import com.boran.signbuilder.block.entity.FloorPlanDesign.Point;
import com.boran.signbuilder.block.entity.FloorPlanEntity;
import com.boran.signbuilder.client.SignpostSymbols;
import com.boran.signbuilder.client.render.FloorPlanRenderer;
import com.boran.signbuilder.network.SignDisplayPackets;
import dev.architectury.networking.NetworkManager;
import io.netty.buffer.Unpooled;
import com.boran.signbuilder.client.gui.GuiGraphics;
import com.boran.signbuilder.client.gui.GuiEditBox;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Locale;

public final class FloorPlanScreen extends SignDisplayEditor {
    private static final String KEY = "gui.signbuilder.wayfinding_map.";
    private static final String PREFIX = "signbuilder:wayfinding_map:2:";
    private static final String LEGACY_PREFIX = "signbuilder:wayfinding_map:1:";
    private static final int LEFT = 12, RIGHT = 188, TOP = 124, SIZE = 160;
    private static final int GRID = FloorPlanDesign.GRID;
    private static final double GRID_SCALE = SIZE / (double) FloorPlanRenderer.PLAN;

    private enum Tool {
        SELECT(null), ROOM(Kind.ROOM), CORRIDOR(Kind.CORRIDOR), DOOR(Kind.DOOR),
        ROUTE(Kind.ROUTE), SYMBOL(Kind.SYMBOL), STAIR(Kind.STAIR), MARKER(null), ERASE(null);

        final Kind kind;
        Tool(Kind kind) { this.kind = kind; }
        String key() { return name().toLowerCase(Locale.ROOT); }
    }

    private final FloorPlanEntity map;
    private final ArrayList<Feature> features = new ArrayList<>();
    private final ArrayDeque<FloorPlanDesign> undo = new ArrayDeque<>();
    private Tool tool = Tool.SELECT;
    private String heading, floor;
    private String featureLabel = "";
    private String status;
    private Point marker, routePoint, dragStart, hover;
    private int markerDirection, rotation;
    private int selected = -1;
    private int selectionOnClick = -1;
    private int color = 0x3D6273;
    private boolean vertical;
    private Mark symbol = Mark.STAIRS;
    private int symbolSize = FloorPlanDesign.DEFAULT_SYMBOL_SIZE;
    private GuiEditBox featureInput;
    private boolean zoom, panMoved, markerSelected;
    private Point markerDragStart;
    private int resizeCorner = -1, resizedSize;
    private double resizeStartX, resizeStartY;
    private int panButton = -1;
    private double panX, panY, lastX, lastY;

    public FloorPlanScreen(FloorPlanEntity map) {
        super(Component.translatable("block.signbuilder.wayfinding_map"), 358);
        this.map = map;
        apply(map.design());
    }

    private static Component name(String key) { return Component.translatable(KEY + key); }

    private FloorPlanDesign design() {
        return new FloorPlanDesign(heading, floor, features, marker, markerDirection, rotation);
    }

    private void apply(FloorPlanDesign design) {
        heading = design.heading();
        floor = design.floor();
        features.clear();
        features.addAll(design.features());
        marker = design.marker();
        markerDirection = design.markerDirection();
        rotation = design.rotation();
        selected = -1;
        markerSelected = false;
        markerDragStart = null;
        resizeCorner = -1;
        routePoint = dragStart = hover = null;
    }

    private void checkpoint() {
        var snapshot = design();
        if (snapshot.equals(undo.peekLast())) return;
        if (undo.size() == 32) undo.removeFirst();
        undo.addLast(snapshot);
        status = null;
    }

    @Override
    protected void controls() {
        featureInput = null;
        input(LEFT, 44, 160, KEY + "heading", heading, FloorPlanDesign.TEXT_LIMIT, value -> {
            checkpoint();
            heading = value;
        });
        input(RIGHT, 44, 170, KEY + "floor", floor, FloorPlanDesign.TEXT_LIMIT, value -> {
            checkpoint();
            floor = value;
        });
        for (Tool option : Tool.values()) {
            Component label = name(option.key());
            choice(LEFT + option.ordinal() % 5 * 70, 68 + option.ordinal() / 5 * 21, 67, label,
                    name(option.key() + "_hint"), () -> tool == option, () -> changeTool(option));
        }
        button(LEFT, 334, 80, "gui.cancel", false, this::onClose);
        button(95, 334, 77, KEY + "undo", false, this::undo);
        button(RIGHT, 334, 170, "gui.signbuilder.blueprint.save", true, () -> {
            com.boran.signbuilder.network.ModMessages.sendToServer(new SignDisplayPackets.MapPlan(map.getBlockPos(), design()));
            onClose();
        });
        var previewAngle = name("rotate");
        choice(LEFT, 293, 80, Component.literal("↻ " + rotation * 90 + "°"), previewAngle, () -> rotation != 0, () -> {
            checkpoint();
            rotation = (rotation + 1) & 3;
            rebuild();
        });
        choice(95, 293, 77, Component.literal(zoom ? "2×" : "1×"), name("zoom"), () -> zoom,
                () -> setZoom(!zoom, LEFT + SIZE / 2.0, TOP + SIZE / 2.0, true));
        button(LEFT, 313, 80, KEY + "copy", false, this::copy);
        button(95, 313, 77, KEY + "paste", false, this::paste);
        if (tool == Tool.MARKER) {
            for (int i = 0; i < 4; i++) {
                int direction = i;
                var name = name("marker_direction");
                var button = new SignBuilderUi.ActionButton(RIGHT + i * 43, 288, 40, 18, name, false, () -> {
                    checkpoint();
                    markerDirection = direction;
                }) {
                    @Override
                    protected void renderWidget(GuiGraphics graphics, int mx, int my, float delta) {
                        boolean chosen = markerDirection == direction;
                        SignBuilderUi.drawControl(graphics, getX(), getY(), width, height,
                                chosen ? SignBuilderUi.ACCENT : SignBuilderUi.BORDER, chosen, isHoveredOrFocused(), true);
                        FloorPlanRenderer.markerIcon(graphics, font, getX() + 17, getY() + 6, direction);
                    }
                };
                button.setTooltip(com.boran.signbuilder.client.gui.components.Tooltip.create(name));
                addRenderableWidget(button);
            }
        } else if (tool.kind != null || selected >= 0) {
            Kind kind = selected >= 0 ? features.get(selected).kind() : tool.kind;
            if (hasName(kind)) {
                featureInput = input(RIGHT, 277, 170, KEY + labelKey(kind), featureLabel, FloorPlanDesign.TEXT_LIMIT, value -> {
                    featureLabel = value;
                    if (kind == Kind.ROUTE) renameRoute(value);
                    else applyStyle();
                });
            }
            colors(RIGHT, hasName(kind) ? 301 : 277, () -> color, this::changeColor);
            if (kind == Kind.SYMBOL) {
                choice(RIGHT, 297, 83, SignpostSymbols.icon(symbol), symbolName(symbol), () -> true,
                        () -> minecraft.setScreen(new SymbolPicker()));
            } else if (kind == Kind.DOOR) {
                var turn = name(vertical ? "door_vertical" : "door_horizontal");
                choice(RIGHT, 297, 83, turn, turn, () -> vertical, () -> {
                    vertical = !vertical;
                    applyStyle();
                    rebuild();
                });
            }
        }
    }

    private static boolean hasName(Kind kind) { return kind == Kind.ROOM || kind == Kind.ROUTE; }

    private static String labelKey(Kind kind) { return kind == Kind.ROOM ? "room_name" : "route_name"; }

    private void renameRoute(String value) {
        boolean changed = false;
        for (int i = 0; i < features.size(); i++) {
            Feature feature = features.get(i);
            if (feature.kind() != Kind.ROUTE || feature.rgb() != color) continue;
            Feature updated = feature.style(color, value, feature.mark(), feature.vertical(), feature.symbolSize());
            if (!updated.equals(feature)) {
                if (!changed) checkpoint();
                features.set(i, updated);
                changed = true;
            }
        }
    }

    private void changeColor(int value) {
        color = value;
        Kind kind = selected >= 0 ? features.get(selected).kind() : tool.kind;
        if (kind == Kind.ROUTE) {
            featureLabel = FloorPlanRenderer.routeNames(features).getOrDefault(value, selected >= 0 ? featureLabel : "");
            applyStyle();
            rebuild();
        } else {
            applyStyle();
        }
    }

    private void applyStyle() {
        if (selected < 0) return;
        Feature was = features.get(selected);
        Feature next = was.style(color, featureLabel, symbol, vertical, symbolSize);
        if (next.equals(was)) return;
        checkpoint();
        features.set(selected, next);
    }

    private void changeTool(Tool option) {
        tool = option;
        panButton = -1;
        selected = -1;
        markerSelected = false;
        markerDragStart = null;
        resizeCorner = -1;
        routePoint = dragStart = hover = null;
        featureLabel = "";
        if (option.kind != null) {
            color = switch (option.kind) {
                case ROOM -> 0x3D6273;
                case CORRIDOR -> 0x70868D;
                case ROUTE -> com.boran.signbuilder.util.SignDisplayColors.dyeRgb(DyeColor.BLUE) & 0xFFFFFF;
                case DOOR, SYMBOL, STAIR -> 0xECF7FA;
            };
        }
        if (option == Tool.ROUTE) featureLabel = FloorPlanRenderer.routeNames(features).getOrDefault(color, "");
        rebuild();
    }

    private void select(int index) {
        markerSelected = false;
        selected = index;
        if (index >= 0) {
            Feature feature = features.get(index);
            featureLabel = feature.kind() == Kind.ROUTE
                    ? FloorPlanRenderer.routeNames(features).getOrDefault(feature.rgb(), feature.label()) : feature.label();
            color = feature.rgb();
            symbol = feature.mark();
            vertical = feature.vertical();
            symbolSize = feature.symbolSize();
        }
        rebuild();
    }

    private void undo() {
        if (undo.isEmpty()) return;
        apply(undo.removeLast());
        status = null;
        rebuild();
    }

    private Feature shape(Point start, Point end) {
        return new Feature(tool.kind, start, end, color, featureLabel, symbol, vertical, symbolSize);
    }

    private boolean add(Feature feature) {
        if (features.size() >= FloorPlanDesign.LIMIT) {
            status = "limit";
            return false;
        }
        checkpoint();
        features.add(feature);
        return true;
    }

    private boolean onGrid(double x, double y) {
        return x >= LEFT && y >= TOP && x < LEFT + SIZE && y < TOP + SIZE;
    }

    private Point cell(double x, double y) {
        double pixels = SIZE / (double) GRID * (zoom ? 2 : 1);
        return new Point((int) Math.floor((x - LEFT - panX) / pixels), (int) Math.floor((y - TOP - panY) / pixels));
    }

    private void setZoom(boolean next, double x, double y, boolean refresh) {
        if (zoom == next) return;
        double scale = next ? 2 : 0.5;
        panX = x - LEFT - (x - LEFT - panX) * scale;
        panY = y - TOP - (y - TOP - panY) * scale;
        zoom = next;
        clampPan();
        if (refresh) rebuild();
    }

    private void clampPan() {
        panX = zoom ? net.minecraft.util.Mth.clamp(panX, -SIZE, 0) : 0;
        panY = zoom ? net.minecraft.util.Mth.clamp(panY, -SIZE, 0) : 0;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double vertical) {
        double px = panelX(x), py = panelY(y);
        if (vertical == 0 || !onGrid(px, py)) return super.mouseScrolled(x, y, vertical);
        setZoom(vertical > 0, px, py, true);
        return true;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        double px = panelX(x), py = panelY(y);
        if (!onGrid(px, py)) return super.mouseClicked(x, y, button);
        setFocused(null);
        if (button == 1) {
            if (routePoint != null) {
                routePoint = null;
                hover = null;
            } else if (zoom) {
                startPan(1, px, py);
            }
            return true;
        }
        if (button != 0) return false;
        if (tool == Tool.SELECT && beginHandleDrag(px, py)) return true;
        selectionOnClick = -1;
        Point point = cell(px, py);
        hover = point;
        switch (tool) {
            case SELECT -> {
                int symbolHit = hitSymbol(px, py);
                if (symbolHit >= 0) {
                    if (symbolHit == selected) selectionOnClick = hit(point, px, py, selected);
                    select(symbolHit);
                } else if (zoom && !hasShiftDown()) {
                    startPan(0, px, py);
                    return true;
                } else {
                    select(hit(point, px, py, selected));
                }
                if (selected >= 0) dragStart = point;
            }
            case ERASE -> {
                if (hitsMarker(px, py)) {
                    checkpoint();
                    marker = null;
                } else {
                    int index = hit(point, px, py, -1);
                    if (index >= 0) {
                        checkpoint();
                        features.remove(index);
                    }
                }
            }
            case MARKER -> {
                checkpoint();
                marker = point;
            }
            case SYMBOL, DOOR -> add(shape(point, point));
            case ROOM, CORRIDOR, STAIR -> dragStart = point;
            case ROUTE -> {
                if (routePoint == null) routePoint = point;
                else if (!routePoint.equals(point) && add(shape(routePoint, point))) routePoint = point;
            }
        }
        return true;
    }

    @Override
    public void mouseMoved(double x, double y) {
        double px = panelX(x), py = panelY(y);
        hover = onGrid(px, py) ? cell(px, py) : null;
        super.mouseMoved(x, y);
    }

    private double plotScale() { return GRID_SCALE * (zoom ? 2 : 1); }

    private double plotX(double x) { return (x - LEFT - panX) / plotScale(); }
    private double plotY(double y) { return (y - TOP - panY) / plotScale(); }

    private boolean hitsSymbol(Feature feature, double x, double y) {
        if (feature.kind() != Kind.SYMBOL) return false;
        var box = FloorPlanRenderer.symbolBounds(feature);
        double px = plotX(x), py = plotY(y);
        return px >= box.x() && px < box.x() + box.size() && py >= box.y() && py < box.y() + box.size();
    }

    private int hitSymbol(double x, double y) {
        if (selected >= 0 && hitsSymbol(features.get(selected), x, y)) return selected;
        for (int i = features.size() - 1; i >= 0; i--) {
            if (hitsSymbol(features.get(i), x, y)) return i;
        }
        return -1;
    }

    private boolean hitsMarker(double x, double y) {
        if (marker == null) return false;
        double px = (x - LEFT - panX) / plotScale();
        double py = (y - TOP - panY) / plotScale();
        int left = FloorPlanRenderer.markerStart(marker.x());
        int top = FloorPlanRenderer.markerStart(marker.y());
        int size = FloorPlanRenderer.MAP_MARKER_SIZE;
        return px >= left && px < left + size && py >= top && py < top + size;
    }

    private boolean beginHandleDrag(double x, double y) {
        if (selected >= 0 && features.get(selected).kind() == Kind.SYMBOL) {
            Feature feature = features.get(selected);
            var box = FloorPlanRenderer.symbolBounds(feature);
            double handleRadius = Math.min(3, (box.size() - 1) * plotScale() / 3);
            for (int corner = 0; corner < 4; corner++) {
                double dx = x - LEFT - panX - box.cornerX(corner) * plotScale();
                double dy = y - TOP - panY - box.cornerY(corner) * plotScale();
                if (Math.abs(dx) > handleRadius || Math.abs(dy) > handleRadius) continue;
                resizeCorner = corner;
                resizedSize = feature.symbolSize();
                resizeStartX = x;
                resizeStartY = y;
                return true;
            }
        }
        if (!hitsMarker(x, y)) return false;
        select(-1);
        markerSelected = true;
        markerDragStart = cell(x, y);
        hover = markerDragStart;
        return true;
    }

    private Point draggedMarker(Point end) {
        if (markerDragStart == null || end == null) return marker;
        return new Point(marker.x() + end.x() - markerDragStart.x(), marker.y() + end.y() - markerDragStart.y());
    }

    private Feature resizedSymbol(Feature feature) {
        return feature.style(feature.rgb(), feature.label(), feature.mark(), feature.vertical(), resizedSize);
    }

    private void startPan(int button, double x, double y) {
        dragStart = null;
        panButton = button;
        panMoved = false;
        lastX = x;
        lastY = y;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button == panButton) {
            double px = panelX(x), py = panelY(y);
            if (!panMoved && Math.abs(px - lastX) + Math.abs(py - lastY) < 2) return true;
            panMoved = true;
            panX += px - lastX;
            panY += py - lastY;
            lastX = px;
            lastY = py;
            clampPan();
            return true;
        }
        if (button == 0 && resizeCorner >= 0) {
            double dxPixels = (panelX(x) - resizeStartX) * ((resizeCorner & 1) == 0 ? -1 : 1);
            double dyPixels = (panelY(y) - resizeStartY) * ((resizeCorner & 2) == 0 ? -1 : 1);
            double change = Math.abs(dxPixels) >= Math.abs(dyPixels) ? dxPixels : dyPixels;
            resizedSize = net.minecraft.util.Mth.clamp(features.get(selected).symbolSize() + (int) Math.round(change / (2 * plotScale())), 1, 3);
            return true;
        }
        if (button == 0 && (dragStart != null || markerDragStart != null)) {
            hover = cell(panelX(x), panelY(y));
            return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (button == panButton) {
            panButton = -1;
            if (button == 0 && !panMoved && onGrid(panelX(x), panelY(y))) {
                double px = panelX(x), py = panelY(y);
                select(hit(cell(px, py), px, py, selected));
            }
            return true;
        }
        if (button == 0 && resizeCorner >= 0) {
            Feature old = features.get(selected);
            Feature next = resizedSymbol(old);
            resizeCorner = -1;
            if (!old.equals(next)) {
                checkpoint();
                features.set(selected, next);
                symbolSize = next.symbolSize();
            }
            return true;
        }
        if (button == 0 && markerDragStart != null) {
            Point next = draggedMarker(cell(panelX(x), panelY(y)));
            markerDragStart = null;
            if (!next.equals(marker)) {
                checkpoint();
                marker = next;
            }
            return true;
        }
        if (button == 0 && dragStart != null) {
            Point end = cell(panelX(x), panelY(y));
            if (tool == Tool.SELECT && selected >= 0) {
                Feature moved = moved(features.get(selected), end);
                if (!moved.equals(features.get(selected))) {
                    checkpoint();
                    features.set(selected, moved);
                } else if (dragStart.equals(end) && selectionOnClick >= 0) {
                    select(selectionOnClick);
                }
            } else if (tool == Tool.ROOM || tool == Tool.CORRIDOR || tool == Tool.STAIR) {
                if (add(shape(dragStart, end)) && tool == Tool.ROOM) {
                    tool = Tool.SELECT;
                    select(features.size() - 1);
                    if (featureInput != null) {
                        setFocused(featureInput);
                        featureInput.setFocused(true);
                    }
                }
            }
            dragStart = null;
            selectionOnClick = -1;
            return true;
        }
        return super.mouseReleased(x, y, button);
    }

    private Feature moved(Feature feature, Point end) {
        Point a = feature.start(), b = feature.end();
        int dx = net.minecraft.util.Mth.clamp(end.x() - dragStart.x(), -Math.min(a.x(), b.x()), GRID - 1 - Math.max(a.x(), b.x()));
        int dy = net.minecraft.util.Mth.clamp(end.y() - dragStart.y(), -Math.min(a.y(), b.y()), GRID - 1 - Math.max(a.y(), b.y()));
        return new Feature(feature.kind(), new Point(a.x() + dx, a.y() + dy), new Point(b.x() + dx, b.y() + dy),
                feature.rgb(), feature.label(), feature.mark(), feature.vertical(), feature.symbolSize());
    }

    private int hit(Point point, double x, double y, int after) {
        var matches = new ArrayList<Integer>();
        for (int i = features.size() - 1; i >= 0; i--) {
            Feature feature = features.get(i);
            if (feature.kind() == Kind.SYMBOL ? hitsSymbol(feature, x, y)
                    : feature.kind() != Kind.ROOM && contains(feature, point)) matches.add(i);
        }
        for (int i = features.size() - 1; i >= 0; i--) {
            Feature feature = features.get(i);
            if (feature.kind() == Kind.ROOM && contains(feature, point)) matches.add(i);
        }
        if (matches.isEmpty()) return -1;
        return matches.get((matches.indexOf(after) + 1) % matches.size());
    }

    private static boolean contains(Feature feature, Point point) {
        Point a = feature.start(), b = feature.end();
        if (feature.kind() == Kind.ROOM || feature.kind() == Kind.STAIR) return between(point.x(), a.x(), b.x()) && between(point.y(), a.y(), b.y());
        if (feature.kind() == Kind.DOOR) return Math.abs(point.x() - a.x()) <= 1 && Math.abs(point.y() - a.y()) <= 1;
        int radius = 1;
        return (Math.abs(point.y() - a.y()) <= radius && between(point.x(), a.x(), b.x()))
                || (Math.abs(point.x() - b.x()) <= radius && between(point.y(), a.y(), b.y()));
    }

    private static boolean between(int point, int a, int b) { return point >= Math.min(a, b) && point <= Math.max(a, b); }

    private void copy() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            new FloorPlanDesign(heading, floor, features, null, 0, 0).write(buf);
            byte[] bytes = new byte[buf.readableBytes()];
            buf.readBytes(bytes);
            minecraft.keyboardHandler.setClipboard(PREFIX + Base64.getEncoder().encodeToString(bytes));
            status = "copied";
        } finally {
            buf.release();
        }
    }

    private void paste() {
        String value = minecraft.keyboardHandler.getClipboard();
        status = "invalid";
        boolean legacy = value.startsWith(LEGACY_PREFIX);
        if ((!legacy && !value.startsWith(PREFIX)) || value.length() > 40_000) return;
        try {
            int prefixLength = legacy ? LEGACY_PREFIX.length() : PREFIX.length();
            var buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(Base64.getDecoder().decode(value.substring(prefixLength))));
            try {
                FloorPlanDesign copied = legacy ? FloorPlanDesign.readLegacy(buf) : FloorPlanDesign.read(buf);
                if (buf.isReadable()) return;
                checkpoint();
                apply(new FloorPlanDesign(copied.heading(), copied.floor(), copied.features(), marker, markerDirection, rotation));
                status = "pasted";
                rebuild();
            } finally {
                buf.release();
            }
        } catch (RuntimeException invalidClipboard) {
            status = "invalid";
        }
    }

    private static Component symbolName(Mark mark) {
        return Component.translatable("gui.signbuilder.signpost.mark." + mark.name().toLowerCase(Locale.ROOT));
    }

    @Override
    protected void drawContent(GuiGraphics graphics) {
        label(graphics, KEY + "heading", LEFT, 32, 160);
        label(graphics, KEY + "floor", RIGHT, 32, 170);
        if (zoom && tool == Tool.SELECT) label(graphics, KEY + "pan_hint", LEFT, 112, 170);
        Feature active = selected >= 0 ? features.get(selected) : null;
        Feature ghost = null;
        if (hover != null) {
            if (dragStart != null && tool == Tool.SELECT && active != null) ghost = moved(active, hover);
            else if (dragStart != null && tool.kind != null) ghost = shape(dragStart, hover);
            else if (routePoint != null) ghost = shape(routePoint, hover);
        }
        var design = design();
        if (resizeCorner >= 0 && active != null) {
            active = resizedSymbol(active);
            var updated = new ArrayList<>(features);
            updated.set(selected, active);
            design = new FloorPlanDesign(heading, floor, updated, marker, markerDirection, rotation);
        }
        if (markerDragStart != null) {
            design = new FloorPlanDesign(heading, floor, features, draggedMarker(hover), markerDirection, rotation);
        }
        SignBuilderUi.enableLocalScissor(graphics, LEFT, TOP, LEFT + SIZE, TOP + SIZE);
        var pose = graphics.pose();
        pose.pushPose();
        try {
            pose.translate(LEFT + panX, TOP + panY, 0);
            float scale = (float) GRID_SCALE * (zoom ? 2 : 1);
            pose.scale(scale, scale, 1);
            FloorPlanRenderer.editor(graphics, font, design, active, ghost, markerSelected, zoom);
        } finally {
            pose.popPose();
            graphics.popScissor();
        }
        label(graphics, KEY + "preview", RIGHT, 119, 100);
        SignBuilderUi.drawInset(graphics, RIGHT, 131, 176, 131, false);
        FloorPlanRenderer.preview(graphics, font, design, RIGHT + 2, 133, 172);
        if (tool == Tool.MARKER) label(graphics, KEY + "marker_direction", RIGHT, 272, 170);
        else {
            Kind kind = active != null ? active.kind() : tool.kind;
            if (hasName(kind)) label(graphics, KEY + labelKey(kind), RIGHT, 266, 170);
        }
        if (status != null) label(graphics, KEY + status, RIGHT, 319, 170);
        else if (active != null && active.kind() == Kind.SYMBOL) label(graphics, KEY + "resize_hint", RIGHT, 319, 170);
    }

    private final class SymbolPicker extends SignDisplayEditor {
        SymbolPicker() { super(name("choose_symbol"), 203); }

        @Override
        protected void controls() {
            int index = 0;
            for (Mark mark : Mark.values()) {
                if (!mark.isSymbol() || mark == Mark.NONE || mark == Mark.STAIRS) continue;
                Component hint = symbolName(mark);
                int x = 12 + index % 7 * 49, y = 46 + index / 7 * 25;
                var control = new SignBuilderUi.ActionButton(x, y, 46, 22, hint, false, () -> {
                    symbol = mark;
                    applyStyle();
                }) {
                    @Override
                    protected void renderWidget(GuiGraphics graphics, int mx, int my, float delta) {
                        boolean chosen = mark == symbol;
                        SignBuilderUi.drawControl(graphics, getX(), getY(), width, height,
                                chosen ? SignBuilderUi.ACCENT : SignBuilderUi.BORDER, chosen, isHoveredOrFocused(), true);
                        graphics.pose().pushPose();
                        graphics.pose().translate(getX() + width / 2F, getY() + height / 2F - 1, 0);
                        graphics.pose().scale(1.55F, 1.55F, 1);
                        var icon = SignpostSymbols.icon(mark);
                        graphics.drawCenteredString(font, icon, 0, -4, SignBuilderUi.TEXT);
                        graphics.pose().popPose();
                    }
                };
                control.setTooltip(com.boran.signbuilder.client.gui.components.Tooltip.create(hint));
                addRenderableWidget(control);
                index++;
            }
            for (int size = 1; size <= 3; size++) {
                int value = size;
                Component amount = Component.literal(Integer.toString(size));
                choice(119 + (size - 1) * 36, 154, 33, amount, name("symbol_size"), () -> symbolSize == value, () -> {
                    symbolSize = value;
                    applyStyle();
                });
            }
            button(12, 177, 340, "gui.done", true, this::onClose);
        }

        @Override
        protected void drawContent(GuiGraphics graphics) {
            SignBuilderUi.drawNativeText(graphics, font, symbolName(symbol), 12, 32, 340, SignBuilderUi.TEXT);
            label(graphics, KEY + "symbol_size", 12, 159, 105);
        }

        @Override public void onClose() { minecraft.setScreen(FloorPlanScreen.this); }
    }
}
