package com.musicmod.mixin;

import com.musicmod.client.ClientEventHandler;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public class MouseHandlerMixin {
    @Inject(method = "onButton", at = @At("HEAD"))
    private void musicmod$mousePress(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
        if (action != 0) ClientEventHandler.markActivity();
    }

    @Inject(method = "onScroll", at = @At("HEAD"))
    private void musicmod$mouseScroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
        ClientEventHandler.markActivity();
    }

    @Inject(method = "onMove", at = @At("HEAD"))
    private void musicmod$mouseMove(long window, double x, double y, double dx, double dy, CallbackInfo ci) {
        ClientEventHandler.markActivity();
    }
}
