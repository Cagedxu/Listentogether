package com.musicmod.server;

import com.musicmod.EmptyServerBehavior;
import com.musicmod.MusicMod;
import com.musicmod.PlayMode;
import com.musicmod.audio.MusicLibrary;
import com.musicmod.audio.SongTags;
import com.musicmod.client.tags.TagEditData;
import com.musicmod.client.tags.AudioTagWriter;
import com.musicmod.config.MusicModConfig;
import com.musicmod.network.NetworkHandler;
import com.musicmod.network.packet.*;
import com.musicmod.playlist.Playlist;
import com.musicmod.playlist.PlaylistLibrary;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 26.3 客户端单人模式：目标服务器没有安装本模组时，
 * 用本地文件库模拟服务端，保留除多人同步外的全部界面功能。
 */
public final class LocalMusicServer {
    private static final LocalMusicServer INSTANCE = new LocalMusicServer();
    public static LocalMusicServer getInstance() { return INSTANCE; }

    private boolean active;
    private Path gameDir;
    private File songsDir;
    private MusicLibrary musicLibrary;
    private PlaylistLibrary playlistLibrary;
    private PlayMode playMode = PlayMode.SEQUENTIAL;
    private String currentSong = "";
    private String currentFileName = "";
    private String currentMd5 = "";
    private long currentFileSize;
    private boolean playing;
    private boolean paused;
    private long playStartTime;
    private long pausedAtMs;
    private long pendingSeekMs = -1;
    private long pendingSeekAtMs;
    private int syncCounter;
    private final List<String> playQueue = new ArrayList<>();
    private final List<String> baseQueue = new ArrayList<>();
    private int queueIndex = -1;
    private final Random random = new Random();
    private final Map<String, Integer> playCounts = new HashMap<>();
    private final Map<String, UploadState> uploads = new ConcurrentHashMap<>();
    private final Map<String, String> md5Cache = new ConcurrentHashMap<>();
    private EmptyServerBehavior emptyBehavior = EmptyServerBehavior.STOP;

    private static final class UploadState {
        File temp;
        OutputStream out;
    }

    private LocalMusicServer() {}

    public boolean isActive() { return active; }
    public File getSongsDir() { return songsDir; }
    public MusicLibrary getMusicLibrary() { return musicLibrary; }

    public void activate(Path dir) {
        if (active) return;
        this.gameDir = dir;
        String configured = MusicModConfig.getServerSongsDir();
        Path p = Path.of(configured);
        this.songsDir = (p.isAbsolute() ? p : dir.resolve(configured)).normalize().toFile();
        this.musicLibrary = new MusicLibrary(songsDir);
        this.musicLibrary.scan();
        File playlistFile = dir.resolve("config").resolve("musicmod").resolve("playlists.json").toFile();
        this.playlistLibrary = new PlaylistLibrary(playlistFile);
        this.playlistLibrary.load();
        loadPlayMode();
        this.active = true;
        MusicMod.LOGGER.info("Client-only music backend activated: {}", songsDir);
        sendList();
        sendPlayMode();
        sendPlayCounts();
    }

    public void deactivate() {
        if (!active) return;
        active = false;
        playing = false;
        paused = false;
        playQueue.clear();
        baseQueue.clear();
        queueIndex = -1;
        for (UploadState state : uploads.values()) {
            try { if (state.out != null) state.out.close(); } catch (IOException ignored) {}
            if (state.temp != null) state.temp.delete();
        }
        uploads.clear();
        if (musicLibrary != null) {
            // 不删除歌曲，仅释放引用
        }
        playlistLibrary = null;
        musicLibrary = null;
        MusicMod.LOGGER.info("Client-only music backend deactivated");
    }

    private void loadPlayMode() {
        try {
            File f = gameDir.resolve("config").resolve("musicmod").resolve("local-play-mode.txt").toFile();
            if (f.isFile()) {
                PlayMode mode = PlayMode.fromName(Files.readString(f.toPath(), StandardCharsets.UTF_8).trim());
                if (mode != null) playMode = mode;
            }
        } catch (Exception ignored) {}
    }

