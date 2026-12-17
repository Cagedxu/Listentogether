package com.musicmod.client.gui;
import com.musicmod.compat.BlitCompat;
import com.musicmod.compat.LegacyScreen;

import com.mojang.blaze3d.platform.NativeImage;
import com.musicmod.client.tags.AudioTagWriter;
import com.musicmod.client.tags.TagEditData;
import com.musicmod.client.ClientEventHandler;
import com.musicmod.client.ClientMusicManager;
import com.musicmod.client.ClientTagStore;
import com.musicmod.client.LyricsDisplayHelper;
import com.musicmod.client.ModKeyMappings;
import com.musicmod.i18n.Lang;
import com.musicmod.network.NetworkHandler;
import com.musicmod.network.packet.C2SMusicActionPacket;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 沉浸模式：第三人称电影运镜，左侧封面/控制，右侧滚动歌词。
 */
public class ImmersiveScreen extends LegacyScreen {
    private static final int SIDE_MARGIN = 34;
    private static final int ROW_HEIGHT = 30;
    private static final float LYRIC_SCALE = 1.32F;
    private static final float LYRIC_ACTIVE_SCALE = 1.58F;
    private static final float SHOT_SECONDS = 20.0F;
    private static final double MAX_CAMERA_DISTANCE = 14.0D;

    private final Minecraft mc = Minecraft.getInstance();
    private final long startNanos = System.nanoTime();
    private final long seed = startNanos;
    private int segmentIndex = -1;
    private int segmentShot;
    private float segmentAngle;
    private float segmentDistance = 10.0F;
    private float segmentHeight = 4.0F;
    private float baseYaw;
    private float basePitch;
    private boolean oldHideGui;
    private CameraType oldCameraType;
    private boolean hadCameraType;
    private Identifier coverTexture;
    private String coverSong = "";
    private int coverSrcW = 1;
    private int coverSrcH = 1;
    private String lyricSong = "";
    private String lastSong = "";
    private float lyricScroll;
    private float switchAnim;
    private boolean restored;
    private int hoverControl = -1;

    public ImmersiveScreen() {
        super(Component.literal(""));
    }

    @Override
    protected void init() {
        if (mc.player != null) {
            baseYaw = mc.player.getYRot();
            basePitch = mc.player.getXRot();
        }
        oldHideGui = mc.gui.hud.isHidden();
        mc.gui.hud.toggle();
        oldCameraType = mc.options.getCameraType();
        hadCameraType = true;
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (mc.player == null) {
            onClose();
            return;
        }
        // 人物保持原朝向，只让摄像机运动。
        switchAnim = Math.max(0.0F, switchAnim - 0.055F);
    }

    @Override
    public void render(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int w = this.width;
        int h = this.height;
        int leftW = Math.min(350, Math.max(270, w / 3));
        int rightW = Math.min(440, Math.max(310, w / 3));
        int rightX = w - rightW - SIDE_MARGIN;

        ClientMusicManager manager = ClientMusicManager.getInstance();
        String song = manager.getCurrentSong();
        ClientTagStore.SongInfo info = song == null || song.isEmpty()
                ? null : ClientTagStore.getInstance().getSongInfo(song);

        if (song != null && !song.isEmpty() && !song.equals(lastSong)) {
            lastSong = song;
            switchAnim = 1.0F;
            lyricScroll = 0.0F;
        }

        // 不加挡板：只在文字下方留一点阴影，游戏画面完整保留。
        drawLeftInfo(g, manager, info, leftW, h, mouseX, mouseY);
        drawRightLyrics(g, manager, info, rightX, rightW, h);

        if (switchAnim > 0.01F) {
            drawSwitchAnim(g, info, song, w, h);
        }
    }

