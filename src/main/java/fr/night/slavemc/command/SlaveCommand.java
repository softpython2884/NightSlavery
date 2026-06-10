package fr.night.slavemc.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.night.slavemc.persistence.CaptiveRef;
import fr.night.slavemc.persistence.SlaveRegistryState;
import fr.night.slavemc.state.CaptiveData;
import fr.night.slavemc.state.CaptiveStateManager;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/**
 * /slave — commandes d'administration et de debug.
 *   /slave info [cible]          : dump de l'état captif (tout le monde pour soi, OP pour autrui)
 *   /slave list                  : liste ses propres captifs (registre monde)
 *   /slave debug enslave <cible> : asservit la cible à l'exécutant (OP, raccourci de test)
 *   /slave debug imprison <cible>: emprisonne la cible (OP)
 *   /slave debug free <cible>    : libère la cible (OP)
 */
public final class SlaveCommand {
    private SlaveCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("slave")
                .then(Commands.literal("info")
                        .executes(ctx -> info(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("cible", EntityArgument.player())
                                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .executes(ctx -> info(ctx.getSource(), EntityArgument.getPlayer(ctx, "cible")))))
                .then(Commands.literal("list")
                        .executes(SlaveCommand::list))
                .then(Commands.literal("debug")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("enslave")
                                .then(Commands.argument("cible", EntityArgument.player())
                                        .executes(ctx -> debugEnslave(ctx))))
                        .then(Commands.literal("imprison")
                                .then(Commands.argument("cible", EntityArgument.player())
                                        .executes(ctx -> debugImprison(ctx))))
                        .then(Commands.literal("free")
                                .then(Commands.argument("cible", EntityArgument.player())
                                        .executes(ctx -> debugFree(ctx))))));
    }

    private static int info(CommandSourceStack source, ServerPlayer target) {
        CaptiveData data = CaptiveStateManager.get(target);
        source.sendSuccess(() -> Component.literal("— État de " + target.getName().getString() + " —")
                .withStyle(ChatFormatting.GOLD), false);
        source.sendSuccess(() -> line("État", data.state().name()), false);
        source.sendSuccess(() -> line("Propriétaire", data.owner().map(Object::toString).orElse("aucun")), false);
        source.sendSuccess(() -> line("Ancre", data.anchor()
                .map(a -> a.center().toShortString() + " (r=" + a.radius() + ", " + a.dimension().identifier() + ")")
                .orElse("aucune")), false);
        source.sendSuccess(() -> line("Distance max", String.valueOf(data.maxDistance())), false);
        source.sendSuccess(() -> line("Drapeaux", "armes=" + data.flags().weaponsAllowed()
                + " boulet=" + data.flags().bouletOn()
                + " épéeBloquée=" + data.flags().swordBlockOn()
                + " itemsBloqués=" + data.flags().itemsDisabled()
                + " enchaîné=" + data.flags().chainedToOwner()), false);
        source.sendSuccess(() -> line("Objectifs", data.objectives().isEmpty() ? "aucun"
                : data.objectives().size() + " (liberté " + data.freedomProgress() + "/100)"), false);
        source.sendSuccess(() -> line("Évasion", data.escapeProgress() + "/100"), false);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        SlaveRegistryState registry = SlaveRegistryState.get(ctx.getSource().getServer());
        List<CaptiveRef> captives = registry.getCaptivesOf(player.getUUID());
        if (captives.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal("Vous ne possédez aucun captif.")
                    .withStyle(ChatFormatting.GRAY), false);
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Vos captifs (" + captives.size() + ") :")
                .withStyle(ChatFormatting.GOLD), false);
        for (CaptiveRef ref : captives) {
            ctx.getSource().sendSuccess(() -> Component.literal(" • " + ref.lastName()
                    + (ref.isPlayer() ? " (joueur)" : " (villageois)")).withStyle(ChatFormatting.YELLOW), false);
        }
        return captives.size();
    }

    private static int debugEnslave(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "cible");
        ServerPlayer owner = ctx.getSource().getPlayerOrException();
        CaptiveStateManager.enslave(target, owner.getUUID());
        ctx.getSource().sendSuccess(() -> Component.literal(target.getName().getString()
                + " asservi (debug).").withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int debugImprison(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "cible");
        ServerPlayer owner = ctx.getSource().getPlayerOrException();
        CaptiveStateManager.imprison(target, owner.getUUID());
        ctx.getSource().sendSuccess(() -> Component.literal(target.getName().getString()
                + " emprisonné (debug).").withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int debugFree(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "cible");
        CaptiveStateManager.free(target);
        ctx.getSource().sendSuccess(() -> Component.literal(target.getName().getString()
                + " libéré (debug).").withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static Component line(String label, String value) {
        return Component.literal("  " + label + " : ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(value).withStyle(ChatFormatting.WHITE));
    }
}
