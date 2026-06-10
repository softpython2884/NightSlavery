package fr.night.slavemc.entity.data;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** Statut courant d'un ouvrier (HUD / dashboard). */
public enum WorkerStatus implements StringRepresentable {
    IDLE("idle"),
    WORKING("working"),
    DEPOSITING("depositing"),
    EATING("eating"),
    STARVING("starving"),
    DEPOSIT_FULL("deposit_full"),
    STUCK("stuck");

    public static final Codec<WorkerStatus> CODEC = StringRepresentable.fromEnum(WorkerStatus::values);

    private final String name;

    WorkerStatus(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }
}
