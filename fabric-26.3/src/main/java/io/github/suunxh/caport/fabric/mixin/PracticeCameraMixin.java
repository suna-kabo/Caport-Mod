package io.github.suunxh.caport.fabric.mixin;

import io.github.suunxh.caport.fabric.CaportClient;
import io.github.suunxh.housingteleporthelper.core.Vec3d;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class PracticeCameraMixin {
    @Shadow private boolean detached;
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Shadow protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "update", at = @At("TAIL"))
    private void caport$overrideCamera(DeltaTracker deltaTracker, CallbackInfo ci) {
        if (CaportClient.instance != null && CaportClient.instance.isLocalPracticeActive()) {
            float pt = deltaTracker.getGameTimeDeltaPartialTick(true);
            Vec3d eye = CaportClient.instance.localEyePosition(pt);
            setRotation(CaportClient.instance.localYaw(pt), CaportClient.instance.localPitch(pt));
            setPosition(eye.x, eye.y, eye.z);
            this.detached = true;
        }
    }
}
