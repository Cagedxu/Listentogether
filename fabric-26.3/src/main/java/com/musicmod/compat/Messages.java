package com.musicmod.compat;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** 26.3 移除了 Player.displayClientMessage；这里保留旧调用的语义。 */
public final class Messages {
    private Messages() {}

    public static void display(Player player, Component message, boolean overlay) {
        if (!(player instanceof LocalPlayer local)) return;
        if (overlay) local.sendOverlayMessage(message);
        else local.sendSystemMessage(message);
    }
}
