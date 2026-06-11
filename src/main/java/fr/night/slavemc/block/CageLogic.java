package fr.night.slavemc.block;

import fr.night.slavemc.block.entity.CageBlockEntity;
import fr.night.slavemc.capture.CarryManager;
import fr.night.slavemc.capture.EnslavementService;
import fr.night.slavemc.item.component.SlaveBond;
import fr.night.slavemc.net.payload.CagedSyncS2CPayload;
import fr.night.slavemc.registry.ModBlocks;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import fr.night.slavemc.registry.ModComponents;
import fr.night.slavemc.registry.ModGameRules;
import fr.night.slavemc.registry.ModItems;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import fr.night.slavemc.state.CaptiveData;
import fr.night.slavemc.state.CaptiveStateManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.UUID;

/**
 * Logique d'une cage : confiner l'occupant + le faire passer esclave après N s ;
 * l'y enfermer (depuis le portage), le libérer (clé de l'occupant), ou forcer la
 * cage à la lime (→ cage cassée). L'occupant DOIT être menotté (prisonnier).
 */
public final class CageLogic {
    private CageLogic() {
    }

    // ------------------------------------------------------------------
    // Tick : confinement + asservissement progressif
    // ------------------------------------------------------------------

    /**
     * Clic droit (main vide) sur un captif EN CAGE par son proprio → le sort (on ne peut
     * souvent pas viser le bloc derrière l'occupant, donc on clique le joueur).
     */
    public static void register() {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide() || hand != InteractionHand.MAIN_HAND
                    || !(player instanceof ServerPlayer owner)
                    || !(entity instanceof ServerPlayer captive)) {
                return InteractionResult.PASS;
            }
            if (!owner.getItemInHand(hand).isEmpty() || !CaptiveStateManager.isOwnedBy(captive, owner)) {
                return InteractionResult.PASS;
            }
            if (tryEjectFromCage((ServerLevel) level, captive, owner)) {
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
    }

    private static void syncCaged(ServerPlayer player, boolean caged) {
        ServerPlayNetworking.send(player, new CagedSyncS2CPayload(caged));
    }