    private void savePlayMode() {
        try {
            File f = gameDir.resolve("config").resolve("musicmod").resolve("local-play-mode.txt").toFile();
            f.getParentFile().mkdirs();
            Files.writeString(f.toPath(), playMode.name(), StandardCharsets.UTF_8);
        } catch (Exception ignored) {}
    }

    // ==================== 向客户端投递 ====================
    private void sendList() {
        if (!active || musicLibrary == null) return;
        List<String> songs = musicLibrary.getSongNames();
        NetworkHandler.sendLocalS2C(new S2CSongListPacket(songs,
                new ArrayList<>(playQueue), currentSong, playing, paused, playMode));
        List<S2CSongTagsPacket.Entry> entries = new ArrayList<>();
        for (String name : songs) {
            SongTags tags = musicLibrary.getTags(name);
            int durSec = tags.durationMs > 0 ? (int) (tags.durationMs / 1000L) : -1;
            entries.add(new S2CSongTagsPacket.Entry(name, tags.getDisplayTitle(),
                    tags.getArtistOrEmpty(), tags.getAlbumOrEmpty(), durSec));
        }
        NetworkHandler.sendLocalS2C(new S2CSongTagsPacket(entries));
        sendPlaylists();
    }

    private void sendPlaylists() {
        if (playlistLibrary != null) {
            NetworkHandler.sendLocalS2C(new S2CPlaylistsPacket(playlistLibrary.getAll()));
        }
    }

    private void sendPlayMode() {
        NetworkHandler.sendLocalS2C(new S2CPlayModePacket(playMode));
    }

    private void sendPlayCounts() {
        NetworkHandler.sendLocalS2C(new S2CPlayCountsPacket(new HashMap<>(playCounts)));
    }

