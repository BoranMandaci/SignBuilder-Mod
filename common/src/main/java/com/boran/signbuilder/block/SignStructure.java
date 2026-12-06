package com.boran.signbuilder.block;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public enum SignStructure implements StringRepresentable {
    WOOD("wood"), METAL("metal"), STONE("stone"), COPPER("copper");

    private final String id;

    SignStructure(String id) {
        this.id = id;
    }

    @Override
    public String getSerializedName() { return id; }

    public String labelKey() { return "gui.signbuilder.structure." + id; }

    public static SignStructure fromId(int id) {
        return id >= 0 && id < values().length ? values()[id] : WOOD;
    }

    public Item archCoating() {
        return switch (this) {
            case WOOD -> Items.SPRUCE_PLANKS;
            case METAL -> Items.IRON_INGOT;
            case STONE -> Items.STONE_BRICKS;
            case COPPER -> Items.COPPER_INGOT;
        };
    }

    public SignStructure next() { return fromId((ordinal() + 1) % values().length); }
}
