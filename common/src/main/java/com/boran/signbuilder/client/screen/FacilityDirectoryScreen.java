package com.boran.signbuilder.client.screen;

import com.boran.signbuilder.block.FacilityDirectoryBlock;
import com.boran.signbuilder.block.entity.FacilityDirectoryDesign;
import com.boran.signbuilder.block.entity.FacilityDirectoryDesign.Arrow;
import com.boran.signbuilder.block.entity.FacilityDirectoryDesign.Row;
import com.boran.signbuilder.block.entity.FacilityDirectoryEntity;
import com.boran.signbuilder.block.entity.SignpostArmEntity.Mark;
import com.boran.signbuilder.client.SignpostSymbols;
import com.boran.signbuilder.client.render.FacilityDirectoryRenderer;
import com.boran.signbuilder.network.SignDisplayPackets;
import dev.architectury.networking.NetworkManager;
import io.netty.buffer.Unpooled;
import com.boran.signbuilder.client.gui.GuiGraphics;
import com.boran.signbuilder.client.gui.components.Tooltip;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Base64;
import java.util.Locale;

public final class FacilityDirectoryScreen extends SignDisplayEditor {
    private static final String KEY = "gui.signbuilder.facility_directory.";
    private static final String PREFIX = "signbuilder:directory:1:";
    private static final int LIST_Y = 136;
    private static final int ROW_STEP = 18;

    private final FacilityDirectoryEntity directory;
    private final ArrayList<Row> rows;
    private String heading;
    private String location;
    private boolean tall;
    private int selected;
    private int dragFrom = -1;
    private int dropAt = -1;
    private String status;

    public FacilityDirectoryScreen(FacilityDirectoryEntity directory) {
        super(Component.translatable("block.signbuilder.facility_directory"), 378);
        this.directory = directory;
        var design = directory.design();
        heading = design.title();
        location = design.location();
        rows = new ArrayList<>(design.rows());
        tall = directory.getBlockState().getValue(FacilityDirectoryBlock.PART).tall();
        selected = rows.isEmpty() ? -1 : 0;
    }

    private FacilityDirectoryDesign design() {
        return new FacilityDirectoryDesign(heading, location, rows);
    }

    private static Component name(String key) { return Component.translatable(KEY + key); }

    @Override
    protected void controls() {
        input(12, 45, 170, KEY + "heading", heading, FacilityDirectoryDesign.TITLE_LIMIT, value -> heading = value);
        input(12, 78, 170, KEY + "location", location, FacilityDirectoryDesign.LOCATION_LIMIT, value -> location = value);
        layoutButton(12, false, "horizontal");
        layoutButton(98, true, "vertical");
        for (int i = 0; i < rows.size(); i++) rowControls(i);
        if (rows.size() < FacilityDirectoryDesign.MAX_ROWS) {
            button(12, 284, 83, KEY + "add", false, () -> append(Row.EMPTY));
            if (selected >= 0) button(98, 284, 84, KEY + "duplicate", false, () -> append(rows.get(selected)));
        }
        button(12, 306, 83, KEY + "copy", false, this::copy);
        button(98, 306, 84, KEY + "paste", false, this::paste);
        button(12, 351, 170, "gui.cancel", false, this::onClose);
        button(194, 351, 170, "gui.signbuilder.blueprint.save", true, this::save);
        if (selected < 0) return;

        Row row = rows.get(selected);
        input(194, 202, 170, KEY + "target", row.target(), FacilityDirectoryDesign.TARGET_LIMIT, value -> {
            Row current = rows.get(selected);
            replace(new Row(value, current.floor(), current.symbol(), current.arrow(), current.route()));
        });
        input(194, 237, 170, KEY + "floor", row.floor(), FacilityDirectoryDesign.FLOOR_LIMIT, value -> {
            Row current = rows.get(selected);
            replace(new Row(current.target(), value, current.symbol(), current.arrow(), current.route()));
        });
        for (Arrow arrow : Arrow.values()) {
            choice(194 + arrow.ordinal() * 34, 272, 32, FacilityDirectoryRenderer.arrow(arrow),
                    name("arrow." + arrow.name().toLowerCase(Locale.ROOT)), () -> rows.get(selected).arrow() == arrow, () -> {
                        Row current = rows.get(selected);
                        replace(new Row(current.target(), current.floor(), current.symbol(), arrow, current.route()));
                    });
        }
        var iconLabel = Component.translatable(KEY + "symbol", symbolName(row.symbol()));
        choice(194, 295, 140, iconLabel, iconLabel, () -> row.symbol() != Mark.NONE,
                () -> minecraft.setScreen(new SymbolPicker()));
        choice(340, 295, 24, Component.literal("×"), name("no_route"),
                () -> rows.get(selected).route() == Row.NO_ROUTE, () -> changeRoute(Row.NO_ROUTE));
        colors(194, 330, () -> rows.get(selected).route(), this::changeRoute);
    }

