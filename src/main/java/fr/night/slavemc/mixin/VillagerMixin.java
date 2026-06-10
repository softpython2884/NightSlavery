package fr.night.slavemc.mixin;

import fr.night.slavemc.entity.ai.JobAccess;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pivot de l'IA des villageois captifs (décision d'archi : option B).
 *
 * En 1.21.11 le villageois tourne sur son {@code Brain} (peuplé par
 * registerBrainGoals, tické dans customServerAiStep). Quand le villageois est
 * MANAGÉ (worker/guard/prisoner), on ANNULE customServerAiStep : le cerveau
 * vanilla ne décide plus rien, et nos Goals ajoutés au goalSelector (tické dans
 * Mob.serverAiStep, NON annulé) deviennent autoritaires.
 *
 * Un villageois libre n'a pas l'attachment → comportement vanilla 100 % intact.
 * (Les Goals sont injectés au constructeur en P11+, gatés sur JobAccess.)
 */
@Mixin(Villager.class)
public abstract class VillagerMixin {

    @Inject(method = "customServerAiStep", at = @At("HEAD"), cancellable = true)
    private void slavemc$suspendBrainWhenManaged(ServerLevel level, CallbackInfo ci) {
        Villager self = (Villager) (Object) this;
        if (JobAccess.isManaged(self)) {
            ci.cancel();
        }
    }
}
