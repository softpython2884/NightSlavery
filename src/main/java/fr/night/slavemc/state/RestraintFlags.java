package fr.night.slavemc.state;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Drapeaux de contrainte d'un captif.
 *
 * @param weaponsAllowed le propriétaire autorise le port d'armes
 * @param bouletOn       le boulet est actif (Lenteur permanente via les fers)
 * @param swordBlockOn   interdiction explicite d'équiper une épée
 * @param itemsDisabled  utilisation d'items totalement bloquée (captif activement enchaîné)
 * @param chainedToOwner actuellement enchaîné au propriétaire (suivi forcé)
 */
public record RestraintFlags(
        boolean weaponsAllowed,
        boolean bouletOn,
        boolean swordBlockOn,
        boolean itemsDisabled,
        boolean chainedToOwner
) {
    /** Valeurs par défaut à l'asservissement : armes interdites, boulet actif. */
    public static final RestraintFlags DEFAULT_ENSLAVED = new RestraintFlags(false, true, true, false, false);
    /** Aucune contrainte (état libre). */
    public static final RestraintFlags NONE = new RestraintFlags(true, false, false, false, false);

    public static final Codec<RestraintFlags> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("weapons_allowed", false).forGetter(RestraintFlags::weaponsAllowed),
            Codec.BOOL.optionalFieldOf("boulet_on", false).forGetter(RestraintFlags::bouletOn),
            Codec.BOOL.optionalFieldOf("sword_block_on", false).forGetter(RestraintFlags::swordBlockOn),
            Codec.BOOL.optionalFieldOf("items_disabled", false).forGetter(RestraintFlags::itemsDisabled),
            Codec.BOOL.optionalFieldOf("chained_to_owner", false).forGetter(RestraintFlags::chainedToOwner)
    ).apply(instance, RestraintFlags::new));

    public static final StreamCodec<ByteBuf, RestraintFlags> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, RestraintFlags::weaponsAllowed,
            ByteBufCodecs.BOOL, RestraintFlags::bouletOn,
            ByteBufCodecs.BOOL, RestraintFlags::swordBlockOn,
            ByteBufCodecs.BOOL, RestraintFlags::itemsDisabled,
            ByteBufCodecs.BOOL, RestraintFlags::chainedToOwner,
            RestraintFlags::new
    );

    public RestraintFlags withWeaponsAllowed(boolean v) {
        return new RestraintFlags(v, bouletOn, swordBlockOn, itemsDisabled, chainedToOwner);
    }

    public RestraintFlags withBouletOn(boolean v) {
        return new RestraintFlags(weaponsAllowed, v, swordBlockOn, itemsDisabled, chainedToOwner);
    }

    public RestraintFlags withSwordBlockOn(boolean v) {
        return new RestraintFlags(weaponsAllowed, bouletOn, v, itemsDisabled, chainedToOwner);
    }

    public RestraintFlags withItemsDisabled(boolean v) {
        return new RestraintFlags(weaponsAllowed, bouletOn, swordBlockOn, v, chainedToOwner);
    }

    public RestraintFlags withChainedToOwner(boolean v) {
        return new RestraintFlags(weaponsAllowed, bouletOn, swordBlockOn, itemsDisabled, v);
    }
}
