package fr.night.slavemc.registry;

import fr.night.slavemc.SlaveMC;
import fr.night.slavemc.block.CageBlock;
import fr.night.slavemc.block.SlaveMarketBlock;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.function.Function;

/**
 * Registre central des blocs (+ leurs BlockItems).
 * Pattern 1.21.2+ : comme les items, les blocs exigent setId(ResourceKey) sur
 * leurs Properties AVANT construction.
 */
public final class ModBlocks {
    private ModBlocks() {
    }

    /** Cage de capture/détention — métal, longue à casser, résiste aux explosions, barreaux ajourés. */
    public static final Block CAGE = register("cage", CageBlock::new,
            BlockBehaviour.Properties.of()
                    .strength(5.0F, 1200.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion());

    /** Magnétite : bloc d'ancrage — centre de zone (laisse-retour des captifs, zones de travail). */
    public static final Block MAGNETITE = register("magnetite", Block::new,
            BlockBehaviour.Properties.of()
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.STONE));

    /** Marché d'esclaves : revente d'avis de recherche, vente de captifs. */
    public static final Block SLAVE_MARKET = register("slave_market", SlaveMarketBlock::new,
            BlockBehaviour.Properties.of()
                    .strength(3.5F, 6.0F)
                    .sound(SoundType.WOOD));

    private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory,
                                  BlockBehaviour.Properties properties) {
        ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, SlaveMC.id(name));
        Block block = factory.apply(properties.setId(blockKey));
        Registry.register(BuiltInRegistries.BLOCK, blockKey, block);

        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, SlaveMC.id(name));
        BlockItem blockItem = new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix());
        Registry.register(BuiltInRegistries.ITEM, itemKey, blockItem);
        return block;
    }

    public static void init() {
        // Chargement de classe = enregistrement.
    }
}
