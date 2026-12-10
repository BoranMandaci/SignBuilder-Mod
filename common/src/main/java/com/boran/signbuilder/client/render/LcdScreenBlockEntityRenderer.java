package com.boran.signbuilder.client.render;

import com.boran.signbuilder.client.LcdTextAnimation;
import com.boran.signbuilder.util.LcdPixelArt;
import com.boran.signbuilder.util.LcdLoopContent;
import com.boran.signbuilder.util.LcdDocument;
import com.boran.signbuilder.util.LcdTextEffects;
import com.boran.signbuilder.block.LcdScreenBlock;
import com.boran.signbuilder.block.entity.LcdScreenBlockEntity;
import com.boran.signbuilder.block.entity.LcdTextFormatter;
import com.boran.signbuilder.client.LcdFontHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import com.mojang.math.Matrix4f;

import java.util.HashMap;
import java.util.Map;

public class LcdScreenBlockEntityRenderer implements BlockEntityRenderer<LcdScreenBlockEntity> {

    private static final class LcdRenderTypes extends net.minecraft.client.renderer.RenderStateShard {
        private static final Map<ResourceLocation, RenderType> ART_TYPES = new HashMap<>();
        private static final RenderType CANVAS = RenderType.create(
                "signbuilder_lcd_canvas",
                com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR_LIGHTMAP,
                com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS,
                4096,
                false,
                false,
                RenderType.CompositeState.builder()
                        .setShaderState(POSITION_COLOR_LIGHTMAP_SHADER)
                        .setTextureState(NO_TEXTURE)
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setLightmapState(LIGHTMAP)
                        .setDepthTestState(LEQUAL_DEPTH_TEST)
                        .setWriteMaskState(COLOR_WRITE)
                        .setCullState(NO_CULL)
                        .createCompositeState(false)
        );

        private LcdRenderTypes(String name, Runnable setupState, Runnable clearState) {
            super(name, setupState, clearState);
        }

        private static RenderType art(ResourceLocation id) {
            return ART_TYPES.computeIfAbsent(id, texture -> RenderType.create(
                    "signbuilder_lcd_art",
                    com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,
                    com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS,
                    256, false, false,
                    RenderType.CompositeState.builder()
                            .setShaderState(RENDERTYPE_TEXT_SHADER)
                            .setTextureState(new TextureStateShard(texture, false, false))
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setLightmapState(LIGHTMAP)
                            .setDepthTestState(LEQUAL_DEPTH_TEST)
                            .setWriteMaskState(COLOR_WRITE)
                            .setCullState(NO_CULL)
                            .createCompositeState(false)));
        }
    }


    public LcdScreenBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public boolean shouldRenderOffScreen(LcdScreenBlockEntity blockEntity) {
        return blockEntity.cachedWidthBlocks > 1 || blockEntity.cachedHeightBlocks > 1;
    }

    public net.minecraft.world.phys.AABB getRenderBoundingBox(LcdScreenBlockEntity blockEntity) {
        return blockEntity.getRenderBoundingBox();
    }

    public net.minecraft.world.phys.AABB getViewBoundingBox(LcdScreenBlockEntity blockEntity) {
        return blockEntity.getRenderBoundingBox();
    }

    private static boolean hasDisplayContent(LcdScreenBlockEntity be) {
        String t = be.getText();
        return (t != null && !t.trim().isEmpty())
                || be.isShowTime() || be.isShowWeather() || be.isShowPlayer() || be.isShowDay()
                || be.getTheme() != 0 || be.getVisualAnim() != 0 || be.isActiveVisualLoop() || be.getStorageMonitorMode() != 0;
    }

