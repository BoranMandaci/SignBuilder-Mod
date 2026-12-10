package com.boran.signbuilder.network;

import dev.architectury.networking.NetworkManager;
import dev.architectury.utils.Env;
import dev.architectury.utils.EnvExecutor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record CoveredFloorGuidePacket(ResourceLocation dimension, BlockPos pos, CompoundTag guide, boolean restored) implements SignPacket {
    public static final ResourceLocation ID = new ResourceLocation("signbuilder", "covered_floor_guide");
    
    public void write(FriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeBlockPos(pos);
        buf.writeNbt(guide);
        buf.writeBoolean(restored);
    }

    public static CoveredFloorGuidePacket read(FriendlyByteBuf buf) {
        return new CoveredFloorGuidePacket(buf.readResourceLocation(), buf.readBlockPos(), buf.readNbt(), buf.readBoolean());
    }

    @Override public ResourceLocation id() { return ID; }

    public void handle(NetworkManager.PacketContext context) {
        EnvExecutor.runInEnv(Env.CLIENT, () -> () ->
                com.boran.signbuilder.client.render.CoveredFloorGuideRenderer.update(dimension, pos, guide, restored));
    }
}
