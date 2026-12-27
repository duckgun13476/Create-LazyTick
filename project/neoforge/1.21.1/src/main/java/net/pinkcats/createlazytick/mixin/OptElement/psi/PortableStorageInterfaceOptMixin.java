package net.pinkcats.createlazytick.mixin.OptElement.psi;

import com.simibubi.create.content.contraptions.actors.psi.PortableStorageInterfaceBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Skips redundant config lookups and server-side animation updates on idle
 * PortableStorageInterfaceBlockEntities (after super.tick() and PortableInterfaceLeaseMixin).
 */
@Mixin(value = PortableStorageInterfaceBlockEntity.class, remap = false)
public abstract class PortableStorageInterfaceOptMixin extends SmartBlockEntity {

    @Shadow(remap = false)
    protected int transferTimer;

    @Shadow(remap = false)
    public int keepAlive;

    protected PortableStorageInterfaceOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/contraptions/actors/psi/PortableStorageInterfaceBlockEntity;isConnected()Z",
                    ordinal = 0
            ),
            cancellable = true,
            remap = false
    )
    private void clt$skipIdleServerPsiTick(CallbackInfo ci) {
        if (ServerConfig.getEnableLazyTick()
                && this.level != null
                && !this.level.isClientSide
                && !this.isVirtual()
                && this.keepAlive <= 0
                && this.transferTimer <= 0) {
            ci.cancel();
        }
    }
}
