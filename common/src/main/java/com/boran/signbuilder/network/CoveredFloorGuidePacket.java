package com.boran.signbuilder.network;

import dev.architectury.networking.NetworkManager;
import dev.architectury.utils.Env;
import dev.architectury.utils.EnvExecutor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CoveredFloorGuidePacket(ResourceLocation dimension, BlockPos pos, CompoundTag guide, boolean restored) implements CustomPacketPayload {
    public static final Type<CoveredFloorGuidePacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("signbuilder", "covered_floor_guide"));
    public static final StreamCodec<FriendlyByteBuf, CoveredFloorGuidePacket> CODEC =
            StreamCodec.ofMember(CoveredFloorGuidePacket::write, CoveredFloorGuidePacket::read);

    private void write(FriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeBlockPos(pos);
        buf.writeNbt(guide);
        buf.writeBoolean(restored);
    }

    private static CoveredFloorGuidePacket read(FriendlyByteBuf buf) {
        return new CoveredFloorGuidePacket(buf.readResourceLocation(), buf.readBlockPos(), buf.readNbt(), buf.readBoolean());
    }

    @Override public Type<CoveredFloorGuidePacket> type() { return TYPE; }

    public void handle(NetworkManager.PacketContext context) {
        EnvExecutor.runInEnv(Env.CLIENT, () -> () ->
                com.boran.signbuilder.client.render.CoveredFloorGuideRenderer.update(dimension, pos, guide, restored));
    }
}
