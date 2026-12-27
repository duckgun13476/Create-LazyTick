package net.pinkcats.createlazytick.mixin.OptElement.arm;

import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.pinkcats.createlazytick.bridge.Create.ISmartBlockEntityControl;
import net.pinkcats.createlazytick.config.ServerConfig;
import net.pinkcats.createlazytick.helper.util.LazyTickLogic;
import net.pinkcats.createlazytick.helper.NetworkSyncHelper;
import net.pinkcats.createlazytick.helper.util.ScheduleTicker;
import net.pinkcats.createlazytick.helper.extraDataTool.ArmExtraDataTool;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static net.pinkcats.createlazytick.CreateLazyTick.DropResourceLocation;
import static net.pinkcats.createlazytick.CreateLazyTick.IsServerReload;
//需要翻译文本
/**
 * 机械臂 (Mechanical Arm) 的懒加载优化 Mixin
 * <p>
 * 优化策略：
 * 1. 状态监测：通过 Phase 检测机械臂是否处于"寻找输入/输出"的空闲状态。
 * 2. 深度缓存：将配置文件的 String ID 预解析为 Block 对象，运行时仅进行引用对比 (O(1))，避免昂贵的 Registry 查询和字符串操作。
 * 3. 错峰机制：初始化时引入随机计时器偏移 (Jitter)，防止大量机械臂在同一 Tick 同时执行扫描导致 TPS 骤降 (Thundering Herd Problem)。
 */
@Mixin(ArmBlockEntity.class)
public abstract class ArmLazyTickMixin extends SmartBlockEntity {

    @Shadow(remap = false)
    List<ArmInteractionPoint> inputs;
    @Shadow(remap = false)
    List<ArmInteractionPoint> outputs;
    @Shadow(remap = false)
    ArmBlockEntity.Phase phase;

    @Unique
    private int createLazyTick$armTick = 0;

    // 缓存状态：决定当前机械臂的运行模式
    @Unique
    private boolean createLazyTick$ignoreLazy = false; // true = 忽略懒加载，全速运行
    @Unique
    private boolean createLazyTick$weakLazy = false;   // true = 弱懒加载，使用较短的睡眠间隔

    // 重校验间隔: 10秒 = 200 ticks
    @Unique
    private static final int REVALIDATE_INTERVAL = 200;

    // 静态存储解析后的 Block 对象，所有机械臂实例共享。
    // 相比存储 ResourceLocation，这彻底消除了运行时的 BuiltInRegistries.BLOCK.getKey() 反查开销。
    @Unique private static Set<Block> createLazyTick$cachedIgnoreBlocks = null;
    @Unique private static Set<Block> createLazyTick$cachedWeakBlocks = null;
    @Unique private static Set<Block> createLazyTick$cachedAlwaysActiveBlocks = null;
    @Unique private static boolean createLazyTick$configCacheNeedsRebuild = false;

    /**
     * Targets whose automation contract cannot tolerate deferred arm discovery.
     * Kept as resource identifiers so CBC remains an optional runtime dependency.
     */
    @Unique
    private static final Set<ResourceLocation> createLazyTick$alwaysActiveCompatBlocks = Set.of(
            DropResourceLocation("createbigcannons:autocannon_ammo_container"));

