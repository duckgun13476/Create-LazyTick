package net.pinkcats.createlazytick.mixin.OptElement.fluid;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import net.minecraft.world.level.Level;
import net.pinkcats.createlazytick.bridge.Create.ICltCustomBehaviourTick;
import net.pinkcats.createlazytick.bridge.Create.ICltIdleCheck;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Consumer;

@Mixin(value = SmartFluidTankBehaviour.class, remap = false)
public abstract class SmartFluidTankBehaviourMixin extends BlockEntityBehaviour implements ICltIdleCheck, ICltCustomBehaviourTick {

    @Unique
    private static final ClassValue<Boolean> CLT$SAME_TICK_CLASS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                return type.getMethod("tick").getDeclaringClass() == SmartFluidTankBehaviour.class;
            } catch (NoSuchMethodException e) {
                return Boolean.FALSE;
            }
        }
    };

    @Shadow(remap = false)
    protected int syncCooldown;

    @Shadow(remap = false)
    protected boolean queuedSync;

    @Shadow(remap = false)
    protected abstract void updateFluids();

    protected SmartFluidTankBehaviourMixin(SmartBlockEntity be) {
        super(be);
    }

    @Override
    public boolean clt$isIdle() {
        return this.syncCooldown <= 0 && !this.queuedSync;
    }

    @Override
    public boolean clt$tryCustomBehaviourTick() {
        if (!ServerConfig.getEnableLazyTick() || !CLT$SAME_TICK_CLASS.get(this.getClass())) {
            return false;
        }
        Level level = this.blockEntity.getLevel();
        if (level == null || level.isClientSide || this.blockEntity.isVirtual()) {
            return false;
        }
        if (this.syncCooldown > 0) {
            this.syncCooldown--;
            if (this.syncCooldown == 0 && this.queuedSync) {
                this.updateFluids();
            }
        }
        return true;
    }

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/foundation/blockEntity/behaviour/fluid/SmartFluidTankBehaviour;forEach(Ljava/util/function/Consumer;)V"
            ),
            remap = false
    )
    private void clt$skipServerFluidLevelChaser(
            SmartFluidTankBehaviour self,
            Consumer<SmartFluidTankBehaviour.TankSegment> action,
            Operation<Void> original
    ) {
        if (ServerConfig.getEnableLazyTick()) {
            Level level = this.getWorld();
            if (level != null && !level.isClientSide && !this.blockEntity.isVirtual()) {
                return;
            }
        }
        original.call(self, action);
    }
}