    @Override
    public void render(LcdScreenBlockEntity entity, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        Level level = entity.getLevel();
        if (level == null) return;

        BlockState state = entity.getBlockState();
        if (!(state.getBlock() instanceof LcdScreenBlock)) return;

        Direction facing = state.getValue(LcdScreenBlock.FACING);
        AttachFace face = state.getValue(LcdScreenBlock.FACE);

        long gameTime = level.getGameTime();
        BlockPos masterPos;
        int widthBlocks;
        int heightBlocks;

        if (entity.cachedMasterPos != null && gameTime - entity.lastCacheUpdateTick < 20L) {
            masterPos = entity.cachedMasterPos;
            widthBlocks = entity.cachedWidthBlocks;
            heightBlocks = entity.cachedHeightBlocks;
        } else {
            masterPos = LcdScreenBlock.getMasterPos(level, entity.getBlockPos(), state);
            Direction rightDir = LcdScreenBlock.getScreenRightDir(facing, face);
            Direction downDir = LcdScreenBlock.getScreenDownDir(facing, face);

            widthBlocks = 1;
            BlockPos checkRight = masterPos;
            for (int i = 1; i < 32; i++) {
                if (LcdScreenBlock.isConnectedNeighbor(level, checkRight, rightDir, facing, face)) {
                    widthBlocks++;
                    checkRight = checkRight.relative(rightDir);
                } else {
                    break;
                }
            }

            heightBlocks = 1;
            BlockPos checkDown = masterPos;
            for (int i = 1; i < 32; i++) {
                if (LcdScreenBlock.isConnectedNeighbor(level, checkDown, downDir, facing, face)) {
                    heightBlocks++;
                    checkDown = checkDown.relative(downDir);
                } else {
                    break;
                }
            }

            entity.cachedMasterPos = masterPos;
            entity.cachedWidthBlocks = widthBlocks;
            entity.cachedHeightBlocks = heightBlocks;
            entity.cachedRenderBoundingBox = null;
            entity.lastCacheUpdateTick = gameTime;
        }

        BlockPos myPos = entity.getBlockPos();
        boolean isMaster = masterPos.equals(myPos);
        LcdScreenBlockEntity master;
        if (isMaster) {
            master = entity;
        } else {
            BlockEntity be = level.getBlockEntity(masterPos);
            if (be instanceof LcdScreenBlockEntity masterBe) {
                master = masterBe;
            } else {
                master = entity;
            }
        }

        Direction rightDir = LcdScreenBlock.getScreenRightDir(facing, face);
        Direction downDir = LcdScreenBlock.getScreenDownDir(facing, face);

        net.minecraft.world.phys.Vec3 camPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double midX = masterPos.getX() + 0.5 + (rightDir.getStepX() * (widthBlocks - 1) + downDir.getStepX() * (heightBlocks - 1)) * 0.5;
        double midY = masterPos.getY() + 0.5 + (rightDir.getStepY() * (widthBlocks - 1) + downDir.getStepY() * (heightBlocks - 1)) * 0.5;
        double midZ = masterPos.getZ() + 0.5 + (rightDir.getStepZ() * (widthBlocks - 1) + downDir.getStepZ() * (heightBlocks - 1)) * 0.5;

        double camDx = camPos.x - midX;
        double camDy = camPos.y - midY;
        double camDz = camPos.z - midZ;
        double distSq = camDx * camDx + camDy * camDy + camDz * camDz;
        if (distSq > 96.0 * 96.0) return;

        Direction normDir = (face == AttachFace.WALL) ? facing : (face == AttachFace.FLOOR ? Direction.UP : Direction.DOWN);
        double dot = camDx * normDir.getStepX() + camDy * normDir.getStepY() + camDz * normDir.getStepZ();
        if (dot < -0.15) return;

        long now = System.nanoTime();
        boolean newFrame = (gameTime != master.lastRenderGameTime)
                || (partialTick != master.lastRenderPartialTick)
                || (now - master.lastRenderNanoTime > 2_500_000L)
                || myPos.equals(master.activeRenderPos);
        if (!newFrame) {
            return;
        }
        master.activeRenderPos = myPos;
        master.lastRenderGameTime = gameTime;
        master.lastRenderPartialTick = partialTick;
        master.lastRenderNanoTime = now;

        String text = master.getText();
        boolean hasText = text != null && !text.trim().isEmpty();
        boolean hasWidgets = master.hasWidgets();
        int visualAnim = master.getVisualAnim();
        boolean activeLoop = master.isActiveVisualLoop();
        boolean artOutput = master.isPixelArtOutput();
        if (!hasText && !hasWidgets && !artOutput && master.getTheme() == 0
                && visualAnim == 0 && !activeLoop && master.getStorageMonitorMode() == 0) return;

        Font font = Minecraft.getInstance().font;

        poseStack.pushPose();

        if (!isMaster) {
            poseStack.translate(masterPos.getX() - myPos.getX(), masterPos.getY() - myPos.getY(), masterPos.getZ() - myPos.getZ());
        }

        poseStack.translate(0.5, 0.5, 0.5);

        if (face == AttachFace.WALL) {
            poseStack.mulPose(Vector3f.YP.rotationDegrees(-facing.toYRot()));
            poseStack.translate(0.0, 0.0, -0.402);
        } else if (face == AttachFace.FLOOR) {
            poseStack.mulPose(Vector3f.YP.rotationDegrees(-facing.toYRot()));
            poseStack.mulPose(Vector3f.XP.rotationDegrees(-90.0f));
            poseStack.translate(0.0, 0.0, -0.402);
        } else {
            poseStack.mulPose(Vector3f.YP.rotationDegrees(-facing.toYRot()));
            poseStack.mulPose(Vector3f.XP.rotationDegrees(90.0f));
            poseStack.translate(0.0, 0.0, -0.402);
        }

        float centerX = (widthBlocks - 1.0f) * 0.5f;
        float centerY = -(heightBlocks - 1.0f) * 0.5f;
        poseStack.translate(centerX, centerY, 0.0);

        float baseScale = 0.022f;
        float fontScale = (heightBlocks == 1) ? baseScale : (baseScale * (1.0f + (heightBlocks - 1) * 0.45f));
        poseStack.scale(fontScale, -fontScale, fontScale);

        int rawColor = master.isRainbow() ? com.boran.signbuilder.util.RainbowColorHelper.getRainbowRgb() : master.getColor();
        int theme = master.getTheme();
        int color = resolveTextThemeColor(rawColor, theme);

        int light = master.isGlow() ? 15728880 : packedLight;
        boolean textShadow = master.isGlow() && theme != 12;

        long timeMs = System.currentTimeMillis();
        int align = master.getAlign();
        int mode1 = master.getMode();
        int mode2 = master.getMode2();
        int speed = Math.max(1, Math.min(4, master.getSpeed()));
        double pixelsPerSec = textPixelsPerSecond(speed);

        float halfScreenWidth = (widthBlocks * 0.5f) / fontScale;
        float halfScreenHeight = (heightBlocks * 0.5f) / fontScale;
        float margin = 0.055f / fontScale;
        float minX = -halfScreenWidth + margin;
        float maxX = halfScreenWidth - margin;
        float topY = -halfScreenHeight + margin;
        float bottomY = halfScreenHeight - margin;

        int bgLight = (theme == 12) ? light : 15728880;
        renderScreenBackground(poseStack, bufferSource, theme, master.getColor(), master.isRainbow(), minX, maxX, topY, bottomY, bgLight);
        if (bufferSource instanceof MultiBufferSource.BufferSource bs) {
            bs.endBatch(LcdRenderTypes.CANVAS);
        }

        if (!artOutput && hasWidgets && visualAnim == 0 && !activeLoop && master.getStorageMonitorMode() == 0) {
            renderCornerWidgets(font, poseStack, bufferSource, master, level, minX, maxX, topY, bottomY, light, color, master.getFontStyle(), null);
        }

        if (artOutput) {
            if (distSq <= 64 * 64) drawPixelArt(poseStack, bufferSource, master.getPixelArt(), widthBlocks, heightBlocks,
                    minX, maxX, topY, bottomY, bgLight);
        } else if (master.getStorageMonitorMode() == 1) {
            LcdStorageRenderer.render3D(font, poseStack, bufferSource, LcdRenderTypes.CANVAS,
                    master, level, minX, maxX, topY, bottomY,
                    widthBlocks, heightBlocks,
                    theme, light, rawColor, master.isGlow(), master.getFontStyle(), timeMs);
        } else if (activeLoop) {
            LcdScreenBlockEntity.LoopPlaybackState loopState = master.getLoopPlayback(timeMs);
            int stepColSpec = loopState.stepColor();
            boolean stepRainbow = (stepColSpec == -2) || (stepColSpec == -1 && master.isRainbow());
            int stepRawCol = stepRainbow
                    ? com.boran.signbuilder.util.RainbowColorHelper.getRainbowRgb()
                    : (stepColSpec >= 0 ? stepColSpec : master.getColor());
            int stepResolvedCol = resolveTextThemeColor(stepRawCol, theme);

            var content = master.getLoopContent(loopState.stepIndex());
            if (loopState.animId() == 0) {
                int stepIdx = loopState.stepIndex();
                var document = content.document();
                if (document != null) {
                    renderCornerWidgets(font, poseStack, bufferSource, master, level, minX, maxX, topY, bottomY,
                            light, stepResolvedCol, master.getFontStyle(), document);
                    renderDocument(font, poseStack, bufferSource, master, level, minX, maxX, topY, bottomY,
                            align, document.speed(), textPixelsPerSecond(document.speed()), timeMs, stepResolvedCol,
                            textShadow, theme == 12, light, document);
                } else {
                    if (hasWidgets) {
                        renderCornerWidgets(font, poseStack, bufferSource, master, level, minX, maxX, topY, bottomY,
                                light, stepResolvedCol, master.getFontStyle(), null);
                    }
                    if (master.hasSceneOverlay(stepIdx) || master.getLoopEffectiveAlign(stepIdx) != align
                            || master.getLoopEffectiveMode(stepIdx, 0) != mode1 || master.getLoopEffectiveMode(stepIdx, 1) != mode2) {
                        renderTextBlock(font, poseStack, bufferSource, master, level, minX, maxX, halfScreenHeight,
                                master.getLoopResolvedLine(stepIdx, 0, level), master.getLoopResolvedLine(stepIdx, 1, level),
                                master.getLoopEffectiveAlign(stepIdx), master.getLoopEffectiveMode(stepIdx, 0),
                                master.getLoopEffectiveMode(stepIdx, 1), speed, pixelsPerSec, timeMs, stepResolvedCol, textShadow, theme == 12, light);
                    } else {
                        renderDocument(font, poseStack, bufferSource, master, level, minX, maxX, topY, bottomY, align,
                                speed, pixelsPerSec, timeMs, stepResolvedCol, textShadow, theme == 12, light, null);
                    }
                }
                if (bufferSource instanceof MultiBufferSource.BufferSource bs) {
                    bs.endBatch();
                }
            } else if (loopState.animId() == LcdScreenBlockEntity.LOOP_PIXEL_ART) {
                LcdPixelArt art = content.art() != null ? content.art() : master.getPixelArt();
                if (distSq <= 64 * 64) drawPixelArt(poseStack, bufferSource, art, widthBlocks, heightBlocks,
                        minX, maxX, topY, bottomY, bgLight);
            } else {
                if (distSq <= 64.0 * 64.0) {
                    boolean lowDetail = distSq > 24.0 * 24.0;
                    poseStack.pushPose();
                    poseStack.translate(0.0, 0.0, 0.06f);
                    VertexConsumer vc = bufferSource.getBuffer(LcdRenderTypes.CANVAS);
                    LcdVisualAnimator.render3D(vc, poseStack.last().pose(), light,
                            minX, maxX, topY, bottomY,
                            loopState.animId(), speed, stepResolvedCol, stepRainbow, timeMs, lowDetail);
                    if (bufferSource instanceof MultiBufferSource.BufferSource bs) {
                        bs.endBatch(LcdRenderTypes.CANVAS);
                    }
                    poseStack.popPose();
                }
            }

            if (loopState.animId() != 0 && loopState.animId() != LcdScreenBlockEntity.LOOP_PIXEL_ART && master.hasSceneOverlay(loopState.stepIndex())) {
                int index = loopState.stepIndex();
                float band = (bottomY - topY) * 0.48f;
                coloredQuad(bufferSource.getBuffer(LcdRenderTypes.CANVAS), poseStack.last().pose(),
                        minX, bottomY - band, maxX, bottomY, 0.09f, 0xD5101720, 15728880);
                if (bufferSource instanceof MultiBufferSource.BufferSource bs) bs.endBatch(LcdRenderTypes.CANVAS);
                poseStack.pushPose();
                poseStack.translate(0, bottomY - band * 0.5f, 0.10);
                float fit = Math.min(1.0f, band / 29.0f);
                poseStack.scale(fit, fit, 1);
                renderTextBlock(font, poseStack, bufferSource, master, level, minX / fit, maxX / fit, band / (2 * fit),
                        master.getLoopResolvedLine(index, 0, level), master.getLoopResolvedLine(index, 1, level),
                        master.getLoopEffectiveAlign(index), master.getLoopEffectiveMode(index, 0),
                        master.getLoopEffectiveMode(index, 1), speed, pixelsPerSec, timeMs, stepResolvedCol, textShadow,
                        theme == 12, light);
                if (bufferSource instanceof MultiBufferSource.BufferSource bs) bs.endBatch();
                poseStack.popPose();
            }

            if (loopState.effectiveTransition() > 0 && loopState.transitionIntensity() > 0.005f) {
                poseStack.pushPose();
                poseStack.translate(0.0, 0.0, 0.12f);
                VertexConsumer tvc = bufferSource.getBuffer(LcdRenderTypes.CANVAS);
                LcdVisualAnimator.renderTransition3D(tvc, poseStack.last().pose(), 15728880,
                        minX, maxX, topY, bottomY,
                        loopState.effectiveTransition(), loopState.transitionIntensity(), loopState.transitionOutgoing(),
                        stepResolvedCol, theme, timeMs);
                if (bufferSource instanceof MultiBufferSource.BufferSource bs) {
                    bs.endBatch(LcdRenderTypes.CANVAS);
                }
                poseStack.popPose();
            }
        } else if (visualAnim > 0) {
            if (distSq <= 64.0 * 64.0) {
                boolean lowDetail = distSq > 24.0 * 24.0;
                poseStack.pushPose();
                poseStack.translate(0.0, 0.0, 0.06f);
                VertexConsumer vc = bufferSource.getBuffer(LcdRenderTypes.CANVAS);
                LcdVisualAnimator.render3D(vc, poseStack.last().pose(), light,
                        minX, maxX, topY, bottomY,
                        visualAnim, speed, color, master.isRainbow(), timeMs, lowDetail);
                if (bufferSource instanceof MultiBufferSource.BufferSource bs) {
                    bs.endBatch(LcdRenderTypes.CANVAS);
                }
                poseStack.popPose();
            }
        } else {
            renderDocument(font, poseStack, bufferSource, master, level, minX, maxX, topY, bottomY, align,
                    speed, pixelsPerSec, timeMs, color, textShadow, theme == 12, light, null);
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.gameMode != null && mc.gameMode.isDestroying() && mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult bhr) {
            int cell = crackCell(level, bhr.getBlockPos(), masterPos, facing, face, widthBlocks, heightBlocks);
            if (cell >= 0) {
                int stage = (int) (((com.boran.signbuilder.mixin.client.LcdMiningProgressAccessor) mc.gameMode).signbuilder$getDestroyProgress() * 10) - 1;
                if (stage >= 0 && stage <= 9) {
                    int hitCol = cell % widthBlocks;
                    int hitRow = cell / widthBlocks;
                    float colWidth = (maxX - minX) / widthBlocks;
                    float rowHeight = (bottomY - topY) / heightBlocks;
                    float crackX1 = minX + hitCol * colWidth;
                    float crackX2 = minX + (hitCol + 1) * colWidth;
                    float crackY1 = topY + hitRow * rowHeight;
                    float crackY2 = topY + (hitRow + 1) * rowHeight;
                    float crackZ = 0.50f;

                    net.minecraft.resources.ResourceLocation crackTex = new net.minecraft.resources.ResourceLocation("minecraft", "textures/block/destroy_stage_" + stage + ".png");
                    VertexConsumer crackConsumer = bufferSource.getBuffer(RenderType.text(crackTex));
                    Matrix4f mat = poseStack.last().pose();

                    crackConsumer.vertex(mat, crackX1, crackY2, crackZ).color(255, 255, 255, 255).uv(0.0f, 1.0f).uv2(15728880).endVertex();
                    crackConsumer.vertex(mat, crackX2, crackY2, crackZ).color(255, 255, 255, 255).uv(1.0f, 1.0f).uv2(15728880).endVertex();
                    crackConsumer.vertex(mat, crackX2, crackY1, crackZ).color(255, 255, 255, 255).uv(1.0f, 0.0f).uv2(15728880).endVertex();
                    crackConsumer.vertex(mat, crackX1, crackY1, crackZ).color(255, 255, 255, 255).uv(0.0f, 0.0f).uv2(15728880).endVertex();
                }
            }
        }

        poseStack.popPose();
    }

