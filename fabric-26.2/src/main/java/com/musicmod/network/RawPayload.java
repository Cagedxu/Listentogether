package com.musicmod.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * A single raw-byte payload used for both directions.  The internal packet
 * format is preserved by MusicMod's own id + FriendlyByteBuf encoding.
 */
public record RawPayload(byte[] data) implements CustomPacketPayload {
    public static final Type<RawPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("musicmod", "raw"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RawPayload> CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeBytes(payload.data()),
            buf -> {
                byte[] data = new byte[buf.readableBytes()];
                buf.readBytes(data);
                return new RawPayload(data);
            });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
