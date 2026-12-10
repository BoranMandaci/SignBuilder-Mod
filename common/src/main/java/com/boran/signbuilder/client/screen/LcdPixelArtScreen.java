package com.boran.signbuilder.client.screen;

import com.boran.signbuilder.util.LcdPixelArt;
import net.minecraft.client.Minecraft;
import com.boran.signbuilder.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import com.boran.signbuilder.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.item.DyeColor;

import java.util.Arrays;
import java.util.function.Consumer;

final class LcdPixelArtScreen extends com.boran.signbuilder.client.gui.GuiScreen {
    private static final int PANEL_WIDTH = 370;
    private static final int PANEL_HEIGHT = 246;
    private static final int TILE = LcdPixelArt.TILE_SIZE;
    private static final int CANVAS_WIDTH = 224;
    private static final int CANVAS_HEIGHT = 160;
    private static final String KEY = "gui.signbuilder.lcd.art.";
    private static final ResourceLocation CANVAS_TEXTURE = new ResourceLocation("signbuilder", "editor_canvas");
    private static final int CHECKER_LIGHT = 0xFF283442;
    private static final int CHECKER_DARK = 0xFF202B37;

    private final Screen parent;
    private final Consumer<LcdPixelArt> apply;
    private final boolean singleCanvas;
    private final int blocksWide;
    private final int blocksHigh;
    private final int stride;
    private final int cell;
    private final int columns;
    private final int rows;
    private final int canvasX;
    private final int canvasY;
    private SignBuilderUi.Viewport viewport;
    private int[] pixels;
    private DynamicTexture canvasTexture;
    private boolean canvasDirty = true;
    private int color = 0xFFFFFFFF;
    private boolean erasing;
    private boolean rightErasing;
    private int brushRadius;
    private int tileX;
    private int tileY;

    LcdPixelArtScreen(Screen parent, int width, int height, LcdPixelArt art, Consumer<LcdPixelArt> apply) {
        this(parent, width, height, art, apply, false);
    }

    LcdPixelArtScreen(Screen parent, int width, int height, LcdPixelArt art, Consumer<LcdPixelArt> apply, boolean singleCanvas) {
        super(Component.translatable(singleCanvas ? "gui.signbuilder.storefront.draw_logo" : "gui.signbuilder.lcd.workspace.art"));
        this.singleCanvas = singleCanvas;
        this.parent = parent;
        this.apply = apply;
        blocksWide = net.minecraft.util.Mth.clamp(width, 1, LcdPixelArt.MAX_BLOCKS);
        blocksHigh = net.minecraft.util.Mth.clamp(height, 1, LcdPixelArt.MAX_BLOCKS);
        pixels = art.copyPixels(blocksWide, blocksHigh);
        stride = blocksWide * TILE;
        int canvasHeight = CANVAS_HEIGHT + logoCanvasExtraHeight();
        cell = net.minecraft.util.Mth.clamp(Math.min(CANVAS_WIDTH / stride, canvasHeight / (blocksHigh * TILE)), singleCanvas ? 1 : 3, 10);
        columns = Math.min(blocksWide, CANVAS_WIDTH / (TILE * cell));
        rows = Math.min(blocksHigh, canvasHeight / (TILE * cell));
        canvasX = 10 + (CANVAS_WIDTH - columns * TILE * cell) / 2;
        canvasY = 33 + (canvasHeight - rows * TILE * cell) / 2;
    }

    private int logoCanvasExtraHeight() { return singleCanvas ? 32 : 0; }

