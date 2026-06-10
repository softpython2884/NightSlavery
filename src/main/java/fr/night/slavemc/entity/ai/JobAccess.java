package fr.night.slavemc.entity.ai;

import fr.night.slavemc.entity.data.JobRole;
import fr.night.slavemc.entity.data.VillagerJobData;
import fr.night.slavemc.entity.data.WorkerInventory;
import fr.night.slavemc.registry.ModAttachments;
import net.minecraft.world.entity.npc.villager.Villager;
import org.jetbrains.annotations.Nullable;

import java.util.function.UnaryOperator;

/**
 * Façade de lecture/écriture du « job » d'un villageois. Accès NULLABLE volontaire :
 * un villageois libre n'a pas l'attachment (on n'en crée jamais pour rien).
 */
public final class JobAccess {
    private JobAccess() {
    }

    @Nullable
    public static VillagerJobData get(Villager villager) {
        return villager.getAttached(ModAttachments.VILLAGER_JOB);
    }

    public static VillagerJobData getOrNone(Villager villager) {
        VillagerJobData data = get(villager);
        return data != null ? data : VillagerJobData.NONE;
    }

    public static void set(Villager villager, VillagerJobData data) {
        villager.setAttached(ModAttachments.VILLAGER_JOB, data);
    }

    public static VillagerJobData update(Villager villager, UnaryOperator<VillagerJobData> op) {
        VillagerJobData updated = op.apply(getOrNone(villager));
        set(villager, updated);
        return updated;
    }

    /** Un villageois est « managé » dès qu'il a un rôle (worker/guard/prisoner). */
    public static boolean isManaged(Villager villager) {
        VillagerJobData data = get(villager);
        return data != null && data.isManaged();
    }

    public static JobRole role(Villager villager) {
        VillagerJobData data = get(villager);
        return data != null ? data.role() : JobRole.NONE;
    }

    // --- Inventaire interne de l'ouvrier ---
    public static WorkerInventory inv(Villager villager) {
        return villager.getAttachedOrCreate(ModAttachments.WORKER_INV);
    }

    public static void setInv(Villager villager, WorkerInventory inventory) {
        villager.setAttached(ModAttachments.WORKER_INV, inventory);
    }
}
