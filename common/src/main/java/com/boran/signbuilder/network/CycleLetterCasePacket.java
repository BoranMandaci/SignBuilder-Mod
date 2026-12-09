package com.boran.signbuilder.network;

import com.boran.signbuilder.item.LetterCaseItem;
import dev.architectury.networking.NetworkManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public record CycleLetterCasePacket(int containerId, int slotId, boolean forward) implements CustomPacketPayload {
    public static final Type<CycleLetterCasePacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("signbuilder", "cycle_letter_case"));
    public static final StreamCodec<FriendlyByteBuf, CycleLetterCasePacket> CODEC = StreamCodec.ofMember(
            (packet, buf) -> {
                buf.writeVarInt(packet.containerId);
                buf.writeVarInt(packet.slotId);
                buf.writeBoolean(packet.forward);
            },
            buf -> new CycleLetterCasePacket(buf.readVarInt(), buf.readVarInt(), buf.readBoolean()));

    @Override
    public Type<CycleLetterCasePacket> type() { return TYPE; }

    public void handle(NetworkManager.PacketContext context) {
        if (!(context.getPlayer() instanceof ServerPlayer player) || player.isSpectator()) return;
        var menu = player.containerMenu;
        if (menu.containerId != containerId || !menu.stillValid(player) || slotId < 0 || slotId >= menu.slots.size()) return;
        var slot = menu.getSlot(slotId);
        var stack = slot.getItem();
        if (!slot.allowModification(player) || !LetterCaseItem.canCycleGlyph(stack)) return;
        LetterCaseItem.cycleGlyph(stack, forward);
        slot.setChanged();
        menu.broadcastChanges();
    }
}
