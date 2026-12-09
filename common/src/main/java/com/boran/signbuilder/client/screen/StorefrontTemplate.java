package com.boran.signbuilder.client.screen;

import com.boran.signbuilder.block.StorefrontSignBlock.Kind;
import com.boran.signbuilder.block.entity.StorefrontDesign;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;

import java.util.Base64;

record StorefrontTemplate(Kind kind, Face face, StorefrontDesign design) {
    private static final String PREFIX = "signbuilder:storefront:2:";
    private static final String LEGACY_PREFIX = "signbuilder:storefront:1:";
    private static final int MAX_CLIPBOARD_LENGTH = 40_000;

    enum Face { BOTH, FRONT, REAR }

    String copyCode() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buf.writeByte(kind.ordinal());
            buf.writeByte(face.ordinal());
            design.write(buf);
            byte[] serialized = new byte[buf.readableBytes()];
            buf.readBytes(serialized);
            return PREFIX + Base64.getEncoder().encodeToString(serialized);
        } finally {
            buf.release();
        }
    }

    static StorefrontTemplate decode(String code) {
        boolean legacy = code.startsWith(LEGACY_PREFIX);
        if ((!legacy && !code.startsWith(PREFIX)) || code.length() > MAX_CLIPBOARD_LENGTH) return null;
        try {
            byte[] serialized = Base64.getDecoder().decode(code.substring(PREFIX.length()));
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(serialized));
            try {
                int kind = buf.readUnsignedByte();
                int face = buf.readUnsignedByte();
                if (kind >= Kind.values().length || face >= Face.values().length) return null;
                StorefrontDesign design = legacy ? StorefrontDesign.readLegacy(buf) : StorefrontDesign.read(buf);
                return buf.isReadable() ? null : new StorefrontTemplate(Kind.fromId(kind), Face.values()[face], design);
            } finally {
                buf.release();
            }
        } catch (RuntimeException invalidClipboard) {
            return null;
        }
    }
}
