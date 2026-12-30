package logisticspipes.network.packets.modules;

import net.minecraft.entity.player.EntityPlayer;

import logisticspipes.network.abstractpackets.ClientboundPacket;
import logisticspipes.network.abstractpackets.Integer2CoordinatesPacket;
import logisticspipes.network.abstractpackets.ModernPacket;
import logisticspipes.utils.QuickSortChestMarkerStorage;

public class QuickSortState extends Integer2CoordinatesPacket implements ClientboundPacket {

    public QuickSortState(int id) {
        super(id);
    }

    @Override
    public void processPacket(EntityPlayer player) {
        QuickSortChestMarkerStorage.getInstance()
                .setSlots(getPosX(), getPosY(), getPosZ(), getInteger(), getInteger2());
    }

    @Override
    public ModernPacket template() {
        return new QuickSortState(getId());
    }
}
