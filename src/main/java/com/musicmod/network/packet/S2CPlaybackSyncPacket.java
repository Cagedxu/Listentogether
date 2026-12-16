package com.musicmod.network.packet;

import com.musicmod.client.ClientMusicManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 服务器 -> 客户端：每 0.5 秒下发一次权威播放进度。
 * 客户端只在大幅漂移时重开音频，避免频繁 seek。
 */
public class S2CPlaybackSyncPacket {
    private final String songName;
    private final long positionMs;
    private final boolean paused;

    public S2CPlaybackSyncPacket(String songName, long positionMs, boolean paused) {
        this.songName = songName == null ? "" : songName;
        this.positionMs = Math.max(0L, positionMs);
        this.paused = paused;
    }

    public S2CPlaybackSyncPacket(FriendlyByteBuf buf) {
        this.songName = buf.readUtf(256);
        this.positionMs = Math.max(0L, buf.readLong());
        this.paused = buf.readBoolean();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(songName, 256);
        buf.writeLong(positionMs);
        buf.writeBoolean(paused);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                ClientMusicManager.getInstance().onPlaybackSync(songName, positionMs, paused)));
        ctx.get().setPacketHandled(true);
    }
    public String getSongName() { return songName; }
    public long getPositionMs() { return positionMs; }
    public boolean isPaused() { return paused; }
}