    private void drawLeftInfo(GuiGraphicsExtractor g, ClientMusicManager manager, ClientTagStore.SongInfo info,
                              int leftW, int h, int mouseX, int mouseY) {
        float appear = 1.0F - switchAnim;
        int slide = (int) ((1.0F - appear) * 18.0F);
        int coverSize = Math.min(180, Math.max(112, leftW - 92));
        int x = SIDE_MARGIN;
        int coverY = h / 2 - coverSize / 2 - 54 + slide;

        loadCover(info, manager.getCurrentSong());
        if (coverTexture != null) {
            int crop = Math.min(coverSrcW, coverSrcH);
            float u = (coverSrcW - crop) / 2.0F;
            float v = (coverSrcH - crop) / 2.0F;
            BlitCompat.blit(g, coverTexture, x, coverY, coverSize, coverSize, u, v, crop, crop, coverSrcW, coverSrcH);
        } else {
            g.fill(x, coverY, x + coverSize, coverY + coverSize, 0x55202030);
            g.centeredText(font, "♪", x + coverSize / 2, coverY + coverSize / 2 - 4, 0x88FFFFFF);
        }

        int textY = coverY + coverSize + 20;
        String title = info != null && info.title != null && !info.title.isEmpty()
                ? info.title : (manager.getCurrentSong() == null ? Lang.tr("未在播放") : manager.getCurrentSong());
        String artist = info == null ? "" : info.artist;
        g.pose().pushMatrix();
        g.pose().translate((float) x, (float) textY);
        g.pose().scale(1.45F, 1.45F);
        g.text(font, title, 0, 0, 0xFFFFFFFF, true);
        g.pose().popMatrix();
        if (artist != null && !artist.isEmpty()) {
            g.text(font, artist, x, textY + 20, 0xCCB6C2D0, true);
        }

        long pos = manager.getAudioEngine().getCurrentPositionMs();
        long dur = info != null && info.durationMs > 0 ? info.durationMs
                : manager.getAudioEngine().getSongDurationMs();
        int barW = leftW - 74;
        int barY = textY + 48;
        g.fill(x, barY, x + barW, barY + 4, 0x66FFFFFF);
        if (dur > 0) {
            int fill = (int) (barW * Math.min(1.0D, pos / (double) dur));
            g.fill(x, barY, x + fill, barY + 4, 0xFFB4551E);
        }
        g.text(font, format(pos) + " / " + (dur > 0 ? format(dur) : "--:--"),
                x, barY + 12, 0xCCFFFFFF, true);

        // 基础播放控制：上一首 / 暂停 / 下一首。
        int btnY = barY + 38;
        int btnSize = 52;
        int btnHeight = 22;
        int gap = 8;
        hoverControl = -1;
        for (int i = 0; i < 3; i++) {
            int bx = x + i * (btnSize + gap);
            boolean hover = mouseX >= bx && mouseX <= bx + btnSize && mouseY >= btnY && mouseY <= btnY + btnHeight;
            if (hover) hoverControl = i;
            g.fill(bx, btnY, bx + btnSize, btnY + btnHeight, hover ? 0x66FFFFFF : 0x33FFFFFF);
            String label = i == 0 ? Lang.tr("上一首")
                    : (i == 1 ? (manager.getAudioEngine().isPaused() ? Lang.tr("播放") : Lang.tr("暂停")) : Lang.tr("下一首"));
            g.centeredText(font, label, bx + btnSize / 2, btnY + 7, 0xFFFFFFFF);
        }
    }

