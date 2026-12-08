package io.github.suunxh.caport.fabric.mixin;

import io.github.suunxh.caport.fabric.CaportClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class PracticeInputMixin {
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void caport$interceptUseItem(CallbackInfo ci) {
        if (CaportClient.instance != null && CaportClient.instance.onRightClickUseItem()) {
            ci.cancel();
        }
    }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void caport$blockLocalAttack(CallbackInfoReturnable<Boolean> cir) {
        if (CaportClient.instance != null && CaportClient.instance.isLocalPracticeActive()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "pickBlockOrEntity", at = @At("HEAD"), cancellable = true)
    private void caport$blockLocalPick(CallbackInfo ci) {
        if (CaportClient.instance != null && CaportClient.instance.isLocalPracticeActive()) {
            ci.cancel();
        }
    }
}
