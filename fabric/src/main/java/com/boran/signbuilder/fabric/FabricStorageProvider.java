package com.boran.signbuilder.fabric;

import com.boran.signbuilder.util.StorageAccess;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

public final class FabricStorageProvider implements StorageAccess.PlatformProvider {

    private static final Direction[] DIRECTIONS = Direction.values();

    private static Storage<ItemVariant> findStorage(Level level, BlockPos pos, BlockState state, BlockEntity be, Direction preferredFace) {
        Storage<ItemVariant> storage = ItemStorage.SIDED.find(level, pos, state, be, null);
        if (isNonEmptyStorage(storage)) {
            return storage;
        }
        if (preferredFace != null) {
            storage = ItemStorage.SIDED.find(level, pos, state, be, preferredFace);
            if (isNonEmptyStorage(storage)) {
                return storage;
            }
        }
        for (Direction dir : DIRECTIONS) {
            if (dir == preferredFace) continue;
            storage = ItemStorage.SIDED.find(level, pos, state, be, dir);
            if (isNonEmptyStorage(storage)) {
                return storage;
            }
        }
        return null;
    }

    private static boolean isNonEmptyStorage(Storage<ItemVariant> storage) {
        if (storage == null || storage == Storage.<ItemVariant>empty()) return false;
        try {
            return storage.iterator().hasNext();
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public boolean isStorage(Level level, BlockPos pos, BlockState state, BlockEntity be, Direction preferredFace) {
        return findStorage(level, pos, state, be, preferredFace) != null;
    }

    @Override
    public StorageAccess.StorageViewHandle open(Level level, BlockPos pos, BlockState state, BlockEntity be, Direction preferredFace) {
        Storage<ItemVariant> storage = findStorage(level, pos, state, be, preferredFace);
        if (storage == null) return null;

        List<StorageView<ItemVariant>> views = new ArrayList<>();
        try {
            for (StorageView<ItemVariant> view : storage) {
                if (view != null) {
                    views.add(view);
                    if (views.size() >= StorageAccess.MAX_SLOTS_PER_STORAGE) {
                        break;
                    }
                }
            }
        } catch (Throwable ignored) {}

        if (views.isEmpty()) return null;

        return new StorageAccess.StorageViewHandle() {
            @Override
            public Object identityKey() {
                return storage;
            }

            @Override
            public int slotCount() {
                return views.size();
            }

            @Override
            public void forEachSlot(StorageAccess.SlotVisitor visitor) {
                for (StorageView<ItemVariant> view : views) {
                    try {
                        int cap = Math.max(1, StorageAccess.clampLongToInt(view.getCapacity()));
                        if (!view.isResourceBlank()) {
                            int amt = StorageAccess.clampLongToInt(view.getAmount());
                            if (amt > 0) {
                                ItemStack template = view.getResource().toStack(1);
                                if (!template.isEmpty()) {
                                    visitor.accept(template, amt, Math.max(amt, cap));
                                    continue;
                                }
                            }
                        }
                        visitor.accept(ItemStack.EMPTY, 0, cap);
                    } catch (Throwable ignored) {}
                }
            }
        };
    }
}
