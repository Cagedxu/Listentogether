package com.musicmod.client;

import com.musicmod.MusicMod;
import com.musicmod.client.gui.PauseMusicButton;
import net.minecraft.client.gui.screens.PauseScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** 在 NeoForge 的暂停菜单中添加快捷入口。 */
@EventBusSubscriber(modid = MusicMod.MOD_ID, value = Dist.CLIENT)
public final class PauseMenuEvents {
    private PauseMenuEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof PauseScreen) {
            event.addListener(PauseMusicButton.forScreen(event.getScreen()));
        }
    }
}
