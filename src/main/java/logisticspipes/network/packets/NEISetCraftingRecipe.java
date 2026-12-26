package logisticspipes.network.packets;

import java.io.IOException;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;

import logisticspipes.blocks.crafting.LogisticsCraftingTableTileEntity;
import logisticspipes.modules.ModuleCrafter;
import logisticspipes.network.LPDataInputStream;
import logisticspipes.network.LPDataOutputStream;
import logisticspipes.network.abstractpackets.ModernPacket;
import logisticspipes.network.abstractpackets.ModuleCoordinatesPacket;
import logisticspipes.pipes.PipeBlockRequestTable;
import logisticspipes.pipes.basic.LogisticsTileGenericPipe;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Accessors(chain = true)
public class NEISetCraftingRecipe extends ModuleCoordinatesPacket {

    @Getter
    @Setter
    private ItemStack[] content = new ItemStack[9];

    public NEISetCraftingRecipe(int id) {
        super(id);
    }

    @Override
    public void processPacket(EntityPlayer player) {
        TileEntity tile = getTile(player.worldObj, TileEntity.class);
        if (tile instanceof LogisticsCraftingTableTileEntity) {
            ((LogisticsCraftingTableTileEntity) tile).handleNEIRecipePacket(getContent());
        } else if (tile instanceof LogisticsTileGenericPipe
                && ((LogisticsTileGenericPipe) tile).pipe instanceof PipeBlockRequestTable) {
                    ((PipeBlockRequestTable) ((LogisticsTileGenericPipe) tile).pipe)
                            .handleNEIRecipePacket(getContent());
                } else {
                    ModuleCrafter module = getLogisticsModule(player, ModuleCrafter.class);
                    if (module != null) {
                        module.handleNEIRecipePacket(getContent(), player);
                    }
                }
    }

    @Override
    public ModernPacket template() {
        return new NEISetCraftingRecipe(getId());
    }

    @Override
    public void writeData(LPDataOutputStream data) throws IOException {
        super.writeData(data);

        data.writeInt(content.length);

        for (int i = 0; i < content.length; i++) {
            final ItemStack itemstack = content[i];

            if (itemstack != null) {
                data.writeByte(i);
                data.writeInt(Item.getIdFromItem(itemstack.getItem()));
                data.writeInt(itemstack.stackSize);
                data.writeInt(itemstack.getItemDamage());
                data.writeNBTTagCompound(itemstack.getTagCompound());
            }
        }
        data.writeByte(-1); // mark packet end
    }

    @Override
    public void readData(LPDataInputStream data) throws IOException {
        super.readData(data);

        int size = data.readInt();
        if (size < 0 || size > Byte.MAX_VALUE) {
            throw new IOException("Invalid size " + size);
        }
        content = new ItemStack[size];

        byte index = data.readByte();

        while (index != -1) { // read until the end
            final int itemID = data.readInt();
            int stackSize = data.readInt();
            int damage = data.readInt();
            ItemStack stack = new ItemStack(Item.getItemById(itemID), stackSize, damage);
            stack.setTagCompound(data.readNBTTagCompound());
            content[index] = stack;
            index = data.readByte(); // read the next slot
        }
    }
}
