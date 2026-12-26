package net.pinkcats.createlazytick.mixin.OptElement.belt;

import com.simibubi.create.content.kinetics.belt.transport.BeltMovementHandler.TransportedEntityInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = TransportedEntityInfo.class, remap = false)
public interface TransportedEntityInfoAccessor {
    @Accessor("lastCollidedPos") BlockPos createLazyTick$getLastCollidedPos();

    @Accessor("ticksSinceLastCollision")
    int createLazyTick$getTicksSinceLastCollision();

    @Accessor("ticksSinceLastCollision")
    void createLazyTick$setTicksSinceLastCollision(int ticksSinceLastCollision);

    @Accessor("lastCollidedState")
    BlockState createLazyTick$getLastCollidedState();
}
