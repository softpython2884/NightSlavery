package fr.night.slavemc.entity.data;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** Comportement d'un villageois garde. */
public enum GuardMode implements StringRepresentable {
    /** Ne bouge pas ; n'attaque qu'au contact / à portée. */
    STAY_IMMOBILE("stay_immobile"),
    /** Riposte : attaque qui frappe le garde ou son propriétaire. */
    RETALIATE("retaliate"),
    /** Chasse les monstres hostiles dans la zone. */
    ATTACK_HOSTILES("attack_hostiles");

    public static final Codec<GuardMode> CODEC = StringRepresentable.fromEnum(GuardMode::values);

    private final String name;

    GuardMode(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }

    public GuardMode next() {
        return values()[(this.ordinal() + 1) % values().length];
    }
}
