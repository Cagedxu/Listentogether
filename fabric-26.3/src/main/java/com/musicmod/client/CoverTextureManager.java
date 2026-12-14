package com.musicmod.client;

import com.musicmod.MusicMod;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.ByteArrayInputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 灏侀潰绾圭悊绠＄悊鍣ㄣ€?
 * 灏嗘湇鍔″櫒涓嬪彂鐨勫皝闈?JPEG 瑙ｇ爜涓?NativeImage 骞舵敞鍐屼负鍔ㄦ€佺汗鐞嗭紝
 * 渚?GUI 閫氳繃 Identifier 缁樺埗銆?
 * 鎵€鏈?GL 鎿嶄綔閫氳繃 Minecraft.execute 璋冨害鍒板鎴风涓荤嚎绋嬫墽琛屻€?
 */
public class CoverTextureManager {

    /** 绾圭悊 ID 涓庡昂瀵哥紦瀛?*/
    private static final Map<String, Identifier> textures = new ConcurrentHashMap<>();
    private static final Map<String, int[]> sizes = new ConcurrentHashMap<>();

    /**
     * 娉ㄥ唽灏侀潰绾圭悊銆?
     * @param songName 姝屾洸鍚嶏紙浣滀负缂撳瓨 key锛?
     * @param jpegBytes JPEG/PNG 鍥剧墖瀛楄妭
     * @param onReady 绾圭悊灏辩华鍥炶皟锛堝湪涓荤嚎绋嬫墽琛岋紝鍙负 null锛?
     */
    public static void setCover(String songName, byte[] jpegBytes, Runnable onReady) {
        Minecraft.getInstance().execute(() -> {
            try {
                // 蹇呴』浣跨敤 read(InputStream)锛歁C 鍐呴儴浼氱敤 MemoryUtil.memAlloc 鍒嗛厤 direct ByteBuffer銆?
                // 缁濅笉鑳界敤 ByteBuffer.wrap()锛堝爢缂撳啿鍖猴級鈥斺€擫WJGL 鐨?stbi_load_from_memory
                // 瑕佹眰 direct buffer锛屽爢 buffer 浼犵粰 native 灞備細瑙﹀彂 EXCEPTION_ACCESS_VIOLATION 宕╂簝銆?
                // stb_image 鏈韩鏀寔 JPEG/PNG锛屾棤闇€ BufferedImage 涓浆銆?
                NativeImage nativeImage = NativeImage.read(new ByteArrayInputStream(jpegBytes));

                Identifier texId = Identifier.fromNamespaceAndPath(MusicMod.MOD_ID, "cover_" + sanitize(songName));
                DynamicTexture texture = new DynamicTexture(() -> songName, nativeImage);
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

    /** 鑾峰彇灏侀潰绾圭悊 ID锛屾湭灏辩华杩斿洖 null */
    public static Identifier get(String songName) {
        return textures.get(songName);
    }

    /** 灏侀潰鏄惁宸插氨缁?*/
    public static boolean isReady(String songName) {
        return textures.containsKey(songName);
    }

    /** 鑾峰彇灏侀潰鍘熷灏哄 [w, h]锛屾湭灏辩华杩斿洖 null */
    public static int[] getSize(String songName) {
        return sizes.get(songName);
    }

    /** 娓呯┖鎵€鏈夊皝闈㈢汗鐞嗭紙鏂紑杩炴帴鏃惰皟鐢級 */
    public static void clearAll() {
        Minecraft.getInstance().execute(() -> {
            for (Identifier id : textures.values()) {
                try {
                    Minecraft.getInstance().getTextureManager().release(id);
                } catch (Exception ignored) {}
            }
            textures.clear();
            sizes.clear();
        });
    }

    /** 灏嗘瓕鏇插悕杞负鍚堟硶璧勬簮璺緞瀛楃 */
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
        // 鍔?hash 鍚庣紑閬垮厤 sanitize 鍚庨噸鍚?
        return sb.toString() + "_" + Integer.toHexString(name.hashCode());
    }
}
