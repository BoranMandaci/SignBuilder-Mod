package com.boran.signbuilder.block.entity;

import com.boran.signbuilder.block.SignStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.*;

import java.util.UUID;

public final class ArchPanelEntity extends BlockEntity {
    private ItemStack glyph = ItemStack.EMPTY;
    private ItemStack rearGlyph = ItemStack.EMPTY;
    private float center;
    private float slope;
    private float curvature = Float.NaN;
    private int archSpan;
    private UUID placement;
    private SignStructure structure = SignStructure.WOOD;
    private boolean paidCoating;
    private VoxelShape shape;

    public ArchPanelEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ARCH_PANEL.get(), pos, state);
    }

    public ItemStack glyph() { return glyph; }

    public ItemStack glyph(boolean rear) { return rear ? rearGlyph : glyph; }
    public boolean hasGlyphs() { return !glyph.isEmpty() || !rearGlyph.isEmpty(); }

    public void setGlyph(boolean rear, ItemStack stack) {
        if (rear) rearGlyph = stack;
        else glyph = stack;
        refresh();
    }
    public float center() { return center; }
    public float slope() { return slope; }
    public float curvature() { return curvature; }
    public int archSpan() { return archSpan; }
    public UUID placement() { return placement; }
    public SignStructure structure() { return structure; }

    public ItemStack recoverCoating() {
        return paidCoating ? new ItemStack(structure.archCoating()) : ItemStack.EMPTY;
    }

    public void setPanel(ItemStack glyph, float center, float slope, float curvature, int archSpan, UUID placement, SignStructure structure, boolean paidCoating) {
        this.structure = structure;
        this.paidCoating = paidCoating;
        this.glyph = glyph;
        this.center = center;
        this.slope = slope;
        this.curvature = curvature;
        this.archSpan = archSpan;
        this.placement = placement;
        refresh();
    }

    public void refresh() {
        shape = null;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public VoxelShape shape() {
        if (shape == null) {
            Direction right = getBlockState().getValue(HorizontalDirectionalBlock.FACING);
            shape = Shapes.empty();
            for (int i = 0; i < 8; i++) {
                double a = i / 8.0;
                double b = (i + 1) / 8.0;
                double y = 0.5 + center + ((a + b) * 0.5 - 0.5) * slope;
                if (right == Direction.WEST || right == Direction.NORTH) {
                    double start = 1 - b;
                    b = 1 - a;
                    a = start;
                }
                boolean frontPositive = right == Direction.EAST || right == Direction.NORTH;
                double frontMin = glyph(frontPositive).isEmpty() ? 0.37 : 0.18;
                double frontMax = glyph(!frontPositive).isEmpty() ? 0.63 : 0.82;
                shape = Shapes.or(shape, right.getAxis() == Direction.Axis.X
                        ? Shapes.box(a, y - 0.44, frontMin, b, y + 0.44, frontMax)
                        : Shapes.box(frontMin, y - 0.44, a, frontMax, y + 0.44, b));
            }
        }
        return shape;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.put("Glyph", glyph.saveOptional(lookup));
        tag.put("RearGlyph", rearGlyph.saveOptional(lookup));
        tag.putFloat("Center", center);
        tag.putFloat("Slope", slope);
        if (Float.isFinite(curvature)) tag.putFloat("Curvature", curvature);
        tag.putInt("ArchSpan", archSpan);
        tag.putInt("Structure", structure.ordinal());
        tag.putBoolean("PaidCoating", paidCoating);
        if (placement != null) tag.putUUID("Placement", placement);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        glyph = ItemStack.parseOptional(lookup, tag.getCompound("Glyph"));
        rearGlyph = ItemStack.parseOptional(lookup, tag.getCompound("RearGlyph"));
        center = tag.getFloat("Center");
        slope = tag.getFloat("Slope");
        curvature = tag.contains("Curvature") ? tag.getFloat("Curvature") : Float.NaN;
        archSpan = tag.contains("ArchSpan") ? tag.getInt("ArchSpan")
                : com.boran.signbuilder.item.ArchTextLayout.legacySpan(slope, curvature);
        structure = SignStructure.fromId(tag.getInt("Structure"));
        paidCoating = tag.getBoolean("PaidCoating");
        placement = tag.hasUUID("Placement") ? tag.getUUID("Placement") : null;
        shape = null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
        return saveWithoutMetadata(lookup);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
