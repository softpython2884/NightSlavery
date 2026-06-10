package fr.night.slavemc.entity;

import fr.night.slavemc.entity.ai.ContainerHelper;
import fr.night.slavemc.entity.ai.JobAccess;
import fr.night.slavemc.entity.ai.JobTuning;
import fr.night.slavemc.entity.data.PrisonMode;
import fr.night.slavemc.entity.data.VillagerJobData;
import fr.night.slavemc.item.WantedPosterItem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

import java.util.Optional;

/**
 * Génération de valeur d'un prisonnier au fil du temps (appelée chaque tick par
 * le VillagerMixin tant qu'il est emprisonné). Mode PATATES (nourriture) ou
 * AVIS DE RECHERCHE (niveau croissant, revendable au marché). Dépose dans le
 * coffre de sortie désigné, sinon laisse tomber au sol.
 */
public final class PrisonerProduction {
    private PrisonerProduction() {
    }

    public static void tick(Villager villager, VillagerJobData data, ServerLevel level) {
        int progress = data.prisonerProgress() + 1;
        int tier = data.posterTier();
        boolean posters = data.prisonMode() == PrisonMode.POSTERS;

        if (posters && progress % JobTuning.POSTER_TIER_INTERVAL_TICKS == 0 && tier < JobTuning.POSTER_MAX_TIER) {
            tier++;
        }

        ItemStack output = null;
        if (!posters && progress % JobTuning.POTATO_INTERVAL_TICKS == 0) {
            output = new ItemStack(Items.POTATO, 2);
        } else if (posters && progress % JobTuning.POSTER_INTERVAL_TICKS == 0) {
            output = WantedPosterItem.make(tier, villager.getName().getString());
        }

        JobAccess.set(villager, data.withPrisonerProgress(progress).withPosterTier(tier));

        if (output != null) {
            deliver(villager, data, level, output);
        }
    }

    private static void deliver(Villager villager, VillagerJobData data, ServerLevel level, ItemStack output) {
        Optional<BlockPos> outPos = data.prisonOutputPos();
        if (outPos.isPresent() && ContainerHelper.insert(level, outPos.get(), output)) {
            return;
        }
        if (!output.isEmpty()) {
            Block.popResource(level, villager.blockPosition(), output);
        }
    }
}
