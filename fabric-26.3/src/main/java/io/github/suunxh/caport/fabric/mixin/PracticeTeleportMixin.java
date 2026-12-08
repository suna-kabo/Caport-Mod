package io.github.suunxh.caport.fabric.mixin;

import io.github.suunxh.caport.fabric.CaportClient;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class PracticeTeleportMixin {
    @Inject(method = "handleMovePlayer", at = @At("TAIL"))
    private void caport$onServerTeleport(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
        if (CaportClient.instance != null) {
            CaportClient.instance.onServerTeleport();
        }
    }
}
