package com.musicmod.client.gui;

import com.musicmod.audio.AudioEngine;
import com.musicmod.audio.TagReader;
import com.musicmod.client.ClientMusicManager;
import com.musicmod.client.tags.TagEditorScreen;
import com.musicmod.config.MusicModConfig;
import com.musicmod.i18n.Lang;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;

import java.io.File;
import java.util.List;
import java.util.function.Consumer;

/** 打轴界面：本地试听当前歌曲并记录每句歌词的时间点。 */
public class LyricsTimingScreen extends BaseMusicScreen {
    private static final int KEY_SPACE = 32;
    private static final int KEY_ENTER = 257;
    private static final int KEY_KP_ENTER = 335;
    private static final int KEY_W = 87;
    private static final int KEY_S = 83;
    private static final int KEY_A = 65;
    private static final int KEY_D = 68;
    private static final int KEY_UP = 265;
    private static final int KEY_DOWN = 264;
    private static final int KEY_LEFT = 263;
    private static final int KEY_RIGHT = 262;
    private static final int KEY_Q = 81;
    private static final int KEY_E = 69;
    private static final int KEY_LEFT_SHIFT = 340;
    private static final int KEY_RIGHT_SHIFT = 344;
    private static final int ROW_HEIGHT = 18;

    private final TagEditorScreen parent;
    private final File audioFile;
    private final String songTitle;
    private final List<String> lines;
    private final long[] times;
    private final Consumer<String> onFinished;
    private final AudioEngine preview = new AudioEngine();

    private int selected;
    private long positionMs;
    private long durationMs = -1L;
    private boolean playing;
    private boolean paused;
    private boolean cleaned;
    private String status = "";
    private int panelW = 720;
    private int panelH = 500;
    private boolean gameAudioMuted;
    private final java.util.EnumMap<SoundSource, Double> savedGameVolumes =
            new java.util.EnumMap<>(SoundSource.class);
    private boolean draggingBar;
    private boolean dragWasPaused;
    private int barX;
    private int barY;
    private int barW;

    public LyricsTimingScreen(TagEditorScreen parent, File audioFile, String songTitle,
                              List<String> lines, Consumer<String> onFinished) {
        super(Component.literal(Lang.tr("打轴")));
        this.parent = parent;
        this.audioFile = audioFile;
        this.songTitle = songTitle == null ? "" : songTitle;
        this.lines = lines;
        this.times = new long[lines.size()];
        java.util.Arrays.fill(this.times, -1L);
        this.onFinished = onFinished;
    }

    private int left() { return (this.width - panelW) / 2; }
    private int top() { return (this.height - panelH) / 2; }

    @Override
    protected void init() {
        int margin = Math.max(6, Math.min(20, Math.min(this.width, this.height) / 40));
        panelW = Math.min(720, Math.max(300, this.width - margin * 2));
        panelH = Math.min(520, Math.max(260, this.height - margin * 2));

        try {
            long tagDuration = TagReader.read(audioFile).durationMs;
            if (tagDuration > 0) durationMs = tagDuration;
        } catch (Throwable ignored) {}

        preview.setListener(new AudioEngine.PlaybackListener() {
            @Override
            public void onPlaybackFinished(String songName) {
                Minecraft.getInstance().execute(() -> {
                    if (Minecraft.getInstance().screen != LyricsTimingScreen.this) return;
                    playing = false;
                    paused = false;
                    if (durationMs > 0) positionMs = durationMs;
                    status = Lang.tr("播放结束");
                });
            }

            @Override
            public void onPlaybackError(String songName, String error) {
                Minecraft.getInstance().execute(() -> {
                    if (Minecraft.getInstance().screen != LyricsTimingScreen.this) return;
                    playing = false;
                    paused = false;
                    status = error == null || error.isBlank() ? Lang.tr("播放失败") : error;
                });
            }
        });
        preview.setVolume(MusicModConfig.getClientVolume());
        ClientMusicManager.getInstance().setPreviewMuted(true);
        muteGameAudio();
        cleaned = false;

        int x = left();
        int y = top();
        int bw = Math.min(84, Math.max(52, panelW / 6));
        int by = y + panelH - 27;
        addRenderableWidget(new CardButton(x + panelW - 24 - bw * 2 - 10, by, bw, 18,
                Component.literal(Lang.tr("取消")), b -> onClose()));
        addRenderableWidget(new CardButton(x + panelW - 24 - bw, by, bw, 18,
                Component.literal(Lang.tr("完成")), b -> finish()));
    }

    private void updatePosition() {
        if (playing && preview.isPlaying() && !preview.isPaused()) {
            long p = preview.getCurrentPositionMs();
            if (p >= 0) positionMs = clampPosition(p);
            long d = preview.getSongDurationMs();
            if (d > 0) durationMs = d;
        }
    }

    private long clampPosition(long pos) {
        long p = Math.max(0L, pos);
        if (durationMs > 0) p = Math.min(p, durationMs);
        return p;
    }

