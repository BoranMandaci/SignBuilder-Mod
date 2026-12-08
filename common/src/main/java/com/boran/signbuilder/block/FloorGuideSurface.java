package com.boran.signbuilder.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.StairsShape;

/** Heights are measured in half blocks from the bottom of the guide's cell. */
public record FloorGuideSurface(int lowEdge, Direction uphill) {
    public static final FloorGuideSurface FLAT = new FloorGuideSurface(0, null);
    private static final FloorGuideSurface SLAB = new FloorGuideSurface(1, null);

    public static FloorGuideSurface fromSupport(BlockState state) {
        if (state.getBlock() instanceof SlabBlock && state.getValue(SlabBlock.TYPE) == SlabType.BOTTOM) return SLAB;
        if (state.getBlock() instanceof StairBlock && state.getValue(StairBlock.HALF) == Half.BOTTOM
                && state.getValue(StairBlock.SHAPE) == StairsShape.STRAIGHT) {
            return new FloorGuideSurface(1, state.getValue(StairBlock.FACING));
        }
        return FLAT;
    }

    public boolean allows(Direction side) {
        return uphill == null || side.getAxis() == uphill.getAxis();
    }

    public int edge(Direction side) {
        return lowEdge + (uphill != null && side == uphill ? 1 : 0);
    }
}
