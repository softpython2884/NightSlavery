package fr.night.slavemc.persistence;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

import java.util.UUID;

/**
 * Référence légère vers un captif dans le registre monde — permet de lister les
 * captifs d'un propriétaire même quand l'entité n'est pas chargée (joueur hors
 * ligne, villageois dans un chunk déchargé).
 *
 * @param id       UUID de l'entité captive
 * @param isPlayer true = joueur, false = villageois
 * @param lastName dernier nom connu (affichage dashboard hors-ligne)
 */
public record CaptiveRef(
        UUID id,
        boolean isPlayer,
        String lastName
) {
    public static final Codec<CaptiveRef> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(CaptiveRef::id),
            Codec.BOOL.fieldOf("is_player").forGetter(CaptiveRef::isPlayer),
            Codec.STRING.optionalFieldOf("last_name", "?").forGetter(CaptiveRef::lastName)
    ).apply(instance, CaptiveRef::new));
}
