package net.pinkcats.createlazytick.mixin.Create;

import net.pinkcats.createlazytick.helper.ClockDisplayState;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.bridge.Create.CltHooks;
import net.pinkcats.createlazytick.bridge.Create.ISmartBlockEntityControl;
import net.pinkcats.createlazytick.config.ServerConfig;
import net.pinkcats.createlazytick.helper.util.LazyTickLogic;
import net.pinkcats.createlazytick.helper.tooltip.LazyTickTier;
import net.pinkcats.createlazytick.helper.tooltip.LazyTickTooltipWhiteList;
import net.pinkcats.createlazytick.manager.ForcedActiveManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

@Mixin(value = SmartBlockEntity.class, priority = 2000, remap = false)
public abstract class SmartBlockEntityControlMixin extends BlockEntity implements ISmartBlockEntityControl, CltHooks.Smart {

    @Unique private static final BlockEntityBehaviour[] CLT$EMPTY_BEHAVIOURS = new BlockEntityBehaviour[0];
    @Unique private static final boolean CLT$BASE_BEHAVIOUR_MIXINED = clt$detectBaseBehaviourMixins();
    @Unique private static volatile Class<?> clt$vanillaTickConsumerClass;

    @Unique
    private static boolean clt$detectBaseBehaviourMixins() {
        for (Method m : BlockEntityBehaviour.class.getDeclaredMethods()) {
            if (Modifier.isStatic(m.getModifiers())) continue;
            int pc = m.getParameterCount();
            if (pc > 1 || (pc == 1 && m.getParameterTypes()[0] != CallbackInfo.class)) continue;
            String n = m.getName();
            if (n.contains("handler$") || n.contains("redirect$") || n.contains("wrapOperation$")
                    || n.contains("wrapWithCondition$")) {
                return true;
            }
        }
        return false;
    }

