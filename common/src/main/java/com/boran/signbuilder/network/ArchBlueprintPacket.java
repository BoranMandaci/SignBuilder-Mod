package com.boran.signbuilder.network;

import com.boran.signbuilder.item.ArchBlueprint;
import com.boran.signbuilder.block.SignStructure;
import com.boran.signbuilder.item.SignBlueprintItem;
import dev.architectury.networking.NetworkManager;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public record ArchBlueprintPacket(String text, int height, int structure) implements CustomPacketPayload {
    public static final Type<ArchBlueprintPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("signbuilder", "blueprint_arch"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ArchBlueprintPacket> STREAM_CODEC =
            StreamCodec.ofMember(ArchBlueprintPacket::write, ArchBlueprintPacket::read);

    private static ArchBlueprintPacket read(RegistryFriendlyByteBuf buf) {
        return new ArchBlueprintPacket(buf.readUtf(ArchBlueprint.TEXT_LIMIT * 2), buf.readUnsignedByte(), buf.readUnsignedByte());
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeUtf(text, ArchBlueprint.TEXT_LIMIT * 2);
        buf.writeByte(height);
        buf.writeByte(structure);
    }

    @Override
    public Type<ArchBlueprintPacket> type() { return TYPE; }

    public void handle(NetworkManager.PacketContext context) {
        var player = context.getPlayer();
        if (player == null || height < 1 || height > 2 || text.codePointCount(0, text.length()) > ArchBlueprint.TEXT_LIMIT) return;
        ItemStack blueprint = player.getMainHandItem();
        if (!(blueprint.getItem() instanceof SignBlueprintItem)) blueprint = player.getOffhandItem();
        if (!(blueprint.getItem() instanceof SignBlueprintItem)) return;
        for (int c : text.codePoints().toArray()) {
            if (c != ' ' && SignBlueprintItem.getBlockPathForChar(c) == null) return;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, blueprint, tag -> {
            tag.putString("ArchText", text);
            tag.putInt(ArchBlueprint.MODE, height);
            tag.putInt(ArchBlueprint.STRUCTURE, SignStructure.fromId(structure).ordinal());
        });
    }
}
