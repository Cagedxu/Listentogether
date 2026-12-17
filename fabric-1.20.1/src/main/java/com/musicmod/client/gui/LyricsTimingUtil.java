package com.musicmod.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** 打轴界面的歌词识别与 LRC 生成工具。 */
public final class LyricsTimingUtil {
    private static final Pattern BRACKET_TAG = Pattern.compile("\\[[^]]*]");

    private LyricsTimingUtil() {}

    /** 识别歌词：去掉所有方括号内的内容（时间轴、元数据和标记），保留纯歌词行。 */
    public static List<String> recognizeLines(String lyrics) {
        List<String> result = new ArrayList<>();
        if (lyrics == null) return result;
        for (String raw : lyrics.split("\\R")) {
            String line = BRACKET_TAG.matcher(raw).replaceAll("").trim();
            if (!line.isEmpty()) result.add(line);
        }
        return result;
    }

    /** 将歌词与时间点合成为 LRC；未打轴的句子保留为纯文本。 */
    public static String toLrc(List<String> lines, long[] times) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) sb.append('\n');
            long time = times != null && i < times.length ? times[i] : -1L;
            if (time >= 0) sb.append('[').append(formatTime(time)).append(']');
            sb.append(lines.get(i));
        }
        return sb.toString();
    }

    public static String formatTime(long ms) {
        ms = Math.max(0L, ms);
        long totalSeconds = ms / 1000L;
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        long millis = ms % 1000L;
        return String.format(Locale.ROOT, "%02d:%02d.%03d", minutes, seconds, millis);
    }
}
