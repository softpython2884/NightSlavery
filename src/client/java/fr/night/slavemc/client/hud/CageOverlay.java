package fr.night.slavemc.client.hud;

import fr.night.slavemc.client.ClientState;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;

/**
 * Overlay « vous êtes en cage » : voile sombre + barreaux verticaux/horizontal
 * dessinés par-dessus l'écran (façon citrouille), tant que le joueur est enfermé.
 */
public final class CageOverlay {
    private CageOverlay() {
    }

    public static void register() {
        HudRenderCallback.EVENT.register((guiGraphics, deltaTracker) -> {
            if (!ClientState.caged) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null || mc.player.isDeadOrDying()) {
                return;
            }
            if (mc.level.getGameTime() >= ClientState.cagedUntil) {
                ClientState.caged = false; // plus de signal serveur (cage disparue) → on coupe
                return;
            }
            int w = guiGraphics.guiWidth();
            int h = guiGraphics.guiHeight();
            guiGraphics.fill(0, 0, w, h, 0x46000000); // léger voile
            int barW = Math.max(7, w / 60);
            int bars = 4;
            for (int i = 1; i <= bars; i++) {
                int x = (int) (w * ((double) i / (bars + 1))) - barW / 2;
                guiGraphics.fill(x, 0, x + barW, h, 0xCC14161B);
                guiGraphics.fill(x, 0, x + 1, h, 0x77555a64); // reflet
            }
            guiGraphics.fill(0, h / 2 - barW / 2, w, h / 2 + barW / 2, 0xCC14161B); // barre horizontale
        });
    }
}
