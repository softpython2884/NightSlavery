package fr.night.slavemc.mixin;

import fr.night.slavemc.ko.KoManager;
import fr.night.slavemc.registry.ModGameRules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

/**
 * K.O. au lieu de la mort. CIBLE {@code ServerPlayer.hurtServer} (et non
 * LivingEntity) : ServerPlayer OVERRIDE hurtServer, donc un mixin sur
 * LivingEntity ne s'appliquait jamais aux joueurs — d'où le bug « un coup d'épée
 * tue un joueur K.O. ».
 *
 *  - Coup MORTEL sur un joueur debout (gamerule ko_on_lethal) → sursis : vie=1,
 *    mise à terre (K.O.), au lieu de mourir.
 *  - Joueur DÉJÀ à terre → VULNÉRABLE : les coups s'appliquent normalement, il
 *    peut être achevé (un zombie l'achève, une chute le tue). Pas de protection.
 *  - Chute mortelle + coup CATASTROPHIQUE (≥ 2× la vie) → mort directe, pas de K.O.
 *  - /kill, vide, etc. (BYPASSES_INVULNERABILITY) restent mortels.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerHurtMixin {

    /** Au-delà de ce multiple de la vie effective, le coup est « catastrophique » → mort directe. */
    private static final float OVERKILL_FACTOR = 2.0F;

    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void slavemc$koInsteadOfDeath(ServerLevel level, DamageSource source, float amount,
                                          CallbackInfoReturnable<Boolean> cir) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (player.isCreative() || player.isSpectator()) {
            return;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return; // void / /kill : restent mortels
        }
        // Un joueur déjà à terre est vulnérable : on laisse les dégâts s'appliquer
        // (il peut être achevé). C'est voulu — un captif non sécurisé peut mourir.
        if (KoManager.isDowned(player)) {
            return;
        }
        if (!level.getGameRules().get(ModGameRules.KO_ON_LETHAL)) {
            return; // option désactivée : voie prison→esclave à la place
        }
        float effectiveHealth = player.getHealth() + player.getAbsorptionAmount();
        if (amount < effectiveHealth) {
            return; // coup survivable : dégâts normaux
        }
        // Coup mortel sur un joueur debout : chute et coups catastrophiques tuent net.
        if (source.is(DamageTypes.FALL) || amount >= effectiveHealth * OVERKILL_FACTOR) {
            return;
        }
        // Sinon : interception → K.O. (le sursis).
        player.setHealth(1.0F);
        UUID attacker = source.getEntity() != null ? source.getEntity().getUUID() : null;
        KoManager.knockDown(player, attacker);
        cir.setReturnValue(true);
    }
}
