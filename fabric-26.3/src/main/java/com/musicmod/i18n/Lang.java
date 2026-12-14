package com.musicmod.i18n;

/** Fabric 移植层的轻量语言包装：当前界面文案以中文为键，直接返回。 */
public final class Lang {
    private Lang() {}
    public static String tr(String key) { return key == null ? "" : key; }
    public static String tr(String key, Object... args) {
        String s = key == null ? "" : key;
        try { return String.format(s, args); } catch (Exception ignored) { return s; }
    }
}
