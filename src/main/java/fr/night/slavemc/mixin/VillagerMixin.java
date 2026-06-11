package fr.night.slavemc.mixin;

import fr.night.slavemc.entity.PrisonerProduction;
import fr.night.slavemc.entity.ai.JobAccess;
import fr.night.slavemc.entity.data.VillagerJobData;
import fr.night.slavemc.entity.goal.ChopTreeGoal;
import fr.night.slavemc.entity.goal.DepositGoal;
import fr.night.slavemc.entity.goal.EatFromSupplyGoal;
import fr.night.slavemc.entity.goal.FarmGoal;
import fr.night.slavemc.entity.goal.MineGoal;
import fr.night.slavemc.entity.goal.PrisonerPaceGoal;
import fr.night.slavemc.entity.goal.ReturnToAnchorGoal;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pivot de l'IA des villageois captifs (option B).
 *
 * 1.21.11 : le villageois décide via son {@code Brain} (tické dans
 * customServerAiStep). Quand il est MANAGÉ, on ANNULE customServerAiStep — le
 * cerveau vanilla se tait — et nos {@code Goal}s (ajoutés au goalSelector, tické
 * dans Mob.serverAiStep NON annulé) prennent le relais.
 *
 * Installation PARESSEUSE des Goals au 1er tick managé (robuste vis-à-vis des
 * constructeurs multiples ; côté serveur garanti). Accès aux sélecteurs via
 * {@link MobGoalsAccessor} (les champs sont hérités de Mob).
 */
@Mixin(Villager.class)
public abstract class VillagerMixin {

    @Unique
    private boolean slavemc$goalsInstalled = false;

    @Inject(method = "customServerAiStep", at = @At("HEAD"), cancellable = true)
    private void slavemc$manage(ServerLevel level, CallbackInfo ci) {
        Villager self = (Villager) (Object) this;
        if (!JobAccess.isManaged(self)) {
            return;
        }
        if (!slavemc$goalsInstalled) {
            slavemc$installGoals(self);
            slavemc$goalsInstalled = true;
        }
        VillagerJobData data = JobAccess.getOrNone(self);
        if (data.isPrisoner()) {
            PrisonerProduction.tick(self, data, level);
        }
        ci.cancel();
    }

    @Unique
    private void slavemc$installGoals(Villager self) {
        MobGoalsAccessor selectors = (MobGoalsAccessor) (Object) self;
        // Ouvrier (P16) : manger/déposer = haute priorité ; retour à l'ancre = basse.
        selectors.slavemc$goalSelector().addGoal(1, new EatFromSupplyGoal(self));
        selectors.slavemc$goalSelector().addGoal(2, new DepositGoal(self));
        // Ordres du sceptre (au pied / reste ici) : priment sur le travail.
        selectors.slavemc$goalSelector().addGoal(3, new fr.night.slavemc.entity.goal.SlaveOrderGoal(self));
        selectors.slavemc$goalSelector().addGoal(4, new FarmGoal(self));
        selectors.slavemc$goalSelector().addGoal(4, new ChopTreeGoal(self));
        selectors.slavemc$goalSelector().addGoal(4, new MineGoal(self));
        // Prisonnier + retour à l'ancre. (Les GARDES sont délégués au mod GuardVillagers.)
        selectors.slavemc$goalSelector().addGoal(6, new PrisonerPaceGoal(self));
        selectors.slavemc$goalSelector().addGoal(7, new ReturnToAnchorGoal(self));
        // Rébellion : un ouvrier affamé trop longtemps brise ses chaînes et fuit.
        selectors.slavemc$goalSelector().addGoal(8, new fr.night.slavemc.entity.goal.RebellionGoal(self));
    }
}
