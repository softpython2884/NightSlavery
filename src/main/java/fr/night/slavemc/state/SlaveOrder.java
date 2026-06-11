package fr.night.slavemc.state;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;

import java.util.Optional;

/**
 * Ordre courant donné à un esclave depuis le sceptre :
 *  - FREE_ROAM : libre de ses mouvements ;
 *  - HEEL : doit rester près du propriétaire (« au pied ») ;
 *  - STAY : doit rester près d'un point (posé à l'endroit de l'esclave).
 * Le non-respect déclenche la discipline graduée (OrderEnforcer).
 */
public record SlaveOrder(Type type, Optional<BlockPos> stayPos) {

    public enum Type {
        FREE_ROAM, HEEL, STAY
    }

    public static final SlaveOrder FREE = new SlaveOrder(Type.FREE_ROAM, Optional.empty());

    private static final Codec<Type> TYPE_CODEC = Codec.STRING.xmap(
            name -> {
                try {
                    return Type.valueOf(name);
                } catch (IllegalArgumentException e) {
                    return Type.FREE_ROAM;
                }
            },
            Type::name);

    public static final Codec<SlaveOrder> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            TYPE_CODEC.fieldOf("type").forGetter(SlaveOrder::type),
            BlockPos.CODEC.optionalFieldOf("stay_pos").forGetter(SlaveOrder::stayPos)
    ).apply(instance, SlaveOrder::new));

    public static SlaveOrder stay(BlockPos pos) {
        return new SlaveOrder(Type.STAY, Optional.of(pos.immutable()));
    }

    public static SlaveOrder heel() {
        return new SlaveOrder(Type.HEEL, Optional.empty());
    }
}
