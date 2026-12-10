package com.boran.signbuilder.network;

import com.boran.signbuilder.item.LetterCaseItem;
import dev.architectury.networking.NetworkManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public record CycleLetterCasePacket(int containerId, int slotId, boolean forward) implements SignPacket {
    public static final ResourceLocation ID = new ResourceLocation("signbuilder", "cycle_letter_case");
    public static CycleLetterCasePacket read(FriendlyByteBuf buf) {
        return new CycleLetterCasePacket(buf.readVarInt(), buf.readVarInt(), buf.readBoolean());
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(containerId);
        buf.writeVarInt(slotId);
        buf.writeBoolean(forward);
    }

    @Override
    public ResourceLocation id() { return ID; }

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
