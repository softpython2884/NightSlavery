package fr.night.slavemc.registry;

import fr.night.slavemc.SlaveMC;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

/** Onglet créatif SlaveMC — tous les items du mod y sont listés. */
public final class ModItemGroup {
    private ModItemGroup() {
    }

    public static final ResourceKey<CreativeModeTab> KEY =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, SlaveMC.id("slavemc"));

    public static void init() {
        CreativeModeTab tab = FabricItemGroup.builder()
                .title(Component.translatable("itemGroup.slavemc"))
                .icon(() -> new ItemStack(ModItems.SLAVE_SCEPTER))
                .displayItems((parameters, output) -> {
                    output.accept(ModItems.SLAVE_KEY);
                    output.accept(ModItems.SLAVE_SCEPTER);
                    output.accept(ModItems.MATRAQUE);
                    output.accept(ModItems.SLAVE_CHAINS);
                    output.accept(ModItems.PRISONER_CHAINS);
                    output.accept(ModItems.FOOT_SHACKLES);
                    output.accept(ModItems.SLAVE_VEST);
                    output.accept(ModItems.PRISONER_VEST);
                    output.accept(ModItems.SLAVE_COLLAR);
                    output.accept(ModItems.IRON_CHAIN);
                    output.accept(ModItems.ESCAPE_FILE);
                    output.accept(ModItems.WANTED_POSTER);
                    output.accept(ModItems.BROKEN_CAGE);
                    output.accept(ModItems.MANACLES);
                    output.accept(ModBlocks.CAGE.asItem());
                    output.accept(ModBlocks.MAGNETITE.asItem());
                    output.accept(ModBlocks.SLAVE_MARKET.asItem());
                })
                .build();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, KEY, tab);
    }
}