    private long currentPosition() {
        updatePosition();
        return positionMs;
    }

    private float previewVolume() {
        return Math.max(0.0f, Math.min(1.0f, MusicModConfig.getClientVolume()));
    }

    private void togglePlay() {
        updatePosition();
        if (playing && preview.isPlaying()) {
            if (paused) {
                preview.setPaused(false);
                paused = false;
                status = Lang.tr("播放中");
            } else {
                positionMs = currentPosition();
                preview.setPaused(true);
                paused = true;
                status = Lang.tr("已暂停");
            }
            return;
        }
        if (durationMs > 0 && positionMs >= durationMs - 50L) positionMs = 0L;
        playing = true;
        paused = false;
        preview.play(audioFile, songTitle, positionMs, previewVolume());
        status = Lang.tr("播放中");
    }

    private void seek(long deltaMs) {
        updatePosition();
        boolean wasPaused = paused;
        long target = clampPosition(positionMs + deltaMs);
        positionMs = target;
        if (playing) {
            preview.play(audioFile, songTitle, target, previewVolume());
            if (wasPaused) {
                preview.setPaused(true);
                paused = true;
            } else {
                paused = false;
            }
        }
    }

    private void seekRelative(long direction) {
        seek(direction * MusicModConfig.getTimingSeekMs());
    }

    private boolean insideProgressBar(double mouseX, double mouseY) {
        return barW > 0 && mouseX >= barX - 4 && mouseX <= barX + barW + 4
                && mouseY >= barY - 8 && mouseY <= barY + 12;
    }

