package net.pinkcats.createlazytick.mixin.OptElement.fan;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.fan.AirCurrent;
import com.simibubi.create.content.kinetics.fan.EncasedFanBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EncasedFanBlockEntity.class, remap = false)
public abstract class EncasedFanLazyTickMixin extends KineticBlockEntity {

    @Shadow(remap = false)
    public AirCurrent airCurrent;

    @Shadow(remap = false)
    protected int entitySearchCooldown;

    @Unique
    private boolean clt$hasRebuildSnapshot = false;
    @Unique
    private float clt$prevMaxDistance = -1f;
    @Unique
    private Direction clt$prevDirection = null;
    @Unique
    private boolean clt$prevPushing = false;
    @Unique
    private int clt$prevSegmentsHash = 0;
    @Unique
    private boolean clt$lastRebuildChanged = true;
    @Unique
    private int clt$emptyEntitySearches = 0;

    protected EncasedFanLazyTickMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Unique
    private static int clt$computeSegmentsHash(AirCurrent current) {
        int segCount = current.segments == null ? 0 : current.segments.size();
        int h = segCount;
        int limit = Math.max(0, (int) Math.ceil(current.maxDistance));
        for (int i = 0; i < limit; i++) {
            var type = current.getTypeAt(i + 0.5f);
            h = 31 * h + (type == null ? 0 : System.identityHashCode(type));
        }
        return h;
    }

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/fan/AirCurrent;rebuild()V"
            ),
            remap = false
    )
    private void clt$trackRebuildDiff(AirCurrent current, Operation<Void> original) {
        original.call(current);
        if (!ServerConfig.getEnableLazyTick() || this.level == null || this.level.isClientSide) {
            this.clt$lastRebuildChanged = true;
            return;
        }
        int segHash = clt$computeSegmentsHash(current);
        boolean changed = !this.clt$hasRebuildSnapshot
                || Float.compare(this.clt$prevMaxDistance, current.maxDistance) != 0
                || this.clt$prevDirection != current.direction
                || this.clt$prevPushing != current.pushing
                || this.clt$prevSegmentsHash != segHash;
        this.clt$hasRebuildSnapshot = true;
        this.clt$prevMaxDistance = current.maxDistance;
        this.clt$prevDirection = current.direction;
        this.clt$prevPushing = current.pushing;
        this.clt$prevSegmentsHash = segHash;
        this.clt$lastRebuildChanged = changed;
    }

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/fan/EncasedFanBlockEntity;sendData()V"
            ),
            remap = false
    )
    private void clt$skipUnchangedFanSync(EncasedFanBlockEntity self, Operation<Void> original) {
        if (net.pinkcats.createlazytick.config.AblationFlags.ENABLE_L2
                && ServerConfig.getEnableLazyTick()
                && this.level != null
                && !this.level.isClientSide
                && !this.clt$lastRebuildChanged) {
            return;
        }
        original.call(self);
    }

    @Inject(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/fan/AirCurrent;findEntities()V",
                    shift = At.Shift.AFTER
            ),
            remap = false
    )
    private void clt$adaptEntitySearchCooldown(CallbackInfo ci) {
        if (!net.pinkcats.createlazytick.config.AblationFlags.ENABLE_L2
                || !ServerConfig.getEnableLazyTick() || this.level == null || this.level.isClientSide) {
            return;
        }
        AirCurrentAccessor accessor = (AirCurrentAccessor) this.airCurrent;
        if (accessor.clt$getCaughtEntities().isEmpty()) {
            this.clt$emptyEntitySearches = Math.min(this.clt$emptyEntitySearches + 1, 3);
            // Adaptive backoff: 5 -> 10 -> 15 ticks max when no entities are in the air stream
            this.entitySearchCooldown = 5 * this.clt$emptyEntitySearches;
        } else {
            this.clt$emptyEntitySearches = 0;
            this.entitySearchCooldown = 5;
        }
    }

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/fan/AirCurrent;tick()V"
            ),
            remap = false
    )
    private void clt$skipEmptyServerAirCurrentTick(AirCurrent current, Operation<Void> original) {
        if (net.pinkcats.createlazytick.config.AblationFlags.ENABLE_L4
                && ServerConfig.getEnableLazyTick()
                && this.level != null
                && !this.level.isClientSide
                && !this.isVirtual()
                && current.direction != null) {
            AirCurrentAccessor accessor = (AirCurrentAccessor) current;
            if (accessor.clt$getCaughtEntities().isEmpty() && accessor.clt$getAffectedItemHandlers().isEmpty()) {
                return;
            }
        }
        original.call(current);
    }
}
