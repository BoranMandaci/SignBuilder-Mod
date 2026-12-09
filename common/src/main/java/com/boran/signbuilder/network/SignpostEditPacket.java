package com.boran.signbuilder.network;

import com.boran.signbuilder.block.SignStructure;
import com.boran.signbuilder.block.entity.SignpostArmEntity;
import dev.architectury.networking.NetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public record SignpostEditPacket(BlockPos pos, String text, int mark, int textColor, int boardColor, boolean markAtTip, int arrow, int structure) implements CustomPacketPayload {
    public static final Type<SignpostEditPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("signbuilder", "edit_signpost"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SignpostEditPacket> STREAM_CODEC =
            StreamCodec.ofMember(SignpostEditPacket::write, SignpostEditPacket::read);

    private static SignpostEditPacket read(RegistryFriendlyByteBuf buf) {
        return new SignpostEditPacket(buf.readBlockPos(), buf.readUtf(SignpostArmEntity.TEXT_LIMIT),
                buf.readUnsignedByte(), buf.readInt(), buf.readInt(), buf.readBoolean(), buf.readUnsignedByte(), buf.readUnsignedByte());
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeUtf(text, SignpostArmEntity.TEXT_LIMIT);
        buf.writeByte(mark);
        buf.writeInt(textColor);
        buf.writeInt(boardColor);
        buf.writeBoolean(markAtTip);
        buf.writeByte(arrow);
        buf.writeByte(structure);
    }

    @Override
    public Type<SignpostEditPacket> type() { return TYPE; }

    public void handle(NetworkManager.PacketContext context) {
        if (!(context.getPlayer() instanceof ServerPlayer player) || !player.mayBuild() ||
                !player.canInteractWithBlock(pos, 1.0) || !player.level().hasChunkAt(pos) ||
                !player.level().mayInteract(player, pos)) return;
        if (player.level().getBlockEntity(pos) instanceof SignpostArmEntity arm) {
            SignStructure requested = SignStructure.fromId(structure);
            SignStructure previous = arm.structure();
            if (requested != previous && !requested.payForChange(player, 1)) requested = previous;
            arm.edit(text, SignpostArmEntity.Mark.fromId(mark), SignpostArmEntity.Arrow.fromId(arrow), textColor, boardColor, markAtTip, requested);
        }
    }
}
