package net.pinkcats.createlazytick.mixin.Create;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticEffectHandler;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.drill.DrillBlockEntity;
import com.simibubi.create.content.kinetics.gearbox.GearboxBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.BracketedKineticBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.SimpleKineticBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.PoweredShaftBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.bridge.Create.ICltBeltFastState;
import net.pinkcats.createlazytick.bridge.Create.ICltCustomKineticSkip;
import net.pinkcats.createlazytick.bridge.Create.ICltKineticFastState;
import net.pinkcats.createlazytick.bridge.Create.ICltParkable;
import net.pinkcats.createlazytick.bridge.Create.ICltSmartDispatch;
import net.pinkcats.createlazytick.bridge.Create.ICltSmartInitialized;
import net.pinkcats.createlazytick.config.AblationFlags;
import net.pinkcats.createlazytick.helper.util.CltTickerParking;
import net.pinkcats.createlazytick.mixin.OptElement.belt.BeltSlaveAccessor;
import net.pinkcats.createlazytick.mixin.OptElement.breaker.BlockBreakingAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Implements conservative scheduling optimizations for Create kinetic entities:
 * - P2-1: Full ticker parking for detached, zero-speed pure relays (Kinetic/BracketedKinetic/Gearbox/SimpleKinetic),
 *         idle DrillBlockEntity instances, and unpowered detached PoweredShaftBlockEntity instances.
 * - P2-2/P3: Zero-alloc 59/60 steady-state tick fast-skip for pure relays, initialized slave belt segments,
 *         empty idle controller belts, steady PoweredShafts, and opt-in addon kinetic entities via ICltCustomKineticSkip,
 *         preserving periodic validateKinetics() on every countdown expiry tick.
 */
@Mixin(value = KineticBlockEntity.class, remap = false)
public abstract class KineticParkMixin extends SmartBlockEntity implements ICltParkable, ICltKineticFastState {

    @Shadow(remap = false)
    public Long network;

    @Shadow(remap = false)
    public BlockPos source;

    @Shadow(remap = false)
    public boolean networkDirty;

    @Shadow(remap = false)
    public boolean updateSpeed;

    @Shadow(remap = false)
    public int preventSpeedUpdate;

    @Shadow(remap = false)
    protected KineticEffectHandler effects;

    @Shadow(remap = false)
    protected float speed;

    @Shadow(remap = false)
    private int flickerTally;

    @Shadow(remap = false)
    private int validationCountdown;

    @Unique
    private boolean clt$parked;

    @Unique
    private int clt$dormantTicks;

    @Unique
    private boolean clt$pendingEffects = true;

    @Unique
    private ServerLevel clt$verifiedServerLevel;

    @Unique
    private byte clt$kind; // 0=unclassified, 1=pureRelay, 2=drill, 3=belt, 4=poweredShaft, 5=customSkip, -1=other

    protected KineticParkMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Unique
    private byte clt$classify() {
        Class<?> c = ((Object) this).getClass();
        byte k;
        if (c == KineticBlockEntity.class
                || c == BracketedKineticBlockEntity.class
                || c == GearboxBlockEntity.class
                || c == SimpleKineticBlockEntity.class) {
            k = 1;
        } else if (c == DrillBlockEntity.class) {
            k = 2;
        } else if (c == BeltBlockEntity.class) {
            k = 3;
        } else if (c == PoweredShaftBlockEntity.class) {
            k = 4;
        } else if (this instanceof ICltCustomKineticSkip) {
            k = 5;
        } else {
            k = -1;
        }
        this.clt$kind = k;
        return k;
    }

    @Override
    public void clt$markPendingEffects() {
        this.clt$pendingEffects = true;
    }

    @Unique
    private boolean clt$passesBaseKineticGuards() {
        if (this.updateSpeed
                || this.networkDirty
                || this.preventSpeedUpdate != 0
                || this.flickerTally > 0
                || this.isRemoved()
                || !((ICltSmartInitialized) this).clt$isInitialized()
                || !((ICltSmartDispatch) this).clt$hasEmptyTickableBehaviours()) {
            return false;
        }
        if (this.level == null) {
            return false;
        }
        if (this.level != this.clt$verifiedServerLevel) {
            if (this.level.getClass() != ServerLevel.class || this.isVirtual()) {
                return false;
            }
            this.clt$verifiedServerLevel = (ServerLevel) this.level;
        }
        if (this.clt$pendingEffects) {
            if (this.effects == null
                    || ((KineticEffectHandlerAccessor) this.effects).clt$getParticleSpawnCountdown() > 0) {
                return false;
            }
            this.clt$pendingEffects = false;
        }
        return true;
    }

    @Override
    public boolean clt$isParked() {
        return this.clt$parked;
    }

    @Override
    public void clt$wakeTicker() {
        this.clt$dormantTicks = 0;
        if (this.clt$parked) {
            this.clt$parked = false;
            CltTickerParking.wake(this);
        }
    }

    @Override
    public void clt$clearParked() {
        this.clt$dormantTicks = 0;
        this.clt$verifiedServerLevel = null;
        if (this.clt$parked) {
            this.clt$parked = false;
            CltTickerParking.untrack(this);
        }
    }

