package net.pinkcats.createlazytick.mixin.OptElement.arm;

import com.simibubi.create.content.logistics.block.mechanicalArm.ArmInteractionPoint;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = ArmInteractionPoint.class, remap = false)
public interface ArmInteractionPointAccessor {
    @Accessor("pos")
    BlockPos createLazyTick$getPos();
}
