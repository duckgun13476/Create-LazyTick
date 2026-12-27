package net.pinkcats.createlazytick.mixin.OptElement.fan;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.fan.processing.AllFanProcessingTypes;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessing;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.pinkcats.createlazytick.CreateLazyTick;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Caches FanProcessing.canProcess() results per built-in FanProcessingType (SPLASHING, BLASTING,
 * SMOKING, HAUNTING) for component-clean ItemStacks, and caches AllFanProcessingTypes.parseLegacy().
 *
 * Third-party FanProcessingTypes (e.g., CreateDragonsPlus) bypass the cache completely.
 * RecipeManager identity changes and reload windows invalidate all maps cleanly.
 */
@Mixin(value = FanProcessing.class, remap = false)
public abstract class FanProcessingOptMixin {

    @Unique
    private static final int CLT$MAX_CACHE_SIZE = 4096;

    @Unique
    private static final int CLT$MAX_PARSE_CACHE_SIZE = 64;

    @Unique
    private static volatile RecipeManager clt$cachedRecipeManager;

    @Unique
    @SuppressWarnings("unchecked")
    private static final Map<Item, Boolean>[] clt$canProcessCaches = new Map[]{
            new IdentityHashMap<Item, Boolean>(),
            new IdentityHashMap<Item, Boolean>(),
            new IdentityHashMap<Item, Boolean>(),
            new IdentityHashMap<Item, Boolean>()
    };

    @Unique
    private static final ConcurrentHashMap<String, FanProcessingType> clt$parseCache = new ConcurrentHashMap<>();

    @Unique
    private static int clt$builtinTypeIndex(FanProcessingType type) {
        if (type == AllFanProcessingTypes.SPLASHING) return 0;
        if (type == AllFanProcessingTypes.BLASTING) return 1;
        if (type == AllFanProcessingTypes.SMOKING) return 2;
        if (type == AllFanProcessingTypes.HAUNTING) return 3;
        return -1;
    }

    @Unique
    private static boolean clt$cachedCanProcess(
            FanProcessingType type,
            ItemStack stack,
            Level level,
            Operation<Boolean> original
    ) {
        if (!ServerConfig.getEnableLazyTick()
                || CreateLazyTick.IsServerReload
                || level == null
                || level.isClientSide
                || stack.isEmpty()
                || !stack.isComponentsPatchEmpty()) {
            return original.call(type, stack, level);
        }

        int idx = clt$builtinTypeIndex(type);
        if (idx < 0) {
            return original.call(type, stack, level);
        }

        RecipeManager rm = level.getRecipeManager();
        if (rm != clt$cachedRecipeManager) {
            for (int i = 0; i < clt$canProcessCaches.length; i++) {
                clt$canProcessCaches[i].clear();
            }
            clt$cachedRecipeManager = rm;
        }

        Map<Item, Boolean> cache = clt$canProcessCaches[idx];
        Item item = stack.getItem();
        Boolean cached = cache.get(item);
        if (cached != null) {
            return cached.booleanValue();
        }

        boolean result = original.call(type, stack, level);
        if (cache.size() < CLT$MAX_CACHE_SIZE) {
            cache.put(item, Boolean.valueOf(result));
        }
        return result;
    }

    @WrapOperation(
            method = "canProcess(Lnet/minecraft/world/entity/item/ItemEntity;Lcom/simibubi/create/content/kinetics/fan/processing/FanProcessingType;)Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/fan/processing/FanProcessingType;canProcess(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;)Z"
            ),
            remap = false
    )
    private static boolean clt$wrapEntityCanProcess(
            FanProcessingType type,
            ItemStack stack,
            Level level,
            Operation<Boolean> original
    ) {
        return clt$cachedCanProcess(type, stack, level, original);
    }

    @WrapOperation(
            method = "applyProcessing(Lcom/simibubi/create/content/kinetics/belt/transport/TransportedItemStack;Lnet/minecraft/world/level/Level;Lcom/simibubi/create/content/kinetics/fan/processing/FanProcessingType;)Lcom/simibubi/create/content/kinetics/belt/behaviour/TransportedItemStackHandlerBehaviour$TransportedResult;",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/fan/processing/FanProcessingType;canProcess(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;)Z"
            ),
            remap = false
    )
    private static boolean clt$wrapBeltCanProcess(
            FanProcessingType type,
            ItemStack stack,
            Level level,
            Operation<Boolean> original
    ) {
        return clt$cachedCanProcess(type, stack, level, original);
    }

    @WrapOperation(
            method = {
                    "canProcess(Lnet/minecraft/world/entity/item/ItemEntity;Lcom/simibubi/create/content/kinetics/fan/processing/FanProcessingType;)Z",
                    "decrementProcessingTime(Lnet/minecraft/world/entity/item/ItemEntity;Lcom/simibubi/create/content/kinetics/fan/processing/FanProcessingType;)I"
            },
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/fan/processing/AllFanProcessingTypes;parseLegacy(Ljava/lang/String;)Lcom/simibubi/create/content/kinetics/fan/processing/FanProcessingType;"
            ),
            remap = false
    )
    private static FanProcessingType clt$cacheParseLegacy(String name, Operation<FanProcessingType> original) {
        if (!ServerConfig.getEnableLazyTick() || name == null || name.isEmpty()) {
            return original.call(name);
        }
        FanProcessingType cached = clt$parseCache.get(name);
        if (cached != null) {
            return cached;
        }
        FanProcessingType resolved = original.call(name);
        if (resolved != null && clt$parseCache.size() < CLT$MAX_PARSE_CACHE_SIZE) {
            clt$parseCache.putIfAbsent(name, resolved);
        }
        return resolved;
    }
}
