package com.musicmod.mixin;

import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** 暴露 Screen.addRenderableWidget 供暂停菜单 mixin 调用。 */
@Mixin(Screen.class)
public interface ScreenInvoker {
    @Invoker("addRenderableWidget")
    GuiEventListener musicmod$addRenderableWidget(GuiEventListener widget);
}
