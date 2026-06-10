package fr.night.slavemc.mixin;

import fr.night.slavemc.ko.KoManager;
import fr.night.slavemc.registry.ModGameRules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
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
 *  - Joueur DÉJÀ à terre : ne meurt jamais d'un coup normal (vie planchée ≥1).
 *  - Sinon, si gamerule ko_on_lethal ET coup mortel : annule, vie=1, mise à terre.
 *  - /kill, vide, etc. (BYPASSES_INVULNERABILITY) restent mortels.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerHurtMixin {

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

        // Un joueur déjà K.O. ne meurt pas d'un coup ordinaire.
        if (KoManager.isDowned(player)) {
            float floored = Math.max(1.0F, player.getHealth() - amount * 0.25F);
            player.setHealth(floored);
            cir.setReturnValue(false);
            return;
        }

        if (!level.getGameRules().get(ModGameRules.KO_ON_LETHAL)) {
            return; // option désactivée : voie prison→esclave à la place
        }
        boolean lethal = amount >= player.getHealth() + player.getAbsorptionAmount();
        if (!lethal) {
            return;
        }
        player.setHealth(1.0F);
        UUID attacker = source.getEntity() != null ? source.getEntity().getUUID() : null;
        KoManager.knockDown(player, attacker);
        cir.setReturnValue(true);
    }
}
