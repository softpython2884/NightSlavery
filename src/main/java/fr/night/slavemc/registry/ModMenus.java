package fr.night.slavemc.registry;

import fr.night.slavemc.SlaveMC;
import fr.night.slavemc.menu.SlaveMarketMenu;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;

/** Registre des MenuType à conteneur (slots d'items). */
public final class ModMenus {
    private ModMenus() {
    }

    public static final MenuType<SlaveMarketMenu> SLAVE_MARKET =
            Registry.register(BuiltInRegistries.MENU, SlaveMC.id("slave_market"),
                    new MenuType<>(SlaveMarketMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static void init() {
        // Chargement de classe = enregistrement.
    }
}
