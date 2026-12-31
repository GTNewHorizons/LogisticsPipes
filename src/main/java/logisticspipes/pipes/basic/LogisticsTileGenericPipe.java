package logisticspipes.pipes.basic;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.crash.CrashReportCategory;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.Packet;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidHandler;

import org.apache.logging.log4j.Level;

import com.cleanroommc.modularui.api.IGuiHolder;
import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.network.NetworkUtils;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.gtnewhorizon.gtnhlib.blockpos.BlockPos;
import com.gtnewhorizon.gtnhlib.blockpos.IBlockPos;

import buildcraft.api.core.EnumColor;
import buildcraft.api.transport.IPipe;
import buildcraft.api.transport.IPipeConnection;
import buildcraft.api.transport.IPipeTile;
import buildcraft.api.transport.pluggable.PipePluggable;
import buildcraft.transport.TileGenericPipe;
import cofh.api.transport.IItemDuct;
import cpw.mods.fml.common.Optional;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import li.cil.oc.api.machine.Arguments;
import li.cil.oc.api.machine.Context;
import li.cil.oc.api.network.Environment;
import li.cil.oc.api.network.ManagedPeripheral;
import li.cil.oc.api.network.Message;
import li.cil.oc.api.network.Node;
import li.cil.oc.api.network.SidedEnvironment;
import logisticspipes.LPConstants;
import logisticspipes.LogisticsPipes;
import logisticspipes.Tags;
import logisticspipes.api.ILPPipe;
import logisticspipes.api.ILPPipeTile;
import logisticspipes.api.IMUICompatiblePipe;
import logisticspipes.blocks.LogisticsSolidTileEntity;
import logisticspipes.interfaces.IClientState;
import logisticspipes.interfaces.routing.IFilter;
import logisticspipes.logic.LogicController;
import logisticspipes.logic.interfaces.ILogicControllerTile;
import logisticspipes.network.LPDataInputStream;
import logisticspipes.network.LPDataOutputStream;
import logisticspipes.network.PacketHandler;
import logisticspipes.network.abstractpackets.ModernPacket;
import logisticspipes.network.packets.pipe.PipeTileStatePacket;
import logisticspipes.pipes.PipeItemsFirewall;
import logisticspipes.proxy.MainProxy;
import logisticspipes.proxy.SimpleServiceLocator;
import logisticspipes.proxy.buildcraft.subproxies.IBCPluggableState;
import logisticspipes.proxy.buildcraft.subproxies.IBCTilePart;
import logisticspipes.proxy.buildcraft.subproxies.IConnectionOverrideResult;
import logisticspipes.proxy.computers.wrapper.CCObjectWrapper;
import logisticspipes.proxy.opencomputers.IOCTile;
import logisticspipes.proxy.opencomputers.asm.BaseWrapperClass;
import logisticspipes.proxy.td.subproxies.ITDPart;
import logisticspipes.renderer.IIconProvider;
import logisticspipes.renderer.LogisticsTileRenderController;
import logisticspipes.renderer.state.PipeRenderState;
import logisticspipes.routing.pathfinder.IPipeInformationProvider;
import logisticspipes.transport.LPTravelingItem;
import logisticspipes.utils.AdjacentTile;
import logisticspipes.utils.OrientationsUtil;
import logisticspipes.utils.StackTraceUtil;
import logisticspipes.utils.StackTraceUtil.Info;
import logisticspipes.utils.TileBuffer;
import logisticspipes.utils.WorldUtil;
import logisticspipes.utils.item.ItemIdentifier;
import logisticspipes.utils.tuples.LPPosition;
import lombok.Getter;

@Optional.InterfaceList({ @Optional.Interface(modid = "CoFHCore", iface = "cofh.api.transport.IItemDuct"),
        @Optional.Interface(modid = LPConstants.openComputersModID, iface = "li.cil.oc.api.network.ManagedPeripheral"),
        @Optional.Interface(modid = LPConstants.openComputersModID, iface = "li.cil.oc.api.network.Environment"),
        @Optional.Interface(modid = LPConstants.openComputersModID, iface = "li.cil.oc.api.network.SidedEnvironment"),
        @Optional.Interface(modid = "BuildCraft|Transport", iface = "buildcraft.api.transport.IPipeTile"),
        @Optional.Interface(modid = "BuildCraft|Transport", iface = "buildcraft.api.transport.IPipeConnection"), })
