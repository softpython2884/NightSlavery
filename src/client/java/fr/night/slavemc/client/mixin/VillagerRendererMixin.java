package fr.night.slavemc.client.mixin;

import fr.night.slavemc.client.armor.SlaveArmoredState;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Copie l'armure équipée du villageois dans le render-state, pour le calque d'armure. */
@Mixin(VillagerRenderer.class)
public class VillagerRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/npc/villager/Villager;"
            + "Lnet/minecraft/client/renderer/entity/state/VillagerRenderState;F)V", at = @At("TAIL"))
    private void slavemc$captureArmor(Villager villager, VillagerRenderState state, float partialTick, CallbackInfo ci) {
        if (state instanceof SlaveArmoredState armored) {
            armored.slavemc$setArmor(
                    villager.getItemBySlot(EquipmentSlot.HEAD),
                    villager.getItemBySlot(EquipmentSlot.CHEST),
                    villager.getItemBySlot(EquipmentSlot.LEGS),
                    villager.getItemBySlot(EquipmentSlot.FEET));
        }
    }
}
