package com.boran.signbuilder.client.render;

import com.boran.signbuilder.block.GlassSignMount;
import com.boran.signbuilder.block.LetterBlock;
import com.boran.signbuilder.client.SignpostSymbols;
import com.boran.signbuilder.block.SignMaterial;
import com.boran.signbuilder.block.SignStructure;
import com.boran.signbuilder.block.SignpostArmBlock;
import com.boran.signbuilder.block.entity.ArchPanelEntity;
import com.boran.signbuilder.block.entity.FacilityDirectoryEntity;
import com.boran.signbuilder.block.entity.GridSignBlockEntity;
import com.boran.signbuilder.block.entity.LetterBlockEntity;
import com.boran.signbuilder.block.entity.SignpostArmEntity;
import com.boran.signbuilder.block.entity.FloorPlanEntity;
import com.boran.signbuilder.util.RainbowColorHelper;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.phys.AABB;
import java.util.function.Consumer;


public final class ArchitecturalSignRenderer {
    static final BlockState WOOD = Blocks.SPRUCE_PLANKS.defaultBlockState();
    private static final BlockState ARM_FACE = Blocks.BIRCH_PLANKS.defaultBlockState();
    private static final int RENDER_DISTANCE = 64;
    private static final int LETTER_RENDER_DISTANCE = 128;
    private static final double MODEL_MARGIN = 1.1;
    private static final int CHUNK_RENDER_MARGIN = 3;
    private static final Arch ARCH = new Arch();
    private static final Arm ARM = new Arm();
    private static MultiBufferSource.BufferSource worldBuffers;

    public static void registerSprites(Consumer<ResourceLocation> register) {
        for (String texture : new String[]{"sign_metal_arch", "sign_copper_arch", "sign_arm_steel_face",
                "sign_arm_stone_face", "sign_arm_copper_face", "sign_metal_frame", "sign_copper_frame"}) {
            register.accept(new ResourceLocation("signbuilder", "block/" + texture));
        }
    }

