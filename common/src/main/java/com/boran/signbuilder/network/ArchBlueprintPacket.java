package com.boran.signbuilder.network;

import com.boran.signbuilder.item.ArchBlueprint;
import com.boran.signbuilder.block.SignStructure;
import com.boran.signbuilder.item.SignBlueprintItem;
import dev.architectury.networking.NetworkManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public record ArchBlueprintPacket(String text, int height, int structure) implements SignPacket {
    public static final ResourceLocation ID = new ResourceLocation("signbuilder", "blueprint_arch");
    
    public static ArchBlueprintPacket read(FriendlyByteBuf buf) {
        return new ArchBlueprintPacket(buf.readUtf(ArchBlueprint.TEXT_LIMIT * 2), buf.readUnsignedByte(), buf.readUnsignedByte());
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(text, ArchBlueprint.TEXT_LIMIT * 2);
        buf.writeByte(height);
        buf.writeByte(structure);
    }

    @Override
    public ResourceLocation id() { return ID; }

    public void handle(NetworkManager.PacketContext context) {
        var player = context.getPlayer();
        if (player == null || height < 1 || height > 2 || text.codePointCount(0, text.length()) > ArchBlueprint.TEXT_LIMIT) return;
        ItemStack blueprint = player.getMainHandItem();
        if (!(blueprint.getItem() instanceof SignBlueprintItem)) blueprint = player.getOffhandItem();
        if (!(blueprint.getItem() instanceof SignBlueprintItem)) return;
        for (int c : text.codePoints().toArray()) {
            if (c != ' ' && SignBlueprintItem.getBlockPathForChar(c) == null) return;
        }
        com.boran.signbuilder.util.SignItemData.update(blueprint, tag -> {
            tag.putString("ArchText", text);
            tag.putInt(ArchBlueprint.MODE, height);
            tag.putInt(ArchBlueprint.STRUCTURE, SignStructure.fromId(structure).ordinal());
        });
    }
}
