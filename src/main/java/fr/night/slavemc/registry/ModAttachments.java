package fr.night.slavemc.registry;

import fr.night.slavemc.SlaveMC;
import fr.night.slavemc.entity.data.VillagerJobData;
import fr.night.slavemc.entity.data.WorkerInventory;
import fr.night.slavemc.state.CaptiveData;
import fr.night.slavemc.state.SlaveOrder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

/**
 * Attachments persistants (Fabric Data Attachment API).
 * CAPTIVE est LE même attachment pour joueurs ET villageois — le modèle d'état
 * est littéralement partagé (docs/ARCHITECTURE.md §3).
 */
public final class ModAttachments {
    private ModAttachments() {
    }

    public static final AttachmentType<CaptiveData> CAPTIVE = AttachmentRegistry.create(
            SlaveMC.id("captive"),
            builder -> builder
                    .initializer(() -> CaptiveData.DEFAULT)
                    .persistent(CaptiveData.CODEC)
                    .copyOnDeath()
    );

    /**
     * Job du villageois — PAS d'initialiseur : un villageois libre n'a jamais
     * cet attachment (accès nullable via JobAccess).
     */
    public static final AttachmentType<VillagerJobData> VILLAGER_JOB = AttachmentRegistry.create(
            SlaveMC.id("villager_job"),
            builder -> builder.persistent(VillagerJobData.CODEC)
    );

    /** Inventaire interne d'un ouvrier (récoltes en attente de dépôt). */
    public static final AttachmentType<WorkerInventory> WORKER_INV = AttachmentRegistry.create(
            SlaveMC.id("worker_inventory"),
            builder -> builder.initializer(() -> WorkerInventory.EMPTY).persistent(WorkerInventory.CODEC)
    );

    /** Ordre courant donné à un esclave (libre / au pied / reste ici) — discipline si non respecté. */
    public static final AttachmentType<SlaveOrder> SLAVE_ORDER = AttachmentRegistry.create(
            SlaveMC.id("slave_order"),
            builder -> builder
                    .initializer(() -> SlaveOrder.FREE)
                    .persistent(SlaveOrder.CODEC)
                    .copyOnDeath()
    );

    /** Gamemode d'un joueur AVANT son emprisonnement (restauré à la libération/asservissement). */
    public static final AttachmentType<Integer> PREV_GAMEMODE = AttachmentRegistry.create(
            SlaveMC.id("prev_gamemode"),
            builder -> builder.persistent(com.mojang.serialization.Codec.INT)
    );

    public static void init() {
        // Chargement de classe = enregistrement.
    }
}
