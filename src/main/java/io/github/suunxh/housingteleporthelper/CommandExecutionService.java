package io.github.suunxh.housingteleporthelper;

import io.github.suunxh.housingteleporthelper.core.*;
import net.minecraft.client.Minecraft;

public final class CommandExecutionService {
    private final ModConfiguration config;
    private final ChatFeedback feedback;
    private final TeleportPreparation preparation = new TeleportPreparation();
    private final CommandDelivery delivery = new CommandDelivery();

    public CommandExecutionService(ModConfiguration config, ChatFeedback feedback) {
        this.config = config;
        this.feedback = feedback;
    }

    public void reset() { delivery.reset(); }

    public boolean execute(Destination destination, MinecraftWorldView world, DestinationValidator validator, long tick) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null || mc.currentScreen != null) return false;
        if (!validator.unchanged(world, destination)) {
            feedback.show("Unsafe destination: the target changed.");
            return false;
        }
        TeleportCommandFormatter.Formatted command;
        try {
            command = preparation.prepare(world, validator, destination, config.commandTemplate, config.precision, config.integerOnly);
        } catch (TeleportPreparation.UnsafeCoordinatesException e) {
            feedback.show("Destination unavailable after coordinate rounding. Use decimal coordinates or more precision.");
            return false;
        } catch (IllegalArgumentException e) {
            feedback.show("Invalid command configuration.");
            return false;
        }
        return delivery.deliver(command.command, tick, config.cooldownTicks, new CommandDelivery.Sink() {
            @Override public void send(String text) { mc.thePlayer.sendChatMessage(text); }
        }) == CommandDelivery.Outcome.SENT;
    }

    public boolean executeRawCommand(String command, long tick) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null || mc.currentScreen != null) return false;
        return delivery.deliver(command, tick, config.cooldownTicks, new CommandDelivery.Sink() {
            @Override public void send(String text) { mc.thePlayer.sendChatMessage(text); }
        }) == CommandDelivery.Outcome.SENT;
    }
}