    private void layoutButton(int x, boolean vertical, String key) {
        Component label = name(key);
        choice(x, 102, 84, label, label, () -> tall == vertical, () -> {
            tall = vertical;
            status = null;
        });
    }

    private void rowControls(int row) {
        int y = LIST_Y + row * ROW_STEP;
        choice(12, y, 18, Component.literal("≡"), name("drag"), () -> dragFrom == row, () -> {
            dragFrom = row;
            dropAt = row;
        });
        var selectRow = new SignBuilderUi.ActionButton(32, y, 128, 17, name("select_row"), false, () -> {
            selected = row;
            rebuild();
        }) {
            @Override
            protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
                boolean chosen = selected == row;
                SignBuilderUi.drawControl(graphics, getX(), getY(), width, height,
                        chosen ? SignBuilderUi.ACCENT : SignBuilderUi.BORDER, chosen, isHoveredOrFocused(), true);
                Row entry = rows.get(row);
                Component target = entry.target().isBlank() ? name("untitled") : Component.literal(entry.target());
                graphics.fill(getX() + 3, getY() + 3, getX() + 6, (getY() + getHeight()) - 3,
                        entry.route() == Row.NO_ROUTE ? SignBuilderUi.BORDER : 0xFF000000 | entry.route());
                SignBuilderUi.drawNativeText(graphics, font, Component.literal((row + 1) + "  ").append(target),
                        getX() + 10, getY() + 4, width - 13, SignBuilderUi.TEXT);
            }
        };
        selectRow.setTooltip(Tooltip.create(name("select_row")));
        addRenderableWidget(selectRow);
        choice(162, y, 20, Component.literal("×"), name("remove"), () -> false, () -> {
            rows.remove(row);
            if (row < selected) selected--;
            selected = Math.min(selected, rows.size() - 1);
            rebuild();
        });
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button != 0 || dragFrom < 0) return super.mouseDragged(x, y, button, dx, dy);
        dropAt = net.minecraft.util.Mth.clamp((int) Math.floor((panelY(y) - LIST_Y) / ROW_STEP), 0, rows.size() - 1);
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (button != 0 || dragFrom < 0) return super.mouseReleased(x, y, button);
        super.mouseReleased(x, y, button);
        if (dragFrom != dropAt) {
            Row moved = rows.remove(dragFrom);
            rows.add(dropAt, moved);
        }
        selected = dropAt;
        dragFrom = dropAt = -1;
        rebuild();
        return true;
    }

    private void append(Row row) {
        selected++;
        rows.add(selected, row);
        rebuild();
    }

    private void replace(Row row) { rows.set(selected, row); }

    private void changeRoute(int color) {
        Row current = rows.get(selected);
        replace(new Row(current.target(), current.floor(), current.symbol(), current.arrow(), color));
    }

    private void save() {
        var state = directory.getBlockState();
        if (state.getBlock() instanceof FacilityDirectoryBlock block
                && !block.canSetLayout(directory.getLevel(), directory.getBlockPos(), state, minecraft.player, tall)) {
            status = "needs_wall";
            return;
        }
        com.boran.signbuilder.network.ModMessages.sendToServer(new SignDisplayPackets.Directory(directory.getBlockPos(), tall, design()));
        onClose();
    }

    private void copy() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buf.writeBoolean(tall);
            design().write(buf);
            byte[] bytes = new byte[buf.readableBytes()];
            buf.readBytes(bytes);
            minecraft.keyboardHandler.setClipboard(PREFIX + Base64.getEncoder().encodeToString(bytes));
            status = "copied";
        } finally {
            buf.release();
        }
    }

    private void paste() {
        String code = minecraft.keyboardHandler.getClipboard();
        status = "invalid_clipboard";
        if (!code.startsWith(PREFIX) || code.length() > 8192) return;
        try {
            var buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(Base64.getDecoder().decode(code.substring(PREFIX.length()))));
            try {
                boolean vertical = buf.readBoolean();
                var template = FacilityDirectoryDesign.read(buf);
                if (buf.isReadable()) return;
                tall = vertical;
                heading = template.title();
                location = template.location();
                rows.clear();
                rows.addAll(template.rows());
                selected = rows.isEmpty() ? -1 : 0;
                status = "pasted";
                rebuild();
            } finally {
                buf.release();
            }
        } catch (RuntimeException invalidClipboard) {
            status = "invalid_clipboard";
        }
    }

    private static Component symbolName(Mark mark) {
        return Component.translatable("gui.signbuilder.signpost.mark." + mark.name().toLowerCase(Locale.ROOT));
    }

    @Override
    protected void drawContent(GuiGraphics graphics) {
        label(graphics, KEY + "heading", 12, 33, 170);
        label(graphics, KEY + "location", 12, 66, 170);
        SignBuilderUi.drawNativeText(graphics, font, Component.translatable(KEY + "rows", rows.size(), FacilityDirectoryDesign.MAX_ROWS),
                12, 124, 170, SignBuilderUi.TEXT);
        label(graphics, KEY + "preview", 194, 33, 170);
        SignBuilderUi.drawInset(graphics, 194, 45, 170, 135, false);
        FacilityDirectoryRenderer.preview(graphics, font, design(), tall, 198, 49, 162, 127);
        if (selected < 0) {
            label(graphics, KEY + "empty", 194, 191, 170);
        } else {
            label(graphics, KEY + "target", 194, 190, 170);
            label(graphics, KEY + "floor", 194, 225, 170);
            label(graphics, KEY + "direction", 194, 260, 170);
            label(graphics, KEY + "route", 194, 318, 170);
        }
        if (dropAt >= 0 && dropAt != dragFrom) {
            int line = LIST_Y + (dropAt > dragFrom ? dropAt + 1 : dropAt) * ROW_STEP;
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 20);
            graphics.fill(12, line - 1, 182, line + 1, SignBuilderUi.ACCENT);
            graphics.pose().popPose();
        }
        if (status != null) label(graphics, KEY + status, 12, 333, 170);
    }

    private final class SymbolPicker extends SignDisplayEditor {
        SymbolPicker() { super(name("choose_symbol"), 134); }

        @Override
        protected void controls() {
            int index = 0;
            for (Mark mark : Mark.values()) {
                if (!mark.isSymbol()) continue;
                Component option = symbolName(mark);
                choice(12 + index % 9 * 38, 34 + index / 9 * 22, 34, SignpostSymbols.icon(mark), option,
                        () -> rows.get(selected).symbol() == mark, () -> {
                            Row row = rows.get(selected);
                            replace(new Row(row.target(), row.floor(), mark, row.arrow(), row.route()));
                            onClose();
                        });
                index++;
            }
            button(12, 106, 170, "gui.cancel", false, this::onClose);
        }

        @Override protected void drawContent(GuiGraphics graphics) {}
        @Override public void onClose() { minecraft.setScreen(FacilityDirectoryScreen.this); }
    }
}
