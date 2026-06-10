package fr.night.slavemc.client.hud;

import fr.night.slavemc.client.ClientState;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Overlay « VOUS ÊTES À TERRE » + compte à rebours / invite de relevage.
 * VERIFY(1.21.11) : HudRenderCallback est l'API historique ; si elle a été retirée
 * au profit de HudLayerRegistrationCallback dans cette version de Fabric API,
 * adapter UNIQUEMENT register() (le corps de render reste identique).
 */
public final class KoOverlay {
    private KoOverlay() {
    }

    public static void register() {
        HudRenderCallback.EVENT.register((guiGraphics, deltaTracker) -> {
            if (!ClientState.koDowned) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) {
                return;
            }
            // Mort en étant K.O. : on coupe l'overlay (sinon il reste affiché après le respawn).
            if (mc.player.isDeadOrDying()) {
                ClientState.koDowned = false;
                return;
            }
            int width = guiGraphics.guiWidth();
            int height = guiGraphics.guiHeight();

            // Voile sombre translucide
            guiGraphics.fill(0, 0, width, height, 0x66200000);

            // Titre
            Component title = Component.translatable("slavemc.overlay.ko.title");
            guiGraphics.drawCenteredString(mc.font, title, width / 2, height / 2 - 20, 0xFFFF5555);

            // Sous-texte : compte à rebours OU invite à se relever
            long now = mc.level.getGameTime();
            Component subtitle;
            if (now < ClientState.koRecoverAtTick) {
                long seconds = Math.max(0L, (ClientState.koRecoverAtTick - now) / 20L + 1L);
                subtitle = Component.translatable("slavemc.overlay.ko.wait", seconds);
            } else {
                subtitle = Component.translatable("slavemc.overlay.ko.recover",
                        mc.options.keyJump.getTranslatedKeyMessage());
            }
            guiGraphics.drawCenteredString(mc.font, subtitle, width / 2, height / 2 - 5, 0xFFFFFFFF);
        });
    }
}
