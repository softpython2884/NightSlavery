package fr.night.slavemc.state;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * L'état persistant complet d'un captif (joueur OU villageois) — LA source de vérité,
 * stockée via la Data Attachment API sur l'entité elle-même.
 * Immuable : toute modification passe par les with* puis ré-attachement
 * (voir {@link CaptiveStateManager}).
 *
 * @param state            libre / esclave / prisonnier
 * @param owner            UUID du propriétaire (présent si captif)
 * @param anchor           ancre magnétite (centre + rayon + dimension)
 * @param maxDistance      distance max au propriétaire/ancre avant rappel (blocs)
 * @param flags            drapeaux de contrainte
 * @param chainGroup       id du groupe de chaîne (file indienne), si enchaîné
 * @param objectives       objectifs assignés (joueurs en pratique)
 * @param freedomProgress  progression vers l'affranchissement (0..100)
 * @param escapeProgress   usure des fers vers l'évasion (0..100)
 * @param enslavedAtGameTime gameTime de l'asservissement (stats/UI)
 * @param armorBackup      armure d'origine sauvegardée à l'asservissement (joueur)
 * @param quitPenaltyTicks malus restant à appliquer à la reconnexion (déco sauvage)
 */
public record CaptiveData(
        CaptiveState state,
        Optional<UUID> owner,
        Optional<Anchor> anchor,
        double maxDistance,
        RestraintFlags flags,
        Optional<UUID> chainGroup,
        List<Objective> objectives,
        int freedomProgress,
        int escapeProgress,
        long enslavedAtGameTime,
        Optional<ArmorBackup> armorBackup,
        int quitPenaltyTicks
) {
    public static final double DEFAULT_MAX_DISTANCE = 300.0D;

    /** État par défaut : libre, aucune contrainte. */
    public static final CaptiveData DEFAULT = new CaptiveData(
            CaptiveState.FREE,
            Optional.empty(),
            Optional.empty(),
            DEFAULT_MAX_DISTANCE,
            RestraintFlags.NONE,
            Optional.empty(),
            List.of(),
            0, 0, 0L,
            Optional.empty(),
            0
    );

    public static final Codec<CaptiveData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            CaptiveState.CODEC.optionalFieldOf("state", CaptiveState.FREE).forGetter(CaptiveData::state),
            UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(CaptiveData::owner),
            Anchor.CODEC.optionalFieldOf("anchor").forGetter(CaptiveData::anchor),
            Codec.DOUBLE.optionalFieldOf("max_distance", DEFAULT_MAX_DISTANCE).forGetter(CaptiveData::maxDistance),
            RestraintFlags.CODEC.optionalFieldOf("flags", RestraintFlags.NONE).forGetter(CaptiveData::flags),
            UUIDUtil.CODEC.optionalFieldOf("chain_group").forGetter(CaptiveData::chainGroup),
            Objective.CODEC.listOf().optionalFieldOf("objectives", List.of()).forGetter(CaptiveData::objectives),
            Codec.INT.optionalFieldOf("freedom_progress", 0).forGetter(CaptiveData::freedomProgress),
            Codec.INT.optionalFieldOf("escape_progress", 0).forGetter(CaptiveData::escapeProgress),
            Codec.LONG.optionalFieldOf("enslaved_at", 0L).forGetter(CaptiveData::enslavedAtGameTime),
            ArmorBackup.CODEC.optionalFieldOf("armor_backup").forGetter(CaptiveData::armorBackup),
            Codec.INT.optionalFieldOf("quit_penalty_ticks", 0).forGetter(CaptiveData::quitPenaltyTicks)
    ).apply(instance, CaptiveData::new));

    // ------------------------------------------------------------------
    // Helpers d'état
    // ------------------------------------------------------------------

    public boolean isCaptive() {
        return state.isCaptive();
    }

    public boolean isEnslaved() {
        return state == CaptiveState.ENSLAVED;
    }

    public boolean isImprisoned() {
        return state == CaptiveState.IMPRISONED;
    }

    public boolean isOwnedBy(UUID playerId) {
        return owner.map(playerId::equals).orElse(false);
    }

    // ------------------------------------------------------------------
    // With* (immutabilité)
    // ------------------------------------------------------------------

    public CaptiveData withState(CaptiveState v) {
        return new CaptiveData(v, owner, anchor, maxDistance, flags, chainGroup, objectives,
                freedomProgress, escapeProgress, enslavedAtGameTime, armorBackup, quitPenaltyTicks);
    }

    public CaptiveData withOwner(Optional<UUID> v) {
        return new CaptiveData(state, v, anchor, maxDistance, flags, chainGroup, objectives,
                freedomProgress, escapeProgress, enslavedAtGameTime, armorBackup, quitPenaltyTicks);
    }

    public CaptiveData withAnchor(Optional<Anchor> v) {
        return new CaptiveData(state, owner, v, maxDistance, flags, chainGroup, objectives,
                freedomProgress, escapeProgress, enslavedAtGameTime, armorBackup, quitPenaltyTicks);
    }

    public CaptiveData withMaxDistance(double v) {
        return new CaptiveData(state, owner, anchor, v, flags, chainGroup, objectives,
                freedomProgress, escapeProgress, enslavedAtGameTime, armorBackup, quitPenaltyTicks);
    }

    public CaptiveData withFlags(RestraintFlags v) {
        return new CaptiveData(state, owner, anchor, maxDistance, v, chainGroup, objectives,
                freedomProgress, escapeProgress, enslavedAtGameTime, armorBackup, quitPenaltyTicks);
    }

    public CaptiveData withChainGroup(Optional<UUID> v) {
        return new CaptiveData(state, owner, anchor, maxDistance, flags, v, objectives,
                freedomProgress, escapeProgress, enslavedAtGameTime, armorBackup, quitPenaltyTicks);
    }

    public CaptiveData withObjectives(List<Objective> v) {
        return new CaptiveData(state, owner, anchor, maxDistance, flags, chainGroup, List.copyOf(v),
                freedomProgress, escapeProgress, enslavedAtGameTime, armorBackup, quitPenaltyTicks);
    }

    public CaptiveData withFreedomProgress(int v) {
        return new CaptiveData(state, owner, anchor, maxDistance, flags, chainGroup, objectives,
                v, escapeProgress, enslavedAtGameTime, armorBackup, quitPenaltyTicks);
    }

    public CaptiveData withEscapeProgress(int v) {
        return new CaptiveData(state, owner, anchor, maxDistance, flags, chainGroup, objectives,
                freedomProgress, v, enslavedAtGameTime, armorBackup, quitPenaltyTicks);
    }

    public CaptiveData withEnslavedAt(long v) {
        return new CaptiveData(state, owner, anchor, maxDistance, flags, chainGroup, objectives,
                freedomProgress, escapeProgress, v, armorBackup, quitPenaltyTicks);
    }

    public CaptiveData withArmorBackup(Optional<ArmorBackup> v) {
        return new CaptiveData(state, owner, anchor, maxDistance, flags, chainGroup, objectives,
                freedomProgress, escapeProgress, enslavedAtGameTime, v, quitPenaltyTicks);
    }

    public CaptiveData withQuitPenaltyTicks(int v) {
        return new CaptiveData(state, owner, anchor, maxDistance, flags, chainGroup, objectives,
                freedomProgress, escapeProgress, enslavedAtGameTime, armorBackup, v);
    }
}
