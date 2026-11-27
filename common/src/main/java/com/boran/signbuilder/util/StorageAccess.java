package com.boran.signbuilder.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class StorageAccess {

    public static final int MAX_SLOTS_PER_STORAGE = 4096;

    @FunctionalInterface
    public interface SlotVisitor {
        void accept(ItemStack stack, int count, int slotCapacity);
    }

    public interface StorageViewHandle {
        Object identityKey();
        int slotCount();
        void forEachSlot(SlotVisitor visitor);
    }

    public interface PlatformProvider {
        boolean isStorage(Level level, BlockPos pos, BlockState state, BlockEntity be, Direction preferredFace);
        StorageViewHandle open(Level level, BlockPos pos, BlockState state, BlockEntity be, Direction preferredFace);
    }

    private static volatile PlatformProvider platformProvider = null;
    private static final Map<Class<?>, Optional<Method>> CONTROLLER_METHOD_CACHE = new ConcurrentHashMap<>();

    private StorageAccess() {
    }

    public static void setPlatformProvider(PlatformProvider provider) {
        platformProvider = provider;
    }

    public static boolean isStorageBlock(Level level, BlockPos pos, BlockState state, Direction preferredFace) {
        if (level == null || pos == null || state == null) return false;
        if (state.getBlock() instanceof ChestBlock) return true;
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof Container c && c.getContainerSize() > 0) return true;
        PlatformProvider provider = platformProvider;
        if (provider != null) {
            try {
                if (provider.isStorage(level, pos, state, be, preferredFace)) {
                    return true;
                }
            } catch (Throwable ignored) {}
        }
        return false;
    }

    public static StorageViewHandle openStorage(Level level, BlockPos pos, Set<BlockPos> visitedPositions) {
        if (level == null || pos == null) return null;
        BlockState state = level.getBlockState(pos);

        if (state.getBlock() instanceof ChestBlock chestBlock) {
            if (state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE && visitedPositions != null) {
                BlockPos otherHalf = pos.relative(ChestBlock.getConnectedDirection(state));
                visitedPositions.add(otherHalf);
            }
            Container chestContainer = ChestBlock.getContainer(chestBlock, state, level, pos, true);
            if (chestContainer != null) {
                return wrapContainer(chestContainer, pos);
            }
        }

        BlockEntity be = level.getBlockEntity(pos);
        PlatformProvider provider = platformProvider;
        if (provider != null) {
            try {
                StorageViewHandle handle = provider.open(level, pos, state, be, null);
                if (handle != null) {
                    return handle;
                }
            } catch (Throwable ignored) {}
        }

        if (be instanceof Container container && container.getContainerSize() > 0) {
            return wrapContainer(container, be);
        }

        return null;
    }

    public static BlockPos getMultiblockControllerPos(Level level, BlockPos pos) {
        if (level == null || pos == null) return null;
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return null;
        Optional<Method> cached = CONTROLLER_METHOD_CACHE.computeIfAbsent(be.getClass(), StorageAccess::findControllerMethod);
        if (cached.isEmpty()) return null;
        try {
            Object res = cached.get().invoke(be);
            if (res instanceof BlockPos bp) {
                return bp.immutable();
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static Optional<Method> findControllerMethod(Class<?> clazz) {
        try {
            Method m = clazz.getMethod("getController");
            if (BlockPos.class.isAssignableFrom(m.getReturnType())) {
                return Optional.of(m);
            }
        } catch (Throwable ignored) {}
        return Optional.empty();
    }

    public static int computeEffectiveSlotCapacity(ItemStack stack, int count, int slotLimit) {
        int safeLimit = Math.max(1, slotLimit);
        if (stack == null || stack.isEmpty()) {
            return safeLimit;
        }
        int itemMax = Math.max(1, stack.getMaxStackSize());
        if (safeLimit <= 64) {
            return Math.max(count, Math.max(1, Math.min(safeLimit, itemMax)));
        }
        long scaled = ((long) safeLimit * (long) itemMax) / 64L;
        return (int) Math.max((long) count, Math.max(1L, Math.min(Integer.MAX_VALUE, scaled)));
    }

    public static int clampLongToInt(long value) {
        if (value <= 0L) return 0;
        return value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) value;
    }

    public static StorageViewHandle wrapContainer(Container container, Object identityKey) {
        int count = Math.min(Math.max(0, container.getContainerSize()), MAX_SLOTS_PER_STORAGE);
        int limit = Math.max(1, container.getMaxStackSize());
        return new StorageViewHandle() {
            @Override
            public Object identityKey() {
                return identityKey;
            }

            @Override
            public int slotCount() {
                return count;
            }

            @Override
            public void forEachSlot(SlotVisitor visitor) {
                for (int i = 0; i < count; i++) {
                    ItemStack stack = container.getItem(i);
                    if (stack != null && !stack.isEmpty()) {
                        int c = stack.getCount();
                        visitor.accept(stack, c, computeEffectiveSlotCapacity(stack, c, limit));
                    } else {
                        visitor.accept(ItemStack.EMPTY, 0, limit);
                    }
                }
            }
        };
    }
}
