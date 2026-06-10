package fr.night.slavemc.state;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/**
 * Les trois états possibles d'une entité vis-à-vis du système d'esclavage.
 * Partagé par les joueurs ET les villageois.
 */
public enum CaptiveState implements StringRepresentable {
    /** Pas captif. */
    FREE("free"),
    /** Esclave : appartient à un propriétaire, travaille, porte le boulet. */
    ENSLAVED("enslaved"),
    /** Prisonnier : neutralisé, ne peut rien faire (et ne travaille pas). */
    IMPRISONED("imprisoned");

    public static final Codec<CaptiveState> CODEC = StringRepresentable.fromEnum(CaptiveState::values);

    private final String name;

    CaptiveState(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }

    public boolean isCaptive() {
        return this != FREE;
    }
}
