package com.boran.signbuilder.item;

import com.boran.signbuilder.SignBuilder;
import com.boran.signbuilder.block.LetterBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class LetterCaseItem extends BundleItem {
    public static final int CAPACITY = 64;

    public LetterCaseItem(Properties properties) {
        super(properties);
    }

    static boolean accepts(Item item) {
        return item instanceof BlockItem blockItem && blockItem.getBlock() instanceof LetterBlock
                && Registry.BLOCK.getKey(blockItem.getBlock()).getNamespace().equals(SignBuilder.MODID);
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

    private static List<ItemStack> contents(ItemStack letterCase) {
        if (!letterCase.hasTag()) return List.of();
        var glyphs = new ArrayList<ItemStack>();
        for (Tag entry : letterCase.getTag().getList("Items", Tag.TAG_COMPOUND)) {
            glyphs.add(ItemStack.of((CompoundTag) entry));
        }
        return glyphs;
    }

    private static void setContents(ItemStack letterCase, List<ItemStack> glyphs) {
        if (glyphs.isEmpty()) {
            letterCase.removeTagKey("Items");
            return;
        }
        var tags = new ListTag();
        for (var glyph : glyphs) tags.add(glyph.save(new CompoundTag()));
        letterCase.getOrCreateTag().put("Items", tags);
    }

    public static boolean canCycleGlyph(ItemStack stack) {
        return stack.getItem() instanceof LetterCaseItem && contents(stack).size() > 1;
    }

    public static void cycleGlyph(ItemStack stack, boolean forward) {
        if (!canCycleGlyph(stack)) return;
        var glyphs = contents(stack);
        // The vanilla bundle takes its first stack. Keep that stack in sync with the tooltip.
        Collections.rotate(glyphs, forward ? -1 : 1);
        setContents(stack, glyphs);
    }

    static int count(ItemStack letterCase, Item item) {
        int result = 0;
        for (ItemStack stack : contents(letterCase)) {
            if (stack.is(item)) result += stack.getCount();
        }
        return result;
    }

    static ItemStack take(ItemStack letterCase, Item item, int amount) {
        ItemStack taken = ItemStack.EMPTY;
        List<ItemStack> remaining = new ArrayList<>();
        int count = 0;
        for (ItemStack stack : contents(letterCase)) {
            if (stack.is(item) && count < amount) {
                int removed = Math.min(amount - count, stack.getCount());
                if (taken.isEmpty()) taken = com.boran.signbuilder.util.SignItemData.copyWithCount(stack, 1);
                count += removed;
                if (removed < stack.getCount()) remaining.add(com.boran.signbuilder.util.SignItemData.copyWithCount(stack, stack.getCount() - removed));
            } else {
                remaining.add(stack.copy());
            }
        }
        if (count > 0) {
            setContents(letterCase, remaining);
            // The representative glyph's NBT describes the placed block.
            taken.setCount(count);
        }
        return taken;
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level level, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, level, lines, flag);
        int stored = 0;
        for (ItemStack glyph : contents(stack)) stored += glyph.getCount();
        lines.add(Component.translatable("tooltip.signbuilder.letter_case.capacity", stored, CAPACITY)
                .withStyle(stored >= CAPACITY ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        if (canCycleGlyph(stack)) {
            lines.add(Component.literal("→ ").append(contents(stack).iterator().next().getHoverName())
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
