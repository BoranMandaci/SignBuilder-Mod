package com.boran.signbuilder.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class StorefrontSignEntity extends BlockEntity {
    private StorefrontDesign front = StorefrontDesign.DEFAULT;
    private StorefrontDesign rear = StorefrontDesign.DEFAULT;
    private boolean independent;

    public StorefrontSignEntity(BlockPos pos, BlockState state) { super(ModBlockEntities.STOREFRONT_SIGN.get(), pos, state); }

    public boolean independent() { return independent; }
    public StorefrontDesign design(boolean rear) { return rear && independent ? this.rear : front; }

    public void edit(StorefrontDesign front, StorefrontDesign rear, boolean independent) {
        this.front = front;
        this.rear = rear;
        this.independent = independent;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.put("Front", front.save());
        if (independent) tag.put("Rear", rear.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        front = StorefrontDesign.load(tag.getCompound("Front"));
        independent = tag.contains("Rear");
        rear = independent ? StorefrontDesign.load(tag.getCompound("Rear")) : front;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider lookup) { return saveWithoutMetadata(lookup); }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
