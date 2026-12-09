package com.boran.signbuilder.item;

import com.boran.signbuilder.SignBuilder;
import com.boran.signbuilder.block.LetterBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.BundleContents;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class LetterCaseItem extends BundleItem {
    public static final int CAPACITY = 64;

    public LetterCaseItem(Properties properties) {
        super(properties.component(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY));
    }

    static boolean accepts(Item item) {
        return item instanceof BlockItem blockItem && blockItem.getBlock() instanceof LetterBlock
                && BuiltInRegistries.BLOCK.getKey(blockItem.getBlock()).getNamespace().equals(SignBuilder.MODID);
    }

    private static boolean rejectedInsertion(ItemStack stack, ClickAction action, Player player) {
        if (action != ClickAction.SECONDARY || stack.isEmpty()) return false;
        if (accepts(stack.getItem()) && stack.getMaxStackSize() <= CAPACITY) return false;
        player.playSound(SoundEvents.DISPENSER_FAIL, 0.8f, 1.0f);
        return true;
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack stack, Slot slot, ClickAction action, Player player) {
        return rejectedInsertion(slot.getItem(), action, player) || super.overrideStackedOnOther(stack, slot, action, player);
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack other, Slot slot,
                                            ClickAction action, Player player, SlotAccess carried) {
        return rejectedInsertion(other, action, player) || super.overrideOtherStackedOnMe(stack, other, slot, action, player, carried);
    }

    private static BundleContents contents(ItemStack letterCase) {
        return letterCase.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY);
    }

    public static boolean canCycleGlyph(ItemStack stack) {
        return stack.getItem() instanceof LetterCaseItem && contents(stack).size() > 1;
    }

    public static void cycleGlyph(ItemStack stack, boolean forward) {
        if (!canCycleGlyph(stack)) return;
        var glyphs = new ArrayList<ItemStack>();
        contents(stack).items().forEach(glyphs::add);
        // The 1.21.1 bundle always takes its first stack. Rotating it also updates the stock tooltip.
        Collections.rotate(glyphs, forward ? -1 : 1);
        stack.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(glyphs));
    }

    static int count(ItemStack letterCase, Item item) {
        int result = 0;
        for (ItemStack stack : contents(letterCase).items()) {
            if (stack.is(item)) result += stack.getCount();
        }
        return result;
    }

    static ItemStack take(ItemStack letterCase, Item item, int amount) {
        ItemStack taken = ItemStack.EMPTY;
        List<ItemStack> remaining = new ArrayList<>();
        int count = 0;
        for (ItemStack stack : contents(letterCase).items()) {
            if (stack.is(item) && count < amount) {
                int removed = Math.min(amount - count, stack.getCount());
                if (taken.isEmpty()) taken = stack.copyWithCount(1);
                count += removed;
                if (removed < stack.getCount()) remaining.add(stack.copyWithCount(stack.getCount() - removed));
            } else {
                remaining.add(stack.copy());
            }
        }
        if (count > 0) {
            letterCase.set(DataComponents.BUNDLE_CONTENTS,
                    remaining.isEmpty() ? BundleContents.EMPTY : new BundleContents(remaining));
            // The representative glyph's components describe the placed block.
            taken.setCount(count);
        }
        return taken;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        int stored = 0;
        for (ItemStack glyph : contents(stack).items()) stored += glyph.getCount();
        lines.add(Component.translatable("tooltip.signbuilder.letter_case.capacity", stored, CAPACITY)
                .withStyle(stored >= CAPACITY ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        if (canCycleGlyph(stack)) {
            lines.add(Component.literal("→ ").append(contents(stack).items().iterator().next().getHoverName())
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
