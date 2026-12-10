package com.boran.signbuilder.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Vector4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.ArrayDeque;
import java.util.function.BiConsumer;

public class GuiGraphics extends GuiComponent {
    private final PoseStack poseStack;
    private final ArrayDeque<Clip> scissors = new ArrayDeque<>();
    private static Runnable deferredTooltip = null;
    private boolean managed;

    private record Clip(int left, int top, int right, int bottom) {
        Clip intersect(Clip other) {
            return new Clip(Math.max(left, other.left), Math.max(top, other.top),
                    Math.min(right, other.right), Math.min(bottom, other.bottom));
        }
    }

    private static final class Layers extends RenderStateShard {
        private static final RenderType COLOR = RenderType.create("signbuilder_gui_color",
                DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 4096, false, false,
                RenderType.CompositeState.builder().setShaderState(POSITION_COLOR_SHADER)
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setDepthTestState(NO_DEPTH_TEST)
                        .setWriteMaskState(COLOR_WRITE).setCullState(NO_CULL).createCompositeState(false));

        private Layers(String name, Runnable setup, Runnable clear) { super(name, setup, clear); }
    }

    public GuiGraphics(PoseStack poseStack) {
        this.poseStack = poseStack;
    }

    public PoseStack pose() {
        return poseStack;
    }

    public void fill(int minX, int minY, int maxX, int maxY, int color) {
        if (managed) {
            var out = bufferSource().getBuffer(colorLayer());
            var matrix = poseStack.last().pose();
            out.vertex(matrix, minX, maxY, 0).color(color).endVertex();
            out.vertex(matrix, maxX, maxY, 0).color(color).endVertex();
            out.vertex(matrix, maxX, minY, 0).color(color).endVertex();
            out.vertex(matrix, minX, minY, 0).color(color).endVertex();
            return;
        }
        GuiComponent.fill(poseStack, minX, minY, maxX, maxY, color);
    }

    public static RenderType colorLayer() { return Layers.COLOR; }

    public MultiBufferSource.BufferSource bufferSource() {
        return Minecraft.getInstance().renderBuffers().bufferSource();
    }

    public void flush() { bufferSource().endBatch(); }

    public void drawManaged(Runnable draw) {
        boolean previous = managed;
        managed = true;
        try {
            draw.run();
        } finally {
            flush();
            managed = previous;
        }
    }

    public void pushScissor(int left, int top, int right, int bottom) {
        flush();
        Clip clip = new Clip(left, top, right, bottom);
        if (!scissors.isEmpty()) clip = clip.intersect(scissors.peek());
        scissors.push(clip);
        applyScissor(clip);
    }

    private static void applyScissor(Clip clip) {
        var window = Minecraft.getInstance().getWindow();
        double scale = window.getGuiScale();
        RenderSystem.enableScissor((int) (clip.left * scale), window.getHeight() - (int) (clip.bottom * scale),
                Math.max(0, (int) ((clip.right - clip.left) * scale)),
                Math.max(0, (int) ((clip.bottom - clip.top) * scale)));
    }

    public void popScissor() {
        flush();
        scissors.pop();
        if (scissors.isEmpty()) RenderSystem.disableScissor();
        else applyScissor(scissors.peek());
    }

    public void drawWordWrap(Font font, Component text, int x, int y, int width, int color) {
        for (var line : font.split(text, width)) {
            drawString(font, line, x, y, color, false);
            y += font.lineHeight;
        }
    }

    public void fill(int minX, int minY, int maxX, int maxY, int z, int color) {
        poseStack.pushPose();
        poseStack.translate(0, 0, z);
        GuiComponent.fill(poseStack, minX, minY, maxX, maxY, color);
        poseStack.popPose();
    }

    public void fillGradient(int minX, int minY, int maxX, int maxY, int colorFrom, int colorTo) {
        super.fillGradient(poseStack, minX, minY, maxX, maxY, colorFrom, colorTo);
    }

