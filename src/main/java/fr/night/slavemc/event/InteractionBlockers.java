package fr.night.slavemc.event;

import fr.night.slavemc.ko.KoManager;
import fr.night.slavemc.restraint.Weapons;
import fr.night.slavemc.state.CaptiveData;
import fr.night.slavemc.state.CaptiveStateManager;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;

/**
 * Neutralisation des actions des joueurs selon leur état (serveur uniquement) :
 *  - K.O.        → AUCUNE action
 *  - PRISONNIER  → AUCUNE action (item, bloc, entité, attaque, minage)
 *  - ESCLAVE     → bloqué seulement si activement enchaîné (flags.itemsDisabled) ;
 *                  un esclave « au travail » garde ses outils mais pas d'armes (P5 affine).
 * Tous ces callbacks Fabric sont cancellables côté serveur.
 */
public final class InteractionBlockers {
    private InteractionBlockers() {
    }

    /** L'entité peut-elle agir ? (false = tout bloquer) */
    private static boolean cannotAct(Player player) {
        if (player.level().isClientSide()) {
            return false; // l'autorité est serveur ; le client laisse passer (le serveur tranche)
        }
        if (player instanceof ServerPlayer sp && KoManager.isDowned(sp)) {
            return true;
        }
        CaptiveData data = CaptiveStateManager.get(player);
        if (data.isImprisoned()) {
            return true;
        }
        return data.isEnslaved() && data.flags().itemsDisabled();
    }

    private static void feedback(Player player) {
        if (player instanceof ServerPlayer sp) {
            sp.displayClientMessage(Component.translatable("slavemc.message.cannot_act"), true);
        }
    }

    /** L'esclave a-t-il interdiction d'utiliser CETTE arme ? */
    private static boolean weaponForbidden(Player player, net.minecraft.world.item.ItemStack held) {
        if (player.level().isClientSide()) {
            return false;
        }
        CaptiveData data = CaptiveStateManager.get(player);
        return data.isEnslaved() && !data.flags().weaponsAllowed() && Weapons.isWeapon(held);
    }

    public static void register() {
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (cannotAct(player)) {
                feedback(player);
                return InteractionResult.FAIL;
            }
            if (weaponForbidden(player, player.getItemInHand(hand))) {
                if (player instanceof ServerPlayer sp) {
                    sp.displayClientMessage(Component.translatable("slavemc.message.weapons_forbidden"), true);
                }
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });

        UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
            if (cannotAct(player)) {
                feedback(player);
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });

        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (cannotAct(player)) {
                feedback(player);
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });

        AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (cannotAct(player)) {
                feedback(player);
                return InteractionResult.FAIL;
            }
            if (weaponForbidden(player, player.getItemInHand(hand))) {
                if (player instanceof ServerPlayer sp) {
                    sp.displayClientMessage(Component.translatable("slavemc.message.weapons_forbidden"), true);
                }
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });

        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
            if (cannotAct(player)) {
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });

        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
            if (cannotAct(player)) {
                feedback(player);
                return false;
            }
            return true;
        });
    }
}
