package com.boran.signbuilder.client.screen;

import com.boran.signbuilder.util.LcdDocument;
import com.boran.signbuilder.block.entity.LcdTextFormatter;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Style;
import net.minecraft.util.StringDecomposer;
import com.boran.signbuilder.client.gui.GuiGraphics;
import com.boran.signbuilder.client.gui.GuiEditBox;
import com.boran.signbuilder.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Pattern;

final class LcdDocumentScreen extends com.boran.signbuilder.client.gui.GuiScreen {
    private static final int WIDTH = 446;
    private static final int TOOLS_X = 307;
    private static final int TOOLS_WIDTH = 127;
    private static final int ROW_Y = 56;
    private static final int ROW_HEIGHT = 22;
    private static final int ROW_RIGHT = 293;
    private static final int TEXT_X = 44;
    private static final int CLOSE_X = 273;
    private static final int HEIGHT = 268;
    private static final int VISIBLE_ROWS = 7;
    private static final String KEY = "gui.signbuilder.lcd.document.";
    private static final String[] VARIABLES = {"time", "weather", "player", "day", "online", "coords", "biome", "moon", "fps", "health"};
    private static final String COLOR_CODES = "0123456789abcdef";
    private static final Pattern INLINE_COLOR = Pattern.compile("&&|&#([0-9a-fA-F]{6})|<#([0-9a-fA-F]{6})>|&([0-9a-fk-or])",
            Pattern.CASE_INSENSITIVE);
    private static final String[] CORNERS = {"tl", "tr", "bl", "br"};
    private static final String[] WIDGETS = {"none", "time", "weather", "player", "day", "online", "coords", "biome",
            "moon", "fps", "health", "storage"};
    private static final String[] ALIGNMENTS = {"inherit", "left", "center", "right"};

    private final Screen parent;
    record Result(List<String> lines, int[] styles, int selected, int speed, int[] corners) {}

    private final Consumer<Result> apply;
    private final int[] corners;
    private int speed;
    private int customColor;
    private boolean showingCorners;
    private int dragSource = -1;
    private int dragTarget = -1;
    private boolean restoreTextFocus;
    private int restoredCursor = -1;
    private final List<String> lines;
    private final List<Integer> styles = new ArrayList<>();
    private final GuiEditBox[] fields = new GuiEditBox[VISIBLE_ROWS];
    private SignBuilderUi.Viewport viewport;
    private int first;
    private int selected;

    LcdDocumentScreen(Screen parent, List<String> lines, int[] styles, int selected, int speed, int color,
                      int[] corners, Consumer<Result> apply) {
        super(Component.translatable(KEY + "title"));
        this.parent = parent;
        this.apply = apply;
        this.speed = speed;
        this.customColor = color & 0xFFFFFF;
        this.corners = corners.clone();
        this.lines = new ArrayList<>(lines);
        for (int i = 0; i < lines.size(); i++) this.styles.add(i < styles.length ? styles[i] : 0);
        this.selected = net.minecraft.util.Mth.clamp(selected, 0, lines.size() - 1);
        first = pageStart(this.selected);
    }

