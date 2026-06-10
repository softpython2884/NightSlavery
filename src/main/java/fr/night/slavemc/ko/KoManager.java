package fr.night.slavemc.ko;

import fr.night.slavemc.SlaveMC;
import fr.night.slavemc.net.payload.KoStateSyncS2CPayload;
import fr.night.slavemc.registry.ModGameRules;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Gestion serveur du knockdown (« à terre ») : mise K.O., immobilisation,
 * relevage manuel/auto, et synchro client (overlay).
 */
public final class KoManager {
    private KoManager() {
    }

    /** Durée max au sol avant relevage automatique (filet de sécurité). */
    private static final int AUTO_RECOVER_SECONDS = 15;

    private static final Map<UUID, KoState> DOWNED = new HashMap<>();

    // ------------------------------------------------------------------
    // Requêtes
    // ------------------------------------------------------------------

    public static boolean isDowned(ServerPlayer player) {
        return DOWNED.containsKey(player.getUUID());
    }

    @Nullable
    public static KoState getState(ServerPlayer player) {
        return DOWNED.get(player.getUUID());
    }

    // ------------------------------------------------------------------
    // Transitions
    // ------------------------------------------------------------------

    /** Met le joueur à terre. Sans effet s'il l'est déjà. */
    public static void knockDown(ServerPlayer player, @Nullable UUID attacker) {
        if (isDowned(player)) {
            return;
        }
        long now = player.level().getGameTime();
        int recoverSeconds = player.level().getGameRules().getInt(ModGameRules.KO_SELF_RECOVER_SECONDS);
        KoState state = new KoState(now, now + recoverSeconds * 20L, now + AUTO_RECOVER_SECONDS * 20L, attacker);
        DOWNED.put(player.getUUID(), state);

        // Plancher de vie : on ne laisse jamais un K.O. mourir.
        if (player.getHealth() < 1.0F) {
            player.setHealth(1.0F);
        }
        player.setForcedPose(Pose.SWIMMING); // allongé au sol
        player.level().playSound(null, player.blockPosition(),
                SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.0F, 0.6F);
        sync(player);
        SlaveMC.LOGGER.info("[SlaveMC] {} est à terre (K.O.)", player.getName().getString());
    }

    /** Tentative de relevage manuel (touche saut) — validée côté serveur. */
    public static void tryRecover(ServerPlayer player) {
        KoState state = DOWNED.get(player.getUUID());
        if (state == null) {
            return;
        }
        if (player.level().getGameTime() >= state.recoverAtTick()) {
            recover(player);
        }
    }

    /** Relève le joueur (manuel, auto, ou nettoyage déco). */
    public static void recover(ServerPlayer player) {
        if (DOWNED.remove(player.getUUID()) == null) {
            return;
        }
        player.setForcedPose(null);
        player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        player.removeEffect(MobEffects.DIG_SLOWDOWN);
        player.removeEffect(MobEffects.DARKNESS);
        sync(player);
        SlaveMC.LOGGER.info("[SlaveMC] {} se relève", player.getName().getString());
    }

    /** Nettoyage à la déconnexion (état non persistant). */
    public static void onDisconnect(ServerPlayer player) {
        DOWNED.remove(player.getUUID());
    }

    // ------------------------------------------------------------------
    // Tick serveur
    // ------------------------------------------------------------------

    public static void tick(MinecraftServer server) {
        if (DOWNED.isEmpty()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            KoState state = DOWNED.get(player.getUUID());
            if (state == null) {
                continue;
            }
            long now = player.level().getGameTime();
            if (now >= state.autoRecoverAtTick()) {
                recover(player);
                continue;
            }
            // Immobilisation : pas de déplacement horizontal, gros malus, écran assombri.
            Vec3 motion = player.getDeltaMovement();
            player.setDeltaMovement(0.0D, Math.min(motion.y, 0.0D), 0.0D);
            player.hurtMarked = true; // pousse la vélocité au client
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, 9, true, false));
            player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 15, 4, true, false));
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40, 0, true, false));
            if (player.getForcedPose() != Pose.SWIMMING) {
                player.setForcedPose(Pose.SWIMMING);
            }
        }
    }

    // ------------------------------------------------------------------
    // Synchro client
    // ------------------------------------------------------------------

    public static void sync(ServerPlayer player) {
        KoState state = DOWNED.get(player.getUUID());
        if (state == null) {
            ServerPlayNetworking.send(player, KoStateSyncS2CPayload.recovered());
        } else {
            ServerPlayNetworking.send(player, new KoStateSyncS2CPayload(true, state.recoverAtTick(), state.autoRecoverAtTick()));
        }
    }
}
