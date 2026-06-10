package fr.night.slavemc.client;

import fr.night.slavemc.client.hud.KoOverlay;
import net.fabricmc.api.ClientModInitializer;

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
    }
}
