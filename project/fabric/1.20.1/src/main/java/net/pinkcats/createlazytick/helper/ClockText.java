package net.pinkcats.createlazytick.helper;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Minecraft-version adapter for server-side clock feedback text. */
public final class ClockText {
    private ClockText() {
    }

    public static MutableComponent translatable(String key, Object... args) {
        return Component.translatable(key, args);
    }

    public static MutableComponent literal(String text) {
        return Component.literal(text);
    }
}
