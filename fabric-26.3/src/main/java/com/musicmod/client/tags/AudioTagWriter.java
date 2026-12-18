package com.musicmod.client.tags;

import com.musicmod.MusicMod;
import org.jaudiotagger.audio.AudioFile;
import org.jaudiotagger.audio.AudioFileIO;
import org.jaudiotagger.tag.FieldKey;
import org.jaudiotagger.tag.Tag;
import org.jaudiotagger.tag.images.StandardArtwork;
import org.jaudiotagger.tag.wav.WavTag;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Locale;

/**
 * 直接写源文件标签，不再生成 .bak 备份；对 WAV/AIFF 等封面/歌词
 * 无法可靠内嵌的格式，额外生成同名 .lrc 与 .cover.jpg 兜底。
 */
public final class AudioTagWriter {
    private static final Charset GBK = Charset.forName("GBK");

    private AudioTagWriter() {}

    public static final class Result {
        public final boolean ok;
        public final String message;
        public final boolean sidecar;
        public Result(boolean ok, String message, boolean sidecar) {
            this.ok = ok;
            this.message = message;
            this.sidecar = sidecar;
        }
    }

    public static Result write(File file, TagEditData data) {
        if (file == null || !file.isFile()) {
            return new Result(false, com.musicmod.i18n.Lang.tr("文件不存在"), false);
        }
        String ext = extension(file.getName());
        boolean sidecarFormat = ext.equals("wav") || ext.equals("aiff") || ext.equals("aif");
        try {
            AudioFile audio = AudioFileIO.read(file);
            Tag tag = audio.getTagOrCreateAndSetDefault();
            boolean clearAll = (data.title == null || data.title.isBlank())
                    && (data.artist == null || data.artist.isBlank())
                    && (data.album == null || data.album.isBlank())
                    && (data.lyrics == null || data.lyrics.isBlank())
                    && !data.hasCover();
            if (clearAll) {
                for (FieldKey key : new FieldKey[]{FieldKey.TITLE, FieldKey.ARTIST, FieldKey.ALBUM, FieldKey.LYRICS}) {
                    try { tag.deleteField(key); } catch (Throwable ignored) {}
                }
                try { tag.deleteArtworkField(); } catch (Throwable ignored) {}
            } else {
                set(tag, FieldKey.TITLE, data.title);
                set(tag, FieldKey.ARTIST, data.artist);
                set(tag, FieldKey.ALBUM, data.album);
                set(tag, FieldKey.LYRICS, data.lyrics);
            }
            // 先移除旧封面，避免多次编辑后同一个文件里堆叠多张 APIC/封面帧。
            try { tag.deleteArtworkField(); } catch (Throwable ignored) {}
            boolean coverWritten = false;
            if (data.hasCover()) {
                try {
                    StandardArtwork art = new StandardArtwork();
                    art.setBinaryData(data.cover);
                    art.setMimeType(data.coverMime == null || data.coverMime.isEmpty()
                            ? "image/jpeg" : data.coverMime);
                    art.setDescription("Cover");
                    art.setPictureType(3);
                    tag.setField(art);
                    coverWritten = true;
                } catch (Throwable ignored) {
                    coverWritten = false;
                }
            }
            // jaudiotagger reads GBK WAV LIST/INFO as UTF-8 and would write the mojibake back.
            // Rewrite INFO from the authoritative ID3 tag (which keeps Unicode intact).
            if (tag instanceof WavTag wav && wav.getID3Tag() != null && wav.getInfoTag() != null) {
                try { wav.syncToInfoFromId3Overwrite(); } catch (Throwable ignored) {}
            }
            audio.commit();
            if (ext.equals("wav")) {
                try {
                    makeWavInfoAnsiCompatible(file);
                } catch (Throwable t) {
                    MusicMod.LOGGER.warn("Failed to normalize WAV INFO encoding for {}", file, t);
                }
            }
            boolean sidecar = false;
            if (sidecarFormat && !coverWritten && data.hasCover()) {
                writeCoverSidecar(file, data.cover);
                sidecar = true;
            }
            if (sidecarFormat && data.lyrics != null && !data.lyrics.isBlank()) {
                writeLrcSidecar(file, data.lyrics);
                sidecar = true;
            }
            if (clearAll) {
                deleteSidecars(file);
            } else if (!data.hasCover()) {
                // 只清除封面时，配套封面也一并删掉，避免再次读取时又显示旧封面。
                try { Files.deleteIfExists(new File(stripExt(file) + ".cover.jpg").toPath()); } catch (IOException ignored) {}
            }
            String msg = com.musicmod.i18n.Lang.tr("标签已写入: ") + file.getName();
            if (sidecar) msg += com.musicmod.i18n.Lang.tr("（封面/歌词已写入同名配套文件）");
            return new Result(true, msg, sidecar);
        } catch (Throwable t) {
            MusicMod.LOGGER.warn("Failed to write tags for {}", file, t);
            String msg = com.musicmod.i18n.Lang.tr("标签写入失败: ") + (t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage());
            if (sidecarFormat) {
                try {
                    if (data.hasCover()) writeCoverSidecar(file, data.cover);
                    if (data.lyrics != null && !data.lyrics.isBlank()) writeLrcSidecar(file, data.lyrics);
                    return new Result(true, msg + com.musicmod.i18n.Lang.tr("（已改用配套文件）"), true);
                } catch (Throwable ignored) {
                }
            }
            return new Result(false, msg, false);
        }
    }


