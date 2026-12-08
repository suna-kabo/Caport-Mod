package io.github.suunxh.caport.fabric.mixin;

import io.github.suunxh.caport.fabric.CaportClient;
import io.github.suunxh.housingteleporthelper.core.Vec3d;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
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
    @Shadow protected abstract void move(float zoom, float dy, float dx);
    @Shadow private float getMaxZoom(float maxZoom) { return maxZoom; }

    @Inject(method = "update", at = @At("TAIL"))
    private void caport$overrideCamera(DeltaTracker deltaTracker, CallbackInfo ci) {
        if (CaportClient.instance != null && CaportClient.instance.isLocalPracticeActive()) {
            float pt = deltaTracker.getGameTimeDeltaPartialTick(true);
            Vec3d eye = CaportClient.instance.localEyePosition(pt);
            float yaw = CaportClient.instance.localYaw(pt);
            float pitch = CaportClient.instance.localPitch(pt);
            CameraType type = Minecraft.getInstance().options.getCameraType();
            if (type.isMirrored()) {
                setRotation(yaw + 180.0F, -pitch);
            } else {
                setRotation(yaw, pitch);
            }
            setPosition(eye.x, eye.y, eye.z);
            if (!type.isFirstPerson()) {
                move(-getMaxZoom(4.0F), 0.0F, 0.0F);
            }
            this.detached = true;
        }
    }
}
