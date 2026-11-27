package com.boran.signbuilder.forge;

import com.boran.signbuilder.util.StorageAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;

public final class ForgeStorageProvider implements StorageAccess.PlatformProvider {

    private static final Direction[] DIRECTIONS = Direction.values();

    private static IItemHandler findHandler(Level level, BlockPos pos, BlockState state, BlockEntity be, Direction preferredFace) {
        if (be == null) return null;
        IItemHandler handler = be.getCapability(ForgeCapabilities.ITEM_HANDLER, null).resolve().orElse(null);
        if (handler != null && handler.getSlots() > 0) {
            return handler;
        }
        if (preferredFace != null) {
            handler = be.getCapability(ForgeCapabilities.ITEM_HANDLER, preferredFace).resolve().orElse(null);
            if (handler != null && handler.getSlots() > 0) {
                return handler;
            }
        }
        for (Direction dir : DIRECTIONS) {
            if (dir == preferredFace) continue;
            handler = be.getCapability(ForgeCapabilities.ITEM_HANDLER, dir).resolve().orElse(null);
            if (handler != null && handler.getSlots() > 0) {
                return handler;
            }
        }
        return null;
    }

    @Override
    public boolean isStorage(Level level, BlockPos pos, BlockState state, BlockEntity be, Direction preferredFace) {
        return findHandler(level, pos, state, be, preferredFace) != null;
    }

    @Override
    public StorageAccess.StorageViewHandle open(Level level, BlockPos pos, BlockState state, BlockEntity be, Direction preferredFace) {
        IItemHandler handler = findHandler(level, pos, state, be, preferredFace);
        if (handler == null) return null;
        int slots = Math.min(Math.max(0, handler.getSlots()), StorageAccess.MAX_SLOTS_PER_STORAGE);
        if (slots <= 0) return null;
        return new StorageAccess.StorageViewHandle() {
            @Override
            public Object identityKey() {
                return handler;
            }

            @Override
            public int slotCount() {
                return slots;
            }

            @Override
            public void forEachSlot(StorageAccess.SlotVisitor visitor) {
                for (int i = 0; i < slots; i++) {
                    try {
                        ItemStack stack = handler.getStackInSlot(i);
                        int limit = Math.max(1, handler.getSlotLimit(i));
                        if (stack != null && !stack.isEmpty()) {
                            int count = stack.getCount();
                            visitor.accept(stack, count, StorageAccess.computeEffectiveSlotCapacity(stack, count, limit));
                        } else {
                            visitor.accept(ItemStack.EMPTY, 0, limit);
                        }
                    } catch (Throwable ignored) {}
                }
            }
        };
    }
}
