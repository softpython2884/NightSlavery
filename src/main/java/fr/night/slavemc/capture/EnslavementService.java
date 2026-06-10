package fr.night.slavemc.capture;

import fr.night.slavemc.SlaveMC;
import fr.night.slavemc.item.SlaveKeyItem;
import fr.night.slavemc.ko.KoManager;
import fr.night.slavemc.registry.ModGameRules;
import fr.night.slavemc.restraint.ForcedEquipment;
import fr.night.slavemc.state.CaptiveStateManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/**
 * La transition « riche » d'asservissement d'un JOUEUR : état + registre
 * (via CaptiveStateManager), armure forcée, son d'enclume, clé au propriétaire.
 * Et la libération inverse (clé / évasion / sceptre).
 */
public final class EnslavementService {
    private EnslavementService() {
    }

    public static void enslave(MinecraftServer server, UUID ownerId, ServerPlayer captive) {
        // 1) Debout (un esclave travaille), puis état + registre
        KoManager.recover(captive);
        CaptiveStateManager.enslave(captive, ownerId);
        int maxDistance = captive.level().getGameRules().get(ModGameRules.DEFAULT_MAX_DISTANCE);
        CaptiveStateManager.update(captive, data -> data.withMaxDistance(maxDistance));

        // 2) Armure cuivre + fers verrouillés (l'armure d'origine est rendue)
        ForcedEquipment.apply(captive);

        // 3) Le bruit d'enclume — le moment où tout bascule
        captive.level().playSound(null, captive.blockPosition(),
                SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.0F, 1.0F);

        // 4) La clé de l'esclave au propriétaire
        ServerPlayer owner = server.getPlayerList().getPlayer(ownerId);
        ItemStack key = SlaveKeyItem.makeFor(captive);
        if (owner != null) {
            if (!owner.getInventory().add(key)) {
                owner.drop(key, false);
            }
            owner.displayClientMessage(Component.translatable("slavemc.message.enslave_owner",
                    captive.getName()), false);
        } else {
            captive.drop(key, false);
        }
        captive.displayClientMessage(Component.translatable("slavemc.message.enslave_target",
                owner != null ? owner.getName() : Component.literal("?")), false);

        SlaveMC.LOGGER.info("[SlaveMC] {} est asservi (proprio {})", captive.getName().getString(), ownerId);
    }

    /** Libération complète d'un joueur (clé, auto-libération, évasion, admin). */
    public static void liberate(ServerPlayer captive, Component reason) {
        ForcedEquipment.strip(captive);
        CaptiveStateManager.free(captive);
        captive.displayClientMessage(reason, false);
        captive.level().playSound(null, captive.blockPosition(),
                SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.0F, 0.8F);
    }
}
