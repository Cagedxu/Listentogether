package com.musicmod.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public final class BlitCompat {
    private BlitCompat() {}
    public static void blit(GuiGraphicsExtractor g, Identifier tex, int x, int y, int w, int h,
                            float u, float v, float uw, float vh, float tw, float th) {
        if (tex == null || tw <= 0 || th <= 0) return;
        g.blit(tex, x, y, x + w, y + h, u / tw, (u + uw) / tw, v / th, (v + vh) / th);
    }
}