    private void setPositionFromMouse(double mouseX) {
        if (durationMs <= 0) return;
        double ratio = (mouseX - barX) / (double) Math.max(1, barW);
        ratio = Math.max(0.0D, Math.min(1.0D, ratio));
        positionMs = clampPosition(Math.round(ratio * durationMs));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && durationMs > 0 && insideProgressBar(mouseX, mouseY)) {
            updatePosition();
            dragWasPaused = paused;
            if (playing && !preview.isPaused()) preview.setPaused(true);
            draggingBar = true;
            setPositionFromMouse(mouseX);
            status = Lang.tr("调整进度");
            return true;
        }
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button == 0) {
            recordTime();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingBar && button == 0) {
            setPositionFromMouse(mouseX);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingBar && button == 0) {
            draggingBar = false;
            setPositionFromMouse(mouseX);
            if (playing) {
                preview.play(audioFile, songTitle, positionMs, previewVolume());
                if (dragWasPaused) {
                    preview.setPaused(true);
                    paused = true;
                    status = Lang.tr("已暂停");
                } else {
                    paused = false;
                    status = Lang.tr("播放中");
                }
            }
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void selectLine(int index) {
        if (lines.isEmpty()) return;
        selected = Math.max(0, Math.min(lines.size() - 1, index));
    }

    private void recordTime() {
        if (lines.isEmpty()) return;
        updatePosition();
        times[selected] = currentPosition();
        status = Lang.tr("已记录") + " " + LyricsTimingUtil.formatTime(times[selected]);
        if (selected < lines.size() - 1) selected++;
    }

    private void finish() {
        boolean anyTimed = false;
        for (long t : times) {
            if (t >= 0L) {
                anyTimed = true;
                break;
            }
        }
        if (!anyTimed) {
            status = Lang.tr("至少为一句歌词打轴");
            return;
        }
        int untimed = 0;
        for (long t : times) if (t < 0L) untimed++;
        if (untimed > 0) {
            status = Lang.tr("还有未打轴的歌词，已保留为纯文本");
        }
        String lrc = LyricsTimingUtil.toLrc(lines, times);
        if (onFinished != null) onFinished.accept(lrc);
        Minecraft.getInstance().setScreen(parent);
    }

    private void cleanup() {
        if (cleaned) return;
        cleaned = true;
        restoreGameAudio();
        ClientMusicManager.getInstance().setPreviewMuted(false);
        Thread stopThread = new Thread(preview::stop, "MusicMod-TimingPreviewStop");
        stopThread.setDaemon(true);
        stopThread.start();
    }

    private void muteGameAudio() {
        if (gameAudioMuted || Minecraft.getInstance() == null) return;
        gameAudioMuted = true;
        savedGameVolumes.clear();
        var options = Minecraft.getInstance().options;
        for (SoundSource source : SoundSource.values()) {
            if (source == SoundSource.MASTER || source == SoundSource.VOICE) continue;
            var option = options.getSoundSourceOptionInstance(source);
            if (option != null) {
                savedGameVolumes.put(source, option.get());
                option.set(0.0D);
            }
        }
    }

    private void restoreGameAudio() {
        if (!gameAudioMuted) return;
        gameAudioMuted = false;
        if (Minecraft.getInstance() != null) {
            var options = Minecraft.getInstance().options;
            for (var entry : savedGameVolumes.entrySet()) {
                var option = options.getSoundSourceOptionInstance(entry.getKey());
                if (option != null) option.set(entry.getValue());
            }
        }
        savedGameVolumes.clear();
    }

    @Override
    public void tick() {
        super.tick();
        updatePosition();
        if (playing && paused) {
            long d = preview.getSongDurationMs();
            if (d > 0) durationMs = d;
        }
        if (playing && !preview.isPlaying() && !preview.isPaused()) {
            playing = false;
            paused = false;
            if (durationMs > 0) positionMs = durationMs;
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == KEY_SPACE) {
            togglePlay();
            return true;
        }
        if (keyCode == KEY_ENTER || keyCode == KEY_KP_ENTER
                || keyCode == KEY_Q || keyCode == KEY_E
                || keyCode == KEY_LEFT_SHIFT || keyCode == KEY_RIGHT_SHIFT) {
            recordTime();
            return true;
        }
        if (keyCode == KEY_W || keyCode == KEY_UP) {
            selectLine(selected - 1);
            return true;
        }
        if (keyCode == KEY_S || keyCode == KEY_DOWN) {
            selectLine(selected + 1);
            return true;
        }
        if (keyCode == KEY_A || keyCode == KEY_LEFT) {
            seekRelative(-1L);
            return true;
        }
        if (keyCode == KEY_D || keyCode == KEY_RIGHT) {
            seekRelative(1L);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g, mouseX, mouseY, partial);
        int x = left();
        int y = top();
        g.fill(x - 1, y - 1, x + panelW + 1, y + panelH + 1, Theme.c(0xFF4A4A60));
        g.fill(x, y, x + panelW, y + panelH, Theme.listBg());
        g.drawString(font, this.title, x + 24, y + 13, Theme.c(0xFFFFFF), false);
        if (!songTitle.isBlank()) {
            g.drawString(font, font.plainSubstrByWidth(songTitle, panelW / 2),
                    x + 24, y + 30, Theme.rowMuted(), false);
        }
        String timeText = LyricsTimingUtil.formatTime(currentPosition());
        if (durationMs > 0) timeText += " / " + LyricsTimingUtil.formatTime(durationMs);
        g.drawString(font, timeText, x + panelW - 24 - font.width(timeText),
                y + 30, Theme.rowPrimary(), false);

        int listX = x + 16;
        int listY = y + 46;
        int listW = panelW - 32;
        int listBottom = y + panelH - 64;
        int visibleRows = Math.max(1, (listBottom - listY) / ROW_HEIGHT);
        int maxScroll = Math.max(0, lines.size() - visibleRows);
        int scroll = Math.max(0, Math.min(maxScroll, selected - visibleRows / 2));
        for (int row = 0; row < visibleRows; row++) {
            int i = scroll + row;
            if (i >= lines.size()) break;
            int ry = listY + row * ROW_HEIGHT;
            if (i == selected) {
                g.fill(listX - 2, ry - 1, listX + listW + 2, ry + ROW_HEIGHT - 1,
                        Theme.selectionBg());
                g.fill(listX - 2, ry - 1, listX, ry + ROW_HEIGHT - 1, Theme.selection());
            }
            String time = times[i] >= 0L
                    ? LyricsTimingUtil.formatTime(times[i]) : "--:--.---";
            g.drawString(font, time, listX + 6, ry + 4,
                    i == selected ? Theme.accent() : Theme.rowMuted(), false);
            int textX = listX + 86;
            g.drawString(font, font.plainSubstrByWidth(lines.get(i), Math.max(8, listX + listW - textX)),
                    textX, ry + 4, i == selected ? Theme.rowPrimary() : Theme.rowSecondary(), false);
        }

        barX = x + 24;
        barY = y + panelH - 58;
        barW = panelW - 48;
        g.fill(barX, barY, barX + barW, barY + 4, Theme.c(0x60333350));
        if (durationMs > 0) {
            int fillW = (int) Math.round(barW * Math.max(0.0, Math.min(1.0,
                    (double) currentPosition() / (double) durationMs)));
            if (fillW > 0) g.fill(barX, barY, barX + fillW, barY + 4, Theme.accent());
            int thumbW = 4;
            int thumbX = Math.max(barX, Math.min(barX + barW - thumbW, barX + fillW - thumbW / 2));
            g.fill(thumbX, barY - 3, thumbX + thumbW, barY + 7, Theme.accent());
        }
        String hint = Lang.tr("空格 播放/暂停  Enter/Shift/Q/E/左键 打点  W/S 或 ↑↓ 切句  A/D 或 ←→ 进度");
        g.drawString(font, font.plainSubstrByWidth(hint, panelW - 48),
                x + 24, y + panelH - 48, Theme.rowMuted(), false);
        if (!status.isEmpty()) {
            g.drawString(font, font.plainSubstrByWidth(status, panelW - 48),
                    x + 24, y + panelH - 38, Theme.accent(), false);
        }
        super.render(g, mouseX, mouseY, partial);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public void removed() {
        cleanup();
        super.removed();
    }
}
