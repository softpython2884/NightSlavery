package fr.night.slavemc.state;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

/**
 * Un objectif assigné à un esclave (ex. « casser 400 bûches de chêne »).
 *
 * @param type     ce qu'il faut faire
 * @param target   l'id de la cible (bloc / item / entité selon le type)
 * @param required quantité demandée
 * @param current  progression actuelle
 */
public record Objective(
        ObjectiveType type,
        ResourceLocation target,
        int required,
        int current
) {
    public static final Codec<Objective> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ObjectiveType.CODEC.fieldOf("type").forGetter(Objective::type),
            ResourceLocation.CODEC.fieldOf("target").forGetter(Objective::target),
            Codec.INT.fieldOf("required").forGetter(Objective::required),
            Codec.INT.optionalFieldOf("current", 0).forGetter(Objective::current)
    ).apply(instance, Objective::new));

    public boolean isComplete() {
        return this.current >= this.required;
    }

    public Objective withProgress(int added) {
        return new Objective(type, target, required, Math.min(required, current + added));
    }
}