    @Unique
    private static final ClassValue<Boolean> CLT$BEHAVIOUR_NEEDS_TICK = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            if (CLT$BASE_BEHAVIOUR_MIXINED) return Boolean.TRUE;
            try {
                return type.getMethod("tick").getDeclaringClass() != BlockEntityBehaviour.class
                        || type.getMethod("lazyTick").getDeclaringClass() != BlockEntityBehaviour.class;
            } catch (NoSuchMethodException e) {
                return Boolean.TRUE;
            }
        }
    };

    @Shadow(remap = false) private boolean initialized;
    @Shadow(remap = false) private Map<BehaviourType<?>, BlockEntityBehaviour> behaviours;

    @Unique private byte clt$outerDispatchMask;
    @Unique private BlockEntityBehaviour[] clt$tickableBehaviours;
    @Unique private CltHooks.CustomBehaviourTick[] clt$customTickBehaviours;
    @Unique private boolean clt$emptyBehaviours;

    @Override
    public byte clt$getOuterDispatchMask() {
        byte mask = this.clt$outerDispatchMask;
        if (mask != 0) return mask;
        mask = (byte) 0x80;
        if (this instanceof CltHooks.OuterSkip) mask |= 1;
        if (this instanceof CltHooks.CustomTick) mask |= 2;
        if (this instanceof CltHooks.Sleepable) mask |= 4;
        this.clt$outerDispatchMask = mask;
        return mask;
    }

    @Override
    public boolean clt$isInitialized() {
        return this.initialized;
    }

    @Override
    public boolean clt$hasEmptyTickableBehaviours() {
        if (this.clt$tickableBehaviours == null) {
            this.clt$rebuildTickableBehaviours();
        }
        return this.clt$emptyBehaviours;
    }

    @Unique
    private void clt$invalidateBehaviours() {
        this.clt$tickableBehaviours = null;
        this.clt$customTickBehaviours = null;
        this.clt$emptyBehaviours = false;
    }

    @Unique
    private BlockEntityBehaviour[] clt$rebuildTickableBehaviours() {
        int currentSize = this.behaviours.size();
        BlockEntityBehaviour first = null;
        ArrayList<BlockEntityBehaviour> tickable = null;
        if (currentSize > 0) {
            for (BlockEntityBehaviour b : this.behaviours.values()) {
                if (b == null || !CLT$BEHAVIOUR_NEEDS_TICK.get(b.getClass())) continue;
                if (first == null) {
                    first = b;
                } else {
                    if (tickable == null) {
                        tickable = new ArrayList<>(currentSize);
                        tickable.add(first);
                    }
                    tickable.add(b);
                }
            }
        }
        if (first == null) {
            this.clt$tickableBehaviours = CLT$EMPTY_BEHAVIOURS;
            this.clt$customTickBehaviours = null;
            this.clt$emptyBehaviours = true;
            return CLT$EMPTY_BEHAVIOURS;
        }
        BlockEntityBehaviour[] arr = tickable == null
                ? new BlockEntityBehaviour[] { first }
                : tickable.toArray(CLT$EMPTY_BEHAVIOURS);
        CltHooks.CustomBehaviourTick[] customArr = null;
        for (int i = 0; i < arr.length; i++) {
            if (arr[i] instanceof CltHooks.CustomBehaviourTick custom) {
                if (customArr == null) customArr = new CltHooks.CustomBehaviourTick[arr.length];
                customArr[i] = custom;
            }
        }
        this.clt$tickableBehaviours = arr;
        this.clt$customTickBehaviours = customArr;
        this.clt$emptyBehaviours = false;
        return arr;
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/foundation/blockEntity/SmartBlockEntity;forEachBehaviour(Ljava/util/function/Consumer;)V"
            ),
            remap = false
    )
    private boolean clt$fastTickBehaviours(SmartBlockEntity self, Consumer<BlockEntityBehaviour> action) {
        if (!ServerConfig.getEnableLazyTick()) return true;
        Class<?> actionClass = action.getClass();
        Class<?> expected = clt$vanillaTickConsumerClass;
        if (expected == null) {
            if (!actionClass.getName().startsWith("com.simibubi.create.foundation.blockEntity.SmartBlockEntity$$Lambda")) {
                return true;
            }
            clt$vanillaTickConsumerClass = actionClass;
        } else if (actionClass != expected) {
            return true;
        }
        BlockEntityBehaviour[] arr = this.clt$tickableBehaviours;
        if (arr == null) arr = this.clt$rebuildTickableBehaviours();
        int len = arr.length;
        if (len == 0) return false;
        CltHooks.CustomBehaviourTick[] customArr = this.clt$customTickBehaviours;
        if (customArr == null) {
            for (int i = 0; i < len; i++) arr[i].tick();
            return false;
        }
        for (int i = 0; i < len; i++) {
            CltHooks.CustomBehaviourTick custom = customArr[i];
            if (custom != null && custom.clt$tryCustomBehaviourTick()) continue;
            arr[i].tick();
        }
        return false;
    }

    @Inject(method = "attachBehaviourLate", at = @At("RETURN"), remap = false)
    private void clt$onAttachBehaviourLate(BlockEntityBehaviour behaviour, CallbackInfo ci) {
        clt$invalidateBehaviours();
    }

    @Inject(method = "removeBehaviour", at = @At("RETURN"), remap = false)
    private void clt$onRemoveBehaviour(BehaviourType<?> type, CallbackInfo ci) {
        clt$invalidateBehaviours();
    }

    @Unique private String lazytick$ownerName = "";
    @Unique private UUID lazytick$ownerUUID = Util.NIL_UUID;
    @Unique private LazyTickTier lazytick$syncedTier = LazyTickTier.ACTIVE;
    @Unique private int createLazyTick$CurrentDelayTick = 1;
    @Unique private int lazytick$extraData = 0;
    @Unique private int lazyTick$dynamicValue = 100;
    @Unique private int lazyTick$forcedValue = -1;

    public SmartBlockEntityControlMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }


    @Inject(method = "initialize", at = @At("RETURN"), remap = false)
    private void lazytick$onInit(CallbackInfo ci) {
        clt$invalidateBehaviours();
        LazyTickTooltipWhiteList whiteItem = LazyTickTooltipWhiteList.getByEntity(this);
        if (whiteItem == null) return;
        /*System.out.println("[LazyTick Init] Pos: " + this.worldPosition +
                " | Dyn: " + this.lazyTick$dynamicValue +
                " | Frc: " + this.lazyTick$forcedValue);*/
        if (this.level != null && !this.level.isClientSide()) {
            LazyTickLogic.updateState(this);
        }
    }

    @Inject(method = "invalidate", at = @At("HEAD"), remap = false)
    private void lazytick$onInvalidate(CallbackInfo ci) {
        if (level == null || level.isClientSide) return;

        if (!level.isLoaded(this.worldPosition)) return;

        // 准备检查方块一致性(下位世界内的方块id)
        BlockState stateInLevel = level.getBlockState(this.worldPosition);

        // 如果世界里的方块ID 不等于 方块实体记忆的方块ID(this.getBlockState().getBlock())
        // 世界方块id变化快于方块实体回收速度
        if (!stateInLevel.is(this.getBlockState().getBlock())) {
            ForcedActiveManager.unregister(level, this.worldPosition);
        }
    }

    // Server -> disk
    @Inject(method = "write", at = @At("RETURN"))
    private void lazytick$writeNBT(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        LazyTickTooltipWhiteList whiteItem = LazyTickTooltipWhiteList.getByEntity(this);
        if (whiteItem == null) return;

        if (!this.lazytick$ownerUUID.equals(Util.NIL_UUID)) {
            tag.putUUID("cltUUID", this.lazytick$ownerUUID);
        }

        if (this.lazytick$ownerName != null && !this.lazytick$ownerName.isEmpty()) {
            tag.putString("cltOwner", this.lazytick$ownerName);
        }

        tag.putInt("cltCurrentInterval", this.createLazyTick$CurrentDelayTick);
        //System.out.println("interval write");

        if (this.lazytick$syncedTier != LazyTickTier.ACTIVE) {
            tag.putInt("cltTier", this.lazytick$syncedTier.ordinal());
            //System.out.println("tier write");
        }
        if (this.lazytick$extraData != 0) {
            tag.putInt("cltExtraData", this.lazytick$extraData);
            //System.out.println("extradata write");
        }

        if (this.lazyTick$dynamicValue != 100) {
            tag.putInt("cltDynamic", this.lazyTick$dynamicValue);
            //System.out.println("dynamic write");
        }

        if (this.lazyTick$forcedValue != -1) {
            tag.putInt("cltForced", this.lazyTick$forcedValue);
            //System.out.println("force write");
        }
    }

    // disk -> Client
    @Inject(method = "read", at = @At("RETURN"))
    private void lazytick$readNBT(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        clt$invalidateBehaviours();
        //System.out.println("data read");

        if (tag.hasUUID("cltUUID")) {
            this.lazytick$ownerUUID = tag.getUUID("cltUUID");
        } else {
            this.lazytick$ownerUUID = Util.NIL_UUID;
        }

        if (tag.contains("cltOwner")) {
            this.lazytick$ownerName = tag.getString("cltOwner");
        } else {
            this.lazytick$ownerName = "";
        }

        if (tag.contains("cltTier")) {
            int ordinal = tag.getInt("cltTier");
            if (ordinal >= 0 && ordinal < LazyTickTier.values().length) {
                this.lazytick$syncedTier = LazyTickTier.values()[ordinal];
            }
        } else {
            this.lazytick$syncedTier = LazyTickTier.ACTIVE;
        }


        if (tag.contains("cltExtraData")) {
            this.lazytick$extraData = tag.getInt("cltExtraData");
        } else {
            this.lazytick$extraData = 0;
        }

        if (tag.contains("cltDynamic")) {
            this.lazyTick$dynamicValue = tag.getInt("cltDynamic");
        } else {
            this.lazyTick$dynamicValue = 100;
        }

        if (tag.contains("cltForced")) {
            this.lazyTick$forcedValue = tag.getInt("cltForced");
        } else {
            this.lazyTick$forcedValue = -1;
        }

        // [关键新增] 读取数值
        if (tag.contains("cltCurrentInterval")) {
            this.createLazyTick$CurrentDelayTick = tag.getInt("cltCurrentInterval");
        }

        // [新增] 客户端收到数值后，自己推算颜色。
        // 这样服务端就不需要主动广播变色了！
        if (this.level != null && this.level.isClientSide) {
            LazyTickTooltipWhiteList white = LazyTickTooltipWhiteList.getByEntity(this);
            if (white != null) {
                this.lazytick$syncedTier = LazyTickTier.fromTicks(this.createLazyTick$CurrentDelayTick, white.getMaxTick());
            }
        }
    }


    @Override
    public boolean lazytick$isDefaultState() {
        return this.lazyTick$dynamicValue == 100 && this.lazyTick$forcedValue == -1;
    }

    @Override
    public void createLazyTick$applyDisplayState(ClockDisplayState state) {
        if (this.level == null || !this.level.isClientSide) return;
        this.createLazyTick$CurrentDelayTick = state.interval();
        this.lazyTick$dynamicValue = state.dynamic();
        this.lazyTick$forcedValue = state.forced();
        this.lazytick$extraData = state.extraData();
        this.lazytick$ownerName = state.owner();
        LazyTickTooltipWhiteList white = LazyTickTooltipWhiteList.getByEntity(this);
        if (white != null) this.lazytick$syncedTier = LazyTickTier.fromTicks(state.interval(), white.getMaxTick());
    }

    @Override
    public LazyTickTier lazytick$getSyncedTier() { return this.lazytick$syncedTier; }

    @Override
    public void lazytick$setSyncedTier(int currentTick, int maxTick) {
        //System.out.println("Update Sync Entity Data");
        this.lazytick$syncedTier = LazyTickTier.fromTicks(currentTick, maxTick);
    }

    @Override
    public int lazytick$getExtraData() {
        return this.lazytick$extraData;
    }

    @Override
    public void lazytick$setExtraData(int data) {
        if (this.lazytick$extraData != data) {
            this.lazytick$extraData = data;
            if (this.level != null) this.level.blockEntityChanged(this.worldPosition);
            this.createLazyTick$sendBlockUpdated();
        }
    }


    @Override
    public void createLazyTick$sendBlockUpdated() {
        if (this.level != null) {
            BlockState state = this.getBlockState();
            /*if (!this.level.isClientSide) {
                long time = this.level.getGameTime();
                System.out.println("[Packet Check] 发送更新包 -> Pos: " + this.worldPosition + " | Time: " + time);
            }*/
            this.level.sendBlockUpdated(this.worldPosition, state, state, 3);
        }
    }

    // Interface

    @Override
    public String createLazyTick$getOwnerName() { return this.lazytick$ownerName; }

    @Override
    public void createLazyTick$setOwnerName(String value) {
        if (!Objects.equals(this.lazytick$ownerName, value)) {
            this.lazytick$ownerName = value;
            if (this.level != null) this.level.blockEntityChanged(this.worldPosition);
            this.setChanged();
        }
    }

    @Override
    public UUID createLazyTick$getOwnerUUID() { return this.lazytick$ownerUUID; }

    @Override
    public void createLazyTick$setOwnerUUID(UUID uuid) {
        if (!Objects.equals(this.lazytick$ownerUUID, uuid)) {
            this.lazytick$ownerUUID = uuid;
            if (this.level != null) this.level.blockEntityChanged(this.worldPosition);
            this.setChanged();
        }
    }

    @Override
    public BlockPos CLT$getPos() {
        return this.worldPosition;
    }

    @Override
    public ResourceKey<Level> CLT$getDimension(){
        if (level != null) {
            return level.dimension();
        }
        return null;
    }

    @Override
    public void createLazyTick$setCurrentSuperTick(int tick) {
        this.createLazyTick$CurrentDelayTick = tick;
    }

    @Override
    public int createLazyTick$getCurrentSuperTick() {
        return this.createLazyTick$CurrentDelayTick;
    }

    /**
     * <p><strong>Warning：</strong> use this method directly may cause unexpected logic error.<p>
     * You can use this method to update lazytick state:{@link LazyTickLogic#updateState(ISmartBlockEntityControl)}</p>
     */
    @Override
    public void createLazyTick$setDelayForced(boolean isForced) {
        if (!isForced) {
            this.lazyTick$forcedValue = -1;
        } else {
            if (this.lazyTick$forcedValue == -1) {
                // 如果有人开启了强制模式却忘了设数值，默认给个 1 防止出 Bug
                this.lazyTick$forcedValue = 1;
            }
        }
        // 保存一下(数据一致性)
        this.setChanged();
    }

    @Override
    public boolean createLazyTick$isDelayForced() {
        return this.lazyTick$forcedValue != -1;
    }

    @Override
    public int createLazyTick$getDynamicValue() {
        return this.lazyTick$dynamicValue;
    }

    /**
     * <p><strong>Warning：</strong> use this method directly may cause unexpected logic error.<p>
     * You can use this method to switch lazytick mode:{@link LazyTickLogic#switchMode(ISmartBlockEntityControl, boolean, int)}</p>
     */
    @Override
    public void createLazyTick$setDynamicValue(int value) {
        if (this.lazyTick$dynamicValue != value) {
            this.lazyTick$dynamicValue = value;

            if (this.lazytick$isDefaultState()) {
                this.lazytick$ownerName = "";
            }

            if (this.level != null) this.level.blockEntityChanged(this.worldPosition); // save
            LazyTickLogic.updateState(this);
            this.createLazyTick$sendBlockUpdated(); // sync to client (UI render)
        }
    }

    @Override
    public int createLazyTick$getForcedValue() {
        return this.lazyTick$forcedValue;
    }

    /**
     * <p><strong>Warning：</strong> use this method directly may cause unexpected logic error.<p>
     * You can use this method to switch lazytick mode:{@link LazyTickLogic#switchMode(ISmartBlockEntityControl, boolean, int)}</p>
     */
    @Override
    public void createLazyTick$setForcedValue(int value) {
        if (this.lazyTick$forcedValue != value) {
            this.lazyTick$forcedValue = value;

            if (this.lazytick$isDefaultState()) {
                this.lazytick$ownerName = "";
            }
            if (this.level != null) this.level.blockEntityChanged(this.worldPosition);
            LazyTickLogic.updateState(this);
            this.createLazyTick$sendBlockUpdated();
        }
    }
}