    /**
     * 打轴歌词写入成功后，若源文件内嵌歌词等于当前歌词，则删除同名 .lrc 配套文件。
     * 对无法内嵌歌词的格式（如部分 WAV/AIFF）保留 .lrc，避免歌词丢失。
     */
    public static boolean deleteLrcIfEmbedded(File file, String expectedLyrics) {
        if (file == null || expectedLyrics == null) return false;
        try {
            AudioFile audio = AudioFileIO.read(file);
            Tag tag = audio.getTag();
            if (tag == null) return false;
            String embedded = value(tag, FieldKey.LYRICS);
            if (embedded.isBlank() || !sameLyrics(embedded, expectedLyrics)) return false;
            return Files.deleteIfExists(new File(stripExt(file) + ".lrc").toPath());
        } catch (Throwable t) {
            MusicMod.LOGGER.debug("Failed to delete timing LRC sidecar for {}", file, t);
            return false;
        }
    }

    /** 进入编辑界面时生成同名 .lrc 文件。 */
    public static void writeLrcForEditor(File file, String lyrics) {
        if (file == null || !file.isFile()) return;
        try {
            writeLrcSidecar(file, lyrics == null ? "" : lyrics);
        } catch (Throwable t) {
            MusicMod.LOGGER.warn("Failed to write editor LRC for {}", file, t);
        }
    }

    /** 保存标签成功后删除编辑时生成或原有的同名 .lrc 文件。 */
    public static boolean deleteLrcForEditor(File file) {
        if (file == null) return false;
        try {
            return Files.deleteIfExists(new File(stripExt(file) + ".lrc").toPath());
        } catch (Throwable t) {
            MusicMod.LOGGER.warn("Failed to delete editor LRC for {}", file, t);
            return false;
        }
    }

    private static boolean sameLyrics(String a, String b) {
        return normalizeLyrics(a).equals(normalizeLyrics(b));
    }

    private static String normalizeLyrics(String s) {
        return s.replace("\r\n", "\n").replace('\r', '\n').trim();
    }

    /** 读取源文件已有标签与封面，供编辑器回显。 */
    public static TagEditData read(File file) {
        TagEditData data = new TagEditData();
        if (file == null || !file.isFile()) return data;
        try {
            AudioFile audio = AudioFileIO.read(file);
            Tag tag = audio.getTag();
            if (tag != null) {
                data.title = value(tag, FieldKey.TITLE);
                data.artist = value(tag, FieldKey.ARTIST);
                data.album = value(tag, FieldKey.ALBUM);
                data.lyrics = value(tag, FieldKey.LYRICS);
                try {
                    var art = tag.getFirstArtwork();
                    if (art != null && art.getBinaryData() != null) {
                        data.cover = art.getBinaryData();
                        data.coverMime = art.getMimeType() == null ? "" : art.getMimeType();
                    }
                } catch (Throwable ignored) {}
            }
        } catch (Throwable t) {
            MusicMod.LOGGER.debug("Failed to read tags from {}", file, t);
        }
        if (data.lyrics.isBlank()) {
            File lrc = new File(stripExt(file) + ".lrc");
            if (lrc.isFile()) {
                try { data.lyrics = Files.readString(lrc.toPath(), StandardCharsets.UTF_8); } catch (IOException ignored) {}
            }
        }
        if (data.cover == null) {
            File cover = new File(stripExt(file) + ".cover.jpg");
            if (cover.isFile()) {
                try {
                    data.cover = Files.readAllBytes(cover.toPath());
                    data.coverMime = "image/jpeg";
                } catch (IOException ignored) {}
            }
        }
        return data;
    }

    private static String value(Tag tag, FieldKey key) {
        try {
            if (tag instanceof WavTag wav && wav.getID3Tag() != null) {
                String id3Value = wav.getID3Tag().getFirst(key);
                if (id3Value != null && !id3Value.isBlank()) return id3Value;
            }
            String v = tag.getFirst(key);
            return v == null ? "" : v;
        } catch (Throwable t) {
            return "";
        }
    }

