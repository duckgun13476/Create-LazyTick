package net.pinkcats.createlazytick.mixin.Create;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticEffectHandler;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.gearbox.GearboxBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.BracketedKineticBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.SimpleKineticBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.PoweredShaftBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.bridge.Create.CltHooks;
import net.pinkcats.createlazytick.mixin.OptElement.belt.BeltSlaveAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * Zero-risk outer fast-skip for Create kinetic entities (no ticker removal, reads live fields directly).
 * Preserves periodic validateKinetics() on countdown expiry and skips custom KineticEffectHandler subclasses.
 */
@Mixin(value = KineticBlockEntity.class, remap = false)
public abstract class KineticFastSkipMixin extends SmartBlockEntity implements CltHooks.OuterSkip {

    @Shadow(remap = false) public Long network;
    @Shadow(remap = false) public BlockPos source;
    @Shadow(remap = false) public boolean networkDirty;
    @Shadow(remap = false) public boolean updateSpeed;
    @Shadow(remap = false) public int preventSpeedUpdate;
    @Shadow(remap = false) protected KineticEffectHandler effects;
    @Shadow(remap = false) protected float speed;
    @Shadow(remap = false) private int flickerTally;
    @Shadow(remap = false) private int validationCountdown;

    @Unique private byte clt$kind; // 0=unknown, 1=pureRelay, 2=belt, 3=poweredShaft, -1=other

    protected KineticFastSkipMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Unique
    private byte clt$classify() {
        Class<?> c = ((Object) this).getClass();
        byte k = (c == KineticBlockEntity.class || c == BracketedKineticBlockEntity.class
                || c == GearboxBlockEntity.class || c == SimpleKineticBlockEntity.class) ? (byte) 1
                : (c == BeltBlockEntity.class) ? (byte) 2
                : (c == PoweredShaftBlockEntity.class) ? (byte) 3
                : (byte) -1;
        this.clt$kind = k;
        return k;
    }

    @Unique
    private boolean clt$passesBaseGuards() {
        return !this.updateSpeed && !this.networkDirty && this.preventSpeedUpdate == 0 && this.flickerTally <= 0
                && !this.isRemoved() && ((CltHooks.Smart) this).clt$isInitialized()
                && ((CltHooks.Smart) this).clt$hasEmptyTickableBehaviours()
                && this.level != null && this.level.getClass() == ServerLevel.class && !this.isVirtual()
                && this.effects != null && this.effects.getClass() == KineticEffectHandler.class
                && ((KineticEffectHandlerAccessor) this.effects).clt$getParticleSpawnCountdown() <= 0;
    }

    @Override
    public boolean clt$tryOuterSkip() {
        byte kind = this.clt$kind;
        if (kind == 0) kind = this.clt$classify();
        if (kind < 0 || !this.clt$passesBaseGuards()) return false;
        if (kind == 1) {
            if (this.speed == 0.0f && this.source == null && this.network == null) return true;
            if (this.validationCountdown > 1) {
                this.validationCountdown--;
                return true;
            }
            return false;
        }
        if (kind == 3) {
            PoweredShaftBlockEntity ps = (PoweredShaftBlockEntity) (Object) this;
            if (ps.initialTicks != 0 || ps.reActivateSource) return false;
            if (this.speed == 0.0f && this.source == null && this.network == null && ps.enginePos == null) return true;
            if (this.validationCountdown > 1) {
                this.validationCountdown--;
                return true;
            }
            return false;
        }
        if (this.validationCountdown > 1) {
            BeltBlockEntity belt = (BeltBlockEntity) (Object) this;
            CltHooks.BeltFast beltState = (CltHooks.BeltFast) this;
            byte role = beltState.clt$getBeltRole();
            boolean eligible = (role == 2)
                    ? (belt.beltLength > 0 && ((BeltSlaveAccessor) belt).clt$getItemHandler() != null)
                    : (role == 1 && beltState.clt$isControllerIdleFastSkipReady());
            if (eligible) {
                this.validationCountdown--;
                return true;
            }
        }
        return false;
    }
}
