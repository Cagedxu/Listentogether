package com.musicmod.client;

import com.musicmod.network.NetworkHandler;
import com.musicmod.network.RawPayload;
import com.musicmod.server.LocalMusicServer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.resources.Identifier;

/** Fabric 客户端入口。 */
public class MusicModFabricClient implements ClientModInitializer {
    private static int backendProbeTicks = -1;

    @Override
    public void onInitializeClient() {
        NetworkHandler.registerClient();
        ModKeyMappings.register();

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            ClientEventHandler.onClientPlayerLoggedIn();
            backendProbeTicks = 30;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            backendProbeTicks = -1;
            LocalMusicServer.getInstance().deactivate();
            ClientEventHandler.onClientPlayerLoggedOut();
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ModKeyMappings.ensureRegisteredInOptions(client);
            ClientEventHandler.onClientTick();
            if (backendProbeTicks > 0 && --backendProbeTicks == 0) {
                boolean serverHasMod = net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
                        .canSend(RawPayload.TYPE);
                if (serverHasMod) {
                    LocalMusicServer.getInstance().deactivate();
                } else {
                    LocalMusicServer.getInstance().activate(client.gameDirectory.toPath());
                }
            }
            LocalMusicServer.getInstance().tick();
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("musicmod", "lyrics"),
                (guiGraphics, tickDelta) -> ClientEventHandler.onRenderGui(guiGraphics));
    }
}
