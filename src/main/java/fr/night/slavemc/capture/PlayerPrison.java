package fr.night.slavemc.capture;

import fr.night.slavemc.registry.ModAttachments;
import fr.night.slavemc.restraint.ForcedEquipment;
import fr.night.slavemc.state.CaptiveStateManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

import java.util.UUID;

/**
 * Emprisonnement d'un JOUEUR : état prisonnier + tenue cotte de mailles + passage
 * en mode Aventure (gamemode précédent mémorisé pour restauration). La Lenteur
 * est appliquée en continu par EquipmentGuard. La restauration du gamemode se
 * fait dans CaptiveStateManager.free/enslave.
 */
public final class PlayerPrison {
    private PlayerPrison() {
    }

    public static void imprison(ServerPlayer target, UUID owner) {
        CaptiveStateManager.imprison(target, owner);
        ForcedEquipment.applyPrisonerOutfit(target);
        if (target.getAttached(ModAttachments.PREV_GAMEMODE) == null) {
            target.setAttached(ModAttachments.PREV_GAMEMODE,
                    target.gameMode.getGameModeForPlayer().getId());
        }
        target.setGameMode(GameType.ADVENTURE);
    }
}