    private void message(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(text), false);
    }

    public void handleRequestList() {
        sendList();
        sendPlayCounts();
    }

    public void handleRequestSongInfo(String song) {
        if (!active || musicLibrary == null) return;
        File file = musicLibrary.findSong(song);
        if (file == null) return;
        SongTags tags = musicLibrary.getTags(song);
        byte[] cover = tags.coverImage;
        if (cover == null || cover.length == 0) cover = readExternalCover(file);
        byte[] jpeg = new byte[0];
        String mime = "";
        if (cover != null && cover.length > 0) {
            try {
                byte[] scaled = scaleImageToJpeg(cover, 128);
                if (scaled != null && scaled.length > 0) {
                    jpeg = scaled;
                    mime = "image/jpeg";
                }
            } catch (Exception e) {
                jpeg = cover;
                mime = cover.length > 0 && (cover[0] & 0xFF) == 0xFF ? "image/jpeg" : "image/png";
            }
        }
        String lyrics = tags.lyrics;
        if (lyrics == null || lyrics.isEmpty()) lyrics = readLrcFile(file);
        if (lyrics == null) lyrics = "";
        NetworkHandler.sendLocalS2C(new S2CSongInfoPacket(song, tags.getDisplayTitle(),
                tags.getArtistOrEmpty(), tags.getAlbumOrEmpty(), tags.durationMs, jpeg, mime, lyrics));
    }

    public void handleSongDataRequest(String song, long offsetMs) {
        if (!active || musicLibrary == null) return;
        File file = musicLibrary.findSong(song);
        if (file == null) return;
        playMusic(song, file, offsetMs, false);
    }

    // ==================== 播放控制 ====================
    public void handleMusicAction(byte action, String songName, long seekMs, List<String> queue) {
        if (!active) return;
        switch (action) {
            case C2SMusicActionPacket.ACTION_PLAY ->
                    { if (!songName.isEmpty()) playMusic(songName); }
            case C2SMusicActionPacket.ACTION_PLAY_WITH_QUEUE ->
                    { if (!songName.isEmpty()) playMusicWithQueue(songName, queue); }
            case C2SMusicActionPacket.ACTION_STOP -> stopMusic();
            case C2SMusicActionPacket.ACTION_PAUSE -> togglePause();
            case C2SMusicActionPacket.ACTION_NEXT -> playNext();
            case C2SMusicActionPacket.ACTION_PREV -> playPrevious();
            case C2SMusicActionPacket.ACTION_PLAY_MODE -> cyclePlayMode();
            case C2SMusicActionPacket.ACTION_RESCAN -> {
                if (musicLibrary != null) musicLibrary.scan();
                sendList();
            }
            case C2SMusicActionPacket.ACTION_SEEK -> { if (seekMs >= 0) seekTo(seekMs); }
            case C2SMusicActionPacket.ACTION_QUEUE_NEXT -> insertNextInQueue(songName);
            case C2SMusicActionPacket.ACTION_QUEUE_REMOVE -> removeFromQueue(songName);
            case C2SMusicActionPacket.ACTION_SET_EMPTY_BEHAVIOR -> {
                EmptyServerBehavior b = EmptyServerBehavior.fromName(songName);
                if (b != null) {
                    emptyBehavior = b;
                    NetworkHandler.sendLocalS2C(new S2CEmptyBehaviorPacket(b));
                }
            }
            default -> {}
        }
    }

    public boolean playMusic(String query) {
        if (!active || musicLibrary == null) return false;
        File file = musicLibrary.findSong(query);
        if (file == null) {
            musicLibrary.scan();
            file = musicLibrary.findSong(query);
        }
        if (file == null) return false;
        return playMusic(MusicLibrary.getSongName(file), file, 0, true);
    }

    private boolean playMusic(String name, File file, long offsetMs, boolean announce) {
        currentSong = name;
        currentFileName = file.getName();
        currentMd5 = computeMd5(file);
        currentFileSize = file.length();
        playing = true;
        paused = false;
        pendingSeekMs = -1;
        pausedAtMs = 0;
        playStartTime = System.currentTimeMillis() - Math.max(0, offsetMs);
        syncCounter = 0;
        if (!playQueue.contains(name)) {
            playQueue.clear();
            playQueue.addAll(musicLibrary.getSongNames());
            baseQueue.clear();
            baseQueue.addAll(playQueue);
            rebuildQueueForMode();
        } else {
            updateQueuePosition(name);
        }
        NetworkHandler.sendLocalS2C(new S2CPlayPacket(name, currentFileName,
                currentMd5, currentFileSize, Math.max(0, offsetMs)));
        if (announce) {
            SongTags tags = musicLibrary.getTags(name);
            message("§6♪ §e正在播放: §f" + tags.getDisplayTitle());
        }
        playCounts.merge(name, 1, Integer::sum);
        sendPlayCounts();
        sendList();
        return true;
    }

    public boolean playMusicWithQueue(String query, List<String> queue) {
        if (queue != null && !queue.isEmpty()) {
            Set<String> existing = new HashSet<>(musicLibrary.getSongNames());
            playQueue.clear();
            for (String s : queue) if (existing.contains(s)) playQueue.add(s);
            if (playQueue.isEmpty()) playQueue.addAll(musicLibrary.getSongNames());
            baseQueue.clear();
            baseQueue.addAll(playQueue);
        }
        boolean ok = playMusic(query);
        if (ok) rebuildQueueForMode();
        return ok;
    }

    public void stopMusic() {
        if (!active) return;
        playing = false;
        paused = false;
        currentSong = "";
        currentFileName = "";
        currentMd5 = "";
        currentFileSize = 0;
        NetworkHandler.sendLocalS2C(new S2CStopPacket());
        sendList();
    }

    public boolean togglePause() {
        if (!playing) return false;
        if (!paused) {
            pausedAtMs = elapsedMs();
            paused = true;
            NetworkHandler.sendLocalS2C(new S2CPausePacket(true, pausedAtMs));
        } else {
            paused = false;
            playStartTime = System.currentTimeMillis() - pausedAtMs;
            NetworkHandler.sendLocalS2C(new S2CPausePacket(false, pausedAtMs));
        }
        return true;
    }

    public void seekTo(long ms) {
        if (!playing) return;
        pendingSeekMs = Math.max(0, ms);
        pendingSeekAtMs = System.currentTimeMillis() + 120L;
    }

    public boolean playNext() {
        if (playQueue.isEmpty()) return false;
        if (queueIndex + 1 >= playQueue.size()) {
            if (playMode == PlayMode.SHUFFLE) Collections.shuffle(playQueue, random);
            queueIndex = -1;
        }
        queueIndex++;
        return playMusic(playQueue.get(Math.floorMod(queueIndex, playQueue.size())));
    }

    public boolean playPrevious() {
        if (playQueue.isEmpty()) return false;
        queueIndex = (queueIndex <= 0 ? playQueue.size() : queueIndex) - 1;
        return playMusic(playQueue.get(Math.floorMod(queueIndex, playQueue.size())));
    }

    public void onSongFinished(String song) {
        if (!active || !playing || !song.equals(currentSong)) return;
        if (playMode == PlayMode.LOOP_ONE) {
            playMusic(currentSong);
        } else {
            playNext();
        }
    }

    public void cyclePlayMode() {
        playMode = playMode.next();
        savePlayMode();
        rebuildQueueForMode();
        sendPlayMode();
        sendList();
        message("§6♪ §e播放模式: §f" + playMode.getDisplayName());
    }

    private void updateQueuePosition(String name) {
        for (int i = 0; i < playQueue.size(); i++) {
            if (playQueue.get(i).equalsIgnoreCase(name)) { queueIndex = i; return; }
        }
    }

    private void rebuildQueueForMode() {
        if (playMode == PlayMode.SHUFFLE && !playQueue.isEmpty()) {
            List<String> copy = new ArrayList<>(playQueue);
            Collections.shuffle(copy, random);
            if (!currentSong.isEmpty() && copy.remove(currentSong)) copy.add(0, currentSong);
            playQueue.clear();
            playQueue.addAll(copy);
        }
        updateQueuePosition(currentSong);
    }

    public boolean insertNextInQueue(String song) {
        if (!active || musicLibrary == null || song == null) return false;
        if (!musicLibrary.getSongNames().contains(song)) return false;
        if (playQueue.isEmpty()) {
            playQueue.addAll(musicLibrary.getSongNames());
            baseQueue.addAll(playQueue);
            updateQueuePosition(currentSong);
        }
        playQueue.removeIf(s -> s.equalsIgnoreCase(song) && !s.equalsIgnoreCase(currentSong));
        int at = queueIndex >= 0 ? Math.min(queueIndex + 1, playQueue.size()) : playQueue.size();
        playQueue.add(at, song);
        sendList();
        return true;
    }

    public boolean removeFromQueue(String song) {
        if (song == null) return false;
        boolean current = song.equalsIgnoreCase(currentSong);
        int old = queueIndex;
        boolean removed = playQueue.removeIf(s -> s.equalsIgnoreCase(song));
        baseQueue.removeIf(s -> s.equalsIgnoreCase(song));
        if (!removed) return false;
        if (current) {
            if (playQueue.isEmpty()) stopMusic();
            else { queueIndex = Math.max(-1, Math.min(old - 1, playQueue.size() - 1)); playNext(); }
        } else updateQueuePosition(currentSong);
        sendList();
        return true;
    }

    public void tick() {
        if (!active || !playing) return;
        long now = System.currentTimeMillis();
        if (pendingSeekMs >= 0 && now >= pendingSeekAtMs) {
            long target = pendingSeekMs;
            pendingSeekMs = -1;
            paused = false;
            playStartTime = now - target;
            NetworkHandler.sendLocalS2C(new S2CPlayPacket(currentSong, currentFileName,
                    currentMd5, currentFileSize, target));
        }
        if (++syncCounter >= 10) {
            syncCounter = 0;
            NetworkHandler.sendLocalS2C(new S2CPlaybackSyncPacket(currentSong, elapsedMs(), paused));
        }
    }

    private long elapsedMs() {
        return paused ? pausedAtMs : Math.max(0, System.currentTimeMillis() - playStartTime);
    }

    // ==================== 歌单 ====================
    public void handlePlaylistAction(byte action, String id, String value, List<String> songs) {
        if (!active || playlistLibrary == null) return;
        try {
            switch (action) {
                case C2SPlaylistActionPacket.ACTION_CREATE -> {
                    playlistLibrary.create(value);
                    message("§6♪ §a歌单已创建");
                }
                case C2SPlaylistActionPacket.ACTION_RENAME -> {
                    playlistLibrary.rename(id, value);
                    message("§6♪ §a歌单已重命名");
                }
                case C2SPlaylistActionPacket.ACTION_DELETE -> {
                    playlistLibrary.delete(id);
                    message("§6♪ §a歌单已删除");
                }
                case C2SPlaylistActionPacket.ACTION_ADD_SONG -> {
                    playlistLibrary.addSong(id, value);
                    message("§6♪ §a已添加到歌单");
                }
                case C2SPlaylistActionPacket.ACTION_ADD_SONGS -> {
                    playlistLibrary.addSongs(id, songs == null ? List.of() : songs);
                    message("§6♪ §a已添加所选歌曲");
                }
                case C2SPlaylistActionPacket.ACTION_REMOVE_SONG -> {
                    playlistLibrary.removeSong(id, value);
                    message("§6♪ §a已从歌单移除");
                }
                case C2SPlaylistActionPacket.ACTION_PLAY,
                     C2SPlaylistActionPacket.ACTION_PLAY_SONG -> playPlaylist(id, value);
                default -> {}
            }
        } catch (IllegalArgumentException e) {
            message("§c[一起听] " + e.getMessage());
        }
        sendPlaylists();
        sendList();
    }

    public void playPlaylist(String id, String songQuery) {
        Playlist playlist = playlistLibrary == null ? null : playlistLibrary.getById(id);
        if (playlist == null || playlist.isEmpty()) return;
        Set<String> existing = new HashSet<>(musicLibrary.getSongNames());
        List<String> list = new ArrayList<>();
        for (String s : playlist.getSongs()) if (existing.contains(s)) list.add(s);
        if (list.isEmpty()) return;
        String target = songQuery == null || songQuery.isEmpty() ? list.get(0)
                : (list.contains(songQuery) ? songQuery : list.get(0));
        playMusicWithQueue(target, list);
    }

    // ==================== 标签编辑/删除/上传 ====================
    public void handleTagEdit(String song, String title, String artist, String album,
                              String lyrics, byte[] cover, String coverMime) {
        if (!active || musicLibrary == null) return;
        File file = musicLibrary.getSongFile(song);
        if (file == null || !file.isFile()) return;
        TagEditData data = new TagEditData(title, artist, album, lyrics, cover, coverMime, "client");
        AudioTagWriter.write(file, data);
        AudioTagWriter.deleteLrcForEditor(file);
        musicLibrary.scan();
        handleRequestSongInfo(song);
        sendList();
    }

    public void handleDelete(String song) {
        if (!active || musicLibrary == null) return;
        File file = musicLibrary.getSongFile(song);
        if (file == null || !file.isFile()) return;
        if (song.equals(currentSong)) stopMusic();
        if (!file.delete()) return;
        playQueue.removeIf(song::equals);
        baseQueue.removeIf(song::equals);
        if (playlistLibrary != null) {
            for (Playlist p : playlistLibrary.getAll()) playlistLibrary.removeSong(p.getId(), song);
        }
        musicLibrary.scan();
        sendPlaylists();
        sendList();
        message("§6♪ §c已删除歌曲: §f" + song);
    }

    public void handleUpload(String fileName, int chunkIndex, int totalChunks,
                             byte[] data, boolean lastChunk) {
        if (!active || musicLibrary == null) return;
        try {
            UploadState state = uploads.get(fileName);
            if (state == null) {
                File tmp = new File(songsDir, "." + fileName + ".upload");
                state = new UploadState();
                state.temp = tmp;
                state.out = new FileOutputStream(tmp);
                uploads.put(fileName, state);
            }
            if (data != null && data.length > 0) state.out.write(data);
            if (lastChunk) {
                state.out.close();
                File target = new File(songsDir, fileName);
                if (!state.temp.renameTo(target)) {
                    Files.copy(state.temp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    state.temp.delete();
                }
                uploads.remove(fileName);
                musicLibrary.scan();
                NetworkHandler.sendLocalS2C(new S2CUploadResultPacket(true, fileName, "上传完成"));
                sendList();
            }
        } catch (Exception e) {
            UploadState state = uploads.remove(fileName);
            if (state != null) {
                try { if (state.out != null) state.out.close(); } catch (IOException ignored) {}
                if (state.temp != null) state.temp.delete();
            }
            NetworkHandler.sendLocalS2C(new S2CUploadResultPacket(false, fileName,
                    e.getMessage() == null ? "上传失败" : e.getMessage()));
        }
    }

    // ==================== 辅助 ====================
    private String computeMd5(File file) {
        String path = file.getAbsolutePath();
        long mod = file.lastModified();
        String cached = md5Cache.get(path);
        if (cached != null && cached.startsWith(mod + ":")) return cached.substring(cached.indexOf(':') + 1);
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            try (InputStream in = new FileInputStream(file)) {
                byte[] buffer = new byte[8192];
                int n;
                while ((n = in.read(buffer)) != -1) md.update(buffer, 0, n);
            }
            byte[] digest = md.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            String result = sb.toString();
            md5Cache.put(path, mod + ":" + result);
            return result;
        } catch (Exception e) {
            return String.valueOf(mod);
        }
    }

    private byte[] scaleImageToJpeg(byte[] bytes, int maxPx) throws IOException {
        BufferedImage src = ImageIO.read(new ByteArrayInputStream(bytes));
        if (src == null) return null;
        double scale = Math.min(1.0, (double) maxPx / Math.max(src.getWidth(), src.getHeight()));
        int nw = Math.max(1, (int) (src.getWidth() * scale));
        int nh = Math.max(1, (int) (src.getHeight() * scale));
        BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src, 0, 0, nw, nh, null);
        g.dispose();
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        ImageIO.write(out, "jpg", bos);
        return bos.toByteArray();
    }

    private String readLrcFile(File songFile) {
        String name = songFile.getName();
        int dot = name.lastIndexOf('.');
        File lrc = new File(songFile.getParentFile(), (dot > 0 ? name.substring(0, dot) : name) + ".lrc");
        if (!lrc.isFile()) return null;
        try {
            String text = new String(Files.readAllBytes(lrc.toPath()), StandardCharsets.UTF_8);
            if (text.startsWith("\uFEFF")) text = text.substring(1);
            return text;
        } catch (Exception e) { return null; }
    }

    private byte[] readExternalCover(File songFile) {
        String base = MusicLibrary.getSongName(songFile);
        File dir = songFile.getParentFile();
        if (dir == null) return null;
        for (String n : new String[]{base + ".jpg", base + ".png", base + ".jpeg",
                "cover.jpg", "cover.png", "folder.jpg", "folder.png"}) {
            File f = new File(dir, n);
            if (f.isFile()) {
                try { return Files.readAllBytes(f.toPath()); } catch (Exception ignored) {}
            }
        }
        return null;
    }
}
