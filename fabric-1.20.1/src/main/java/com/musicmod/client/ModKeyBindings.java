package com.musicmod.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.musicmod.compat.Dist;
import com.musicmod.compat.OnlyIn;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

/** 客户端按键绑定。默认 F8 打开播放器，可在“选项 - 控制”中重新绑定。 */
@OnlyIn(Dist.CLIENT)
public class ModKeyBindings {

    public static final KeyMapping OPEN_PLAYER = new KeyMapping(
            "key.musicmod.open_player",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_F8,
            "key.categories.musicmod");

    public static final KeyMapping PREV_TRACK = new KeyMapping(
            "key.musicmod.prev_track", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UP, "key.categories.musicmod");
    public static final KeyMapping NEXT_TRACK = new KeyMapping(
            "key.musicmod.next_track", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_DOWN, "key.categories.musicmod");
    public static final KeyMapping SEEK_BACK = new KeyMapping(
            "key.musicmod.seek_back", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_LEFT, "key.categories.musicmod");
    public static final KeyMapping SEEK_FORWARD = new KeyMapping(
            "key.musicmod.seek_forward", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_RIGHT, "key.categories.musicmod");

    public static final KeyMapping IMMERSIVE = new KeyMapping(
            "key.musicmod.immersive",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_F9,
            "key.categories.musicmod");

    public static final KeyMapping CYCLE_PLAY_MODE = new KeyMapping(
            "key.musicmod.cycle_play_mode",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_N,
            "key.categories.musicmod");

    public static void register() {
        KeyBindingHelper.registerKeyBinding(OPEN_PLAYER);
        KeyBindingHelper.registerKeyBinding(IMMERSIVE);
        KeyBindingHelper.registerKeyBinding(CYCLE_PLAY_MODE);
        KeyBindingHelper.registerKeyBinding(PREV_TRACK);
        KeyBindingHelper.registerKeyBinding(NEXT_TRACK);
        KeyBindingHelper.registerKeyBinding(SEEK_BACK);
        KeyBindingHelper.registerKeyBinding(SEEK_FORWARD);
    }
}
