package fr.night.slavemc.command;

import com.mojang.brigadier.CommandDispatcher;
import fr.night.slavemc.restraint.ChainService;
import fr.night.slavemc.state.CaptiveStateManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Comparator;
import java.util.Optional;

/**
 * /chaine — attache/détache le plus proche de SES esclaves (≤ 6 blocs).
 * Équivalent commande de la Chaîne en fer.
 */
public final class ChainCommand {
    private ChainCommand() {
    }

    private static final double RANGE = 6.0D;

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("chaine")
                .executes(ctx -> {
                    ServerPlayer owner = ctx.getSource().getPlayerOrException();
                    Optional<ServerPlayer> nearest = owner.level().players().stream()
                            .filter(p -> p instanceof ServerPlayer)
                            .map(p -> (ServerPlayer) p)
                            .filter(p -> p != owner)
                            .filter(p -> p.distanceTo(owner) <= RANGE)
                            .filter(p -> CaptiveStateManager.isEnslaved(p)
                                    && CaptiveStateManager.isOwnedBy(p, owner))
                            .min(Comparator.comparingDouble(p -> p.distanceToSqr(owner)));
                    if (nearest.isEmpty()) {
                        ctx.getSource().sendFailure(Component.translatable("slavemc.message.no_captive_nearby"));
                        return 0;
                    }
                    ChainService.toggleChain(owner, nearest.get());
                    return 1;
                }));
    }
}
