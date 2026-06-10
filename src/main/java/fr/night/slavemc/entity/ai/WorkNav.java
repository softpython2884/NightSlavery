package fr.night.slavemc.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.npc.villager.Villager;

/** Petits utilitaires de navigation/portée partagés par les goals d'ouvrier. */
public final class WorkNav {
    private WorkNav() {
    }

    public static boolean inReach(Villager villager, BlockPos pos) {
        return villager.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= JobTuning.REACH_SQ;
    }

    public static void moveTo(Villager villager, BlockPos pos, double speed) {
        villager.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, speed);
    }
}
