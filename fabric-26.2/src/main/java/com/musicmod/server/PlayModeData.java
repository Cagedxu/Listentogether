package com.musicmod.server;

import com.mojang.serialization.Codec;
import com.musicmod.PlayMode;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Per-save persistence for the active playback mode. */
public final class PlayModeData extends SavedData {
    private static final String MODE_TAG = "mode";
    private static final Codec<PlayModeData> CODEC =
            CompoundTag.CODEC.xmap(PlayModeData::load, PlayModeData::saveToTag);
    private static final SavedDataType<PlayModeData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("musicmod", "play_mode"),
            PlayModeData::new, CODEC, DataFixTypes.LEVEL);

    private PlayMode mode;

    public PlayModeData() {
    }

    public PlayModeData(PlayMode mode) {
        this.mode = mode;
    }

    public static PlayModeData get(MinecraftServer server) {
        if (server == null || server.overworld() == null) {
            return new PlayModeData();
        }
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    private static PlayModeData load(CompoundTag tag) {
        PlayMode mode = tag.contains(MODE_TAG)
                ? PlayMode.fromName(tag.getStringOr(MODE_TAG, ""))
                : null;
        return new PlayModeData(mode);
    }

    private static CompoundTag saveToTag(PlayModeData data) {
        CompoundTag tag = new CompoundTag();
        if (data.mode != null) {
            tag.putString(MODE_TAG, data.mode.name());
        }
        return tag;
    }

    public PlayMode getMode(PlayMode fallback) {
        return mode == null ? fallback : mode;
    }

    public void setMode(PlayMode mode) {
        if (this.mode != mode) {
            this.mode = mode;
            setDirty();
        }
    }
}
