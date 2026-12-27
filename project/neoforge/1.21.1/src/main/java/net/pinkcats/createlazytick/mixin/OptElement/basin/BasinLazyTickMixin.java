package net.pinkcats.createlazytick.mixin.OptElement.basin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.logistics.funnel.FunnelBlock;
import com.simibubi.create.content.processing.basin.BasinBlock;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.createmod.catnip.data.Iterate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.pinkcats.createlazytick.bridge.Basin.IBasinOptimization;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = BasinBlockEntity.class)
public abstract class BasinLazyTickMixin extends BlockEntity implements IBasinOptimization {

    @Shadow(remap = false) protected List<ItemStack> spoutputBuffer;
    @Shadow(remap = false) protected List<FluidStack> spoutputFluidBuffer;

    public BasinLazyTickMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Unique
    private BlazeBurnerBlock.HeatLevel lazytick$cachedHeatLevel = null;

    @Unique
    private BlockPos clt$belowPos;

    @Unique
    private BlockPos[] clt$hRelPos;

    @Unique
    private BlockPos[] clt$hBelowPos;

    @Unique
    private void clt$ensureHorizontalPosCache() {
        BlockPos[] rels = new BlockPos[4];
        BlockPos[] belows = new BlockPos[4];
        for (Direction d : Iterate.horizontalDirections) {
            int idx = d.get2DDataValue();
            BlockPos rel = this.worldPosition.relative(d);
            rels[idx] = rel;
            belows[idx] = rel.below();
        }
        this.clt$hRelPos = rels;
        this.clt$hBelowPos = belows;
    }

    //手动实现获取热量等级的方法
    //复刻了新版 BasinBlockEntity.getHeatLevel() 的逻辑
    //包含 NPE 检查和单 Tick 缓存机制
    @Override
    public BlazeBurnerBlock.HeatLevel clt$getHeatLevel() {
        if (lazytick$cachedHeatLevel == null) {
            if (level == null) return BlazeBurnerBlock.HeatLevel.NONE;
            BlockPos below = this.clt$belowPos;
            if (below == null) {
                below = worldPosition.below();
                this.clt$belowPos = below;
            }
            BlockState stateBelow = level.getBlockState(below);
            lazytick$cachedHeatLevel = BlazeBurnerBlock.getHeatLevelOf(stateBelow);
        }
        return lazytick$cachedHeatLevel;
    }

    @WrapOperation(
            method = "updateSpoutput",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/processing/basin/BasinBlock;canOutputTo(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z"
            ),
            remap = false
    )
    private boolean clt$canOutputToCachedPos(
            BlockGetter world,
            BlockPos pos,
            Direction dir,
            Operation<Boolean> original
    ) {
        if (!ServerConfig.getEnableLazyTick()
                || !dir.getAxis().isHorizontal()
                || !pos.equals(this.worldPosition)) {
            return original.call(world, pos, dir);
        }
        if (this.clt$hRelPos == null || this.clt$hBelowPos == null) {
            this.clt$ensureHorizontalPosCache();
        }
        int idx = dir.get2DDataValue();
        BlockPos rel = this.clt$hRelPos[idx];
        BlockPos below = this.clt$hBelowPos[idx];
        BlockState state = world.getBlockState(rel);
        if (FunnelBlock.isFunnel(state)) {
            if (FunnelBlock.getFunnelFacing(state) == dir) {
                return false;
            }
        } else if (!state.getCollisionShape(world, rel).isEmpty()) {
            return false;
        } else {
            BlockEntity be = world.getBlockEntity(below);
            if (be instanceof BeltBlockEntity belt) {
                return belt.getSpeed() == 0 || belt.getMovementFacing() != dir.getOpposite();
            }
        }
        DirectBeltInputBehaviour directOutput = BlockEntityBehaviour.get(world, below, DirectBeltInputBehaviour.TYPE);
        return directOutput != null && directOutput.canInsertFromSide(dir);
    }

    @Override
    public boolean clt$isOutputBufferEmpty() {
        return spoutputBuffer.isEmpty() && spoutputFluidBuffer.isEmpty();
    }

    @Inject(method = "tick", at = @At("HEAD"), remap = false)
    private void clt$onTick(CallbackInfo ci) {
        // 每 Tick 开始时重置缓存，确保数据实时性
        lazytick$cachedHeatLevel = null;
    }
}