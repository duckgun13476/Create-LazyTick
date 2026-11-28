package net.pinkcats.createlazytick.mixin.OptElement.saw;

import com.simibubi.create.content.contraptions.components.saw.SawBlock;
import com.simibubi.create.content.contraptions.base.DirectionalAxisKineticBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.pinkcats.createlazytick.helper.LazyTickScrollerOpenHelper;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SawBlock.class)
public abstract class SawBlockUseMixin extends DirectionalAxisKineticBlock {
    protected SawBlockUseMixin(Properties properties) {
        super(properties);
    }

    // Create 0.4 SawBlock inherits use; provide the override instead of injecting
    // into a method that does not exist in that class.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (LazyTickScrollerOpenHelper.tryOpen(level, pos, player, hand, hit)) {
            return InteractionResult.CONSUME;
        }
        return super.use(state, level, pos, player, hand, hit);
    }
}
