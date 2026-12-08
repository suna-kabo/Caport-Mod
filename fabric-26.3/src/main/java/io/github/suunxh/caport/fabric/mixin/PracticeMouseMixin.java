package io.github.suunxh.caport.fabric.mixin;

import io.github.suunxh.caport.fabric.CaportClient;
import net.minecraft.client.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class PracticeMouseMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private double accumulatedDX, accumulatedDY;

    @Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
    private void caport$turnLocal(double movementTime, CallbackInfo ci) {
        if (CaportClient.instance == null || !CaportClient.instance.isLocalPracticeActive()) return;
        double sens = minecraft.options.sensitivity().get() * 0.6 + 0.2, mul = sens * sens * sens * 8.0 * 0.15;
        double dx = accumulatedDX * mul, dy = accumulatedDY * mul * (minecraft.options.invertMouseY().get() ? -1.0 : 1.0);
        accumulatedDX = accumulatedDY = 0.0;
        CaportClient.instance.turnLocalPractice((float) dx, (float) dy);
        ci.cancel();
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void caport$scrollLocal(long w, double h, double v, CallbackInfo ci) {
        if (CaportClient.instance != null && CaportClient.instance.onLocalScroll(v)) ci.cancel();
    }
}
