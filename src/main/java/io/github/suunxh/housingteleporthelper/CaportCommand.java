package io.github.suunxh.housingteleporthelper;

import io.github.suunxh.housingteleporthelper.core.PracticeHudConfig;
import net.minecraft.command.*;
import net.minecraft.util.*;
import java.util.List;

public final class CaportCommand extends CommandBase {
    private final KeybindHandler handler;
    public CaportCommand(KeybindHandler handler) { this.handler = handler; }
    @Override public String getCommandName() { return "caport"; }
    @Override public String getCommandUsage(ICommandSender sender) { return "/caport [flight [on|off] | help]"; }
    @Override public int getRequiredPermissionLevel() { return 0; }
    @Override public boolean canCommandSenderUseCommand(ICommandSender sender) { return true; }

    @Override public void processCommand(ICommandSender sender, String[] args) {
        if (args.length == 0) { handler.requestOpenConfig(); return; }
        if (args.length == 1 && args[0].equalsIgnoreCase("help")) {
            for (String line : PracticeHudConfig.helpLines()) sender.addChatMessage(new ChatComponentText(KeybindHandler.PREFIX + line));
            return;
        }
        if (args[0].equalsIgnoreCase("flight")) {
            if (args.length == 1) { handler.setLocalFlight(null); return; }
            if (args.length == 2 && args[1].equalsIgnoreCase("on")) { handler.setLocalFlight(true); return; }
            if (args.length == 2 && args[1].equalsIgnoreCase("off")) { handler.setLocalFlight(false); return; }
        }
        sender.addChatMessage(new ChatComponentText(KeybindHandler.PREFIX + "Usage: " + getCommandUsage(sender)));
    }

    @Override public List<String> addTabCompletionOptions(ICommandSender sender, String[] args, BlockPos pos) {
        if (args.length == 1) return getListOfStringsMatchingLastWord(args, "flight", "help");
        if (args.length == 2 && args[0].equalsIgnoreCase("flight")) return getListOfStringsMatchingLastWord(args, "on", "off");
        return null;
    }
}
