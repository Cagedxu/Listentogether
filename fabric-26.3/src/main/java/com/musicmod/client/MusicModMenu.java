package com.musicmod.client;

import com.musicmod.client.gui.MusicModConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.minecraft.client.gui.screens.Screen;

/** Optional Mod Menu entrypoint for the Fabric 26.3 build. */
public class MusicModMenu implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return (Screen parent) -> new MusicModConfigScreen(parent);
    }
}