    @Override
    protected void init() {
        viewport = SignBuilderUi.Viewport.fit(width, height, PANEL_WIDTH, PANEL_HEIGHT + logoCanvasExtraHeight());
        for (DyeColor dye : DyeColor.values()) addRenderableWidget(new Swatch(dye));
        addRenderableWidget(new EraserButton());
        button(245, 130, 114, KEY + "custom_color", () ->
                minecraft.setScreen(new ColorPickerScreen(color, this, rgb -> selectColor(0xFF000000 | rgb))));
        button(245, 153, 55, KEY + "copy", () -> minecraft.keyboardHandler.setClipboard(drawing().copyCode()));
        button(303, 153, 56, KEY + "paste", () -> {
            LcdPixelArt pasted = LcdPixelArt.fromCopyCode(minecraft.keyboardHandler.getClipboard().strip());
            if (pasted != null) {
                pixels = pasted.copyPixels(blocksWide, blocksHigh);
                canvasDirty = true;
            }
        });
        button(245, 200, 55, KEY + "clear", () -> {
            Arrays.fill(pixels, 0);
            canvasDirty = true;
        });
        if (columns < blocksWide || rows < blocksHigh) {
            arrow(10, "<", () -> scroll(-1, 0));
            arrow(35, ">", () -> scroll(1, 0));
            arrow(185, "^", () -> scroll(0, -1));
            arrow(210, "v", () -> scroll(0, 1));
        }
        int controlsY = 219 + logoCanvasExtraHeight();
        button(10, controlsY, 169, "gui.signbuilder.lcd.cancel", this::onClose);
        button(190, controlsY, 169, "gui.signbuilder.color_picker.done", () -> {
            apply.accept(drawing());
            onClose();
        });
    }

    private LcdPixelArt drawing() {
        return new LcdPixelArt(blocksWide, blocksHigh, pixels);
    }

    private void selectColor(int ink) {
        color = ink;
        erasing = false;
    }

    private void scroll(int dx, int dy) {
        int nextX = net.minecraft.util.Mth.clamp(tileX + dx, 0, blocksWide - columns);
        int nextY = net.minecraft.util.Mth.clamp(tileY + dy, 0, blocksHigh - rows);
        canvasDirty |= nextX != tileX || nextY != tileY;
        tileX = nextX;
        tileY = nextY;
    }

    private void arrow(int x, String label, Runnable click) {
        addRenderableWidget(new SignBuilderUi.NativeButton(x, 195, 24, 17, Component.literal(label), false, click));
    }

    private void button(int x, int y, int w, String key, Runnable click) {
        var control = new SignBuilderUi.NativeButton(x, y, w, 17, Component.translatable(key), false, click);
        control.setTooltip(Tooltip.create(Component.translatable(key)));
        addRenderableWidget(control);
    }

    private boolean inside(double x, double y) {
        return x >= canvasX && x < canvasX + columns * TILE * cell
                && y >= canvasY && y < canvasY + rows * TILE * cell;
    }

    private int canvasPixelX(double x) { return (int) ((x - canvasX) / cell) + tileX * TILE; }
    private int canvasPixelY(double y) { return (int) ((y - canvasY) / cell) + tileY * TILE; }

    private boolean paint(double x, double y, double previousX, double previousY, int button) {
        if ((button != 0 && button != 1) || !inside(x, y)) return false;
        if (!inside(previousX, previousY)) {
            previousX = x;
            previousY = y;
        }
        int fromX = canvasPixelX(previousX);
        int fromY = canvasPixelY(previousY);
        int toX = canvasPixelX(x);
        int toY = canvasPixelY(y);
        int steps = Math.max(Math.abs(toX - fromX), Math.abs(toY - fromY));
        int ink = erasing || button == 1 ? 0 : color;
        stamp(fromX, fromY, ink);
        for (int i = 1; i <= steps; i++) {
            int col = fromX + Math.round((toX - fromX) * (float) i / steps);
            int row = fromY + Math.round((toY - fromY) * (float) i / steps);
            stamp(col, row, ink);
        }
        canvasDirty = true;
        return true;
    }

