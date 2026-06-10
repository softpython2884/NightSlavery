package fr.night.slavemc.restraint;

import fr.night.slavemc.state.CaptiveData;
import fr.night.slavemc.state.CaptiveStateManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * Garde-fou d'équipement (tick serveur, toutes les 10 ticks) :
 *  - re-pose toute pièce forcée manquante (« si ça casse/disparaît, ça revient »)
 *  - réapplique la Lenteur du boulet tant que bouletOn
 * Couche 1 du verrou (couche 2 = SlotMayPickupMixin en P5).
 */
public final class EquipmentGuard {
    private EquipmentGuard() {
    }

    private static final int CHECK_INTERVAL_TICKS = 10;
    private static int clock = 0;

    public static void tick(MinecraftServer server) {
        if (++clock < CHECK_INTERVAL_TICKS) {
            return;
        }
        clock = 0;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            CaptiveData data = CaptiveStateManager.get(player);
            if (!data.isEnslaved()) {
                continue;
            }
            // Re-pose des pièces manquantes
            if (!ForcedEquipment.isLocked(player.getItemBySlot(EquipmentSlot.CHEST))) {
                player.setItemSlot(EquipmentSlot.CHEST, ForcedEquipment.lockedChestplate(player));
            }
            if (!ForcedEquipment.isLocked(player.getItemBySlot(EquipmentSlot.LEGS))) {
                player.setItemSlot(EquipmentSlot.LEGS, ForcedEquipment.lockedLeggings(player));
            }
            if (!ForcedEquipment.isLocked(player.getItemBySlot(EquipmentSlot.FEET))) {
                player.setItemSlot(EquipmentSlot.FEET, ForcedEquipment.lockedShackles(player));
            }
            // Le boulet : Lenteur permanente tant qu'actif
            if (data.flags().bouletOn()) {
                player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0, true, false));
            }
        }
    }
}
