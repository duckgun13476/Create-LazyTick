package net.pinkcats.createlazytick.helper.command;

import java.util.UUID;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.pinkcats.createlazytick.mixin.Create.CommandSourceStackAccessor;

/** Non-player command-source contract; actual accessor application is checked in-game. */
public final class CommandFeedbackRegression {
    public static void main(String[] args) {
        int checks = 0;
        for (boolean silent : new boolean[]{false, true}) {
            for (boolean acceptsSuccess : new boolean[]{false, true}) {
                Sink sink = new Sink(acceptsSuccess);
                Stack stack = new Stack(sink, silent);
                Component message = new TextComponent("port-feedback");
                CommandFeedback.send(stack, message);
                int expected = silent ? 0 : 1;
                if (sink.count != expected || (expected == 1 && sink.last != message)) {
                    throw new AssertionError("System feedback changed: silent=" + silent + ", acceptsSuccess=" + acceptsSuccess);
                }
                checks++;
            }
        }
        System.out.println("Command feedback: " + checks + " checks passed");
    }

    private static final class Sink implements CommandSource {
        private final boolean acceptsSuccess;
        private int count;
        private Component last;
        Sink(boolean acceptsSuccess) { this.acceptsSuccess = acceptsSuccess; }
        public void sendMessage(Component message, UUID sender) { count++; last = message; }
        public boolean acceptsSuccess() { return acceptsSuccess; }
        public boolean acceptsFailure() { return true; }
        public boolean shouldInformAdmins() { return false; }
    }

    private static final class Stack extends CommandSourceStack implements CommandSourceStackAccessor {
        private final Sink sink;
        private final boolean silent;
        Stack(Sink sink, boolean silent) {
            super(sink, Vec3.ZERO, Vec2.ZERO, null, 4, "port-test", new TextComponent("port-test"), null, null);
            this.sink = sink;
            this.silent = silent;
        }
        public boolean createLazyTick$isSilent() { return silent; }
        public CommandSource createLazyTick$getSource() { return sink; }
    }
}
