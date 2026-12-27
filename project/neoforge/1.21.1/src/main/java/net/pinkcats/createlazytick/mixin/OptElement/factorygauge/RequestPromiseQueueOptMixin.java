package net.pinkcats.createlazytick.mixin.OptElement.factorygauge;

import com.simibubi.create.content.logistics.packagerLink.RequestPromise;
import com.simibubi.create.content.logistics.packagerLink.RequestPromiseQueue;
import net.minecraft.world.item.Item;
import net.pinkcats.createlazytick.bridge.Create.ICltPromiseQueue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;
import java.util.Map;

@Mixin(value = RequestPromiseQueue.class, remap = false)
public abstract class RequestPromiseQueueOptMixin implements ICltPromiseQueue {

    @Shadow(remap = false)
    private Map<Item, List<RequestPromise>> promisesByItem;

    @Override
    public boolean clt$isItemPromisesEmpty() {
        return this.promisesByItem == null || this.promisesByItem.isEmpty();
    }
}