public class LogisticsTileGenericPipe extends TileEntity
        implements IOCTile, ILPPipeTile, IPipeInformationProvider, IItemDuct, ManagedPeripheral, Environment,
        SidedEnvironment, IFluidHandler, IPipeTile, ILogicControllerTile, IPipeConnection, IGuiHolder<PosGuiData> {

    public Object OPENPERIPHERAL_IGNORE; // Tell OpenPeripheral to ignore this class

    public boolean[] turtleConnect = new boolean[7];

    private LogisticsTileRenderController renderController;

    public HashMap<Object, ForgeDirection> connections;

    public Object currentPC;

    public Object node;

    private boolean addedToNetwork = false;

    private boolean sendInitPacket = true;

    public LogicController logicController = new LogicController();

    public final PipeRenderState renderState;
    public final CoreState coreState = new CoreState();
    public final IBCTilePart tilePart;
    public final IBCPluggableState bcPlugableState;
    public final ITDPart tdPart;

    @Getter
    private IBlockPos pos;

    public LogisticsTileGenericPipe() {
        if (SimpleServiceLocator.ccProxy.isCC()) {
            connections = new HashMap<>();
        }
        SimpleServiceLocator.openComputersProxy.initLogisticsTileGenericPipe(this);
        tilePart = SimpleServiceLocator.buildCraftProxy.getBCTilePart(this);
        tdPart = SimpleServiceLocator.thermalDynamicsProxy.getTDPart(this);
        renderState = new PipeRenderState(tilePart);
        bcPlugableState = tilePart.getBCPlugableState();
    }

    @Override
    public void invalidate() {
        if (pipe == null) {
            tileEntityInvalid = true;
            initialized = false;
            tileBuffer = null;
            if (pipe != null) {
                pipe.invalidate();
            }
            super.invalidate();
        } else if (!pipe.preventRemove()) {
            tileEntityInvalid = true;
            initialized = false;
            tileBuffer = null;
            if (pipe != null) {
                pipe.invalidate();
            }
            super.invalidate();
            SimpleServiceLocator.openComputersProxy.handleInvalidate(this);
            tilePart.invalidate_LP();
            tdPart.invalidate();
        }
    }

    @Override
    public void validate() {
        super.validate();
        pos = new BlockPos(xCoord, yCoord, zCoord);

        initialized = false;
        chunk = null;
        tileBuffer = null;
        bindPipe();
        if (pipe != null) {
            pipe.validate();
        }
        tilePart.validate_LP();
    }

    @Override
    public void onChunkUnload() {
        if (pipe != null) {
            pipe.onChunkUnload();
        }
        SimpleServiceLocator.openComputersProxy.handleChunkUnload(this);
        tdPart.onChunkUnload();
    }

    @Override
    public void updateEntity() {
        if (chunk != null && !chunk.isChunkLoaded) {
            return;
        }
        Info debug = StackTraceUtil.DUMMY_INFO;
        if (LPConstants.DEBUG) {
            Info superDebug = StackTraceUtil.addSuperTraceInformation("Time: " + getWorld().getWorldTime());
            debug = StackTraceUtil.addTraceInformation("(" + getX() + ", " + getY() + ", " + getZ() + ")", superDebug);
        }
        if (sendInitPacket && MainProxy.isServer(getWorldObj())) {
            sendInitPacket = false;
            getRenderController().sendInit();
        }
        if (!worldObj.isRemote) {
            if (deletePipe) {
                worldObj.setBlockToAir(xCoord, yCoord, zCoord);
            }

            if (pipe == null) {
                debug.end();
                return;
            }

            if (!initialized) {
                initialize(pipe);
            }
        }

        if (!LogisticsBlockGenericPipe.isValid(pipe)) {
            debug.end();
            return;
        }

        pipe.updateEntity();

        if (worldObj.isRemote) {
            debug.end();
            return;
        }

        if (blockNeighborChange) {
            computeConnections();
            pipe.onNeighborBlockChange(0);
            blockNeighborChange = false;
            refreshRenderState = true;
        }

        // Sideblocks need to be checked before this
        tilePart.updateEntity_LP();
        // Network needs to be after this

        if (refreshRenderState) {
            // Pipe connections;
            for (ForgeDirection o : ForgeDirection.VALID_DIRECTIONS) {
                renderState.pipeConnectionMatrix.setConnected(o, pipeConnectionsBuffer[o.ordinal()]);
                renderState.pipeConnectionMatrix.setBCConnected(o, pipeBCConnectionsBuffer[o.ordinal()]);
                renderState.pipeConnectionMatrix.setTDConnected(o, pipeTDConnectionsBuffer[o.ordinal()]);
            }
            // Pipe Textures
            for (int i = 0; i < 7; i++) {
                ForgeDirection o = ForgeDirection.getOrientation(i);
                renderState.textureMatrix.setIconIndex(o, pipe.getIconIndex(o));
            }
            // New Pipe Texture States
            renderState.textureMatrix.refreshStates(pipe);

            if (renderState.isDirty()) {
                renderState.clean();
                sendUpdateToClient();
            }

            refreshRenderState = false;
        }

        if (bcPlugableState.isDirty()) {
            sendUpdateToClient();
        }

        if (sendClientUpdate) {
            sendClientUpdate = false;

            MainProxy.sendPacketToAllWatchingChunk(
                    xCoord,
                    zCoord,
                    MainProxy.getDimensionForWorld(worldObj),
                    getLPDescriptionPacket());
        }
        getRenderController().onUpdate();
        if (!addedToNetwork) {
            addedToNetwork = true;
            SimpleServiceLocator.openComputersProxy.addToNetwork(this);
        }
        debug.end();
    }

    @Override
    public Packet getDescriptionPacket() {
        sendInitPacket = true;
        try {
            return PacketHandler.toFMLPacket(getLPDescriptionPacket());
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    @Override
    public void func_145828_a(CrashReportCategory par1CrashReportCategory) {
        try {
            super.func_145828_a(par1CrashReportCategory);
        } catch (Exception e) {
            if (LPConstants.DEBUG) {
                e.printStackTrace();
            }
        }
        par1CrashReportCategory.addCrashSection("LP-Version", Tags.VERSION);
        if (pipe != null) {
            par1CrashReportCategory.addCrashSection("Pipe", pipe.getClass().getCanonicalName());
            if (pipe.transport != null) {
                par1CrashReportCategory.addCrashSection("Transport", pipe.transport.getClass().getCanonicalName());
            } else {
                par1CrashReportCategory.addCrashSection("Transport", "null");
            }

            if (pipe instanceof CoreRoutedPipe) {
                try {
                    ((CoreRoutedPipe) pipe).addCrashReport(par1CrashReportCategory);
                } catch (Exception e) {
                    par1CrashReportCategory.addCrashSectionThrowable("Internal LogisticsPipes Error", e);
                }
            }
        }
    }

    @Override
    public void scheduleNeighborChange() {
        tilePart.scheduleNeighborChange();
        tdPart.scheduleNeighborChange();
        blockNeighborChange = true;
        boolean[] connected = new boolean[6];
        WorldUtil world = new WorldUtil(getWorld(), xCoord, yCoord, zCoord);
        List<AdjacentTile> adjacent = world.getAdjacentTileEntities(false);
        for (AdjacentTile aTile : adjacent) {
            if (SimpleServiceLocator.ccProxy.isTurtle(aTile.tile)) {
                connected[aTile.orientation.ordinal()] = true;
            }
        }
        for (int i = 0; i < 6; i++) {
            if (!connected[i]) {
                turtleConnect[i] = false;
            }
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound nbt) {
        super.writeToNBT(nbt);

        /*
         * for (int i = 0; i < ForgeDirection.VALID_DIRECTIONS.length; i++) { final String key = "redstoneInputSide[" +
         * i + "]"; nbt.setByte(key, (byte) redstoneInputSide[i]); }
         */

        if (pipe != null) {
            nbt.setInteger("pipeId", Item.itemRegistry.getIDForObject(pipe.item));
            pipe.writeToNBT(nbt);
        } else {
            nbt.setInteger("pipeId", coreState.pipeId);
        }

        tilePart.writeToNBT_LP(nbt);
        for (int i = 0; i < turtleConnect.length; i++) {
            nbt.setBoolean("turtleConnect_" + i, turtleConnect[i]);
        }
        SimpleServiceLocator.openComputersProxy.handleWriteToNBT(this, nbt);

        NBTTagCompound logicNBT = new NBTTagCompound();
        logicController.writeToNBT(logicNBT);
        nbt.setTag("logicController", logicNBT);
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        if (pipe != null) {
            StackTraceElement[] trace = Thread.currentThread().getStackTrace();
            if (trace.length > 2 && trace[2].getMethodName().equals("handle")
                    && trace[2].getClassName().equals("com.xcompwiz.lookingglass.network.packet.PacketTileEntityNBT")) {
                System.out.println("Prevented false data injection by LookingGlass");
                return;
            }
        }
        super.readFromNBT(nbt);

        if (nbt.hasKey("redstoneInputSide[0]")) {
            tilePart.readOldRedStone(nbt);
        }

        coreState.pipeId = nbt.getInteger("pipeId");
        pipe = LogisticsBlockGenericPipe.createPipe(Item.getItemById(coreState.pipeId));
        bindPipe();

        if (pipe != null) {
            pipe.readFromNBT(nbt);
        } else {
            LogisticsPipes.log.log(Level.WARN, "Pipe failed to load from NBT at {},{},{}", xCoord, yCoord, zCoord);
            deletePipe = true;
        }

        tilePart.readFromNBT_LP(nbt);
        for (int i = 0; i < turtleConnect.length; i++) {
            turtleConnect[i] = nbt.getBoolean("turtleConnect_" + i);
        }
        SimpleServiceLocator.openComputersProxy.handleReadFromNBT(this, nbt);

        logicController.readFromNBT(nbt.getCompoundTag("logicController"));
    }

    public boolean canPipeConnect(TileEntity with, ForgeDirection side) {
        if (MainProxy.isClient(worldObj)) {
            // XXX why is this ever called client side, its not *used* for anything.
            return false;
        }
        if (with == null) {
            return false;
        }

        if (tilePart.hasBlockingPluggable(side)) {
            return false;
        }

        if (!LogisticsBlockGenericPipe.isValid(pipe)) {
            return false;
        }

        if (SimpleServiceLocator.ccProxy.isTurtle(with)
                && !turtleConnect[OrientationsUtil.getOrientationOfTilewithTile(this, with).ordinal()]) {
            return false;
        }

        IConnectionOverrideResult result = SimpleServiceLocator.buildCraftProxy
                .checkConnectionOverride(with, side, this);
        if (result.forceDisconnect()) {
            return false;
        }
        if (result.forceConnect()) {
            return true;
        }

        if (!SimpleServiceLocator.buildCraftProxy.checkForPipeConnection(with, side, this)) {
            return false;
        }
        if (SimpleServiceLocator.thermalDynamicsProxy.isBlockedSide(with, side.getOpposite())) {
            return false;
        }
        if (with instanceof LogisticsTileGenericPipe) {
            if (((LogisticsTileGenericPipe) with).tilePart.hasBlockingPluggable(side.getOpposite())) {
                return false;
            }
            CoreUnroutedPipe otherPipe = ((LogisticsTileGenericPipe) with).pipe;

            if (!(LogisticsBlockGenericPipe.isValid(otherPipe))) {
                return false;
            }

            if (!(otherPipe.canPipeConnect(this, side.getOpposite()))) {
                return false;
            }
        }
        return pipe.canPipeConnect(with, side);
    }

    public void queueEvent(String event, Object[] arguments) {
        SimpleServiceLocator.ccProxy.queueEvent(event, arguments, this);
        SimpleServiceLocator.openComputersProxy.pushSignal(event, arguments, this);
    }

    public void handleMesssage(Object computerId, Object message, Object sourceId) {
        if (computerId instanceof Long) { // OC -> CC
            SimpleServiceLocator.ccProxy.handleMesssage(((Long) computerId).intValue(), message, this, sourceId);
        } else {
            if (computerId instanceof Double) { // (CC | OC) -> CC
                SimpleServiceLocator.ccProxy.handleMesssage(((Double) computerId).intValue(), message, this, sourceId);
            } else { // (CC | OC) -> OC
                SimpleServiceLocator.openComputersProxy.handleMesssage(sourceId, (String) computerId, message, this);
            }
        }
    }

    public void setTurtleConnect(boolean flag) {
        SimpleServiceLocator.ccProxy.setTurtleConnect(flag, this);
    }

    public boolean getTurtleConnect() {
        return SimpleServiceLocator.ccProxy.getTurtleConnect(this);
    }

    public int getLastCCID() {
        return SimpleServiceLocator.ccProxy.getLastCCID(this);
    }

    @Override
    public ItemStack insertItem(ForgeDirection dir, ItemStack stack) {
        int used = injectItem(stack, true, dir);
        if (used == stack.stackSize) {
            return null;
        } else {
            stack = stack.copy();
            stack.stackSize -= used;
            return stack;
        }
    }

    public void addLaser(ForgeDirection dir, float length, int color, boolean reverse, boolean renderBall) {
        getRenderController().addLaser(dir, length, color, reverse, renderBall);
    }

    public void removeLaser(ForgeDirection dir, int color, boolean isBall) {
        getRenderController().removeLaser(dir, color, isBall);
    }

    public LogisticsTileRenderController getRenderController() {
        if (renderController == null) {
            renderController = new LogisticsTileRenderController(this);
        }
        return renderController;
    }

    /* IPipeInformationProvider */

    @Override
    public boolean isCorrect() {
        return true;
    }

    @Override
    public int getX() {
        return xCoord;
    }

    @Override
    public int getY() {
        return yCoord;
    }

    @Override
    public int getZ() {
        return zCoord;
    }

    @Override
    public boolean isRouterInitialized() {
        return isInitialized() && (!isRoutingPipe() || !getRoutingPipe().stillNeedReplace());
    }

    @Override
    public boolean isReadyForItems() {
        return isRouterInitialized() && (!isRoutingPipe() || !getRoutingPipe().initialInit());
    }

    @Override
    public boolean isRoutingPipe() {
        return pipe instanceof CoreRoutedPipe;
    }

    @Override
    public CoreRoutedPipe getRoutingPipe() {
        if (pipe instanceof CoreRoutedPipe) {
            return (CoreRoutedPipe) pipe;
        }
        throw new RuntimeException("This is no routing pipe");
    }

    @Override
    public boolean isFirewallPipe() {
        return pipe instanceof PipeItemsFirewall;
    }

    @Override
    public IFilter getFirewallFilter() {
        if (pipe instanceof PipeItemsFirewall) {
            return ((PipeItemsFirewall) pipe).getFilter();
        }
        throw new RuntimeException("This is no firewall pipe");
    }

    @Override
    public TileEntity getTile() {
        return this;
    }

    @Override
    public boolean divideNetwork() {
        return false;
    }

    @Override
    public boolean powerOnly() {
        return false;
    }

    @Override
    public boolean isOnewayPipe() {
        return false;
    }

    @Override
    public boolean isOutputOpen(ForgeDirection direction) {
        return true;
    }

    @Override
    public boolean isItemPipe() {
        return true;
    }

    @Override
    public boolean isFluidPipe() {
        return false;
    }

    @Override
    public boolean isPowerPipe() {
        return false;
    }

    @Override
    public boolean canConnect(TileEntity to, ForgeDirection direction, boolean flag) {
        if (pipe == null) {
            return false;
        }
        return pipe.canPipeConnect(to, direction, flag);
    }

    @Override
    public double getDistance() {
        return 1;
    }

    /**
     * Used to determine where BC items can go.
     */
    @Optional.Method(modid = "BuildCraft|Transport")
    public boolean isBCPipeConnected(TileGenericPipe container, ForgeDirection o) {
        return container.isPipeConnected(o);
    }

    @Override
    public int injectItem(ItemStack payload, boolean doAdd, ForgeDirection from) {
        if (LogisticsBlockGenericPipe.isValid(pipe) && pipe.transport != null && isPipeConnected(from)) {
            if (doAdd && MainProxy.isServer(getWorldObj())) {
                ItemStack leftStack = payload.copy();
                int lastIterLeft;
                do {
                    lastIterLeft = leftStack.stackSize;
                    LPTravelingItem.LPTravelingItemServer travelingItem = SimpleServiceLocator.routedItemHelper
                            .createNewTravelItem(leftStack);
                    leftStack.stackSize = pipe.transport.injectItem(travelingItem, from.getOpposite());
                } while (leftStack.stackSize != lastIterLeft && leftStack.stackSize != 0);
                return payload.stackSize - leftStack.stackSize;
            }
        }
        return 0;
    }

    @Override
    @Optional.Method(modid = "BuildCraft|Transport")
    public int injectItem(ItemStack payload, boolean doAdd, ForgeDirection from, EnumColor color) {
        return injectItem(payload, doAdd, from);
    }

    public boolean isOpaque() {
        return pipe.isOpaque();
    }

    @Override
    @Optional.Method(modid = LPConstants.openComputersModID)
    public Node node() {
        return (Node) node;
    }

    @Override
    @Optional.Method(modid = LPConstants.openComputersModID)
    public void onConnect(Node node1) {}

    @Override
    @Optional.Method(modid = LPConstants.openComputersModID)
    public void onDisconnect(Node node1) {}

    @Override
    @Optional.Method(modid = LPConstants.openComputersModID)
    public void onMessage(Message message) {}

    @Override
    @Optional.Method(modid = LPConstants.openComputersModID)
    public Object[] invoke(String s, Context context, Arguments arguments) {
        BaseWrapperClass object = (BaseWrapperClass) CCObjectWrapper.getWrappedObject(pipe, BaseWrapperClass.WRAPPER);
        object.isDirectCall = true;
        return CCObjectWrapper.createArray(object);
    }

    @Override
    @Optional.Method(modid = LPConstants.openComputersModID)
    public String[] methods() {
        return new String[] { "getPipe" };
    }

    @Override
    @SideOnly(Side.CLIENT)
    @Optional.Method(modid = LPConstants.openComputersModID)
    public boolean canConnect(ForgeDirection dir) {
        return !(this.getTile(dir) instanceof LogisticsTileGenericPipe)
                && !(this.getTile(dir) instanceof LogisticsSolidTileEntity);
    }

    @Override
    @Optional.Method(modid = LPConstants.openComputersModID)
    public Node sidedNode(ForgeDirection dir) {
        if (this.getTile(dir) instanceof LogisticsTileGenericPipe
                || this.getTile(dir) instanceof LogisticsSolidTileEntity) {
            return null;
        } else {
            return node();
        }
    }

    @Override
    public Object getOCNode() {
        return node();
    }

    @Getter
    private boolean initialized = false;
    /** The chunk that holds this pipe, null until the pipe is initialized. */
    private Chunk chunk;

    public boolean[] pipeConnectionsBuffer = new boolean[6];
    public boolean[] pipeBCConnectionsBuffer = new boolean[6];
    public boolean[] pipeTDConnectionsBuffer = new boolean[6];

    public CoreUnroutedPipe pipe;
    // public int redstoneInput = 0;
    // public int[] redstoneInputSide = new int[ForgeDirection.VALID_DIRECTIONS.length];

    private boolean deletePipe = false;
    private TileBuffer[] tileBuffer;
    private boolean sendClientUpdate = false;
    private boolean blockNeighborChange = false;
    private boolean refreshRenderState = false;
    private boolean pipeBound = false;

    public static class CoreState implements IClientState {

        public int pipeId = -1;

        @Override
        public void writeData(LPDataOutputStream data) throws IOException {
            data.writeInt(pipeId);
        }

        @Override
        public void readData(LPDataInputStream data) throws IOException {
            pipeId = data.readInt();
        }
    }

    public void initialize(CoreUnroutedPipe pipe) {
        blockType = getBlockType();
        chunk = worldObj.getChunkFromBlockCoords(xCoord, zCoord);

        if (pipe == null) {
            LogisticsPipes.log
                    .log(Level.WARN, "Pipe failed to initialize at {},{},{}, deleting", xCoord, yCoord, zCoord);
            worldObj.setBlockToAir(xCoord, yCoord, zCoord);
            return;
        }

        this.pipe = pipe;

        for (ForgeDirection o : ForgeDirection.VALID_DIRECTIONS) {
            TileEntity tile = getTile(o);

            if (tile instanceof LogisticsTileGenericPipe) {
                ((LogisticsTileGenericPipe) tile).scheduleNeighborChange();
            }

            SimpleServiceLocator.buildCraftProxy.notifyOfChange(this, tile, o);
        }

        bindPipe();

        computeConnections();
        scheduleRenderUpdate();

        if (pipe.needsInit()) {
            pipe.initialize();
        }

        initialized = true;
    }

    private void bindPipe() {
        if (!pipeBound && pipe != null) {
            pipe.setTile(this);
            coreState.pipeId = Item.getIdFromItem(pipe.item);
            pipeBound = true;
        }
    }

    /* SMP */

    public ModernPacket getLPDescriptionPacket() {
        bindPipe();

        PipeTileStatePacket packet = PacketHandler.getPacket(PipeTileStatePacket.class);

        packet.setTilePos(this);

        packet.setCoreState(coreState);
        packet.setRenderState(renderState);
        packet.setBcPluggableState(bcPlugableState);
        packet.setPipe(pipe);

        return packet;
    }

    public void afterStateUpdated() {
        if (pipe == null && coreState.pipeId != 0) {
            initialize(LogisticsBlockGenericPipe.createPipe((Item) Item.itemRegistry.getObjectById(coreState.pipeId)));
        }

        if (pipe == null) {
            return;
        }

        worldObj.markBlockRangeForRenderUpdate(xCoord, yCoord, zCoord, xCoord, yCoord, zCoord);

        if (renderState.needsRenderUpdate()) {
            worldObj.markBlockRangeForRenderUpdate(xCoord, yCoord, zCoord, xCoord, yCoord, zCoord);
            renderState.clean();
        }
        tilePart.afterStateUpdated();
    }

    public void sendUpdateToClient() {
        sendClientUpdate = true;
    }

    public TileBuffer[] getTileCache() {
        if (tileBuffer == null && pipe != null) {
            tileBuffer = TileBuffer
                    .makeBuffer(worldObj, xCoord, yCoord, zCoord, pipe.transport.delveIntoUnloadedChunks());
        }
        return tileBuffer;
    }

    public void blockCreated(ForgeDirection from, Block block, TileEntity tile) {
        TileBuffer[] cache = getTileCache();
        if (cache != null) {
            cache[from.getOpposite().ordinal()].set(block, tile);
        }
    }

    @Override
    public TileEntity getTile(ForgeDirection to) {
        return getTile(to, false);
    }

    public TileEntity getTile(ForgeDirection to, boolean force) {
        TileBuffer[] cache = getTileCache();
        if (cache != null) {
            if (force) {
                cache[to.ordinal()].refresh();
            }
            return cache[to.ordinal()].getTile();
        } else {
            return null;
        }
    }

    public Block getBlock(ForgeDirection to) {
        TileBuffer[] cache = getTileCache();
        if (cache != null) {
            return cache[to.ordinal()].getBlock();
        } else {
            return null;
        }
    }

    private void computeConnections() {
        TileBuffer[] cache = getTileCache();
        if (cache == null) {
            return;
        }

        boolean[] pipeTDConnectionsBufferOld = pipeTDConnectionsBuffer.clone();

        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            TileBuffer t = cache[side.ordinal()];
            t.refresh();

            pipeConnectionsBuffer[side.ordinal()] = canPipeConnect(t.getTile(), side);
            if (pipeConnectionsBuffer[side.ordinal()]) {
                pipeBCConnectionsBuffer[side.ordinal()] = SimpleServiceLocator.buildCraftProxy
                        .isTileGenericPipe(t.getTile());
                pipeTDConnectionsBuffer[side.ordinal()] = SimpleServiceLocator.thermalDynamicsProxy
                        .isItemDuct(t.getTile());
            } else {
                pipeBCConnectionsBuffer[side.ordinal()] = false;
                pipeTDConnectionsBuffer[side.ordinal()] = false;
            }
        }
        if (!Arrays.equals(pipeTDConnectionsBufferOld, pipeTDConnectionsBuffer)) {
            tdPart.connectionsChanged();
        }
    }

    @Override
    @Optional.Method(modid = "BuildCraft|Transport")
    public boolean isPipeConnected(ForgeDirection with) {
        if (worldObj.isRemote) {
            return renderState.pipeConnectionMatrix.isConnected(with);
        }
        return pipeConnectionsBuffer[with.ordinal()];
    }

    /**
     * @return whether something is connected on this side, but currently not available
     */
    public boolean isConnectionUnavailable(ForgeDirection dir) {
        return !worldObj.blockExists(xCoord + dir.offsetX, yCoord, zCoord + dir.offsetZ)
                && pipeConnectionsBuffer[dir.ordinal()];
    }

    /**
     * ITankContainer implementation *
     */
    @Override
    public int fill(ForgeDirection from, FluidStack resource, boolean doFill) {
        if (LogisticsBlockGenericPipe.isValid(pipe) && pipe.transport instanceof IFluidHandler
                && !tilePart.hasBlockingPluggable(from)) {
            return ((IFluidHandler) pipe.transport).fill(from, resource, doFill);
        } else {
            return 0;
        }
    }

    @Override
    public FluidStack drain(ForgeDirection from, int maxDrain, boolean doDrain) {
        if (LogisticsBlockGenericPipe.isValid(pipe) && pipe.transport instanceof IFluidHandler
                && !tilePart.hasBlockingPluggable(from)) {
            return ((IFluidHandler) pipe.transport).drain(from, maxDrain, doDrain);
        } else {
            return null;
        }
    }

    @Override
    public FluidStack drain(ForgeDirection from, FluidStack resource, boolean doDrain) {
        if (LogisticsBlockGenericPipe.isValid(pipe) && pipe.transport instanceof IFluidHandler
                && !tilePart.hasBlockingPluggable(from)) {
            return ((IFluidHandler) pipe.transport).drain(from, resource, doDrain);
        } else {
            return null;
        }
    }

    @Override
    public boolean canFill(ForgeDirection from, Fluid fluid) {
        if (LogisticsBlockGenericPipe.isValid(pipe) && pipe.transport instanceof IFluidHandler
                && !tilePart.hasBlockingPluggable(from)) {
            return ((IFluidHandler) pipe.transport).canFill(from, fluid);
        } else {
            return false;
        }
    }

    @Override
    public boolean canDrain(ForgeDirection from, Fluid fluid) {
        if (LogisticsBlockGenericPipe.isValid(pipe) && pipe.transport instanceof IFluidHandler
                && !tilePart.hasBlockingPluggable(from)) {
            return ((IFluidHandler) pipe.transport).canDrain(from, fluid);
        } else {
            return false;
        }
    }

    @Override
    public FluidTankInfo[] getTankInfo(ForgeDirection from) {
        if (LogisticsBlockGenericPipe.isValid(pipe) && pipe.transport instanceof IFluidHandler) {
            return ((IFluidHandler) pipe.transport).getTankInfo(from);
        }
        return null;
    }

    @Override
    public void scheduleRenderUpdate() {
        refreshRenderState = true;
    }

    @SideOnly(Side.CLIENT)
    public IIconProvider getPipeIcons() {
        if (pipe == null) {
            return null;
        }
        return pipe.getIconProvider();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public double getMaxRenderDistanceSquared() {
        return 64 * 4 * 64 * 4;
    }

    @Override
    public boolean shouldRefresh(Block oldBlock, Block newBlock, int oldMeta, int newMeta, World world, int x, int y,
            int z) {
        return oldBlock != newBlock;
    }

    public boolean isSolidOnSide(ForgeDirection side) {
        return tilePart.isSolidOnSide(side);
    }

    public Block getBlock() {
        return getBlockType();
    }

    @Override
    public World getWorld() {
        return worldObj;
    }

    public boolean isUseableByPlayer(EntityPlayer player) {
        return worldObj.getTileEntity(xCoord, yCoord, zCoord) == this;
    }

    @Override
    @Optional.Method(modid = "BuildCraft|Transport")
    public PipeType getPipeType() {
        return (PipeType) SimpleServiceLocator.buildCraftProxy.getLPPipeType();
    }

    @Override
    public boolean isInvalid() {
        if (pipe != null && pipe.preventRemove()) {
            return false;
        }
        return super.isInvalid();
    }

    @Override
    public LogicController getLogicController() {
        return logicController;
    }

    @Override
    public ILPPipe getLPPipe() {
        return pipe;
    }

    @Override
    @Optional.Method(modid = "BuildCraft|Transport")
    public IPipe getPipe() {
        return (IPipe) tilePart.getBCPipePart().getOriginal();
    }

    @Override
    @Optional.Method(modid = "BuildCraft|Transport")
    public boolean canInjectItems(ForgeDirection from) {
        return isPipeConnected(from);
    }

    @Override
    @Optional.Method(modid = "BuildCraft|Transport")
    public int x() {
        return xCoord;
    }

    @Override
    @Optional.Method(modid = "BuildCraft|Transport")
    public int y() {
        return yCoord;
    }

    @Override
    @Optional.Method(modid = "BuildCraft|Transport")
    public int z() {
        return zCoord;
    }

    @Override
    @Optional.Method(modid = "BuildCraft|Transport")
    public Block getNeighborBlock(ForgeDirection dir) {
        return getBlock(dir);
    }

    @Override
    @Optional.Method(modid = "BuildCraft|Transport")
    public TileEntity getNeighborTile(ForgeDirection dir) {
        return getTile(dir);
    }

    @Override
    @Optional.Method(modid = "BuildCraft|Transport")
    public IPipe getNeighborPipe(ForgeDirection dir) {
        if (getTile(dir) instanceof IPipeTile) {
            return ((IPipeTile) getTile(dir)).getPipe();
        }
        return null;
    }

    @Override
    @Optional.Method(modid = "BuildCraft|Transport")
    public int getPipeColor() {
        return 0;
    }

    @Override
    @Optional.Method(modid = "BuildCraft|Transport")
    public PipePluggable getPipePluggable(ForgeDirection direction) {
        if (tilePart.getBCPipePluggable(direction) == null) {
            return null;
        }
        return (PipePluggable) tilePart.getBCPipePluggable(direction).getOriginal();
    }

    @Override
    @Optional.Method(modid = "BuildCraft|Transport")
    public boolean hasPipePluggable(ForgeDirection direction) {
        return tilePart.getBCPipePluggable(direction) != null;
    }

    @Override
    @Optional.Method(modid = "BuildCraft|Transport")
    public boolean hasBlockingPluggable(ForgeDirection direction) {
        if (tilePart.getBCPipePluggable(direction) == null) {
            return false;
        }
        return tilePart.getBCPipePluggable(direction).isBlocking();
    }

    @Override
    @Optional.Method(modid = "BuildCraft|Transport")
    public ConnectOverride overridePipeConnection(PipeType pipeType, ForgeDirection forgeDirection) {
        if (this.pipe != null && this.pipe.isFluidPipe()) {
            if (pipeType == PipeType.FLUID) {
                return ConnectOverride.CONNECT;
            }
        }
        return ConnectOverride.DEFAULT;
    }

    @Override
    public void setWorldObj(World world) {
        super.setWorldObj(world);
        tilePart.setWorldObj_LP(world);
        tdPart.setWorldObj_LP(world);
    }

    @SideOnly(Side.CLIENT)
    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        return AxisAlignedBB.getBoundingBox(xCoord, yCoord, zCoord, xCoord + 1, yCoord + 1, zCoord + 1);
    }

    @Override
    public double getDistanceTo(int destinationint, ForgeDirection ignore, ItemIdentifier ident, boolean isActive,
            double traveled, double max, List<LPPosition> visited) {
        if (pipe == null || traveled > max) {
            return Integer.MAX_VALUE;
        }
        double result = pipe
                .getDistanceTo(destinationint, ignore, ident, isActive, traveled + getDistance(), max, visited);
        if (result == Integer.MAX_VALUE) {
            return result;
        }
        return result + (int) getDistance();
    }

    @Override
    public boolean acceptItem(LPTravelingItem item, TileEntity from) {
        if (LogisticsBlockGenericPipe.isValid(pipe) && pipe.transport != null) {
            pipe.transport.injectItem(item, item.output);
            return true;
        }
        return false;
    }

    @Override
    public void refreshTileCacheOnSide(ForgeDirection side) {
        TileBuffer[] cache = getTileCache();
        if (cache != null) {
            cache[side.ordinal()].refresh();
        }
    }

    @SideOnly(Side.CLIENT)
    @Override
    public ModularScreen createScreen(PosGuiData data, ModularPanel mainPanel) {
        return new ModularScreen("LogisticsPipes", mainPanel);
    }

    @Override
    public ModularPanel buildUI(PosGuiData data, PanelSyncManager syncManager, UISettings settings) {
        if (!(pipe instanceof IMUICompatiblePipe)) {
            throw new IllegalArgumentException();
        }

        IMUICompatiblePipe pipeWithGui = (IMUICompatiblePipe) pipe;

        ModularPanel panel = ModularPanel
                .defaultPanel(pipeWithGui.getId(), pipeWithGui.getGuiWidth(), pipeWithGui.getGuiHeight());

        // auto-saving of tile on gui close
        syncManager.addCloseListener(player -> {
            if (!NetworkUtils.isClient(player)) {
                markDirty();
            }
        });

        pipeWithGui.addUIWidgets(panel, data, syncManager);

        return panel;
    }
}
