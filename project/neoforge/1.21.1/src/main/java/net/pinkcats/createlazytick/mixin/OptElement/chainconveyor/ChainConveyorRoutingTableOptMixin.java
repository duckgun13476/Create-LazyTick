package net.pinkcats.createlazytick.mixin.OptElement.chainconveyor;

import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorRoutingTable;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorRoutingTable.RoutingTableEntry;
import net.minecraft.core.BlockPos;
import net.pinkcats.createlazytick.config.AblationFlags;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.apache.commons.lang3.mutable.MutableInt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Replaces lambda/removeIf/BitSet allocations in ChainConveyorRoutingTable.tick() and
 * copyForNeighbour()/MutableInt allocations on refresh in advertiseTo() with indexed in-place loops.
 */
@Mixin(value = ChainConveyorRoutingTable.class, remap = false)
public abstract class ChainConveyorRoutingTableOptMixin {

    @Shadow(remap = false)
    public List<RoutingTableEntry> entriesByDistance;

    @Shadow(remap = false)
    public int lastUpdate;

    @Shadow(remap = false)
    public boolean changed;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, remap = false)
    private void clt$tickNoAlloc(CallbackInfo ci) {
        if (!AblationFlags.ENABLE_P3_FAST_PATHS || !ServerConfig.getEnableLazyTick()) {
            return;
        }
        List<RoutingTableEntry> list = this.entriesByDistance;
        int size = list.size();
        int writeIdx = 0;
        for (int i = 0; i < size; i++) {
            RoutingTableEntry entry = list.get(i);
            entry.timeout().decrement();
            if (entry.timeout().intValue() > 0) {
                if (writeIdx != i) {
                    list.set(writeIdx, entry);
                }
                writeIdx++;
            } else {
                this.changed = true;
            }
        }
        if (writeIdx < size) {
            list.subList(writeIdx, size).clear();
        }
        this.lastUpdate++;
        ci.cancel();
    }

    @Inject(method = "advertiseTo", at = @At("HEAD"), cancellable = true, remap = false)
    private void clt$advertiseToNoAlloc(BlockPos connection, ChainConveyorRoutingTable otherTable, CallbackInfo ci) {
        if (!AblationFlags.ENABLE_P3_FAST_PATHS || !ServerConfig.getEnableLazyTick()) {
            return;
        }
        BlockPos opposite = connection.multiply(-1);
        List<RoutingTableEntry> myList = this.entriesByDistance;
        List<RoutingTableEntry> otherList = otherTable.entriesByDistance;
        int mySize = myList.size();
        for (int m = 0; m < mySize; m++) {
            RoutingTableEntry entry = myList.get(m);
            if (!entry.endOfRoute() && connection.equals(entry.nextConnection())) {
                continue;
            }
            int newDist = entry.distance() + 1;
            String port = entry.port();
            int insertIdx = 0;
            boolean matched = false;
            int otherSize = otherList.size();
            for (int i = 0; i < otherSize; i++) {
                RoutingTableEntry existing = otherList.get(i);
                int existingDist = existing.distance();
                if (existingDist > newDist) {
                    break;
                }
                if (existing.port().equals(port)) {
                    if (existingDist == newDist && existing.nextConnection().equals(opposite)) {
                        existing.timeout().setValue(ChainConveyorRoutingTable.ENTRY_TIMEOUT);
                    }
                    matched = true;
                    break;
                }
                insertIdx = i + 1;
            }
            if (!matched) {
                otherList.add(insertIdx, new RoutingTableEntry(
                        port,
                        newDist,
                        opposite,
                        new MutableInt(ChainConveyorRoutingTable.ENTRY_TIMEOUT),
                        false));
                otherTable.changed = true;
            }
        }

        int otherSize = otherList.size();
        int writeIdx = 0;
        for (int i = 0; i < otherSize; i++) {
            RoutingTableEntry existing = otherList.get(i);
            if (existing.timeout().intValue() < ChainConveyorRoutingTable.ENTRY_TIMEOUT
                    && !existing.endOfRoute()
                    && opposite.equals(existing.nextConnection())) {
                continue;
            }
            if (writeIdx != i) {
                otherList.set(writeIdx, existing);
            }
            writeIdx++;
        }
        if (writeIdx < otherSize) {
            otherList.subList(writeIdx, otherSize).clear();
        }
        ci.cancel();
    }
}
