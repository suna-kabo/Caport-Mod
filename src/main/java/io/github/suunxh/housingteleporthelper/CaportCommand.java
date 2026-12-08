package io.github.suunxh.housingteleporthelper;

import io.github.suunxh.housingteleporthelper.core.PracticeHudConfig;
import net.minecraft.command.*;
import net.minecraft.util.*;
import java.util.List;

public final class CaportCommand extends CommandBase {
    private final Runnable openConfigAction;
    public CaportCommand(Runnable openConfigAction) { this.openConfigAction = openConfigAction; }
    @Override public String getCommandName() { return "caport"; }
    @Override public String getCommandUsage(ICommandSender sender) { return "/caport [help]"; }
    @Override public int getRequiredPermissionLevel() { return 0; }
    @Override public boolean canCommandSenderUseCommand(ICommandSender sender) { return true; }

    @Override public void processCommand(ICommandSender sender, String[] args) {
        if (args.length == 0) { openConfigAction.run(); return; }
        if (args.length == 1 && args[0].equalsIgnoreCase("help")) {
            for (String line : PracticeHudConfig.helpLines()) sender.addChatMessage(new ChatComponentText(KeybindHandler.PREFIX + line));
            return;
        }
        sender.addChatMessage(new ChatComponentText(KeybindHandler.PREFIX + "Usage: " + getCommandUsage(sender)));
    }

    @Override public List<String> addTabCompletionOptions(ICommandSender sender, String[] args, BlockPos pos) {
        return args.length == 1 ? getListOfStringsMatchingLastWord(args, "help") : null;
    }
}
