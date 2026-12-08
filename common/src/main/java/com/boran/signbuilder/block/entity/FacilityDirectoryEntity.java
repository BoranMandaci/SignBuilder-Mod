package com.boran.signbuilder.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class FacilityDirectoryEntity extends BlockEntity {
    private FacilityDirectoryDesign design = FacilityDirectoryDesign.EMPTY;

    public FacilityDirectoryEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FACILITY_DIRECTORY.get(), pos, state);
    }

    public FacilityDirectoryDesign design() { return design; }

    public void edit(FacilityDirectoryDesign design) {
        this.design = design;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.put("Directory", design.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        design = FacilityDirectoryDesign.load(tag.getCompound("Directory"));
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) { return saveWithoutMetadata(lookup); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
