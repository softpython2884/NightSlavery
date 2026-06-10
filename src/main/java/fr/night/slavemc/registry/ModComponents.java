package fr.night.slavemc.registry;

import fr.night.slavemc.SlaveMC;
import fr.night.slavemc.item.component.SlaveBond;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.ExtraCodecs;

import java.util.function.UnaryOperator;

/** Data components custom (le « NBT » moderne des items, 1.20.5+). */
public final class ModComponents {
    private ModComponents() {
    }

    /** Lien clé/chaînes → captif. */
    public static final DataComponentType<SlaveBond> SLAVE_BOND = register("slave_bond",
            builder -> builder.persistent(SlaveBond.CODEC).networkSynchronized(SlaveBond.STREAM_CODEC));

    /** Usure des fers vers l'évasion (0..100), affichée en tooltip. */
    public static final DataComponentType<Integer> ESCAPE_DAMAGE = register("escape_damage",
            builder -> builder.persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    private static <T> DataComponentType<T> register(String name, UnaryOperator<DataComponentType.Builder<T>> op) {
        return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, SlaveMC.id(name),
                op.apply(DataComponentType.builder()).build());
    }

    public static void init() {
    }
}
