package fr.night.slavemc.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * Bloc de cage : sert de zone de capture (le captif enchaîné doit rester à
 * proximité immédiate de blocs de cage pendant N secondes) et de détention.
 * v1 : bloc plein décoratif (texture barreaux opaque) — l'occupation est
 * détectée par proximité (rayon 1 bloc) dans CapturePipeline, pas par BlockEntity.
 */
public class CageBlock extends Block {
    public CageBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }
}
