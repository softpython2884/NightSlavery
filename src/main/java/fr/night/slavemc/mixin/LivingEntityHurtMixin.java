package fr.night.slavemc.mixin;

import fr.night.slavemc.ko.KoManager;
import fr.night.slavemc.registry.ModGameRules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * K.O. au lieu de la mort : si un coup TUERAIT un joueur (gamerule slavemcKoOnLethal),
 * on annule les dégâts, on plancher la vie à 1 et on le met à terre.
 * La vie n'atteint jamais 0 → die() n'est jamais appelé, pas de drops, pas d'écran de mort.
 *
 * VERIFY(1.21.11) : le point d'entrée des dégâts serveur est hurtServer(ServerLevel,
 * DamageSource, float) depuis 1.21.2 — confirmer la signature via genSources si le
 * compile échoue, et ajuster UNIQUEMENT la cible @Inject.
 *
 * Heuristique de létalité v1 : montant brut >= vie + absorption. L'armure réduisant
 * les dégâts APRÈS ce point, on peut déclencher le K.O. légèrement « trop tôt » pour
 * un joueur très blindé — acceptable (assommé plutôt que presque mort), affiné en P5+.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityHurtMixin {

    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void slavemc$koInsteadOfDeath(ServerLevel level, DamageSource source, float amount,
                                          CallbackInfoReturnable<Boolean> cir) {
        Object self = this;
        if (!(self instanceof ServerPlayer player)) {
            return;
        }
        if (!level.getGameRules().getBoolean(ModGameRules.KO_ON_LETHAL)) {
            return;
        }
        if (player.isCreative() || player.isSpectator()) {
            return;
        }
        // Dégâts qui contournent le K.O. : void, /kill — on laisse mourir.
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        boolean lethal = amount >= player.getHealth() + player.getAbsorptionAmount();
        if (!lethal) {
            return;
        }
        if (KoManager.isDowned(player)) {
            // Déjà à terre : on encaisse symboliquement, jamais mortel.
            player.setHealth(Math.max(1.0F, player.getHealth() - amount * 0.25F));
            if (player.getHealth() < 1.0F) {
                player.setHealth(1.0F);
            }
            cir.setReturnValue(false);
            return;
        }
        player.setHealth(1.0F);
        java.util.UUID attacker = source.getEntity() != null ? source.getEntity().getUUID() : null;
        KoManager.knockDown(player, attacker);
        cir.setReturnValue(true); // le « coup » a porté (sons/knockback gérés par knockDown)
    }
}
