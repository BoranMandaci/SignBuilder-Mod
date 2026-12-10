package com.boran.signbuilder.network;

import dev.architectury.networking.NetworkManager;
import dev.architectury.event.events.common.TickEvent;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.io.ByteArrayOutputStream;
import java.util.Map;
import java.util.WeakHashMap;

/** Carries large LCD and storefront designs over the 1.20.1 play payload limit. */
final class LargeDisplayEdits {
    private static final ResourceLocation CHANNEL = new ResourceLocation("signbuilder", "display_edit_part");
    private static final int PART_BYTES = 30 * 1024;
    private static final int MAX_BYTES = 2 * 1024 * 1024;
    private static final int LCD = 0;
    private static final int STOREFRONT = 1;
    private static final int TIMEOUT_TICKS = 200;
    private static final Map<ServerPlayer, Pending> PENDING = new WeakHashMap<>();

    private record Pending(int kind, int total, int started, ByteArrayOutputStream data) {}

    private LargeDisplayEdits() {}

    static void register() {
        NetworkManager.registerReceiver(NetworkManager.Side.C2S, CHANNEL, (buf, context) -> {
            int kind = buf.readUnsignedByte();
            int total = buf.readVarInt();
            int offset = buf.readVarInt();
            byte[] bytes = buf.readByteArray(PART_BYTES);
            context.queue(() -> receive(context, kind, total, offset, bytes));
        });
        TickEvent.SERVER_POST.register(server -> {
            if (server.getTickCount() % TIMEOUT_TICKS == 0) {
                PENDING.entrySet().removeIf(entry -> expired(entry.getKey(), entry.getValue()));
            }
        });
    }

    static void send(ResourceLocation id, FriendlyByteBuf data) {
        int total = data.readableBytes();
        if (total <= PART_BYTES) {
            NetworkManager.sendToServer(id, data);
            return;
        }
        try {
            if (total > MAX_BYTES) throw new IllegalArgumentException("Display edit exceeds the payload limit");
            int kind = id.equals(ModMessages.UPDATE_LCD_SCREEN) ? LCD : STOREFRONT;
            for (int offset = 0; offset < total; offset += PART_BYTES) {
                int size = Math.min(PART_BYTES, total - offset);
                var part = new FriendlyByteBuf(Unpooled.buffer(size + 16));
                part.writeByte(kind);
                part.writeVarInt(total);
                part.writeVarInt(offset);
                part.writeVarInt(size);
                part.writeBytes(data, size);
                NetworkManager.sendToServer(CHANNEL, part);
            }
        } finally {
            data.release();
        }
    }

    private static void receive(NetworkManager.PacketContext context, int kind, int total, int offset, byte[] bytes) {
        if (!(context.getPlayer() instanceof ServerPlayer player)) return;
        if ((kind != LCD && kind != STOREFRONT) || total <= PART_BYTES || total > MAX_BYTES
                || offset < 0 || offset >= total || bytes.length != Math.min(PART_BYTES, total - offset)) {
            PENDING.remove(player);
            return;
        }
        Pending pending = offset == 0
                ? new Pending(kind, total, player.tickCount, new ByteArrayOutputStream(PART_BYTES))
                : PENDING.get(player);
        if (pending == null || pending.kind() != kind || pending.total() != total
                || pending.data().size() != offset || expired(player, pending)) {
            PENDING.remove(player);
            return;
        }
        pending.data().writeBytes(bytes);
        if (pending.data().size() < total) {
            PENDING.put(player, pending);
            return;
        }
        PENDING.remove(player);
        var buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(pending.data().toByteArray()));
        try {
            if (kind == LCD) {
                var packet = new UpdateLcdScreenC2SPacket(buf);
                if (!buf.isReadable()) packet.handle(context);
            } else {
                var packet = SignDisplayPackets.Storefront.read(buf);
                if (!buf.isReadable()) packet.handle(context);
            }
        } catch (IndexOutOfBoundsException | DecoderException invalid) {
            // Ignore truncated designs received from a broken or incompatible client.
        } finally {
            buf.release();
        }
    }

    private static boolean expired(ServerPlayer player, Pending pending) {
        return player == null || player.isRemoved() || player.tickCount - pending.started() > TIMEOUT_TICKS;
    }
}
