package fr.night.slavemc.entity.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

import java.util.List;

/**
 * Paramètres d'une tâche d'ouvrier.
 *
 * @param targetBlocks blocs ciblés (pour MINE ; CHOP utilise le tag bûches, FARM les cultures)
 * @param replant      replanter après récolte (CHOP/FARM)
 * @param minY         borne basse de la zone (MINE)
 * @param maxY         borne haute de la zone (MINE)
 * @param toolTier     « efficacité » virtuelle 1..4 (vitesse de cassage)
 */
public record TaskConfig(
        List<Identifier> targetBlocks,
        boolean replant,
        int minY,
        int maxY,
        int toolTier
) {
    public static final TaskConfig DEFAULT = new TaskConfig(List.of(), true, -64, 320, 2);

    public static final Codec<TaskConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.listOf().optionalFieldOf("target_blocks", List.of()).forGetter(TaskConfig::targetBlocks),
            Codec.BOOL.optionalFieldOf("replant", true).forGetter(TaskConfig::replant),
            Codec.INT.optionalFieldOf("min_y", -64).forGetter(TaskConfig::minY),
            Codec.INT.optionalFieldOf("max_y", 320).forGetter(TaskConfig::maxY),
            Codec.INT.optionalFieldOf("tool_tier", 2).forGetter(TaskConfig::toolTier)
    ).apply(instance, TaskConfig::new));
}