    private static int crackCell(LevelReader level, BlockPos pos, BlockPos masterPos,
                                 Direction facing, AttachFace face, int width, int height) {
        Direction right = LcdScreenBlock.getScreenRightDir(facing, face);
        Direction down = LcdScreenBlock.getScreenDownDir(facing, face);
        int dx = pos.getX() - masterPos.getX();
        int dy = pos.getY() - masterPos.getY();
        int dz = pos.getZ() - masterPos.getZ();
        int col = dx * right.getStepX() + dy * right.getStepY() + dz * right.getStepZ();
        int row = dx * down.getStepX() + dy * down.getStepY() + dz * down.getStepZ();
        if (col < 0 || col >= width || row < 0 || row >= height
                || !pos.equals(masterPos.relative(right, col).relative(down, row))) return -1;

        BlockState state = level.getBlockState(pos);
        boolean isPartOfScreen = state.getBlock() instanceof LcdScreenBlock
                && state.getValue(LcdScreenBlock.FACING) == facing
                && state.getValue(LcdScreenBlock.FACE) == face
                && LcdScreenBlock.getMasterPos(level, pos, state).equals(masterPos);
        return isPartOfScreen ? row * width + col : -1;
    }

    private static void drawPixelArt(PoseStack poseStack, MultiBufferSource buffers, LcdPixelArt art, int blocksWide,
                                     int blocksHigh, float left, float right, float top, float bottom, int light) {
        if (art.isEmpty()) return;
        Matrix4f matrix = poseStack.last().pose();
        if (!(buffers instanceof MultiBufferSource.BufferSource batch)) {
            VertexConsumer canvas = buffers.getBuffer(LcdRenderTypes.CANVAS);
            float pixelWidth = (right - left) / (blocksWide * LcdPixelArt.TILE_SIZE);
            float pixelHeight = (bottom - top) / (blocksHigh * LcdPixelArt.TILE_SIZE);
            art.forEachRun(blocksWide, blocksHigh, (column, row, length, ink) ->
                    coloredQuad(canvas, matrix, left + column * pixelWidth, top + row * pixelHeight,
                            left + (column + length) * pixelWidth, top + (row + 1) * pixelHeight, 0.095f, ink, light));
            return;
        }
        int visibleWidth = Math.min(blocksWide, art.blocksWide());
        int visibleHeight = Math.min(blocksHigh, art.blocksHigh());
        float endX = left + (right - left) * visibleWidth / blocksWide;
        float endY = top + (bottom - top) * visibleHeight / blocksHigh;
        float u = (float) visibleWidth / art.blocksWide();
        float v = (float) visibleHeight / art.blocksHigh();
        RenderType type = LcdRenderTypes.art(LcdArtTextures.get(art));
        VertexConsumer canvas = batch.getBuffer(type);
        canvas.vertex(matrix, left, endY, 0.095f).color(-1).uv(0, v).uv2(light).endVertex();
        canvas.vertex(matrix, endX, endY, 0.095f).color(-1).uv(u, v).uv2(light).endVertex();
        canvas.vertex(matrix, endX, top, 0.095f).color(-1).uv(u, 0).uv2(light).endVertex();
        canvas.vertex(matrix, left, top, 0.095f).color(-1).uv(0, 0).uv2(light).endVertex();
        batch.endBatch(type);
    }

