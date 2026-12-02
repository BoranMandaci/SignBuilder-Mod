package com.boran.signbuilder.client.screen;

import com.boran.signbuilder.block.entity.LcdScreenBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

public class LcdAccessScreen extends Screen {

    private static final int PANEL_WIDTH = 316;
    private static final int PANEL_HEIGHT = 228;
    private static final int INNER_WIDTH = 288;
    private static final int PER_PAGE = 8;

    private final Screen parent;
    private final String ownerName;
    private final boolean canManage;
    private final BiConsumer<Boolean, List<String>> onApply;

    private boolean locked;
    private final List<String> allowedPlayers = new ArrayList<>();
    private EditBox playerInput;
    private int page = 0;
    private SignBuilderUi.Viewport viewport;

    public LcdAccessScreen(Screen parent, boolean initialLocked, String ownerName, boolean canManage,
                           List<String> initialAllowed, BiConsumer<Boolean, List<String>> onApply) {
        super(Component.translatable("gui.signbuilder.lcd.access.title"));
        this.parent = parent;
        this.locked = initialLocked;
        this.ownerName = ownerName != null ? ownerName : "";
        this.canManage = canManage;
        this.onApply = onApply;
        if (initialAllowed != null) {
            for (String p : initialAllowed) {
                if (p != null && !p.isBlank() && this.allowedPlayers.size() < LcdScreenBlockEntity.MAX_ALLOWED_PLAYERS) {
                    this.allowedPlayers.add(p.trim());
                }
            }
        }
    }

    @Override
    protected void init() {
        this.viewport = SignBuilderUi.Viewport.fit(width, height, PANEL_WIDTH, PANEL_HEIGHT);
        int panelX = 0;
        int panelY = 0;

        int modeY = panelY + 28;
        int halfW = (INNER_WIDTH - 4) / 2;
        this.addRenderableWidget(new AccessPillButton(
                panelX + 14, modeY, halfW, 19,
                Component.translatable("gui.signbuilder.lcd.access.mode_public"),
                () -> {
                    if (this.canManage) {
                        this.locked = false;
                    }
                },
                () -> !this.locked,
                0xFF00FFCC, 0xFF103438, this.canManage
        ));

        this.addRenderableWidget(new AccessPillButton(
                panelX + 14 + halfW + 4, modeY, halfW, 19,
                Component.translatable("gui.signbuilder.lcd.access.mode_locked"),
                () -> {
                    if (this.canManage) {
                        this.locked = true;
                    }
                },
                () -> this.locked,
                0xFFFF6644, 0xFF3A1A14, this.canManage
        ));

        int inputY = panelY + 80;
        int addBtnW = 62;
        int inputW = INNER_WIDTH - addBtnW - 4;
        String prevText = this.playerInput != null ? this.playerInput.getValue() : "";
        this.playerInput = new EditBox(this.font, panelX + 14, inputY, inputW, 18, Component.translatable("gui.signbuilder.lcd.access.input_hint"));
        this.playerInput.setMaxLength(36);
        this.playerInput.setValue(prevText);
        this.playerInput.setHint(Component.translatable("gui.signbuilder.lcd.access.input_hint").withColor(0xFF607080));
        this.playerInput.setEditable(this.canManage);
        this.addRenderableWidget(this.playerInput);

        this.addRenderableWidget(new AccessActionButton(
                panelX + 14 + inputW + 4, inputY, addBtnW, 18,
                Component.translatable("gui.signbuilder.lcd.access.add"),
                this::addInputPlayer,
                0xFF103438, 0xFF00FFCC, 0xFFFFFFFF,
                this.canManage && this.allowedPlayers.size() < LcdScreenBlockEntity.MAX_ALLOWED_PLAYERS
        ));

        int totalPages = Math.max(1, (this.allowedPlayers.size() + PER_PAGE - 1) / PER_PAGE);
        if (this.page >= totalPages) this.page = totalPages - 1;
        if (this.page < 0) this.page = 0;

        if (totalPages > 1) {
            int navRight = panelX + 14 + INNER_WIDTH;
            this.addRenderableWidget(new AccessActionButton(
                    navRight - 42, panelY + 64, 19, 13,
                    Component.literal("◄"),
                    () -> {
                        if (this.page > 0) {
                            this.page--;
                            rebuildWidgets();
                        }
                    },
                    0xFF1A222C, 0xFF475A6E, 0xFFD4E0EE, this.page > 0
            ));
            this.addRenderableWidget(new AccessActionButton(
                    navRight - 19, panelY + 64, 19, 13,
                    Component.literal("►"),
                    () -> {
                        if (this.page < totalPages - 1) {
                            this.page++;
                            rebuildWidgets();
                        }
                    },
                    0xFF1A222C, 0xFF475A6E, 0xFFD4E0EE, this.page < totalPages - 1
            ));
        }

        int start = this.page * PER_PAGE;
        int end = Math.min(this.allowedPlayers.size(), start + PER_PAGE);
        int listStartY = panelY + 104;
        int chipW = 140;
        int chipStepX = 144;
        for (int i = start; i < end; i++) {
            int local = i - start;
            int col = local % 2;
            int row = local / 2;
            int chipX = panelX + 16 + col * chipStepX;
            int chipY = listStartY + row * 20;
            final int removeIdx = i;
            if (this.canManage) {
                this.addRenderableWidget(new AccessActionButton(
                        chipX + chipW - 18, chipY + 2, 16, 14,
                        Component.literal("×"),
                        () -> {
                            if (removeIdx >= 0 && removeIdx < this.allowedPlayers.size()) {
                                this.allowedPlayers.remove(removeIdx);
                                rebuildWidgets();
                            }
                        },
                        0xFF3A161A, 0xFFFF5566, 0xFFFFCCCC, true
                ));
            }
        }

        int bottomY = panelY + 199;
        if (this.canManage) {
            this.addRenderableWidget(new AccessActionButton(
                    panelX + 14, bottomY, halfW, 20,
                    Component.translatable("gui.signbuilder.lcd.cancel"),
                    this::onClose,
                    0xFF26303B, 0xFF546477, 0xFFD4E0EE, true
            ));
            this.addRenderableWidget(new AccessActionButton(
                    panelX + 14 + halfW + 4, bottomY, halfW, 20,
                    Component.translatable("gui.signbuilder.lcd.access.apply"),
                    this::applyAndReturn,
                    0xFF103A25, 0xFF00FF7F, 0xFFFFFFFF, true
            ));
        } else {
            this.addRenderableWidget(new AccessActionButton(
                    panelX + (PANEL_WIDTH - halfW) / 2, bottomY, halfW, 20,
                    Component.translatable("gui.signbuilder.lcd.cancel"),
                    this::onClose,
                    0xFF26303B, 0xFF546477, 0xFFD4E0EE, true
            ));
        }
    }

