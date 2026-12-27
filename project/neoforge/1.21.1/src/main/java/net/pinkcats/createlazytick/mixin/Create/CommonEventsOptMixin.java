package net.pinkcats.createlazytick.mixin.Create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.contraptions.actors.trainControls.ControlsServerHandler;
import com.simibubi.create.content.contraptions.minecart.CouplingPhysics;
import com.simibubi.create.content.contraptions.minecart.capability.CapabilityMinecartController;
import com.simibubi.create.content.redstone.link.controller.LinkedControllerServerHandler;
import com.simibubi.create.content.schematics.ServerSchematicLoader;
import com.simibubi.create.foundation.events.CommonEvents;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Skips idle per-tick iterator and lambda allocations in Create's CommonEvents
 * server tick handlers when their backing maps or sets are empty.
 */
@Mixin(value = CommonEvents.class, remap = false)
public abstract class CommonEventsOptMixin {

    @WrapOperation(
            method = "onServerTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/schematics/ServerSchematicLoader;tick()V"
            ),
            remap = false
    )
    private static void clt$skipIdleSchematicLoader(ServerSchematicLoader loader, Operation<Void> original) {
        if (ServerConfig.getEnableLazyTick()
                && ((ServerSchematicLoaderAccessor) loader).clt$getActiveUploads().isEmpty()) {
            return;
        }
        original.call(loader);
    }

    @WrapOperation(
            method = "onServerWorldTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/contraptions/minecart/CouplingPhysics;tick(Lnet/minecraft/world/level/Level;)V"
            ),
            remap = false
    )
    private static void clt$skipEmptyCouplingPhysics(Level level, Operation<Void> original) {
        if (ServerConfig.getEnableLazyTick()) {
            Set<UUID> coupled = CapabilityMinecartController.loadedMinecartsWithCoupling.get(level);
            if (coupled == null || coupled.isEmpty()) {
                return;
            }
        }
        original.call(level);
    }

    @WrapOperation(
            method = "onServerWorldTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/contraptions/minecart/capability/CapabilityMinecartController;tick(Lnet/minecraft/world/level/Level;)V"
            ),
            remap = false
    )
    private static void clt$skipEmptyMinecartControllers(Level level, Operation<Void> original) {
        if (ServerConfig.getEnableLazyTick()) {
            Map<UUID, ?> loaded = CapabilityMinecartController.loadedMinecartsByUUID.get(level);
            List<AbstractMinecart> additions = CapabilityMinecartControllerAccessor.clt$getQueuedAdditions().get(level);
            List<UUID> unloads = CapabilityMinecartControllerAccessor.clt$getQueuedUnloads().get(level);
            Set<UUID> coupled = CapabilityMinecartController.loadedMinecartsWithCoupling.get(level);
            if ((loaded == null || loaded.isEmpty())
                    && (additions == null || additions.isEmpty())
                    && (unloads == null || unloads.isEmpty())
                    && (coupled == null || coupled.isEmpty())) {
                return;
            }
        }
        original.call(level);
    }

    @WrapOperation(
            method = "onServerWorldTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/redstone/link/controller/LinkedControllerServerHandler;tick(Lnet/minecraft/world/level/LevelAccessor;)V"
            ),
            remap = false
    )
    private static void clt$skipEmptyLinkedControllers(LevelAccessor level, Operation<Void> original) {
        if (ServerConfig.getEnableLazyTick()) {
            Map<?, ?> inputs = LinkedControllerServerHandler.receivedInputs.get(level);
            if (inputs == null || inputs.isEmpty()) {
                return;
            }
        }
        original.call(level);
    }

    @WrapOperation(
            method = "onServerWorldTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/contraptions/actors/trainControls/ControlsServerHandler;tick(Lnet/minecraft/world/level/LevelAccessor;)V"
            ),
            remap = false
    )
    private static void clt$skipEmptyControlsHandler(LevelAccessor level, Operation<Void> original) {
        if (ServerConfig.getEnableLazyTick()) {
            Map<?, ?> inputs = ControlsServerHandler.receivedInputs.get(level);
            if (inputs == null || inputs.isEmpty()) {
                return;
            }
        }
        original.call(level);
    }
}
