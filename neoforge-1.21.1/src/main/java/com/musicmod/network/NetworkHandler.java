package com.musicmod.network;

import com.musicmod.MusicMod;
import com.musicmod.network.packet.*;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Network channel registration and packet helpers for NeoForge 1.21.1.
 * All legacy packet classes are multiplexed through one optional custom payload.
 */
public final class NetworkHandler {
    // Keep the old wire protocol version; a mismatched explicit version is still rejected.
    private static final String PROTOCOL_VERSION = "6";

    private record Binding(
            Class<?> type,
            PacketFlow direction,
            BiConsumer<Object, FriendlyByteBuf> encoder,
            Function<FriendlyByteBuf, Object> decoder,
            BiConsumer<Object, Supplier<NetworkEvent.Context>> handler) {}

    private static final Map<Integer, Binding> BY_ID = new LinkedHashMap<>();
    private static final Map<Class<?>, Integer> BY_CLASS = new HashMap<>();
    private static int nextPacketId = 0;

    private NetworkHandler() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        BY_ID.clear();
        BY_CLASS.clear();
        nextPacketId = 0;

        // Server -> client
        bind(S2CPlayPacket.class, PacketFlow.CLIENTBOUND,
                S2CPlayPacket::encode, S2CPlayPacket::new, (p, c) -> p.handle(c));
        bind(S2CStopPacket.class, PacketFlow.CLIENTBOUND,
                S2CStopPacket::encode, S2CStopPacket::new, (p, c) -> p.handle(c));
        bind(S2CPausePacket.class, PacketFlow.CLIENTBOUND,
                S2CPausePacket::encode, S2CPausePacket::new, (p, c) -> p.handle(c));
        bind(S2CSongListPacket.class, PacketFlow.CLIENTBOUND,
                S2CSongListPacket::encode, S2CSongListPacket::new, (p, c) -> p.handle(c));
        bind(S2CSongDataPacket.class, PacketFlow.CLIENTBOUND,
                S2CSongDataPacket::encode, S2CSongDataPacket::new, (p, c) -> p.handle(c));
        bind(S2CSetVolumePacket.class, PacketFlow.CLIENTBOUND,
                S2CSetVolumePacket::encode, S2CSetVolumePacket::new, (p, c) -> p.handle(c));
        bind(S2CSongTagsPacket.class, PacketFlow.CLIENTBOUND,
                S2CSongTagsPacket::encode, S2CSongTagsPacket::new, (p, c) -> p.handle(c));
        bind(S2CSongInfoPacket.class, PacketFlow.CLIENTBOUND,
                S2CSongInfoPacket::encode, S2CSongInfoPacket::new, (p, c) -> p.handle(c));
        bind(S2CPlayCountsPacket.class, PacketFlow.CLIENTBOUND,
                S2CPlayCountsPacket::encode, S2CPlayCountsPacket::new, (p, c) -> p.handle(c));
        bind(S2CPlaybackSyncPacket.class, PacketFlow.CLIENTBOUND,
                S2CPlaybackSyncPacket::encode, S2CPlaybackSyncPacket::new, (p, c) -> p.handle(c));
        bind(S2CPlayModePacket.class, PacketFlow.CLIENTBOUND,
                S2CPlayModePacket::encode, S2CPlayModePacket::new, (p, c) -> p.handle(c));
        bind(S2CEmptyBehaviorPacket.class, PacketFlow.CLIENTBOUND,
                S2CEmptyBehaviorPacket::encode, S2CEmptyBehaviorPacket::new, (p, c) -> p.handle(c));

