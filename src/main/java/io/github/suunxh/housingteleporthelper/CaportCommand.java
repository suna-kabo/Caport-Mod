package io.github.suunxh.housingteleporthelper;

import io.github.suunxh.housingteleporthelper.core.PracticeHudConfig;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import java.util.List;

/** Client-local settings command; never sends its arguments to a server. */
public final class CaportCommand extends CommandBase {
    private final Runnable openConfigAction;

    public CaportCommand(Runnable openConfigAction) {
        this.openConfigAction = openConfigAction;
    }

    @Override public String getCommandName() { return "caport"; }
    @Override public String getCommandUsage(ICommandSender sender) { return "/caport [help]"; }
    @Override public int getRequiredPermissionLevel() { return 0; }
    @Override public boolean canCommandSenderUseCommand(ICommandSender sender) { return true; }

    @Override public void processCommand(ICommandSender sender, String[] args) {
        if (args.length == 0) {
            openConfigAction.run();
            return;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("help")) {
            for (String line : PracticeHudConfig.helpLines()) {
                message(sender, line);
            }
            return;
        }
        message(sender, "Usage: " + getCommandUsage(sender));
    }

    private void message(ICommandSender sender, String text) {
        sender.addChatMessage(new ChatComponentText(ChatFeedback.PREFIX + text));
    }

    @Override public List<String> addTabCompletionOptions(ICommandSender sender, String[] args, BlockPos pos) {
        if (args.length == 1) return getListOfStringsMatchingLastWord(args, "help");
        return null;
    }
}
