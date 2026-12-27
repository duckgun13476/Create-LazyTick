package net.pinkcats.createlazytick.mixin.OptElement.fluid;

import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.PipeConnection;
import com.simibubi.create.content.fluids.pump.PumpBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.createmod.catnip.data.Couple;
import net.createmod.catnip.data.Iterate;
import net.minecraft.core.Direction;
import net.pinkcats.createlazytick.bridge.Create.ICltCustomBehaviourTick;
import net.pinkcats.createlazytick.bridge.Create.ICltFluidTransportInternal;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Eliminates IdentityHashMap EntrySet/EntryIterator/Entry and Float.valueOf allocations
 * in PumpBlockEntity$PumpFluidTransferBehaviour.tick().
 */
@Mixin(
        targets = "com.simibubi.create.content.fluids.pump.PumpBlockEntity$PumpFluidTransferBehaviour",
        remap = false
)
public abstract class PumpFluidTransferOptMixin extends FluidTransportBehaviour implements ICltCustomBehaviourTick {

    @Unique
    private static final String CLT$PUMP_BEHAVIOUR_CLASS =
            "com.simibubi.create.content.fluids.pump.PumpBlockEntity$PumpFluidTransferBehaviour";

    @Unique
    private static final ClassValue<Boolean> CLT$SAME_PUMP_CLASS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                return CLT$PUMP_BEHAVIOUR_CLASS.equals(type.getMethod("tick").getDeclaringClass().getName());
            } catch (NoSuchMethodException e) {
                return Boolean.FALSE;
            }
        }
    };

    @Unique
    private static final Float CLT$ZERO = Float.valueOf(0.0f);

    @Unique
    private float clt$lastAbsSpeed = Float.NaN;

    @Unique
    private Float clt$boxedAbsSpeed = CLT$ZERO;

    protected PumpFluidTransferOptMixin(SmartBlockEntity be) {
        super(be);
    }

    @Override
    public boolean clt$tryCustomBehaviourTick() {
        if (!ServerConfig.getEnableLazyTick()
                || !CLT$SAME_PUMP_CLASS.get(this.getClass())
                || !(this.blockEntity instanceof PumpBlockEntity pump)) {
            return false;
        }
        ((ICltFluidTransportInternal) this).clt$tickTransportInternal();
        if (this.interfaces != null && !this.interfaces.isEmpty()) {
            float absSpeed = Math.abs(pump.getSpeed());
            Float boxed = this.clt$boxedAbsSpeed;
            if (absSpeed != this.clt$lastAbsSpeed) {
                this.clt$lastAbsSpeed = absSpeed;
                boxed = absSpeed == 0.0f ? CLT$ZERO : Float.valueOf(absSpeed);
                this.clt$boxedAbsSpeed = boxed;
            }
            PumpBlockEntityAccessor accessor = (PumpBlockEntityAccessor) pump;
            for (Direction dir : Iterate.directions) {
                PipeConnection conn = this.interfaces.get(dir);
                if (conn == null) {
                    continue;
                }
                boolean pull = pump.isPullingOnSide(accessor.clt$isFront(dir));
                Couple<Float> pressure = conn.getPressure();
                pressure.set(pull, boxed);
                pressure.set(!pull, CLT$ZERO);
            }
        }
        return true;
    }
}
