package fr.night.slavemc.client;

import com.mojang.blaze3d.platform.InputConstants;
import fr.night.slavemc.client.hud.KoOverlay;
import fr.night.slavemc.client.render.BouletLayer;
import fr.night.slavemc.client.screen.SlaveMarketScreen;
import fr.night.slavemc.net.payload.CarryC2SPayload;
import fr.night.slavemc.registry.ModBlocks;
import fr.night.slavemc.registry.ModMenus;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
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
        // Cage : rendu cutout (barreaux ajourés) — le render_type dans le modèle ne
        // marche pas en 1.21.11, on passe par l'API Fabric.
        BlockRenderLayerMap.putBlock(ModBlocks.CAGE, ChunkSectionLayer.CUTOUT);

        // Boulet visible à la cheville de l'esclave (calque sur le renderer joueur).
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register(
                (entityType, entityRenderer, registrationHelper, context) -> {
                    if (entityRenderer instanceof AvatarRenderer) {
                        @SuppressWarnings("unchecked")
                        RenderLayerParent<AvatarRenderState, PlayerModel> parent =
                                (RenderLayerParent<AvatarRenderState, PlayerModel>) entityRenderer;
                        registrationHelper.register(new BouletLayer(parent));
                    }
                });

        // Ctrl + clic droit sur un joueur → portage (bascule). Revalidé serveur.
        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClientSide() && hand == InteractionHand.MAIN_HAND
                    && entity instanceof Player && isControlDown()
                    && ClientPlayNetworking.canSend(CarryC2SPayload.TYPE)) {
                long now = world.getGameTime();
                if (now - lastCarrySend >= 10L) { // anti-répétition (bouton maintenu / double-fire)
                    lastCarrySend = now;
                    ClientPlayNetworking.send(new CarryC2SPayload(entity.getId()));
                }
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
    }

    private static long lastCarrySend = -100L;

    private static boolean isControlDown() {
        var window = Minecraft.getInstance().getWindow();
        return InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_CONTROL)
                || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_CONTROL);
    }
}
