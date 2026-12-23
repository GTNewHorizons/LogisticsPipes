package logisticspipes.network.packets.block;

import net.minecraft.entity.player.EntityPlayer;

import logisticspipes.blocks.LogisticsSolderingTileEntity;
import logisticspipes.network.abstractpackets.ClientboundPacket;
import logisticspipes.network.abstractpackets.IntegerCoordinatesPacket;
import logisticspipes.network.abstractpackets.ModernPacket;

public class SolderingStationHeat extends IntegerCoordinatesPacket implements ClientboundPacket {

    public SolderingStationHeat(int id) {
        super(id);
    }

    @Override
    public ModernPacket template() {
        return new SolderingStationHeat(getId());
    }

    @Override
    public void processPacket(EntityPlayer player) {
        final LogisticsSolderingTileEntity tile = this.getTile(player.worldObj, LogisticsSolderingTileEntity.class);
        if (tile != null) {
            int old = tile.heat;
            tile.heat = getInteger();
            if ((tile.heat == 0 && old != 0) || (tile.heat != 0 && old == 0)) {
                player.worldObj.markBlockForUpdate(getPosX(), getPosY(), getPosZ());
            }
        }
    }
}
