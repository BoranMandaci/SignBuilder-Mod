package com.boran.signbuilder.block.entity;

import com.boran.signbuilder.block.ModBlocks;
import com.boran.signbuilder.block.FloorGuideBlock;
import com.boran.signbuilder.block.FloorGuideSurface;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import com.boran.signbuilder.network.CoveredFloorGuidePacket;
import dev.architectury.networking.NetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class CoveredFloorGuides extends SavedData {
    private static final String ID = "signbuilder_covered_floor_guides";
    private static final Factory<CoveredFloorGuides> FACTORY = new Factory<>(CoveredFloorGuides::new, CoveredFloorGuides::load, null);
    private final Map<Long, Map<BlockPos, CompoundTag>> covered = new HashMap<>();
    private final Map<BlockPos, FloorGuideEntity> live = new HashMap<>();
    private final Set<BlockPos> pending = new HashSet<>();

    public static void cover(ServerLevel level, FloorGuideEntity guide) {
        var data = level.getDataStorage().computeIfAbsent(FACTORY, ID);
        BlockPos pos = guide.getBlockPos().immutable();
        CompoundTag saved = guide.saveWithoutMetadata(level.registryAccess());
        data.covered.computeIfAbsent(ChunkPos.asLong(pos), key -> new HashMap<>()).put(pos, saved);
        data.live.remove(pos);
        data.setDirty();
        broadcast(level, pos, saved, false);
    }

    public static boolean mount(ServerLevel level, BlockPos pos, Direction facing) {
        var data = level.getDataStorage().get(FACTORY, ID);
        FloorGuideSurface surface = FloorGuideSurface.fromSupport(level.getBlockState(pos));
        if (surface == FloorGuideSurface.FLAT || (data != null && data.at(pos) != null)) return false;
        if (surface.uphill() != null && facing.getAxis() != surface.uphill().getAxis()) facing = surface.uphill();
        var state = ModBlocks.FLOOR_GUIDE.get().defaultBlockState().setValue(FloorGuideBlock.FACING, facing);
        var guide = new FloorGuideEntity(pos, state);
        guide.setLevel(level);
        guide.mountOnSurface();
        cover(level, guide);
        return true;
    }

    public static void detachSurface(ServerLevel level, BlockPos pos, boolean refund) {
        var data = level.getDataStorage().get(FACTORY, ID);
        var saved = data == null ? null : data.at(pos);
        if (saved == null || !saved.getBoolean(FloorGuideEntity.SURFACE_MOUNTED)) return;
        data.remove(pos);
        if (refund) Block.popResource(level, pos.above(), dropStack(saved));
        broadcast(level, pos, null, false);
    }

    private static net.minecraft.world.item.ItemStack dropStack(CompoundTag saved) {
        int count = Math.clamp(saved.getByte("LaneCount"), 1, FloorGuideEntity.MAX_LANES);
        return new net.minecraft.world.item.ItemStack(ModBlocks.FLOOR_GUIDE_ITEM.get(), count);
    }

    private CompoundTag at(BlockPos pos) {
        var chunk = covered.get(ChunkPos.asLong(pos));
        return chunk == null ? null : chunk.get(pos);
    }

    public static FloorGuideEntity lookup(ServerLevel level, BlockPos pos) {
        var data = level.getDataStorage().get(FACTORY, ID);
        CompoundTag state = data == null ? null : data.at(pos);
        if (state == null) return null;
        return data.live.computeIfAbsent(pos.immutable(), key -> {
            var guide = new FloorGuideEntity(key, ModBlocks.FLOOR_GUIDE.get().defaultBlockState());
            guide.setLevel(level);
            guide.loadWithComponents(state, level.registryAccess());
            return guide;
        });
    }

    public static void sync(ServerLevel level, FloorGuideEntity guide) {
        var data = level.getDataStorage().get(FACTORY, ID);
        if (data == null) return;
        BlockPos pos = guide.getBlockPos();
        var chunk = data.covered.get(ChunkPos.asLong(pos));
        if (chunk == null || !chunk.containsKey(pos)) return;
        CompoundTag saved = guide.saveWithoutMetadata(level.registryAccess());
        chunk.put(pos, saved);
        data.setDirty();
        broadcast(level, pos, saved, false);
    }

    public static void sendChunk(ServerLevel level, ServerPlayer player, ChunkPos chunk) {
        var data = level.getDataStorage().get(FACTORY, ID);
        var entries = data == null ? null : data.covered.get(chunk.toLong());
        if (entries == null) return;
        entries.forEach((pos, guide) -> NetworkManager.sendToPlayer(player,
                new CoveredFloorGuidePacket(level.dimension().location(), pos, guide, false)));
    }

    private static void broadcast(ServerLevel level, BlockPos pos, CompoundTag state, boolean restored) {
        NetworkManager.sendToPlayers(level.getChunkSource().chunkMap.getPlayers(new ChunkPos(pos), false),
                new CoveredFloorGuidePacket(level.dimension().location(), pos, state, restored));
    }

    public static void supportChanged(ServerLevel level, BlockPos pos, BlockState state) {
        var data = level.getDataStorage().get(FACTORY, ID);
        var saved = data == null ? null : data.at(pos);
        if (saved == null) return;
        if (saved.getBoolean(FloorGuideEntity.SURFACE_MOUNTED)) {
            if (FloorGuideSurface.fromSupport(state) == FloorGuideSurface.FLAT) data.pending.add(pos.immutable());
        } else if (state.isAir()) {
            data.pending.add(pos.immutable());
        }
    }

    private void remove(BlockPos pos) {
        long key = ChunkPos.asLong(pos);
        var chunk = covered.get(key);
        chunk.remove(pos);
        if (chunk.isEmpty()) covered.remove(key);
        live.remove(pos);
        setDirty();
    }

    public static void restore(ServerLevel level) {
        var data = level.getDataStorage().get(FACTORY, ID);
        if (data == null || data.pending.isEmpty()) return;
        var ready = Set.copyOf(data.pending);
        data.pending.clear();
        for (BlockPos pos : ready) {
            if (!level.hasChunkAt(pos)) continue;
            CompoundTag saved = data.at(pos);
            if (saved == null) continue;
            BlockState support = level.getBlockState(pos);
            if (saved.getBoolean(FloorGuideEntity.SURFACE_MOUNTED)) {
                if (FloorGuideSurface.fromSupport(support) == FloorGuideSurface.FLAT) detachSurface(level, pos, true);
                continue;
            }
            if (!support.isAir()) continue;
            data.remove(pos);
            var state = ModBlocks.FLOOR_GUIDE.get().defaultBlockState();
            if (state.canSurvive(level, pos) && level.setBlock(pos, state, Block.UPDATE_ALL)
                    && level.getBlockEntity(pos) instanceof FloorGuideEntity guide) {
                guide.loadWithComponents(saved, level.registryAccess());
                guide.setChanged();
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
                broadcast(level, pos, saved, true);
            } else {
                Block.popResource(level, pos, dropStack(saved));
                broadcast(level, pos, null, false);
            }
        }
    }

    private static CoveredFloorGuides load(CompoundTag tag, HolderLookup.Provider lookup) {
        var result = new CoveredFloorGuides();
        for (Tag value : tag.getList("Guides", Tag.TAG_COMPOUND)) {
            if (value instanceof CompoundTag entry) {
                BlockPos pos = BlockPos.of(entry.getLong("Position"));
                result.covered.computeIfAbsent(ChunkPos.asLong(pos), key -> new HashMap<>()).put(pos, entry.getCompound("Data"));
            }
        }
        return result;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        var list = new ListTag();
        covered.values().forEach(chunk -> chunk.forEach((pos, data) -> {
            var entry = new CompoundTag();
            entry.putLong("Position", pos.asLong());
            entry.put("Data", data.copy());
            list.add(entry);
        }));
        tag.put("Guides", list);
        return tag;
    }
}
