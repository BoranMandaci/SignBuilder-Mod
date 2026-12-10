package com.boran.signbuilder.network;

import dev.architectury.networking.NetworkManager;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public interface SignPacket {
    ResourceLocation id();
    void write(FriendlyByteBuf buf);
    void handle(NetworkManager.PacketContext context);

    default FriendlyByteBuf encode() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        write(buf);
        return buf;
    }
}
