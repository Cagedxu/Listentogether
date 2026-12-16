package com.musicmod.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.musicmod.compat.Dist;
import com.musicmod.compat.OnlyIn;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/** 客户端按键绑定。默认 F8 打开播放器，可在“选项 - 控制”中重新绑定。 */
@OnlyIn(Dist.CLIENT)
public class ModKeyMappings {

    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath("musicmod", "keys"));

    public static final KeyMapping OPEN_PLAYER = new KeyMapping(
            "key.musicmod.open_player",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_F8,
            CATEGORY);

    public static final KeyMapping PREV_TRACK = new KeyMapping(
            "key.musicmod.prev_track", InputConstants.Type.KEYBOARD,
            InputConstants.KEY_UP, CATEGORY);
    public static final KeyMapping NEXT_TRACK = new KeyMapping(
            "key.musicmod.next_track", InputConstants.Type.KEYBOARD,
            InputConstants.KEY_DOWN, CATEGORY);
    public static final KeyMapping SEEK_BACK = new KeyMapping(
            "key.musicmod.seek_back", InputConstants.Type.KEYBOARD,
            InputConstants.KEY_LEFT, CATEGORY);
    public static final KeyMapping SEEK_FORWARD = new KeyMapping(
            "key.musicmod.seek_forward", InputConstants.Type.KEYBOARD,
            InputConstants.KEY_RIGHT, CATEGORY);

    public static final KeyMapping IMMERSIVE = new KeyMapping(
            "key.musicmod.immersive",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_F9,
            CATEGORY);

    public static final KeyMapping CYCLE_PLAY_MODE = new KeyMapping(
            "key.musicmod.cycle_play_mode",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_K,
            CATEGORY);

    private static boolean reloadAttempted;

    /** 26.3: if client init ran after Options.load, reload Options once to merge mod keys. */
    public static void ensureRegisteredInOptions(net.minecraft.client.Minecraft client) {
        if (reloadAttempted || client == null || client.options == null) return;
        for (KeyMapping mapping : client.options.keyMappings) {
            if (mapping == OPEN_PLAYER) return;
        }
        reloadAttempted = true;
        com.musicmod.MusicMod.LOGGER.warn("Key mappings are not in Options.keyMappings; reloading options once");
        client.options.load();
    }

    public static void register() {
        KeyMappingHelper.registerKeyMapping(OPEN_PLAYER);
        KeyMappingHelper.registerKeyMapping(IMMERSIVE);
        KeyMappingHelper.registerKeyMapping(CYCLE_PLAY_MODE);
        KeyMappingHelper.registerKeyMapping(PREV_TRACK);
        KeyMappingHelper.registerKeyMapping(NEXT_TRACK);
        KeyMappingHelper.registerKeyMapping(SEEK_BACK);
        KeyMappingHelper.registerKeyMapping(SEEK_FORWARD);
    }
}
