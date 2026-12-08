package io.github.suunxh.caport.fabric.mixin;

import io.github.suunxh.caport.fabric.CaportClient;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class PracticeInputMixin {
    @Shadow @Final public Options options;

    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void caport$drainLocalHotbarAndDrop(CallbackInfo ci) {
        if (CaportClient.instance != null && CaportClient.instance.isLocalPracticeActive()) {
            for (KeyMapping kb : this.options.keyHotbarSlots) {
                while (kb.consumeClick()) { }
            }
            while (this.options.keyDrop.consumeClick()) { }
            while (this.options.keySwapOffhand.consumeClick()) { }
        }
    }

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
