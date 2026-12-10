package logisticspipes.pipes;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTank;
import net.minecraftforge.fluids.IFluidHandler;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.network.NetworkUtils;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.sync.FluidSlotSyncHandler;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.slot.FluidSlot;

import logisticspipes.api.IMUICompatiblePipe;
import logisticspipes.compat.ModularUIHelper;
import logisticspipes.interfaces.routing.IFluidSink;
import logisticspipes.migration.LegacyHelper;
import logisticspipes.pipes.basic.fluid.FluidRoutedPipe;
import logisticspipes.textures.Textures;
import logisticspipes.textures.Textures.TextureType;
import logisticspipes.transport.PipeFluidTransportLogistics;
import logisticspipes.utils.FluidIdentifier;
import logisticspipes.utils.PlayerCollectionList;
import logisticspipes.utils.tuples.Pair;

public class PipeFluidBasic extends FluidRoutedPipe implements IFluidSink, IMUICompatiblePipe {

    private final FluidTank phantomTank = new FluidTank(1);

    private final PlayerCollectionList guiOpenedBy = new PlayerCollectionList();

    public PipeFluidBasic(Item item) {
        super(item);
    }

    @Override
    public TextureType getCenterTexture() {
        return Textures.LOGISTICSPIPE_LIQUID_BASIC;
    }

    @Override
    public boolean canInsertFromSideToTanks() {
        return true;
    }

    @Override
    public void onWrenchClicked(EntityPlayer player) {
        // entityplayer.openGui(LogisticsPipes.instance, GuiIDs.GUI_Fluid_Basic_ID, getWorld(), getX(), getY(), getZ());
        openGui(player, this);
    }

    @Override
    public int sinkAmount(FluidStack stack) {
        if (!guiOpenedBy.isEmpty()) {
            return 0; // Don't sink when the gui is open
        }

        FluidIdentifier ident = FluidIdentifier.get(stack);

        if (phantomTank.getFluid() == null) {
            return 0;
        }
        if (!ident.equals(FluidIdentifier.get(phantomTank.getFluid()))) {
            return 0;
        }

        // using long for our internal calculations avoids an overflow when tanks report
        // a capacity of Integer.MAX_VALUE (notably gt5 super tank when set to void fluids)
        long onTheWay = (long) this.countOnRoute(ident);
        long freeSpace = -onTheWay;
        long internalCapacity = (long) ((PipeFluidTransportLogistics) transport).getSideCapacity();

        for (Pair<TileEntity, ForgeDirection> pair : getAdjacentTanks(true)) {
            if (!(pair.getValue1() instanceof IFluidHandler handler)) {
                continue;
            }

            ForgeDirection dir = pair.getValue2().getOpposite();

            // ensure we are actually able to fill this handler, and it's not some output tank or such
            int simulatedFill = handler.fill(dir, stack, false);
            if (simulatedFill <= 0) {
                continue;
            }

            FluidTank tank = ((PipeFluidTransportLogistics) transport).sideTanks[pair.getValue2().ordinal()];
            long internalFreeSpace = (long) ident.getFreeSpaceInsideTank(tank);
            long externalFreeSpace = (long) ident.getFreeSpaceInsideTank(handler, dir);

            // don't count this entity if we have enough in our internal buffer to fill it
            if (internalCapacity - internalFreeSpace > externalFreeSpace) {
                continue;
            }

            freeSpace += internalFreeSpace;
            freeSpace += externalFreeSpace;
        }

        int clampedFreeSpace = (int) Math.min(freeSpace, (long) Integer.MAX_VALUE);
        return Math.min(clampedFreeSpace, stack.amount);
    }

    @Override
    public void writeToNBT(NBTTagCompound compound) {
        super.writeToNBT(compound);

        compound.setTag("tank", phantomTank.writeToNBT(new NBTTagCompound()));
    }

    @Override
    public void readFromNBT(NBTTagCompound compound) {
        super.readFromNBT(compound);

        if (compound.hasKey("items")) {
            LegacyHelper.readItemIdentifierInventoryAndConvertToTank(phantomTank, compound, "");
        } else {
            phantomTank.readFromNBT(compound.getCompoundTag("tank"));
        }
    }

    @Override
    public boolean canInsertToTanks() {
        return true;
    }

    public void guiOpenedByPlayer(EntityPlayer player) {
        guiOpenedBy.add(player);
    }

    public void guiClosedByPlayer(EntityPlayer player) {
        guiOpenedBy.remove(player);
    }

    @Override
    public boolean canReceiveFluid() {
        return false;
    }

    @Override
    public String getId() {
        return "fluid_basic";
    }

    @Override
    public int getGuiWidth() {
        return 180;
    }

    @Override
    public int getGuiHeight() {
        return 130;
    }

    @Override
    public void addUIWidgets(ModularPanel panel, PosGuiData data, PanelSyncManager syncManager) {
        syncManager.addOpenListener(player -> { if (!NetworkUtils.isClient(player)) guiOpenedByPlayer(player); });
        syncManager.addCloseListener(player -> { if (!NetworkUtils.isClient(player)) guiClosedByPlayer(player); });

        panel.background(ModularUIHelper.BACKGROUND_TEXTURE).bindPlayerInventory()
                .child(
                        Flow.column().widthRel(1.0F).top(10).coverChildrenHeight()
                                .child(
                                        Flow.row().mainAxisAlignment(Alignment.MainAxis.CENTER)
                                                .crossAxisAlignment(Alignment.CrossAxis.CENTER).coverChildrenHeight()
                                                .child(
                                                        new FluidSlot()
                                                                .syncHandler(
                                                                        new FluidSlotSyncHandler(phantomTank)
                                                                                .phantom(true).controlsAmount(false))
                                                                .size(16, 16))
                                                .child(IKey.dynamic(() -> {
                                                    FluidStack fluid = phantomTank.getFluid();
                                                    return fluid == null ? IKey.lang("gui.fluidbasic.Empty").get()
                                                            : fluid.getLocalizedName();
                                                }).asWidget().marginLeft(6) // 保持间距
                                                        .color(0x404040))));
    }
}
