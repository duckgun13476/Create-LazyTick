package net.pinkcats.createlazytick.mixin.OptElement.basin;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.simple.DeferralBehaviour;
import net.pinkcats.createlazytick.bridge.Basin.ICltFastBasinUpdater;
import net.pinkcats.createlazytick.bridge.Create.ICltCustomBehaviourTick;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.function.Supplier;

/**
 * Dispatches DeferralBehaviour.tick() through ICltCustomBehaviourTick so basinChecker
 * updates bypass Mixin CallbackInfoReturnable allocations on BasinOperatingBlockEntity.updateBasin().
 */
@Mixin(value = DeferralBehaviour.class, remap = false)
public abstract class DeferralBehaviourOptMixin extends BlockEntityBehaviour implements ICltCustomBehaviourTick {

    @Shadow(remap = false)
    private boolean needsUpdate;

    @Shadow(remap = false)
    private Supplier<Boolean> callback;

    @Unique
    private static final ClassValue<Boolean> CLT$SAME_TICK_CLASS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                return type.getMethod("tick").getDeclaringClass() == DeferralBehaviour.class;
            } catch (NoSuchMethodException e) {
                return Boolean.FALSE;
            }
        }
    };

    protected DeferralBehaviourOptMixin(SmartBlockEntity be) {
        super(be);
    }

    @Override
    public boolean clt$tryCustomBehaviourTick() {
        if (!ServerConfig.getEnableLazyTick() || !CLT$SAME_TICK_CLASS.get(this.getClass())) {
            return false;
        }
        super.tick();
        if (this.needsUpdate) {
            if (this.blockEntity instanceof ICltFastBasinUpdater updater
                    && updater.clt$isBasinChecker((DeferralBehaviour) (Object) this)) {
                int res = updater.clt$tryFastUpdateBasin();
                if (res == 1) {
                    this.needsUpdate = false;
                } else if (res < 0) {
                    if (Boolean.TRUE.equals(this.callback.get())) {
                        this.needsUpdate = false;
                    }
                }
            } else {
                if (Boolean.TRUE.equals(this.callback.get())) {
                    this.needsUpdate = false;
                }
            }
        }
        return true;
    }
}
