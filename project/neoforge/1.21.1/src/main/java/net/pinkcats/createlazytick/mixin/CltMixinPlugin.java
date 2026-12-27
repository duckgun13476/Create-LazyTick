package net.pinkcats.createlazytick.mixin;

import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

import java.io.InputStream;
import java.util.List;
import java.util.Set;

/**
 * Guards optional addon compatibility mixins so Create LazyTick runs cleanly
 * whether or not optional Create addons are installed.
 */
public class CltMixinPlugin implements IMixinConfigPlugin {

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.contains(".compat.createconnected.")) {
            return isModAndClassPresent("create_connected", targetClassName);
        }
        if (mixinClassName.contains(".compat.creatediesel.")) {
            return isModAndClassPresent("createdieselgenerators", targetClassName);
        }
        return true;
    }

    private static boolean isModAndClassPresent(String modId, String targetClassName) {
        try {
            LoadingModList modList = LoadingModList.get();
            if (modList == null || modList.getModFileById(modId) == null) {
                return false;
            }
            String resource = targetClassName.replace('.', '/') + ".class";
            try (InputStream in = MixinService.getService().getResourceAsStream(resource)) {
                return in != null;
            }
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