    private void stamp(int col, int row, int ink) {
        int x0 = Math.max(0, col - brushRadius);
        int x1 = Math.min(stride, col + brushRadius + 1);
        for (int y = Math.max(0, row - brushRadius); y <= Math.min(blocksHigh * TILE - 1, row + brushRadius); y++) {
            Arrays.fill(pixels, y * stride + x0, y * stride + x1, ink);
        }
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        double px = viewport.x(x);
        double py = viewport.y(y);
        if (paint(px, py, px, py, button)) {
            rightErasing = button == 1;
            setFocused(null);
            return true;
        }
        return super.mouseClicked(px, py, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return paint(viewport.x(x), viewport.y(y), viewport.x(x - dx), viewport.y(y - dy), button);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (button == 1) rightErasing = false;
        return super.mouseReleased(viewport.x(x), viewport.y(y), button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dy) {
        if (!inside(viewport.x(x), viewport.y(y))) return false;
        if (dy != 0) {
            int direction = dy > 0 ? -1 : 1;
            if (!hasShiftDown()) brushRadius = net.minecraft.util.Mth.clamp(brushRadius - direction, 0, 4);
            else if (blocksHigh == rows) scroll(direction, 0);
            else scroll(0, direction);
        }
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics graphics) {
        // The vanilla blur runs before the editor and its widgets are drawn.
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics);
        viewport.push(graphics);
        try {
            int x = (int) Math.floor(viewport.x(mouseX));
            int y = (int) Math.floor(viewport.y(mouseY));
            SignBuilderUi.drawPanel(graphics, 0, 0, PANEL_WIDTH, PANEL_HEIGHT + logoCanvasExtraHeight());
            SignBuilderUi.drawNativeHeader(graphics, font, 1, 1, PANEL_WIDTH - 2, 24, title,
                    Component.literal((blocksWide * TILE) + " x " + (blocksHigh * TILE)), SignBuilderUi.SCREEN_ACCENT);
            drawCanvas(graphics, x, y);
            SignBuilderUi.drawNativeText(graphics, font, Component.translatable("gui.signbuilder.color_picker.palette"),
                    245, 34, 114, SignBuilderUi.TEXT);
            int size = brushRadius * 2 + 1;
            String brush = size + " x " + size;
            SignBuilderUi.drawNativeText(graphics, font, Component.translatable(KEY + "brush_short"),
                    245, 174, 114, SignBuilderUi.MUTED);
            if (!erasing && !rightErasing) {
                graphics.fill(245, 187, 256, 194, color);
                String rgb = "#" + java.util.HexFormat.of().withUpperCase().toHexDigits(color & 0xFFFFFF, 6);
                graphics.drawString(font, rgb + "   " + brush, 259, 186, SignBuilderUi.TEXT, false);
            } else {
                SignBuilderUi.drawNativeText(graphics, font, Component.translatable(KEY + "eraser").append("   " + brush),
                        245, 186, 114, SignBuilderUi.TEXT);
            }
            if (columns < blocksWide || rows < blocksHigh) {
                String range = (tileX + 1) + "-" + (tileX + columns) + " / " + blocksWide
                        + "   " + (tileY + 1) + "-" + (tileY + rows) + " / " + blocksHigh;
                SignBuilderUi.drawNativeControlLabel(graphics, font, Component.literal(range), 62, 195, 120, 17, SignBuilderUi.MUTED);
            }
            super.render(graphics, x, y, partialTick);
        } finally {
            graphics.pose().popPose();
        }
    }

    private void drawCanvas(GuiGraphics graphics, int mouseX, int mouseY) {
        int w = columns * TILE;
        int h = rows * TILE;
        uploadCanvas(w, h);
        graphics.blit(CANVAS_TEXTURE, canvasX, canvasY, w * cell, h * cell, 0F, 0F, w, h, w, h);
        if (singleCanvas) {
            graphics.renderOutline(canvasX - 1, canvasY - 1, w * cell + 2, h * cell + 2, 0xFF8499AD);
        }
        for (int row = 0; !singleCanvas && row < rows; row++) {
            for (int col = 0; col < columns; col++) {
                int x = canvasX + col * TILE * cell;
                int y = canvasY + row * TILE * cell;
                graphics.renderOutline(x - 1, y - 1, TILE * cell + 2, TILE * cell + 2, 0xFF8499AD);
            }
        }
        if (inside(mouseX, mouseY)) {
            int col = (mouseX - canvasX) / cell;
            int row = (mouseY - canvasY) / cell;
            int left = Math.max(0, col - brushRadius);
            int right = Math.min(w, col + brushRadius + 1);
            int top = Math.max(0, row - brushRadius);
            int bottom = Math.min(h, row + brushRadius + 1);
            boolean erase = erasing || rightErasing;
            for (int cy = top; cy < bottom; cy++) {
                for (int cx = left; cx < right; cx++) {
                    int ink = erase ? checker(cx, cy) : color;
                    int x = canvasX + cx * cell;
                    int y = canvasY + cy * cell;
                    graphics.fill(x, y, x + cell, y + cell, ink);
                }
            }
            graphics.renderOutline(canvasX + left * cell, canvasY + top * cell,
                    (right - left) * cell, (bottom - top) * cell, SignBuilderUi.ACCENT);
        }
    }

    private void uploadCanvas(int w, int h) {
        if (canvasTexture == null) {
            canvasTexture = new DynamicTexture(w, h, false);
            canvasTexture.setFilter(false, false);
            minecraft.getTextureManager().register(CANVAS_TEXTURE, canvasTexture);
        }
        if (!canvasDirty) return;
        var image = canvasTexture.getPixels();
        for (int row = 0; row < h; row++) {
            int offset = (tileY * TILE + row) * stride + tileX * TILE;
            for (int col = 0; col < w; col++) {
                int ink = pixels[offset + col];
                image.setPixelRGBA(col, row, com.boran.signbuilder.util.SignDisplayColors.abgr(ink == 0 ? checker(col, row) : ink));
            }
        }
        canvasTexture.upload();
        canvasDirty = false;
    }

    private static int checker(int col, int row) {
        return ((col + row) & 1) == 0 ? CHECKER_LIGHT : CHECKER_DARK;
    }

    @Override
    public void removed() {
        if (canvasTexture != null) {
            minecraft.getTextureManager().release(CANVAS_TEXTURE);
            canvasTexture = null;
            canvasDirty = true;
        }
        super.removed();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    private final class Swatch extends com.boran.signbuilder.client.gui.GuiButton {
        private final int ink;

        Swatch(DyeColor dye) {
            super(245 + dye.getId() % 4 * 29, 47 + dye.getId() / 4 * 19, 27, 17,
                    Component.translatable("item.minecraft." + dye.getName() + "_dye"));
            ink = com.boran.signbuilder.util.SignDisplayColors.dyeRgb(dye) | 0xFF000000;
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            int x = getX();
            int y = getY();
            SignBuilderUi.drawControl(graphics, x, y, width, height, SignBuilderUi.ACCENT, !erasing && ink == color, isHoveredOrFocused(), true);
            graphics.fill(x + 3, y + 3, x + width - 3, y + height - 3, ink);
        }

        @Override public void onPress() { selectColor(ink); }

        @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }

    private final class EraserButton extends com.boran.signbuilder.client.gui.GuiButton {
        EraserButton() {
            super(303, 200, 56, 17, Component.translatable(KEY + "eraser"));
            setTooltip(Tooltip.create(Component.translatable(KEY + "brush_hint")));
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            int x = getX();
            int y = getY();
            SignBuilderUi.drawControl(graphics, x, y, width, height, SignBuilderUi.ACCENT, erasing, isHoveredOrFocused(), true);
            for (int row = 0; row < 8; row++) {
                int offset = Math.abs(row - 4);
                graphics.fill(x + 5 + offset, y + 4 + row, x + 15 - offset, y + 5 + row,
                        row < 4 ? 0xFFF3CCDC : 0xFFCF84A4);
            }
            SignBuilderUi.drawNativeControlLabel(graphics, Minecraft.getInstance().font, getMessage(),
                    x + 18, y, width - 22, height, SignBuilderUi.TEXT);
        }

        @Override public void onPress() { erasing = !erasing; }

        @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }
}
