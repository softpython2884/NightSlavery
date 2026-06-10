package fr.night.slavemc.ko;

import fr.night.slavemc.capture.CapturePipeline;
import fr.night.slavemc.capture.VillagerCapture;
import fr.night.slavemc.menu.KoLootMenu;
import fr.night.slavemc.registry.ModGameRules;
import fr.night.slavemc.registry.ModItems;
import fr.night.slavemc.restraint.ForcedEquipment;
import fr.night.slavemc.state.CaptiveStateManager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Câblage des événements du système K.O. :
 *  - coup de matraque sur un joueur affaibli → K.O. (au lieu de dégâts)
 *  - tick d'immobilisation / relevage auto
 *  - resynchro à la connexion, nettoyage à la déconnexion
 * (L'interception « coup létal → K.O. » est dans mixin/ServerPlayerHurtMixin.)
 */
public final class KoServerEvents {
    private KoServerEvents() {
    }

    /** Seuil de vie (cœurs ×2) sous lequel la matraque assomme. */
    public static final float MATRAQUE_KO_THRESHOLD = 6.0F;

    public static void register() {
        // Coup de matraque (joueurs ET villageois)
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (level.isClientSide() || !(player instanceof ServerPlayer attacker)) {
                return InteractionResult.PASS;
            }
            ItemStack held = attacker.getItemInHand(hand);
            if (!held.is(ModItems.MATRAQUE)) {
                return InteractionResult.PASS;
            }
            ServerLevel serverLevel = (ServerLevel) level;
            // Villageois : la matraque l'assomme (étourdi) — voie de capture villageois.
            if (entity instanceof Villager villager) {
                VillagerCapture.stun(serverLevel, villager, attacker);
                held.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
                return InteractionResult.FAIL;
            }
            if (!(entity instanceof ServerPlayer target)) {
                return InteractionResult.PASS;
            }
            if (!serverLevel.getGameRules().get(ModGameRules.ENABLE_PLAYER_SLAVERY)) {
                return InteractionResult.PASS;
            }
            if (KoManager.isDowned(target)) {
                return InteractionResult.FAIL; // déjà au sol : on ne tape pas un homme à terre
            }
            if (target.getHealth() <= MATRAQUE_KO_THRESHOLD) {
                KoManager.knockDown(target, attacker.getUUID());
                held.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
                return InteractionResult.FAIL; // annule les dégâts vanilla : le K.O. remplace le coup
            }
            return InteractionResult.PASS; // cible trop en forme : coup normal (faibles dégâts)
        });

        // Fouille d'un joueur à terre : clic droit MAIN VIDE (le clic avec un item
        // reste libre pour les chaînes de capture, P4)
        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (level.isClientSide()
                    || !(entity instanceof ServerPlayer target)
                    || !(player instanceof ServerPlayer viewer)
                    || viewer == target
                    || !KoManager.isDowned(target)
                    || !viewer.getItemInHand(hand).isEmpty()) {
                return InteractionResult.PASS; // fouille = MAIN VIDE uniquement (chaînes/sceptre/clé passent)
            }
            // Pas de fouille si la capture est déjà lancée / la cible déjà captive.
            if (CapturePipeline.isPending(target) || CaptiveStateManager.isCaptive(target)) {
                return InteractionResult.PASS;
            }
            if (!((ServerLevel) level).getGameRules().get(ModGameRules.ALLOW_KO_LOOTING)) {
                return InteractionResult.PASS;
            }
            viewer.openMenu(new SimpleMenuProvider(
                    (id, inv, p) -> new KoLootMenu(id, inv, target),
                    Component.translatable("slavemc.menu.ko_loot", target.getName())));
            return InteractionResult.SUCCESS;
        });

        // Tick serveur
        ServerTickEvents.END_SERVER_TICK.register(KoManager::tick);

        // Connexion / déconnexion
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> KoManager.sync(handler.getPlayer()));
        // Respawn : resync (le nouveau joueur n'est pas à terre → coupe l'overlay K.O.)
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> KoManager.sync(newPlayer));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> KoManager.onDisconnect(handler.getPlayer()));

        // Mort d'un captif : on RETIRE l'armure/objets liés AVANT les drops pour qu'ils
        // ne tombent pas au sol (le captif reste captif → rééquipé au respawn).
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer player && CaptiveStateManager.isCaptive(player)) {
                ForcedEquipment.strip(player);
            }
            return true;
        });

        // Purge de l'état K.O. après la mort.
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (entity instanceof ServerPlayer player) {
                KoManager.onDisconnect(player);
            }
        });
    }
}
