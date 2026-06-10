package fr.night.slavemc.state;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/**
 * Ancre de zone : un centre (bloc de magnétite ou position virtuelle), un rayon, une dimension.
 * Sert de laisse-retour pour les captifs et de centre de zone de travail pour les villageois.
 */
public record Anchor(
        ResourceKey<Level> dimension,
        BlockPos center,
        int radius
) {
    public static final Codec<Anchor> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Anchor::dimension),
            BlockPos.CODEC.fieldOf("center").forGetter(Anchor::center),
            Codec.INT.optionalFieldOf("radius", 300).forGetter(Anchor::radius)
    ).apply(instance, Anchor::new));

    /** L'entité est-elle dans la même dimension ET dans le rayon de l'ancre ? */
    public boolean contains(Entity entity) {
        if (!entity.level().dimension().equals(this.dimension)) {
            return false;
        }
        return entity.blockPosition().distSqr(this.center) <= (double) this.radius * this.radius;
    }

    public Anchor withRadius(int newRadius) {
        return new Anchor(dimension, center, newRadius);
    }
}
