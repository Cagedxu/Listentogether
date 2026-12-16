package com.musicmod.network;

import com.musicmod.MusicMod;
import com.musicmod.network.packet.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.client.Minecraft;

/** Fabric 网络通道：用一个 S2C/C2S channel 承载所有内部包。 */
public final class NetworkHandler {

    private static MinecraftServer server;

    private NetworkHandler() {}

    public static void setServer(MinecraftServer value) {
        server = value;
    }

    public static void registerCommon() {
        PayloadTypeRegistry.serverboundPlay().register(RawPayload.TYPE, RawPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RawPayload.TYPE, RawPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(RawPayload.TYPE, (payload, context) -> {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(payload.data()));
            int id = buf.readVarInt();
            PacketContext packetContext = new PacketContext(context.player(), context.server()::execute);
            context.server().execute(() -> dispatchC2S(id, buf, packetContext));
        });
    }

    public static void registerClient() {
        ClientPlayNetworking.registerGlobalReceiver(RawPayload.TYPE, (payload, context) -> {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(payload.data()));
            int id = buf.readVarInt();
            PacketContext packetContext = new PacketContext(null, context.client()::execute);
            context.client().execute(() -> dispatchS2C(id, buf, packetContext));
        });
    }

    /** 服务器向所有在线玩家广播 */
    public static <MSG> void sendToAllPlayers(MSG message) {
        if (server == null) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendToPlayer(message, player);
        }
    }

    /** 服务器向指定玩家发送 */
    public static <MSG> void sendToPlayer(MSG message, ServerPlayer player) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        encodeS2C(message, buf);
        ServerPlayNetworking.send(player, toPayload(buf));
    }

    /** 客户端向服务器发送 */
    public static <MSG> void sendToServer(MSG message) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        encodeC2S(message, buf);
        if (com.musicmod.server.LocalMusicServer.getInstance().isActive()) {
            int id = buf.readVarInt();
            dispatchC2S(id, buf, new PacketContext(null, Runnable::run));
            return;
        }
        ClientPlayNetworking.send(toPayload(buf));
    }

    /** 无服务端模组时，由客户端本地后端直接投递 S2C 包。 */
    public static <MSG> void sendLocalS2C(MSG message) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        encodeS2C(message, buf);
        int id = buf.readVarInt();
        dispatchS2C(id, buf, new PacketContext(null, r -> Minecraft.getInstance().execute(r)));
    }

    private static RawPayload toPayload(FriendlyByteBuf buf) {
        byte[] data = new byte[buf.readableBytes()];
        buf.readBytes(data);
        return new RawPayload(data);
    }

    // ==================== 编码 ====================

    private static <MSG> void encodeS2C(MSG message, FriendlyByteBuf buf) {
        if (message instanceof S2CPlayPacket p) { buf.writeVarInt(0); p.encode(buf); }
        else if (message instanceof S2CStopPacket p) { buf.writeVarInt(1); p.encode(buf); }
        else if (message instanceof S2CPausePacket p) { buf.writeVarInt(2); p.encode(buf); }
        else if (message instanceof S2CSongListPacket p) { buf.writeVarInt(3); p.encode(buf); }
        else if (message instanceof S2CSongDataPacket p) { buf.writeVarInt(4); p.encode(buf); }
        else if (message instanceof S2CSetVolumePacket p) { buf.writeVarInt(5); p.encode(buf); }
        else if (message instanceof S2CSongTagsPacket p) { buf.writeVarInt(6); p.encode(buf); }
        else if (message instanceof S2CSongInfoPacket p) { buf.writeVarInt(7); p.encode(buf); }
        else if (message instanceof S2CPlayModePacket p) { buf.writeVarInt(8); p.encode(buf); }
        else if (message instanceof S2CEmptyBehaviorPacket p) { buf.writeVarInt(9); p.encode(buf); }
        else if (message instanceof S2CUploadResultPacket p) { buf.writeVarInt(10); p.encode(buf); }
        else if (message instanceof S2CPlaylistsPacket p) { buf.writeVarInt(11); p.encode(buf); }
        else if (message instanceof S2CPlayCountsPacket p) { buf.writeVarInt(12); p.encode(buf); }
        else if (message instanceof S2CPlaybackSyncPacket p) { buf.writeVarInt(13); p.encode(buf); }
        else throw new IllegalArgumentException("Unknown S2C packet: " + message.getClass());
    }

    private static <MSG> void encodeC2S(MSG message, FriendlyByteBuf buf) {
        if (message instanceof C2SRequestSongDataPacket p) { buf.writeVarInt(0); p.encode(buf); }
        else if (message instanceof C2SRequestListPacket p) { buf.writeVarInt(1); p.encode(buf); }
        else if (message instanceof C2SRequestSongInfoPacket p) { buf.writeVarInt(2); p.encode(buf); }
        else if (message instanceof C2SMusicActionPacket p) { buf.writeVarInt(3); p.encode(buf); }
        else if (message instanceof C2SUploadSongPacket p) { buf.writeVarInt(4); p.encode(buf); }
        else if (message instanceof C2SPlaylistActionPacket p) { buf.writeVarInt(5); p.encode(buf); }
        else if (message instanceof C2STagEditPacket p) { buf.writeVarInt(6); p.encode(buf); }
        else if (message instanceof C2SDeleteSongPacket p) { buf.writeVarInt(7); p.encode(buf); }
        else throw new IllegalArgumentException("Unknown C2S packet: " + message.getClass());
    }

    // ==================== 解码 ====================

    private static void dispatchS2C(int id, FriendlyByteBuf buf, PacketContext context) {
        switch (id) {
            case 0 -> new S2CPlayPacket(buf).handle(context);
            case 1 -> new S2CStopPacket(buf).handle(context);
            case 2 -> new S2CPausePacket(buf).handle(context);
            case 3 -> new S2CSongListPacket(buf).handle(context);
            case 4 -> new S2CSongDataPacket(buf).handle(context);
            case 5 -> new S2CSetVolumePacket(buf).handle(context);
            case 6 -> new S2CSongTagsPacket(buf).handle(context);
            case 7 -> new S2CSongInfoPacket(buf).handle(context);
            case 8 -> new S2CPlayModePacket(buf).handle(context);
            case 9 -> new S2CEmptyBehaviorPacket(buf).handle(context);
            case 10 -> new S2CUploadResultPacket(buf).handle(context);
            case 11 -> new S2CPlaylistsPacket(buf).handle(context);
            case 12 -> new S2CPlayCountsPacket(buf).handle(context);
            case 13 -> new S2CPlaybackSyncPacket(buf).handle(context);
            default -> MusicMod.LOGGER.warn("Unknown S2C packet id {}", id);
        }
    }

    private static void dispatchC2S(int id, FriendlyByteBuf buf, PacketContext context) {
        switch (id) {
            case 0 -> new C2SRequestSongDataPacket(buf).handle(context);
            case 1 -> new C2SRequestListPacket(buf).handle(context);
            case 2 -> new C2SRequestSongInfoPacket(buf).handle(context);
            case 3 -> new C2SMusicActionPacket(buf).handle(context);
            case 4 -> new C2SUploadSongPacket(buf).handle(context);
            case 5 -> new C2SPlaylistActionPacket(buf).handle(context);
            case 6 -> new C2STagEditPacket(buf).handle(context);
            case 7 -> new C2SDeleteSongPacket(buf).handle(context);
            default -> MusicMod.LOGGER.warn("Unknown C2S packet id {}", id);
        }
    }
}
