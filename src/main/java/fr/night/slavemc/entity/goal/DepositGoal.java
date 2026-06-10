package fr.night.slavemc.entity.goal;

import fr.night.slavemc.entity.ai.ContainerHelper;
import fr.night.slavemc.entity.ai.JobAccess;
import fr.night.slavemc.entity.ai.JobTuning;
import fr.night.slavemc.entity.ai.WorkNav;
import fr.night.slavemc.entity.data.VillagerJobData;
import fr.night.slavemc.entity.data.WorkerInventory;
import fr.night.slavemc.entity.data.WorkerStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * Quand l'inventaire interne est plein (ou périodiquement), l'ouvrier va vider
 * sa récolte dans un coffre de dépôt.
 */
public class DepositGoal extends Goal {
    private final Villager villager;
    @Nullable
    private BlockPos chest;

    public DepositGoal(Villager villager) {
        this.villager = villager;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        VillagerJobData data = JobAccess.get(villager);
        if (data == null || !data.isWorker() || JobAccess.inv(villager).isEmpty()) {
            return false;
        }
        // On dépose quand l'inventaire est bien rempli, ou s'il reste des déchets et qu'on est inactif.
        boolean full = JobAccess.inv(villager).occupied() >= JobTuning.DEPOSIT_THRESHOLD_SLOTS;
        if (!full && data.taskType() != fr.night.slavemc.entity.data.WorkTaskType.NONE && data.energy() > 0) {
            return false; // continue à travailler tant qu'il y a de la place
        }
        chest = findDeposit(data);
        return chest != null;
    }

    @Override
    public boolean canContinueToUse() {
        return chest != null && !JobAccess.inv(villager).isEmpty();
    }

    @Override
    public void start() {
        JobAccess.update(villager, d -> d.withStatus(WorkerStatus.DEPOSITING));
        if (chest != null) {
            WorkNav.moveTo(villager, chest, JobTuning.WORK_SPEED);
        }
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
        WorkerInventory inv = JobAccess.inv(villager);
        List<ItemStack> leftovers = new ArrayList<>();
        for (ItemStack s : inv.items()) {
            if (s.isEmpty()) {
                continue;
            }
            ItemStack copy = s.copy();
            ContainerHelper.insert(villager.level(), chest, copy);
            if (!copy.isEmpty()) {
                leftovers.add(copy);
            }
        }
        JobAccess.setInv(villager, new WorkerInventory(leftovers));
        if (!leftovers.isEmpty()) {
            // coffre plein : tenter un autre coffre, sinon abandonner ce tick
            BlockPos next = findDeposit(JobAccess.getOrNone(villager));
            if (next == null || next.equals(chest)) {
                JobAccess.update(villager, d -> d.withStatus(WorkerStatus.DEPOSIT_FULL));
                chest = null;
            } else {
                chest = next;
            }
        }
    }

    @Override
    public void stop() {
        villager.getNavigation().stop();
        chest = null;
    }

    @Nullable
    private BlockPos findDeposit(VillagerJobData data) {
        ItemStack sample = JobAccess.inv(villager).items().stream()
                .filter(s -> !s.isEmpty()).findFirst().orElse(ItemStack.EMPTY);
        for (BlockPos pos : data.depositChests()) {
            if (ContainerHelper.isContainer(villager.level(), pos)
                    && (sample.isEmpty() || ContainerHelper.hasSpace(villager.level(), pos, sample))) {
                return pos;
            }
        }
        return null;
    }
}
