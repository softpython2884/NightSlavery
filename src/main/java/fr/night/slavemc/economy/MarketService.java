package fr.night.slavemc.economy;

import fr.night.slavemc.entity.ai.JobAccess;
import fr.night.slavemc.entity.data.JobRole;
import fr.night.slavemc.item.WantedPosterItem;
import fr.night.slavemc.item.component.SlaveBond;
import fr.night.slavemc.registry.ModComponents;
import fr.night.slavemc.registry.ModGameRules;
import fr.night.slavemc.registry.ModItems;
import fr.night.slavemc.state.CaptiveStateManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/** Logique du marché : revente d'avis de recherche et vente de captifs villageois. */
public final class MarketService {
    private MarketService() {
    }

    public static void redeemPosters(ServerPlayer player, Container input) {
        ItemStack posters = input.getItem(SlaveMarketMenuSlots.POSTER);
        if (posters.isEmpty() || !posters.is(ModItems.WANTED_POSTER)) {
            player.displayClientMessage(Component.translatable("slavemc.message.no_posters"), true);
            return;
        }
        int tier = WantedPosterItem.tier(posters);
        int total = posters.getCount() * EconomyTuning.posterValue(tier);
        input.setItem(SlaveMarketMenuSlots.POSTER, ItemStack.EMPTY);
        giveEmeralds(player, total);
        player.displayClientMessage(Component.translatable("slavemc.message.redeemed", total), false);
        player.level().playSound(null, player.blockPosition(),
                SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    public static void sellCaptive(ServerPlayer player, Container input) {
        ItemStack key = input.getItem(SlaveMarketMenuSlots.KEY);
        SlaveBond bond = key.get(ModComponents.SLAVE_BOND);
        if (bond == null) {
            player.displayClientMessage(Component.translatable("slavemc.message.no_bond"), true);
            return;
        }
        if (bond.isPlayer()) {
            player.displayClientMessage(Component.translatable("slavemc.message.cant_sell_player"), true);
            return;
        }
        List<Villager> nearby = player.level().getEntitiesOfClass(Villager.class,
                player.getBoundingBox().inflate(24.0D),
                v -> v.getUUID().equals(bond.captive()));
        Villager villager = nearby.isEmpty() ? null : nearby.get(0);
        if (villager == null) {
            player.displayClientMessage(Component.translatable("slavemc.message.captive_not_near"), true);
            return;
        }
        if (!CaptiveStateManager.isOwnedBy(villager, player)) {
            player.displayClientMessage(Component.translatable("slavemc.message.not_your_slave"), true);
            return;
        }
        int price = EconomyTuning.captiveSalePrice(JobAccess.getOrNone(villager).role());
        CaptiveStateManager.free(villager);
        villager.discard();
        input.setItem(SlaveMarketMenuSlots.KEY, ItemStack.EMPTY);
        giveEmeralds(player, price);
        player.displayClientMessage(Component.translatable("slavemc.message.captive_sold", price), false);
        player.level().playSound(null, player.blockPosition(),
                SoundEvents.VILLAGER_TRADE, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    /** Achat d'un esclave villageois contre des émeraudes (clic droit émeraudes sur le marché). */
    public static void buySlave(ServerPlayer player, ServerLevel level, BlockPos pos) {
        int price = level.getGameRules().get(ModGameRules.SLAVE_PRICE);
        if (countEmeralds(player) < price) {
            player.displayClientMessage(Component.translatable("slavemc.message.slave_need_emeralds", price), true);
            return;
        }
        Villager villager = EntityType.VILLAGER.spawn(level, pos.above(), EntitySpawnReason.MOB_SUMMONED);
        if (villager == null) {
            return; // pas de place : pas de débit
        }
        consumeEmeralds(player, price);
        CaptiveStateManager.enslave(villager, player.getUUID());
        JobAccess.update(villager, d -> d.withRole(JobRole.WORKER));
        villager.setCustomName(Component.translatable("slavemc.label.villager_slave").withStyle(ChatFormatting.GOLD));
        villager.setCustomNameVisible(true);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, villager.getX(), villager.getEyeY() + 0.3,
                villager.getZ(), 16, 0.4, 0.5, 0.4, 0.0);
        level.playSound(null, pos, SoundEvents.VILLAGER_CELEBRATE, SoundSource.PLAYERS, 1.0F, 1.0F);
        player.displayClientMessage(Component.translatable("slavemc.message.slave_bought", price), false);
    }

    private static int countEmeralds(ServerPlayer player) {
        int total = 0;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(Items.EMERALD)) {
                total += inv.getItem(i).getCount();
            }
        }
        return total;
    }

    private static void consumeEmeralds(ServerPlayer player, int amount) {
        int remaining = amount;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(Items.EMERALD)) {
                int take = Math.min(remaining, s.getCount());
                s.shrink(take);
                remaining -= take;
            }
        }
    }

    private static void giveEmeralds(ServerPlayer player, int amount) {
        int remaining = amount;
        while (remaining > 0) {
            int n = Math.min(64, remaining);
            ItemStack stack = new ItemStack(Items.EMERALD, n);
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
            remaining -= n;
        }
    }

    /** Indices des slots d'entrée du marché (miroir de SlaveMarketMenu). */
    private static final class SlaveMarketMenuSlots {
        static final int POSTER = 0;
        static final int KEY = 1;
    }
}
