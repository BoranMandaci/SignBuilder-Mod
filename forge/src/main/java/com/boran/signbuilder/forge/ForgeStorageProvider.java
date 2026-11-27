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

    private ForgeStorageProvider() {
    }

    public static void register() {
        StorageAccess.setPlatformProvider(new ForgeStorageProvider());
    }

    @Override
    public boolean isStorage(Level level, BlockPos pos, BlockState state, BlockEntity be, Direction preferredFace) {
        if (be == null) return false;
        return resolveHandler(be, preferredFace) != null;
    }

    @Override
    public StorageAccess.StorageViewHandle open(Level level, BlockPos pos, BlockState state, BlockEntity be, Direction preferredFace) {
        if (be == null) return null;
        IItemHandler handler = resolveHandler(be, preferredFace);
        if (handler == null || handler.getSlots() <= 0) return null;

        int slots = Math.min(handler.getSlots(), StorageAccess.MAX_SLOTS_PER_STORAGE);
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
                    ItemStack stack = handler.getStackInSlot(i);
                    int count = stack.isEmpty() ? 0 : stack.getCount();
                    int rawLimit = Math.max(1, handler.getSlotLimit(i));
                    int effectiveCap = StorageAccess.computeEffectiveSlotCapacity(stack, count, rawLimit);
                    visitor.accept(stack, count, effectiveCap);
                }
            }
        };
    }

    private static IItemHandler resolveHandler(BlockEntity be, Direction preferredFace) {
        if (preferredFace != null) {
            IItemHandler sided = be.getCapability(ForgeCapabilities.ITEM_HANDLER, preferredFace).orElse(null);
            if (sided != null && sided.getSlots() > 0) {
                return sided;
            }
        }
        IItemHandler unsided = be.getCapability(ForgeCapabilities.ITEM_HANDLER, null).orElse(null);
        if (unsided != null && unsided.getSlots() > 0) {
            return unsided;
        }
        for (Direction dir : Direction.values()) {
            if (dir == preferredFace) continue;
            IItemHandler sided = be.getCapability(ForgeCapabilities.ITEM_HANDLER, dir).orElse(null);
            if (sided != null && sided.getSlots() > 0) {
                return sided;
            }
        }
        return null;
    }
}
