package com.boran.signbuilder.client.screen;

import com.boran.signbuilder.item.ArchBlueprint;
import com.boran.signbuilder.block.SignStructure;
import java.util.function.BooleanSupplier;
import com.boran.signbuilder.item.SignBlueprintItem;
import com.boran.signbuilder.network.ArchBlueprintPacket;
import com.boran.signbuilder.network.BlueprintUndoC2SPacket;
import com.boran.signbuilder.network.ModMessages;
import dev.architectury.networking.NetworkManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class ArchBlueprintScreen extends Screen {
    private static final int WIDTH = 314;
    private static final int HEIGHT = 196;
    private final BlueprintScreen parent;
    private SignBuilderUi.Viewport viewport;
    private EditBox text;
    private int rise = 1;
    private SignStructure structure = SignStructure.WOOD;
    private SignBuilderUi.NativeButton save;

    public ArchBlueprintScreen(BlueprintScreen parent) {
        super(Component.translatable("gui.signbuilder.blueprint.arch"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        viewport = SignBuilderUi.Viewport.fit(width, height, WIDTH, HEIGHT);
        String initial = text == null ? "" : text.getValue();
        if (text == null && minecraft.player != null) {
            ItemStack held = minecraft.player.getMainHandItem();
            if (!(held.getItem() instanceof SignBlueprintItem)) held = minecraft.player.getOffhandItem();
            var tag = held.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            initial = tag.getString("ArchText");
            rise = tag.getInt(ArchBlueprint.MODE) == 2 ? 2 : 1;
            structure = SignStructure.fromId(tag.getInt(ArchBlueprint.STRUCTURE));
        }
        text = new EditBox(font, 12, 46, 290, 19, Component.translatable("gui.signbuilder.signpost.text"));
        text.setMaxLength(ArchBlueprint.TEXT_LIMIT * 2);
        text.setValue(initial);
        text.setResponder(value -> refresh());
        addRenderableWidget(text);
        choice(12, 72, 143, "gui.signbuilder.arch.low", () -> rise == 1, () -> rise = 1);
        choice(159, 72, 143, "gui.signbuilder.arch.high", () -> rise == 2, () -> rise = 2);
        for (SignStructure option : SignStructure.values()) {
            choice(12 + option.ordinal() * 73, 106, 71, option.labelKey(),
                    () -> structure == option, () -> structure = option);
        }
        button(12, 78, "gui.back", false, this::onClose);
        button(96, 96, "gui.signbuilder.blueprint.undo", false, () -> {
            ModMessages.sendToServer(new BlueprintUndoC2SPacket());
            minecraft.setScreen(null);
        });
        save = button(198, 104, "gui.signbuilder.blueprint.save", true, () -> {
            NetworkManager.sendToServer(new ArchBlueprintPacket(normalized(), rise, structure.ordinal()));
            minecraft.setScreen(null);
        });
        refresh();
        setInitialFocus(text);
    }

    private SignBuilderUi.NativeButton button(int x, int w, String key, boolean primary, Runnable action) {
        return addRenderableWidget(new SignBuilderUi.NativeButton(x, 167, w, 20, Component.translatable(key), primary, action));
    }

    private void choice(int x, int y, int w, String key, BooleanSupplier selected, Runnable action) {
        addRenderableWidget(new SignBuilderUi.ActionButton(x, y, w, 20, Component.translatable(key), false, action) {
            @Override
            protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float tick) {
                SignBuilderUi.drawControl(g, getX(), getY(), width, height, SignBuilderUi.ACCENT,
                        selected.getAsBoolean(), isHoveredOrFocused(), active);
                SignBuilderUi.drawNativeControlLabel(g, font, getMessage(), getX(), getY(), width, height, SignBuilderUi.TEXT);
            }
        });
    }

    private String normalized() {
        StringBuilder value = new StringBuilder();
        text.getValue().strip().codePoints().map(SignBlueprintItem::toUpperChar).forEach(value::appendCodePoint);
        return value.toString();
    }

    private void refresh() {
        if (save == null) return;
        String value = normalized();
        save.active = !value.isEmpty() && value.codePointCount(0, value.length()) <= ArchBlueprint.TEXT_LIMIT &&
                value.codePoints().allMatch(c -> c == ' ' || SignBlueprintItem.getBlockPathForChar(c) != null);
    }

    @Override public void onClose() { minecraft.setScreen(parent); }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        return super.mouseClicked(viewport.x(x), viewport.y(y), button);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        return super.mouseReleased(viewport.x(x), viewport.y(y), button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return super.mouseDragged(viewport.x(x), viewport.y(y), button, dx / viewport.scale(), dy / viewport.scale());
    }

    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float tick) {}

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float tick) {
        super.renderBackground(g, mouseX, mouseY, tick);
        viewport.push(g);
        try {
            SignBuilderUi.drawPanel(g, 0, 0, WIDTH, HEIGHT);
            SignBuilderUi.drawNativeHeader(g, font, 1, 1, WIDTH - 2, 24, title, null, SignBuilderUi.ACCENT);
            SignBuilderUi.drawNativeText(g, font, Component.translatable("gui.signbuilder.signpost.text"), 12, 34, 290, SignBuilderUi.TEXT);
            SignBuilderUi.drawNativeText(g, font, Component.translatable("gui.signbuilder.structure.title"),
                    12, 94, 290, SignBuilderUi.TEXT);
            g.drawWordWrap(font, Component.translatable(save.active ? "gui.signbuilder.arch.anchors" : "gui.signbuilder.arch.invalid_text"),
                    12, 133, 290, SignBuilderUi.TEXT);
            super.render(g, (int) viewport.x(mouseX), (int) viewport.y(mouseY), tick);
        } finally {
            g.pose().popPose();
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}

