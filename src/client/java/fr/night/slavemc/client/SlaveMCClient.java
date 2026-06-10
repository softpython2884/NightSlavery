package fr.night.slavemc.client;

import fr.night.slavemc.client.hud.KoOverlay;
import fr.night.slavemc.client.screen.SlaveMarketScreen;
import fr.night.slavemc.registry.ModMenus;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.gui.screens.MenuScreens;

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
    }
}
