package fr.night.slavemc.state;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Un objectif assigné à un esclave (ex. « casser 400 bûches »).
 *
 * @param type     ce qu'il faut faire
 * @param target   id de la cible (bloc/entité) OU id d'un tag si {@code tag}
 * @param required quantité demandée
 * @param current  progression actuelle
 * @param tag      si vrai, {@code target} est un tag (ex. minecraft:logs) → « bois » = toutes les bûches
 */
public record Objective(
        ObjectiveType type,
        Identifier target,
        int required,
        int current,
        boolean tag
) {
    public static final Codec<Objective> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ObjectiveType.CODEC.fieldOf("type").forGetter(Objective::type),
            Identifier.CODEC.fieldOf("target").forGetter(Objective::target),
            Codec.INT.fieldOf("required").forGetter(Objective::required),
            Codec.INT.optionalFieldOf("current", 0).forGetter(Objective::current),
            Codec.BOOL.optionalFieldOf("tag", false).forGetter(Objective::tag)
    ).apply(instance, Objective::new));

    public boolean isComplete() {
        return this.current >= this.required;
    }

    public Objective withProgress(int added) {
        return new Objective(type, target, required, Math.min(required, current + added), tag);
    }

    /** L'objectif correspond-il à l'évènement ? (state non-null pour un bloc, permet le matching par tag) */
    public boolean matches(ObjectiveType eventType, Identifier eventId, BlockState blockState) {
        if (this.type != eventType || isComplete()) {
            return false;
        }
        if (tag && blockState != null) {
            return blockState.is(TagKey.create(Registries.BLOCK, target));
        }
        return target.equals(eventId);
    }

    /** Libellé lisible (id ou #tag). */
    public String label() {
        return (tag ? "#" : "") + target;
    }
}
