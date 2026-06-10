package fr.night.slavemc.menu;

import fr.night.slavemc.state.CaptiveStateManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;

/**
 * Fouille de l'inventaire de SON esclave par le propriétaire (via le sceptre).
 * Même principe que KoLootMenu : coffre 9×4 vanilla sur les 36 slots principaux.
 * Se ferme si l'esclave est libéré, change de main, ou si on s'éloigne (>8 blocs).
 */
public class SlaveInventoryMenu extends ChestMenu {
    private final ServerPlayer slave;

    public SlaveInventoryMenu(int containerId, Inventory ownerInventory, ServerPlayer slave) {
        super(MenuType.GENERIC_9x4, containerId, ownerInventory, slave.getInventory(), 4);
        this.slave = slave;
    }

    @Override
    public boolean stillValid(Player player) {
        return super.stillValid(player)
                && this.slave.isAlive()
                && CaptiveStateManager.isCaptive(this.slave)
                && CaptiveStateManager.isOwnedBy(this.slave, player);
    }
}
