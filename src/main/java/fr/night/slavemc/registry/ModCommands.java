package fr.night.slavemc.registry;

import fr.night.slavemc.command.ChainCommand;
import fr.night.slavemc.command.SlaveCommand;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

/** Enregistrement Brigadier de toutes les commandes du mod. */
public final class ModCommands {
    private ModCommands() {
    }

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            SlaveCommand.register(dispatcher);
            ChainCommand.register(dispatcher);
        });
    }
}
