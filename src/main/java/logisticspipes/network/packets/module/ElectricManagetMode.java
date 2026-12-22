package logisticspipes.network.packets.module;

import net.minecraft.entity.player.EntityPlayer;

import logisticspipes.modules.ModuleElectricManager;
import logisticspipes.network.abstractpackets.BooleanModuleCoordinatesPacket;
import logisticspipes.network.abstractpackets.ClientboundPacket;
import logisticspipes.network.abstractpackets.ModernPacket;
import lombok.experimental.Accessors;

@Accessors(chain = true)
public class ElectricManagetMode extends BooleanModuleCoordinatesPacket implements ClientboundPacket {

    public ElectricManagetMode(int id) {
        super(id);
    }

    @Override
    public ModernPacket template() {
        return new ElectricManagetMode(getId());
    }

    @Override
    public void processPacket(EntityPlayer player) {
        ModuleElectricManager module = this.getLogisticsModule(player, ModuleElectricManager.class);
        if (module == null) {
            return;
        }
        module.setDischargeMode(isFlag());
    }
}
