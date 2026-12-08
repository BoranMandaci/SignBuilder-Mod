package com.boran.signbuilder.client;

import com.boran.signbuilder.block.entity.SignpostArmEntity.Arrow;
import com.boran.signbuilder.block.entity.SignpostArmEntity.Mark;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

public final class SignpostSymbols {
    private static final ResourceLocation FONT = ResourceLocation.fromNamespaceAndPath("signbuilder", "signpost_symbols");

    private SignpostSymbols() {}

    public static MutableComponent icon(Mark mark) {
        return Component.literal(String.valueOf((char) (0xE000 + mark.ordinal()))).withStyle(style -> style.withFont(FONT));
    }

    public static MutableComponent downArrow() {
        return Component.literal("\uE020").withStyle(style -> style.withFont(FONT));
    }

    public static MutableComponent icon(Arrow arrow, boolean reverse) {
        return icon(switch (arrow) {
            case NONE -> Mark.NONE;
            case LEFT -> reverse ? Mark.RIGHT : Mark.LEFT;
            case RIGHT -> reverse ? Mark.LEFT : Mark.RIGHT;
            case STRAIGHT -> Mark.STRAIGHT;
        });
    }

    public static Component label(String text, Mark mark, Arrow arrow, boolean atTip, boolean reverse) {
        boolean right = atTip != reverse;
        boolean arrowRight = mark == Mark.NONE ? right : !reverse;
        MutableComponent label = Component.empty();
        if (arrow != Arrow.NONE && !arrowRight) append(label, icon(arrow, reverse));
        if (mark != Mark.NONE && !right) append(label, icon(mark));
        if (!text.isBlank()) append(label, Component.literal(text));
        if (mark != Mark.NONE && right) append(label, icon(mark));
        if (arrow != Arrow.NONE && arrowRight) append(label, icon(arrow, reverse));
        return label;
    }

    private static void append(MutableComponent label, Component part) {
        if (!label.getSiblings().isEmpty()) label.append(" ");
        label.append(part);
    }
}
