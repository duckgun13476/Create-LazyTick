package net.pinkcats.createlazytick.mixin.Create;

import com.simibubi.create.foundation.tileEntity.TileEntityBehaviour;
import com.simibubi.create.foundation.tileEntity.SmartTileEntity;
import com.simibubi.create.foundation.tileEntity.behaviour.scrollvalue.ScrollValueBehaviour;
import com.simibubi.create.foundation.tileEntity.behaviour.scrollvalue.ScrollOptionBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;

@Mixin(value = ScrollOptionBehaviour.class, remap = false)
public abstract class ScrollOptionBehaviourGuardMixin {

    @Unique
    private static final Field createLazyTick$OPTIONS_FIELD = createLazyTick$findOptionsField();

    @Inject(method = "get", at = @At("HEAD"), cancellable = true)
    private void createLazyTick$guardInvalidIndex(CallbackInfoReturnable<Enum> cir) {
        int corrected = createLazyTick$sanitizeIndex();
        cir.setReturnValue(createLazyTick$getOptions()[corrected]);
    }

    @Unique
    private int createLazyTick$sanitizeIndex() {
        Enum[] options = createLazyTick$getOptions();
        if (options == null || options.length == 0) {
            return 0;
        }

        ScrollValueBehaviour scrollValueBehaviour = (ScrollValueBehaviour) (Object) this;
        TileEntityBehaviour blockEntityBehaviour = (TileEntityBehaviour) (Object) this;
        // Create 0.4 get() reads the live scroll preview, not the committed value.
        int currentValue = scrollValueBehaviour.scrollableValue;
        int maxIndex = options.length - 1;
        if (currentValue >= 0 && currentValue <= maxIndex) {
            return currentValue;
        }

        int corrected = Math.max(0, Math.min(currentValue, maxIndex));
        scrollValueBehaviour.scrollableValue = corrected;

        SmartTileEntity blockEntity = blockEntityBehaviour.tileEntity;
        if (blockEntity != null) {
            blockEntity.setChanged();
        }

        return corrected;
    }

    @Unique
    private Enum[] createLazyTick$getOptions() {
        if (createLazyTick$OPTIONS_FIELD == null) {
            return null;
        }

        try {
            return (Enum[]) createLazyTick$OPTIONS_FIELD.get(this);
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    private static Field createLazyTick$findOptionsField() {
        try {
            Field field = ScrollOptionBehaviour.class.getDeclaredField("options");
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException e) {
            return null;
        }
    }
}
