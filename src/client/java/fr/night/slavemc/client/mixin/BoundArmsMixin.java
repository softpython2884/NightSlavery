package fr.night.slavemc.client.mixin;

import fr.night.slavemc.registry.ModItems;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pose « mains liées devant » : quand un joueur tient le Bracelet d'enchaînement
 * (manacles, invisible) — donc prisonnier ou esclave en file indienne — on ramène
 * les deux bras en avant et vers le centre, après l'animation vanilla (TAIL).
 * Les esclaves LIBRES (mains vides) ne sont pas concernés.
 */
@Mixin(PlayerModel.class)
public abstract class BoundArmsMixin {

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void slavemc$boundArms(AvatarRenderState state, CallbackInfo ci) {
        if (state.leftHandItemStack == null || state.rightHandItemStack == null) {
            return;
        }
        boolean bound = state.leftHandItemStack.is(ModItems.MANACLES)
                || state.rightHandItemStack.is(ModItems.MANACLES);
        if (!bound) {
            return;
        }
        PlayerModel model = (PlayerModel) (Object) this;
        // Bras ramenés en avant (xRot) et resserrés vers le centre (zRot) → poignets devant.
        model.rightArm.xRot = -1.15F;
        model.rightArm.yRot = 0.0F;
        model.rightArm.zRot = 0.32F;
        model.leftArm.xRot = -1.15F;
        model.leftArm.yRot = 0.0F;
        model.leftArm.zRot = -0.32F;
    }
}
