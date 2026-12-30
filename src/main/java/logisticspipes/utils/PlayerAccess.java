package logisticspipes.utils;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.Action;

import cpw.mods.fml.common.eventhandler.Event;
import logisticspipes.blocks.LogisticsSecurityTileEntity;
import logisticspipes.items.RemoteOrderer;
import logisticspipes.pipes.PipeBlockRequestTable;
import logisticspipes.pipes.PipeItemsRequestLogisticsMk2;
import logisticspipes.pipes.basic.CoreRoutedPipe;
import logisticspipes.pipes.basic.LogisticsTileGenericPipe;
import logisticspipes.proxy.SimpleServiceLocator;
import logisticspipes.security.SecuritySettings;

/**
 * Server side checks for blocks that a player uses through a packet instead of a click.
 */
public final class PlayerAccess {

    private static final double MAX_DISTANCE_SQ = 64;

    private PlayerAccess() {}

    private static boolean isInReach(EntityPlayer player, TileEntity tile) {
        return player.worldObj == tile.getWorldObj()
                && player.getDistanceSq(tile.xCoord + 0.5, tile.yCoord + 0.5, tile.zCoord + 0.5) <= MAX_DISTANCE_SQ;
    }

    /**
     * Checks the spawn protection and posts the same interact event as a right click on the block.
     */
    public static boolean canActivate(EntityPlayer player, TileEntity tile) {
        return isInReach(player, tile)
                && !MinecraftServer.getServer()
                        .isBlockProtected(player.worldObj, tile.xCoord, tile.yCoord, tile.zCoord, player)
                && ForgeEventFactory.onPlayerInteract(
                        player,
                        Action.RIGHT_CLICK_BLOCK,
                        tile.xCoord,
                        tile.yCoord,
                        tile.zCoord,
                        0,
                        player.worldObj).useBlock != Event.Result.DENY;
    }

    private static SecuritySettings getSecuritySettings(EntityPlayer player, CoreRoutedPipe pipe) {
        LogisticsSecurityTileEntity station = SimpleServiceLocator.securityStationManager
                .getStation(pipe.getOriginalUpgradeManager().getSecurityID());
        return station == null ? null : station.getSecuritySettingsForPlayer(player, false);
    }

    /**
     * @return true if a click by the player would open the window of the pipe
     */
    public static boolean canOpenGui(EntityPlayer player, LogisticsTileGenericPipe tile) {
        if (tile == null || !(tile.pipe instanceof CoreRoutedPipe pipe)) {
            return false;
        }
        SecuritySettings settings = getSecuritySettings(player, pipe);
        return (settings == null || settings.openGui) && canActivate(player, tile);
    }

    /**
     * @return true if the player is next to the pipe and allowed to use it, or carries a remote orderer linked to it
     */
    public static boolean canOrder(EntityPlayer player, LogisticsTileGenericPipe tile) {
        if (tile == null || !(tile.pipe instanceof CoreRoutedPipe pipe)) {
            return false;
        }
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack != null && stack.getItem() instanceof RemoteOrderer && RemoteOrderer.getPipe(stack) == pipe) {
                return true;
            }
        }
        SecuritySettings settings = getSecuritySettings(player, pipe);
        // Request tables and Mk2 request pipes open with the GUI permission
        boolean needsGuiPermission = pipe instanceof PipeBlockRequestTable
                || pipe instanceof PipeItemsRequestLogisticsMk2;
        return (settings == null || (needsGuiPermission ? settings.openGui : settings.openRequest))
                && canActivate(player, tile);
    }
}
