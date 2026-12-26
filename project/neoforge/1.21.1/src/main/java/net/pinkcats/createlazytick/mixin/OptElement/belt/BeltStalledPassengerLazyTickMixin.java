package net.pinkcats.createlazytick.mixin.OptElement.belt;

import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltSlope;
import com.simibubi.create.content.kinetics.belt.transport.BeltMovementHandler;
import com.simibubi.create.content.kinetics.belt.transport.BeltMovementHandler.TransportedEntityInfo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.pinkcats.createlazytick.config.ServerConfig;
import net.pinkcats.createlazytick.optimization.belt.BeltStalledPassengerState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * The vanilla/Create passenger path is intentionally separate from BeltInventory: it moves
 * entities every tick. Only a living entity which has already collided twice is sampled
 * here; players, item transport, and a passenger that begins moving keep Create's exact rate.
 */
@Mixin(value = BeltBlockEntity.class, remap = false)
public abstract class BeltStalledPassengerLazyTickMixin {

    @Shadow(remap = false) protected Map<Entity, TransportedEntityInfo> passengers;

    @Unique
    private final Map<Entity, BeltStalledPassengerState> createLazyTick$stalledPassengers = new WeakHashMap<>();

    @Unique
    private int createLazyTick$passengerPruneTicks;

    @Redirect(
            // Create performs the passenger iteration in this compiled lambda, not in tick itself.
            method = "lambda$tick$1",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/belt/transport/BeltMovementHandler;transportEntity(Lcom/simibubi/create/content/kinetics/belt/BeltBlockEntity;Lnet/minecraft/world/entity/Entity;Lcom/simibubi/create/content/kinetics/belt/transport/BeltMovementHandler$TransportedEntityInfo;)V"
            ),
            remap = false
    )
    private void createLazyTick$throttleStalledPassenger(BeltBlockEntity belt, Entity passenger,
                                                           TransportedEntityInfo info) {
        var level = passenger.level();
        if (level.isClientSide
                || !ServerConfig.getEnableLazyTick()
                || !ServerConfig.getEnableLazyBeltStalledPassengers()
                || !(passenger instanceof LivingEntity) || passenger instanceof Player) {
            createLazyTick$stalledPassengers.remove(passenger);
            BeltMovementHandler.transportEntity(belt, passenger, info);
            return;
        }

        TransportedEntityInfoAccessor accessor = (TransportedEntityInfoAccessor) info;
        BlockState beltState = accessor.createLazyTick$getLastCollidedState();
        var pos = accessor.createLazyTick$getLastCollidedPos();
        Direction.Axis axis = beltState.getValue(BeltBlock.HORIZONTAL_FACING).getAxis();
        float speed = belt.getBeltMovementSpeed();
        LivingEntity living = (LivingEntity) passenger;
        // Only a centered horizontal passenger has a purely axial collision probe.
        if (Math.abs(belt.getSpeed()) < 1 || Math.abs(speed) >= .5f
                || beltState.getValue(BeltBlock.SLOPE) != BeltSlope.HORIZONTAL
                || belt.getBlockState().getValue(BeltBlock.SLOPE) != BeltSlope.HORIZONTAL
                || !passenger.blockPosition().equals(pos) || passenger.getY() < pos.getY() + .25
                || living.zza != 0 || living.xxa != 0
                || (axis == Direction.Axis.X ? passenger.getZ() != pos.getZ() + .5 : passenger.getX() != pos.getX() + .5)) {
            createLazyTick$stalledPassengers.remove(passenger);
            BeltMovementHandler.transportEntity(belt, passenger, info);
            return;
        }

        long now = level.getGameTime();
        int age = accessor.createLazyTick$getTicksSinceLastCollision();
        BeltStalledPassengerState state = createLazyTick$stalledPassengers.get(passenger);
        if (state != null && state.stationaryAttempts() >= 2 && now < state.nextAttemptTick()) {
            double step = Math.copySign(.5, speed);
            Vec3 distance = axis == Direction.Axis.X ? new Vec3(-step, 0, 0) : new Vec3(0, 0, step);
            AABB box = passenger.getBoundingBox().move(distance).inflate(-Math.abs(distance.x), 0, -Math.abs(distance.z));
            if (!level.getEntities(passenger, box, other -> !BeltMovementHandler.shouldIgnoreBlocking(passenger, other)).isEmpty()) {
                passenger.setDeltaMovement(0, 0, 0);
                accessor.createLazyTick$setTicksSinceLastCollision(age - 1);
                return;
            }
        }

        // Create decrements the contact age on an entity collision. Moving or early
        // returns must not count as collisions, even if a nearby entity was detected.
        Vec3 before = passenger.position();
        BeltMovementHandler.transportEntity(belt, passenger, info);
        if (accessor.createLazyTick$getTicksSinceLastCollision() == age - 1 && before.equals(passenger.position())) {
            if (state == null) {
                state = new BeltStalledPassengerState();
                createLazyTick$stalledPassengers.put(passenger, state);
            }
            state.recordCollision(now + ServerConfig.getBeltStalledPassengerInterval());
        } else if (state != null) {
            createLazyTick$stalledPassengers.remove(passenger);
        }
    }

    @Inject(method = "tick", at = @At("TAIL"), remap = false)
    private void createLazyTick$pruneFormerPassengers(CallbackInfo ci) {
        if (createLazyTick$stalledPassengers.isEmpty()
                || (createLazyTick$passengerPruneTicks++ & 31) != 0) {
            return;
        }
        createLazyTick$stalledPassengers.keySet().removeIf(entity -> passengers == null || !passengers.containsKey(entity));
    }
}
