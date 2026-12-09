package com.boran.signbuilder.block;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.List;

final class SilkSignDrop {
    private SilkSignDrop() {}

    static boolean preserve(List<ItemStack> drops, LootParams.Builder params, Item signItem) {
        ItemStack tool = params.getOptionalParameter(LootContextParams.TOOL);
        if (drops.isEmpty() || tool == null || !tool.is(ItemTags.PICKAXES)
                || !(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof BlockEntity entity)) return false;
        var registries = params.getLevel().registryAccess();
        var silkTouch = registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH);
        if (EnchantmentHelper.getItemEnchantmentLevel(silkTouch, tool) == 0) return false;
        boolean preserved = false;
        for (ItemStack drop : drops) {
            if (drop.is(signItem)) {
                BlockItem.setBlockEntityData(drop, entity.getType(), entity.saveWithoutMetadata(registries));
                preserved = true;
            }
        }
        return preserved;
    }
}
