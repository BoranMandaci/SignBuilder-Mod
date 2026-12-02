package com.boran.signbuilder.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class MaterialPickerScreen extends Screen {
    private final Screen parentScreen;
    private int startX, startY;
    private int gridWidth, gridHeight;
    private int buttonSize = 36;
    private int spacing = 12;

    private int currentPage = 0;
    private static final int COLUMNS = 5;
    private static final int ROWS = 4;
    private static final int PAGE_SIZE = COLUMNS * ROWS;
    private final List<AbstractWidget> pageWidgets = new ArrayList<>();
    private List<String> matchingMaterials = List.of();
    private EditBox searchBox;
    private String query = "";

    private static final String[] MATERIALS = {
            "white_concrete",
            "oak_planks", "spruce_planks", "birch_planks",
            "jungle_planks", "acacia_planks", "dark_oak_planks",
            "mangrove_planks", "cherry_planks", "bamboo_planks",
            "crimson_planks", "warped_planks",
            "bricks", "stone_bricks", "mossy_stone_bricks",
            "deepslate_bricks", "mud_bricks", "nether_bricks",
            "red_nether_bricks", "end_stone_bricks",
            "purpur_block", "prismarine_bricks", "stone",
            "smooth_stone", "smooth_sandstone", "smooth_red_sandstone",
            "polished_andesite", "polished_diorite", "polished_granite",
            "quartz_block", "coal_block", "amethyst_block",
            "copper_block", "redstone_block", "lapis_block",
            "iron_block", "gold_block", "diamond_block",
            "emerald_block", "netherite_block"
    };

    public MaterialPickerScreen(Screen parentScreen) {
        super(Component.translatable("gui.signbuilder.select_material"));
        this.parentScreen = parentScreen;
    }

    @Override
    protected void init() {
        pageWidgets.clear();
        buttonSize = 30;
        spacing = 5;
        updateGridSize();
        while (buttonSize > 12 && (gridWidth > width - 28 || gridHeight > height - 96)) {
            buttonSize--;
            spacing = Math.max(2, buttonSize / 6);
            updateGridSize();
        }

        startX = (width - gridWidth) / 2;
        startY = (height - gridHeight + 16) / 2;
        searchBox = new EditBox(font, startX + 5, startY - 22, gridWidth - 10, 12,
                Component.translatable("itemGroup.search"));
        searchBox.setBordered(false);
        searchBox.setHint(Component.translatable("itemGroup.search"));
        searchBox.setMaxLength(48);
        searchBox.setValue(query);
        searchBox.setResponder(value -> {
            query = value;
            currentPage = 0;
            rebuildGrid();
        });
        addRenderableWidget(searchBox);
        rebuildGrid();
    }

    private void updateGridSize() {
        gridWidth = buttonSize * COLUMNS + spacing * (COLUMNS - 1);
        gridHeight = buttonSize * ROWS + spacing * (ROWS - 1);
    }

    private void rebuildGrid() {
        pageWidgets.forEach(this::removeWidget);
        pageWidgets.clear();
        String search = SignBuilderUi.normalizeSearch(query);
        matchingMaterials = new ArrayList<>();
        for (String key : MATERIALS) {
            if (SignBuilderUi.matchesSearch(search, key, Component.translatable("material.signbuilder." + key))) {
                matchingMaterials.add(key);
            }
        }

        currentPage = Math.min(currentPage, pageCount() - 1);
        int start = currentPage * PAGE_SIZE;
        int end = Math.min(start + PAGE_SIZE, matchingMaterials.size());
        for (int i = start; i < end; i++) {
            int slot = i - start;
            int x = startX + slot % COLUMNS * (buttonSize + spacing);
            int y = startY + slot / COLUMNS * (buttonSize + spacing);
            String key = matchingMaterials.get(i);
            String materialId = "minecraft:" + key;
            ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.getValue(ResourceLocation.withDefaultNamespace(key)));
            addPageWidget(new VisualMaterialButton(x, y, buttonSize, buttonSize, materialId, key, icon));
        }

        int footerY = startY + gridHeight + 8;
        int navWidth = 22;
        int gap = 4;
        var previous = new SignBuilderUi.ActionButton(startX, footerY, navWidth, 18, Component.literal("<"), false, () -> {
            currentPage--;
            rebuildGrid();
        });
        previous.active = currentPage > 0;
        addPageWidget(previous);

        var next = new SignBuilderUi.ActionButton(startX + navWidth + gap, footerY, navWidth, 18, Component.literal(">"), false, () -> {
            currentPage++;
            rebuildGrid();
        });
        next.active = currentPage + 1 < pageCount();
        addPageWidget(next);

        int backWidth = gridWidth / 3;
        addPageWidget(new SignBuilderUi.ActionButton(startX + gridWidth - backWidth, footerY, backWidth, 18,
                Component.translatable("gui.signbuilder.back"), false, this::onClose));
    }

    private void addPageWidget(AbstractWidget widget) {
        pageWidgets.add(addRenderableWidget(widget));
    }

    private int pageCount() {
        return Math.max(1, (matchingMaterials.size() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parentScreen);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        int panelX = startX - 10;
        int panelY = startY - 52;
        int panelWidth = gridWidth + 20;
        SignBuilderUi.drawPanel(graphics, panelX, panelY, panelWidth, gridHeight + 88);
        SignBuilderUi.drawHeader(graphics, font, panelX + 1, panelY + 1, panelWidth - 2, title, null);
        SignBuilderUi.drawInset(graphics, startX, startY - 25, gridWidth, 18, searchBox.isFocused());
        if (matchingMaterials.isEmpty()) {
            SignBuilderUi.drawControlLabel(graphics, font, Component.translatable("gui.signbuilder.search.empty"),
                    startX, startY, gridWidth, gridHeight, SignBuilderUi.MUTED);
        }
        SignBuilderUi.drawControlLabel(graphics, font, Component.literal((currentPage + 1) + " / " + pageCount()),
                startX + 48, startY + gridHeight + 8, gridWidth - gridWidth / 3 - 48, 18, SignBuilderUi.MUTED);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private static class VisualMaterialButton extends AbstractButton {
        private final String materialId;
        private final ItemStack iconStack;

        public VisualMaterialButton(int x, int y, int width, int height, String materialId, String translationKey, ItemStack iconStack) {
            super(x, y, width, height, Component.translatable("material.signbuilder." + translationKey));
            this.materialId = materialId;
            this.iconStack = iconStack;
            this.setTooltip(Tooltip.create(this.getMessage().copy().withStyle(net.minecraft.ChatFormatting.GOLD)));
        }

        @Override
        public void renderWidget(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            SignBuilderUi.drawControl(graphics, getX(), getY(), width, height,
                    SignBuilderUi.ACCENT, false, isHoveredOrFocused(), true);
            int iconX = getX() + width / 2;
            int iconY = getY() + height / 2;
            float scale = Math.min(1.0F, (width - 4) / 16.0F);
            graphics.pose().pushPose();
            graphics.pose().translate(iconX, iconY, 0);
            graphics.pose().scale(scale, scale, 1.0F);
            graphics.renderItem(this.iconStack, -8, -8);
            graphics.pose().popPose();
        }

        @Override
        public void onPress() {
            com.boran.signbuilder.network.ModMessages.sendToServer(
                    new com.boran.signbuilder.network.BrushColorPacket(this.materialId));
            net.minecraft.client.Minecraft.getInstance().setScreen(null);
        }

        @Override
        protected void updateWidgetNarration(@NotNull NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }
}
