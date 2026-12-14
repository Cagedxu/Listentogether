package com.musicmod.network.packet;

import com.musicmod.PlayMode;
import com.musicmod.client.ClientMusicManager;
import net.minecraft.network.FriendlyByteBuf;
import com.musicmod.compat.Dist;
import com.musicmod.compat.DistExecutor;
import com.musicmod.network.PacketContext;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * 服务器 -> 客户端：发送可用歌曲列表及当前播放状态。
 * 包含播放模式，供播放器 GUI 显示。
 */
public class S2CSongListPacket {
    private final List<String> songs;
    private final String currentSong;
    private final boolean isPlaying;
    private final boolean isPaused;
    private final PlayMode playMode;
    private final List<String> queue;

    public S2CSongListPacket(List<String> songs, List<String> queue, String currentSong,
                             boolean isPlaying, boolean isPaused, PlayMode playMode) {
        this.songs = songs;
        this.queue = queue == null ? List.of() : List.copyOf(queue);
        this.currentSong = currentSong;
        this.isPlaying = isPlaying;
        this.isPaused = isPaused;
        this.playMode = playMode;
    }

    public S2CSongListPacket(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        this.songs = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            this.songs.add(buf.readUtf(256));
        }
        this.currentSong = buf.readUtf(256);
        this.isPlaying = buf.readBoolean();
        this.isPaused = buf.readBoolean();
        this.playMode = PlayMode.fromName(buf.readUtf(32));
        int qcount = buf.readVarInt();
        List<String> q = new ArrayList<>(qcount);
        for (int i = 0; i < qcount; i++) q.add(buf.readUtf(256));
        this.queue = q;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(songs.size());
        for (String song : songs) {
            buf.writeUtf(song, 256);
        }
        buf.writeUtf(currentSong, 256);
        buf.writeBoolean(isPlaying);
        buf.writeBoolean(isPaused);
        buf.writeUtf(playMode.name(), 32);
        buf.writeVarInt(queue.size());
        for (String q : queue) buf.writeUtf(q, 256);
    }

    public void handle(Supplier<PacketContext> ctx) {
        ctx.get().enqueueWork(() -> {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    ClientMusicManager.getInstance().onSongListReceived(
                            songs, queue, currentSong, isPlaying, isPaused, playMode));
        });
        ctx.get().setPacketHandled(true);
    }

    public List<String> getSongs() { return songs; }
    public String getCurrentSong() { return currentSong; }
    public boolean isPlaying() { return isPlaying; }
    public boolean isPaused() { return isPaused; }
    public PlayMode getPlayMode() { return playMode; }
    public List<String> getQueue() { return queue; }
}