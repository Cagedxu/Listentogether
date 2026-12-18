package com.musicmod.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * NeoForge 1.21.1's Screen.render() calls renderBackground() after custom content has already
 * been drawn. The default implementation blurs the framebuffer, which blurs that custom content.
 * Our screens draw their own background at the start of render(), so use a non-blurring dim
 * overlay and let super.render() only draw the registered widgets.
 */
public abstract class BaseMusicScreen extends Screen {
    protected BaseMusicScreen(Component title) {
        super(title);
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(guiGraphics);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        for (Renderable renderable : this.renderables) {
            renderable.render(guiGraphics, mouseX, mouseY, partialTick);
        }
    }
}
