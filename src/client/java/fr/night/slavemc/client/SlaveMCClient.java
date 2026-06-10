package fr.night.slavemc.client;

import com.mojang.blaze3d.platform.InputConstants;
import fr.night.slavemc.client.armor.VillagerArmorLayer;
import fr.night.slavemc.client.hud.KoOverlay;
import fr.night.slavemc.client.screen.SlaveMarketScreen;
import fr.night.slavemc.net.payload.CarryC2SPayload;
import fr.night.slavemc.registry.ModMenus;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;

/**
 * Point d'entrée client.
 * P3 : réseau client + overlay K.O. + relevage à la touche saut.
 * (P7 : écrans du sceptre ; P9 : overlay d'évasion ; …)
 */
public class SlaveMCClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientNetworking.init();
        KoOverlay.register();
        KoClientInput.register();
        MenuScreens.register(ModMenus.SLAVE_MARKET, SlaveMarketScreen::new);

        // Calque d'armure sur les villageois captifs (rendu de l'équipement).
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register(
                (entityType, entityRenderer, registrationHelper, context) -> {
                    if (entityRenderer instanceof VillagerRenderer) {
                        @SuppressWarnings("unchecked")
                        RenderLayerParent<VillagerRenderState, VillagerModel> parent =
                                (RenderLayerParent<VillagerRenderState, VillagerModel>) entityRenderer;
                        registrationHelper.register(new VillagerArmorLayer(
                                parent, context.getModelSet(), context.getEquipmentRenderer()));
                    }
                });

        // Ctrl + clic droit sur un joueur → portage (bascule). Revalidé serveur.
        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClientSide() && hand == InteractionHand.MAIN_HAND
                    && entity instanceof Player && isControlDown()
                    && ClientPlayNetworking.canSend(CarryC2SPayload.TYPE)) {
                ClientPlayNetworking.send(new CarryC2SPayload(entity.getId()));
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
    }

    private static boolean isControlDown() {
        var window = Minecraft.getInstance().getWindow();
        return InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_CONTROL)
                || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_CONTROL);
    }
}
