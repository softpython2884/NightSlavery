package fr.night.slavemc.state;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** Types d'objectifs assignables à un esclave humain. */
public enum ObjectiveType implements StringRepresentable {
    /** Casser N blocs d'un type donné (id de bloc, ou tag plus tard). */
    BREAK_BLOCK("break_block"),
    /** Poser N blocs d'un type donné. */
    PLACE_BLOCK("place_block"),
    /** Ramasser N items d'un type donné. */
    PICKUP_ITEM("pickup_item"),
    /** Tuer N entités d'un type donné. */
    KILL_ENTITY("kill_entity");

    public static final Codec<ObjectiveType> CODEC = StringRepresentable.fromEnum(ObjectiveType::values);

    private final String name;

    ObjectiveType(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }
}
