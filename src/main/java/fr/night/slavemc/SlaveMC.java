package fr.night.slavemc;

import fr.night.slavemc.capture.CapturePipeline;
import fr.night.slavemc.event.InteractionBlockers;
import fr.night.slavemc.ko.KoServerEvents;
import fr.night.slavemc.registry.ModAttachments;
import fr.night.slavemc.registry.ModBlocks;
import fr.night.slavemc.registry.ModCommands;
import fr.night.slavemc.registry.ModComponents;
import fr.night.slavemc.registry.ModGameRules;
import fr.night.slavemc.registry.ModItemGroup;
import fr.night.slavemc.registry.ModItems;
import fr.night.slavemc.registry.ModPayloads;
import fr.night.slavemc.restraint.EquipmentGuard;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Point d'entrée principal de SlaveMC.
 * L'ordre d'initialisation est strict (voir docs/ARCHITECTURE.md §1.3 du dépôt) :
 * components → effects → sounds → blocks → block entities → items → item group
 * → menus → attachments → payloads → gamerules → events/commands → tick dispatcher.
 * Les modules sont branchés ici au fil des phases (P1…P20).
 */
public class SlaveMC implements ModInitializer {
    public static final String MOD_ID = "slavemc";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    /** Helper central : Identifier "slavemc:<path>". (1.21.11 : ResourceLocation a été renommé Identifier.) */
    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        LOGGER.info("[SlaveMC] Initialisation…");

        // P2 — composants & données (avant les blocs/items qui peuvent s'y référer)
        ModComponents.init();
        ModAttachments.init();
        ModGameRules.init();

        // P4 — blocs (avant les items : l'onglet créatif référence le BlockItem de la cage)
        ModBlocks.init();
        // rev1.1 — BlockEntities (après les blocs)
        fr.night.slavemc.registry.ModBlockEntities.init();

        // P1 — items de base
        ModItems.init();
        ModItemGroup.init();

        // P15 — menus à conteneur
        fr.night.slavemc.registry.ModMenus.init();

        // P3 — réseau
        ModPayloads.init();

        // P2 — commandes
        ModCommands.init();

        // P3 — événements serveur (K.O., bloqueurs d'actions)
        KoServerEvents.register();
        InteractionBlockers.register();

        // P4 — capture + garde-fou d'équipement
        CapturePipeline.register();
        ServerTickEvents.END_SERVER_TICK.register(EquipmentGuard::tick);
        // rev1.1 — discipline graduée si un esclave désobéit à son ordre (au pied / reste ici)
        ServerTickEvents.END_SERVER_TICK.register(fr.night.slavemc.restraint.OrderEnforcer::tick);
        // rev1.1 — le gros boulet (fers renforcés) fait couler le captif dans l'eau
        ServerTickEvents.END_SERVER_TICK.register(EquipmentGuard::waterSinkTick);
        // rev1.1 — portage d'un joueur K.O. (Ctrl+clic droit)
        fr.night.slavemc.capture.CarryManager.register();
        // rev1.1 — capture des villageois (matraque → chaînes → boulet ; émeraudes → garde)
        fr.night.slavemc.capture.VillagerCapture.register();
        // rev1.1 — sortir un captif de sa cage en clic-droit dessus
        fr.night.slavemc.block.CageLogic.register();

        // P6 — suivi forcé (file indienne) + laisse-retour d'ancre
        fr.night.slavemc.restraint.ChainService.register();

        // P8 — connexion/déconnexion des captifs (punition + re-synchro)
        fr.night.slavemc.event.ConnectionEvents.register();

        // P9 — objectifs & piste de liberté
        fr.night.slavemc.event.ObjectiveTracker.register();

        // P11 — équipement des gardes (clic droit)
        fr.night.slavemc.entity.GuardInteractions.register();

        LOGGER.info("[SlaveMC] Prêt. Les chaînes attendent.");
    }
}
