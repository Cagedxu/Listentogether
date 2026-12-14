package com.musicmod;

import com.musicmod.command.MusicCommand;
import com.musicmod.config.MusicModConfig;
import com.musicmod.network.NetworkHandler;
import com.musicmod.server.MusicServerManager;
import com.musicmod.server.ServerEventHandler;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

/** Fabric 通用入口。 */
public class MusicModFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        MusicModConfig.load();
        NetworkHandler.registerCommon();
        ServerEventHandler.register();

        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) ->
                MusicCommand.register(dispatcher));

        ServerLifecycleEvents.SERVER_STARTING.register(server ->
                NetworkHandler.setServer(server));
        // 必须在 SERVER_STARTED 读取 SavedData：SERVER_STARTING 阶段主世界尚未创建，
        // server.overworld() 为 null，会导致 PlayModeData.get NPE。
        ServerLifecycleEvents.SERVER_STARTED.register(server ->
                MusicServerManager.getInstance().onServerStart(server));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            MusicServerManager.getInstance().onServerStop();
            NetworkHandler.setServer(null);
        });

        MusicMod.LOGGER.info("一起听 Fabric initialized");
    }
}
