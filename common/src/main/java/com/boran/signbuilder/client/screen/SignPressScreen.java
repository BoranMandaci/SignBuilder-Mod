package com.boran.signbuilder.client.screen;

import com.boran.signbuilder.menu.SignPressMenu;
import com.boran.signbuilder.network.ModMessages;
import com.boran.signbuilder.network.SignPressCraftC2SPacket;
import com.boran.signbuilder.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.Screen;
import com.boran.signbuilder.client.gui.GuiEditBox;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.lwjgl.glfw.GLFW;

import java.util.List;

public class SignPressScreen extends AbstractContainerScreen<SignPressMenu> {

    private float scrollOffs = 0.0F;
    private boolean scrolling = false;
    private int startIndex = 0;
    private final int columns = 4;
    private final int visibleRows = 3;
    private String selectedBlock = "";

    private static final List<String> ALL_BLOCKS = List.of(
            "backplate",
            "letter_a", "letter_b", "letter_c", "letter_d", "letter_e", "letter_f", "letter_g", "letter_h", "letter_i", "letter_j", "letter_k", "letter_l", "letter_m", "letter_n", "letter_o", "letter_p", "letter_q", "letter_r", "letter_s", "letter_t", "letter_u", "letter_v", "letter_w", "letter_x", "letter_y", "letter_z",
            "letter_a_de", "letter_c_tr", "letter_g_tr", "letter_i_tr", "letter_o_tr", "letter_s_tr", "letter_u_tr", "letter_eszett",
            "number_0", "number_1", "number_2", "number_3", "number_4", "number_5", "number_6", "number_7", "number_8", "number_9",
            "arrow_up", "arrow_down", "arrow_left", "arrow_right", "arrow_left_up", "arrow_right_up", "arrow_left_down", "arrow_right_down",
            "symbol_plus", "symbol_minus", "symbol_cross", "symbol_divide", "symbol_equals", "symbol_percent",
            "symbol_greater_than", "symbol_less_than", "symbol_tilde",
            "symbol_dot_left", "symbol_dot_center", "symbol_dot_right", "symbol_comma",
            "symbol_question", "symbol_exclamation", "symbol_colon", "symbol_semicolon", "symbol_apostrophe", "symbol_quotes",
            "symbol_slash", "symbol_backslash",
            "symbol_bracket_left", "symbol_bracket_right", "symbol_bracket_double",
            "symbol_square_bracket_left", "symbol_square_bracket_right", "symbol_square_bracket_double",
            "symbol_hashtag", "symbol_heart", "symbol_star", "symbol_at", "symbol_ampersand",
            "symbol_asterisk", "symbol_checkmark", "symbol_infinity",
            "symbol_circle", "symbol_diamond", "symbol_note", "symbol_note_double",
            "symbol_skull", "symbol_key", "symbol_lock", "symbol_trophy", "symbol_lightning",
            "symbol_cutlery", "symbol_accessibility",
            "symbol_dollar", "symbol_euro", "symbol_pound", "symbol_yen", "symbol_tl",
            "symbol_bitcoin"
    );

    private List<String> visibleBlocks = ALL_BLOCKS;
    private GuiEditBox searchBox;
    private String recipeFilter = "";
    private int unfilteredRow;
    private final ItemStack concreteIcon = new ItemStack(Items.WHITE_CONCRETE);

    public SignPressScreen(SignPressMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = SignPressMenu.HOTBAR_TOP + 24;
    }

    @Override
    protected void init() {
        super.init();
        searchBox = new GuiEditBox(font, leftPos + 94, topPos + 4, 71, 11, Component.translatable("itemGroup.search"));
        searchBox.setBordered(false);
        searchBox.setHint(Component.translatable("itemGroup.search"));
        searchBox.setMaxLength(40);
        searchBox.setValue(recipeFilter);
        searchBox.setResponder(ignored -> updateSearch());
        addRenderableWidget(searchBox);
    }

