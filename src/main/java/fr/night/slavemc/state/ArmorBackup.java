package fr.night.slavemc.state;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

/**
 * Sauvegarde de l'armure d'origine d'un joueur au moment de l'asservissement.
 * Les pièces sont AUSSI rendues au joueur dans son inventaire ; cette copie sert
 * d'audit / restauration en cas de pépin (jamais dupliquée à la libération).
 */
public record ArmorBackup(
        ItemStack head,
        ItemStack chest,
        ItemStack legs,
        ItemStack feet
) {
    public static final ArmorBackup EMPTY = new ArmorBackup(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);

    public static final Codec<ArmorBackup> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("head", ItemStack.EMPTY).forGetter(ArmorBackup::head),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("chest", ItemStack.EMPTY).forGetter(ArmorBackup::chest),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("legs", ItemStack.EMPTY).forGetter(ArmorBackup::legs),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("feet", ItemStack.EMPTY).forGetter(ArmorBackup::feet)
    ).apply(instance, ArmorBackup::new));

    public boolean isEmpty() {
        return head.isEmpty() && chest.isEmpty() && legs.isEmpty() && feet.isEmpty();
    }
}