    @Override
    public boolean clt$tryOuterSkipOrPark() {
        byte kind = this.clt$kind;
        if (kind == 0) {
            kind = this.clt$classify();
        }
        if (kind < 0) {
            return false;
        }
        if (this.clt$parked) {
            return true;
        }
        if (kind == 5) {
            if (AblationFlags.ENABLE_KINETIC_FAST_SKIP
                    && AblationFlags.ENABLE_ADDON_COMPAT
                    && this.validationCountdown > 1
                    && this.clt$passesBaseKineticGuards()
                    && ((ICltCustomKineticSkip) this).clt$canKineticFastSkip()) {
                this.validationCountdown--;
                return true;
            }
            return false;
        }
        if (!this.clt$passesBaseKineticGuards()) {
            this.clt$dormantTicks = 0;
            return false;
        }

        if (kind == 4) {
            PoweredShaftBlockEntity ps = (PoweredShaftBlockEntity) (Object) this;
            if (ps.initialTicks != 0 || ps.reActivateSource) {
                this.clt$dormantTicks = 0;
                return false;
            }
            if (AblationFlags.ENABLE_TICKER_PARKING
                    && AblationFlags.ENABLE_P3_FAST_PATHS
                    && this.speed == 0.0f
                    && this.source == null
                    && this.network == null
                    && ps.enginePos == null) {
                if (++this.clt$dormantTicks >= CltTickerParking.staggerThreshold(this.worldPosition)) {
                    if (CltTickerParking.park(this)) {
                        this.clt$parked = true;
                        return true;
                    }
                }
                return false;
            }
            this.clt$dormantTicks = 0;
            if (AblationFlags.ENABLE_KINETIC_FAST_SKIP
                    && AblationFlags.ENABLE_P3_FAST_PATHS
                    && this.validationCountdown > 1) {
                this.validationCountdown--;
                return true;
            }
            return false;
        }

        // Layer P2-1: Full ticker parking for detached zero-speed relays & idle drills
        if (AblationFlags.ENABLE_TICKER_PARKING
                && (kind == 1 || kind == 2)
                && this.speed == 0.0f
                && this.source == null
                && this.network == null) {
            boolean drillIdle = kind != 2
                    || (((BlockBreakingAccessor) this).clt$getTicksUntilNextProgress() >= 0
                        && ((BlockBreakingAccessor) this).clt$getDestroyProgress() == 0);
            if (drillIdle) {
                if (++this.clt$dormantTicks >= CltTickerParking.staggerThreshold(this.worldPosition)) {
                    if (CltTickerParking.park(this)) {
                        this.clt$parked = true;
                        return true;
                    }
                }
                return false;
            }
        }
        this.clt$dormantTicks = 0;

        // Layer P2-2/P3: 59/60 steady-state fast-skip for pure relays, slave belts, and idle empty controller belts
        if (AblationFlags.ENABLE_KINETIC_FAST_SKIP && this.validationCountdown > 1) {
            boolean eligible = (kind == 1);
            if (!eligible && kind == 3) {
                BeltBlockEntity belt = (BeltBlockEntity) (Object) this;
                ICltBeltFastState beltState = (ICltBeltFastState) this;
                byte role = beltState.clt$getBeltRole();
                if (role == 2) {
                    eligible = belt.beltLength > 0
                            && ((BeltSlaveAccessor) belt).clt$getItemHandler() != null;
                } else if (role == 1 && AblationFlags.ENABLE_P3_FAST_PATHS) {
                    eligible = beltState.clt$isControllerIdleFastSkipReady();
                }
            }
            if (eligible) {
                this.validationCountdown--;
                return true;
            }
        }
        return false;
    }

    @Inject(method = "setSpeed", at = @At("HEAD"), remap = false)
    private void clt$wakeOnSetSpeed(float speed, CallbackInfo ci) {
        this.clt$wakeTicker();
    }

    @Inject(method = "setSource", at = @At("HEAD"), remap = false)
    private void clt$wakeOnSetSource(BlockPos source, CallbackInfo ci) {
        this.clt$wakeTicker();
    }

    @Inject(method = "setNetwork", at = @At("HEAD"), remap = false)
    private void clt$wakeOnSetNetwork(Long networkIn, CallbackInfo ci) {
        this.clt$wakeTicker();
    }

    @Inject(method = "attachKinetics", at = @At("HEAD"), remap = false)
    private void clt$wakeOnAttachKinetics(CallbackInfo ci) {
        this.clt$wakeTicker();
    }

    @Inject(method = "onSpeedChanged", at = @At("HEAD"), remap = false)
    private void clt$wakeOnSpeedChanged(float prevSpeed, CallbackInfo ci) {
        this.clt$wakeTicker();
    }

    @Inject(method = "updateFromNetwork", at = @At("HEAD"), remap = false)
    private void clt$wakeOnUpdateFromNetwork(float maxStress, float currentStress, int networkSize, CallbackInfo ci) {
        this.clt$wakeTicker();
    }

    @Inject(method = "clearKineticInformation", at = @At("HEAD"), remap = false)
    private void clt$wakeOnClearKineticInfo(CallbackInfo ci) {
        this.clt$wakeTicker();
    }

    @Inject(method = "read", at = @At("HEAD"), remap = false)
    private void clt$wakeOnRead(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        this.clt$pendingEffects = true;
        this.clt$verifiedServerLevel = null;
        this.clt$wakeTicker();
    }
}
