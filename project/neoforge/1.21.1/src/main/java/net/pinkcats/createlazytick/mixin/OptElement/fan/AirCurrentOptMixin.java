package net.pinkcats.createlazytick.mixin.OptElement.fan;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.BeltInventory;
import com.simibubi.create.content.kinetics.fan.AirCurrent;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import com.simibubi.create.content.logistics.depot.DepotBehaviour;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.pinkcats.createlazytick.bridge.Create.ICltIdleCheck;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Eliminates empty iterator and lambda allocations in AirCurrent.tickAffectedEntities() and
 * AirCurrent.tickAffectedHandlers() while keeping AirCurrent.tick() itself running so
 * CreateDragonsPlus and Sable hooks continue executing normally.
 */
@Mixin(value = AirCurrent.class, remap = false)
public abstract class AirCurrentOptMixin {

    @Shadow(remap = false)
    protected List<Entity> caughtEntities;

    @Shadow(remap = false)
    protected List<Pair<TransportedItemStackHandlerBehaviour, FanProcessingType>> affectedItemHandlers;

    @Inject(method = "tickAffectedEntities", at = @At("HEAD"), cancellable = true, remap = false)
    private void clt$skipEmptyCaughtEntities(Level level, CallbackInfo ci) {
        if (ServerConfig.getEnableLazyTick() && this.caughtEntities.isEmpty()) {
            ci.cancel();
        }
    }

    @Inject(method = "tickAffectedHandlers", at = @At("HEAD"), cancellable = true, remap = false)
    private void clt$skipEmptyAffectedHandlers(CallbackInfo ci) {
        if (ServerConfig.getEnableLazyTick() && this.affectedItemHandlers.isEmpty()) {
            ci.cancel();
        }
    }

    @WrapOperation(
            method = "tickAffectedHandlers",
            at = @At(
                    value = "INVOKE",
                    target = "Lorg/apache/commons/lang3/tuple/Pair;getRight()Ljava/lang/Object;"
            ),
            remap = false
    )
    private Object clt$skipEmptyBeltOrDepotHandler(Pair<?, ?> pair, Operation<Object> original) {
        Object right = original.call(pair);
        if (right == null || !ServerConfig.getEnableLazyTick()) {
            return right;
        }
        if (pair.getKey() instanceof TransportedItemStackHandlerBehaviour handler) {
            Level world = handler.getWorld();
            if (world != null && !world.isClientSide && clt$isKnownEmptyHandler(handler)) {
                return null;
            }
        }
        return right;
    }

    @Unique
    private static boolean clt$isKnownEmptyHandler(TransportedItemStackHandlerBehaviour handler) {
        SmartBlockEntity be = handler.blockEntity;
        if (be instanceof BeltBlockEntity belt) {
            BeltBlockEntity controller = belt.getControllerBE();
            if (controller == null) {
                return true;
            }
            BeltInventory inv = controller.getInventory();
            return inv == null || inv.getTransportedItems().isEmpty();
        }
        if (be instanceof DepotBlockEntity depot) {
            DepotBehaviour behaviour = depot.getBehaviour(DepotBehaviour.TYPE);
            return behaviour instanceof ICltIdleCheck idle && idle.clt$isIdle();
        }
        return false;
    }
}
