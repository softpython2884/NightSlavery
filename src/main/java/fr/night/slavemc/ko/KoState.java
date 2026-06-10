package fr.night.slavemc.ko;

import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * État K.O. d'un joueur — volontairement NON persistant (en mémoire serveur) :
 * une déco/reco pendant le K.O. = traité comme récupéré (la punition de déco
 * d'un prisonnier est gérée à part, P8).
 *
 * @param downedAtTick      gameTime de la mise à terre
 * @param recoverAtTick     gameTime à partir duquel le joueur PEUT se relever (touche saut)
 * @param autoRecoverAtTick gameTime du relevage automatique (filet de sécurité)
 * @param attacker          UUID de l'attaquant (futur : stats/capture)
 */
public record KoState(
        long downedAtTick,
        long recoverAtTick,
        long autoRecoverAtTick,
        @Nullable UUID attacker
) {
}
