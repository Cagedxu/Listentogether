package com.musicmod.mixin;

import com.musicmod.client.ClientEventHandler;
import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {
    @Inject(method = "keyPress", at = @At("HEAD"))
    private void musicmod$activity(long window, int key, int scancode, int action, int modifiers, CallbackInfo ci) {
        if (action != 0) ClientEventHandler.markActivity();
    }
}
