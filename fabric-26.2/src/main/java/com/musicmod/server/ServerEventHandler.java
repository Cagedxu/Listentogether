package com.musicmod.server;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

/**
 * 服务器端事件处理器：监听玩家加入/离开，同步播放状态；
 * 每 tick 检测歌曲播放完毕并按播放模式自动处理。
 */
public final class ServerEventHandler {

    private static boolean registered = false;

    private ServerEventHandler() {}

    public static void register() {
        if (registered) return;
        registered = true;

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                MusicServerManager.getInstance().onPlayerJoined(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                MusicServerManager.getInstance().onPlayerLeft(handler.player));
        ServerTickEvents.END_SERVER_TICK.register(server ->
                MusicServerManager.getInstance().tick());
    }
}