    /**
     * Trouve une case sûre OÙ DÉPOSER l'occupant à côté de la cage : cellule (pieds+tête)
     * traversable, sol dessous SOLIDE (ni air, ni eau, ni lave). Repli : au-dessus de la cage.
     */
    private static net.minecraft.world.phys.Vec3 safeExit(ServerLevel level, BlockPos lower) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos foot = lower.relative(dir);
            BlockPos head = foot.above();
            BlockPos ground = foot.below();
            boolean footFree = level.getBlockState(foot).getCollisionShape(level, foot).isEmpty()
                    && level.getFluidState(foot).isEmpty();
            boolean headFree = level.getBlockState(head).getCollisionShape(level, head).isEmpty()
                    && level.getFluidState(head).isEmpty();
            boolean groundSolid = !level.getBlockState(ground).isAir()
                    && level.getFluidState(ground).isEmpty();
            if (footFree && headFree && groundSolid) {
                return new net.minecraft.world.phys.Vec3(foot.getX() + 0.5, foot.getY(), foot.getZ() + 0.5);
            }
        }
        return new net.minecraft.world.phys.Vec3(lower.getX() + 0.5, lower.getY() + 2.0, lower.getZ() + 0.5);
    }

    private static boolean tryEjectFromCage(ServerLevel level, ServerPlayer captive, ServerPlayer owner) {
        BlockPos base = captive.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-1, -1, -1), base.offset(1, 2, 1))) {
            BlockState st = level.getBlockState(p);
            if (st.is(ModBlocks.CAGE)) {
                CageBlockEntity cage = CageBlock.entityAt(level, p, st);
                if (cage != null && captive.getUUID().equals(cage.getOccupant())) {
                    BlockPos lower = st.getValue(CageBlock.HALF) == DoubleBlockHalf.LOWER ? p.immutable() : p.below();
                    return ejectByOwner(level, lower, cage, owner);
                }
            }
        }
        return false;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, CageBlockEntity cage) {
        if (cage.isEmpty() || !(level instanceof ServerLevel serverLevel) || serverLevel.getServer() == null) {
            return;
        }
        ServerPlayer occupant = serverLevel.getServer().getPlayerList().getPlayer(cage.getOccupant());
        if (occupant == null) {
            return; // hors ligne : décompte en pause
        }
        CaptiveData data = CaptiveStateManager.get(occupant);
        if (!data.isCaptive()) {
            cage.setOccupant(null); // libéré → on relâche
            syncCaged(occupant, false);
            return;
        }
        double cx = pos.getX() + 0.5;
        double cy = pos.getY();
        double cz = pos.getZ() + 0.5;
        if (!occupant.level().dimension().equals(serverLevel.dimension())
                || occupant.distanceToSqr(cx, cy + 0.5, cz) > 2.25) {
            occupant.teleportTo(cx, cy, cz); // sécurité anti-glitch (les barreaux le retiennent déjà)
        }
        if (serverLevel.getGameTime() % 20L == 0L) {
            syncCaged(occupant, true); // ré-affirme l'overlay barreaux (prisonnier OU esclave)
        }
        // Asservissement progressif : UNIQUEMENT les prisonniers. Un esclave est juste maintenu
        // (le proprio le fait sortir au clic droit).
        if (!data.isImprisoned()) {
            return;
        }
        int required = serverLevel.getGameRules().get(ModGameRules.CAGE_CAPTURE_SECONDS) * 20;
        int ticks = cage.getCaptureTicks() + 1;
        cage.setCaptureTicks(ticks);
        if (ticks >= required) {
            UUID owner = data.owner().orElse(null);
            cage.setOccupant(null);
            syncCaged(occupant, false);
            if (owner != null) {
                EnslavementService.enslave(serverLevel.getServer(), owner, occupant);
            }
            net.minecraft.world.phys.Vec3 exit = safeExit(serverLevel, pos);
            occupant.teleportTo(exit.x, exit.y, exit.z); // sort de la cage une fois esclave
        } else if (ticks % 20 == 0) {
            occupant.displayClientMessage(Component.translatable("slavemc.message.caged_target",
                    (required - ticks) / 20), true);
        }
    }

    // ------------------------------------------------------------------
    // Interactions
    // ------------------------------------------------------------------

    /** Enferme un prisonnier dans la cage (la cible doit être menottée = captif). */
    public static boolean cagePlayer(ServerLevel level, BlockPos lowerPos, CageBlockEntity cage,
                                     ServerPlayer target, ServerPlayer by) {
        if (!cage.isEmpty()) {
            by.displayClientMessage(Component.translatable("slavemc.message.cage_occupied"), true);
            return false;
        }
        if (!CaptiveStateManager.isCaptive(target)) {
            by.displayClientMessage(Component.translatable("slavemc.message.cage_need_cuff"), true);
            return false;
        }
        cage.setOccupant(target.getUUID());
        target.teleportTo(lowerPos.getX() + 0.5, lowerPos.getY(), lowerPos.getZ() + 0.5);
        int seconds = level.getGameRules().get(ModGameRules.CAGE_CAPTURE_SECONDS);
        target.displayClientMessage(Component.translatable("slavemc.message.caged_target", seconds), false);
        by.displayClientMessage(Component.translatable("slavemc.message.caged_owner", target.getName()), true);
        level.playSound(null, lowerPos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.7F);
        syncCaged(target, true);
        return true;
    }

    /** Enferme le captif actuellement porté (Ctrl+clic droit). */
    public static void cageCarried(ServerLevel level, BlockPos lowerPos, CageBlockEntity cage, ServerPlayer player) {
        UUID carriedId = CarryManager.carriedOf(player);
        if (carriedId == null) {
            player.displayClientMessage(Component.translatable("slavemc.message.cage_need_carry"), true);
            return;
        }
        ServerPlayer carried = level.getServer().getPlayerList().getPlayer(carriedId);
        if (carried != null && cagePlayer(level, lowerPos, cage, carried, player)) {
            CarryManager.drop(player);
        }
    }

    /** Le PROPRIÉTAIRE de l'occupant le SORT de la cage (reste prisonnier). */
    public static boolean ejectByOwner(ServerLevel level, BlockPos lowerPos, CageBlockEntity cage, ServerPlayer player) {
        if (cage.isEmpty()) {
            return false;
        }
        ServerPlayer occupant = level.getServer().getPlayerList().getPlayer(cage.getOccupant());
        if (occupant == null || !CaptiveStateManager.isOwnedBy(occupant, player)) {
            return false;
        }
        cage.setOccupant(null);
        syncCaged(occupant, false);
        net.minecraft.world.phys.Vec3 exit = safeExit(level, lowerPos);
        occupant.teleportTo(exit.x, exit.y, exit.z);
        player.displayClientMessage(Component.translatable("slavemc.message.cage_ejected", occupant.getName()), true);
        return true;
    }

    /** Ouvre la cage avec la clé de l'occupant → le libère. Mauvaise clé = verrouillé. */
    public static boolean releaseWithKey(ServerLevel level, CageBlockEntity cage, ServerPlayer player, ItemStack key) {
        if (cage.isEmpty()) {
            return false;
        }
        UUID occupantId = cage.getOccupant();
        SlaveBond bond = key.get(ModComponents.SLAVE_BOND);
        if (bond == null || !bond.captive().equals(occupantId)) {
            player.displayClientMessage(Component.translatable("slavemc.message.cage_locked"), true);
            return false;
        }
        cage.setOccupant(null);
        ServerPlayer occupant = level.getServer().getPlayerList().getPlayer(occupantId);
        if (occupant != null) {
            syncCaged(occupant, false);
            EnslavementService.liberate(occupant, Component.translatable("slavemc.message.freed_by", player.getName()));
            player.displayClientMessage(Component.translatable("slavemc.message.cage_released",
                    occupant.getName()), true);
        }
        return true;
    }

    /** Force la cage à la lime → cage cassée + l'occupant en sort (reste prisonnier). */
    public static void breakWithFile(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
        BlockPos lower = state.getValue(CageBlock.HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        CageBlockEntity cage = CageBlock.entityAt(level, pos, state);
        if (cage != null && !cage.isEmpty()) {
            ServerPlayer occupant = level.getServer().getPlayerList().getPlayer(cage.getOccupant());
            cage.setOccupant(null);
            if (occupant != null) {
                syncCaged(occupant, false);
                net.minecraft.world.phys.Vec3 exit = safeExit(level, lower);
                occupant.teleportTo(exit.x, exit.y, exit.z);
            }
        }
        level.removeBlock(lower.above(), false);
        level.removeBlock(lower, false);
        Block.popResource(level, lower, new ItemStack(ModItems.BROKEN_CAGE));
        level.playSound(null, lower, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 1.0F, 0.8F);
        player.displayClientMessage(Component.translatable("slavemc.message.cage_filed"), true);
    }
}
