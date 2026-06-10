package fr.night.slavemc.block;

import fr.night.slavemc.block.entity.CageBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Logique d'une cage occupée (confinement de l'occupant + progression vers
 * l'asservissement). Branchée en Phase 2c — pour l'instant inerte.
 */
public final class CageLogic {
    private CageLogic() {
    }

    public static void tick(Level level, BlockPos pos, BlockState state, CageBlockEntity cage) {
        // Phase 2c : confiner l'occupant, compter 30 s, asservir.
    }
}
