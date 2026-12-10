package io.github.suunxh.caport.fabric.mixin;

import io.github.suunxh.caport.fabric.CaportClient;
import net.minecraft.client.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(Minecraft.class)
public abstract class PracticeInputMixin {
    @Shadow @Final public Options options;

    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void caport$drainLocal(CallbackInfo ci) {
        if (CaportClient.instance == null || !CaportClient.instance.isCameraDetached()) return;
        if (CaportClient.instance.isLocalPracticeActive()) for (KeyMapping kb : options.keyHotbarSlots) while (kb.consumeClick()) { }
        while (options.keyDrop.consumeClick()) { }
        while (options.keySwapOffhand.consumeClick()) { }
        while (options.keyAttack.consumeClick()) { }
        while (options.keyUse.consumeClick()) { }
        while (options.keyPickItem.consumeClick()) { }
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void caport$continueAttack(boolean leftClick, CallbackInfo ci) { if (CaportClient.instance != null && CaportClient.instance.isCameraDetached()) ci.cancel(); }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void caport$useItem(CallbackInfo ci) { if (CaportClient.instance != null && CaportClient.instance.onRightClickUseItem()) ci.cancel(); }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void caport$attack(CallbackInfoReturnable<Boolean> cir) { if (CaportClient.instance != null && CaportClient.instance.isCameraDetached()) cir.setReturnValue(false); }

    @Inject(method = "pickBlockOrEntity", at = @At("HEAD"), cancellable = true)
    private void caport$pick(CallbackInfo ci) { if (CaportClient.instance != null && CaportClient.instance.isCameraDetached()) ci.cancel(); }
}