    private static double textPixelsPerSecond(int speed) {
        return switch (speed) {
            case 1 -> 30.0;
            case 2 -> 60.0;
            case 3 -> 100.0;
            case 4 -> 160.0;
            default -> 60.0;
        };
    }

    private void renderDocument(Font font, PoseStack pose, MultiBufferSource buffers, LcdScreenBlockEntity screen, Level level,
                                float left, float right, float top, float bottom, int alignment, int speed, double pixelsPerSec,
                                long time, int color, boolean shadow, boolean eInk, int light, LcdLoopContent.Document document) {
        String[] lines = document == null ? screen.getResolvedLines(level) : screen.resolveLoopDocument(document, level);
        int end = lines.length;
        while (end > 0 && lines[end - 1].isBlank()) end--;
        if (end == 0) return;
        boolean styled = end > 2;
        float total = 0;
        for (int i = 0; i < end; i++) {
            int style = (document == null ? screen.getDocumentStyle(i) : document.style(i));
            styled |= LcdDocument.heading(style) || LcdDocument.alignment(style) >= 0;
            total += (font.lineHeight + 3) * LcdDocument.lineScale(style);
        }
        if (!styled) {
            renderTextBlock(font, pose, buffers, screen, level, left, right, bottom,
                    lines[0], end > 1 ? lines[1] : "", alignment,
                    LcdDocument.effects((document == null ? screen.getDocumentStyle(0) : document.style(0))), LcdDocument.effects((document == null ? screen.getDocumentStyle(1) : document.style(1))),
                    speed, pixelsPerSec, time, color, shadow, eInk, light);
            return;
        }
        float preferred = switch (screen.getFontSize()) {
            case 0 -> 0.75f;
            case 2 -> 1.35f;
            case 3 -> 1.75f;
            default -> 1.0f;
        };
        float fitted = Math.min(preferred, (bottom - top) / total);
        float y = (top + bottom - total * fitted) / 2;
        for (int i = 0; i < end; i++) {
            int style = (document == null ? screen.getDocumentStyle(i) : document.style(i));
            float scale = fitted * LcdDocument.lineScale(style);
            float rowHeight = (font.lineHeight + 3) * scale;
            if (!lines[i].isBlank()) {
                int localAlign = LcdDocument.alignment(style);
                int effects = LcdDocument.effects(style);
                String line = LcdDocument.heading(style) ? "\u00A7l" + lines[i] : lines[i];
                if (LcdTextEffects.activeEffect(effects, LcdTextEffects.Group.TRAVEL) == 0) {
                    int measured = LcdFontHelper.getWidth(font, line, screen.getFontStyle());
                    scale = Math.min(scale, (right - left) / (Math.max(1, measured) + 4));
                }
                pose.pushPose();
                pose.scale(scale, scale, 1);
                renderSingleLine(font, pose, buffers, line, (y + (rowHeight - font.lineHeight * scale) / 2) / scale,
                        left / scale, right / scale, localAlign < 0 ? alignment : localAlign, effects,
                        speed, pixelsPerSec / scale, time, color, shadow, eInk, light, screen.getFontStyle());
                pose.popPose();
            }
            y += rowHeight;
        }
    }

