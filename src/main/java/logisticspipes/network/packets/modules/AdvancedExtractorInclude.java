package logisticspipes.network.packets.modules;

import net.minecraft.entity.player.EntityPlayer;

import logisticspipes.modules.ModuleAdvancedExtractor;
import logisticspipes.network.abstractpackets.BooleanModuleCoordinatesPacket;
import logisticspipes.network.abstractpackets.ClientboundPacket;
import logisticspipes.network.abstractpackets.ModernPacket;

public class AdvancedExtractorInclude extends BooleanModuleCoordinatesPacket implements ClientboundPacket {

    public AdvancedExtractorInclude(int id) {
        super(id);
    }

    @Override
    public ModernPacket template() {
        return new AdvancedExtractorInclude(getId());
    }

    @Override
    public void processPacket(EntityPlayer player) {
        ModuleAdvancedExtractor recieiver = this.getLogisticsModule(player, ModuleAdvancedExtractor.class);
        if (recieiver == null) {
            return;
        }
        recieiver.setItemsIncluded(isFlag());
    }
}
