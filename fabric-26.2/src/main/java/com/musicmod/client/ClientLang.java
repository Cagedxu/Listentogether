package com.musicmod.client;

import net.minecraft.client.Minecraft;

/** 读取客户端当前语言代码；只在客户端加载。 */
public final class ClientLang {
    private ClientLang() {}

    public static String getCode() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.getLanguageManager() != null) {
                String code = mc.getLanguageManager().getSelected();
                if (code != null && !code.isBlank()) return code;
            }
        } catch (Throwable ignored) {
        }
        return "zh_cn";
    }
}