    public static void renderWorld(ClientLevel level, PoseStack pose, Camera camera, Frustum frustum) {
        if (level == null || pose == null || frustum == null) return;
        var eye = camera.getPosition();
        var chunks = level.getChunkSource();
        int minX = SectionPos.posToSectionCoord(eye.x - LETTER_RENDER_DISTANCE);
        int maxX = SectionPos.posToSectionCoord(eye.x + LETTER_RENDER_DISTANCE);
        int minZ = SectionPos.posToSectionCoord(eye.z - LETTER_RENDER_DISTANCE);
        int maxZ = SectionPos.posToSectionCoord(eye.z + LETTER_RENDER_DISTANCE);

        // A sign can remain visible after the chunk section that owns it leaves the frustum.
        // Check the world-space geometry against the camera independently of the section list.
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                var chunk = chunks.getChunk(x, z, ChunkStatus.FULL, false);
                if (chunk == null || chunk.getBlockEntities().isEmpty()) continue;
                int blockX = SectionPos.sectionToBlockCoord(x);
                int blockZ = SectionPos.sectionToBlockCoord(z);
                // Include signs whose geometry extends past the edge of their owning chunk.
                boolean chunkVisible = frustum.isVisible(new AABB(blockX - CHUNK_RENDER_MARGIN, level.getMinBuildHeight() - CHUNK_RENDER_MARGIN,
                        blockZ - CHUNK_RENDER_MARGIN, blockX + 16 + CHUNK_RENDER_MARGIN,
                        level.getMaxBuildHeight() + CHUNK_RENDER_MARGIN, blockZ + 16 + CHUNK_RENDER_MARGIN));
                for (var entity : chunk.getBlockEntities().values()) {
                    if (entity.isRemoved()) continue;
                    if (!chunkVisible && !(entity instanceof FacilityDirectoryEntity || entity instanceof FloorPlanEntity)) continue;
                    int range = entity instanceof LetterBlockEntity ? LETTER_RENDER_DISTANCE : RENDER_DISTANCE;
                    var pos = entity.getBlockPos();
                    if (pos.distToCenterSqr(eye) > range * range) continue;
                    AABB bounds = worldRenderBounds(level, entity);
                    if (bounds == null || !frustum.isVisible(bounds)) continue;

                    if (worldBuffers == null) worldBuffers = MultiBufferSource.immediate(new BufferBuilder(32768));
                    int light = LevelRenderer.getLightColor(level, pos);
                    pose.pushPose();
                    try {
                        pose.translate(pos.getX() - eye.x, pos.getY() - eye.y, pos.getZ() - eye.z);
                        renderWorldSign(level, entity, pose, light);
                    } finally {
                        pose.popPose();
                    }
                }
            }
        }
        if (worldBuffers != null) worldBuffers.endBatch();
    }

    private static AABB worldRenderBounds(ClientLevel level, BlockEntity entity) {
        if (entity instanceof ArchPanelEntity || entity instanceof SignpostArmEntity) {
            return new AABB(entity.getBlockPos()).inflate(MODEL_MARGIN);
        }
        if (entity instanceof FloorPlanEntity map) return FloorPlanRenderer.bounds(map).inflate(0.125);
        if (entity instanceof FacilityDirectoryEntity directory) {
            return FacilityDirectoryRenderer.bounds(directory).inflate(0.125);
        }
        if ((entity instanceof LetterBlockEntity letter && LetterBlockEntityRenderer.isOffsetIntoPane(letter))
                || (entity instanceof GridSignBlockEntity grid && GridSignBlockEntityRenderer.isOffsetIntoPane(grid))) {
            var pos = entity.getBlockPos();
            var state = entity.getBlockState();
            var facing = state.getValue(LetterBlock.FACING);
            double offset = GlassSignMount.offset(level, pos, state);
            return new AABB(pos).move(facing.getStepX() * offset, 0, facing.getStepZ() * offset).inflate(1.0 / 16);
        }
        return null;
    }

    private static void renderWorldSign(ClientLevel level, BlockEntity entity, PoseStack pose, int light) {
        var dispatcher = Minecraft.getInstance().getBlockEntityRenderDispatcher();
        int overlay = OverlayTexture.NO_OVERLAY;
        if (entity instanceof ArchPanelEntity panel) ARCH.render(level, panel, pose, worldBuffers, light);
        else if (entity instanceof SignpostArmEntity arm) ARM.render(arm, pose, worldBuffers, light);
        else if (entity instanceof FloorPlanEntity map && dispatcher.getRenderer(map) instanceof FloorPlanRenderer renderer)
            renderer.renderSurface(map, pose, worldBuffers);
        else if (entity instanceof FacilityDirectoryEntity directory && dispatcher.getRenderer(directory) instanceof FacilityDirectoryRenderer renderer)
            renderer.renderSurface(directory, pose, worldBuffers);
        else if (entity instanceof LetterBlockEntity letter && dispatcher.getRenderer(letter) instanceof LetterBlockEntityRenderer renderer)
            renderer.renderModel(letter, pose, worldBuffers, overlay);
        else if (entity instanceof GridSignBlockEntity grid && dispatcher.getRenderer(grid) instanceof GridSignBlockEntityRenderer renderer)
            renderer.renderModel(grid, pose, worldBuffers, light, overlay);
    }

    private ArchitecturalSignRenderer() {}

    static BlockState structureSurface(SignStructure structure) {
        return switch (structure) {
            case WOOD -> WOOD;
            case METAL -> Blocks.IRON_BLOCK.defaultBlockState();
            case STONE -> Blocks.STONE_BRICKS.defaultBlockState();
            case COPPER -> Blocks.COPPER_BLOCK.defaultBlockState();
        };
    }

    private static TextureAtlasSprite signTexture(String name) {
        return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                .apply(new ResourceLocation("signbuilder", "block/" + name));
    }

    static TextureAtlasSprite archTexture(SignStructure structure) {
        return switch (structure) {
            case METAL -> signTexture("sign_metal_arch");
            case COPPER -> signTexture("sign_copper_arch");
            default -> Minecraft.getInstance().getBlockRenderer().getBlockModel(structureSurface(structure)).getParticleIcon();
        };
    }

    static void orient(PoseStack pose, Direction right) {
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Vector3f.YP.rotationDegrees(switch (right) {
            case EAST -> 0;
            case SOUTH -> -90;
            case WEST -> 180;
            default -> 90;
        }));
    }

    static void archGlyphPose(PoseStack pose, Direction right, float center, float slope,
                              float curvature, int span, float depth, boolean rear) {
        orient(pose, right);
        float offset = com.boran.signbuilder.item.ArchTextLayout.offset(slope, curvature, span);
        pose.translate(offset, center + slope * offset, 0);
        pose.mulPose(Vector3f.ZP.rotation((float) Math.atan(slope)));
        if (rear) pose.mulPose(Vector3f.YP.rotationDegrees(180));
        float maxSlope = span > 1 && Float.isFinite(curvature) ? Math.abs(curvature) * span / 2 : Math.abs(slope);
        float scale = (float) (0.77F / Math.sqrt(1 + maxSlope * maxSlope));
        pose.translate(-scale / 2, -scale / 2, depth);
        pose.scale(scale, scale, scale);
    }

    static void archBoard(PoseStack pose, VertexConsumer vertices, TextureAtlasSprite sprite,
                          float center, float slope, int color, int alpha, int light, boolean start, boolean end) {
        var transform = pose.last();
        // The vertical edges meet at the same world coordinates even when the next segment has another slope.
        boardFace(transform, vertices, sprite, center, slope, 4, 5, 7, 6, color, alpha, light, 0, 0, 1);
        boardFace(transform, vertices, sprite, center, slope, 1, 0, 2, 3, color, alpha, light, 0, 0, -1);
        boardFace(transform, vertices, sprite, center, slope, 2, 6, 7, 3, color, alpha, light, -slope, 1, 0);
        boardFace(transform, vertices, sprite, center, slope, 0, 1, 5, 4, color, alpha, light, slope, -1, 0);
        if (start) boardFace(transform, vertices, sprite, center, slope, 0, 4, 6, 2, color, alpha, light, -1, 0, 0);
        if (end) boardFace(transform, vertices, sprite, center, slope, 5, 1, 3, 7, color, alpha, light, 1, 0, 0);
    }

    static void drawArchCracks(ArchPanelEntity panel, PoseStack pose, VertexConsumer vertices) {
        Direction right = panel.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        ClientLevel level = panel.getLevel() instanceof ClientLevel client ? client : null;
        pose.pushPose();
        try {
            orient(pose, right);
            archBoard(pose, vertices, archTexture(panel.structure()), panel.center(), panel.slope(), 0xFFFFFF, 255,
                    15728880, level == null || !ARCH.connected(level, panel, right.getOpposite()),
                    level == null || !ARCH.connected(level, panel, right));
        } finally {
            pose.popPose();
        }
    }

    private static void boardFace(PoseStack.Pose pose, VertexConsumer vertices, TextureAtlasSprite sprite,
                                  float center, float slope, int first, int second, int third, int fourth,
                                  int color, int alpha, int light, float nx, float ny, float nz) {
        boardVertex(pose, vertices, first, center, slope, sprite.getU0(), sprite.getV1(), color, alpha, light, nx, ny, nz);
        boardVertex(pose, vertices, second, center, slope, sprite.getU1(), sprite.getV1(), color, alpha, light, nx, ny, nz);
        boardVertex(pose, vertices, third, center, slope, sprite.getU1(), sprite.getV0(), color, alpha, light, nx, ny, nz);
        boardVertex(pose, vertices, fourth, center, slope, sprite.getU0(), sprite.getV0(), color, alpha, light, nx, ny, nz);
    }

    private static void boardVertex(PoseStack.Pose pose, VertexConsumer vertices, int corner,
                                    float center, float slope, float u, float v, int color, int alpha,
                                    int light, float nx, float ny, float nz) {
        float x = (corner & 1) == 0 ? -0.5F : 0.5F;
        float y = center + x * slope + ((corner & 2) == 0 ? -0.43F : 0.43F);
        float z = (corner & 4) == 0 ? -0.13F : 0.13F;
        vertices.vertex(pose.pose(), x, y, z)
                .color((color >> 16) & 255, (color >> 8) & 255, color & 255, alpha)
                .uv(u, v).uv2(light).normal(pose.normal(), nx, ny, nz).endVertex();
    }

    static BlockState glyphState(Block glyph, SignMaterial material) {
        return glyph.defaultBlockState().setValue(LetterBlock.FACE, AttachFace.WALL)
                .setValue(LetterBlock.FACING, Direction.SOUTH).setValue(LetterBlock.MATERIAL, material);
    }

    private static void model(BlockState state, PoseStack pose, MultiBufferSource source, int color, int light, int overlay,
                              SignMaterial material, boolean glow) {
        BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();
        var model = blocks.getBlockModel(state);
        if (material != SignMaterial.DEFAULT || glow) {
            model = LetterBlockEntityRenderer.getMaterialModel(model, material, SignMaterial.DEFAULT, true, glow);
        }
        blocks.getModelRenderer().renderModel(pose.last(), source.getBuffer(ItemBlockRenderTypes.getRenderType(state, false)), state, model,
                ((color >> 16) & 255) / 255F, ((color >> 8) & 255) / 255F, (color & 255) / 255F, light, overlay);
    }

    private static void signboard(PoseStack pose, MultiBufferSource source, float left, float base, float point,
                                  float height, float depth, int color, int light, SignStructure structure) {
        var renderer = Minecraft.getInstance().getBlockRenderer();
        var face = switch (structure) {
            case WOOD -> renderer.getBlockModel(ARM_FACE).getParticleIcon();
            case METAL -> signTexture("sign_arm_steel_face");
            case STONE -> signTexture("sign_arm_stone_face");
            case COPPER -> signTexture("sign_arm_copper_face");
        };
        var frame = switch (structure) {
            case METAL -> signTexture("sign_metal_frame");
            case COPPER -> signTexture("sign_copper_frame");
            default -> renderer.getBlockModel(structureSurface(structure)).getParticleIcon();
        };
        var vertices = source.getBuffer(RenderType.solid());
        var transform = pose.last();
        int frameColor = switch (structure) {
            case WOOD -> 0x4E443D;
            case METAL -> 0xFFFFFF;
            case STONE -> 0x8A8984;
            case COPPER -> 0xFFFFFF;
        };
        float frameSeamU = (base - left) / (point - left);
        float faceLeft = left + 0.045F;
        float facePoint = point - 0.04F;
        float faceSeamU = (base - faceLeft) / (facePoint - faceLeft);
        for (int side = -1; side <= 1; side += 2) {
            float z = side * depth;
            armFace(transform, vertices, frame, left, base, height, z, frameSeamU, frameColor, light);
            armFace(transform, vertices, face, faceLeft, base, height - 0.034F, z + side * 0.002F, faceSeamU, color, light);
            float y = height * side;
            tipVertex(transform, vertices, frame, left, y, z, 0, 1, frameColor, light, 0, side, 0);
            tipVertex(transform, vertices, frame, base, y, z, frameSeamU, 1, frameColor, light, 0, side, 0);
            tipVertex(transform, vertices, frame, base, y, -z, frameSeamU, 0, frameColor, light, 0, side, 0);
            tipVertex(transform, vertices, frame, left, y, -z, 0, 0, frameColor, light, 0, side, 0);
        }
        tipVertex(transform, vertices, frame, left, -height, -depth, 0, 1, frameColor, light, -1, 0, 0);
        tipVertex(transform, vertices, frame, left, -height, depth, 1, 1, frameColor, light, -1, 0, 0);
        tipVertex(transform, vertices, frame, left, height, depth, 1, 0, frameColor, light, -1, 0, 0);
        tipVertex(transform, vertices, frame, left, height, -depth, 0, 0, frameColor, light, -1, 0, 0);
        arrowTip(transform, vertices, frame, face, base, point, height, depth, frameSeamU, faceSeamU, color, frameColor, light);
    }

    private static void armFace(PoseStack.Pose pose, VertexConsumer vertices, TextureAtlasSprite sprite,
                                float left, float right, float height, float z, float seamU, int color, int light) {
        int side = z > 0 ? 1 : -1;
        float lower = -side * height;
        float upper = side * height;
        int v = side > 0 ? 1 : 0;
        tipVertex(pose, vertices, sprite, left, lower, z, 0, v, color, light, 0, 0, side);
        tipVertex(pose, vertices, sprite, right, lower, z, seamU, v, color, light, 0, 0, side);
        tipVertex(pose, vertices, sprite, right, upper, z, seamU, 1 - v, color, light, 0, 0, side);
        tipVertex(pose, vertices, sprite, left, upper, z, 0, 1 - v, color, light, 0, 0, side);
    }

    private static void arrowTip(PoseStack.Pose transform, VertexConsumer vertices, TextureAtlasSprite frame,
                                 TextureAtlasSprite face, float base, float point, float height, float depth,
                                 float frameSeamU, float faceSeamU, int faceColor, int frameColor, int light) {
        for (int side = -1; side <= 1; side += 2) {
            float z = depth * side;
            tipSurface(transform, vertices, frame, base, point, height, z, frameSeamU, frameColor, light);
            tipSurface(transform, vertices, face, base, point - 0.04F, height - 0.034F,
                    z + side * 0.002F, faceSeamU, faceColor, light);
            float edgeY = height * side;
            float edgeStart = depth * side;
            float slope = height / (point - base);
            tipVertex(transform, vertices, frame, base, edgeY, edgeStart, frameSeamU, 1, frameColor, light, slope, side, 0);
            tipVertex(transform, vertices, frame, point, 0, edgeStart, 1, 1, frameColor, light, slope, side, 0);
            tipVertex(transform, vertices, frame, point, 0, -edgeStart, 1, 0, frameColor, light, slope, side, 0);
            tipVertex(transform, vertices, frame, base, edgeY, -edgeStart, frameSeamU, 0, frameColor, light, slope, side, 0);
        }
    }

    private static void tipSurface(PoseStack.Pose pose, VertexConsumer vertices, TextureAtlasSprite sprite,
                                   float start, float end, float height, float z, float seamU, int color, int light) {
        int side = z > 0 ? 1 : -1;
        tipVertex(pose, vertices, sprite, start, -side * height, z, seamU, side > 0 ? 1 : 0, color, light, 0, 0, side);
        tipVertex(pose, vertices, sprite, end, 0, z, 1, 0.5F, color, light, 0, 0, side);
        tipVertex(pose, vertices, sprite, end, 0, z, 1, 0.5F, color, light, 0, 0, side);
        tipVertex(pose, vertices, sprite, start, side * height, z, seamU, side > 0 ? 0 : 1, color, light, 0, 0, side);
    }

    private static void tipVertex(PoseStack.Pose pose, VertexConsumer vertices, TextureAtlasSprite sprite,
                                  float x, float y, float z, float u, float v, int color, int light,
                                  float nx, float ny, float nz) {
        vertices.vertex(pose.pose(), x, y, z)
                .color((color >> 16) & 255, (color >> 8) & 255, color & 255, 255)
                .uv(sprite.getU(u), sprite.getV(v)).uv2(light).normal(pose.normal(), nx, ny, nz).endVertex();
    }

    private static final class Arch {
        private void render(ClientLevel level, ArchPanelEntity panel, PoseStack pose, MultiBufferSource source, int light) {
            Direction right = panel.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
            pose.pushPose();
            orient(pose, right);
            var sprite = archTexture(panel.structure());
            archBoard(pose, source.getBuffer(RenderType.solid()), sprite, panel.center(), panel.slope(), 0xFFFFFF, 255,
                    light, !connected(level, panel, right.getOpposite()), !connected(level, panel, right));
            pose.popPose();
            renderGlyph(panel, right, false, pose, source, light, OverlayTexture.NO_OVERLAY);
            renderGlyph(panel, right, true, pose, source, light, OverlayTexture.NO_OVERLAY);
        }

        private void renderGlyph(ArchPanelEntity panel, Direction right, boolean rear,
                                 PoseStack pose, MultiBufferSource source, int light, int overlay) {
            var glyph = panel.glyph(rear);
            if (!(glyph.getItem() instanceof BlockItem item) || !(item.getBlock() instanceof LetterBlock)) return;
            CompoundTag tag = com.boran.signbuilder.util.SignItemData.readBlock(glyph);
            int color = tag.contains("RGBColor") ? tag.getInt("RGBColor") : 0xFFFFFF;
            SignMaterial material = LetterBlock.getGlyphMaterial(glyph);
            pose.pushPose();
            archGlyphPose(pose, right, panel.center(), panel.slope(), panel.curvature(), panel.archSpan(), 0.131F, rear);
            if (material != SignMaterial.DEFAULT || color == 0) color = 0xFFFFFF;
            if (material == SignMaterial.DEFAULT && tag.getBoolean("IsRainbow")) color = RainbowColorHelper.getRainbowRgb();
            int emitted = panel.getBlockState().getValue(com.boran.signbuilder.block.ArchPanelBlock.LIGHT);
            int glyphLight = tag.getBoolean("IsGlowInked") || emitted == 2 ? 15728880
                    : emitted == 1 ? ((light & 0xFFFF0000) | (Math.max(7, (light >> 4) & 15) << 4)) : light;
            model(glyphState(item.getBlock(), material), pose, source, color, glyphLight, overlay, material, tag.getBoolean("IsGlowInked"));
            pose.popPose();
        }

        private boolean connected(ClientLevel level, ArchPanelEntity panel, Direction side) {
            if (panel.placement() == null) return false;
            BlockPos next = panel.getBlockPos().relative(side);
            var chunk = level.getChunkSource().getChunk(SectionPos.blockToSectionCoord(next.getX()),
                    SectionPos.blockToSectionCoord(next.getZ()), ChunkStatus.FULL, false);
            if (chunk == null) return false;
            for (int y = -1; y <= 1; y++) {
                if (chunk.getBlockEntities().get(next.above(y)) instanceof ArchPanelEntity other
                        && !other.isRemoved() && panel.placement().equals(other.placement())) return true;
            }
            return false;
        }
    }

    private static final class Arm {
        private void render(SignpostArmEntity arm, PoseStack pose, MultiBufferSource source, int light) {
            var state = arm.getBlockState();
            pose.pushPose();
            orient(pose, state.getValue(HorizontalDirectionalBlock.FACING));
            if (SignpostArmBlock.isDiagonal(state)) pose.mulPose(Vector3f.YP.rotationDegrees(-45));
            float left = SignpostArmBlock.innerEdge(state);
            float right = SignpostArmBlock.outerEdge(state);
            float depth = SignpostArmBlock.HALF_DEPTH;
            float height = SignpostArmBlock.HALF_HEIGHT;
            float tip = SignpostArmBlock.TIP_LENGTH;
            float boardRight = right - tip;
            signboard(pose, source, left, boardRight, right, height, depth, arm.boardColor(), light, arm.structure());
            float center = (left + boardRight) * 0.5F;
            face(arm, pose, source, light, center, boardRight - left, false);
            face(arm, pose, source, light, center, boardRight - left, true);
            pose.popPose();
        }

        private void face(SignpostArmEntity arm, PoseStack pose, MultiBufferSource buffer, int light,
                          float center, float width, boolean reverse) {
            pose.pushPose();
            float surface = SignpostArmBlock.HALF_DEPTH + 0.005F;
            pose.translate(center, 0, reverse ? -surface : surface);
            if (reverse) pose.mulPose(Vector3f.YP.rotationDegrees(180));
            var text = SignpostSymbols.label(arm.text(), arm.mark(), arm.arrow(), arm.markAtTip(), reverse);
            Font font = Minecraft.getInstance().font;
            int pixels = font.width(text);
            if (pixels > 0) {
                float scale = Math.min(arm.mark() == SignpostArmEntity.Mark.NONE && arm.arrow() == SignpostArmEntity.Arrow.NONE ? 0.027F : 0.022F, (width - 0.13F) / pixels);
                pose.scale(scale, -scale, scale);
                font.drawInBatch(text.getVisualOrderText(), -pixels / 2F, -4, 0xFF000000 | arm.textColor(), false,
                        pose.last().pose(), buffer, false, 0, light);
            }
            pose.popPose();
        }
    }
}