    private static void set(Tag tag, FieldKey key, String value) {
        try {
            tag.setField(key, value == null ? "" : value);
        } catch (Throwable ignored) {
        }
    }

    /**
     * jaudiotagger always writes RIFF LIST/INFO strings as UTF-8, while Windows
     * reads them using the system ANSI code page (GBK on Chinese Windows). This
     * rewrites the INFO text values as GBK in place of UTF-8 so the artist and
     * title also display correctly outside the game. The embedded ID3 chunk
     * stays Unicode (UTF-16), preserving full Unicode support.
     */
    private static void makeWavInfoAnsiCompatible(File file) throws IOException {
        Path source = file.toPath().toAbsolutePath();
        if (!Files.isRegularFile(source)) return;
        // 打轴预览时音乐仍在播放，Windows 上文件可能正被音频流打开；
        // 此时替换文件会失败（音质/标签写入了，但 INFO 还是 UTF-8）。
        // 因此直接在同一文件句柄上原地收缩 LIST/INFO 并移动后续块，不做重命名。
        try (RandomAccessFile raf = new RandomAccessFile(source.toFile(), "rw")) {
            long fileLength = raf.length();
            if (fileLength < 12) return;
            byte[] riff = new byte[12];
            raf.seek(0);
            raf.readFully(riff);
            if (riff[0] != 'R' || riff[1] != 'I' || riff[2] != 'F' || riff[3] != 'F'
                    || riff[8] != 'W' || riff[9] != 'A' || riff[10] != 'V' || riff[11] != 'E') {
                return;
            }
            long position = 12;
            boolean changed = false;
            while (position + 8 <= fileLength) {
                raf.seek(position);
                byte[] header = new byte[8];
                try {
                    raf.readFully(header);
                } catch (EOFException e) {
                    break;
                }
                String id = new String(header, 0, 4, StandardCharsets.ISO_8859_1);
                long size = leInt(header, 4) & 0xFFFFFFFFL;
                long dataStart = position + 8;
                long paddedSize = size + (size & 1L);
                long next = dataStart + paddedSize;
                if (next > fileLength) break;
                if (id.equals("LIST") && size >= 4 && size <= 1024 * 1024) {
                    byte[] data = new byte[(int) size];
                    raf.seek(dataStart);
                    raf.readFully(data);
                    byte[] converted = convertWavInfoToAnsi(data);
                    if (!Arrays.equals(data, converted)) {
                        long newSize = converted.length;
                        long newPadded = newSize + (newSize & 1L);
                        if (newPadded <= paddedSize) {
                            raf.seek(position);
                            raf.write(id.getBytes(StandardCharsets.ISO_8859_1));
                            writeLittleEndian(raf, (int) newSize);
                            raf.seek(dataStart);
                            raf.write(converted);
                            if ((newSize & 1L) != 0) raf.write(0);
                            long delta = paddedSize - newPadded;
                            if (delta > 0) {
                                shiftFileLeft(raf, next, fileLength - next, delta);
                                fileLength -= delta;
                                raf.setLength(fileLength);
                            }
                            changed = true;
                            position = dataStart + newPadded;
                            continue;
                        }
                    }
                }
                position = next;
            }
            if (changed) {
                raf.seek(4);
                writeLittleEndian(raf, (int) (fileLength - 8));
            }
        }
    }

    private static void shiftFileLeft(RandomAccessFile raf, long sourceStart, long length, long delta) throws IOException {
        if (delta <= 0 || length <= 0) return;
        byte[] buffer = new byte[65536];
        long remaining = length;
        long pos = sourceStart;
        while (remaining > 0) {
            int n = (int) Math.min(buffer.length, remaining);
            raf.seek(pos);
            raf.readFully(buffer, 0, n);
            raf.seek(pos - delta);
            raf.write(buffer, 0, n);
            pos += n;
            remaining -= n;
        }
    }

    private static byte[] convertWavInfoToAnsi(byte[] data) {
        if (data.length < 4) return data;
        if (!"INFO".equals(new String(data, 0, 4, StandardCharsets.ISO_8859_1))) return data;
        ByteArrayOutputStream out = new ByteArrayOutputStream(data.length);
        out.write(data, 0, 4);
        int p = 4;
        while (p + 8 <= data.length) {
            String subId = new String(data, p, 4, StandardCharsets.ISO_8859_1);
            long subSizeL = leInt(data, p + 4) & 0xFFFFFFFFL;
            if (subSizeL > data.length - p - 8) {
                out.write(data, p, data.length - p);
                return out.toByteArray();
            }
            int subSize = (int) subSizeL;
            byte[] value = Arrays.copyOfRange(data, p + 8, p + 8 + subSize);
            byte[] converted = convertWavInfoValue(subId, value);
            out.write(data, p, 4);
            writeLittleEndian(out, converted.length);
            out.write(converted, 0, converted.length);
            if ((converted.length & 1) != 0) out.write(0);
            p += 8 + subSize + (subSize & 1);
        }
        if (p < data.length) out.write(data, p, data.length - p);
        return out.toByteArray();
    }