    private static void coloredQuad(VertexConsumer consumer, Matrix4f matrix, float left, float top,
                                  float right, float bottom, float depth, int color, int light) {
        int r = color >>> 16 & 255;
        int g = color >>> 8 & 255;
        int b = color & 255;
        int a = color >>> 24;
        consumer.vertex(matrix, left, bottom, depth).color(r, g, b, a).uv2(light).endVertex();
        consumer.vertex(matrix, right, bottom, depth).color(r, g, b, a).uv2(light).endVertex();
        consumer.vertex(matrix, right, top, depth).color(r, g, b, a).uv2(light).endVertex();
        consumer.vertex(matrix, left, top, depth).color(r, g, b, a).uv2(light).endVertex();
    }

    private void renderTextBlock(Font font, PoseStack poseStack, MultiBufferSource bufferSource,
                                 LcdScreenBlockEntity master, Level level,
                                 float minX, float maxX, float halfScreenHeight,
                                 String line1, String line2,
                                 int align, int mode1, int mode2, int speed, double pixelsPerSec, long timeMs,
                                 int color, boolean textShadow, boolean isEInk, int light) {
        boolean hasL1 = !line1.trim().isEmpty();
        boolean hasL2 = !line2.trim().isEmpty();

        float sizeMult = switch (master.getFontSize()) {
            case 0 -> 0.75f;
            case 2 -> 1.35f;
            case 3 -> 1.75f;
            default -> 1.0f;
        };

        poseStack.pushPose();
        poseStack.scale(sizeMult, sizeMult, 1.0f);
        float scaledMinX = minX / sizeMult;
        float scaledMaxX = maxX / sizeMult;
        float scaledHalfH = halfScreenHeight / sizeMult;
        double scaledPixelsPerSec = pixelsPerSec / sizeMult;
        int fontStyle = master.getFontStyle();

        if (hasL1 && !hasL2) {
            renderSingleLine(font, poseStack, bufferSource, line1, -font.lineHeight / 2.0f, scaledMinX, scaledMaxX,
                    align, mode1, speed, scaledPixelsPerSec, timeMs, color, textShadow, isEInk, light, fontStyle);
        } else if (!hasL1 && hasL2) {
            renderSingleLine(font, poseStack, bufferSource, line2, -font.lineHeight / 2.0f, scaledMinX, scaledMaxX,
                    align, mode2, speed, scaledPixelsPerSec, timeMs, color, textShadow, isEInk, light, fontStyle);
        } else if (hasL1 && hasL2) {
            float lineOffset = Math.max(font.lineHeight * 0.65f, scaledHalfH * 0.32f);
            renderSingleLine(font, poseStack, bufferSource, line1, -lineOffset - font.lineHeight / 2.0f, scaledMinX, scaledMaxX,
                    align, mode1, speed, scaledPixelsPerSec, timeMs, color, textShadow, isEInk, light, fontStyle);
            renderSingleLine(font, poseStack, bufferSource, line2, lineOffset - font.lineHeight / 2.0f, scaledMinX, scaledMaxX,
                    align, mode2, speed, scaledPixelsPerSec, timeMs, color, textShadow, isEInk, light, fontStyle);
        }
        poseStack.popPose();
    }

