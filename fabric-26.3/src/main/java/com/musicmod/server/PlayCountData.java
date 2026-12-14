package com.musicmod.server;

import com.mojang.serialization.Codec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;

/** 每个存档独立保存的歌曲播放次数。 */
public class PlayCountData extends SavedData {
    private static final Codec<PlayCountData> CODEC =
            CompoundTag.CODEC.xmap(PlayCountData::load, PlayCountData::saveToTag);
    private static final SavedDataType<PlayCountData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("musicmod", "play_counts"),
            PlayCountData::new, CODEC, DataFixTypes.LEVEL);

    private final Map<String, Integer> counts = new HashMap<>();

    public static PlayCountData get(MinecraftServer server) {
        if (server == null || server.overworld() == null) {
            return new PlayCountData();
        }
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    private static PlayCountData load(CompoundTag tag) {
        PlayCountData data = new PlayCountData();
        for (String key : tag.keySet()) {
            data.counts.put(key, Math.max(0, tag.getIntOr(key, 0)));
        }
        return data;
    }

    private static CompoundTag saveToTag(PlayCountData data) {
        CompoundTag tag = new CompoundTag();
        for (Map.Entry<String, Integer> entry : data.counts.entrySet()) {
            tag.putInt(entry.getKey(), entry.getValue());
        }
        return tag;
    }

    public int get(String songName) {
        return counts.getOrDefault(songName, 0);
    }

    public int increment(String songName) {
        int next = get(songName) + 1;
        counts.put(songName, next);
        setDirty();
        return next;
    }

    public static Map<String, Integer> snapshot(MinecraftServer server) {
        return get(server).snapshot();
    }

    public Map<String, Integer> snapshot() {
        return new HashMap<>(counts);
    }
}