    private static byte[] convertWavInfoValue(String id, byte[] value) {
        if (!isWavInfoTextId(id) || value.length == 0) return value;
        boolean terminated = value[value.length - 1] == 0;
        int len = terminated ? value.length - 1 : value.length;
        byte[] raw = Arrays.copyOf(value, len);
        boolean ascii = true;
        for (byte b : raw) {
            if (b < 0) { ascii = false; break; }
        }
        if (ascii) return value;
        String text = decodeStrict(raw, StandardCharsets.UTF_8);
        if (text == null) text = decodeStrict(raw, GBK);
        if (text == null || text.indexOf('\uFFFD') >= 0) return value;
        byte[] encoded;
        try {
            ByteBuffer bb = GBK.newEncoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .encode(CharBuffer.wrap(text));
            encoded = new byte[bb.remaining()];
            bb.get(encoded);
        } catch (CharacterCodingException e) {
            return value;
        }
        byte[] result = new byte[encoded.length + (terminated ? 1 : 0)];
        System.arraycopy(encoded, 0, result, 0, encoded.length);
        return result;
    }

    private static boolean isWavInfoTextId(String id) {
        switch (id) {
            case "INAM": case "IART": case "IPRD": case "ICMT": case "ICOP":
            case "ISFT": case "IENG": case "ITCH": case "ICRD": case "ISRC":
            case "IKEY": case "ILNG": case "IMED": case "ISRF": case "ISBJ":
            case "ICNT": case "IGNR": case "ITRK": case "IWRI": case "IARL":
            case "ICMS": case "IDIT": case "ISHP":
                return true;
            default:
                return false;
        }
    }

    private static String decodeStrict(byte[] bytes, Charset charset) {
        try {
            return charset.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            return null;
        }
    }

    private static void writeWavChunk(DataOutputStream out, String id, byte[] data) throws IOException {
        out.write(id.getBytes(StandardCharsets.ISO_8859_1));
        writeLittleEndian(out, data.length);
        out.write(data);
        if ((data.length & 1) != 0) out.write(0);
    }

    private static void writeLittleEndian(DataOutputStream out, int value) throws IOException {
        out.write(value & 0xFF);
        out.write((value >>> 8) & 0xFF);
        out.write((value >>> 16) & 0xFF);
        out.write((value >>> 24) & 0xFF);
    }

    private static void writeLittleEndian(ByteArrayOutputStream out, int value) {
        out.write(value & 0xFF);
        out.write((value >>> 8) & 0xFF);
        out.write((value >>> 16) & 0xFF);
        out.write((value >>> 24) & 0xFF);
    }

    private static void writeLittleEndian(RandomAccessFile raf, int value) throws IOException {
        raf.write(value & 0xFF);
        raf.write((value >>> 8) & 0xFF);
        raf.write((value >>> 16) & 0xFF);
        raf.write((value >>> 24) & 0xFF);
    }

    private static int leInt(byte[] bytes, int offset) {
        return (bytes[offset] & 0xFF) | ((bytes[offset + 1] & 0xFF) << 8)
                | ((bytes[offset + 2] & 0xFF) << 16) | ((bytes[offset + 3] & 0xFF) << 24);
    }

    private static void writeLrcSidecar(File audio, String lyrics) throws IOException {
        File lrc = new File(stripExt(audio) + ".lrc");
        Files.writeString(lrc.toPath(), lyrics, StandardCharsets.UTF_8);
    }

    private static void writeCoverSidecar(File audio, byte[] bytes) throws IOException {
        File img = new File(stripExt(audio) + ".cover.jpg");
        Files.write(img.toPath(), bytes);
    }

    private static void deleteSidecars(File audio) {
        try { Files.deleteIfExists(new File(stripExt(audio) + ".lrc").toPath()); } catch (IOException ignored) {}
        try { Files.deleteIfExists(new File(stripExt(audio) + ".cover.jpg").toPath()); } catch (IOException ignored) {}
    }

    private static String stripExt(File f) {
        int i = f.getName().lastIndexOf('.');
        return i > 0 ? new File(f.getParentFile(), f.getName().substring(0, i)).getAbsolutePath()
                : f.getAbsolutePath();
    }

    private static String extension(String name) {
        int i = name.lastIndexOf('.');
        return i >= 0 ? name.substring(i + 1).toLowerCase(Locale.ROOT) : "";
    }
}
