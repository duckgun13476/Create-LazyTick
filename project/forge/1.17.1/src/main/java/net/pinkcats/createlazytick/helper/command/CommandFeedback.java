package net.pinkcats.createlazytick.helper.command;

import net.minecraft.Util;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.pinkcats.createlazytick.mixin.Create.CommandSourceStackAccessor;

/** Preserves 1.19.2 sendSystemMessage semantics on the 1.18.2 command API. */
final class CommandFeedback {
    private CommandFeedback() {
    }

    static void send(CommandSourceStack source, Component message) {
        CommandSourceStackAccessor access = (CommandSourceStackAccessor) source;
        if (access.createLazyTick$isSilent()) return;
        if (source.getEntity() instanceof ServerPlayer player) {
            player.sendMessage(message, Util.NIL_UUID);
        } else {
            access.createLazyTick$getSource().sendMessage(message, Util.NIL_UUID);
        }
    }
}
