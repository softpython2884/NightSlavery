package fr.night.slavemc.capture;

import fr.night.slavemc.entity.ai.JobAccess;
import fr.night.slavemc.entity.data.JobRole;
import fr.night.slavemc.registry.ModItems;
import fr.night.slavemc.state.CaptiveStateManager;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Capture des VILLAGEOIS (façon joueurs, décision rev1.1) :
 *  - matraque → assomme (étourdi quelques secondes) ;
 *  - chaînes de prisonnier sur un villageois étourdi → prisonnier ;
 *  - boulet (fers) sur un villageois prisonnier → esclave (ouvrier) ;
 *  - émeraudes en s'ACCROUPISSANT sur un villageois libre → garde (le clic normal
 *    reste le commerce vanilla, pour ne rien casser).
 * Le brain du villageois est suspendu par VillagerMixin une fois un rôle posé.
 */
public final class VillagerCapture {
    private VillagerCapture() {
    }

    private static final int STUN_TICKS = 200;
    private static final int GUARD_COST = 5;
    private static final Map<UUID, Long> STUNNED = new HashMap<>();

    public static void register() {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (level.isClientSide() || !(player instanceof ServerPlayer owner) || !(entity instanceof Villager villager)) {
                return InteractionResult.PASS;
            }
            ItemStack held = owner.getItemInHand(hand);
            if (held.is(ModItems.PRISONER_CHAINS)) {
                return tryImprison(owner, villager) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
            }
            if (held.is(ModItems.FOOT_SHACKLES)) {
                return tryEnslave(owner, villager, held) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
            }
            if (held.is(Items.EMERALD) && owner.isShiftKeyDown()) {
                return tryHireGuard(owner, villager, held) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
            }
            return InteractionResult.PASS; // laisse le commerce et le reste tranquilles
        });
    }

    /** Matraque sur un villageois (appelé depuis KoServerEvents) → étourdi. */
    public static void stun(ServerLevel level, Villager villager, ServerPlayer by) {
        if (JobAccess.getOrNone(villager).role() != JobRole.NONE || CaptiveStateManager.isCaptive(villager)) {
            return; // déjà géré
        }
        STUNNED.put(villager.getUUID(), level.getGameTime() + STUN_TICKS);
        villager.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, STUN_TICKS, 5, true, false));
        villager.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, STUN_TICKS, 2, true, false));
        villager.getNavigation().stop();
        level.playSound(null, villager.blockPosition(),
                SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.0F, 0.6F);
        by.displayClientMessage(Component.translatable("slavemc.message.villager_stunned"), true);
    }

    private static boolean isStunned(Villager villager) {
        Long expiry = STUNNED.get(villager.getUUID());
        if (expiry == null) {
            return false;
        }
        if (villager.level().getGameTime() >= expiry) {
            STUNNED.remove(villager.getUUID());
            return false;
        }
        return true;
    }

    private static boolean tryImprison(ServerPlayer owner, Villager villager) {
        if (JobAccess.getOrNone(villager).role() != JobRole.NONE || CaptiveStateManager.isCaptive(villager)) {
            owner.displayClientMessage(Component.translatable("slavemc.message.already_captive"), true);
            return false;
        }
        if (!isStunned(villager)) {
            owner.displayClientMessage(Component.translatable("slavemc.message.villager_stun_first"), true);
            return false;
        }
        STUNNED.remove(villager.getUUID());
        CaptiveStateManager.imprison(villager, owner.getUUID());
        JobAccess.update(villager, d -> d.withRole(JobRole.PRISONER));
        villager.getNavigation().stop();
        villager.level().playSound(null, villager.blockPosition(),
                SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.0F, 0.8F);
        owner.displayClientMessage(Component.translatable("slavemc.message.villager_imprisoned"), true);
        return true;
    }

    private static boolean tryEnslave(ServerPlayer owner, Villager villager, ItemStack boulet) {
        if (!CaptiveStateManager.isOwnedBy(villager, owner)
                || JobAccess.getOrNone(villager).role() != JobRole.PRISONER) {
            owner.displayClientMessage(Component.translatable("slavemc.message.need_prisoner_villager"), true);
            return false;
        }
        CaptiveStateManager.enslave(villager, owner.getUUID());
        JobAccess.update(villager, d -> d.withRole(JobRole.WORKER));
        boulet.shrink(1);
        villager.level().playSound(null, villager.blockPosition(),
                SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.8F, 1.0F);
        owner.displayClientMessage(Component.translatable("slavemc.message.villager_enslaved"), true);
        return true;
    }

    private static boolean tryHireGuard(ServerPlayer owner, Villager villager, ItemStack emeralds) {
        if (CaptiveStateManager.isCaptive(villager) || JobAccess.getOrNone(villager).role() != JobRole.NONE) {
            owner.displayClientMessage(Component.translatable("slavemc.message.villager_busy"), true);
            return false;
        }
        if (emeralds.getCount() < GUARD_COST) {
            owner.displayClientMessage(Component.translatable("slavemc.message.need_emeralds", GUARD_COST), true);
            return false;
        }
        emeralds.shrink(GUARD_COST);
        CaptiveStateManager.enslave(villager, owner.getUUID()); // « employé » = appartient au joueur
        JobAccess.update(villager, d -> d.withRole(JobRole.GUARD));
        villager.getNavigation().stop();
        villager.level().playSound(null, villager.blockPosition(),
                SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 1.0F, 1.0F);
        owner.displayClientMessage(Component.translatable("slavemc.message.villager_hired"), true);
        return true;
    }
}