    @Override
    protected void init() {
        viewport = SignBuilderUi.Viewport.fit(width, height, WIDTH, HEIGHT);
        Arrays.fill(fields, null);
        for (int slot = 0; slot < VISIBLE_ROWS; slot++) {
            int index = first + slot;
            if (index >= lines.size()) break;
            int y = ROW_Y + slot * ROW_HEIGHT;
            var field = new GuiEditBox(font, TEXT_X, y, CLOSE_X - TEXT_X - 4, 18, Component.translatable(KEY + "line", index + 1));
            field.setMaxLength(LcdDocument.MAX_LINE_LENGTH);
            field.setValue(lines.get(index));
            applyInlineColors(field, index, lines.get(index));
            field.setResponder(value -> {
                lines.set(index, value);
                applyInlineColors(field, index, value);
            });
            fields[slot] = addRenderableWidget(field);
            var close = action(CLOSE_X, y, 17, Component.literal("\u00D7"), false, () -> removeLine(index), 18);
            close.setTooltip(Tooltip.create(msg("remove")));
        }
        action(15, 33, 99, msg("add"), false, this::addLine).active = lines.size() < LcdDocument.MAX_LINES;
        action(232, 33, 25, Component.literal("<"), false, () -> scroll(-1)).active = first > 0;
        action(262, 33, 25, Component.literal(">"), false, () -> scroll(1)).active = first + VISIBLE_ROWS < lines.size();

        if (showingCorners) initCorners();
        else initFormatting();

        action(15, 242, 105, Component.translatable("gui.signbuilder.lcd.cancel"), false, this::onClose);
        action(140, 242, 147, showingCorners ? msg("row_tools") : msg("corners"), showingCorners, () -> {
            showingCorners = !showingCorners;
            rebuildWidgets();
        });
        action(TOOLS_X, 242, TOOLS_WIDTH, Component.translatable("gui.signbuilder.color_picker.done"), true, () -> {
            apply.accept(new Result(List.copyOf(lines), styles.stream().mapToInt(Integer::intValue).toArray(),
                    selected, speed, corners.clone()));
            onClose();
        });
        GuiEditBox field = fields[selected - first];
        if (field != null) {
            setInitialFocus(field);
            if (restoredCursor >= 0) field.moveCursorTo(restoredCursor);
        }
        restoredCursor = -1;
    }

    private void initCorners() {
        for (int i = 0; i < corners.length; i++) {
            int index = i;
            int type = corners[i];
            action(TOOLS_X, 65 + i * 41, TOOLS_WIDTH, Component.translatable("gui.signbuilder.lcd.widget." + WIDGETS[type]),
                    type != 0, () -> {
                corners[index] = (corners[index] + 1) % LcdTextFormatter.WIDGET_COUNT;
                rebuildWidgets();
            }).setTooltip(Tooltip.create(Component.translatable("gui.signbuilder.lcd.corner_tooltip",
                    Component.translatable("gui.signbuilder.lcd.corner." + CORNERS[i]))));
        }
    }

    private void initFormatting() {
        int style = styles.get(selected);
        action(TOOLS_X, 54, 61, msg("body"), !LcdDocument.heading(style), () -> setRole(false));
        action(TOOLS_X + 65, 54, 62, msg("heading"), LcdDocument.heading(style), () -> setRole(true));
        var alignment = action(TOOLS_X, 73, TOOLS_WIDTH, msg(ALIGNMENTS[LcdDocument.alignment(style) + 1]), false, () -> {
            int current = styles.get(selected);
            int next = (LcdDocument.alignment(current) + 2) % 4 - 1;
            styles.set(selected, LcdDocument.style(LcdDocument.effects(current), LcdDocument.heading(current), next));
            rebuildWidgets();
        });
        alignment.setTooltip(Tooltip.create(msg("alignment")));

        action(TOOLS_X, 92, TOOLS_WIDTH, Component.translatable("gui.signbuilder.lcd.effects.edit"), false, () -> {
            int index = selected;
            int entry = styles.get(index);
            minecraft.setScreen(new LcdTextEffectScreen(this, LcdDocument.effects(entry), speed, (effects, rate) -> {
                styles.set(index, LcdDocument.style(effects, LcdDocument.heading(entry), LcdDocument.alignment(entry)));
                speed = rate;
            }));
        });

        String[] format = {"bold", "italic", "underline", "reset"};
        String[] labels = {"B", "I", "U", "R"};
        String[] tags = {"&l", "&o", "&n", "&r"};
        for (int i = 0; i < tags.length; i++) {
            String tag = tags[i];
            action(TOOLS_X + i * 32, 112, 30, Component.literal(labels[i]), false, () -> insertFormat(tag)).setTooltip(
                    Tooltip.create(Component.translatable("gui.signbuilder.lcd.format." + format[i])));
        }

        for (int i = 0; i < COLOR_CODES.length(); i++) {
            char code = COLOR_CODES.charAt(i);
            String tag = "&" + code;
            int ink = ChatFormatting.getByCode(code).getColor();
            action(TOOLS_X + i % 8 * 16, 132 + i / 8 * 15, 15,
                    Component.literal("\u25A0").withStyle(textStyle -> textStyle.withColor(ink)), false, () -> insertFormat(tag), 14).setTooltip(
                    Tooltip.create(Component.translatable("gui.signbuilder.lcd.color_code_insert", tag)));
        }
        action(TOOLS_X, 164, TOOLS_WIDTH, Component.translatable("gui.signbuilder.lcd.art.custom_color"), false, () ->
                minecraft.setScreen(new ColorPickerScreen(customColor, this, rgb -> {
                    customColor = rgb;
                    insertFormat("&#" + HexFormat.of().toHexDigits(rgb & 0xFFFFFF, 6));
                })));

        for (int i = 0; i < VARIABLES.length; i++) {
            String id = VARIABLES[i];
            String key = "gui.signbuilder.lcd.var." + id;
            action(TOOLS_X + i % 2 * 64, 182 + i / 2 * 11, 63,
                    Component.translatable(key), false, () -> insert("{" + id + "}"), 11).setTooltip(
                    Tooltip.create(Component.translatable(key + ".tooltip")));
        }
    }

