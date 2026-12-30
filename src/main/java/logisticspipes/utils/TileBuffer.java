package logisticspipes.utils;

import net.minecraft.block.Block;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.util.ForgeDirection;

import logisticspipes.pipes.basic.LogisticsTileGenericPipe;

public final class TileBuffer {

    private Block block = null;
    private TileEntity tile;
    /** The chunk that holds the tile, null without a tile. */
    private Chunk chunk;
    /** Whether the tile has to be looked up again as soon as its position is available. */
    private boolean outdated = false;

    private final SafeTimeTracker tracker = new SafeTimeTracker(20, 5);
    private final World world;
    private final int x, y, z;
    private final boolean loadUnloaded;

    public TileBuffer(World world, int x, int y, int z, boolean loadUnloaded) {
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
        this.loadUnloaded = loadUnloaded;

        refresh();
    }

    public void refresh() {
        if (tile instanceof LogisticsTileGenericPipe && ((LogisticsTileGenericPipe) tile).pipe != null
                && ((LogisticsTileGenericPipe) tile).pipe.preventRemove()) {
            if (world.getBlock(x, y, z) == null) {
                return;
            }
        }
        clear();
        outdated = false;

        if (!loadUnloaded && !world.blockExists(x, y, z)) {
            return;
        }

        block = world.getBlock(x, y, z);

        if (block != null && block.hasTileEntity(world.getBlockMetadata(x, y, z))) {
            setTile(world.getTileEntity(x, y, z));
        }
    }

    private void clear() {
        tile = null;
        block = null;
        chunk = null;
    }

    private void setTile(TileEntity tile) {
        this.tile = tile;
        chunk = tile != null ? world.getChunkFromBlockCoords(x, z) : null;
    }

    public void set(Block block, TileEntity tile) {
        this.block = block;
        setTile(tile);
        outdated = false;
        tracker.markTime(world);
    }

    /**
     * Updates the tile when needed, but only while its position is available.
     *
     * @return whether there is a tile that can be used
     */
    private boolean update() {
        if (chunk != null && !chunk.isChunkLoaded) {
            clear();
            outdated = true;
        }

        if (tile != null && !tile.isInvalid()) {
            return true;
        }

        if ((outdated || tracker.markTimeIfDelay(world)) && world.blockExists(x, y, z)) {
            refresh();
        }

        return tile != null && !tile.isInvalid();
    }

    public Block getBlock() {
        return update() ? block : null;
    }

    public TileEntity getTile() {
        return update() ? tile : null;
    }

    public boolean exists() {
        return update() || world.blockExists(x, y, z);
    }

    public static TileBuffer[] makeBuffer(World world, int x, int y, int z, boolean loadUnloaded) {
        TileBuffer[] buffer = new TileBuffer[6];

        for (int i = 0; i < 6; i++) {
            ForgeDirection d = ForgeDirection.getOrientation(i);
            buffer[i] = new TileBuffer(world, x + d.offsetX, y + d.offsetY, z + d.offsetZ, loadUnloaded);
        }

        return buffer;
    }
}
