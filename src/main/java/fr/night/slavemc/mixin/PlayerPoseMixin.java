package fr.night.slavemc.mixin;

import fr.night.slavemc.ko.KoManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Maintient la pose « allongé » (SWIMMING) d'un joueur K.O. :
 * 1.21.11 n'a plus de forcedPose, et updatePlayerPose() recalcule la pose
 * chaque tick — on l'annule tant que le joueur est à terre.
 */
@Mixin(Player.class)
public abstract class PlayerPoseMixin {

    @Inject(method = "updatePlayerPose", at = @At("HEAD"), cancellable = true)
    private void slavemc$forceDownedPose(CallbackInfo ci) {
        Object self = this;
        if (self instanceof ServerPlayer player && KoManager.isDowned(player)) {
            player.setPose(Pose.SWIMMING);
            ci.cancel();
        }
    }
}
