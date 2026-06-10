package fr.night.slavemc.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Accès aux sélecteurs de Goals (protégés, déclarés dans Mob). Tout Mob — donc
 * tout Villager — implémente cette interface au runtime, ce qui permet au
 * VillagerMixin d'ajouter nos Goals sans @Shadow d'un champ hérité (qui échoue
 * car non déclaré directement dans Villager).
 */
@Mixin(Mob.class)
public interface MobGoalsAccessor {
    @Accessor("goalSelector")
    GoalSelector slavemc$goalSelector();

    @Accessor("targetSelector")
    GoalSelector slavemc$targetSelector();
}