        // Client -> server
        bind(C2SRequestSongDataPacket.class, PacketFlow.SERVERBOUND,
                C2SRequestSongDataPacket::encode, C2SRequestSongDataPacket::new, (p, c) -> p.handle(c));
        bind(C2SRequestListPacket.class, PacketFlow.SERVERBOUND,
                C2SRequestListPacket::encode, C2SRequestListPacket::new, (p, c) -> p.handle(c));
        bind(C2SRequestSongInfoPacket.class, PacketFlow.SERVERBOUND,
                C2SRequestSongInfoPacket::encode, C2SRequestSongInfoPacket::new, (p, c) -> p.handle(c));
        bind(C2SMusicActionPacket.class, PacketFlow.SERVERBOUND,
                C2SMusicActionPacket::encode, C2SMusicActionPacket::new, (p, c) -> p.handle(c));
        bind(C2SUploadSongPacket.class, PacketFlow.SERVERBOUND,
                C2SUploadSongPacket::encode, C2SUploadSongPacket::new, (p, c) -> p.handle(c));
        bind(S2CUploadResultPacket.class, PacketFlow.CLIENTBOUND,
                S2CUploadResultPacket::encode, S2CUploadResultPacket::new, (p, c) -> p.handle(c));
        bind(S2CPlaylistsPacket.class, PacketFlow.CLIENTBOUND,
                S2CPlaylistsPacket::encode, S2CPlaylistsPacket::new, (p, c) -> p.handle(c));
        bind(C2SPlaylistActionPacket.class, PacketFlow.SERVERBOUND,
                C2SPlaylistActionPacket::encode, C2SPlaylistActionPacket::new, (p, c) -> p.handle(c));
        bind(C2SDeleteSongPacket.class, PacketFlow.SERVERBOUND,
                C2SDeleteSongPacket::encode, C2SDeleteSongPacket::new, (p, c) -> p.handle(c));
        bind(C2STagEditPacket.class, PacketFlow.SERVERBOUND,
                C2STagEditPacket::encode, C2STagEditPacket::new, (p, c) -> p.handle(c));

        event.registrar(PROTOCOL_VERSION)
                .optional()
                .playBidirectional(NetworkPayload.TYPE, NetworkPayload.STREAM_CODEC, NetworkHandler::handlePayload);
        MusicMod.LOGGER.info("一起听 network channel registered ({} packets)", nextPacketId);
    }

    private static <T> void bind(
            Class<T> type,
            PacketFlow direction,
            BiConsumer<T, FriendlyByteBuf> encoder,
            Function<FriendlyByteBuf, T> decoder,
            BiConsumer<T, Supplier<NetworkEvent.Context>> handler) {
        int id = nextPacketId++;
        BY_ID.put(id, new Binding(
                type,
                direction,
                (message, buf) -> encoder.accept(type.cast(message), buf),
                buf -> decoder.apply(buf),
                (message, context) -> handler.accept(type.cast(message), context)));
        BY_CLASS.put(type, id);
    }

    private static void handlePayload(NetworkPayload payload, IPayloadContext context) {
        Binding binding = BY_ID.get(payload.getPacketId());
        if (binding == null || context.flow() != binding.direction()) {
            MusicMod.LOGGER.warn("Ignoring invalid musicmod packet id={} flow={}",
                    payload.getPacketId(), context.flow());
            return;
        }
        try {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(payload.getData()));
            try {
                Object message = binding.decoder().apply(buf);
                NetworkEvent.Context compatContext = new NetworkEvent.Context(context);
                binding.handler().accept(message, () -> compatContext);
            } finally {
                buf.release();
            }
        } catch (Exception e) {
            MusicMod.LOGGER.error("Failed to handle musicmod packet id={}", payload.getPacketId(), e);
        }
    }

    private static NetworkPayload encodeMessage(Object message) {
        Integer id = BY_CLASS.get(message.getClass());
        if (id == null) {
            throw new IllegalArgumentException("Unregistered musicmod packet: " + message.getClass().getName());
        }
        Binding binding = BY_ID.get(id);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            binding.encoder().accept(message, buf);
            byte[] data = new byte[buf.readableBytes()];
            buf.readBytes(data);
            return new NetworkPayload(id, data);
        } finally {
            buf.release();
        }
    }

    /** Broadcast to all online players. */
    public static <MSG> void sendToAllPlayers(MSG message) {
        PacketDistributor.sendToAllPlayers(encodeMessage(message));
    }

    /** Send to one player. */
    public static <MSG> void sendToPlayer(MSG message, ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, encodeMessage(message));
    }

    /** Client -> server, with local fallback when the server does not have the mod. */
    public static <MSG> void sendToServer(MSG message) {
        Boolean local = DistExecutor.unsafeCallWhenOn(
                net.neoforged.api.distmarker.Dist.CLIENT,
                () -> () -> com.musicmod.client.ClientLocalRouter.tryLocal(message));
        if (Boolean.TRUE.equals(local)) return;
        PacketDistributor.sendToServer(encodeMessage(message));
    }

    /** Client-local backend: deliver a server-to-client packet directly. */
    public static <MSG> void sendLocalS2C(MSG message) {
        DistExecutor.unsafeRunWhenOn(
                net.neoforged.api.distmarker.Dist.CLIENT,
                () -> () -> com.musicmod.client.ClientLocalRouter.handleS2C(message));
    }
}
