package com.musicmod.mixin;

import com.musicmod.client.gui.PauseMusicButton;
import net.minecraft.client.gui.screens.PauseScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 在 Fabric 版本的暂停菜单中添加快捷入口。 */
@Mixin(value = PauseScreen.class, priority = 2000)
public abstract class PauseScreenMixin {
    @Inject(method = "init", at = @At("TAIL"))
    private void musicmod$addPauseMusicButton(CallbackInfo ci) {
        ((ScreenInvoker) this).musicmod$addRenderableWidget(
                PauseMusicButton.forScreen((net.minecraft.client.gui.screens.Screen) (Object) this));
    }
}