    private void applyInlineColors(GuiEditBox field, int index, String value) {
        Style base = Style.EMPTY.withColor(LcdDocument.heading(styles.get(index)) ? 0xFFDE9B : SignBuilderUi.TEXT & 0xFFFFFF);
        Style tagStyle = Style.EMPTY.withColor(SignBuilderUi.MUTED & 0xFFFFFF);
        Style[] colors = new Style[value.length()];
        Style current = base;
        var tokens = INLINE_COLOR.matcher(value);
        int offset = 0;
        while (tokens.find()) {
            Arrays.fill(colors, offset, tokens.start(), current);
            if (tokens.group().equals("&&")) {
                Arrays.fill(colors, tokens.start(), tokens.end(), current);
            } else {
                String hex = tokens.group(1) != null ? tokens.group(1) : tokens.group(2);
                if (hex != null) {
                    current = base.withColor(Integer.parseInt(hex, 16));
                } else {
                    ChatFormatting format = ChatFormatting.getByCode(Character.toLowerCase(tokens.group(3).charAt(0)));
                    if (format == ChatFormatting.RESET) current = base;
                    else if (format != null && format.isColor()) current = base.withColor(format);
                }
                Arrays.fill(colors, tokens.start(), tokens.end(), tagStyle);
            }
            offset = tokens.end();
        }
        Arrays.fill(colors, offset, colors.length, current);
        field.setFormatter((part, start) -> sink -> StringDecomposer.iterate(part, base,
                (local, ignored, ch) -> sink.accept(local, start + local < colors.length ? colors[start + local] : base, ch)));
    }

    private Component msg(String key) { return Component.translatable(KEY + key); }

    private SignBuilderUi.NativeButton action(int x, int y, int w, Component text, boolean active, Runnable run) {
        return action(x, y, w, text, active, run, 16);
    }

    private SignBuilderUi.NativeButton action(int x, int y, int w, Component text, boolean active, Runnable run, int h) {
        return addRenderableWidget(new SignBuilderUi.NativeButton(x, y, w, h, text, active, run));
    }

    private void addLine() {
        if (lines.size() >= LcdDocument.MAX_LINES) return;
        lines.add(++selected, "");
        styles.add(selected, 0);
        keepVisible();
    }

    private void removeLine(int index) {
        if (lines.size() == 1) {
            lines.set(0, "");
            styles.set(0, 0);
        } else {
            lines.remove(index);
            styles.remove(index);
            selected = Math.min(selected - (index < selected ? 1 : 0), lines.size() - 1);
        }
        keepVisible();
    }

    private static int pageStart(int line) {
        return line / VISIBLE_ROWS * VISIBLE_ROWS;
    }

    private void keepVisible() {
        first = pageStart(selected);
        rebuildWidgets();
    }

    private void scroll(int pages) {
        first = net.minecraft.util.Mth.clamp(first + pages * VISIBLE_ROWS, 0, pageStart(lines.size() - 1));
        selected = net.minecraft.util.Mth.clamp(selected, first, Math.min(first + VISIBLE_ROWS, lines.size()) - 1);
        rebuildWidgets();
    }

