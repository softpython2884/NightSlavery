package fr.night.slavemc.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.night.slavemc.capture.EnslavementService;
import fr.night.slavemc.entity.ai.JobAccess;
import fr.night.slavemc.entity.data.JobRole;
import fr.night.slavemc.persistence.CaptiveRef;
import fr.night.slavemc.persistence.SlaveRegistryState;
import fr.night.slavemc.registry.ModBlocks;
import fr.night.slavemc.registry.ModGameRules;
import fr.night.slavemc.state.Anchor;
import fr.night.slavemc.state.CaptiveData;
import fr.night.slavemc.state.CaptiveStateManager;
import fr.night.slavemc.state.Objective;
import fr.night.slavemc.state.ObjectiveType;
import fr.night.slavemc.state.RestraintFlags;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.Villager;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;

/**
 * /slave — administration et debug (OP niveau gamemaster sauf info/list sur soi).
 *   info [cible] · list
 *   anchor set <cible> <pos> | radius <cible> <n> | clear <cible>
 *   maxdist <cible> <n>
 *   flag <cible> armes|boulet|epee|items <bool>
 *   free <cible>
 *   debug enslave|imprison|free <cible>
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
                .then(Commands.literal("anchor")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("set")
                                .then(Commands.argument("cible", EntityArgument.player())
                                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                .executes(SlaveCommand::anchorSet))))
                        .then(Commands.literal("radius")
                                .then(Commands.argument("cible", EntityArgument.player())
                                        .then(Commands.argument("rayon", IntegerArgumentType.integer(4, 100000))
                                                .executes(SlaveCommand::anchorRadius))))
                        .then(Commands.literal("clear")
                                .then(Commands.argument("cible", EntityArgument.player())
                                        .executes(SlaveCommand::anchorClear))))
                .then(Commands.literal("maxdist")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("cible", EntityArgument.player())
                                .then(Commands.argument("distance", IntegerArgumentType.integer(4, 100000))
                                        .executes(SlaveCommand::maxDist))))
                .then(Commands.literal("flag")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("cible", EntityArgument.player())
                                .then(flagNode("armes", (f, v) -> f.withWeaponsAllowed(v)))
                                .then(flagNode("boulet", (f, v) -> f.withBouletOn(v)))
                                .then(flagNode("lourd", (f, v) -> f.withHeavyBoulet(v)))
                                .then(flagNode("items", (f, v) -> f.withItemsDisabled(v)))))
                .then(Commands.literal("free")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("cible", EntityArgument.player())
                                .executes(ctx -> {
                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "cible");
                                    EnslavementService.liberate(target,
                                            Component.translatable("slavemc.message.freed_admin"));
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            target.getName().getString() + " libéré.").withStyle(ChatFormatting.GREEN), true);
                                    return 1;
                                })))
                .then(Commands.literal("objective")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("add")
                                .then(Commands.argument("cible", EntityArgument.player())
                                        .then(Commands.literal("break")
                                                .then(Commands.argument("id", StringArgumentType.string())
                                                        .then(Commands.argument("nombre", IntegerArgumentType.integer(1, 1000000))
                                                                .executes(ctx -> objectiveAdd(ctx, ObjectiveType.BREAK_BLOCK)))))
                                        .then(Commands.literal("kill")
                                                .then(Commands.argument("id", StringArgumentType.string())
                                                        .then(Commands.argument("nombre", IntegerArgumentType.integer(1, 1000000))
                                                                .executes(ctx -> objectiveAdd(ctx, ObjectiveType.KILL_ENTITY)))))))
                        .then(Commands.literal("clear")
                                .then(Commands.argument("cible", EntityArgument.player())
                                        .executes(ctx -> {
                                            ServerPlayer target = EntityArgument.getPlayer(ctx, "cible");
                                            CaptiveStateManager.update(target, d -> d.withObjectives(List.of()));
                                            ctx.getSource().sendSuccess(() -> Component.literal(
                                                    "Objectifs de " + target.getName().getString() + " effacés.")
                                                    .withStyle(ChatFormatting.GREEN), true);
                                            return 1;
                                        }))))
                .then(Commands.literal("debug")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("enslave")
                                .then(Commands.argument("cible", EntityArgument.player())
                                        .executes(SlaveCommand::debugEnslave)))
                        .then(Commands.literal("imprison")
                                .then(Commands.argument("cible", EntityArgument.player())
                                        .executes(SlaveCommand::debugImprison)))
                        .then(Commands.literal("free")
                                .then(Commands.argument("cible", EntityArgument.player())
                                        .executes(SlaveCommand::debugFree)))
                        .then(Commands.literal("villager")
                                .then(Commands.literal("worker")
                                        .executes(ctx -> debugVillager(ctx, JobRole.WORKER)))
                                .then(Commands.literal("guard")
                                        .executes(ctx -> debugVillager(ctx, JobRole.GUARD)))
                                .then(Commands.literal("prisoner")
                                        .executes(ctx -> debugVillager(ctx, JobRole.PRISONER))))));
    }

    /** Convertit le villageois le plus proche (≤10 m) en captif du rôle donné — test du VillagerMixin. */
    private static int debugVillager(CommandContext<CommandSourceStack> ctx, JobRole role)
            throws CommandSyntaxException {
        ServerPlayer owner = ctx.getSource().getPlayerOrException();
        Villager villager = owner.level()
                .getEntitiesOfClass(Villager.class, owner.getBoundingBox().inflate(10.0))
                .stream().min(Comparator.comparingDouble(v -> v.distanceToSqr(owner))).orElse(null);
        if (villager == null) {
            ctx.getSource().sendFailure(Component.literal("Aucun villageois à proximité (10 m)."));
            return 0;
        }
        if (role == JobRole.PRISONER) {
            CaptiveStateManager.imprison(villager, owner.getUUID());
        } else {
            CaptiveStateManager.enslave(villager, owner.getUUID());
        }
        JobAccess.update(villager, d -> d.withRole(role));
        villager.getNavigation().stop();
        ctx.getSource().sendSuccess(() -> Component.literal("Villageois converti en " + role.getSerializedName()
                + " (cerveau suspendu).").withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    // ------------------------------------------------------------------
    // info / list
    // ------------------------------------------------------------------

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
                + " bouletRenforcé=" + data.flags().heavyBoulet()
                + " itemsBloqués=" + data.flags().itemsDisabled()
                + " enchaîné=" + data.flags().chainedToOwner()), false);
        source.sendSuccess(() -> line("Objectifs", data.objectives().isEmpty() ? "aucun"
                : data.objectives().size() + " (liberté " + data.freedomProgress() + "/100)"), false);
        for (Objective objective : data.objectives()) {
            source.sendSuccess(() -> line("  • " + objective.type().getSerializedName() + " " + objective.target(),
                    objective.current() + "/" + objective.required()), false);
        }
        source.sendSuccess(() -> line("Évasion", data.escapeProgress() + "/100"), false);
        return 1;
    }

    private static int objectiveAdd(CommandContext<CommandSourceStack> ctx, ObjectiveType type)
            throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "cible");
        String idStr = StringArgumentType.getString(ctx, "id");
        int count = IntegerArgumentType.getInteger(ctx, "nombre");
        // Préfixe « # » → cible un TAG (ex. #minecraft:logs = toute bûche).
        boolean tag = idStr.startsWith("#");
        String parseStr = tag ? idStr.substring(1) : idStr;
        Identifier id = Identifier.tryParse(parseStr);
        if (id == null) {
            ctx.getSource().sendFailure(Component.literal("Identifiant invalide : " + idStr));
            return 0;
        }
        CaptiveStateManager.update(target, d -> {
            List<Objective> objectives = new ArrayList<>(d.objectives());
            objectives.add(new Objective(type, id, count, 0, tag));
            return d.withObjectives(objectives);
        });
        target.displayClientMessage(Component.translatable("slavemc.message.objective_assigned",
                idStr, count), false);
        ctx.getSource().sendSuccess(() -> Component.literal("Objectif ajouté à "
                + target.getName().getString() + " : " + type.getSerializedName() + " " + idStr + " ×" + count)
                .withStyle(ChatFormatting.GREEN), true);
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

    // ------------------------------------------------------------------
    // anchor / maxdist / flags
    // ------------------------------------------------------------------

    private static int anchorSet(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "cible");
        BlockPos pos = BlockPosArgument.getLoadedBlockPos(ctx, "pos");
        if (!ctx.getSource().getLevel().getBlockState(pos).is(ModBlocks.MAGNETITE)) {
            ctx.getSource().sendFailure(Component.translatable("slavemc.message.anchor_not_magnetite"));
            return 0;
        }
        int radius = ctx.getSource().getLevel().getGameRules().get(ModGameRules.ANCHOR_RADIUS_DEFAULT);
        Anchor anchor = new Anchor(ctx.getSource().getLevel().dimension(), pos.immutable(), radius);
        CaptiveStateManager.update(target, data -> data.withAnchor(Optional.of(anchor)));
        ctx.getSource().sendSuccess(() -> Component.literal("Ancre de " + target.getName().getString()
                + " : " + pos.toShortString() + " (r=" + radius + ")").withStyle(ChatFormatting.GREEN), true);
        target.displayClientMessage(Component.translatable("slavemc.message.anchor_set_target"), false);
        return 1;
    }

    private static int anchorRadius(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "cible");
        int radius = IntegerArgumentType.getInteger(ctx, "rayon");
        CaptiveData data = CaptiveStateManager.get(target);
        if (data.anchor().isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("Cette cible n'a pas d'ancre."));
            return 0;
        }
        CaptiveStateManager.update(target, d -> d.withAnchor(d.anchor().map(a -> a.withRadius(radius))));
        ctx.getSource().sendSuccess(() -> Component.literal("Rayon d'ancre de "
                + target.getName().getString() + " : " + radius).withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int anchorClear(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "cible");
        CaptiveStateManager.update(target, d -> d.withAnchor(Optional.empty()));
        ctx.getSource().sendSuccess(() -> Component.literal("Ancre de "
                + target.getName().getString() + " retirée.").withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int maxDist(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "cible");
        int distance = IntegerArgumentType.getInteger(ctx, "distance");
        CaptiveStateManager.update(target, d -> d.withMaxDistance(distance));
        ctx.getSource().sendSuccess(() -> Component.literal("Distance max de "
                + target.getName().getString() + " : " + distance).withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> flagNode(
            String name, BiFunction<RestraintFlags, Boolean, RestraintFlags> op) {
        return Commands.literal(name)
                .then(Commands.argument("valeur", BoolArgumentType.bool())
                        .executes(ctx -> {
                            ServerPlayer target = EntityArgument.getPlayer(ctx, "cible");
                            boolean value = BoolArgumentType.getBool(ctx, "valeur");
                            CaptiveStateManager.update(target, d -> d.withFlags(op.apply(d.flags(), value)));
                            ctx.getSource().sendSuccess(() -> Component.literal(
                                    name + " de " + target.getName().getString() + " → " + value)
                                    .withStyle(ChatFormatting.GREEN), true);
                            return 1;
                        }));
    }

    // ------------------------------------------------------------------
    // debug
    // ------------------------------------------------------------------

    private static int debugEnslave(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "cible");
        ServerPlayer owner = ctx.getSource().getPlayerOrException();
        EnslavementService.enslave(ctx.getSource().getServer(), owner.getUUID(), target);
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
        EnslavementService.liberate(target, Component.translatable("slavemc.message.freed_admin"));
        ctx.getSource().sendSuccess(() -> Component.literal(target.getName().getString()
                + " libéré (debug).").withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static Component line(String label, String value) {
        return Component.literal("  " + label + " : ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(value).withStyle(ChatFormatting.WHITE));
    }
}
