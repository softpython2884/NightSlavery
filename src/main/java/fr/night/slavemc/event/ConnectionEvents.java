package fr.night.slavemc.event;

import fr.night.slavemc.SlaveMC;
import fr.night.slavemc.registry.ModGameRules;
import fr.night.slavemc.state.CaptiveData;
import fr.night.slavemc.state.CaptiveStateManager;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * Gestion connexion/déconnexion des captifs :
 *  - un PRISONNIER qui se déconnecte (alt+F4 compris) encaisse une punition à
 *    la reconnexion : Faim + Fatigue de minage + Lenteur (gamerule
 *    slavemc:quit_punishment / quit_penalty_seconds) ;
 *  - à la connexion, l'état est re-poussé au client (écran pause, HUD).
 * C'est LE mécanisme fiable ; le masquage client du bouton Quitter n'est
 * qu'un déterrent (PauseScreenMixin).
 */
public final class ConnectionEvents {
    private ConnectionEvents() {
    }

    public static void register() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer player = handler.getPlayer();
            CaptiveData data = CaptiveStateManager.get(player);
            if (data.isImprisoned()
                    && player.level().getGameRules().get(ModGameRules.QUIT_PUNISHMENT)) {
                int penaltyTicks = player.level().getGameRules().get(ModGameRules.QUIT_PENALTY_SECONDS) * 20;
                CaptiveStateManager.update(player, d -> d.withQuitPenaltyTicks(penaltyTicks));
                SlaveMC.LOGGER.info("[SlaveMC] {} (prisonnier) s'est déconnecté — punition de {} ticks à la reco",
                        player.getName().getString(), penaltyTicks);
            }
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.getPlayer();
            CaptiveData data = CaptiveStateManager.get(player);

            // Punition de déconnexion sauvage
            if (data.quitPenaltyTicks() > 0) {
                int ticks = data.quitPenaltyTicks();
                player.addEffect(new MobEffectInstance(MobEffects.HUNGER, ticks, 1, false, true));
                player.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, ticks, 1, false, true));
                player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 1, false, true));
                player.displayClientMessage(Component.translatable("slavemc.message.quit_punished"), false);
                CaptiveStateManager.update(player, d -> d.withQuitPenaltyTicks(0));
            } else {
                // Sinon, simple re-synchro de l'état au client
                CaptiveStateManager.syncToClient(player, data);
            }
        });
    }
}