    private void setRole(boolean heading) {
        int current = styles.get(selected);
        styles.set(selected, LcdDocument.style(LcdDocument.effects(current), heading, LcdDocument.alignment(current)));
        rebuildWidgets();
    }

    private void insert(String tag) {
        GuiEditBox field = fields[selected - first];
        if (field != null) {
            field.insertText(tag);
            setFocused(field);
            restoreTextFocus = true;
        }
    }

    private void insertFormat(String tag) {
        GuiEditBox field = fields[selected - first];
        String marked = field.getHighlighted();
        String replacement = marked.isEmpty() ? tag : tag + marked + "&r";
        if (field.getValue().length() - marked.length() + replacement.length() <= LcdDocument.MAX_LINE_LENGTH) {
            insert(replacement);
            if (minecraft.screen != this) restoredCursor = field.getCursorPosition();
        }
    }

    private boolean pasteParagraphs() {
        GuiEditBox field = fields[selected - first];
        if (field == null || !field.isFocused()) return false;
        List<String> pasted = LcdDocument.split(minecraft.keyboardHandler.getClipboard());
        if (pasted.size() < 2) return false;
        int count = Math.min(pasted.size(), LcdDocument.MAX_LINES - lines.size() + 1);
        if (count < 2) return true;
        field.insertText("");
        int cursor = field.getCursorPosition();
        String remaining = field.getValue();
        lines.set(selected, LcdDocument.limitLine(remaining.substring(0, cursor) + net.minecraft.SharedConstants.filterText(pasted.get(0))));
        for (int i = 1; i < count; i++) {
            String line = net.minecraft.SharedConstants.filterText(pasted.get(i));
            if (i == count - 1) line += remaining.substring(cursor);
            lines.add(selected + i, LcdDocument.limitLine(line));
            styles.add(selected + i, 0);
        }
        selected += count - 1;
        keepVisible();
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE && dragSource >= 0) {
            dragSource = dragTarget = -1;
            return true;
        }
        if (isPaste(key) && pasteParagraphs()) return true;
        if (key == GLFW.GLFW_KEY_TAB && getFocused() instanceof GuiEditBox) {
            int target = selected + (hasShiftDown() ? -1 : 1);
            if (target >= 0 && target < lines.size()) {
                selected = target;
                keepVisible();
                return true;
            }
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            addLine();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        double localX = viewport.x(x);
        double localY = viewport.y(y);
        int row = (int) Math.floor((localY - ROW_Y) / ROW_HEIGHT);
        if (button == 0 && localX >= 15 && localX < CLOSE_X && row >= 0 && row < VISIBLE_ROWS && fields[row] != null) {
            int index = first + row;
            if (selected != index) {
                selected = index;
                rebuildWidgets();
            }
            if (localX < TEXT_X) {
                dragSource = index;
                dragTarget = index;
                return true;
            }
        }
        restoreTextFocus = false;
        boolean handled = super.mouseClicked(localX, localY, button);
        if (restoreTextFocus && minecraft.screen == this) setFocused(fields[selected - first]);
        return handled;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        double localX = viewport.x(x);
        double localY = viewport.y(y);
        if (button == 0 && dragSource >= 0) {
            updateDropTarget(localX, localY);
            int source = dragSource;
            int target = dragTarget;
            dragSource = dragTarget = -1;
            if (target >= 0 && source != target && source + 1 != target) {
                String moved = lines.remove(source);
                int style = styles.remove(source);
                int destination = target > source ? target - 1 : target;
                lines.add(destination, moved);
                styles.add(destination, style);
                selected = destination;
                keepVisible();
            }
            return true;
        }
        return super.mouseReleased(localX, localY, button);
    }

