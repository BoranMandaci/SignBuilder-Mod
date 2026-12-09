package com.boran.signbuilder.block;

import com.boran.signbuilder.item.SignBlueprintItem;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.component.BlockItemStateProperties;

import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public enum SignStructure implements StringRepresentable {
    WOOD("wood"), METAL("metal"), STONE("stone"), COPPER("copper");

    private final String id;

    SignStructure(String id) {
        this.id = id;
    }

    @Override
    public String getSerializedName() { return id; }

    public String labelKey() { return "gui.signbuilder.structure." + id; }

    public static SignStructure fromId(int id) {
        return id >= 0 && id < values().length ? values()[id] : WOOD;
    }

    public Item archCoating() {
        return switch (this) {
            case WOOD -> Items.SPRUCE_PLANKS;
            case METAL -> Items.IRON_INGOT;
            case STONE -> Items.STONE_BRICKS;
            case COPPER -> Items.COPPER_INGOT;
        };
    }

    public boolean payForChange(Player player, int count) {
        if (player.isCreative() || count == 0) return true;
        Item material = archCoating();
        int available = SignBlueprintItem.countItemInInventory(player, material);
        if (available < count) {
            SignBlueprintItem.sendMissingMaterialsMessage(player, Map.of(material, count - available));
            return false;
        }
        SignBlueprintItem.takeMaterials(player.getInventory(), material, count);
        return true;
    }

    public float miningProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness == -1) return 0;
        BlockState surface = (this == WOOD ? Blocks.SPRUCE_PLANKS : Blocks.STONE).defaultBlockState();
        return player.getDestroySpeed(surface) / hardness / (player.hasCorrectToolForDrops(state) ? 30 : 100);
    }

    public void setDropAppearance(ItemStack stack, String itemName) {
        if (this == WOOD) return;
        stack.set(DataComponents.BLOCK_STATE, stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY)
                .with(SignpostBlock.STRUCTURE, this));
        stack.set(DataComponents.ITEM_MODEL, ResourceLocation.fromNamespaceAndPath("signbuilder", itemName + "_" + id));
    }

}
