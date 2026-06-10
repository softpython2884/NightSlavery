package fr.night.slavemc.registry;

import fr.night.slavemc.SlaveMC;
import fr.night.slavemc.entity.data.VillagerJobData;
import fr.night.slavemc.state.CaptiveData;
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

    public static void init() {
        // Chargement de classe = enregistrement.
    }
}
