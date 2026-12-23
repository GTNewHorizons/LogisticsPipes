package logisticspipes.network.packets.hud;

import net.minecraft.entity.player.EntityPlayer;

import logisticspipes.interfaces.IChestContentReceiver;
import logisticspipes.network.abstractpackets.ClientboundPacket;
import logisticspipes.network.abstractpackets.InventoryModuleCoordinatesPacket;
import logisticspipes.network.abstractpackets.ModernPacket;
import logisticspipes.pipes.basic.LogisticsTileGenericPipe;

public class ChestContent extends InventoryModuleCoordinatesPacket implements ClientboundPacket {

    public ChestContent(int id) {
        super(id);
    }

    @Override
    public ModernPacket template() {
        return new ChestContent(getId());
    }

    @Override
    public void processPacket(EntityPlayer player) {
        final LogisticsTileGenericPipe pipe = this.getPipe(player.worldObj);
        if (pipe != null && pipe.pipe instanceof IChestContentReceiver) {
            ((IChestContentReceiver) pipe.pipe).setReceivedChestContent(getIdentList());
        }
    }

    @Override
    public boolean isCompressable() {
        return true;
    }
}
