package com.boran.signbuilder.network;

import com.boran.signbuilder.block.SignStructure;
import com.boran.signbuilder.block.entity.SignpostArmEntity;
import dev.architectury.networking.NetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public record SignpostEditPacket(BlockPos pos, String text, int mark, int textColor, int boardColor, boolean markAtTip, int arrow, int structure) implements SignPacket {
    public static final ResourceLocation ID = new ResourceLocation("signbuilder", "edit_signpost");
    
    public static SignpostEditPacket read(FriendlyByteBuf buf) {
        return new SignpostEditPacket(buf.readBlockPos(), buf.readUtf(SignpostArmEntity.TEXT_LIMIT),
                buf.readUnsignedByte(), buf.readInt(), buf.readInt(), buf.readBoolean(), buf.readUnsignedByte(), buf.readUnsignedByte());
    }

    public void write(FriendlyByteBuf buf) {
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
    public ResourceLocation id() { return ID; }

    public void handle(NetworkManager.PacketContext context) {
        if (!(context.getPlayer() instanceof ServerPlayer player) || !player.mayBuild() ||
                pos.distToCenterSqr(player.getEyePosition()) > 64.0 || !player.level().hasChunkAt(pos) ||
                !player.level().mayInteract(player, pos)) return;
        if (player.level().getBlockEntity(pos) instanceof SignpostArmEntity arm) {
            SignStructure requested = SignStructure.fromId(structure);
            SignStructure previous = arm.structure();
            if (requested != previous && !requested.payForChange(player, 1)) requested = previous;
            arm.edit(text, SignpostArmEntity.Mark.fromId(mark), SignpostArmEntity.Arrow.fromId(arrow), textColor, boardColor, markAtTip, requested);
        }
    }
}
