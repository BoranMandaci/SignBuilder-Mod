package com.boran.signbuilder.block;

import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.List;

final class SilkSignDrop {
    private SilkSignDrop() {}

    static boolean preserve(List<ItemStack> drops, LootContext.Builder params, Item signItem) {
        ItemStack tool = params.getOptionalParameter(LootContextParams.TOOL);
        var entity = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        if (drops.isEmpty() || tool == null || !(tool.getItem() instanceof PickaxeItem)
                || entity == null || EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SILK_TOUCH, tool) == 0) return false;
        boolean preserved = false;
        for (ItemStack drop : drops) {
            if (drop.is(signItem)) {
                BlockItem.setBlockEntityData(drop, entity.getType(), entity.saveWithoutMetadata());
                preserved = true;
            }
        }
        return preserved;
    }
}
