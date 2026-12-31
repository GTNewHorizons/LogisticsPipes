package logisticspipes.network.packets.orderer;

import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.TreeSet;

import net.minecraft.entity.player.EntityPlayer;

import cpw.mods.fml.client.FMLClientHandler;
import logisticspipes.gui.orderer.GuiOrderer;
import logisticspipes.gui.orderer.GuiRequestTable;
import logisticspipes.network.LPDataInputStream;
import logisticspipes.network.LPDataOutputStream;
import logisticspipes.network.abstractpackets.ModernPacket;
import logisticspipes.request.RequestHandler;
import logisticspipes.utils.item.ItemIdentifier;
import logisticspipes.utils.item.ItemIdentifierStack;
import lombok.Setter;
import lombok.experimental.Accessors;

@Accessors(chain = true)
public class OrdererContent extends ModernPacket {

    @Setter
    private TreeSet<ItemIdentifierStack> identSet;

    @Setter
    private HashMap<ItemIdentifier, RequestHandler.DisplayStackType> typeMap;

    private LinkedList<ItemIdentifierStack> identList;

    public OrdererContent(int id) {
        super(id);
    }

    @Override
    public ModernPacket template() {
        return new OrdererContent(getId());
    }

    @Override
    public void writeData(LPDataOutputStream data) throws IOException {
        for (ItemIdentifierStack item : this.identSet) {
            if (item == null) {
                data.writeByte(0);
                continue;
            }
            data.writeByte(1);
            data.writeItemIdentifierStack(item);
            if (this.typeMap == null) {
                data.writeByte(0);
            } else {
                data.writeByte(this.typeMap.get(item.getItem()).toByte());
            }
        }
        data.writeByte(-1);
    }

    @Override
    public void readData(LPDataInputStream data) throws IOException {
        this.identList = new LinkedList<>();
        this.typeMap = new HashMap<>();

        byte index = data.readByte();
        while (index != -1) {
            if (index == 0) {
                this.identList.addLast(null);
            } else {
                var item = data.readItemIdentifierStack();
                var type = RequestHandler.DisplayStackType.fromByte(data.readByte());
                this.typeMap.put(item.getItem(), type);
                this.identList.addLast(item);
            }
            index = data.readByte();
        }
    }

    @Override
    public void processPacket(EntityPlayer player) {
        if (FMLClientHandler.instance().getClient().currentScreen instanceof GuiOrderer) {
            ((GuiOrderer) FMLClientHandler.instance().getClient().currentScreen)
                    .handlePacket(this.identList, this.typeMap);
        } else if (FMLClientHandler.instance().getClient().currentScreen instanceof GuiRequestTable) {
            ((GuiRequestTable) FMLClientHandler.instance().getClient().currentScreen)
                    .handlePacket(this.identList, this.typeMap);
        }
    }
}
