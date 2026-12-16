package com.musicmod.romaji;

import com.musicmod.api.RomajiSupport;
import net.fabricmc.api.ClientModInitializer;

/** 「一起听」罗马音拓展入口，依赖主模组的 RomajiSupport API。 */
public class RomajiExtension implements ClientModInitializer {
    public static final String MOD_ID = "listentogether_romaji";

    @Override
    public void onInitializeClient() {
        RomajiSupport.register(new KuromojiRomajiProvider());
    }
}
