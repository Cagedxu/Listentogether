package com.musicmod.mixin;

import com.musicmod.client.gui.ImmersiveScreen;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setPosition(Vec3 pos);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void musicmod$immersiveCamera(CameraRenderState state, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (Minecraft.getInstance().gui.screen() instanceof ImmersiveScreen screen) {
            ImmersiveScreen.CameraFrame frame = screen.cameraFrame();
            setPosition(frame.position());
            setRotation(frame.yaw(), frame.pitch());
        }
    }
}
