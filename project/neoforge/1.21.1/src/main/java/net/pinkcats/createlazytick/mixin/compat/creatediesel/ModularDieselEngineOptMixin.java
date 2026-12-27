package net.pinkcats.createlazytick.mixin.compat.creatediesel;

import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.pinkcats.createlazytick.bridge.Create.ICltCustomKineticSkip;
import net.pinkcats.createlazytick.compat.creatediesel.DieselEngineCompatHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Optional compat mixin for Create: Diesel Generators ModularDieselEngineBlockEntity.
 * Uses 59/60 steady-state fast-skip ONLY (no ticker parking) for empty-upgrade slaves and
 * idle fuel-empty controllers via ICltCustomKineticSkip.
 */
@Pseudo
@Mixin(targets = "com.jesz.createdieselgenerators.content.diesel_engine.modular.ModularDieselEngineBlockEntity", remap = false)
public abstract class ModularDieselEngineOptMixin extends GeneratingKineticBlockEntity implements ICltCustomKineticSkip {

    @Shadow(remap = false)
    protected boolean updateConnectivity;

    @Shadow(remap = false)
    protected boolean updateCapability;

    @Shadow(remap = false)
    private float lastCapacity;

    @Shadow(remap = false)
    private float lastSpeed;

    @Shadow(remap = false)
    private float fuelDebt;

    @Shadow(remap = false)
    private boolean signalChanged;

    @Shadow(remap = false)
    private float cachedBurnRate;

    @Shadow(remap = false)
    protected FluidTank tankInventory;

    @Shadow(remap = false)
    public abstract boolean isController();

    protected ModularDieselEngineOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public boolean clt$canKineticFastSkip() {
        if (this.updateCapability || this.updateConnectivity || this.reActivateSource) {
            return false;
        }
        if (!this.isController()) {
            return DieselEngineCompatHelper.isUpgradeEmpty(this);
        }
        return !this.signalChanged
                && this.lastSpeed == 0.0f
                && this.lastCapacity == 0.0f
                && this.cachedBurnRate == 0.0f
                && this.fuelDebt < 1.0f
                && this.tankInventory != null
                && this.tankInventory.isEmpty();
    }
}