    private void addInputPlayer() {
        if (!this.canManage || this.playerInput == null) return;
        if (this.allowedPlayers.size() >= LcdScreenBlockEntity.MAX_ALLOWED_PLAYERS) return;
        String raw = this.playerInput.getValue().trim();
        if (raw.isEmpty()) return;
        for (String existing : this.allowedPlayers) {
            if (existing.equalsIgnoreCase(raw)) {
                this.playerInput.setValue("");
                return;
            }
        }
        this.allowedPlayers.add(raw);
        this.playerInput.setValue("");
        int totalPages = Math.max(1, (this.allowedPlayers.size() + PER_PAGE - 1) / PER_PAGE);
        this.page = totalPages - 1;
        rebuildWidgets();
    }

    private void applyAndReturn() {
        if (this.onApply != null) {
            this.onApply.accept(this.locked, new ArrayList<>(this.allowedPlayers));
        }
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.playerInput != null && this.playerInput.isFocused() && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)) {
            addInputPlayer();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
    }

    private static void drawFittedString(GuiGraphics guiGraphics, Font font, Component text, int x, int y, int maxWidth, int color, boolean shadow) {
        int textWidth = font.width(text);
        if (textWidth <= maxWidth || textWidth <= 0 || maxWidth <= 0) {
            guiGraphics.drawString(font, text, x, y, color, shadow);
            return;
        }
        float scale = Math.max(0.55f, (float) maxWidth / (float) textWidth);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(x, y + (8.0f * (1.0f - scale)) * 0.5f, 0.0f);
        guiGraphics.pose().scale(scale, scale, 1.0f);
        guiGraphics.drawString(font, text, 0, 0, color, shadow);
        guiGraphics.pose().popPose();
    }

    private static void drawFittedCenteredString(GuiGraphics guiGraphics, Font font, Component text, int centerX, int y, int maxWidth, int color, boolean shadow) {
        int textWidth = font.width(text);
        if (textWidth <= maxWidth || textWidth <= 0 || maxWidth <= 0) {
            guiGraphics.drawString(font, text, centerX - textWidth / 2, y, color, shadow);
            return;
        }
        float scale = Math.max(0.55f, (float) maxWidth / (float) textWidth);
        float scaledW = textWidth * scale;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(centerX - scaledW * 0.5f, y + (8.0f * (1.0f - scale)) * 0.5f, 0.0f);
        guiGraphics.pose().scale(scale, scale, 1.0f);
        guiGraphics.drawString(font, text, 0, 0, color, shadow);
        guiGraphics.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return super.mouseClicked(viewport.x(mouseX), viewport.y(mouseY), button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return super.mouseReleased(viewport.x(mouseX), viewport.y(mouseY), button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return super.mouseDragged(viewport.x(mouseX), viewport.y(mouseY), button,
                dragX / viewport.scale(), dragY / viewport.scale());
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        viewport.push(guiGraphics);
        try {
            renderAccessPane(guiGraphics, (int) Math.floor(viewport.x(mouseX)), (int) Math.floor(viewport.y(mouseY)), partialTick);
        } finally {
            guiGraphics.pose().popPose();
        }
    }

    private void renderAccessPane(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        int panelX = 0;
        int panelY = 0;

        int accentColor = this.locked ? 0xFFFF6644 : 0xFF00E5FF;

        SignBuilderUi.drawPanel(guiGraphics, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT);
        String shownOwner = this.ownerName;
        if (shownOwner.isEmpty() && Minecraft.getInstance().player != null) {
            shownOwner = Minecraft.getInstance().player.getGameProfile().getName();
        }
        Component owner = shownOwner.isEmpty() ? null : Component.translatable("gui.signbuilder.lcd.access.owner", shownOwner);
        SignBuilderUi.drawHeader(guiGraphics, font, panelX + 1, panelY + 1, PANEL_WIDTH - 2, 24,
                title, owner, accentColor);

        Component modeDesc = Component.translatable(this.locked
                ? "gui.signbuilder.lcd.access.desc_locked"
                : "gui.signbuilder.lcd.access.desc_public");
        drawFittedString(guiGraphics, this.font, modeDesc, panelX + 14, panelY + 51, INNER_WIDTH,
                this.locked ? 0xFFFFB39B : SignBuilderUi.MUTED, false);
        guiGraphics.fill(panelX + 14, panelY + 62, panelX + 14 + INNER_WIDTH, panelY + 63, 0xFF405164);

        int totalPages = Math.max(1, (this.allowedPlayers.size() + PER_PAGE - 1) / PER_PAGE);
        Component allowedTitle = Component.translatable("gui.signbuilder.lcd.access.allowed_title",
                this.allowedPlayers.size(), LcdScreenBlockEntity.MAX_ALLOWED_PLAYERS);
        drawFittedString(guiGraphics, this.font, allowedTitle, panelX + 14, panelY + 67, totalPages > 1 ? (INNER_WIDTH - 48) : INNER_WIDTH, 0xFFD4E2F0, true);

        int listBoxX = panelX + 14;
        int listBoxY = panelY + 102;
        int listBoxW = INNER_WIDTH;
        int listBoxH = 82;
        SignBuilderUi.drawInset(guiGraphics, listBoxX, listBoxY, listBoxW, listBoxH, false);

        if (this.allowedPlayers.isEmpty()) {
            Component emptyHint = Component.translatable("gui.signbuilder.lcd.access.empty_hint");
            drawFittedCenteredString(guiGraphics, this.font, emptyHint, listBoxX + listBoxW / 2, listBoxY + 36, listBoxW - 12, 0xFF647587, false);
        } else {
            int start = this.page * PER_PAGE;
            int end = Math.min(this.allowedPlayers.size(), start + PER_PAGE);
            int listStartY = panelY + 104;
            int chipW = 140;
            int chipH = 18;
            int chipStepX = 144;
            for (int i = start; i < end; i++) {
                int local = i - start;
                int col = local % 2;
                int row = local / 2;
                int chipX = panelX + 16 + col * chipStepX;
                int chipY = listStartY + row * 20;
                guiGraphics.fill(chipX, chipY, chipX + chipW, chipY + chipH, 0xFF172230);
                guiGraphics.renderOutline(chipX, chipY, chipW, chipH, 0xFF2D4156);
                String name = this.allowedPlayers.get(i);
                int maxTextW = this.canManage ? (chipW - 26) : (chipW - 10);
                String trimmed = this.font.plainSubstrByWidth(name, maxTextW);
                if (trimmed.length() < name.length()) {
                    trimmed = this.font.plainSubstrByWidth(name, Math.max(8, maxTextW - 6)) + "...";
                }
                guiGraphics.drawString(this.font, trimmed, chipX + 5, chipY + 5, 0xFFE6F0FA, false);
            }
        }

        Component note = Component.translatable(this.canManage
                ? "gui.signbuilder.lcd.access.admin_note"
                : "gui.signbuilder.lcd.access.readonly_note");
        drawFittedString(guiGraphics, this.font, note, panelX + 14, panelY + 188, INNER_WIDTH, 0xFF74869A, false);

        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }

    private static class AccessPillButton extends AbstractWidget {
        private final Runnable onPress;
        private final Supplier<Boolean> isSelected;
        private final int accentColor;
        private final int activeBg;

        AccessPillButton(int x, int y, int w, int h, Component label, Runnable onPress,
                         Supplier<Boolean> isSelected, int accentColor, int activeBg, boolean active) {
            super(x, y, w, h, label);
            this.onPress = onPress;
            this.isSelected = isSelected;
            this.accentColor = accentColor;
            this.activeBg = activeBg;
            this.active = active;
        }

        @Override
        protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
            boolean selected = this.isSelected.get();
            boolean hovered = this.active && this.isHoveredOrFocused();
            int bg = selected ? this.activeBg : (hovered ? 0xFF1F2B38 : 0xFF141C25);
            int border = selected ? this.accentColor : (hovered ? 0xFF4F647A : 0xFF2A3848);
            int textColor = selected ? 0xFFFFFFFF : (this.active ? 0xFFB8C6D6 : 0xFF667584);
            guiGraphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), bg);
            guiGraphics.renderOutline(getX(), getY(), getWidth(), getHeight(), border);
            drawFittedCenteredString(guiGraphics, Minecraft.getInstance().font, getMessage(),
                    getX() + getWidth() / 2, getY() + (getHeight() - 8) / 2, getWidth() - 8, textColor, false);
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            if (this.active && this.onPress != null) {
                this.onPress.run();
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    private static class AccessActionButton extends AbstractWidget {
        private final Runnable onPress;
        private final int bgColor;
        private final int borderColor;
        private final int textColor;

        AccessActionButton(int x, int y, int w, int h, Component label, Runnable onPress,
                           int bgColor, int borderColor, int textColor, boolean active) {
            super(x, y, w, h, label);
            this.onPress = onPress;
            this.bgColor = bgColor;
            this.borderColor = borderColor;
            this.textColor = textColor;
            this.active = active;
        }

        @Override
        protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
            boolean hovered = this.active && this.isHoveredOrFocused();
            int bg = !this.active ? 0xFF131920 : (hovered ? (this.bgColor | 0xFF181818) : this.bgColor);
            int border = !this.active ? 0xFF28323E : (hovered ? 0xFFFFFFFF : this.borderColor);
            int fg = !this.active ? 0xFF5A6876 : this.textColor;
            guiGraphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), bg);
            guiGraphics.renderOutline(getX(), getY(), getWidth(), getHeight(), border);
            drawFittedCenteredString(guiGraphics, Minecraft.getInstance().font, getMessage(),
                    getX() + getWidth() / 2, getY() + (getHeight() - 8) / 2, getWidth() - 6, fg, false);
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            if (this.active && this.onPress != null) {
                this.onPress.run();
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }
}
