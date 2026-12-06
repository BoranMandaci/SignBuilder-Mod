package com.boran.signbuilder.client.render;

import com.boran.signbuilder.block.BackplateBlock;
import com.boran.signbuilder.block.LetterBlock;
import com.boran.signbuilder.block.ModBlocks;
import com.boran.signbuilder.block.SignRotation;
import com.boran.signbuilder.item.SignBlueprintItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public class BlueprintPreviewRenderer {

    private static final Direction[] DIRECTIONS = Direction.values();
    private static final RandomSource RANDOM = RandomSource.create();
    private static final Map<BakedModel, List<BakedQuad>> GHOST_QUADS_CACHE = Collections.synchronizedMap(new WeakHashMap<>());
    private static final BlockPos.MutableBlockPos SCRATCH_POS = new BlockPos.MutableBlockPos();
    private static final double[] OFFSET_ZERO = {0.0, 0.0};
    private static final double[] OFFSET_NEG_1_NEG_1 = {-1.0, -1.0};
    private static final double[] OFFSET_NEG_1_ZERO = {-1.0, 0.0};
    private static final double[] OFFSET_ZERO_NEG_1 = {0.0, -1.0};
    private static final double[] OFFSET_NEG_1_NEG_06875 = {-1.0, -0.6875};
    private static final double[] OFFSET_NEG_06875_ZERO = {-0.6875, 0.0};
    private static final double[] OFFSET_NEG_03125_NEG_1 = {-0.3125, -1.0};
    private static final double[] OFFSET_ZERO_NEG_03125 = {0.0, -0.3125};
    private static final double[] OFFSET_NEG_2_NEG_2 = {-2.0, -2.0};
    private static final double[] OFFSET_ZERO_NEG_2 = {0.0, -2.0};
    private static final double[] OFFSET_NEG_2_ZERO = {-2.0, 0.0};
    private static final double[] OFFSET_NEG_2_NEG_1375 = {-2.0, -1.375};
    private static final double[] OFFSET_NEG_1375_ZERO = {-1.375, 0.0};
    private static final double[] OFFSET_NEG_0625_NEG_2 = {-0.625, -2.0};
    private static final double[] OFFSET_ZERO_NEG_0625 = {0.0, -0.625};

    public static void render(PoseStack poseStack) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        Camera camera = mc.gameRenderer.getMainCamera();
        if (player == null || level == null || camera == null) return;

        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof SignBlueprintItem)) {
            stack = player.getOffhandItem();
        }
        if (!(stack.getItem() instanceof SignBlueprintItem)) return;

        CompoundTag tag = stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
        if (tag == null) return;

        HitResult hit = mc.hitResult;
        if (!(hit instanceof BlockHitResult blockHit) || blockHit.getType() != HitResult.Type.BLOCK) return;

        if (tag.getInt(com.boran.signbuilder.item.ArchBlueprint.MODE) > 0) {
            renderArchPreview(poseStack, mc, player, level, camera, tag, blockHit);
            return;
        }

        if (tag.getBoolean("IsGridMode")) {
            renderGridPreview(poseStack, mc, player, level, camera, tag, blockHit);
            return;
        }

        if (!tag.contains("BlueprintText")) return;
        String text = tag.getString("BlueprintText");
        String backText = tag.getString("BlueprintBackText");
        if (text.isEmpty()) return;

        int size = 1;
        if (tag.contains("Size")) {
            size = tag.getInt("Size");
        } else if (tag.getBoolean("Is2x2")) {
            size = 2;
        }

        boolean isVertical = tag.getBoolean("IsVertical");
        boolean withBackplate = tag.getBoolean("WithBackplate");

        Direction clickedFace = blockHit.getDirection();
        BlockPos startPos = blockHit.getBlockPos().relative(clickedFace);

        Direction playerFacing = player.getDirection();
        boolean wall = clickedFace.getAxis() != Direction.Axis.Y;
        int placementDir = wall ? 0 : tag.getInt("PlacementDirection");

        boolean isFloor = (clickedFace.getAxis() == Direction.Axis.Y);
        AttachFace attachFace = isFloor
                ? (clickedFace == Direction.UP ? AttachFace.FLOOR : AttachFace.CEILING)
                : AttachFace.WALL;

        Direction facing;
        int rotation;
        if (wall) {
            rotation = SignRotation.fromDirection(clickedFace);
            facing = clickedFace;
        } else if (placementDir == 1) {
            facing = playerFacing.getOpposite();
            rotation = size > 1
                    ? SignRotation.fromDirection(facing)
                    : SignRotation.fromYaw(player.getYRot(), 4);
        } else {
            facing = playerFacing.getCounterClockWise();
            rotation = size > 1
                    ? SignRotation.fromDirection(facing)
                    : SignRotation.fromYaw(player.getYRot(), -2);
        }

        int rightX = SignRotation.horizontalStepX(rotation, wall);
        int rightZ = SignRotation.horizontalStepZ(rotation, wall);
        int stepX = rightX;
        int stepZ = rightZ;
        if (placementDir == 1 && size > 1) {
            Direction forwardDir = player.getDirection();
            stepX = forwardDir.getStepX();
            stepZ = forwardDir.getStepZ();
        } else if (placementDir == 2) {
            stepX = -rightX;
            stepZ = -rightZ;
        }

        int stepDirY = (clickedFace == Direction.UP) ? 1 : -1;

        Vec3 camPos = camera.getPosition();
        double camX = camPos.x;
        double camY = camPos.y;
        double camZ = camPos.z;

        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.translucent());

        java.util.List<Integer> frontCodePoints = new java.util.ArrayList<>();
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == 0xFE0F) continue;
            frontCodePoints.add(cp);
        }

        java.util.List<Integer> backCodePoints = new java.util.ArrayList<>();
        if (withBackplate && attachFace != AttachFace.WALL && !backText.isEmpty()) {
            for (int i = 0; i < backText.length(); ) {
                int cp = backText.codePointAt(i);
                i += Character.charCount(cp);
                if (cp == 0xFE0F) continue;
                backCodePoints.add(cp);
            }
        }

        int frontTotal = frontCodePoints.size();
        int effectiveIdx = 0;

        for (int p = 0; p < frontTotal; p++) {
            int c = frontCodePoints.get(p);
            if (c == ' ') {
                effectiveIdx++;
                continue;
            }

            Block block = SignBlueprintItem.getBlockForChar(c);
            if (block == null) {
                effectiveIdx++;
                continue;
            }

            BlockPos basePos;
            if (!isVertical) {
                basePos = offsetRight(startPos, stepX, stepZ, effectiveIdx * size);
            } else {
                int baseY = (stepDirY == 1)
                        ? startPos.getY() + (effectiveIdx * size)
                        : startPos.getY() - (size - 1) - (effectiveIdx * size);
                basePos = new BlockPos(startPos.getX(), baseY, startPos.getZ());
            }

            boolean canPlace = true;
            for (int dy = 0; dy < size; dy++) {
                for (int dx = 0; dx < size; dx++) {
                    SCRATCH_POS.set(basePos).move(rightX * dx, dy, rightZ * dx);
                    if (!level.getBlockState(SCRATCH_POS).canBeReplaced()) {
                        canPlace = false;
                        break;
                    }
                }
                if (!canPlace) break;
            }

            float r = canPlace ? 0.3F : 1.0F;
            float g = canPlace ? 1.0F : 0.2F;
            float b = canPlace ? 0.4F : 0.2F;
            float a = 0.65F;

            BlockState stateToPlace = block.defaultBlockState();
            if (stateToPlace.hasProperty(BlockStateProperties.ATTACH_FACE)) {
                stateToPlace = stateToPlace.setValue(BlockStateProperties.ATTACH_FACE, attachFace);
            }
            if (stateToPlace.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                stateToPlace = stateToPlace.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
            }

            BakedModel model = mc.getBlockRenderer().getBlockModel(stateToPlace);

            poseStack.pushPose();

            double posX = basePos.getX() - camX;
            double posY = basePos.getY() - camY;
            double posZ = basePos.getZ() - camZ;

            poseStack.translate(posX, posY, posZ);

            int rotationDelta = SignRotation.deltaDegrees(rotation, facing);
            if (size == 1) {
                if (rotationDelta != 0) {
                    poseStack.translate(0.5, 0.0, 0.5);
                    poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(rotationDelta));
                    poseStack.translate(-0.5, 0.0, -0.5);
                }
            } else if (rotationDelta != 0) {
                poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(rotationDelta));
            }

            double[] offsets = getRenderOffsets(attachFace, facing, size);
            double offsetX = offsets[0];
            double offsetZ = offsets[1];
            poseStack.translate(offsetX, 0.0, offsetZ);
            if (size > 1) poseStack.scale((float) size, (float) size, (float) size);

            int normalRotation = attachFace == AttachFace.WALL ? rotation : Math.floorMod(rotation - 2, 8);
            double normalX = SignRotation.facingX(normalRotation);
            double normalZ = SignRotation.facingZ(normalRotation);
            double normalLength = Math.sqrt(normalX * normalX + normalZ * normalZ);
            if (normalLength == 0.0) normalLength = 1.0;
            normalX /= normalLength;
            normalZ /= normalLength;
            double groupCenterX = 0.5 + rightX * (size - 1) * 0.5;
            double groupCenterZ = 0.5 + rightZ * (size - 1) * 0.5;
            int modelScale = size;

            if (withBackplate) {
                Direction plateFacing = (attachFace != AttachFace.WALL) ? facing.getCounterClockWise() : facing;
                BlockState bpState = ModBlocks.BACKPLATE.get().defaultBlockState()
                        .setValue(BackplateBlock.FACING, plateFacing)
                        .setValue(BackplateBlock.FACE, attachFace);

                BakedModel bpModel = mc.getBlockRenderer().getBlockModel(bpState);
                poseStack.pushPose();
                if (attachFace != AttachFace.WALL) {
                    ModelCentering.centerPose(poseStack, bpModel, bpState, rotationDelta, size == 1, modelScale, offsetX, offsetZ, groupCenterX, groupCenterZ);
                    ModelCentering.widenDiagonalPose(poseStack, plateFacing, rotation);
                }
                float bpR = canPlace ? 0.85F : 1.0F;
                float bpG = canPlace ? 0.85F : 0.2F;
                float bpB = canPlace ? 0.85F : 0.2F;
                renderGhostModel(poseStack, consumer, bpModel, bpState, bpR, bpG, bpB, 0.40F, 15728880);
                poseStack.popPose();
            }

            poseStack.pushPose();
            if (withBackplate) {
                double plateClearance = (attachFace == AttachFace.WALL ? 1.0 : 2.0) * size / 16.0;
                if (attachFace != AttachFace.WALL) {
                    double targetX = groupCenterX + normalX * plateClearance;
                    double targetZ = groupCenterZ + normalZ * plateClearance;
                    if (LetterBlock.isLateralDot(stateToPlace)) {
                        ModelCentering.Center currentCenter = ModelCentering.transformedCenter(model, stateToPlace, rotationDelta,
                                size == 1, modelScale, offsetX, offsetZ);
                        ModelCentering.Center targetCenter = ModelCentering.centerAlongNormal(currentCenter, targetX, targetZ, normalX, normalZ);
                        targetX = targetCenter.x();
                        targetZ = targetCenter.z();
                    }
                    ModelCentering.centerPose(poseStack, model, stateToPlace, rotationDelta, size == 1, modelScale, offsetX, offsetZ, targetX, targetZ);
                } else {
                    poseStack.translate(normalX * plateClearance / modelScale, 0.0, normalZ * plateClearance / modelScale);
                }
            } else {
                if (attachFace != AttachFace.WALL) {
                    double targetX = groupCenterX;
                    double targetZ = groupCenterZ;
                    if (LetterBlock.isLateralDot(stateToPlace)) {
                        ModelCentering.Center currentCenter = ModelCentering.transformedCenter(model, stateToPlace, rotationDelta,
                                size == 1, modelScale, offsetX, offsetZ);
                        ModelCentering.Center targetCenter = ModelCentering.centerAlongNormal(currentCenter, targetX, targetZ, normalX, normalZ);
                        targetX = targetCenter.x();
                        targetZ = targetCenter.z();
                    }
                    ModelCentering.centerPose(poseStack, model, stateToPlace, rotationDelta, size == 1, modelScale, offsetX, offsetZ, targetX, targetZ);
                }
            }
            float frontR = canPlace ? 0.3F : 1.0F;
            float frontG = canPlace ? 0.95F : 0.2F;
            float frontB = canPlace ? 1.0F : 0.2F;
            float frontA = 0.70F;
            renderGhostModel(poseStack, consumer, model, stateToPlace, frontR, frontG, frontB, frontA, 15728880);
            poseStack.popPose();

            if (withBackplate && attachFace != AttachFace.WALL && !backCodePoints.isEmpty()) {
                int backIdx = !isVertical ? ((frontTotal - 1) - p) : p;
                if (backIdx >= 0 && backIdx < backCodePoints.size()) {
                    int backC = backCodePoints.get(backIdx);
                    if (backC != ' ') {
                        Block backBlock = SignBlueprintItem.getBlockForChar(backC);
                        if (backBlock != null) {
                            BlockState backState = backBlock.defaultBlockState();
                            if (backState.hasProperty(BlockStateProperties.ATTACH_FACE)) {
                                backState = backState.setValue(BlockStateProperties.ATTACH_FACE, attachFace);
                            }
                            if (backState.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                                backState = backState.setValue(BlockStateProperties.HORIZONTAL_FACING, facing.getOpposite());
                            }
                            BakedModel backModel = mc.getBlockRenderer().getBlockModel(backState);
                            poseStack.pushPose();
                            double plateClearance = 2.0 * size / 16.0;
                            double backTargetX = groupCenterX - normalX * plateClearance;
                            double backTargetZ = groupCenterZ - normalZ * plateClearance;
                            if (LetterBlock.isLateralDot(backState)) {
                                ModelCentering.Center currentCenter = ModelCentering.transformedCenter(backModel, backState, rotationDelta,
                                        size == 1, modelScale, offsetX, offsetZ);
                                ModelCentering.Center targetCenter = ModelCentering.centerAlongNormal(currentCenter, backTargetX, backTargetZ, normalX, normalZ);
                                backTargetX = targetCenter.x();
                                backTargetZ = targetCenter.z();
                            }
                            ModelCentering.centerPose(poseStack, backModel, backState, rotationDelta, size == 1, modelScale, offsetX, offsetZ, backTargetX, backTargetZ);
                            float backR = canPlace ? 1.0F : 1.0F;
                            float backG = canPlace ? 0.75F : 0.2F;
                            float backB = canPlace ? 0.25F : 0.2F;
                            float backA = 0.75F;
                            renderGhostModel(poseStack, consumer, backModel, backState, backR, backG, backB, backA, 15728880);
                            poseStack.popPose();
                        }
                    }
                }
            }

            poseStack.popPose();
            effectiveIdx++;
        }

        bufferSource.endBatch(RenderType.translucent());
        renderMaterials(poseStack, mc, player, camera, startPos, Math.max(1, size), bufferSource,
                SignBlueprintItem.getLetterMaterialCosts(frontCodePoints, backCodePoints, isVertical, size, withBackplate));
    }

    private static BlockPos offsetRight(BlockPos pos, int rightX, int rightZ, int distance) {
        return pos.offset(rightX * distance, 0, rightZ * distance);
    }

    private static double[] getRenderOffsets(AttachFace face, Direction facing, int size) {
        if (size == 3) {
            if (face == AttachFace.WALL) {
                return switch (facing) {
                    case NORTH -> OFFSET_NEG_2_NEG_2;
                    case SOUTH -> OFFSET_ZERO;
                    case EAST -> OFFSET_ZERO_NEG_2;
                    case WEST -> OFFSET_NEG_2_ZERO;
                    default -> OFFSET_ZERO;
                };
            }
            return switch (facing) {
                case EAST -> OFFSET_NEG_2_NEG_1375;
                case NORTH -> OFFSET_NEG_1375_ZERO;
                case SOUTH -> OFFSET_NEG_0625_NEG_2;
                case WEST -> OFFSET_ZERO_NEG_0625;
                default -> OFFSET_ZERO;
            };
        }
        if (size == 2) {
            if (face == AttachFace.WALL) {
                return switch (facing) {
                    case NORTH -> OFFSET_NEG_1_NEG_1;
                    case SOUTH -> OFFSET_ZERO;
                    case EAST -> OFFSET_ZERO_NEG_1;
                    case WEST -> OFFSET_NEG_1_ZERO;
                    default -> OFFSET_ZERO;
                };
            }
            return switch (facing) {
                case EAST -> OFFSET_NEG_1_NEG_06875;
                case NORTH -> OFFSET_NEG_06875_ZERO;
                case SOUTH -> OFFSET_NEG_03125_NEG_1;
                case WEST -> OFFSET_ZERO_NEG_03125;
                default -> OFFSET_ZERO;
            };
        }
        return OFFSET_ZERO;
    }

    private static void renderGhostModel(PoseStack poseStack, VertexConsumer consumer, BakedModel model, BlockState state, float r, float g, float b, float a, int light) {
        PoseStack.Pose pose = poseStack.last();
        Matrix4f poseMatrix = pose.pose();
        Matrix3f normalMatrix = pose.normal();

        int red = (int) (r * 255.0F);
        int green = (int) (g * 255.0F);
        int blue = (int) (b * 255.0F);
        int alpha = (int) (a * 255.0F);

        List<BakedQuad> allQuads = GHOST_QUADS_CACHE.computeIfAbsent(model, m -> LetterBlockEntityRenderer.getAllQuads(m, state));
        int qSize = allQuads.size();
        for (int i = 0; i < qSize; i++) {
            renderGhostQuad(poseMatrix, normalMatrix, consumer, allQuads.get(i), red, green, blue, alpha, light);
        }
    }

    private static void renderGhostQuad(Matrix4f poseMatrix, Matrix3f normalMatrix, VertexConsumer consumer, BakedQuad quad, int red, int green, int blue, int alpha, int light) {
        int[] vertices = quad.getVertices();
        int vertexCount = vertices.length / 8;

        for (int i = 0; i < vertexCount; i++) {
            int offset = i * 8;
            float x = Float.intBitsToFloat(vertices[offset]);
            float y = Float.intBitsToFloat(vertices[offset + 1]);
            float z = Float.intBitsToFloat(vertices[offset + 2]);
            float u = Float.intBitsToFloat(vertices[offset + 4]);
            float v = Float.intBitsToFloat(vertices[offset + 5]);

            int packedNormal = vertices[offset + 7];
            float nx, ny, nz;
            if (packedNormal != 0) {
                nx = ((byte) (packedNormal & 0xFF)) / 127.0F;
                ny = ((byte) ((packedNormal >> 8) & 0xFF)) / 127.0F;
                nz = ((byte) ((packedNormal >> 16) & 0xFF)) / 127.0F;
            } else {
                Direction dir = quad.getDirection();
                nx = dir.getStepX();
                ny = dir.getStepY();
                nz = dir.getStepZ();
            }

            consumer.addVertex(poseMatrix, x, y, z)
                    .setColor(red, green, blue, alpha)
                    .setUv(u, v)
                    .setLight(light)
                    .setNormal(nx, ny, nz)
                    ;
        }
    }

    private static void renderGridPreview(PoseStack poseStack, Minecraft mc, Player player, Level level, Camera camera, CompoundTag tag, BlockHitResult blockHit) {
        int gridSize = tag.contains("GridSize") ? tag.getInt("GridSize") : 3;
        if (gridSize < 2) gridSize = 3;
        boolean isBannerMode = tag.contains("IsBannerMode") ? tag.getBoolean("IsBannerMode") : true;
        String gridText = tag.getString("GridText");

        BlockPos hitPos = blockHit.getBlockPos();
        Direction hitFace = blockHit.getDirection();
        BlockState hitState = level.getBlockState(hitPos);

        boolean clickedIsStampable = SignBlueprintItem.isStampableTarget(level, hitPos, hitState);

        if (hitFace.getAxis() == Direction.Axis.Y && !clickedIsStampable) {
            return;
        }

        Direction effectiveFace = hitFace;
        if (hitFace.getAxis() == Direction.Axis.Y && clickedIsStampable) {
            if (hitState.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                effectiveFace = hitState.getValue(BlockStateProperties.HORIZONTAL_FACING);
                if (hitState.getBlock() instanceof LetterBlock && hitState.hasProperty(BlockStateProperties.ATTACH_FACE) && hitState.getValue(BlockStateProperties.ATTACH_FACE) != AttachFace.WALL) {
                    effectiveFace = effectiveFace.getCounterClockWise();
                }
            }
        }

        AttachFace clickedAttachFace = AttachFace.WALL;
        Direction clickedFacing = effectiveFace;
        int clickedFacingRotation = SignRotation.fromDirection(clickedFacing);

        if (clickedIsStampable) {
            if (hitState.hasProperty(BlockStateProperties.ATTACH_FACE)) {
                clickedAttachFace = hitState.getValue(BlockStateProperties.ATTACH_FACE);
            }
            if (hitState.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                clickedFacing = hitState.getValue(BlockStateProperties.HORIZONTAL_FACING);
            }
            if (level.getBlockEntity(hitPos) instanceof com.boran.signbuilder.block.entity.GridSignBlockEntity gbe) {
                clickedFacingRotation = gbe.getFacingRotation();
            } else if (level.getBlockEntity(hitPos) instanceof com.boran.signbuilder.block.entity.LetterBlockEntity lbe) {
                clickedFacingRotation = lbe.getEffectiveMaster().getFacingRotation();
            } else {
                clickedFacingRotation = SignRotation.fromDirection(clickedFacing);
            }
            if (hitState.getBlock() instanceof com.boran.signbuilder.block.LetterBlock && clickedAttachFace != AttachFace.WALL) {
                clickedFacing = clickedFacing.getCounterClockWise();
                clickedFacingRotation = Math.floorMod(clickedFacingRotation - 2, 8);
            }
            if (clickedAttachFace != AttachFace.WALL) {
                effectiveFace = clickedFacing;
            }
        }

        boolean isVertical = tag.getBoolean("IsVertical");
        Vec3 hitLoc = blockHit.getLocation();
        int targetLine;
        int startOffset;
        if (isVertical) {
            targetLine = SignBlueprintItem.getHitSubCellCol(effectiveFace, hitLoc, gridSize);
            startOffset = SignBlueprintItem.getHitSubCellRow(hitLoc, gridSize);
        } else {
            targetLine = SignBlueprintItem.getHitSubCellRow(hitLoc, gridSize);
            startOffset = SignBlueprintItem.getHitSubCellCol(effectiveFace, hitLoc, gridSize);
        }

        boolean withBackplate = tag.getBoolean("WithBackplate");
        boolean wall = (clickedAttachFace == AttachFace.WALL);

        int numBlocks;
        java.util.List<java.util.Map<Integer, String>> blocksCells = new java.util.ArrayList<>();

        if (isBannerMode && !gridText.isEmpty()) {
            int firstBlockCap = gridSize - startOffset;
            if (gridText.length() <= firstBlockCap) {
                numBlocks = 1;
            } else {
                int rem = gridText.length() - firstBlockCap;
                numBlocks = 1 + (rem + gridSize - 1) / gridSize;
            }

            for (int b = 0; b < numBlocks; b++) {
                blocksCells.add(SignBlueprintItem.getBannerCellsForBlock(gridText, b, gridSize, isVertical, targetLine, startOffset));
            }
        } else {
            numBlocks = 1;
            java.util.Map<Integer, String> cells = new java.util.HashMap<>();
            if (tag.contains("GridCells", net.minecraft.nbt.Tag.TAG_LIST)) {
                net.minecraft.nbt.ListTag list = tag.getList("GridCells", net.minecraft.nbt.Tag.TAG_COMPOUND);
                for (int i = 0; i < list.size(); i++) {
                    CompoundTag ctag = list.getCompound(i);
                    int idx;
                    if (ctag.contains("Col") && ctag.contains("Row")) {
                        int gSize = ctag.contains("GridSize") ? ctag.getInt("GridSize") : gridSize;
                        int col = ctag.getInt("Col");
                        int row = ctag.getInt("Row");
                        idx = com.boran.signbuilder.block.entity.GridSignBlockEntity.makeKey(false, gSize, col, row);
                    } else {
                        idx = ctag.getInt("Index");
                    }
                    String cPath = ctag.getString("Char");
                    if (!cPath.isEmpty()) {
                        cells.put(idx, cPath);
                    }
                }
            }
            if (cells.isEmpty() && !gridText.isEmpty()) {
                int max = Math.min(gridText.length(), gridSize * gridSize);
                for (int i = 0; i < max; i++) {
                    char ch = gridText.charAt(i);
                    if (ch != ' ') {
                        String path = SignBlueprintItem.getBlockPathForChar(ch);
                        if (path != null) cells.put(i, path);
                    }
                }
            }
            if (cells.isEmpty()) return;
            blocksCells.add(cells);
        }
        int stepRotation = clickedIsStampable
                ? clickedFacingRotation
                : (wall ? SignRotation.fromDirection(effectiveFace) : SignRotation.fromDirection(player.getDirection().getCounterClockWise()));
        int rightX = SignRotation.horizontalStepX(stepRotation, wall);
        int rightZ = SignRotation.horizontalStepZ(stepRotation, wall);
        int placementDir = wall ? 0 : tag.getInt("PlacementDirection");
        int stepX = rightX;
        int stepZ = rightZ;
        if (placementDir == 1) {
            Direction forwardDir = player.getDirection();
            stepX = forwardDir.getStepX();
            stepZ = forwardDir.getStepZ();
        } else if (placementDir == 2) {
            stepX = -rightX;
            stepZ = -rightZ;
        }

        BlockPos baseTargetPos = clickedIsStampable ? hitPos : hitPos.relative(hitFace);

        Vec3 camPos = camera.getPosition();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.translucent());

        boolean allCanPlace = true;
        boolean[] canPlaceBlock = new boolean[numBlocks];
        for (int b = 0; b < numBlocks; b++) {
            BlockPos targetPos = (isBannerMode && isVertical)
                    ? baseTargetPos.below(b)
                    : offsetRight(baseTargetPos, stepX, stepZ, b);
            BlockState targetState = level.getBlockState(targetPos);
            boolean stampExisting = SignBlueprintItem.isStampableTarget(level, targetPos, targetState);

            AttachFace attachFace = clickedAttachFace;
            Direction facing = clickedFacing;
            int facingRotation = clickedFacingRotation;

            if (stampExisting) {
                if (targetState.hasProperty(BlockStateProperties.ATTACH_FACE)) {
                    attachFace = targetState.getValue(BlockStateProperties.ATTACH_FACE);
                }
                if (targetState.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                    facing = targetState.getValue(BlockStateProperties.HORIZONTAL_FACING);
                }
                if (level.getBlockEntity(targetPos) instanceof com.boran.signbuilder.block.entity.GridSignBlockEntity gbe) {
                    facingRotation = gbe.getFacingRotation();
                } else if (level.getBlockEntity(targetPos) instanceof com.boran.signbuilder.block.entity.LetterBlockEntity lbe) {
                    facingRotation = lbe.getEffectiveMaster().getFacingRotation();
                } else {
                    facingRotation = SignRotation.fromDirection(facing);
                }
                if (targetState.getBlock() instanceof com.boran.signbuilder.block.LetterBlock && attachFace != AttachFace.WALL) {
                    facing = facing.getCounterClockWise();
                    facingRotation = Math.floorMod(facingRotation - 2, 8);
                }
            } else if (!clickedIsStampable) {
                attachFace = AttachFace.WALL;
                facing = effectiveFace;
                facingRotation = SignRotation.fromDirection(facing);
            }

            boolean isBack = false;
            if (stampExisting || clickedIsStampable) {
                if (attachFace == AttachFace.WALL) {
                    if (effectiveFace == facing.getOpposite()) {
                        isBack = true;
                    } else if (effectiveFace != facing) {
                        double side = (player.getX() - (targetPos.getX() + 0.5)) * SignRotation.facingX(facingRotation)
                                + (player.getZ() - (targetPos.getZ() + 0.5)) * SignRotation.facingZ(facingRotation);
                        if (side < 0.0) isBack = true;
                    }
                } else {
                    Vec3 look = player.getLookAngle();
                    double dot = look.x * SignRotation.facingX(facingRotation) + look.z * SignRotation.facingZ(facingRotation);
                    if (dot > 0.05) {
                        isBack = true;
                    } else if (dot < -0.05) {
                        isBack = false;
                    } else {
                        double side = (player.getX() - (targetPos.getX() + 0.5)) * SignRotation.facingX(facingRotation)
                                + (player.getZ() - (targetPos.getZ() + 0.5)) * SignRotation.facingZ(facingRotation);
                        if (side < 0.0) isBack = true;
                    }
                }
            }

            boolean cp;
            if (clickedIsStampable) {
                cp = stampExisting && SignBlueprintItem.canPlaceGridBlock(level, targetPos, effectiveFace, gridSize, blocksCells.get(b), isBack);
            } else {
                cp = SignBlueprintItem.canPlaceGridBlock(level, targetPos, effectiveFace, gridSize, blocksCells.get(b), isBack);
            }
            canPlaceBlock[b] = cp;
            if (!cp) {
                allCanPlace = false;
            }
        }

        for (int b = 0; b < numBlocks; b++) {
            BlockPos targetPos = (isBannerMode && isVertical)
                    ? baseTargetPos.below(b)
                    : offsetRight(baseTargetPos, stepX, stepZ, b);
            BlockState targetState = level.getBlockState(targetPos);

            boolean stampExisting = SignBlueprintItem.isStampableTarget(level, targetPos, targetState);
            boolean canPlace = canPlaceBlock[b] && allCanPlace;

            AttachFace attachFace = clickedAttachFace;
            Direction facing = clickedFacing;
            int facingRotation = clickedFacingRotation;

            if (stampExisting) {
                if (targetState.hasProperty(BlockStateProperties.ATTACH_FACE)) {
                    attachFace = targetState.getValue(BlockStateProperties.ATTACH_FACE);
                }
                if (targetState.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                    facing = targetState.getValue(BlockStateProperties.HORIZONTAL_FACING);
                }
                if (level.getBlockEntity(targetPos) instanceof com.boran.signbuilder.block.entity.GridSignBlockEntity gbe) {
                    facingRotation = gbe.getFacingRotation();
                } else if (level.getBlockEntity(targetPos) instanceof com.boran.signbuilder.block.entity.LetterBlockEntity lbe) {
                    facingRotation = lbe.getEffectiveMaster().getFacingRotation();
                } else {
                    facingRotation = SignRotation.fromDirection(facing);
                }
                if (targetState.getBlock() instanceof com.boran.signbuilder.block.LetterBlock && attachFace != AttachFace.WALL) {
                    facing = facing.getCounterClockWise();
                    facingRotation = Math.floorMod(facingRotation - 2, 8);
                }
            } else if (!clickedIsStampable) {
                attachFace = AttachFace.WALL;
                facing = effectiveFace;
                facingRotation = SignRotation.fromDirection(facing);
            }

            boolean isBack = false;
            if (stampExisting || clickedIsStampable) {
                if (attachFace == AttachFace.WALL) {
                    if (effectiveFace == facing.getOpposite()) {
                        isBack = true;
                    } else if (effectiveFace != facing) {
                        double side = (player.getX() - (targetPos.getX() + 0.5)) * SignRotation.facingX(facingRotation)
                                + (player.getZ() - (targetPos.getZ() + 0.5)) * SignRotation.facingZ(facingRotation);
                        if (side < 0.0) isBack = true;
                    }
                } else {
                    Vec3 look = player.getLookAngle();
                    double dot = look.x * SignRotation.facingX(facingRotation) + look.z * SignRotation.facingZ(facingRotation);
                    if (dot > 0.05) {
                        isBack = true;
                    } else if (dot < -0.05) {
                        isBack = false;
                    } else {
                        double side = (player.getX() - (targetPos.getX() + 0.5)) * SignRotation.facingX(facingRotation)
                                + (player.getZ() - (targetPos.getZ() + 0.5)) * SignRotation.facingZ(facingRotation);
                        if (side < 0.0) isBack = true;
                    }
                }
            }
            poseStack.pushPose();
            poseStack.translate(targetPos.getX() - camPos.x, targetPos.getY() - camPos.y, targetPos.getZ() - camPos.z);

            int rotationDegrees = SignRotation.deltaDegrees(facingRotation, facing);
            if (rotationDegrees != 0) {
                poseStack.translate(0.5, 0.0, 0.5);
                poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(rotationDegrees));
                poseStack.translate(-0.5, 0.0, -0.5);
            }

            if (withBackplate && !stampExisting && !clickedIsStampable) {
                BlockState plateState = ModBlocks.BACKPLATE.get().defaultBlockState()
                        .setValue(BackplateBlock.FACING, facing)
                        .setValue(BackplateBlock.FACE, attachFace);
                BakedModel plateModel = mc.getBlockRenderer().getBlockModel(plateState);
                float bpR = canPlace ? 0.85F : 1.0F;
                float bpG = canPlace ? 0.85F : 0.2F;
                float bpB = canPlace ? 0.85F : 0.2F;
                renderGhostModel(poseStack, consumer, plateModel, plateState, bpR, bpG, bpB, 0.4F, 15728880);
            }

            boolean hasPlate = stampExisting || (clickedIsStampable || withBackplate);



            java.util.Map<Integer, String> cellMap = blocksCells.get(b);
            for (java.util.Map.Entry<Integer, String> entry : cellMap.entrySet()) {
                int index = entry.getKey();
                boolean cellIsBack = isBack || (index >= 10000);
                if (attachFace == AttachFace.WALL && cellIsBack) continue;

                int cellGridSize = gridSize;
                int col, row;
                if (index >= 200) {
                    cellGridSize = (index % 10000) / 100;
                    row = (index % 100) / 10;
                    col = index % 10;
                } else {
                    if (index < 0 || index >= gridSize * gridSize) continue;
                    col = index % gridSize;
                    row = index / gridSize;
                }
                String path = entry.getValue();
                Block letterBlock = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("signbuilder", path));
                if (letterBlock == null || letterBlock == net.minecraft.world.level.block.Blocks.AIR) continue;

                Direction cellEffectiveFacing = cellIsBack ? facing.getOpposite() : facing;
                Direction cellFacing = (attachFace != AttachFace.WALL) ? cellEffectiveFacing.getClockWise() : cellEffectiveFacing;
                AttachFace cellFace = (attachFace != AttachFace.WALL) ? attachFace : AttachFace.WALL;

                BlockState letterState = letterBlock.defaultBlockState();
                if (letterState.hasProperty(LetterBlock.FACING)) letterState = letterState.setValue(LetterBlock.FACING, cellFacing);
                if (letterState.hasProperty(LetterBlock.FACE)) letterState = letterState.setValue(LetterBlock.FACE, cellFace);

                float scale = 1.0f / cellGridSize;
                float colShift = (cellGridSize - 1) / 2.0f - col;
                float rowShift = (cellGridSize - 1) / 2.0f - row;
                if (rotationDegrees != 0 && attachFace != AttachFace.WALL) {
                    colShift *= 1.4142135f;
                }

                org.joml.Vector3f baseTrans = com.boran.signbuilder.client.grid.GridOffsetHelper.getBaseTranslation(attachFace, cellEffectiveFacing, cellIsBack);
                org.joml.Vector3f offsets = com.boran.signbuilder.client.grid.GridOffsetHelper.getOffset(attachFace, cellEffectiveFacing, colShift, rowShift, scale);
                org.joml.Vector3f cl = com.boran.signbuilder.client.grid.GridOffsetHelper.getClearance(attachFace, cellEffectiveFacing, hasPlate);
                org.joml.Vector3f c = com.boran.signbuilder.client.grid.GridOffsetHelper.getCenter(attachFace, cellEffectiveFacing);

                poseStack.pushPose();
                poseStack.translate(baseTrans.x + offsets.x + cl.x, baseTrans.y + offsets.y + cl.y, baseTrans.z + offsets.z + cl.z);
                poseStack.translate(c.x, c.y, c.z);
                poseStack.scale(scale, scale, scale);
                poseStack.translate(-c.x, -c.y, -c.z);

                BakedModel letterModel = mc.getBlockRenderer().getBlockModel(letterState);
                float charR = cellIsBack ? (canPlace ? 1.0F : 1.0F) : (canPlace ? 0.3F : 1.0F);
                float charG = cellIsBack ? (canPlace ? 0.75F : 0.2F) : (canPlace ? 0.95F : 0.2F);
                float charB = cellIsBack ? (canPlace ? 0.25F : 0.2F) : (canPlace ? 1.0F : 0.2F);
                float charA = cellIsBack ? 0.75F : 0.70F;
                renderGhostModel(poseStack, consumer, letterModel, letterState, charR, charG, charB, charA, 15728880);

                poseStack.popPose();
            }

            poseStack.popPose();
        }

        bufferSource.endBatch(RenderType.translucent());
        Map<Item, Integer> materials = new LinkedHashMap<>();
        for (int b = 0; b < numBlocks; b++) {
            BlockPos target = isBannerMode && isVertical ? baseTargetPos.below(b) : offsetRight(baseTargetPos, stepX, stepZ, b);
            boolean addPlate = withBackplate && !SignBlueprintItem.isStampableTarget(level, target, level.getBlockState(target));
            SignBlueprintItem.addGridMaterialCosts(materials, blocksCells.get(b), addPlate, wall);
        }
        renderMaterials(poseStack, mc, player, camera, baseTargetPos, 1, bufferSource, materials);
    }
    private record MaterialRow(String name, int available, int required) {}

    private static void renderArchPreview(PoseStack pose, Minecraft mc, Player player, Level level, Camera camera,
                                          CompoundTag tag, BlockHitResult hit) {
        BlockPos start = com.boran.signbuilder.item.ArchBlueprint.start(level, tag);
        BlockPos end = com.boran.signbuilder.item.ArchBlueprint.anchor(level, hit.getBlockPos(), hit.getDirection());
        if (end == null) return;
        var plan = com.boran.signbuilder.item.ArchBlueprint.plan(start, end,
                tag.getString("ArchText"), tag.getInt(com.boran.signbuilder.item.ArchBlueprint.MODE));
        var buffer = mc.renderBuffers().bufferSource();
        var consumer = buffer.getBuffer(RenderType.translucent());
        var structure = com.boran.signbuilder.block.SignStructure.fromId(tag.getInt(com.boran.signbuilder.item.ArchBlueprint.STRUCTURE));
        var wood = ArchitecturalSignRenderer.structureSurface(structure);
        var renderer = mc.getBlockRenderer();
        var woodModel = renderer.getBlockModel(wood);
        var cameraPos = camera.getPosition();
        if (plan == null) {
            pose.pushPose();
            pose.translate(end.getX() - cameraPos.x, end.getY() + 0.023 - cameraPos.y, end.getZ() - cameraPos.z);
            pose.scale(1, 0.07F, 1);
            renderGhostModel(pose, consumer, woodModel, wood, start == null ? 0.36F : 1F,
                    start == null ? 0.95F : 0.27F, start == null ? 1F : 0.27F, 0.65F, 15728880);
            pose.popPose();
            buffer.endBatch(RenderType.translucent());
            return;
        }
        var sprite = ArchitecturalSignRenderer.archTexture(structure);
        var existing = plan.existing(level);
        boolean replacing = !existing.isEmpty();
        for (int i = 0; i < plan.panels().size(); i++) {
            var panel = plan.panels().get(i);
            boolean clear = replacing ? level.mayInteract(player, panel.pos()) : plan.canPlace(level, player, panel);
            pose.pushPose();
            pose.translate(panel.pos().getX() - cameraPos.x, panel.pos().getY() - cameraPos.y,
                    panel.pos().getZ() - cameraPos.z);
            if (!replacing || existing.get(i).structure() != structure) {
                pose.pushPose();
                ArchitecturalSignRenderer.orient(pose, plan.right());
                if (replacing) pose.scale(1F, 1F, 1.025F);
                ArchitecturalSignRenderer.archBoard(pose, consumer, sprite, panel.center(),
                        panel.slope(), clear ? 0x85F7FF : 0xFF4D4D, 133, 15728880,
                        i == 0, i == plan.panels().size() - 1);
                pose.popPose();
            }
            if (panel.glyph() != null) {
                int span = plan.panels().size() - 1;
                float curvature = com.boran.signbuilder.item.ArchTextLayout.curvature(span,
                        tag.getInt(com.boran.signbuilder.item.ArchBlueprint.MODE));
                ArchitecturalSignRenderer.archGlyphPose(pose, plan.right(), panel.center(), panel.slope(),
                        curvature, span, replacing ? 0.15F : 0.131F, false);
                BlockState glyph = ArchitecturalSignRenderer.glyphState(panel.glyph(), com.boran.signbuilder.block.SignMaterial.DEFAULT);
                renderGhostModel(pose, consumer, renderer.getBlockModel(glyph), glyph, 1F,
                        clear ? 1F : 0.34F, clear ? 1F : 0.34F, 0.78F, 15728880);
            }
            pose.popPose();
        }
        buffer.endBatch(RenderType.translucent());
        renderMaterials(pose, mc, player, camera, start, 2, buffer,
                replacing ? plan.replacementMaterials(existing, structure) : plan.materials(structure));
    }

    private static void renderMaterials(PoseStack pose, Minecraft mc, Player player, Camera camera, BlockPos anchor,
                                        int height, MultiBufferSource.BufferSource buffer, Map<Item, Integer> materials) {
        if (materials.isEmpty()) return;
        boolean creative = player.isCreative();
        List<MaterialRow> rows = new ArrayList<>(materials.size());
        for (Map.Entry<Item, Integer> entry : materials.entrySet()) {
            Item item = entry.getKey();
            rows.add(new MaterialRow(item.getDefaultInstance().getHoverName().getString(),
                    creative ? entry.getValue() : SignBlueprintItem.countItemInInventory(player, item), entry.getValue()));
        }
        rows.sort(Comparator.comparing((MaterialRow row) -> row.available >= row.required));
        int pageSize = 20;
        int pageCount = (rows.size() + pageSize - 1) / pageSize;
        int page = (int) ((net.minecraft.Util.getMillis() / 5000) % pageCount);
        int first = page * pageSize;
        int visible = Math.min(pageSize, rows.size() - first);
        int columns = visible > 10 ? 2 : 1;
        int perColumn = (visible + columns - 1) / columns;
        int columnWidth = 112;
        Font font = mc.font;
        Vec3 position = camera.getPosition();
        double distance = position.distanceTo(Vec3.atCenterOf(anchor));
        float scale = (float) Math.min(columns == 1 ? 0.017 : 0.014, Math.max(0.005, distance * 0.006));
        pose.pushPose();
        pose.translate(anchor.getX() + 0.5 - position.x, anchor.getY() + height + 0.18 - position.y,
                anchor.getZ() + 0.5 - position.z);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        pose.translate(0.25, 0, 0);
        pose.scale(scale, -scale, scale);
        Matrix4f matrix = pose.last().pose();
        Component title = Component.translatable("gui.signbuilder.blueprint.materials");
        if (pageCount > 1) title = title.copy().append("  " + (page + 1) + "/" + pageCount);
        int top = -perColumn * 11;
        font.drawInBatch(title, 0, top - 12, 0xFFB9F4FD, true, matrix, buffer, Font.DisplayMode.SEE_THROUGH, 0xC0101824, 15728880);
        for (int i = 0; i < visible; i++) {
            MaterialRow row = rows.get(first + i);
            int x = i / perColumn * (columnWidth + 10);
            int y = top + i % perColumn * 11;
            String count = creative ? "\u00D7" + row.required : row.available + "/" + row.required;
            int countWidth = font.width(count);
            String name = font.plainSubstrByWidth(row.name, columnWidth - countWidth - 8);
            font.drawInBatch(name, x, y, 0xFFE4EEF6, true, matrix, buffer, Font.DisplayMode.SEE_THROUGH, 0xB8101824, 15728880);
            int countColor = creative ? 0xFFBECBD7 : row.available >= row.required ? 0xFF7FEDA7 : 0xFFFF8C82;
            font.drawInBatch(count, x + columnWidth - countWidth, y, countColor, true, matrix, buffer,
                    Font.DisplayMode.SEE_THROUGH, 0xB8101824, 15728880);
        }
        pose.popPose();
        buffer.endBatch();
    }

}