    public ArmLazyTickMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    // 缓存构建方法
    // 将配置中的 String (如 "minecraft:chest") 解析为实际的 Block 对象并存入 Set。
    // 该操作较慢，但仅在首次运行或重载配置时执行一次。
    @Unique
    private void createLazyTick$rebuildCaches() {
        ReferenceOpenHashSet<Block> ignoreSet = new ReferenceOpenHashSet<>();
        ReferenceOpenHashSet<Block> weakSet = new ReferenceOpenHashSet<>();
        ReferenceOpenHashSet<Block> compatSet = new ReferenceOpenHashSet<>();

        for (ResourceLocation loc : createLazyTick$alwaysActiveCompatBlocks) {
            if (BuiltInRegistries.BLOCK.containsKey(loc)) {
                compatSet.add(BuiltInRegistries.BLOCK.get(loc));
            }
        }

        // 解析忽略列表
        for (String id : ServerConfig.getArmIgnoreLazytickList()) {
            ResourceLocation loc = DropResourceLocation(id);
            if (BuiltInRegistries.BLOCK.containsKey(loc)) {
                ignoreSet.add(BuiltInRegistries.BLOCK.get(loc));
            }
        }

        // 解析弱懒加载列表
        for (String id : ServerConfig.getArmWeakLazytickList()) {
            ResourceLocation loc = DropResourceLocation(id);
            if (BuiltInRegistries.BLOCK.containsKey(loc)) {
                weakSet.add(BuiltInRegistries.BLOCK.get(loc));
            }
        }

        createLazyTick$cachedAlwaysActiveBlocks = compatSet;
        createLazyTick$cachedIgnoreBlocks = ignoreSet;
        createLazyTick$cachedWeakBlocks = weakSet;
    }

    // 维护缓存配置名单有效性
    @Unique
    private void createLazyTick$ensureConfigCaches() {
        // 情况1: 服务器重载配置 (IsServerReload)
        if (IsServerReload) {
            // Keep the last known-good sets for the reload grace window, then rebuild once
            // after it ends. Clearing here would temporarily remove compatibility protection.
            createLazyTick$configCacheNeedsRebuild = true;
            return;
        }

        // 情况2: 首次初始化，或重载结束后的单次重建
        if (createLazyTick$configCacheNeedsRebuild || createLazyTick$cachedIgnoreBlocks == null) {
            createLazyTick$rebuildCaches();
            createLazyTick$configCacheNeedsRebuild = false;
        }
    }


    // 判断方块是否在配置列表中
    // 直接对比 Block 对象的引用 (HashSet.contains),避免字符串类转换又查询的操作
    @Unique
    private boolean createLazyTick$isBlockInConfig(Block block, Set<Block> configSet) {
        return block != null && configSet != null && !configSet.isEmpty() && configSet.contains(block);
    }

    @Unique
    private boolean createLazyTick$isAlwaysActiveCompatBlock(Block block) {
        return block != null && createLazyTick$cachedAlwaysActiveBlocks != null
                && !createLazyTick$cachedAlwaysActiveBlocks.isEmpty()
                && createLazyTick$cachedAlwaysActiveBlocks.contains(block);
    }

    // 扫描逻辑
    // 遍历所有输入/输出点，判断是否接触了需要在"忽略懒加载列表"或"弱懒加载列表"中的容器。
    @Unique
    private void createLazyTick$scanUrgency() {
        if (level == null || level.isClientSide) return;

        createLazyTick$ensureConfigCaches();

        boolean foundIgnore = false;
        boolean foundWeak = false;

        // 检查输入端
        if (inputs != null) {
            for (ArmInteractionPoint point : inputs) {
                if (point == null) continue;
                // 获取世界中的方块状态 (必要开销,除非删了这玩意)
                BlockState state = level.getBlockState(point.getPos());
                Block block = state.getBlock();

                // 匹配
                if (createLazyTick$isAlwaysActiveCompatBlock(block)
                        || createLazyTick$isBlockInConfig(block, createLazyTick$cachedIgnoreBlocks)) {
                    foundIgnore = true;
                    break; // 如果已经全速,无需再查弱懒加载的部分和未查的其他方块
                }
                if (createLazyTick$isBlockInConfig(block, createLazyTick$cachedWeakBlocks)) {
                    foundWeak = true;
                }
            }
        }

        // 检查输出端 (如果输入端已经决定全速，则跳过输出端检查)
        if (!foundIgnore && outputs != null) {
            for (ArmInteractionPoint point : outputs) {
                // 类似逻辑
                if (point == null) continue;
                BlockState state = level.getBlockState(point.getPos());
                Block block = state.getBlock();

                if (createLazyTick$isAlwaysActiveCompatBlock(block)
                        || createLazyTick$isBlockInConfig(block, createLazyTick$cachedIgnoreBlocks)) {
                    foundIgnore = true;
                    break;
                }
                if (createLazyTick$isBlockInConfig(block, createLazyTick$cachedWeakBlocks)) {
                    foundWeak = true;
                }
            }
        }

        boolean oldIgnore = this.createLazyTick$ignoreLazy;
        boolean oldWeak = this.createLazyTick$weakLazy;

        this.createLazyTick$ignoreLazy = foundIgnore;
        this.createLazyTick$weakLazy = foundWeak;

        createLazyTick$control().lazytick$setExtraData(ArmExtraDataTool.packArmData(foundIgnore, foundWeak));

        if ((foundIgnore && !oldIgnore) || (foundWeak && !oldWeak)) {
            this.createLazyTick$resetDelayTick();
        }
    }

