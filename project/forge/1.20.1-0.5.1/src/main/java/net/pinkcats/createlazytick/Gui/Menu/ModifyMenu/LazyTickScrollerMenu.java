package net.pinkcats.createlazytick.Gui.Menu.ModifyMenu;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.pinkcats.NutUI.menu.Connect.MenuActionFields;
import net.pinkcats.NutUI.menu.NutKineticMenu;
import net.pinkcats.createlazytick.Register.LazyTickItem;
import net.pinkcats.createlazytick.bridge.Create.ISmartBlockEntityControl;
import net.pinkcats.createlazytick.helper.LazyTickScrollerOpenHelper;
import net.pinkcats.createlazytick.helper.util.LazyTickLogic;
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
        openingLevel = inventory.player.level();
        openingTarget = openingLevel != null && openingLevel.hasChunkAt(pos)
                ? openingLevel.getBlockEntity(pos) : null;
        syncFromBlockEntity(inventory);
    }

    @Override
    public boolean stillValid(Player player) {
        BlockPos pos = getPos();
        return player != null && player.isAlive() && openingLevel != null && player.level() == openingLevel
                && player.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) <= 64
                && player.getMainHandItem().is(LazyTickItem.CLOCK.get())
                && openingTarget instanceof ISmartBlockEntityControl && !openingTarget.isRemoved()
                && openingLevel.hasChunkAt(pos) && openingLevel.getBlockEntity(pos) == openingTarget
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
        if (inventory.player == null || inventory.player.level() == null || !inventory.player.level().hasChunkAt(getPos())) {
            return;
        }

        BlockEntity be = inventory.player.level().getBlockEntity(getPos());
        if (!(be instanceof ISmartBlockEntityControl control)) {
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
        if (!(be instanceof ISmartBlockEntityControl control)) {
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
        LazyTickLogic.updateState(control);

        uiPercent = clamped;
        uiForced = forced;
    }

    private static int clampPercent(int value) {
        if (value < 0) return 0;
        return Math.min(value, 100);
    }
}
