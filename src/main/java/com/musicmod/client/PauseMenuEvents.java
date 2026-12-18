package com.musicmod.client;

import com.musicmod.MusicMod;
import com.musicmod.client.gui.PauseMusicButton;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 在 Forge 的暂停菜单中添加快捷入口。 */
@Mod.EventBusSubscriber(modid = MusicMod.MOD_ID, value = Dist.CLIENT)
public final class PauseMenuEvents {
    private PauseMenuEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof PauseScreen) {
            event.addListener(PauseMusicButton.forScreen(event.getScreen()));
        }
    }
}