    private void updateDropTarget(double x, double y) {
        if (x < 12 || x >= ROW_RIGHT || y < ROW_Y - 4 || y > ROW_Y + VISIBLE_ROWS * ROW_HEIGHT) {
            dragTarget = -1;
            return;
        }
        int slot = (int) Math.floor((y - ROW_Y + ROW_HEIGHT / 2.0) / ROW_HEIGHT);
        dragTarget = net.minecraft.util.Mth.clamp(first + slot, first, Math.min(first + VISIBLE_ROWS, lines.size()));
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button == 0 && dragSource >= 0) {
            updateDropTarget(viewport.x(x), viewport.y(y));
            return true;
        }
        return super.mouseDragged(viewport.x(x), viewport.y(y), button, dx / viewport.scale(), dy / viewport.scale());
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dy) {
        if (dy == 0 || viewport.x(x) >= ROW_RIGHT || lines.size() <= VISIBLE_ROWS) return false;
        scroll(dy > 0 ? -1 : 1);
        if (dragSource >= 0) updateDropTarget(viewport.x(x), viewport.y(y));
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics graphics) {
        // The background blur must precede the paper and its fields.
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.renderBackground(graphics);
        viewport.push(graphics);
        try {
            SignBuilderUi.drawPanel(graphics, 0, 0, WIDTH, HEIGHT);
            SignBuilderUi.drawNativeHeader(graphics, font, 1, 1, WIDTH - 2, 24, title,
                    Component.literal(lines.size() + " / " + LcdDocument.MAX_LINES), SignBuilderUi.SCREEN_ACCENT);
            SignBuilderUi.drawInset(graphics, 12, 52, ROW_RIGHT - 12, 160, false);
            SignBuilderUi.drawInset(graphics, 301, 30, 139, 207, false);
            Component toolsTitle = showingCorners ? msg("corners") : Component.translatable(KEY + "line", selected + 1);
            SignBuilderUi.drawNativeText(graphics, font, toolsTitle, TOOLS_X, 38, TOOLS_WIDTH, SignBuilderUi.SCREEN_ACCENT);
            if (showingCorners) {
                for (int i = 0; i < corners.length; i++) {
                    SignBuilderUi.drawNativeText(graphics, font, Component.translatable("gui.signbuilder.lcd.corner." + CORNERS[i]),
                            TOOLS_X, 54 + i * 41, TOOLS_WIDTH, SignBuilderUi.MUTED);
                }
            }
            int mouseLocalX = (int) Math.floor(viewport.x(mouseX));
            int mouseLocalY = (int) Math.floor(viewport.y(mouseY));
            for (int slot = 0; slot < VISIBLE_ROWS && fields[slot] != null; slot++) {
                int index = first + slot;
                int y = ROW_Y + slot * ROW_HEIGHT;
                boolean active = index == selected;
                if (active) {
                    graphics.fill(14, y - 1, ROW_RIGHT - 1, y + 19, 0xFF203B47);
                    graphics.renderOutline(14, y - 1, ROW_RIGHT - 15, 20, SignBuilderUi.SCREEN_ACCENT);
                }
                int grip = active || (mouseLocalX >= 15 && mouseLocalX < TEXT_X && mouseLocalY >= y && mouseLocalY < y + 18)
                        ? SignBuilderUi.SCREEN_ACCENT : SignBuilderUi.MUTED;
                for (int dot = 0; dot < 3; dot++) {
                    graphics.fill(18, y + 5 + dot * 3, 19, y + 6 + dot * 3, grip);
                    graphics.fill(21, y + 5 + dot * 3, 22, y + 6 + dot * 3, grip);
                }
                SignBuilderUi.drawNativeControlLabel(graphics, font, Component.literal(Integer.toString(index + 1)),
                        23, y, 19, 18, grip);
            }
            int pageCount = pageStart(lines.size() - 1) / VISIBLE_ROWS + 1;
            SignBuilderUi.drawNativeControlLabel(graphics, font,
                    Component.literal((first / VISIBLE_ROWS + 1) + " / " + pageCount), 159, 33, 68, 16, SignBuilderUi.MUTED);
            SignBuilderUi.drawNativeText(graphics, font, msg("drag_hint"), 15, 220, 278, SignBuilderUi.MUTED);
            super.render(graphics, mouseLocalX, mouseLocalY, delta);
            if (dragSource >= 0 && dragTarget >= 0) {
                int lineY = ROW_Y - 3 + (dragTarget - first) * ROW_HEIGHT;
                graphics.fill(15, lineY, ROW_RIGHT - 2, lineY + 2, SignBuilderUi.SCREEN_ACCENT);
            }
        } finally {
            graphics.pose().popPose();
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
