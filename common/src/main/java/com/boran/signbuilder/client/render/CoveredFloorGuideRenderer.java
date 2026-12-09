package com.boran.signbuilder.client.render;

import com.boran.signbuilder.block.ModBlocks;
import com.boran.signbuilder.block.entity.FloorGuideEntity;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.Map;

public final class CoveredFloorGuideRenderer {
    private static final Long2ObjectOpenHashMap<Map<BlockPos, Entry>> GUIDES = new Long2ObjectOpenHashMap<>();
    private record Entry(FloorGuideEntity guide, boolean restored, AABB bounds) {}
    private static ClientLevel world;
    private static FloorGuideRenderer renderer;
    private static MultiBufferSource.BufferSource buffers;

    private CoveredFloorGuideRenderer() {}

    private static void world(ClientLevel level) {
        if (world == level) return;
        GUIDES.clear();
        world = level;
    }

    public static void update(ResourceLocation dimension, BlockPos pos, CompoundTag data, boolean restored) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !dimension.equals(level.dimension().location())) return;
        world(level);
        long chunk = ChunkPos.asLong(pos);
        if (data == null) {
            var entries = GUIDES.get(chunk);
            if (entries != null) {
                entries.remove(pos);
                if (entries.isEmpty()) GUIDES.remove(chunk);
            }
            return;
        }
        var guide = new FloorGuideEntity(pos, ModBlocks.FLOOR_GUIDE.get().defaultBlockState());
        guide.setLevel(level);
        guide.loadWithComponents(data, level.registryAccess());
        GUIDES.computeIfAbsent(chunk, (long key) -> new HashMap<>())
                .put(pos, new Entry(guide, restored, new AABB(pos).inflate(0.5)));
    }

    public static void forget(ChunkPos chunk) { GUIDES.remove(chunk.toLong()); }

    public static FloorGuideEntity lookup(ClientLevel level, BlockPos pos) {
        world(level);
        var chunk = GUIDES.get(ChunkPos.asLong(pos));
        Entry entry = chunk == null ? null : chunk.get(pos);
        return entry == null ? null : entry.guide();
    }

    public static void render(ClientLevel level, PoseStack pose, Camera camera, Frustum frustum) {
        world(level);
        if (level == null || pose == null || frustum == null || GUIDES.isEmpty()) return;
        var eye = camera.getPosition();
        int maxX = SectionPos.posToSectionCoord(eye.x + 64);
        int maxZ = SectionPos.posToSectionCoord(eye.z + 64);
        for (int x = SectionPos.posToSectionCoord(eye.x - 64); x <= maxX; x++) {
            for (int z = SectionPos.posToSectionCoord(eye.z - 64); z <= maxZ; z++) {
                var entries = GUIDES.get(ChunkPos.asLong(x, z));
                if (entries == null || !level.getChunkSource().hasChunk(x, z)) continue;
                var iterator = entries.entrySet().iterator();
                while (iterator.hasNext()) {
                    var entry = iterator.next();
                    var pos = entry.getKey();
                    var cached = entry.getValue();
                    if (level.getBlockState(pos).is(ModBlocks.FLOOR_GUIDE.get())
                            && level.getBlockEntity(pos) instanceof FloorGuideEntity guide && guide.hasLoadedDesign()) {
                        if (cached.restored()) iterator.remove();
                        continue;
                    }
                    if (pos.distToCenterSqr(eye) > 4096 || !frustum.isVisible(cached.bounds())) continue;
                    if (renderer == null) renderer = new FloorGuideRenderer(Minecraft.getInstance().font);
                    if (buffers == null) buffers = MultiBufferSource.immediate(new ByteBufferBuilder(8192));
                    pose.pushPose();
                    pose.translate(pos.getX() - eye.x, pos.getY() - eye.y, pos.getZ() - eye.z);
                    int light = LevelRenderer.getLightColor(level, pos);
                    renderer.renderAt(cached.guide(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
                    pose.popPose();
                }
                if (entries.isEmpty()) GUIDES.remove(ChunkPos.asLong(x, z));
            }
        }
        if (buffers != null) buffers.endBatch();
    }
}
