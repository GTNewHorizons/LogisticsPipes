package logisticspipes.network.packets.orderer;

import net.minecraft.entity.player.EntityPlayer;

import logisticspipes.interfaces.IOrderManagerContentReceiver;
import logisticspipes.network.abstractpackets.ClientboundPacket;
import logisticspipes.network.abstractpackets.InventoryModuleCoordinatesPacket;
import logisticspipes.network.abstractpackets.ModernPacket;
import logisticspipes.pipes.basic.LogisticsTileGenericPipe;

public class OrdererManagerContent extends InventoryModuleCoordinatesPacket implements ClientboundPacket {

    public OrdererManagerContent(int id) {
        super(id);
    }

    @Override
    public ModernPacket template() {
        return new OrdererManagerContent(getId());
    }

    @Override
    public void processPacket(EntityPlayer player) {
        final LogisticsTileGenericPipe tile = this.getPipe(player.worldObj);
        if (tile == null) {
            return;
        }
        if (tile.pipe instanceof IOrderManagerContentReceiver) {
            ((IOrderManagerContentReceiver) tile.pipe).setOrderManagerContent(getIdentList());
        }
    }
}
