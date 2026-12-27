package net.pinkcats.createlazytick.mixin.OptElement.fluid;

import com.simibubi.create.content.fluids.FluidReactions;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.PipeConnection;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.createmod.catnip.data.Iterate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.pinkcats.createlazytick.bridge.Create.ICltCustomBehaviourTick;
import net.pinkcats.createlazytick.bridge.Create.ICltFluidTransportInternal;
import net.pinkcats.createlazytick.config.AblationFlags;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.function.Predicate;

/**
 * Eliminates per-tick Map.values() iterator and capturing Predicate lambda allocations
 * in FluidTransportBehaviour.tick(). Injects after FluidLazyTickMixin's HEAD cancel so
 * lazy-tick gating remains untouched.
 */
@Mixin(value = FluidTransportBehaviour.class, remap = false)
public abstract class FluidTransportOptMixin extends BlockEntityBehaviour implements ICltCustomBehaviourTick, ICltFluidTransportInternal {

    @Unique
    private static final ClassValue<Boolean> CLT$SAME_TICK_CLASS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                return type.getMethod("tick").getDeclaringClass() == FluidTransportBehaviour.class;
            } catch (NoSuchMethodException e) {
                return Boolean.FALSE;
            }
        }
    };

    @Unique
    private int clt$pipeTick = 0;

    @Shadow(remap = false)
    public Map<Direction, PipeConnection> interfaces;

    @Shadow(remap = false)
    public FluidTransportBehaviour.UpdatePhase phase;

    @Shadow(remap = false)
    public abstract boolean canPullFluidFrom(FluidStack fluid, BlockState state, Direction direction);

    @Unique
    private Map<Direction, PipeConnection> clt$cachedMap;

    @Unique
    private int clt$cachedSize = -1;

    @Unique
    private boolean clt$cacheDirty = true;

    @Unique
    private boolean clt$cacheInUse;

    @Unique
    private int clt$connectionCount = 0;

    @Unique
    private PipeConnection[] clt$connections;

    @Unique
    private Predicate<FluidStack>[] clt$pullPredicates;

    @Unique
    private Predicate<FluidStack>[] clt$sidePredicates;

    protected FluidTransportOptMixin(SmartBlockEntity be) {
        super(be);
    }

    @Unique
    private void clt$invalidateCache() {
        this.clt$cacheDirty = true;
    }

    @SuppressWarnings("unchecked")
    @Unique
    private Predicate<FluidStack> clt$getSidePredicate(Direction side) {
        Predicate<FluidStack>[] sidePreds = this.clt$sidePredicates;
        if (sidePreds == null) {
            sidePreds = new Predicate[6];
            this.clt$sidePredicates = sidePreds;
        }
        int ordinal = side.ordinal();
        Predicate<FluidStack> pred = sidePreds[ordinal];
        if (pred == null) {
            pred = stack -> this.canPullFluidFrom(stack, this.blockEntity.getBlockState(), side);
            sidePreds[ordinal] = pred;
        }
        return pred;
    }

    @Inject(method = "createConnectionData", at = @At("RETURN"), remap = false)
    private void clt$invalidateOnCreate(CallbackInfo ci) {
        this.clt$invalidateCache();
    }

    @Inject(method = "read", at = @At("RETURN"), remap = false)
    private void clt$invalidateOnRead(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        this.clt$invalidateCache();
    }

    @Inject(method = "wipePressure", at = @At("RETURN"), remap = false)
    private void clt$invalidateOnWipe(CallbackInfo ci) {
        this.clt$invalidateCache();
    }

    @SuppressWarnings("unchecked")
    @Unique
    private void clt$ensureCache() {
        Map<Direction, PipeConnection> map = this.interfaces;
        int size = map.size();
        if (!this.clt$cacheDirty
                && this.clt$connections != null
                && this.clt$cachedMap == map
                && this.clt$cachedSize == size) {
            return;
        }
        PipeConnection[] conns = this.clt$connections;
        Predicate<FluidStack>[] preds = this.clt$pullPredicates;
        if (conns == null || preds == null || this.clt$cacheInUse) {
            conns = new PipeConnection[6];
            preds = new Predicate[6];
            this.clt$connections = conns;
            this.clt$pullPredicates = preds;
        }
        int prevCount = this.clt$connectionCount;
        int idx = 0;
        for (Direction dir : Iterate.directions) {
            PipeConnection conn = map.get(dir);
            if (conn == null) {
                continue;
            }
            if (idx >= conns.length) {
                break;
            }
            conns[idx] = conn;
            preds[idx] = this.clt$getSidePredicate(conn.side);
            idx++;
        }
        for (int i = idx; i < prevCount; i++) {
            conns[i] = null;
            preds[i] = null;
        }
        this.clt$connectionCount = idx;
        this.clt$cachedMap = map;
        this.clt$cachedSize = size;
        this.clt$cacheDirty = false;
    }

    @Override
    public boolean clt$tryCustomBehaviourTick() {
        if (!ServerConfig.getEnableLazyTick() || !CLT$SAME_TICK_CLASS.get(this.getClass())) {
            return false;
        }
        this.clt$tickTransportInternal();
        return true;
    }

    @Override
    public void clt$tickTransportInternal() {
        Level level = this.getWorld();
        if (ServerConfig.getEnableLazyFluid()
                && !(AblationFlags.ENABLE_L4
                && this.blockEntity instanceof FluidPipeBlockEntity
                && level != null
                && !level.isClientSide)) {
            if (level != null && (level.getGameTime() % 40L) == 0L) {
                this.clt$pipeTick = 0;
            } else {
                this.clt$pipeTick++;
                if (this.clt$pipeTick < ServerConfig.getFluidDelayMax()) {
                    return;
                }
                this.clt$pipeTick = 0;
            }
        }

        super.tick();
        if (this.interfaces == null) {
            if (!this.clt$cacheInUse) {
                this.clt$cachedMap = null;
                this.clt$cachedSize = -1;
                if (this.clt$connections != null && this.clt$pullPredicates != null) {
                    for (int i = 0; i < this.clt$connectionCount; i++) {
                        this.clt$connections[i] = null;
                        this.clt$pullPredicates[i] = null;
                    }
                }
                this.clt$connectionCount = 0;
                this.clt$cacheDirty = true;
            }
            return;
        }
        this.clt$ensureCache();
        boolean nested = this.clt$cacheInUse;
        this.clt$cacheInUse = true;
        try {
            this.clt$processConnections(level);
        } finally {
            this.clt$cacheInUse = nested;
        }
    }

    @Unique
    private void clt$processConnections(Level level) {
        PipeConnection[] conns = this.clt$connections;
        Predicate<FluidStack>[] preds = this.clt$pullPredicates;
        int count = this.clt$connectionCount;

        BlockPos pos = this.getPos();
        boolean isServer = !level.isClientSide || this.blockEntity.isVirtual();

        if (this.phase == FluidTransportBehaviour.UpdatePhase.WAIT_FOR_PUMPS) {
            this.phase = FluidTransportBehaviour.UpdatePhase.FLIP_FLOWS;
            return;
        }

        if (isServer) {
            boolean sendUpdate = false;
            for (int i = 0; i < count; i++) {
                PipeConnection conn = conns[i];
                sendUpdate |= conn.flipFlowsIfPressureReversed();
                conn.manageSource(level, pos, this.blockEntity);
            }
            if (sendUpdate) {
                this.blockEntity.notifyUpdate();
            }
        }

        if (this.phase == FluidTransportBehaviour.UpdatePhase.FLIP_FLOWS) {
            this.phase = FluidTransportBehaviour.UpdatePhase.IDLE;
            return;
        }

        if (isServer) {
            PipeConnection sourceConnection = null;
            FluidStack fluid = FluidStack.EMPTY;
            FluidStack otherFluid = FluidStack.EMPTY;
            for (int i = 0; i < count; i++) {
                PipeConnection conn = conns[i];
                FluidStack provided = conn.getProvidedFluid();
                if (provided.isEmpty()) {
                    continue;
                }
                if (fluid.isEmpty()) {
                    sourceConnection = conn;
                    fluid = provided;
                } else if (FluidStack.isSameFluidSameComponents(fluid, provided)) {
                    sourceConnection = null;
                    fluid = provided;
                } else {
                    otherFluid = provided;
                    break;
                }
            }
            if (!otherFluid.isEmpty()) {
                FluidReactions.handlePipeFlowCollision(level, pos, fluid, otherFluid);
                return;
            }
            boolean sendUpdate = false;
            for (int i = 0; i < count; i++) {
                PipeConnection conn = conns[i];
                FluidStack flowFluid = sourceConnection != conn ? fluid : FluidStack.EMPTY;
                sendUpdate |= conn.manageFlows(level, pos, flowFluid, preds[i]);
            }
            if (sendUpdate) {
                this.blockEntity.notifyUpdate();
            }
        }

        for (int i = 0; i < count; i++) {
            conns[i].tickFlowProgress(level, pos);
        }
    }
}
