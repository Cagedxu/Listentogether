package com.musicmod.network;

import com.musicmod.MusicMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;

/**
 * One multiplexed NeoForge custom payload carrying a legacy packet id and its
 * existing FriendlyByteBuf body.
 */
public final class NetworkPayload implements CustomPacketPayload {
    public static final Type<NetworkPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MusicMod.MOD_ID, "main"));

    public static final StreamCodec<RegistryFriendlyByteBuf, NetworkPayload> STREAM_CODEC =
            StreamCodec.of(NetworkPayload::encode, NetworkPayload::decode);

    private final int packetId;
    private final byte[] data;

    public NetworkPayload(int packetId, byte[] data) {
        this.packetId = packetId;
        this.data = data == null ? new byte[0] : data;
    }

    public static void encode(RegistryFriendlyByteBuf buf, NetworkPayload payload) {
        buf.writeVarInt(payload.packetId);
        buf.writeByteArray(payload.data);
    }

    public static NetworkPayload decode(RegistryFriendlyByteBuf buf) {
        int id = buf.readVarInt();
        byte[] data = buf.readByteArray();
        return new NetworkPayload(id, Arrays.copyOf(data, data.length));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public int getPacketId() {
        return packetId;
    }

    public byte[] getData() {
        return data;
    }
}
