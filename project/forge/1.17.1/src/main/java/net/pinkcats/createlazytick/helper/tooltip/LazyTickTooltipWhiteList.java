package net.pinkcats.createlazytick.helper.tooltip;

import com.simibubi.create.content.contraptions.fluids.actors.ItemDrainTileEntity;
import com.simibubi.create.content.contraptions.fluids.pipes.FluidPipeTileEntity;
import com.simibubi.create.content.contraptions.fluids.PumpTileEntity;
import com.simibubi.create.content.contraptions.relays.belt.BeltTileEntity;
import com.simibubi.create.content.contraptions.components.crafter.MechanicalCrafterTileEntity;
import com.simibubi.create.content.logistics.block.mechanicalArm.ArmTileEntity;
import com.simibubi.create.content.contraptions.components.saw.SawTileEntity;
import com.simibubi.create.content.logistics.block.chute.ChuteTileEntity;
import com.simibubi.create.content.logistics.block.depot.DepotTileEntity;
import com.simibubi.create.content.logistics.block.funnel.FunnelTileEntity;
import net.pinkcats.createlazytick.config.ServerConfig;

import java.util.function.Supplier;

public enum LazyTickTooltipWhiteList {
    // Kinetic
    ARM(ArmTileEntity.class, ServerConfig::getArmDelayMax, Type.KINETIC),
    BELT(BeltTileEntity.class, ServerConfig::getBeltDelayMax, Type.KINETIC),
    CRAFTER(MechanicalCrafterTileEntity.class, ServerConfig::getCrafterRedstoneDelayMax, Type.KINETIC),
    PUMP(PumpTileEntity.class, ServerConfig::getFluidDelayMax, Type.KINETIC),
    SAW(SawTileEntity.class, ServerConfig::getSawDelayMax, Type.KINETIC),

    // Smart
    FUNNEL(FunnelTileEntity.class, ServerConfig::getFunnelDelayMax, Type.SMART),
    DEPOT(DepotTileEntity.class, ServerConfig::getDepotDelayMax, Type.SMART),
    PIPE(FluidPipeTileEntity.class, ServerConfig::getFluidDelayMax, Type.SMART),

    // Special(have override)
    DRAIN(ItemDrainTileEntity.class, ServerConfig::getItemDrainDelayMax, Type.SPECIAL),
    CHUTE(ChuteTileEntity.class, ServerConfig::getChuteDelayMax, Type.SMART);

    private final Class<?> targetClass;
    private final Supplier<Integer> maxTickSupplier;
    private final Type type; // 新增字段

    public enum Type {
        KINETIC, // 继承自 KineticTileEntity
        SMART,    // 仅继承自 SmartTileEntity
        SPECIAL   // 必须单独处理的方块实体类
    }

    LazyTickTooltipWhiteList(Class<?> targetClass, Supplier<Integer> maxTickSupplier, Type type) {
        this.targetClass = targetClass;
        this.maxTickSupplier = maxTickSupplier;
        this.type = type;
    }

    public static LazyTickTooltipWhiteList getByEntity(Object be) {
        for (LazyTickTooltipWhiteList entry : values()) {
            if (entry.targetClass.isInstance(be)) {
                return entry;
            }
        }
        return null;
    }

    public int getMaxTick() {
        return maxTickSupplier.get();
    }


    public Type getType() {
        return type;
    }

    public boolean isKinetic() {
        return this.type == Type.KINETIC;
    }

    public boolean isSmart() {
        return this.type == Type.SMART;
    }

    public boolean isSpecial() {
        return this.type == Type.SPECIAL;
    }
}