    public void renderOutline(int x, int y, int width, int height, int color) {
        fill(x, y, x + width, y + 1, color);
        fill(x, y + height - 1, x + width, y + height, color);
        fill(x, y + 1, x + 1, y + height - 1, color);
        fill(x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    public int drawString(Font font, String text, int x, int y, int color, boolean dropShadow) {
        if (text == null) return 0;
        if (managed) flush();
        return dropShadow ? font.drawShadow(poseStack, text, (float) x, (float) y, color) : font.draw(poseStack, text, (float) x, (float) y, color);
    }

    public int drawString(Font font, String text, int x, int y, int color) {
        return drawString(font, text, x, y, color, true);
    }

    public int drawString(Font font, Component text, int x, int y, int color, boolean dropShadow) {
        if (text == null) return 0;
        if (managed) flush();
        return dropShadow ? font.drawShadow(poseStack, text, (float) x, (float) y, color) : font.draw(poseStack, text, (float) x, (float) y, color);
    }

    public int drawString(Font font, Component text, int x, int y, int color) {
        return drawString(font, text, x, y, color, true);
    }

    public int drawString(Font font, FormattedCharSequence text, int x, int y, int color, boolean dropShadow) {
        if (text == null) return 0;
        if (managed) flush();
        return dropShadow ? font.drawShadow(poseStack, text, (float) x, (float) y, color) : font.draw(poseStack, text, (float) x, (float) y, color);
    }

    public int drawString(Font font, FormattedCharSequence text, int x, int y, int color) {
        return drawString(font, text, x, y, color, true);
    }

    public void drawCenteredString(Font font, String text, int x, int y, int color) {
        GuiComponent.drawCenteredString(poseStack, font, text, x, y, color);
    }

    public void drawCenteredString(Font font, Component text, int x, int y, int color) {
        GuiComponent.drawCenteredString(poseStack, font, text, x, y, color);
    }

    public void drawCenteredString(Font font, FormattedCharSequence text, int x, int y, int color) {
        GuiComponent.drawCenteredString(poseStack, font, text, x, y, color);
    }

    public void blit(ResourceLocation atlasLocation, int x, int y, int uOffset, int vOffset, int uWidth, int vHeight) {
        RenderSystem.setShaderTexture(0, atlasLocation);
        GuiComponent.blit(poseStack, x, y, 0, (float) uOffset, (float) vOffset, uWidth, vHeight, 256, 256);
    }

    public void blit(ResourceLocation atlasLocation, int x, int y, float uOffset, float vOffset, int width, int height, int textureWidth, int textureHeight) {
        RenderSystem.setShaderTexture(0, atlasLocation);
        GuiComponent.blit(poseStack, x, y, 0, uOffset, vOffset, width, height, textureWidth, textureHeight);
    }

    public void blit(ResourceLocation texture, int x, int y, int width, int height, float u, float v,
                     int sourceWidth, int sourceHeight, int textureWidth, int textureHeight) {
        RenderSystem.setShaderTexture(0, texture);
        GuiComponent.blit(poseStack, x, y, width, height, u, v, sourceWidth, sourceHeight, textureWidth, textureHeight);
    }

    public void setColor(float red, float green, float blue, float alpha) {
        RenderSystem.setShaderColor(red, green, blue, alpha);
    }

    public void renderItem(ItemStack stack, int x, int y) {
        PoseStack mv = RenderSystem.getModelViewStack();
        mv.pushPose();
        mv.last().pose().multiply(this.poseStack.last().pose());
        RenderSystem.applyModelViewMatrix();
        Minecraft.getInstance().getItemRenderer().renderAndDecorateFakeItem(stack, x, y);
        mv.popPose();
        RenderSystem.applyModelViewMatrix();
    }

    public void renderFakeItem(ItemStack stack, int x, int y) {
        renderItem(stack, x, y);
    }



    private void deferTooltip(int mouseX, int mouseY, BiConsumer<Integer, Integer> draw) {
        var screenPoint = new Vector4f(mouseX, mouseY, 0, 1);
        screenPoint.transform(poseStack.last().pose());
        int x = Math.round(screenPoint.x());
        int y = Math.round(screenPoint.y());
        deferredTooltip = () -> draw.accept(x, y);
    }

    public void renderTooltip(Font font, ItemStack stack, int mouseX, int mouseY) {
        deferTooltip(mouseX, mouseY, (x, y) -> {
            Screen screen = Minecraft.getInstance().screen;
            if (screen != null) {
                screen.renderTooltip(new PoseStack(), screen.getTooltipFromItem(stack), stack.getTooltipImage(), x, y);
            }
        });
    }

    public void renderTooltip(Font font, Component text, int mouseX, int mouseY) {
        deferTooltip(mouseX, mouseY, (x, y) -> {
            Screen screen = Minecraft.getInstance().screen;
            if (screen != null) {
                screen.renderTooltip(new PoseStack(), text, x, y);
            }
        });
    }

    public void renderComponentTooltip(Font font, List<Component> text, int mouseX, int mouseY) {
        deferTooltip(mouseX, mouseY, (x, y) -> {
            Screen screen = Minecraft.getInstance().screen;
            if (screen != null) {
                screen.renderComponentTooltip(new PoseStack(), text, x, y);
            }
        });
    }

    public void renderTooltip(Font font, List<? extends FormattedCharSequence> text, int mouseX, int mouseY) {
        deferTooltip(mouseX, mouseY, (x, y) -> {
            Screen screen = Minecraft.getInstance().screen;
            if (screen != null) {
                screen.renderTooltip(new PoseStack(), text, x, y);
            }
        });
    }

    public static void clearTooltip() {
        deferredTooltip = null;
    }

    public static void flushTooltip() {
        if (deferredTooltip != null) {
            Runnable action = deferredTooltip;
            deferredTooltip = null;
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            action.run();
        }
    }
}
