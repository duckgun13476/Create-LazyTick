package net.pinkcats.createlazytick.mixin.Create;

import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(CommandSourceStack.class)
public interface CommandSourceStackAccessor {
    @Accessor("silent")
    boolean createLazyTick$isSilent();

    @Accessor("source")
    CommandSource createLazyTick$getSource();
}
