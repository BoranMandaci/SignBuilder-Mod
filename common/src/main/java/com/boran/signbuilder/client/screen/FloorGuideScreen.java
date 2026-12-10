package com.boran.signbuilder.client.screen;

import com.boran.signbuilder.block.entity.FloorGuideEntity;
import com.boran.signbuilder.block.entity.FloorGuideEntity.Lane;
import com.boran.signbuilder.block.entity.SignpostArmEntity.Mark;
import com.boran.signbuilder.client.SignpostSymbols;
import com.boran.signbuilder.client.render.FloorGuideRenderer;
import com.mojang.math.Vector3f;
import com.boran.signbuilder.network.SignDisplayPackets;
import dev.architectury.networking.NetworkManager;
import net.minecraft.client.Minecraft;
import com.boran.signbuilder.client.gui.GuiGraphics;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

public final class FloorGuideScreen extends SignDisplayEditor {
    private static final String KEY = "gui.signbuilder.floor_guide.";
    private static final String[] SYMBOLS = {"↑", "→", "↓", "←"};
    private final FloorGuideEntity guide;
    private final Direction view;
    private String text;
    private int lineColor;
    private int textColor;
    private Direction facing;
    private Mark mark;
    private int arrows;
    private int exits;
    private final Lane[] drafts = new Lane[FloorGuideEntity.MAX_LANES];
    private int count;
    private int selected;
    private int recolorMask;
    private FloorGuideRenderer previewRenderer;

    public FloorGuideScreen(FloorGuideEntity guide) {
        super(Component.translatable("block.signbuilder.floor_guide"), 330);
        this.guide = guide;
        view = Direction.fromYRot(Minecraft.getInstance().gameRenderer.getMainCamera().getYRot());
        for (int i = 0; i < drafts.length; i++) drafts[i] = guide.lane(i);
        count = guide.laneCount();
        select(0);
    }

    private void select(int lane) {
        selected = lane;
        Lane draft = drafts[lane];
        text = draft.text();
        lineColor = draft.lineColor();
        textColor = draft.textColor();
        facing = draft.direction();
        mark = draft.mark();
        arrows = draft.arrows();
        exits = draft.exits();
    }

    private void stash() {
        drafts[selected] = new Lane(text, lineColor, textColor, facing, mark, arrows, exits);
    }

    @Override
    protected void controls() {
        for (int i = 1; i <= FloorGuideEntity.MAX_LANES; i++) {
            int amount = i;
            Component number = Component.literal(Integer.toString(i));
            choice(12 + (i - 1) * 57, 46, 54, number, Component.translatable(KEY + "lane_count"), () -> count == amount, () -> {
                stash();
                count = amount;
                select(Math.min(selected, count - 1));
                rebuild();
            });
            if (i <= count) {
                choice(194 + (i - 1) * 57, 46, 54, number, Component.translatable(KEY + "select_lane", i),
                        () -> selected == amount - 1, () -> {
                    stash();
                    select(amount - 1);
                    rebuild();
                });
            }
        }
        input(12, 94, 170, KEY + "text", text, FloorGuideEntity.TEXT_LIMIT, value -> text = value);
        colors(194, 94, () -> lineColor, color -> lineColor = color);
        colors(194, 127, () -> textColor, color -> textColor = color);
        Direction side = view;
        for (int i = 0; i < SYMBOLS.length; i++, side = side.getClockWise()) {
            Component arrow = Component.literal(SYMBOLS[i]);
            Component name = Component.translatable(KEY + side.getName());
            int bit = FloorGuideEntity.bit(side);
            choice(194 + 43 * i, 229, 41, arrow, name, () -> (arrows & bit) != 0, () -> arrows ^= bit);
            choice(194 + 43 * i, 260, 41, arrow, name, () -> (exits & bit) != 0, () -> exits ^= bit);
        }
        int index = 0;
        for (Mark option : Mark.values()) {
            if (!option.isSymbol()) continue;
            Component name = symbolName(option);
            choice(194 + index % 9 * 19, 152 + index / 9 * 20, 18, SignpostSymbols.icon(option), name,
                    () -> mark == option, () -> mark = option);
            index++;
        }

        var all = Component.translatable(KEY + "whole_line");
        var single = Component.translatable(KEY + "this_piece");
        choice(12, 282, 170, all, all, () -> (recolorMask & (1 << selected)) != 0, () -> recolorMask |= 1 << selected);
        choice(194, 282, 170, single, single, () -> (recolorMask & (1 << selected)) == 0, () -> recolorMask &= ~(1 << selected));
        button(12, 306, 170, "gui.cancel", false, this::onClose);
        button(194, 306, 170, "gui.signbuilder.blueprint.save", true, () -> {
            stash();
            com.boran.signbuilder.network.ModMessages.sendToServer(new SignDisplayPackets.Guide(guide.getBlockPos(), List.of(drafts.clone()), count, recolorMask));
            onClose();
        });
    }

    private static Component symbolName(Mark symbol) {
        return Component.translatable("gui.signbuilder.signpost.mark." + symbol.name().toLowerCase(Locale.ROOT));
    }

    @Override
    protected void drawContent(GuiGraphics g) {
        label(g, KEY + "lane_count", 12, 33, 170);
        label(g, KEY + "edit_lane", 194, 33, 170);
        label(g, KEY + "text", 12, 80, 170);
        label(g, KEY + "line_color", 194, 80, 170);
        label(g, KEY + "text_color", 194, 113, 170);
        SignBuilderUi.drawNativeText(g, font, Component.translatable("gui.signbuilder.signpost.mark", symbolName(mark)),
                194, 142, 170, SignBuilderUi.TEXT);
        label(g, KEY + "arrows", 194, 216, 170);
        label(g, KEY + (exits == 0 ? "exits_auto" : "exits"), 194, 249, 170);
        SignBuilderUi.drawInset(g, 12, 118, 170, 157, false);
        Component viewLabel = Component.translatable(KEY + "view_from",
                Component.translatable(KEY + view.getOpposite().getName()));
        SignBuilderUi.drawNativeText(g, font, viewLabel, 18, 123, 158, SignBuilderUi.MUTED);
        if (previewRenderer == null) previewRenderer = new FloorGuideRenderer(font);
        stash();
        g.flush();
        g.pose().pushPose();
        try {
            g.pose().translate(97, 202, 64);
            g.pose().mulPose(Vector3f.ZP.rotationDegrees(180 - view.toYRot()));
            g.pose().translate(-64, -64, 0);
            g.pose().scale(128, 128, -128);
            g.pose().mulPose(Vector3f.XN.rotationDegrees(90));
            previewRenderer.renderPreview(guide, drafts, count, g.pose(), g.bufferSource());
            g.flush();
        } finally {
            g.pose().popPose();
        }
    }
}
