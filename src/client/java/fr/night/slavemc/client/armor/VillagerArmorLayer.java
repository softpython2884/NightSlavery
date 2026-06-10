package fr.night.slavemc.client.armor;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;

/**
 * Calque de rendu : dessine l'armure équipée sur le model villageois (captifs).
 * Réutilise le model d'armure « zombie villageois » (silhouette proche) et le
 * EquipmentLayerRenderer vanilla. TOUT est enveloppé dans un try/catch : un souci
 * de rendu n'affiche simplement pas l'armure, il ne fait JAMAIS planter le client.
 */
@SuppressWarnings({"rawtypes", "unchecked"})
public class VillagerArmorLayer extends RenderLayer<VillagerRenderState, VillagerModel> {
    private final ArmorModelSet<HumanoidModel> models;
    private final EquipmentLayerRenderer equipmentRenderer;
    private final HumanoidRenderState scratch = new HumanoidRenderState();

    public VillagerArmorLayer(RenderLayerParent<VillagerRenderState, VillagerModel> parent,
                              EntityModelSet modelSet, EquipmentLayerRenderer equipmentRenderer) {
        super(parent);
        this.models = ArmorModelSet.bake(ModelLayers.ZOMBIE_VILLAGER_ARMOR, modelSet, HumanoidModel::new);
        this.equipmentRenderer = equipmentRenderer;
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, VillagerRenderState state,
                       float yRot, float xRot) {
        try {
            if (!(state instanceof SlaveArmoredState armored)) {
                return;
            }
            scratch.walkAnimationPos = state.walkAnimationPos;
            scratch.walkAnimationSpeed = state.walkAnimationSpeed;
            scratch.bodyRot = state.bodyRot;
            scratch.yRot = state.yRot;
            scratch.xRot = state.xRot;
            scratch.isBaby = state.isBaby;
            renderPiece(pose, collector, light, EquipmentSlot.HEAD, armored.slavemc$headArmor());
            renderPiece(pose, collector, light, EquipmentSlot.CHEST, armored.slavemc$chestArmor());
            renderPiece(pose, collector, light, EquipmentSlot.LEGS, armored.slavemc$legsArmor());
            renderPiece(pose, collector, light, EquipmentSlot.FEET, armored.slavemc$feetArmor());
        } catch (Throwable ignored) {
            // blindé : jamais de crash de rendu
        }
    }

    private void renderPiece(PoseStack pose, SubmitNodeCollector collector, int light,
                             EquipmentSlot slot, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        if (equippable == null || equippable.assetId().isEmpty()) {
            return;
        }
        HumanoidModel model = models.get(slot);
        if (model == null) {
            return;
        }
        setPartVisibility(model, slot);
        model.setupAnim(scratch);
        EquipmentClientInfo.LayerType layerType = slot == EquipmentSlot.LEGS
                ? EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS
                : EquipmentClientInfo.LayerType.HUMANOID;
        equipmentRenderer.renderLayers(layerType, equippable.assetId().get(), model, scratch, stack,
                pose, collector, light, OverlayTexture.NO_OVERLAY);
    }

    private static void setPartVisibility(HumanoidModel model, EquipmentSlot slot) {
        model.setAllVisible(false);
        switch (slot) {
            case HEAD -> {
                model.head.visible = true;
                model.hat.visible = true;
            }
            case CHEST -> {
                model.body.visible = true;
                model.rightArm.visible = true;
                model.leftArm.visible = true;
            }
            case LEGS -> {
                model.body.visible = true;
                model.rightLeg.visible = true;
                model.leftLeg.visible = true;
            }
            case FEET -> {
                model.rightLeg.visible = true;
                model.leftLeg.visible = true;
            }
            default -> {
            }
        }
    }
}
