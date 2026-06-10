package fr.night.slavemc.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.night.slavemc.SlaveMC;
import fr.night.slavemc.registry.ModItems;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;

/**
 * Affiche un petit BOULET (boule de fer) qui pend à la cheville droite d'un
 * esclave portant les fers. Le client le sait via le slot bottes (synchronisé) :
 * pas de sync custom. Rendu blindé (try/catch → jamais de crash).
 * NON testable en headless — à ajuster en jeu (position/échelle).
 */
public class BouletLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier TEXTURE = SlaveMC.id("textures/entity/boulet.png");
    private final Model.Simple model;

    public BouletLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("ball",
                CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -3.0F, -3.0F, 6, 6, 6),
                PartPose.ZERO);
        this.model = new Model.Simple(LayerDefinition.create(mesh, 32, 32).bakeRoot(),
                RenderTypes::entityCutoutNoCull);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state,
                       float yRot, float xRot) {
        try {
            if (state.feetEquipment == null || !state.feetEquipment.is(ModItems.FOOT_SHACKLES)) {
                return;
            }
            pose.pushPose();
            getParentModel().rightLeg.translateAndRotate(pose); // suit la jambe droite (animation)
            pose.translate(0.0F, 0.72F, 0.10F);                 // descend à la cheville, pend un peu derrière
            pose.scale(0.55F, 0.55F, 0.55F);
            collector.submitModel(model, Unit.INSTANCE, pose,
                    RenderTypes.entityCutoutNoCull(TEXTURE), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF, null);
            pose.popPose();
        } catch (Throwable ignored) {
            // blindé : un souci de rendu n'affiche pas le boulet, ne crashe jamais
        }
    }
}