    private void renderCornerWidgets(Font font, PoseStack poseStack, MultiBufferSource bufferSource,
                                     LcdScreenBlockEntity entity, Level level,
                                     float minX, float maxX, float topY, float bottomY, int light, int color, int fontStyle, LcdLoopContent.Document document) {
        poseStack.pushPose();
        poseStack.translate(0.0, 0.0, 0.10f);
        float widgetScale = 0.60f;
        poseStack.scale(widgetScale, widgetScale, widgetScale);
        Matrix4f matrix = poseStack.last().pose();

        float scaledMinX = (minX + 3.0f) / widgetScale;
        float scaledMaxX = (maxX - 3.0f) / widgetScale;
        float scaledTopY = (topY + 3.0f) / widgetScale;
        float scaledBottomY = (bottomY - font.lineHeight - 2.0f) / widgetScale;

        int widgetColor = 0xDD000000 | (color & 0x00FFFFFF);

        for (int corner = 0; corner < 4; corner++) {
            String text = document == null ? entity.getResolvedWidgetText(corner, level)
                    : LcdTextFormatter.getWidgetText(document.corner(corner), level, entity.getBlockPos());
            if (text.isEmpty()) continue;
            float x = (corner & 1) == 0 ? scaledMinX : scaledMaxX - LcdFontHelper.getWidth(font, text, fontStyle);
            float y = corner < 2 ? scaledTopY : scaledBottomY;
            font.drawInBatch(LcdFontHelper.toFormatted(text, fontStyle), x, y, widgetColor, false, matrix,
                    bufferSource, false, 0, light);
        }

        poseStack.popPose();
    }

