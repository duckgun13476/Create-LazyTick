package net.pinkcats.createlazytick.mixin.Create;

import com.simibubi.create.content.schematics.ServerSchematicLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(value = ServerSchematicLoader.class, remap = false)
public interface ServerSchematicLoaderAccessor {

    @Accessor(value = "activeUploads", remap = false)
    Map<String, ?> clt$getActiveUploads();
}
