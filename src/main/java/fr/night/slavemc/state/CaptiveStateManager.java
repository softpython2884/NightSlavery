package fr.night.slavemc.state;

import fr.night.slavemc.SlaveMC;
import fr.night.slavemc.persistence.CaptiveRef;
import fr.night.slavemc.persistence.SlaveRegistryState;
import fr.night.slavemc.registry.ModAttachments;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * LE point d'entrée unique pour lire et faire évoluer l'état captif d'une entité
 * (joueur ou villageois). Écrit TOUJOURS l'attachment ET le registre monde
 * ensemble — c'est ce qui garantit leur cohérence (docs/ARCHITECTURE.md §8.6).
 *
 * Les transitions « riches » (armure forcée, clé donnée au proprio, son d'enclume…)
 * sont dans capture/EnslavementService (P4) qui APPELLE ces primitives.
 */
public final class CaptiveStateManager {
    private CaptiveStateManager() {
    }

    // ------------------------------------------------------------------
    // Lecture
    // ------------------------------------------------------------------

    public static CaptiveData get(LivingEntity entity) {
        return entity.getAttachedOrCreate(ModAttachments.CAPTIVE);
    }

    public static boolean isCaptive(LivingEntity entity) {
        return get(entity).isCaptive();
    }

    public static boolean isEnslaved(LivingEntity entity) {
        return get(entity).isEnslaved();
    }

    public static boolean isImprisoned(LivingEntity entity) {
        return get(entity).isImprisoned();
    }

    public static Optional<UUID> getOwner(LivingEntity entity) {
        return get(entity).owner();
    }

    public static boolean isOwnedBy(LivingEntity captive, Player player) {
        return get(captive).isOwnedBy(player.getUUID());
    }

    // ------------------------------------------------------------------
    // Écriture bas niveau
    // ------------------------------------------------------------------

    public static void set(LivingEntity entity, CaptiveData data) {
        entity.setAttached(ModAttachments.CAPTIVE, data);
        syncToClient(entity, data);
    }

    /** Pousse l'état au client concerné (HUD, écran pause, gating d'input). */
    public static void syncToClient(LivingEntity entity, CaptiveData data) {
        if (entity instanceof ServerPlayer player) {
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                    new fr.night.slavemc.net.payload.SlaveStateSyncS2CPayload(
                            (byte) data.state().ordinal(), data.flags(),
                            data.escapeProgress(), data.freedomProgress()));
        }
    }

    public static CaptiveData update(LivingEntity entity, UnaryOperator<CaptiveData> op) {
        CaptiveData updated = op.apply(get(entity));
        set(entity, updated);
        return updated;
    }

    // ------------------------------------------------------------------
    // Transitions (serveur uniquement)
    // ------------------------------------------------------------------

    /** Asservit l'entité au propriétaire donné (primitive : état + registre, sans effets de bord). */
    public static void enslave(LivingEntity captive, UUID ownerId) {
        requireServer(captive);
        update(captive, data -> data
                .withState(CaptiveState.ENSLAVED)
                .withOwner(Optional.of(ownerId))
                .withFlags(RestraintFlags.DEFAULT_ENSLAVED)
                .withEnslavedAt(captive.level().getGameTime())
                .withEscapeProgress(0));
        registry(captive).registerCaptive(ownerId, refOf(captive));
        restorePlayerGameMode(captive); // un prisonnier asservi sort du mode Aventure
        SlaveMC.LOGGER.info("[SlaveMC] {} est maintenant l'esclave de {}", captive.getName().getString(), ownerId);
    }

    /** Emprisonne l'entité (neutralisée, ne travaille pas). */
    public static void imprison(LivingEntity captive, UUID ownerId) {
        requireServer(captive);
        update(captive, data -> data
                .withState(CaptiveState.IMPRISONED)
                .withOwner(Optional.of(ownerId))
                .withFlags(RestraintFlags.NONE.withItemsDisabled(true)));
        registry(captive).registerCaptive(ownerId, refOf(captive));
        SlaveMC.LOGGER.info("[SlaveMC] {} est maintenant prisonnier de {}", captive.getName().getString(), ownerId);
    }

    /** Libère totalement l'entité (état remis à FREE, retirée du registre). */
    public static void free(LivingEntity captive) {
        requireServer(captive);
        set(captive, CaptiveData.DEFAULT);
        registry(captive).unregisterCaptive(captive.getUUID());
        restorePlayerGameMode(captive);
        SlaveMC.LOGGER.info("[SlaveMC] {} est libre", captive.getName().getString());
    }

    /** Restaure le gamemode d'un joueur emprisonné (mémorisé avant l'Aventure). */
    private static void restorePlayerGameMode(LivingEntity entity) {
        if (entity instanceof ServerPlayer player) {
            Integer prev = player.getAttached(ModAttachments.PREV_GAMEMODE);
            if (prev != null) {
                GameType gt = GameType.byId(prev);
                player.setGameMode(gt != null ? gt : GameType.SURVIVAL);
                player.removeAttached(ModAttachments.PREV_GAMEMODE);
            }
        }
    }

    // ------------------------------------------------------------------
    // Interne
    // ------------------------------------------------------------------

    private static CaptiveRef refOf(LivingEntity entity) {
        return new CaptiveRef(entity.getUUID(), entity instanceof Player, entity.getName().getString());
    }

    private static SlaveRegistryState registry(LivingEntity context) {
        return SlaveRegistryState.get(((ServerLevel) context.level()).getServer());
    }

    private static void requireServer(LivingEntity entity) {
        if (entity.level().isClientSide()) {
            throw new IllegalStateException("CaptiveStateManager : transitions côté serveur uniquement");
        }
    }
}