    public static int resolveTextThemeColor(int rawRgb, int theme) {
        int rgb = rawRgb & 0x00FFFFFF;
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        int maxC = Math.max(r, Math.max(g, b));

        if (theme == 12) {
            if (maxC < 45 || (r > 205 && g > 205 && b > 205)) {
                return 0x1E293B;
            }
            int lum = (r * 299 + g * 587 + b * 114) / 1000;
            if (lum > 150) {
                float factor = 122.0f / lum;
                r = Math.min(255, Math.round(r * factor));
                g = Math.min(255, Math.round(g * factor));
                b = Math.min(255, Math.round(b * factor));
                return (r << 16) | (g << 8) | b;
            }
            return rgb;
        }

        if (rgb == 0x111822 || rgb == 0x1E293B) {
            return 0x00FF66;
        }
        return rgb;
    }

    private void renderSingleLine(Font font, PoseStack poseStack, MultiBufferSource bufferSource,
                                  String lineText, float textY, float minX, float maxX,
                                  int align, int mode, int speed, double pixelsPerSec, long timeMs,
                                  int color, boolean glow, boolean isEInk, int light, int fontStyle) {
        if (lineText == null || lineText.trim().isEmpty()) return;

        int textWidth = LcdFontHelper.getWidth(font, lineText, fontStyle);
        float alignedBaseX = switch (align) {
            case 0 -> minX + 2.0f;
            case 2 -> maxX - textWidth - 2.0f;
            default -> -textWidth / 2.0f;
        };

        LcdTextAnimation.Line frame = LcdTextAnimation.sample(lineText, mode, alignedBaseX, minX, maxX,
                textWidth, pixelsPerSec, speed, timeMs, color, isEInk);
        if (frame == null) return;

        poseStack.pushPose();
        poseStack.translate(0.0, 0.0, 0.06f);
        Matrix4f matrix = poseStack.last().pose();
        if (LcdTextAnimation.usesGlyphs(mode)) {
            LcdTextAnimation.drawGlyphs(font, fontStyle, frame, mode, textY, minX, maxX, speed, timeMs, isEInk,
                    (text, x, y, tint) -> font.drawInBatch(LcdFontHelper.toFormatted(text, fontStyle), x, y,
                            0xFF000000 | tint, glow, matrix, bufferSource, false, 0, light));
        } else {
            drawClippedText(font, frame.text(), frame.x(), textY, minX, maxX, 0xFF000000 | frame.color(), glow,
                    matrix, bufferSource, light, fontStyle);
        }
        poseStack.popPose();
    }

    private void drawClippedText(Font font, String text, float startX, float textY, float minX, float maxX,
                                 int color, boolean glow, Matrix4f matrix, MultiBufferSource bufferSource, int light, int fontStyle) {
        int totalWidth = LcdFontHelper.getWidth(font, text, fontStyle);
        if (startX >= minX && (startX + totalWidth) <= maxX) {
            FormattedCharSequence seq = LcdFontHelper.toFormatted(text, fontStyle);
            font.drawInBatch(seq, startX, textY, color, glow, matrix, bufferSource, false, 0, light);
            return;
        }

        float[] position = {startX};
        LcdFontHelper.toFormatted(text, fontStyle).accept((index, style, codePoint) -> {
            FormattedCharSequence glyph = FormattedCharSequence.codepoint(codePoint, style);
            float x = position[0];
            int width = font.width(glyph);
            if (x >= minX && x + width <= maxX) {
                font.drawInBatch(glyph, x, textY, color, glow, matrix, bufferSource, false, 0, light);
            }
            position[0] += width;
            return position[0] <= maxX;
        });
    }

