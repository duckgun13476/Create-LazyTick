package net.pinkcats.createlazytick.Gui.Menu.ModifyMenu;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.pinkcats.NutUI.menu.Connect.MenuActionFields;
import net.pinkcats.NutUI.menu.NutKineticMenu;
import net.pinkcats.createlazytick.Register.LazyTickItem;
import net.pinkcats.createlazytick.bridge.Create.ISmartBlockEntityControl;
import net.pinkcats.createlazytick.helper.LazyTickScrollerOpenHelper;
import net.pinkcats.createlazytick.helper.util.LazyTickLogic;
import net.pinkcats.createlazytick.helper.util.SmartLazyTickStateHelper;
import net.pinkcats.createlazytick.manager.ForcedActiveManager;

import java.util.Map;

/**
 * Example concrete subclass for the WhatIsThis menu.
 * Extend this class to implement per-menu behaviors.
 */
public class LazyTickScrollerMenu extends NutKineticMenu.NutItemMenu {
    private int uiPercent = 100;
    private boolean uiForced = false;
    private final Level openingLevel;
    private final BlockEntity openingTarget;

    public LazyTickScrollerMenu(Inventory inventory, int containerId, BlockPos pos, ResourceLocation menuId) {
        super(inventory, containerId, pos, menuId);
        this.openingLevel = inventory.player != null ? inventory.player.level() : null;
        this.openingTarget = (this.openingLevel != null && this.openingLevel.isLoaded(pos))
                ? this.openingLevel.getBlockEntity(pos)
                : null;
        syncFromBlockEntity(inventory);
    }

    @Override
    public boolean stillValid(Player player) {
        BlockPos pos = getPos();
        if (player == null || player.isRemoved() || openingLevel == null || player.level() != openingLevel) {
            return false;
        }
        if (player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > 64.0D) {
            return false;
        }
        if (!player.getMainHandItem().is(LazyTickItem.CLOCK.get())) {
            return false;
        }
        if (openingTarget == null || openingTarget.isRemoved()) {
            return false;
        }
        if (!openingLevel.isLoaded(pos) || openingLevel.getBlockEntity(pos) != openingTarget) {
            return false;
        }
        ISmartBlockEntityControl control = openingTarget instanceof ISmartBlockEntityControl smart
                ? smart
                : SmartLazyTickStateHelper.control(openingTarget);
        return control != null
                && LazyTickScrollerOpenHelper.isLazyTickScrollerTarget(openingTarget.getBlockState().getBlock());
    }

    @Override
    protected void appendAutoSyncVariables(Map<String, Object> variables) {
        super.appendAutoSyncVariables(variables);
        variables.put("menuType", getMenuId().toString());
        variables.put("clt_ui_percent", uiPercent);
        variables.put("clt_ui_forced", uiForced);
    }

    @Override
    protected void handleCustomClientAction(ServerPlayer player, String action, Map<String, Object> variables) {
        if (!"clt_scroller_set".equals(action) || variables == null) {
            return;
        }

        MenuActionFields.ScrollerSettings settings = MenuActionFields.scrollerSettings(variables);
        if (settings != null) {
            applyToBlockEntity(player, settings.percent(), settings.forced());
        }
    }

    private void syncFromBlockEntity(Inventory inventory) {
        if (inventory.player == null || inventory.player.level() == null || !inventory.player.level().isLoaded(getPos())) {
            return;
        }

        BlockEntity be = inventory.player.level().getBlockEntity(getPos());
        ISmartBlockEntityControl control = be instanceof ISmartBlockEntityControl smart
                ? smart
                : SmartLazyTickStateHelper.control(be);
        if (control == null) {
            return;
        }

        int forcedValue = control.createLazyTick$getForcedValue();
        if (forcedValue != -1) {
            uiForced = true;
            uiPercent = clampPercent(forcedValue);
        } else {
            uiForced = false;
            uiPercent = clampPercent(control.createLazyTick$getDynamicValue());
        }
    }

    private void applyToBlockEntity(ServerPlayer player, int percent, boolean forced) {
        if (player == null || player.containerMenu != this || !stillValid(player)
                || !player.level().mayInteract(player, getPos())) {
            return;
        }

        BlockEntity be = openingTarget;
        ISmartBlockEntityControl control = be instanceof ISmartBlockEntityControl smart
                ? smart
                : SmartLazyTickStateHelper.control(be);
        if (control == null) {
            return;
        }
        if (!ForcedActiveManager.canPlayerActivate(be, player)) {
            syncFromBlockEntity(player.getInventory());
            return;
        }

        int clamped = clampPercent(percent);
        control.createLazyTick$setOwnerName(player.getName().getString());
        control.createLazyTick$setOwnerUUID(player.getUUID());
        LazyTickLogic.switchMode(control, forced, clamped);
        if (SmartLazyTickStateHelper.supports(be)) {
            LazyTickLogic.updateState(control, be);
            control.createLazyTick$sendBlockUpdated();
        } else {
            LazyTickLogic.updateState(control);
        }

        uiPercent = clamped;
        uiForced = forced;
    }

    private static int clampPercent(int value) {
        if (value < 0) return 0;
        return Math.min(value, 100);
    }
}
