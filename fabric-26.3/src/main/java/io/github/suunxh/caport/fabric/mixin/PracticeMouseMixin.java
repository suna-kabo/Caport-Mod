package io.github.suunxh.caport.fabric.mixin;

import io.github.suunxh.caport.fabric.CaportClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class PracticeMouseMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private double accumulatedDX;
    @Shadow private double accumulatedDY;

    @Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
    private void caport$turnLocal(double movementTime, CallbackInfo ci) {
        if (CaportClient.instance != null && CaportClient.instance.isLocalPracticeActive()) {
            double sens = this.minecraft.options.sensitivity().get() * 0.6 + 0.2;
            double mult = sens * sens * sens * 8.0;
            double dx = this.accumulatedDX * mult * 0.15;
            double dy = this.accumulatedDY * mult * 0.15 * (this.minecraft.options.invertMouseY().get() ? -1.0 : 1.0);
            this.accumulatedDX = 0.0;
            this.accumulatedDY = 0.0;
            CaportClient.instance.turnLocalPractice((float) dx, (float) dy);
            ci.cancel();
        }
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void caport$scrollLocal(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (CaportClient.instance != null && CaportClient.instance.onLocalScroll(vertical)) {
            ci.cancel();
        }
    }
}
