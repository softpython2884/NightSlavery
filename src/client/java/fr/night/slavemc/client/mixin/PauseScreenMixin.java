package fr.night.slavemc.client.mixin;

import fr.night.slavemc.client.ClientState;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Déterrent « bouton Quitter » : tant que le joueur est PRISONNIER, le bouton
 * « Sauvegarder et quitter » / « Se déconnecter » de l'écran pause est désactivé
 * et relabellisé. Contournable (alt+F4) — la punition à la reconnexion,
 * côté serveur, est le vrai mécanisme (ConnectionEvents).
 * Lookup défensif par clé de traduction : si Mojang renomme, le bouton
 * réapparaît simplement (pas de crash).
 */
@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin extends Screen {

    protected PauseScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void slavemc$lockQuitButton(CallbackInfo ci) {
        if (!ClientState.isImprisoned()) {
            return;
        }
        try {
            for (GuiEventListener child : this.children()) {
                if (child instanceof Button button
                        && button.getMessage().getContents() instanceof TranslatableContents contents) {
                    String key = contents.getKey();
                    if ("menu.returnToMenu".equals(key) || "menu.disconnect".equals(key)) {
                        button.active = false;
                        button.setMessage(Component.translatable("slavemc.btn.imprisoned_quit"));
                    }
                }
            }
        } catch (Exception e) {
            // Défensif : ne jamais crasher l'écran pause pour un déterrent cosmétique.
        }
    }
}