    private void renderScreenBackground(PoseStack poseStack, MultiBufferSource bufferSource,
                                        int theme, int customColor, boolean rainbow,
                                        float minX, float maxX, float topY, float bottomY, int light) {
        int r, g, b, a;
        int br, bg, bb, ba;
        switch (theme) {
            case 1 -> {
                r = 2; g = 38; b = 14; a = 220;
                br = 0; bg = 255; bb = 68; ba = 240;
            }
            case 2 -> {
                r = 46; g = 24; b = 3; a = 225;
                br = 255; bg = 170; bb = 0; ba = 240;
            }
            case 3 -> {
                r = 6; g = 28; b = 58; a = 225;
                br = 0; bg = 240; bb = 255; ba = 240;
            }
            case 4 -> {
                float pulse = 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 250.0);
                r = (int) (40 + pulse * 45);
                g = 4;
                b = 8;
                a = (int) (200 + pulse * 45);
                br = 255; bg = (int) (20 + pulse * 30); bb = 40; ba = 255;
            }
            case 5 -> {
                r = 28; g = 8; b = 38; a = 225;
                br = 255; bg = 20; bb = 160; ba = 245;
            }
            case 6 -> {
                r = 4; g = 18; b = 48; a = 230;
                br = 0; bg = 210; bb = 255; ba = 245;
            }
            case 7 -> {
                r = 30; g = 40; b = 14; a = 230;
                br = 140; bg = 165; bb = 35; ba = 240;
            }
            case 8 -> {
                r = 6; g = 26; b = 10; a = 230;
                br = 34; bg = 238; bb = 85; ba = 245;
            }
            case 9 -> {
                r = 4; g = 26; b = 42; a = 230;
                br = 130; bg = 235; bb = 255; ba = 250;
            }
            case 10 -> {
                float pulse = 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 280.0);
                r = (int) (35 + pulse * 25);
                g = (int) (10 + pulse * 12);
                b = 4;
                a = 235;
                br = 255; bg = (int) (70 + pulse * 50); bb = 0; ba = 255;
            }
            case 11 -> {
                r = 24; g = 6; b = 30; a = 235;
                br = 255; bg = 0; bb = 110; ba = 255;
            }
            case 12 -> {
                r = 232; g = 235; b = 230; a = 245;
                br = 50; bg = 56; bb = 64; ba = 230;
            }
            case 13 -> {
                r = 10; g = 20; b = 14; a = 235;
                br = 255; bg = 215; bb = 0; ba = 255;
            }
            case 14 -> {
                r = 28; g = 18; b = 10; a = 235;
                br = 205; bg = 135; bb = 45; ba = 250;
            }
            default -> {
                r = 8; g = 11; b = 16; a = 190;
                br = 35; bg = 55; bb = 75; ba = 180;
            }
        }

        VertexConsumer consumer = bufferSource.getBuffer(LcdRenderTypes.CANVAS);
        Matrix4f mat = poseStack.last().pose();

        float bgZ = 0.0f;
        float borderZ = 0.02f;
        consumer.vertex(mat, minX, bottomY, bgZ).color(r, g, b, a).uv2(light).endVertex();
        consumer.vertex(mat, maxX, bottomY, bgZ).color(r, g, b, a).uv2(light).endVertex();
        consumer.vertex(mat, maxX, topY, bgZ).color(r, g, b, a).uv2(light).endVertex();
        consumer.vertex(mat, minX, topY, bgZ).color(r, g, b, a).uv2(light).endVertex();

        float bw = 0.65f;
        consumer.vertex(mat, minX, topY + bw, borderZ).color(br, bg, bb, ba).uv2(light).endVertex();
        consumer.vertex(mat, maxX, topY + bw, borderZ).color(br, bg, bb, ba).uv2(light).endVertex();
        consumer.vertex(mat, maxX, topY, borderZ).color(br, bg, bb, ba).uv2(light).endVertex();
        consumer.vertex(mat, minX, topY, borderZ).color(br, bg, bb, ba).uv2(light).endVertex();

        consumer.vertex(mat, minX, bottomY, borderZ).color(br, bg, bb, ba).uv2(light).endVertex();
        consumer.vertex(mat, maxX, bottomY, borderZ).color(br, bg, bb, ba).uv2(light).endVertex();
        consumer.vertex(mat, maxX, bottomY - bw, borderZ).color(br, bg, bb, ba).uv2(light).endVertex();
        consumer.vertex(mat, minX, bottomY - bw, borderZ).color(br, bg, bb, ba).uv2(light).endVertex();

        consumer.vertex(mat, minX, bottomY, borderZ).color(br, bg, bb, ba).uv2(light).endVertex();
        consumer.vertex(mat, minX + bw, bottomY, borderZ).color(br, bg, bb, ba).uv2(light).endVertex();
        consumer.vertex(mat, minX + bw, topY, borderZ).color(br, bg, bb, ba).uv2(light).endVertex();
        consumer.vertex(mat, minX, topY, borderZ).color(br, bg, bb, ba).uv2(light).endVertex();

        consumer.vertex(mat, maxX - bw, bottomY, borderZ).color(br, bg, bb, ba).uv2(light).endVertex();
        consumer.vertex(mat, maxX, bottomY, borderZ).color(br, bg, bb, ba).uv2(light).endVertex();
        consumer.vertex(mat, maxX, topY, borderZ).color(br, bg, bb, ba).uv2(light).endVertex();
        consumer.vertex(mat, maxX - bw, topY, borderZ).color(br, bg, bb, ba).uv2(light).endVertex();
    }
}
