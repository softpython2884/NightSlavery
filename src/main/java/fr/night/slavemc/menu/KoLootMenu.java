package fr.night.slavemc.menu;

import fr.night.slavemc.ko.KoManager;
import fr.night.slavemc.registry.ModGameRules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;

/**
 * Fouille d'un joueur à terre : on expose ses 36 slots d'inventaire principal
 * dans une UI de coffre 9×4 vanilla (aucun code client requis — le client voit
 * un GENERIC_9x4 standard). Le menu se ferme tout seul si la cible se relève,
 * si le fouilleur s'éloigne (>8 blocs, via Inventory.stillValid) ou si la
 * gamerule est désactivée. L'armure et la main secondaire ne sont PAS exposées
 * (l'armure est gérée par le système d'asservissement).
 */
public class KoLootMenu extends ChestMenu {
    private final ServerPlayer target;

    public KoLootMenu(int containerId, Inventory viewerInventory, ServerPlayer target) {
        // Inventory (41 slots) passé comme Container : seuls les 36 premiers (9×4) sont mappés.
        super(MenuType.GENERIC_9x4, containerId, viewerInventory, target.getInventory(), 4);
        this.target = target;
    }

    @Override
    public boolean stillValid(Player player) {
        // Ce menu n'est instancié que côté serveur (le client reçoit un GENERIC_9x4 nu)
        return super.stillValid(player)
                && this.target.isAlive()
                && KoManager.isDowned(this.target)
                && ((ServerLevel) this.target.level()).getGameRules().get(ModGameRules.ALLOW_KO_LOOTING);
    }
}
