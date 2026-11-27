package com.boran.signbuilder.client.screen;

import com.boran.signbuilder.block.entity.LcdScreenBlockEntity;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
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
        if (this.minecraft != null) {
            this.minecraft.keyboardHandler.setSendRepeatsToGui(true);
        }

        int panelX = (this.width - PANEL_WIDTH) / 2;
        int panelY = (this.height - PANEL_HEIGHT) / 2;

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
        this.playerInput.setSuggestion(prevText.isEmpty() ? Component.translatable("gui.signbuilder.lcd.access.input_hint").getString() : "");
        this.playerInput.setResponder(s -> this.playerInput.setSuggestion(s.isEmpty()
                ? Component.translatable("gui.signbuilder.lcd.access.input_hint").getString()
                : ""));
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
                    Component.translatable("gui.signbuilder.lcd.access.apply"),
                    this::applyAndReturn,
                    0xFF103A25, 0xFF00FF7F, 0xFFFFFFFF, true
            ));
            this.addRenderableWidget(new AccessActionButton(
                    panelX + 14 + halfW + 4, bottomY, halfW, 20,
                    Component.translatable("gui.signbuilder.lcd.cancel"),
                    this::onClose,
                    0xFF26303B, 0xFF546477, 0xFFD4E0EE, true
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
    public void removed() {
        super.removed();
        if (this.minecraft != null) {
            this.minecraft.keyboardHandler.setSendRepeatsToGui(false);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(PoseStack poseStack) {
    }

    private static void drawOutline(PoseStack poseStack, int x, int y, int width, int height, int color) {
        GuiComponent.fill(poseStack, x, y, x + width, y + 1, color);
        GuiComponent.fill(poseStack, x, y + height - 1, x + width, y + height, color);
        GuiComponent.fill(poseStack, x, y + 1, x + 1, y + height - 1, color);
        GuiComponent.fill(poseStack, x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    private static void drawFittedString(PoseStack poseStack, Font font, Component text, int x, int y, int maxWidth, int color, boolean shadow) {
        int textWidth = font.width(text);
        if (textWidth <= maxWidth || textWidth <= 0 || maxWidth <= 0) {
            if (shadow) font.drawShadow(poseStack, text, x, y, color);
            else font.draw(poseStack, text, x, y, color);
            return;
        }
        float scale = Math.max(0.55f, (float) maxWidth / (float) textWidth);
        poseStack.pushPose();
        poseStack.translate(x, y + (8.0f * (1.0f - scale)) * 0.5f, 0.0f);
        poseStack.scale(scale, scale, 1.0f);
        if (shadow) font.drawShadow(poseStack, text, 0, 0, color);
        else font.draw(poseStack, text, 0, 0, color);
        poseStack.popPose();
    }

    private static void drawFittedCenteredString(PoseStack poseStack, Font font, Component text, int centerX, int y, int maxWidth, int color, boolean shadow) {
        int textWidth = font.width(text);
        if (textWidth <= maxWidth || textWidth <= 0 || maxWidth <= 0) {
            int dx = centerX - textWidth / 2;
            if (shadow) font.drawShadow(poseStack, text, dx, y, color);
            else font.draw(poseStack, text, dx, y, color);
            return;
        }
        float scale = Math.max(0.55f, (float) maxWidth / (float) textWidth);
        float scaledW = textWidth * scale;
        poseStack.pushPose();
        poseStack.translate(centerX - scaledW * 0.5f, y + (8.0f * (1.0f - scale)) * 0.5f, 0.0f);
        poseStack.scale(scale, scale, 1.0f);
        if (shadow) font.drawShadow(poseStack, text, 0, 0, color);
        else font.draw(poseStack, text, 0, 0, color);
        poseStack.popPose();
    }

    @Override
    public void render(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(poseStack);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

        int panelX = (this.width - PANEL_WIDTH) / 2;
        int panelY = (this.height - PANEL_HEIGHT) / 2;

        int accentColor = this.locked ? 0xFFFF6644 : 0xFF00E5FF;

        GuiComponent.fill(poseStack, panelX - 4, panelY + 4, panelX + PANEL_WIDTH + 4, panelY + PANEL_HEIGHT + 6, 0x77000000);
        this.fillGradient(poseStack, panelX, panelY, panelX + PANEL_WIDTH, panelY + PANEL_HEIGHT, 0xFF1B232E, 0xFF111720);
        drawOutline(poseStack, panelX - 1, panelY - 1, PANEL_WIDTH + 2, PANEL_HEIGHT + 2, 0xFF354457);
        GuiComponent.fill(poseStack, panelX, panelY, panelX + PANEL_WIDTH, panelY + 2, accentColor);

        String shownOwner = this.ownerName;
        if (shownOwner.isEmpty() && Minecraft.getInstance().player != null) {
            shownOwner = Minecraft.getInstance().player.getGameProfile().getName();
        }

        int titleMaxW = INNER_WIDTH;
        if (!shownOwner.isEmpty()) {
            Component ownerBadge = Component.translatable("gui.signbuilder.lcd.access.owner", shownOwner);
            int maxBadgeW = 122;
            int bw = Math.min(maxBadgeW, this.font.width(ownerBadge) + 8);
            int bx = panelX + PANEL_WIDTH - 14 - bw;
            GuiComponent.fill(poseStack, bx, panelY + 6, bx + bw, panelY + 18, 0x55000000);
            drawOutline(poseStack, bx, panelY + 6, bw, 12, 0xFF3A4B5E);
            drawFittedString(poseStack, this.font, ownerBadge, bx + 4, panelY + 8, bw - 8, 0xFFC5D4E4, false);
            titleMaxW = Math.max(80, bx - (panelX + 14) - 6);
        }

        drawFittedString(poseStack, this.font, this.title, panelX + 14, panelY + 8, titleMaxW, accentColor, true);

        Component modeDesc = Component.translatable(this.locked
                ? "gui.signbuilder.lcd.access.desc_locked"
                : "gui.signbuilder.lcd.access.desc_public");
        drawFittedString(poseStack, this.font, modeDesc, panelX + 14, panelY + 51, INNER_WIDTH, this.locked ? 0xFFFFAA88 : 0xFF8AA4B8, false);

        int totalPages = Math.max(1, (this.allowedPlayers.size() + PER_PAGE - 1) / PER_PAGE);
        Component allowedTitle = Component.translatable("gui.signbuilder.lcd.access.allowed_title",
                this.allowedPlayers.size(), LcdScreenBlockEntity.MAX_ALLOWED_PLAYERS);
        drawFittedString(poseStack, this.font, allowedTitle, panelX + 14, panelY + 67, totalPages > 1 ? (INNER_WIDTH - 48) : INNER_WIDTH, 0xFFD4E2F0, true);

        int listBoxX = panelX + 14;
        int listBoxY = panelY + 102;
        int listBoxW = INNER_WIDTH;
        int listBoxH = 82;
        GuiComponent.fill(poseStack, listBoxX, listBoxY, listBoxX + listBoxW, listBoxY + listBoxH, 0xFF0C1219);
        drawOutline(poseStack, listBoxX, listBoxY, listBoxW, listBoxH, 0xFF263445);

        if (this.allowedPlayers.isEmpty()) {
            Component emptyHint = Component.translatable("gui.signbuilder.lcd.access.empty_hint");
            drawFittedCenteredString(poseStack, this.font, emptyHint, listBoxX + listBoxW / 2, listBoxY + 36, listBoxW - 12, 0xFF647587, false);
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
                GuiComponent.fill(poseStack, chipX, chipY, chipX + chipW, chipY + chipH, 0xFF172230);
                drawOutline(poseStack, chipX, chipY, chipW, chipH, 0xFF2D4156);
                String name = this.allowedPlayers.get(i);
                int maxTextW = this.canManage ? (chipW - 26) : (chipW - 10);
                String trimmed = this.font.plainSubstrByWidth(name, maxTextW);
                if (trimmed.length() < name.length()) {
                    trimmed = this.font.plainSubstrByWidth(name, Math.max(8, maxTextW - 6)) + "...";
                }
                this.font.draw(poseStack, trimmed, chipX + 5, chipY + 5, 0xFFE6F0FA);
            }
        }

        Component note = Component.translatable(this.canManage
                ? "gui.signbuilder.lcd.access.admin_note"
                : "gui.signbuilder.lcd.access.readonly_note");
        drawFittedString(poseStack, this.font, note, panelX + 14, panelY + 188, INNER_WIDTH, 0xFF74869A, false);

        super.render(poseStack, mouseX, mouseY, partialTick);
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
        public void renderButton(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
            boolean selected = this.isSelected.get();
            boolean hovered = this.active && this.isHovered;
            int bg = selected ? this.activeBg : (hovered ? 0xFF1F2B38 : 0xFF141C25);
            int border = selected ? this.accentColor : (hovered ? 0xFF4F647A : 0xFF2A3848);
            int textColor = selected ? 0xFFFFFFFF : (this.active ? 0xFFB8C6D6 : 0xFF667584);
            GuiComponent.fill(poseStack, this.x, this.y, this.x + this.width, this.y + this.height, bg);
            drawOutline(poseStack, this.x, this.y, this.width, this.height, border);
            drawFittedCenteredString(poseStack, Minecraft.getInstance().font, getMessage(),
                    this.x + this.width / 2, this.y + (this.height - 8) / 2, this.width - 8, textColor, false);
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            if (this.active && this.onPress != null) {
                this.onPress.run();
            }
        }

        @Override
        public void updateNarration(NarrationElementOutput output) {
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
        public void renderButton(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
            boolean hovered = this.active && this.isHovered;
            int bg = !this.active ? 0xFF131920 : (hovered ? (this.bgColor | 0xFF181818) : this.bgColor);
            int border = !this.active ? 0xFF28323E : (hovered ? 0xFFFFFFFF : this.borderColor);
            int fg = !this.active ? 0xFF5A6876 : this.textColor;
            GuiComponent.fill(poseStack, this.x, this.y, this.x + this.width, this.y + this.height, bg);
            drawOutline(poseStack, this.x, this.y, this.width, this.height, border);
            drawFittedCenteredString(poseStack, Minecraft.getInstance().font, getMessage(),
                    this.x + this.width / 2, this.y + (this.height - 8) / 2, this.width - 6, fg, false);
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            if (this.active && this.onPress != null) {
                this.onPress.run();
            }
        }

        @Override
        public void updateNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }
}