    private void updateSearch() {
        // GuiEditBox also notifies its responder when the caret moves.
        String search = SignBuilderUi.normalizeSearch(searchBox.getValue());
        String oldSearch = SignBuilderUi.normalizeSearch(recipeFilter);
        recipeFilter = searchBox.getValue();
        if (search.equals(oldSearch)) {
            return;
        }
        if (oldSearch.isEmpty()) {
            unfilteredRow = startIndex / columns;
        }
        visibleBlocks = search.isEmpty() ? ALL_BLOCKS : ALL_BLOCKS.stream()
                .filter(id -> SignBuilderUi.matchesSearch(search, id, Component.translatable("block.signbuilder." + id)))
                .toList();
        int row = search.isEmpty() ? Math.min(unfilteredRow, getOffs()) : 0;
        startIndex = row * columns;
        scrollOffs = getOffs() == 0 ? 0.0F : (float) row / getOffs();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (searchBox.isFocused() && keyCode != GLFW.GLFW_KEY_ESCAPE && keyCode != GLFW.GLFW_KEY_TAB) {
            searchBox.keyPressed(keyCode, scanCode, modifiers);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    protected int getOffs() {
        return Math.max(0, (visibleBlocks.size() + columns - 1) / columns - visibleRows);
    }

    private boolean isScrollBarActive() {
        return visibleBlocks.size() > 12;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        this.scrolling = false;
        if (searchBox.isFocused() && !searchBox.isMouseOver(mouseX, mouseY)) {
            setFocused(null);
        }

        if (this.isScrollBarActive()) {
            int scrollX = this.leftPos + 122;
            int scrollY = this.topPos + 16;
            if (mouseX >= scrollX && mouseX < scrollX + 6 && mouseY >= scrollY && mouseY < scrollY + 54) {
                this.scrolling = true;
                int maxScrollY = scrollY + 54;
                this.scrollOffs = ((float)mouseY - (float)scrollY - 7.5F) / ((float)(maxScrollY - scrollY) - 15.0F);
                this.scrollOffs = Mth.clamp(this.scrollOffs, 0.0F, 1.0F);
                this.startIndex = (int)((double)(this.scrollOffs * (float)this.getOffs()) + 0.5D) * columns;
                return true;
            }
        }

        if (button == 0) {
            int startX = leftPos + 48;
            int startY = topPos + 16;

            for (int i = 0; i < 12; i++) {
                int blockIndex = this.startIndex + i;
                if (blockIndex < visibleBlocks.size()) {
                    int slotX = startX + (i % columns) * 18;
                    int slotY = startY + (i / columns) * 18;

                    if (mouseX >= slotX && mouseX < slotX + 18 && mouseY >= slotY && mouseY < slotY + 18) {
                        this.selectedBlock = visibleBlocks.get(blockIndex);

                        boolean isShift = Screen.hasShiftDown();

                        if (this.minecraft != null && this.minecraft.player != null) {
                            this.minecraft.player.playSound(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F, 1.0F);
                        }

                        ModMessages.sendToServer(new SignPressCraftC2SPacket(this.selectedBlock, isShift));
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.scrolling && this.isScrollBarActive()) {
            int scrollY = this.topPos + 16;
            int maxScrollY = scrollY + 54;
            this.scrollOffs = ((float)mouseY - (float)scrollY - 7.5F) / ((float)(maxScrollY - scrollY) - 15.0F);
            this.scrollOffs = Mth.clamp(this.scrollOffs, 0.0F, 1.0F);
            this.startIndex = (int)((double)(this.scrollOffs * (float)this.getOffs()) + 0.5D) * columns;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            this.scrolling = false;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (this.isScrollBarActive()) {
            int maxRows = this.getOffs();
            this.scrollOffs = (float)((double)this.scrollOffs - delta / (double)maxRows);
            this.scrollOffs = Mth.clamp(this.scrollOffs, 0.0F, 1.0F);
            this.startIndex = (int)((double)(this.scrollOffs * (float)maxRows) + 0.5D) * columns;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public void render(com.mojang.blaze3d.vertex.PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
        GuiGraphics guiGraphics = new GuiGraphics(poseStack);
        renderBackground(poseStack);
        super.render(poseStack, mouseX, mouseY, partialTick);
        renderTooltip(poseStack, mouseX, mouseY);

        int startX = leftPos + 48;
        int startY = topPos + 16;
        for (int i = 0; i < 12; i++) {
            int blockIndex = this.startIndex + i;
            if (blockIndex < visibleBlocks.size()) {
                int slotX = startX + (i % columns) * 18;
                int slotY = startY + (i / columns) * 18;

                if (mouseX >= slotX && mouseX < slotX + 18 && mouseY >= slotY && mouseY < slotY + 18) {
                    String blockName = visibleBlocks.get(blockIndex);
                    ItemStack itemStack = new ItemStack(Registry.ITEM.get(new ResourceLocation("signbuilder", blockName)));
                    guiGraphics.renderTooltip(this.font, itemStack, mouseX, mouseY);
                }
            }
        }
        GuiGraphics.flushTooltip();
    }

    @Override
    protected void renderBg(com.mojang.blaze3d.vertex.PoseStack poseStack, float partialTick, int mouseX, int mouseY) {
        GuiGraphics guiGraphics = new GuiGraphics(poseStack);
        SignBuilderUi.drawPanel(guiGraphics, leftPos, topPos, imageWidth, imageHeight);

        SignBuilderUi.drawHeader(guiGraphics, font, leftPos + 1, topPos + 1, imageWidth - 2, 14,
                Component.empty(), null, SignBuilderUi.ACCENT);
        SignBuilderUi.drawInset(guiGraphics, leftPos + 90, topPos + 2, 78, 13, searchBox.isFocused());

        drawDarkSlot(guiGraphics, leftPos + 25, topPos + 34, 18, 18);
        drawDarkSlot(guiGraphics, leftPos + 138, topPos + 29, 26, 26);

        int startX = leftPos + 48;
        int startY = topPos + 16;

        for (int i = 0; i < 12; i++) {
            int blockIndex = this.startIndex + i;
            int slotX = startX + (i % columns) * 18;
            int slotY = startY + (i / columns) * 18;

            drawDarkSlot(guiGraphics, slotX, slotY, 18, 18);

            if (blockIndex < visibleBlocks.size()) {
                String blockName = visibleBlocks.get(blockIndex);

                if (blockName.equals(this.selectedBlock)) {
                    guiGraphics.fill(slotX, slotY, slotX + 18, slotY + 18, 0x88FFC857);
                    guiGraphics.fill(slotX + 1, slotY + 1, slotX + 17, slotY + 17, 0xFF1B222B);
                }

                ItemStack itemStack = new ItemStack(Registry.ITEM.get(new ResourceLocation("signbuilder", blockName)));
                guiGraphics.renderItem(itemStack, slotX + 1, slotY + 1);

                if (mouseX >= slotX && mouseX < slotX + 18 && mouseY >= slotY && mouseY < slotY + 18) {
                    guiGraphics.fill(slotX + 1, slotY + 1, slotX + 17, slotY + 17, 0x38FFFFFF);
                }
            }
        }

        if (visibleBlocks.isEmpty()) {
            SignBuilderUi.drawControlLabel(guiGraphics, font, Component.translatable("gui.signbuilder.search.empty"),
                    startX, startY, 72, 54, SignBuilderUi.MUTED);
        }

        int scrollX = leftPos + 122;
        int scrollY = topPos + 16;

        guiGraphics.fill(scrollX, scrollY, scrollX + 6, scrollY + 54, 0xFF111820);

        if (this.isScrollBarActive()) {
            int thumbHeight = 15;
            int thumbY = scrollY + (int) ((54 - thumbHeight) * this.scrollOffs);

            guiGraphics.fill(scrollX, thumbY, scrollX + 6, thumbY + thumbHeight, 0xFFB88C3F);
            guiGraphics.fill(scrollX, thumbY, scrollX + 5, thumbY + 1, 0xFFFFDE91);
            guiGraphics.fill(scrollX, thumbY, scrollX + 1, thumbY + thumbHeight, 0xFFFFDE91);
            guiGraphics.fill(scrollX + 5, thumbY + 1, scrollX + 6, thumbY + thumbHeight, 0xFF674D24);
            guiGraphics.fill(scrollX + 1, thumbY + thumbHeight - 1, scrollX + 6, thumbY + thumbHeight, 0xFF674D24);

            guiGraphics.fill(scrollX + 2, thumbY + 5, scrollX + 5, thumbY + 6, 0xFF4A4D53);
            guiGraphics.fill(scrollX + 2, thumbY + 7, scrollX + 5, thumbY + 8, 0xFF4A4D53);
            guiGraphics.fill(scrollX + 2, thumbY + 9, scrollX + 5, thumbY + 10, 0xFF4A4D53);
        }

        int recipeY = topPos + 77;
        SignBuilderUi.drawInset(guiGraphics, leftPos + 8, recipeY, imageWidth - 16, 24, false);
        guiGraphics.renderItem(concreteIcon, leftPos + 12, recipeY + 4);
        Component recipe = Component.literal(SignPressMenu.CONCRETE_PER_SIGN + " × ")
                .append(concreteIcon.getHoverName()).append(" → 1");
        SignBuilderUi.drawText(guiGraphics, font, recipe, leftPos + 33, recipeY + 3, imageWidth - 46, SignBuilderUi.TEXT);
        SignBuilderUi.drawText(guiGraphics, font, Component.translatable("gui.signbuilder.press.craft_max_hint"),
                leftPos + 33, recipeY + 13, imageWidth - 46, SignBuilderUi.MUTED);

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawDarkSlot(guiGraphics, leftPos + 7 + col * 18, topPos + SignPressMenu.INVENTORY_TOP - 1 + row * 18, 18, 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            drawDarkSlot(guiGraphics, leftPos + 7 + col * 18, topPos + SignPressMenu.HOTBAR_TOP - 1, 18, 18);
        }
    }

    private void drawDarkSlot(GuiGraphics guiGraphics, int x, int y, int width, int height) {
        SignBuilderUi.drawInset(guiGraphics, x, y, width, height, false);
    }

    @Override
    protected void renderLabels(com.mojang.blaze3d.vertex.PoseStack poseStack, int mouseX, int mouseY) {
        GuiGraphics guiGraphics = new GuiGraphics(poseStack);
        SignBuilderUi.drawText(guiGraphics, font, title, 8, 4, 78, SignBuilderUi.TEXT);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, 8, SignPressMenu.INVENTORY_TOP - 11, SignBuilderUi.MUTED, false);
    }
}
