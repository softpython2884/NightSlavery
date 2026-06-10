package fr.night.slavemc.entity.goal;

import fr.night.slavemc.entity.ai.ContainerHelper;
import fr.night.slavemc.entity.ai.JobAccess;
import fr.night.slavemc.entity.ai.JobTuning;
import fr.night.slavemc.entity.ai.WorkNav;
import fr.night.slavemc.entity.data.VillagerJobData;
import fr.night.slavemc.entity.data.WorkerStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * L'ouvrier affamé (énergie basse) va manger à un coffre de ravitaillement.
 * Sans nourriture disponible → statut STARVING (il cessera de travailler car les
 * goals de tâche exigent energy>0).
 */
public class EatFromSupplyGoal extends Goal {
    private final Villager villager;
    @Nullable
    private BlockPos chest;
    private int eatTimer = -1;
    private int pendingEnergy = 0;

    public EatFromSupplyGoal(Villager villager) {
        this.villager = villager;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        VillagerJobData data = JobAccess.get(villager);
        if (data == null || !data.isWorker() || data.energy() > JobTuning.EAT_THRESHOLD) {
            return false;
        }
        chest = findSupply(data);
        if (chest == null) {
            JobAccess.update(villager, d -> d.withStatus(WorkerStatus.STARVING));
            return false;
        }
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        VillagerJobData data = JobAccess.get(villager);
        return data != null && data.isWorker() && data.energy() < JobTuning.ENERGY_MAX
                && chest != null && ContainerHelper.hasFood(villager.level(), chest);
    }

    @Override
    public void start() {
        JobAccess.update(villager, d -> d.withStatus(WorkerStatus.EATING));
        if (chest != null) {
            WorkNav.moveTo(villager, chest, JobTuning.WORK_SPEED);
        }
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (chest == null) {
            return;
        }
        villager.getLookControl().setLookAt(chest.getX() + 0.5, chest.getY() + 0.5, chest.getZ() + 0.5);
        if (!WorkNav.inReach(villager, chest)) {
            if (villager.getNavigation().isDone()) {
                WorkNav.moveTo(villager, chest, JobTuning.WORK_SPEED);
            }
            return;
        }
        if (eatTimer < 0) {
            ItemStack food = ContainerHelper.extractOneFood(villager.level(), chest);
            if (food.isEmpty()) {
                chest = findSupply(JobAccess.getOrNone(villager));
                return;
            }
            FoodProperties props = food.get(DataComponents.FOOD);
            pendingEnergy = (props != null ? props.nutrition() : 1) * JobTuning.FOOD_ENERGY_FACTOR;
            eatTimer = JobTuning.EAT_DURATION_TICKS;
            villager.playSound(SoundEvents.GENERIC_EAT.value(), 0.8F, 1.0F);
        } else if (--eatTimer <= 0) {
            JobAccess.update(villager, d -> d.withEnergy(d.energy() + pendingEnergy));
            eatTimer = -1;
        }
    }

    @Override
    public void stop() {
        villager.getNavigation().stop();
        eatTimer = -1;
        chest = null;
        if (JobAccess.getOrNone(villager).status() == WorkerStatus.EATING) {
            JobAccess.update(villager, d -> d.withStatus(WorkerStatus.IDLE));
        }
    }

    @Nullable
    private BlockPos findSupply(VillagerJobData data) {
        for (BlockPos pos : data.supplyChests()) {
            if (ContainerHelper.hasFood(villager.level(), pos)) {
                return pos;
            }
        }
        return null;
    }
}