    @Unique
    private final ScheduleTicker ScanBlockType_Schedule = new ScheduleTicker(REVALIDATE_INTERVAL, this::createLazyTick$scanUrgency);

    @Unique
    private ISmartBlockEntityControl createLazyTick$control() {
        return (ISmartBlockEntityControl) (Object) this;
    }

    @Unique
    private void createLazyTick$resetDelayTick() {
        createLazyTick$armTick = 0;

        LazyTickLogic.setIntervalSafe(createLazyTick$control(), 1);
    }

    //初始化时执行一次扫描，并设置随机偏移
    @Inject(method = "initInteractionPoints", at = @At("RETURN"), remap = false)
    private void createLazyTick$onInitPoints(CallbackInfo ci) {
        createLazyTick$scanUrgency();
    }

    //定期检查环境 (每 10 秒)
    @Inject(method = "tick", at = @At("HEAD"), remap = false)
    private void createLazyTick$tickCheck(CallbackInfo ci) {
        if (!ServerConfig.getEnableLazyTick() || !ServerConfig.getEnableLazyArm()) return;
        if (level == null || level.isClientSide) return;

        NetworkSyncHelper.createLazyTick$syncPacketData(createLazyTick$control(),
                this.level, this.worldPosition, createLazyTick$control().createLazyTick$getCurrentSuperTick(), ServerConfig.getArmDelayMax());

        ScanBlockType_Schedule.RandomTick();
        /*if(!level.isClientSide()) {
            System.out.println("Arm:" + createLazyTick$armTick + "|" + this.createLazyTick$getLazyTickInterval());
        }*/
    }

    // 寻找输入懒加载计时器
    @Inject(method = "searchForItem", at = @At("HEAD"), cancellable = true, remap = false)
    private void createLazyTick$searchForItemHead(CallbackInfo ci) {
        if (!ServerConfig.getEnableLazyTick() || !ServerConfig.getEnableLazyArm()) return;

        if (createLazyTick$ignoreLazy) {
            createLazyTick$control().createLazyTick$setCurrentSuperTick(1);
            return;
        }

        createLazyTick$armTick++;
        if (createLazyTick$armTick < createLazyTick$control().createLazyTick$getCurrentSuperTick()) {
            ci.cancel();
        } else {
            createLazyTick$armTick = 0;
        }
    }

    // 寻找输入懒加载
    @Inject(method = "searchForItem", at = @At("RETURN"), remap = false)
    private void createLazyTick$searchForItemReturn(CallbackInfo ci) {
        if (!ServerConfig.getEnableLazyTick() || !ServerConfig.getEnableLazyArm()) return;
        if (createLazyTick$ignoreLazy) return;

        if (this.phase != ArmBlockEntity.Phase.SEARCH_INPUTS) {
            // 只要相位改变 (找到物品了)，立即重置等待，准备全速工作
            createLazyTick$resetDelayTick();
        } else {
            // 仍在寻找输入: 逐步增加睡眠时间
            int maxDelay = ServerConfig.getArmDelayMax();
            if (createLazyTick$weakLazy) {
                maxDelay = Math.min(ServerConfig.getArmWeakDelayMax(), maxDelay);
            }

            int currentInterval = createLazyTick$control().createLazyTick$getCurrentSuperTick();

            if (currentInterval < maxDelay) {
                int newInterval = LazyTickLogic.computeNextInterval(createLazyTick$control(), currentInterval, maxDelay);
                if (newInterval != currentInterval) {
                    LazyTickLogic.setIntervalSafe(createLazyTick$control(), newInterval);
                }
            }
        }
    }

