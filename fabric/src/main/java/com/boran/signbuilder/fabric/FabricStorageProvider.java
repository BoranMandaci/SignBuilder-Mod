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

    private FabricStorageProvider() {
    }

    public static void register() {
        StorageAccess.setPlatformProvider(new FabricStorageProvider());
    }

    @Override
    public boolean isStorage(Level level, BlockPos pos, BlockState state, BlockEntity be, Direction preferredFace) {
        return resolveStorage(level, pos, state, be, preferredFace) != null;
    }

    @Override
    public StorageAccess.StorageViewHandle open(Level level, BlockPos pos, BlockState state, BlockEntity be, Direction preferredFace) {
        Storage<ItemVariant> storage = resolveStorage(level, pos, state, be, preferredFace);
        if (storage == null) return null;

        List<SlotEntry> entries = new ArrayList<>();
        for (StorageView<ItemVariant> view : storage) {
            ItemVariant resource = view.getResource();
            long rawAmount = Math.max(0L, view.getAmount());
            long rawCapacity = Math.max(0L, view.getCapacity());
            ItemStack stack = (resource != null && !resource.isBlank() && rawAmount > 0L)
                    ? resource.toStack(1)
                    : ItemStack.EMPTY;
            int count = StorageAccess.clampLongToInt(rawAmount);
            int slotCap = StorageAccess.clampLongToInt(Math.max(rawAmount, rawCapacity));
            int effectiveCap = StorageAccess.computeEffectiveSlotCapacity(stack, count, Math.max(1, slotCap));
            entries.add(new SlotEntry(stack, count, effectiveCap));
            if (entries.size() >= StorageAccess.MAX_SLOTS_PER_STORAGE) {
                break;
            }
        }
        if (entries.isEmpty()) return null;

        Object identity = be != null ? be : pos.immutable();
        return new StorageAccess.StorageViewHandle() {
            @Override
            public Object identityKey() {
                return identity;
            }

            @Override
            public int slotCount() {
                return entries.size();
            }

            @Override
            public void forEachSlot(StorageAccess.SlotVisitor visitor) {
                for (SlotEntry entry : entries) {
                    visitor.accept(entry.stack, entry.count, entry.capacity);
                }
            }
        };
    }

    private static Storage<ItemVariant> resolveStorage(Level level, BlockPos pos, BlockState state, BlockEntity be, Direction preferredFace) {
        if (preferredFace != null) {
            Storage<ItemVariant> sided = ItemStorage.SIDED.find(level, pos, state, be, preferredFace);
            if (sided != null) return sided;
        }
        Storage<ItemVariant> unsided = ItemStorage.SIDED.find(level, pos, state, be, null);
        if (unsided != null) return unsided;
        for (Direction dir : Direction.values()) {
            if (dir == preferredFace) continue;
            Storage<ItemVariant> sided = ItemStorage.SIDED.find(level, pos, state, be, dir);
            if (sided != null) return sided;
        }
        return null;
    }

    private record SlotEntry(ItemStack stack, int count, int capacity) {
    }
}
