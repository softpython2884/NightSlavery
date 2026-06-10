package fr.night.slavemc.entity.data;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** Tâche assignée à un villageois ouvrier. */
public enum WorkTaskType implements StringRepresentable {
    NONE("none"),
    CHOP("chop"),
    MINE("mine"),
    FARM("farm");

    public static final Codec<WorkTaskType> CODEC = StringRepresentable.fromEnum(WorkTaskType::values);

    private final String name;

    WorkTaskType(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }
}
