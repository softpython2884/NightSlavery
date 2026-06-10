package fr.night.slavemc.entity.ai;

import fr.night.slavemc.state.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/**
 * Recherche de bloc de travail : balaye une boîte autour de l'OUVRIER (clampée
 * au rayon de l'ancre), budgétée pour ne pas plomber le TPS, et renvoie le plus
 * proche bloc correspondant au prédicat.
 */
public final class WorkScanner {
    private WorkScanner() {
    }

    @Nullable
    public static BlockPos findNearest(ServerLevel level, Villager villager, Anchor anchor,
                                       Predicate<BlockState> predicate) {
        int r = Math.min(anchor.radius(), JobTuning.SCAN_RADIUS);
        BlockPos vp = villager.blockPosition();
        long radiusSq = (long) anchor.radius() * anchor.radius();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        int scanned = 0;

        for (BlockPos pos : BlockPos.betweenClosed(vp.offset(-r, -r, -r), vp.offset(r, r, r))) {
            if (++scanned > JobTuning.SCAN_BUDGET) {
                break;
            }
            if (anchor.center().distSqr(pos) > radiusSq) {
                continue; // hors zone de l'ancre
            }
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (predicate.test(state)) {
                double d = villager.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
                if (d < bestDist) {
                    bestDist = d;
                    best = pos.immutable();
                }
            }
        }
        return best;
    }
}
