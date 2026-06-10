package fr.night.slavemc.registry;

import fr.night.slavemc.SlaveMC;
import fr.night.slavemc.block.entity.CageBlockEntity;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Registre des BlockEntities. */
public final class ModBlockEntities {
    private ModBlockEntities() {
    }

    public static BlockEntityType<CageBlockEntity> CAGE;

    public static void init() {
        CAGE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, SlaveMC.id("cage"),
                FabricBlockEntityTypeBuilder.create(CageBlockEntity::new, ModBlocks.CAGE).build());
    }
}
