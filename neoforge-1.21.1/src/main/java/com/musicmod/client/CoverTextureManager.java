package com.musicmod.client;

import com.musicmod.MusicMod;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;

/**
 * 封面纹理管理器。
 * 将服务器下发的封面 JPEG 解码为 NativeImage 并注册为动态纹理，
 * 供 GUI 通过 ResourceLocation 绘制。
 * 所有 GL 操作通过 Minecraft.execute 调度到客户端主线程执行。
 */
public class CoverTextureManager {

    /** 纹理 ID 与尺寸缓存 */
    private static final Map<String, ResourceLocation> textures = new ConcurrentHashMap<>();
    private static final Map<String, int[]> sizes = new ConcurrentHashMap<>();

    /**
     * 1.21.1 的 NativeImage.read 只接受 PNG，而歌曲封面通常是 JPEG。
     * 用 ImageIO 解码后逐像素写入 NativeImage，供歌单/标签/沉浸模式复用。
     */
    public static NativeImage decodeImage(byte[] bytes) throws IOException {
        BufferedImage src = ImageIO.read(new ByteArrayInputStream(bytes));
        if (src == null) throw new IOException("Unsupported cover image");
        NativeImage nativeImage = new NativeImage(src.getWidth(), src.getHeight(), true);
        for (int y = 0; y < src.getHeight(); y++) {
            for (int x = 0; x < src.getWidth(); x++) {
                int argb = src.getRGB(x, y);
                int a = (argb >>> 24) & 0xFF;
                int r = (argb >>> 16) & 0xFF;
                int g = (argb >>> 8) & 0xFF;
                int b = argb & 0xFF;
                nativeImage.setPixelRGBA(x, y, (a << 24) | (b << 16) | (g << 8) | r);
            }
        }
        return nativeImage;
    }

    /**
     * 注册封面纹理。
     * @param songName 歌曲名（作为缓存 key）
     * @param jpegBytes JPEG/PNG 图片字节
     * @param onReady 纹理就绪回调（在主线程执行，可为 null）
     */
    public static void setCover(String songName, byte[] jpegBytes, Runnable onReady) {
        Minecraft.getInstance().execute(() -> {
            try {
                // 1.21.1 的 NativeImage.read 带 PNG 头校验，JPEG 封面需先用 ImageIO 解码。
                NativeImage nativeImage = decodeImage(jpegBytes);

                ResourceLocation texId = ResourceLocation.fromNamespaceAndPath(MusicMod.MOD_ID, "cover_" + sanitize(songName));
                DynamicTexture texture = new DynamicTexture(nativeImage);
                texture.upload();
                Minecraft.getInstance().getTextureManager().register(texId, texture);

                textures.put(songName, texId);
                sizes.put(songName, new int[]{nativeImage.getWidth(), nativeImage.getHeight()});
                if (onReady != null) onReady.run();
            } catch (Exception e) {
                MusicMod.LOGGER.warn("Failed to register cover texture for " + songName + ": " + e);
                if (onReady != null) onReady.run();
            }
        });
    }

    /** 获取封面纹理 ID，未就绪返回 null */
    public static ResourceLocation get(String songName) {
        return textures.get(songName);
    }

    /** 封面是否已就绪 */
    public static boolean isReady(String songName) {
        return textures.containsKey(songName);
    }

    /** 获取封面原始尺寸 [w, h]，未就绪返回 null */
    public static int[] getSize(String songName) {
        return sizes.get(songName);
    }

    /** 清空所有封面纹理（断开连接时调用） */
    public static void clearAll() {
        Minecraft.getInstance().execute(() -> {
            for (ResourceLocation id : textures.values()) {
                try {
                    Minecraft.getInstance().getTextureManager().release(id);
                } catch (Exception ignored) {}
            }
            textures.clear();
            sizes.clear();
        });
    }

    /** 将歌曲名转为合法资源路径字符 */
    private static String sanitize(String name) {
        StringBuilder sb = new StringBuilder();
        for (char c : name.toCharArray()) {
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '_' || c == '-') {
                sb.append(Character.toLowerCase(c));
            } else {
                sb.append('_');
            }
        }
        // 加 hash 后缀避免 sanitize 后重名
        return sb.toString() + "_" + Integer.toHexString(name.hashCode());
    }
}
