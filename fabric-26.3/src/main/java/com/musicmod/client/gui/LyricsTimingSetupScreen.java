package com.musicmod.client.gui;

import com.musicmod.client.tags.TagEditorScreen;
import com.musicmod.i18n.Lang;
import com.musicmod.compat.LegacyScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.io.File;
import java.util.List;
import java.util.function.Consumer;

/** 打轴第一步：确认并编辑当前歌曲的歌词。 */
public class LyricsTimingSetupScreen extends LegacyScreen {
    private final TagEditorScreen parent;
    private final File audioFile;
    private final String songTitle;
    private final Consumer<String> onFinished;
    private ThemedMultiLineEditBox lyricsBox;
    private String initialLyrics;
    private String status = "";
    private int panelW = 700;
    private int panelH = 500;

    public LyricsTimingSetupScreen(TagEditorScreen parent, File audioFile, String songTitle,
                                   String lyrics, Consumer<String> onFinished) {
        super(Component.literal(Lang.tr("打轴")));
        this.parent = parent;
        this.audioFile = audioFile;
        this.songTitle = songTitle == null ? "" : songTitle;
        // 打轴确认界面只保留歌词正文，不带原有的 LRC 时间轴。
        this.initialLyrics = String.join("\n", LyricsTimingUtil.recognizeLines(lyrics == null ? "" : lyrics));
        this.onFinished = onFinished;
    }

    private int left() { return (this.width - panelW) / 2; }
    private int top() { return (this.height - panelH) / 2; }

    @Override
    protected void init() {
        int margin = Math.max(6, Math.min(20, Math.min(this.width, this.height) / 40));
        panelW = Math.min(720, Math.max(240, this.width - margin * 2));
        panelH = Math.min(520, Math.max(240, this.height - margin * 2));
        int x = left();
        int y = top();

        int boxTop = y + 48;
        int boxBottom = y + panelH - 58;
        lyricsBox = new ThemedMultiLineEditBox(this.font, x + 24, boxTop,
                panelW - 48, Math.max(40, boxBottom - boxTop),
                Component.literal(Lang.tr("歌词，可留空")));
        lyricsBox.setCharacterLimit(10_000_000);
        lyricsBox.setValue(initialLyrics);
        addRenderableWidget(lyricsBox);

        int bw = Math.min(96, Math.max(56, panelW / 5));
        int by = y + panelH - 28;
        int bx = x + panelW - 24 - bw * 2 - 10;
        addRenderableWidget(new CardButton(bx, by, bw, 18,
                Component.literal(Lang.tr("确认")), b -> confirm()));
        addRenderableWidget(new CardButton(bx + bw + 10, by, bw, 18,
                Component.literal(Lang.tr("取消")), b -> onClose()));
    }

    private void confirm() {
        if (lyricsBox == null) return;
        List<String> lines = LyricsTimingUtil.recognizeLines(lyricsBox.getValue());
        if (lines.isEmpty()) {
            status = Lang.tr("请先输入歌词");
            return;
        }
        if (audioFile == null || !audioFile.isFile()) {
            status = Lang.tr("找不到本地音频文件，无法打轴");
            return;
        }
        initialLyrics = String.join("\n", lines);
        Minecraft.getInstance().setScreenAndShow(
                new LyricsTimingScreen(parent, audioFile, songTitle, lines, onFinished));
    }

    @Override
    public void render(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        renderBackground(g);
        int x = left();
        int y = top();
        g.fill(x - 1, y - 1, x + panelW + 1, y + panelH + 1, Theme.c(0xFF4A4A60));
        g.fill(x, y, x + panelW, y + panelH, Theme.listBg());
        g.centeredText(font, this.title, this.width / 2, y + 13, Theme.c(0xFFFFFF));
        if (!songTitle.isBlank()) {
            g.text(font, font.plainSubstrByWidth(songTitle, panelW - 48),
                    x + 24, y + 30, Theme.rowMuted(), false);
        }
        super.render(g, mouseX, mouseY, partial);
        if (!status.isEmpty()) {
            g.text(font, font.plainSubstrByWidth(status, panelW - 48),
                    x + 24, y + panelH - 44, Theme.accent(), false);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreenAndShow(parent);
    }
}