    // 寻找输出懒加载计时器(注:机械臂搜索输入与搜索输出是互斥的)
    @Inject(method = "searchForDestination", at = @At("HEAD"), cancellable = true, remap = false)
    private void createLazyTick$searchForDestinationHead(CallbackInfo ci) {
        if (!ServerConfig.getEnableLazyTick() || !ServerConfig.getEnableLazyArm()) return;

        if (createLazyTick$ignoreLazy) {
            createLazyTick$control().createLazyTick$setCurrentSuperTick(1);
            return;
        }

        createLazyTick$armTick++;
        if (createLazyTick$armTick < createLazyTick$control().createLazyTick$getCurrentSuperTick()) {
            ci.cancel();
        } else {
            createLazyTick$armTick = 0;
        }
    }

    // 寻找输出懒加载逻辑
    @Inject(method = "searchForDestination", at = @At("RETURN"), remap = false)
    private void createLazyTick$searchForDestinationReturn(CallbackInfo ci) {
        if (!ServerConfig.getEnableLazyTick() || !ServerConfig.getEnableLazyArm()) return;
        if (createLazyTick$ignoreLazy) return;

        if (this.phase != ArmBlockEntity.Phase.SEARCH_OUTPUTS) {
            // 只要相位改变 (找到输出容器了)，立即重置
            createLazyTick$resetDelayTick();
        } else {
            // 仍在寻找输出: 增加睡眠时间
            int maxDelay = ServerConfig.getArmDelayMax();
            if (createLazyTick$weakLazy) {
                maxDelay = Math.min(ServerConfig.getArmWeakDelayMax(), maxDelay);
            }

            int currentInterval = createLazyTick$control().createLazyTick$getCurrentSuperTick();

            if (currentInterval < maxDelay) {
                int newInterval = LazyTickLogic.computeNextInterval(createLazyTick$control(), currentInterval, maxDelay);
                if (newInterval != currentInterval) {
                    LazyTickLogic.setIntervalSafe(createLazyTick$control(), newInterval);
                }
            }
        }
    }

    public List<Component> createLazyTick$getCustomTooltipInfo() {
        List<Component> tooltip = new ArrayList<>();

        int data = createLazyTick$control().lazytick$getExtraData();
        boolean ignore = ArmExtraDataTool.unpackIgnore(data);
        boolean weak = ArmExtraDataTool.unpackWeak(data);

        if (ignore) {
            tooltip.add(Component.translatable("createlazytick.arm.config_exemption_full_speed").withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("createlazytick.arm.ignore_list_disabled").withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("createlazytick.arm.cannot_change_interval").withStyle(ChatFormatting.GOLD));
        } else if (weak) {
            tooltip.add(Component.translatable("createlazytick.arm.config_exemption_weak").withStyle(ChatFormatting.YELLOW));
            tooltip.add(Component.translatable("createlazytick.arm.weak_list_shortened").withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("createlazytick.arm.can_change_by_force").withStyle(ChatFormatting.GRAY));
        }

        return tooltip;
    }

    public boolean createLazyTick$shouldRenderTier() {
        int data = createLazyTick$control().lazytick$getExtraData();
        boolean ignore = ArmExtraDataTool.unpackIgnore(data);
        return !ignore;
    }

    public boolean createLazyTick$shouldRenderMode() {
        int data = createLazyTick$control().lazytick$getExtraData();
        boolean ignore = ArmExtraDataTool.unpackIgnore(data);
        return !ignore;
    }
}
