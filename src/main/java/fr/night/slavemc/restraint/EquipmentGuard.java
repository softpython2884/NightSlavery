package fr.night.slavemc.restraint;

import fr.night.slavemc.state.CaptiveData;
import fr.night.slavemc.state.CaptiveStateManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;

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

    /**
     * Le « gros boulet » (fers renforcés) FAIT COULER dans l'eau : un captif ainsi
     * lesté ne peut plus nager — vélocité forcée vers le fond chaque tick (et
     * brassée horizontale fortement amortie). À utiliser avec prudence : il peut
     * se noyer. Tick CHAQUE tick (fluide), contrairement au reste du garde-fou.
     */
    public static void waterSinkTick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            CaptiveData data = CaptiveStateManager.get(player);
            if (!data.isCaptive() || !data.flags().heavyBoulet() || !player.isInWater()) {
                continue;
            }
            Vec3 motion = player.getDeltaMovement();
            player.setDeltaMovement(motion.x * 0.4D, Math.min(motion.y, -0.35D), motion.z * 0.4D);
            player.hurtMarked = true; // force la vélocité au client : impossible de remonter à la nage
        }
    }

    public static void tick(MinecraftServer server) {
        if (++clock < CHECK_INTERVAL_TICKS) {
            return;
        }
        clock = 0;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            CaptiveData data = CaptiveStateManager.get(player);
            if (data.isImprisoned()) {
                // Prisonnier : Lenteur + cotte de mailles maintenue
                player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0, true, false));
                if (!ForcedEquipment.isLocked(player.getItemBySlot(EquipmentSlot.CHEST))) {
                    player.setItemSlot(EquipmentSlot.CHEST, ForcedEquipment.lockedChainmailChest(player));
                }
                if (!ForcedEquipment.isLocked(player.getItemBySlot(EquipmentSlot.LEGS))) {
                    player.setItemSlot(EquipmentSlot.LEGS, ForcedEquipment.lockedChainmailLegs(player));
                }
                if (!ForcedEquipment.isLocked(player.getItemBySlot(EquipmentSlot.MAINHAND))
                        || !ForcedEquipment.isLocked(player.getItemBySlot(EquipmentSlot.OFFHAND))) {
                    ForcedEquipment.setHandsManacled(player, true);
                }
                continue;
            }
            if (!data.isEnslaved()) {
                continue;
            }
            // Anti-grief : auto-libération d'un JOUEUR après la durée max (gamerule, 0 = illimité).
            int maxMinutes = server.overworld().getGameRules()
                    .get(fr.night.slavemc.registry.ModGameRules.MAX_SLAVERY_MINUTES);
            if (maxMinutes > 0
                    && server.overworld().getGameTime() - data.enslavedAtGameTime() > maxMinutes * 1200L) {
                fr.night.slavemc.capture.EnslavementService.liberate(player,
                        net.minecraft.network.chat.Component.translatable("slavemc.message.slavery_expired"));
                continue;
            }
            // Re-pose des pièces manquantes
            if (!ForcedEquipment.isLocked(player.getItemBySlot(EquipmentSlot.HEAD))) {
                player.setItemSlot(EquipmentSlot.HEAD, ForcedEquipment.lockedCollar(player));
            }
            if (!ForcedEquipment.isLocked(player.getItemBySlot(EquipmentSlot.CHEST))) {
                player.setItemSlot(EquipmentSlot.CHEST, ForcedEquipment.lockedChestplate(player));
            }
            if (!ForcedEquipment.isLocked(player.getItemBySlot(EquipmentSlot.LEGS))) {
                player.setItemSlot(EquipmentSlot.LEGS, ForcedEquipment.lockedLeggings(player));
            }
            if (!ForcedEquipment.isLocked(player.getItemBySlot(EquipmentSlot.FEET))) {
                player.setItemSlot(EquipmentSlot.FEET, ForcedEquipment.lockedShackles(player));
            }
            // Le boulet : Lenteur permanente tant qu'actif (II si fers renforcés)
            if (data.flags().bouletOn()) {
                int amplifier = data.flags().heavyBoulet() ? 1 : 0;
                player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, amplifier, true, false));
            }
            // Armes interdites : on confisque l'arme de la main (retour inventaire, sinon au sol)
            if (!data.flags().weaponsAllowed()) {
                var held = player.getMainHandItem();
                if (Weapons.isWeapon(held)) {
                    var copy = held.copy();
                    player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                            net.minecraft.world.item.ItemStack.EMPTY);
                    if (!player.getInventory().add(copy)) {
                        player.drop(copy, false);
                    }
                    player.displayClientMessage(
                            net.minecraft.network.chat.Component.translatable("slavemc.message.weapon_confiscated"), true);
                }
            }
        }
    }
}
