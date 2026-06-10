package fr.night.slavemc.entity.data;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** Ce que produit un villageois prisonnier au fil du temps. */
public enum PrisonMode implements StringRepresentable {
    POTATOES("potatoes"),
    POSTERS("posters");

    public static final Codec<PrisonMode> CODEC = StringRepresentable.fromEnum(PrisonMode::values);

    private final String name;

    PrisonMode(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }

    public PrisonMode next() {
        return values()[(this.ordinal() + 1) % values().length];
    }
}
