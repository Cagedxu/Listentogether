package com.musicmod.client;

import com.musicmod.MusicMod;
import com.musicmod.client.gui.LyricsParser;
import com.musicmod.config.MusicModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import com.musicmod.compat.Dist;
import com.musicmod.compat.OnlyIn;

import java.util.List;

/**
 * 客户端事件处理器。
 * 负责客户端初始化、HUD渲染、按键打开播放器界面、断开连接时清理资源。
 */
@OnlyIn(Dist.CLIENT)
public class ClientEventHandler {

    private static long lastActivityMs = 0L;
    private static double lastActivityX = Double.NaN;
    private static double lastActivityY = Double.NaN;
    private static double lastActivityZ = Double.NaN;
    private static float lastActivityYaw = Float.NaN;
    private static float lastActivityPitch = Float.NaN;
    private static int backendProbeTicks = -1;

    /** 玩家有移动/视角变化时重置挂机计时。 */
    public static void markActivity() {
        lastActivityMs = System.currentTimeMillis();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            lastActivityX = mc.player.getX();
            lastActivityY = mc.player.getY();
            lastActivityZ = mc.player.getZ();
            lastActivityYaw = mc.player.getYRot();
            lastActivityPitch = mc.player.getXRot();
        }
    }

    public static void onClientPlayerLoggedIn() {
        // 初始化客户端管理器
        ClientMusicManager.getInstance().init();
        backendProbeTicks = 30;
        MusicMod.LOGGER.info("一起听 client initialized");
    }

    public static void onClientPlayerLoggedOut() {
        SmtcController.shutdown();
        lastActivityMs = 0L;
        lastActivityX = lastActivityY = lastActivityZ = Double.NaN;
        lastActivityYaw = lastActivityPitch = Float.NaN;
        // 断开连接时停止播放并清理标签/封面/歌词缓存
        backendProbeTicks = -1;
        com.musicmod.server.LocalMusicServer.getInstance().deactivate();
        ClientMusicManager.getInstance().stopAsync();
        ClientTagStore.getInstance().clear();
        ClientPlaylists.getInstance().clear();
        WorldLyricsRenderer.reset();
        lyricsCacheSong = "";
        lyricsCacheText = null;
        lyricsCacheLines = null;
        MusicMod.LOGGER.info("一起听 client stopped playback on disconnect");
    }

    /**
     * 按键监听：M 键打开播放器界面（按配置风格路由）
     */
    public static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (backendProbeTicks > 0 && --backendProbeTicks == 0) {
            if (ClientLocalRouter.serverHasMod()) {
                com.musicmod.server.LocalMusicServer.getInstance().deactivate();
            } else {
                com.musicmod.server.LocalMusicServer.getInstance().activate(mc.gameDirectory.toPath());
            }
        }
        com.musicmod.server.LocalMusicServer.getInstance().tick();

        long now = System.currentTimeMillis();
        if (lastActivityMs == 0L) markActivity();
        double moved = Double.isNaN(lastActivityX) ? 0.0
                : Math.abs(mc.player.getX() - lastActivityX)
                + Math.abs(mc.player.getY() - lastActivityY)
                + Math.abs(mc.player.getZ() - lastActivityZ);
        if (moved > 0.02D) markActivity();

        float yaw = mc.player.getYRot();
        float pitch = mc.player.getXRot();
        if (Float.isNaN(lastActivityYaw)) {
            lastActivityYaw = yaw;
            lastActivityPitch = pitch;
        } else if (Math.abs(net.minecraft.util.Mth.wrapDegrees(yaw - lastActivityYaw)) > 0.15F
                || Math.abs(pitch - lastActivityPitch) > 0.15F) {
            markActivity();
        }

        while (ModKeyBindings.IMMERSIVE.consumeClick()) {
            if (mc.screen instanceof com.musicmod.client.gui.ImmersiveScreen) {
                mc.setScreen(null);
            } else if (mc.screen == null) {
                mc.setScreen(new com.musicmod.client.gui.ImmersiveScreen());
            }
        }
        if (MusicModConfig.isImmersiveAutoEnabled()
                && mc.screen == null
                && ClientMusicManager.getInstance().isPlaying()
                && now - lastActivityMs >= 120_000L) {
            lastActivityMs = now;
            mc.setScreen(new com.musicmod.client.gui.ImmersiveScreen());
        }

        var engine = ClientMusicManager.getInstance().getAudioEngine();
        boolean underwater = MusicModConfig.isUnderwaterSoundEnabled()
                && mc.player.isEyeInFluid(net.minecraft.tags.FluidTags.WATER);
        VolumeKeyHook.start();
        if (++smtcTickCounter >= 20) {
            smtcTickCounter = 0;
            SmtcController.tick();
        }
        if (mc.isPaused() && mc.getSingleplayerServer() != null) {
            com.musicmod.server.MusicServerManager.getInstance().tick();
        }
        while (ModKeyBindings.OPEN_PLAYER.consumeClick()) {
            if (mc.screen instanceof com.musicmod.client.gui.MusicAppScreen) {
                mc.setScreen(null);
            } else if (mc.screen == null) {
                mc.setScreen(new com.musicmod.client.gui.MusicAppScreen());
            }
        }
        while (ModKeyBindings.CYCLE_PLAY_MODE.consumeClick()) {
            com.musicmod.network.packet.C2SMusicActionPacket pkt =
                    new com.musicmod.network.packet.C2SMusicActionPacket(
                            com.musicmod.network.packet.C2SMusicActionPacket.ACTION_PLAY_MODE, "");
            com.musicmod.network.NetworkHandler.sendToServer(pkt);
        }
        if (mc.screen == null) {
            while (ModKeyBindings.PREV_TRACK.consumeClick()) {
                com.musicmod.network.NetworkHandler.sendToServer(
                        new com.musicmod.network.packet.C2SMusicActionPacket(
                                com.musicmod.network.packet.C2SMusicActionPacket.ACTION_PREV, ""));
            }
            while (ModKeyBindings.NEXT_TRACK.consumeClick()) {
                com.musicmod.network.NetworkHandler.sendToServer(
                        new com.musicmod.network.packet.C2SMusicActionPacket(
                                com.musicmod.network.packet.C2SMusicActionPacket.ACTION_NEXT, ""));
            }
            boolean back = false, forward = false;
            while (ModKeyBindings.SEEK_BACK.consumeClick()) back = true;
            while (ModKeyBindings.SEEK_FORWARD.consumeClick()) forward = true;
            if (back || forward) {
                if (ClientMusicManager.getInstance().isBuffering()) {
                    mc.player.displayClientMessage(Component.literal(
                            com.musicmod.i18n.Lang.tr("§e歌曲缓冲中，暂时不能调整进度")), true);
                    return;
                }
                com.musicmod.audio.AudioEngine ae =
                        ClientMusicManager.getInstance().getAudioEngine();
                long pos = Math.max(0L, ae.getCurrentPositionMs() + (forward ? 5000L : -5000L));
                long dur = ae.getSongDurationMs();
                if (dur > 0) pos = Math.min(pos, dur);
                com.musicmod.network.NetworkHandler.sendToServer(
                        new com.musicmod.network.packet.C2SMusicActionPacket(
                                com.musicmod.network.packet.C2SMusicActionPacket.ACTION_SEEK, "", pos));
            }
        }
    }

    // ==================== HUD 歌词缓存 ====================
    private static int smtcTickCounter = 0;

    private static String hudLyricAnimText = "";
    private static long hudLyricAnimStartNs = 0L;

    private static String lyricsCacheSong = "";
    private static String lyricsCacheText = null;
    private static List<LyricsParser.Line> lyricsCacheLines = null;

    /**
     * 0.29.0：根据配置计算 HUD 显示位置（左上/右上/左下/右下/物品栏上方/顶部中央）。
     * @return [0]=x, [1]=y
     */
    private static int[] hudPos(int width, int height, int screenW, int screenH) {
        MusicModConfig.HudPosition pos = MusicModConfig.getHudPosition();
        int x, y;
        switch (pos) {
            case TOP_RIGHT:    x = screenW - width - 4;   y = 4; break;
            case BOTTOM_LEFT:  x = 4;                     y = screenH - height - 4; break;
            case BOTTOM_RIGHT: x = screenW - width - 4;   y = screenH - height - 4; break;
            case TOP_CENTER:   x = (screenW - width) / 2; y = 4; break;
            default:           x = 4;                     y = 4; break;
        }
        return new int[]{Math.max(0, x), Math.max(0, y)};
    }

    /**
     * HUD 渲染：显示当前播放信息（位置由配置决定，默认左上角）。
     * 模式由配置决定：LYRICS=当前歌词行（无歌词回退歌名），SONG_NAME=歌名，OFF=不显示。
     */
    public static void onRenderGui(GuiGraphics guiGraphics) {
        if (Minecraft.getInstance().screen instanceof com.musicmod.client.gui.ImmersiveScreen) return;
        ClientMusicManager manager = ClientMusicManager.getInstance();
        if (!manager.isPlaying()) return;

        MusicModConfig.HudMode hudMode = MusicModConfig.getHudMode();
        if (hudMode == MusicModConfig.HudMode.OFF) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;

        // 0.28.0：卡片模式——封面 + 歌名 + 作者 + 当前歌词行，独立布局
        if (hudMode == MusicModConfig.HudMode.CARD) {
            int maxW = (int) (mc.getWindow().getGuiScaledWidth() * 0.6);
            renderHudCard(guiGraphics, mc, manager, maxW);
            return;
        }

        String displayText;
        String transText = null; // 翻译行（仅歌词模式、配置开启且有翻译时）
        boolean isLyricsLine = false;
        if (hudMode == MusicModConfig.HudMode.LYRICS) {
            String[] lyrics = getLyricsLine(manager);
            if (lyrics != null) {
                displayText = lyrics[0];
                transText = lyrics[1];
                isLyricsLine = true;
            } else {
                displayText = getSongNameText(manager);
            }
        } else {
            displayText = getSongNameText(manager);
        }

        // 限制 HUD 宽度不超过屏幕的 60%，超长截断
        int maxWidth = (int) (mc.getWindow().getGuiScaledWidth() * 0.6);
        // 音符图标（仅歌词行模式且配置开启时在左侧独立绘制，原文/译文从同一位置开始保证对齐）
        int noteW = 0;
        String drawn = displayText;
        if (mc.font.width(drawn) > maxWidth) {
            while (!drawn.isEmpty() && mc.font.width(drawn + "…") > maxWidth) {
                drawn = drawn.substring(0, drawn.length() - 1);
            }
            drawn = drawn + "…";
        }
        // 翻译行截断
        String drawnTrans = null;
        if (transText != null && !transText.isEmpty()) {
            drawnTrans = transText;
            if (mc.font.width(drawnTrans) > maxWidth) {
                while (!drawnTrans.isEmpty() && mc.font.width(drawnTrans + "…") > maxWidth) {
                    drawnTrans = drawnTrans.substring(0, drawnTrans.length() - 1);
                }
                drawnTrans = drawnTrans + "…";
            }
        }
        // 0.25.0：翻译位置——AFTER = 原文后方同一行，BELOW = 原文下方
        boolean transAfter = isLyricsLine && drawnTrans != null
                && MusicModConfig.getHudLyricsTransPos() == MusicModConfig.LyricsTransPos.AFTER;
        String combined = null;
        if (transAfter) {
            combined = drawn + " " + drawnTrans;
            if (mc.font.width(combined) > maxWidth) {
                while (!combined.isEmpty() && mc.font.width(combined + "…") > maxWidth) {
                    combined = combined.substring(0, combined.length() - 1);
                }
                combined = combined + "…";
            }
        }
        int width;
        int height;
        if (transAfter) {
            width = mc.font.width(combined) + 8 + noteW;
            height = 14;
        } else {
            width = mc.font.width(drawn) + 8 + noteW;
            if (isLyricsLine) width = Math.max(width, 80); // 歌词框最小宽度（空白时保持可见）
            height = 14;
            if (drawnTrans != null) {
                width = Math.max(width, mc.font.width(drawnTrans) + 8 + noteW);
                height = 26;
            }
        }
        // 0.29.0：根据配置计算 HUD 位置（默认左上角）
        int[] pos = hudPos(width, height,
                mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
        int x = pos[0];
        int y = pos[1];
        guiGraphics.fill(x, y, x + width, y + height, 0x80000000);
        int textX = x + 4;
        if (transAfter) {
            // 翻译在原文后方同一行
            if (MusicModConfig.getHudLyricsAlign() == MusicModConfig.HudLyricsAlign.CENTER) {
                int centerX = textX + (width - 8 - noteW) / 2;
                guiGraphics.drawCenteredString(mc.font, combined, centerX, y + 3, 0xFFFFFF);
            } else {
                guiGraphics.drawString(mc.font, combined, textX, y + 3, 0xFFFFFF);
            }
        } else if (isLyricsLine && MusicModConfig.getHudLyricsAlign() == MusicModConfig.HudLyricsAlign.CENTER) {
            // 中心对称：原文与译文以文本区中心轴居中
            int centerX = textX + (width - 8 - noteW) / 2;
            guiGraphics.drawCenteredString(mc.font, drawn, centerX, y + 3, 0xFFFFFF);
            if (drawnTrans != null) {
                guiGraphics.drawCenteredString(mc.font, drawnTrans, centerX, y + 15, 0xAAAAAA);
            }
        } else {
            // 从左往右：原文与译文左对齐
            guiGraphics.drawString(mc.font, drawn, textX, y + 3, 0xFFFFFF);
            if (drawnTrans != null) {
                guiGraphics.drawString(mc.font, drawnTrans, textX, y + 15, 0xAAAAAA);
            }
        }
    }

    /**
     * 0.28.0：HUD 卡片模式——显示封面 + 歌名 + 作者 + 当前歌词行（位置由配置决定）。
     * 0.28.3：删除歌名前播放符号；封面与卡片同高完全盖住背景；歌词与歌名拉开距离。
     * 0.29.0：卡片整体缩小（封面 48→40）；支持六种显示位置。
     */
    private static void renderHudCard(GuiGraphics g, Minecraft mc, ClientMusicManager manager, int maxWidth) {
        Font font = mc.font;
        String song = manager.getCurrentSong();
        ClientTagStore tags = ClientTagStore.getInstance();
        // 请求详情（封面+歌词），自带去重
        tags.requestSongInfo(song);

        // 0.29.0：卡片整体缩小，封面 48→40，与卡片同高，完全盖住背景
        int coverSize = 40;
        ResourceLocation cover = CoverTextureManager.get(song);
        int[] srcSize = CoverTextureManager.getSize(song);

        // 0.28.3：歌名 - 歌手 同一行，删除播放符号
        String title = tags.displayTitle(song);
        String artist = tags.artist(song);
        String titleLine = "§f" + title;
        if (!artist.isEmpty()) {
            titleLine += " §7- " + artist;
        }

        // 歌词行（含翻译）
        String[] lyrics = getLyricsLine(manager);
        String lyricsText = null;
        String transText = null;
        if (lyrics != null) {
            lyricsText = lyrics[0];
            transText = lyrics[1];
        }

        int maxTextW = Math.max(20, maxWidth - coverSize - 16);
        String drawnTitleLine = truncateHud(font, titleLine, maxTextW);
        String drawnLyrics = (lyricsText != null && !lyricsText.trim().isEmpty())
                ? truncateHud(font, lyricsText, maxTextW) : null;
        String drawnTrans = (transText != null && !transText.isEmpty())
                ? truncateHud(font, transText, maxTextW) : null;

        // 卡片尺寸：高度=封面高度，封面完全盖住背景
        int contentW = coverSize + 8 + font.width(drawnTitleLine);
        if (drawnLyrics != null) contentW = Math.max(contentW, coverSize + 8 + font.width(drawnLyrics));
        if (drawnTrans != null) contentW = Math.max(contentW, coverSize + 8 + font.width(drawnTrans));
        int width = contentW + 4;
        int height = coverSize;

        // 0.29.0：根据配置计算卡片位置（默认左上角）
        int[] pos = hudPos(width, height,
                mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
        int x = pos[0], y = pos[1];
        int textX = x + coverSize + 8;

        // 背景
        g.fill(x, y, x + width, y + height, 0x80000000);

        // 封面（与卡片同高，完全盖住左侧背景）
        if (cover != null && srcSize != null && srcSize.length >= 2
                && srcSize[0] > 0 && srcSize[1] > 0) {
            drawCoverScaledHud(g, cover, srcSize, x, y, coverSize);
        } else {
            g.fill(x, y, x + coverSize, y + coverSize, 0x802A2A3A);
            g.drawCenteredString(font, "♪", x + coverSize / 2 - 2, y + 16, 0x666666);
        }

        // 0.29.0：歌名 - 歌手 同一行；无歌词时保持原位（y + 4），不因缺少歌词而下调
        int titleY = y + 4;
        g.drawString(font, drawnTitleLine, textX, titleY, 0xFFFFFF);
        if (drawnLyrics != null) {
            long now = System.nanoTime();
            if (!drawnLyrics.equals(hudLyricAnimText)) {
                hudLyricAnimText = drawnLyrics;
                hudLyricAnimStartNs = now;
            }
            float t = Math.min(1.0f, (now - hudLyricAnimStartNs) / 220_000_000.0f);
            int shift = Math.round((1.0f - t) * 5.0f);
            int alpha = Math.max(0, Math.min(255, (int) (t * 255)));
            int transAlpha = Math.max(0, Math.min(170, (int) (t * 170)));
            g.pose().pushPose();
            g.pose().translate(0.0D, shift, 0.0D);
            g.drawString(font, drawnLyrics, textX, y + 20, (alpha << 24) | 0xFFFFFF);
            if (drawnTrans != null) {
                g.drawString(font, drawnTrans, textX, y + 31, (transAlpha << 24) | 0xAAAAAA);
            }
            g.pose().popPose();
        } else {
            hudLyricAnimText = "";
        }
        WorldLyricsRenderer.onRenderGui(g);
    }

    /** HUD 文本截断（超宽加省略号） */
    private static String truncateHud(Font font, String s, int maxW) {
        if (font.width(s) <= maxW) return s;
        while (!s.isEmpty() && font.width(s + "…") > maxW) {
            s = s.substring(0, s.length() - 1);
        }
        return s + "…";
    }

    /** 按目标尺寸等比缩放绘制封面（居中裁剪），与 MusicAppScreen.drawCoverScaled 逻辑一致 */
    private static void drawCoverScaledHud(GuiGraphics g, ResourceLocation cover, int[] srcSize,
                                            int dx, int dy, int dSize) {
        int srcW = srcSize[0], srcH = srcSize[1];
        int crop = Math.min(srcW, srcH);
        int u = (srcW - crop) / 2;
        int v = (srcH - crop) / 2;
        g.blit(cover, dx, dy, dSize, dSize, u, v, crop, crop, srcW, srcH);
    }

    /** 歌名显示文本（含播放/暂停状态图标） */
    private static String getSongNameText(ClientMusicManager manager) {
        String song = manager.getCurrentSong();
        String title = ClientTagStore.getInstance().displayTitle(song);
        return "§f" + title;
    }

    /**
     * 获取当前应显示的歌词行（含翻译）。
     * 按需请求单曲详情（含歌词），解析后根据播放进度高亮当前行。
     * @return [0]=原文行文本，[1]=翻译行文本（可为 null）；无歌词/未到首句时返回 null（回退歌名）
     */
    private static String[] getLyricsLine(ClientMusicManager manager) {
        String song = manager.getCurrentSong();
        if (song.isEmpty()) return null;
        ClientTagStore tags = ClientTagStore.getInstance();
        // 按需请求详情（自带去重，不会重复发包）
        tags.requestSongInfo(song);
        ClientTagStore.SongInfo info = tags.getSongInfo(song);
        if (info == null || info.lyrics == null || info.lyrics.isEmpty()) return null;
        // 缓存解析结果，歌曲或歌词变化时重新解析
        if (!song.equals(lyricsCacheSong) || !info.lyrics.equals(lyricsCacheText)) {
            lyricsCacheSong = song;
            lyricsCacheText = info.lyrics;
            lyricsCacheLines = LyricsParser.parse(info.lyrics);
        }
        if (lyricsCacheLines == null || lyricsCacheLines.isEmpty()) return null;
        long pos = manager.getAudioEngine().getCurrentPositionMs();
        int active = LyricsParser.findActiveLine(lyricsCacheLines, pos);
        if (active >= 0) {
            // 当前行为空（间奏标记）时，向前找最近的非空行继续显示
            int showLine = active;
            while (showLine >= 0 && lyricsCacheLines.get(showLine).text.isEmpty()) {
                showLine--;
            }
            if (showLine >= 0) {
                LyricsParser.Line line = lyricsCacheLines.get(showLine);
                String secondary = LyricsDisplayHelper.secondary(line.text, line.translation);
                String trans = secondary == null ? null : "§7" + secondary;
                return new String[]{"§f" + line.text, trans};
            }
        }
        // 未到首句或间奏无上一句可显示 → 显示空白，保持歌词框不回退歌名
        return new String[]{" ", null};
    }
}