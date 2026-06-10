package fr.night.slavemc.entity.data;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** Rôle d'un villageois captif — détermine quels Goals s'appliquent. */
public enum JobRole implements StringRepresentable {
    NONE("none"),
    WORKER("worker"),
    GUARD("guard"),
    PRISONER("prisoner");

    public static final Codec<JobRole> CODEC = StringRepresentable.fromEnum(JobRole::values);

    private final String name;

    JobRole(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }
}