    private void drawRightLyrics(GuiGraphicsExtractor g, ClientMusicManager manager, ClientTagStore.SongInfo info,
                                 int panelX, int panelW, int h) {
        if (info == null || info.lyrics == null || info.lyrics.isBlank()) {
            g.text(font, Lang.tr("暂无歌词"), panelX, h / 2, 0x66FFFFFF, true);
            return;
        }
        List<LyricsParser.Line> lines = LyricsParser.parse(info.lyrics);
        if (lines.isEmpty()) return;

        long pos = manager.getAudioEngine().getCurrentPositionMs();
        int activeLine = 0;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).timeMs >= 0 && lines.get(i).timeMs <= pos) activeLine = i;
        }

        String key = info.title + "|" + info.artist + "|" + lines.size();
        if (!key.equals(lyricSong)) {
            lyricSong = key;
            lyricScroll = 0;
        }

        int textWidth = (int) ((panelW - 28) / LYRIC_SCALE);
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            LyricsParser.Line line = lines.get(i);
            boolean active = i == activeLine;
            int color = active ? 0xFFFFFFFF : 0x99D6E0EC;
            for (FormattedCharSequence seq : font.split(Component.literal(line.text), textWidth)) {
                rows.add(new Row(seq, color, active, false, i));
            }
            String secondary = LyricsDisplayHelper.secondary(line.text, line.translation);
            if (secondary != null && !secondary.isEmpty()) {
                int secondaryWidth = (int) ((panelW - 32) / (LYRIC_SCALE * 0.78F));
                for (FormattedCharSequence seq : font.split(Component.literal(secondary), secondaryWidth)) {
                    rows.add(new Row(seq, active ? 0xCCD8E6F5 : 0x668899AA, active, true, i));
                }
            }
        }

        int firstActiveRow = 0;
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).lineIndex == activeLine) {
                firstActiveRow = i;
                break;
            }
        }
        float target = firstActiveRow * (float) ROW_HEIGHT;
        lyricScroll += (target - lyricScroll) * 0.14F;

        int top = 70;
        int bottom = h - 70;
        int centerY = h / 2;
        g.enableScissor(panelX - 10, top, panelX + panelW, bottom);
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            float y = centerY + i * (float) ROW_HEIGHT - lyricScroll - ROW_HEIGHT / 2.0F;
            if (y < top - 42 || y > bottom + 10) continue;

            float dist = Math.abs(y - centerY) / Math.max(120.0F, h * 0.34F);
            float scale = row.active ? LYRIC_ACTIVE_SCALE : LYRIC_SCALE * (row.secondary ? 0.78F : 1.0F);
            int alpha = row.active ? 255 : (int) Mth.clamp(190.0F * (1.0F - dist * 0.72F), 42.0F, 190.0F);
            if (row.secondary) alpha = (int) (alpha * 0.72F);
            int color = (alpha << 24) | (row.color & 0xFFFFFF);

            g.pose().pushMatrix();
            g.pose().translate((float) (panelX + 8), (float) y);
            g.pose().scale(scale, scale);
            g.text(font, row.text, 0, 0, color, true);
            g.pose().popMatrix();
        }
        g.disableScissor();
    }

    private void drawSwitchAnim(GuiGraphicsExtractor g, ClientTagStore.SongInfo info, String song,
                                int w, int h) {
        int a = (int) (switchAnim * 210.0F);
        g.fill(0, 0, w, h, (a / 3) << 24);
        String title = info != null && info.title != null && !info.title.isEmpty() ? info.title : song;
        if (title == null) title = "";
        g.pose().pushMatrix();
        g.pose().translate(w / 2.0F, h / 2.0F - 10);
        g.pose().scale(1.55F, 1.55F);
        g.centeredText(font, title, 0, 0, (a << 24) | 0xFFFFFF);
        g.pose().popMatrix();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && hoverControl >= 0) {
            byte action = hoverControl == 0 ? C2SMusicActionPacket.ACTION_PREV
                    : (hoverControl == 1 ? C2SMusicActionPacket.ACTION_PAUSE : C2SMusicActionPacket.ACTION_NEXT);
            NetworkHandler.sendToServer(new C2SMusicActionPacket(action, ""));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void loadCover(ClientTagStore.SongInfo info, String songName) {
        String song = (info == null ? "" : info.title + "|" + info.artist) + "|" + (songName == null ? "" : songName);
        if (song.equals(coverSong)) return;
        coverSong = song;
        releaseCover();

        byte[] bytes = null;
        try {
            ClientMusicManager manager = ClientMusicManager.getInstance();
            File file = manager.getCurrentPlaybackFile();
            if (file == null || !file.isFile()) {
                file = manager.findCachedFile(manager.getCurrentSong());
            }
            if (file != null && file.isFile()) {
                TagEditData tags = AudioTagWriter.read(file);
                if (tags != null) bytes = tags.cover;
            }
        } catch (Throwable ignored) {
        }
        if ((bytes == null || bytes.length == 0) && info != null) bytes = info.coverJpeg;
        if (bytes == null || bytes.length == 0) return;

        try {
            NativeImage image = com.musicmod.client.CoverTextureManager.decodeImage(bytes);
            coverSrcW = image.getWidth();
            coverSrcH = image.getHeight();
            DynamicTexture texture = new DynamicTexture(() -> "cover", image);
            texture.upload();
            coverTexture = Identifier.fromNamespaceAndPath("musicmod", "immersive_cover");
            mc.getTextureManager().register(coverTexture, texture);
        } catch (Throwable ignored) {
            coverTexture = null;
        }
    }

    private void releaseCover() {
        if (coverTexture != null) {
            mc.getTextureManager().release(coverTexture);
            coverTexture = null;
        }
    }

    private static String format(long ms) {
        long total = Math.max(0L, ms) / 1000L;
        return String.format("%d:%02d", total / 60, total % 60);
    }

    public CameraFrame cameraFrame() {
        if (mc.player == null) {
            return new CameraFrame(Vec3.ZERO, baseYaw, basePitch, 0.0F);
        }
        float partial = 1.0F;
        float t = (System.nanoTime() - startNanos) / 1_000_000_000.0F + partial / 20.0F;
        int segment = (int) (t / SHOT_SECONDS);
        if (segment != segmentIndex) {
            beginSegment(segment);
        }
        float p = (t % SHOT_SECONDS) / SHOT_SECONDS;
        Shot a = shotParams(segmentShot, p);

        Vec3 eye = mc.player.getEyePosition(partial);
        Vec3 pos = eye.add(Mth.sin(a.angle()) * a.distance(), a.height(), Mth.cos(a.angle()) * a.distance());

        // 限制镜头离人物过远，并沿视线做方块碰撞，避免镜头钻进墙/建筑内部。
        Vec3 dir = pos.subtract(eye);
        double dist = dir.length();
        if (dist > MAX_CAMERA_DISTANCE) {
            dir = dir.scale(MAX_CAMERA_DISTANCE / dist);
            pos = eye.add(dir);
            dist = MAX_CAMERA_DISTANCE;
        }
        if (dist > 0.01D && mc.level != null) {
            dir = dir.scale(1.0D / dist);
            BlockHitResult hit = mc.level.clip(new ClipContext(
                    eye, pos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
            if (hit.getType() != HitResult.Type.MISS) {
                double safe = Math.max(1.0D, eye.distanceTo(hit.getLocation()) - 0.35D);
                pos = eye.add(dir.scale(Math.min(dist, safe)));
            }
        }

        double dy = eye.y - pos.y;
        double horizontal = Math.max(0.001D, Math.hypot(eye.x - pos.x, eye.z - pos.z));
        float yaw = 180.0F - (float) Math.toDegrees(a.angle());
        float pitch = (float) (-Math.atan2(dy, horizontal) * Mth.RAD_TO_DEG);
        return new CameraFrame(pos, yaw, Mth.clamp(pitch, -80.0F, 80.0F), 0.0F);
    }

    private void beginSegment(int segment) {
        segmentIndex = segment;
        int block = segment / 8;
        int slot = segment % 8;
        Random orderRandom = new Random(seed ^ (block * 0x9E3779B97F4A7C15L));
        int[] order = {0, 1, 2, 3, 4, 5, 6, 7};
        for (int i = order.length - 1; i > 0; i--) {
            int j = orderRandom.nextInt(i + 1);
            int tmp = order[i];
            order[i] = order[j];
            order[j] = tmp;
        }
        segmentShot = order[slot];

        Random rnd = new Random(seed ^ ((long) segment * 0xBF58476D1CE4E5B9L));
        segmentAngle = rnd.nextFloat() * Mth.TWO_PI;
        switch (segmentShot) {
            case 0 -> {
                segmentDistance = 12.0F + rnd.nextFloat() * 4.0F;
                segmentHeight = 3.0F + rnd.nextFloat() * 4.0F;
            }
            case 1 -> {
                segmentDistance = 9.0F + rnd.nextFloat() * 4.0F;
                segmentHeight = 4.0F + rnd.nextFloat() * 3.0F;
            }
            case 2 -> {
                segmentDistance = 7.0F + rnd.nextFloat() * 3.0F;
                segmentHeight = 4.0F + rnd.nextFloat() * 4.0F;
            }
            case 3 -> {
                segmentDistance = 5.0F + rnd.nextFloat() * 2.0F;
                segmentHeight = 1.5F + rnd.nextFloat() * 1.5F;
            }
            case 4 -> {
                segmentDistance = 8.0F + rnd.nextFloat() * 4.0F;
                segmentHeight = 1.0F + rnd.nextFloat() * 4.0F;
            }
            case 5 -> {
                segmentDistance = 18.0F + rnd.nextFloat() * 6.0F;
                segmentHeight = 2.0F + rnd.nextFloat() * 3.0F;
            }
            case 6 -> {
                segmentDistance = 6.0F + rnd.nextFloat() * 2.0F;
                segmentHeight = 0.5F + rnd.nextFloat() * 0.7F;
            }
            default -> {
                segmentDistance = 3.2F;
                segmentHeight = 2.2F;
            }
        }
    }

    private static float smooth(float p) {
        float x = Mth.clamp(p, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    private Shot shotParams(int shot, float p) {
        float e = smooth(p);
        return switch (shot) {
            case 0 -> new Shot(Mth.lerp(e, segmentDistance, Math.max(3.5F, segmentDistance * 0.3F)),
                    Mth.lerp(e, segmentHeight, 2.0F), segmentAngle + p * 0.3F);
            case 1 -> new Shot(segmentDistance, segmentHeight + Mth.sin(p * Mth.PI) * 2.5F,
                    segmentAngle + p * Mth.TWO_PI * 0.7F);
            case 2 -> new Shot(segmentDistance, Mth.lerp(e, segmentHeight, segmentHeight + 8.0F),
                    segmentAngle + p * 1.1F);
            case 3 -> new Shot(segmentDistance, segmentHeight,
                    segmentAngle + Mth.PI / 2.0F + Mth.sin(p * Mth.PI) * 0.4F);
            case 4 -> new Shot(segmentDistance, Mth.lerp(e, segmentHeight, 12.0F),
                    segmentAngle + p * 0.35F);
            case 5 -> new Shot(segmentDistance, segmentHeight, segmentAngle + p * 0.5F);
            case 6 -> new Shot(segmentDistance, 0.5F + Mth.sin(p * Mth.PI) * 0.6F,
                    segmentAngle + Mth.PI + p * Mth.PI * 1.2F);
            default -> new Shot(segmentDistance, segmentHeight,
                    segmentAngle + 0.2F + Mth.sin(p * Mth.PI) * 0.5F);
        };
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean movement = keyCode == 87 || keyCode == 65 || keyCode == 83 || keyCode == 68
                || keyCode == 32 || keyCode == 340 || keyCode == 344;
        if (keyCode == 256 || movement || ModKeyMappings.IMMERSIVE.matches(new net.minecraft.client.input.KeyEvent(keyCode, scanCode, modifiers))) {
            while (ModKeyMappings.IMMERSIVE.consumeClick()) {
            }
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        restore();
        mc.setScreenAndShow(null);
    }

    @Override
    public void removed() {
        restore();
        super.removed();
    }

    private void restore() {
        if (restored) return;
        restored = true;
        if (mc.player != null) {
            mc.player.setYRot(baseYaw);
            mc.player.setYBodyRot(baseYaw);
            mc.player.setYHeadRot(baseYaw);
            mc.player.setXRot(basePitch);
        }
        if (hadCameraType) {
            mc.options.setCameraType(oldCameraType);
            hadCameraType = false;
        }
        if (!oldHideGui) mc.gui.hud.toggle();
        releaseCover();
        ClientEventHandler.markActivity();
    }

    public record CameraFrame(Vec3 position, float yaw, float pitch, float roll) {
    }

    private record Shot(float distance, float height, float angle) {
    }

    private record Row(FormattedCharSequence text, int color, boolean active, boolean secondary, int lineIndex) {
    }
}
