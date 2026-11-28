package net.pinkcats.createlazytick.helper;

import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.network.chat.MutableComponent;

/** Minecraft-version adapter for server-side clock feedback text. */
public final class ClockText {
    private ClockText() {
    }

    public static MutableComponent translatable(String key, Object... args) {
        return new TranslatableComponent(key, args);
    }

    public static MutableComponent literal(String text) {
        return new TextComponent(text);
    }
}
