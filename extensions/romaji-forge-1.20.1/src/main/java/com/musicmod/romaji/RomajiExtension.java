package com.musicmod.romaji;

import com.musicmod.api.RomajiSupport;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** 「一起听」罗马音拓展入口。依赖主模组的 RomajiSupport API。 */
@Mod(RomajiExtension.MOD_ID)
public class RomajiExtension {
    public static final String MOD_ID = "listentogether_romaji";

    public RomajiExtension() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            RomajiSupport.register(new KuromojiRomajiProvider());
        }
    }
}
