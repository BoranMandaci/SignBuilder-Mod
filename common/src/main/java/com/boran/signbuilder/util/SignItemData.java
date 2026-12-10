package com.boran.signbuilder.util;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import java.util.function.Consumer;

public final class SignItemData {
    private SignItemData() {}

    public static CompoundTag read(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().copy() : new CompoundTag();
    }

    public static CompoundTag readBlock(ItemStack stack) {
        CompoundTag tag = stack.getTagElement("BlockEntityTag");
        return tag == null ? new CompoundTag() : tag.copy();
    }

    public static void update(ItemStack stack, Consumer<CompoundTag> change) {
        change.accept(stack.getOrCreateTag());
    }

    public static void updateBlock(ItemStack stack, Consumer<CompoundTag> change) {
        change.accept(stack.getOrCreateTagElement("BlockEntityTag"));
    }

    public static ItemStack copyWithCount(ItemStack stack, int count) {
        ItemStack copy = stack.copy();
        copy.setCount(count);
        return copy;
    }
}
