package com.musicmod.client;

import com.musicmod.server.LocalMusicServer;
import com.musicmod.network.NetworkPayload;
import com.musicmod.network.packet.*;
import net.minecraft.client.Minecraft;

/**
 * Client-only bridge for the local (no-mod-server) music backend.
 * Packet payloads are dispatched to the same client handlers used by the network path.
 */
public final class ClientLocalRouter {
    private ClientLocalRouter() {}

    public static boolean isActive() {
        return LocalMusicServer.getInstance().isActive();
    }

    public static boolean serverHasMod() {
        Minecraft mc = Minecraft.getInstance();
        return mc.getConnection() != null
                && mc.getConnection().hasChannel(NetworkPayload.TYPE);
    }

    /**
     * Try to route a client-to-server action to the local backend.
     * Returns true when the packet was handled locally and must not be sent.
     */
    public static boolean tryLocal(Object message) {
        if (isActive()) {
            handleC2S(message);
            return true;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != null && !serverHasMod()) {
            LocalMusicServer.getInstance().activate(mc.gameDirectory.toPath());
            handleC2S(message);
            return true;
        }
        return false;
    }

    public static void handleC2S(Object message) {
        LocalMusicServer s = LocalMusicServer.getInstance();
        if (!s.isActive()) return;
        if (message instanceof C2SRequestListPacket) s.handleRequestList();
        else if (message instanceof C2SRequestSongDataPacket p) s.handleSongDataRequest(p.getSongName(), p.getOffsetMs());
        else if (message instanceof C2SRequestSongInfoPacket p) s.handleRequestSongInfo(p.getSongName());
        else if (message instanceof C2SMusicActionPacket p) s.handleMusicAction(p.getAction(), p.getSongName(), p.getSeekMs(), p.getQueue());
        else if (message instanceof C2SUploadSongPacket p) s.handleUpload(p.getFileName(), p.getChunkIndex(), p.getTotalChunks(), p.getData(), p.isLastChunk());
        else if (message instanceof C2SPlaylistActionPacket p) s.handlePlaylistAction(p.getAction(), p.getPlaylistId(), p.getValue(), p.getSongs());
        else if (message instanceof C2STagEditPacket p) s.handleTagEdit(p.getSong(), p.getTitle(), p.getArtist(), p.getAlbum(), p.getLyrics(), p.getCover(), p.getCoverMime());
        else if (message instanceof C2SDeleteSongPacket p) s.handleDelete(p.getSong());
    }

    public static void handleS2C(Object message) {
        if (message instanceof S2CPlayPacket p) {
            ClientMusicManager.getInstance().onPlayRequest(p.getSongName(), p.getFileName(), p.getMd5(), p.getFileSize(), p.getOffsetMs());
        } else if (message instanceof S2CStopPacket) {
            ClientMusicManager.getInstance().onStop();
        } else if (message instanceof S2CPausePacket p) {
            ClientMusicManager.getInstance().onPauseToggle(p.isPaused(), p.getOffsetMs());
        } else if (message instanceof S2CSongListPacket p) {
            ClientMusicManager.getInstance().onSongListReceived(p.getSongs(), p.getQueue(), p.getCurrentSong(), p.isPlaying(), p.isPaused(), p.getPlayMode());
        } else if (message instanceof S2CSongDataPacket p) {
            ClientMusicManager.getInstance().onSongDataReceived(p.getSongName(), p.getFileName(), p.getMd5(), p.getChunkIndex(), p.getTotalChunks(), p.getData(), p.isLastChunk(), p.getServerElapsedMs());
        } else if (message instanceof S2CSetVolumePacket p) {
            ClientMusicManager.getInstance().setVolume(p.getVolumePercent() / 100.0f);
        } else if (message instanceof S2CSongTagsPacket p) {
            ClientTagStore.getInstance().onTagsReceived(p.getEntries());
        } else if (message instanceof S2CSongInfoPacket p) {
            ClientTagStore.getInstance().onSongInfoReceived(p.getSongName(), p.getTitle(), p.getArtist(), p.getAlbum(), p.getDurationMs(), p.getCoverJpeg(), p.getLyrics());
            ClientMusicManager.getInstance().syncCachedTags(p.getSongName(), p.getTitle(), p.getArtist(), p.getAlbum(), p.getLyrics(), p.getCoverJpeg(), p.getCoverMime());
        } else if (message instanceof S2CPlayModePacket p) {
            ClientMusicManager.getInstance().onPlayModeReceived(p.getPlayMode());
        } else if (message instanceof S2CEmptyBehaviorPacket p) {
            ClientMusicManager.getInstance().onEmptyBehaviorReceived(p.getBehavior());
        } else if (message instanceof S2CUploadResultPacket p) {
            ClientUploadNotifier.onUploadResult(p.isSuccess(), p.getFileName(), p.getMessage());
        } else if (message instanceof S2CPlaylistsPacket p) {
            ClientPlaylists.getInstance().onPlaylistsReceived(p.getPlaylists());
        } else if (message instanceof S2CPlayCountsPacket p) {
            ClientTagStore.getInstance().onPlayCountsReceived(p.getCounts());
        } else if (message instanceof S2CPlaybackSyncPacket p) {
            ClientMusicManager.getInstance().onPlaybackSync(p.getSongName(), p.getPositionMs(), p.isPaused());
        }
    }
}
