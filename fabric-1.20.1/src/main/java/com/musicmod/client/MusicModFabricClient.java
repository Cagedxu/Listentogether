package com.musicmod.client;

import com.musicmod.network.NetworkHandler;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

/** Fabric 客户端入口。 */
public class MusicModFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        NetworkHandler.registerClient();
        ModKeyBindings.register();

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
                ClientEventHandler.onClientPlayerLoggedIn());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
                ClientEventHandler.onClientPlayerLoggedOut());
        ClientTickEvents.END_CLIENT_TICK.register(client ->
                ClientEventHandler.onClientTick());
        HudRenderCallback.EVENT.register((guiGraphics, tickDelta) ->
                ClientEventHandler.onRenderGui(guiGraphics));
    }
}
