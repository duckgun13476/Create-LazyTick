package net.pinkcats.createlazytick.mixin.OptElement.fluid;


import com.simibubi.create.content.fluids.FluidNetwork;
import com.simibubi.create.foundation.ICapabilityProvider;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.pinkcats.createlazytick.config.ServerConfig;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;


@Mixin(value = FluidNetwork.class, remap = false)
    public abstract class FluidNetworkTransferSpeedMixin {

        @Shadow
        ICapabilityProvider<IFluidHandler> source;

        @Shadow
        public abstract void reset();

        @Unique
        private static final String CLT$INVALID_CACHE_MSG = "invalid cache";

        @WrapOperation(
                method = "tick",
                at = @At(
                        value = "FIELD",
                        target = "Lcom/simibubi/create/content/fluids/FluidNetwork;transferSpeed:I",
                        opcode = Opcodes.PUTFIELD
                ),
                require = 0
        )
        private void createlazytick$scaleTransferSpeed(FluidNetwork self, int value, Operation<Void> original) {
            if (!ServerConfig.getEnableLazyTick() || !ServerConfig.getEnableLazyFluid()) {
                original.call(self, value);
                return;
            }
            float mult = ServerConfig.getFluidDelayMax();
            original.call(self, (int) Math.max(1, value * mult));
        }

        @WrapOperation(
                method = "tick",
                at = @At(
                        value = "INVOKE",
                        target = "Lcom/simibubi/create/foundation/ICapabilityProvider;getCapability()Ljava/lang/Object;"
                ),
                require = 0
        )
        private Object createlazytick$safeGetCapability(ICapabilityProvider<?> provider, Operation<Object> original) {
            try {
                Object capability = original.call(provider);
                if (capability == null && provider == this.source) {
                    this.source = null;
                    this.reset();
                }
                return capability;
            } catch (IllegalStateException ex) {
                // Silent self-heal for migrated worlds: skip this cycle and let the network rebuild capability caches.
                String msg = ex.getMessage();
                if (msg != null && msg.toLowerCase().contains(CLT$INVALID_CACHE_MSG)) {
                    if (provider == this.source) {
                        this.source = null;
                    }
                    this.reset();
                    return null;
                }
                throw ex;
            }
        }
    }



