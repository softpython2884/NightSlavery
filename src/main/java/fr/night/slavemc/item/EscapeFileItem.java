package fr.night.slavemc.item;

import fr.night.slavemc.capture.EnslavementService;
import fr.night.slavemc.registry.ModComponents;
import fr.night.slavemc.registry.ModGameRules;
import fr.night.slavemc.registry.ModItems;
import fr.night.slavemc.state.CaptiveData;
import fr.night.slavemc.state.CaptiveStateManager;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.UUID;

/**
 * La lime d'évasion : l'esclave la « brosse » sur ses fers pendant 8 s par
 * session (animation BRUSH, interrompue s'il bouge l'item/prend des dégâts).
 * Pendant le limage : Faiblesse + Lenteur + Fatigue de minage. Chaque session
 * finie ajoute escape_per_use points d'usure (×multiplicateur la nuit, ~4
 * sessions pour 100). À 100 : les fers cèdent → LIBRE, le propriétaire prévenu.
 */
public class EscapeFileItem extends Item {
    /** 8 secondes par session de limage. */
    private static final int USE_DURATION_TICKS = 160;

    public EscapeFileItem(Item.Properties properties) {
        super(properties);
    }

    private static boolean isNight(Level level) {
        long time = level.getDayTime() % 24000L;
        return time >= 13000L && time < 23000L;
    }

    private static boolean wearsShackles(Player player) {
        return player.getItemBySlot(EquipmentSlot.FEET).is(ModItems.FOOT_SHACKLES);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!wearsShackles(player)) {
            if (player instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.translatable("slavemc.message.no_shackles"), true);
            }
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        if (player instanceof ServerPlayer sp) {
            // Limer affaiblit : le captif est vulnérable pendant la tentative
            int dur = USE_DURATION_TICKS + 20;
            sp.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, dur, 0, true, false));
            sp.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, dur, 0, true, false));
            sp.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, dur, 0, true, false));
            level.playSound(null, sp.blockPosition(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.6F, 0.9F);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        // Étincelles de limage aux chevilles, côté serveur → visibles par TOUT le monde.
        if (level instanceof ServerLevel serverLevel && entity instanceof ServerPlayer player
                && remainingUseDuration % 5 == 0) {
            double fx = player.getX();
            double fy = player.getY() + 0.25;
            double fz = player.getZ();
            serverLevel.sendParticles(ParticleTypes.CRIT, fx, fy, fz, 5, 0.18, 0.08, 0.18, 0.0);
            serverLevel.sendParticles(ParticleTypes.SMOKE, fx, fy, fz, 1, 0.10, 0.04, 0.10, 0.0);
        }
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return USE_DURATION_TICKS;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BRUSH;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (level.isClientSide() || !(user instanceof ServerPlayer player)) {
            return stack;
        }
        if (!CaptiveStateManager.isEnslaved(player) || !wearsShackles(player)) {
            return stack;
        }
        ServerLevel serverLevel = (ServerLevel) level;
        boolean night = isNight(level);
        int gain = serverLevel.getGameRules().get(ModGameRules.ESCAPE_PER_USE)
                * (night ? serverLevel.getGameRules().get(ModGameRules.ESCAPE_NIGHT_MULTIPLIER) : 1);

        CaptiveData before = CaptiveStateManager.get(player);
        Optional<UUID> ownerId = before.owner();
        CaptiveData updated = CaptiveStateManager.update(player,
                d -> d.withEscapeProgress(Math.min(100, d.escapeProgress() + gain)));

        // Miroir de l'usure sur les fers eux-mêmes (visible à l'écran de gestion)
        player.getItemBySlot(EquipmentSlot.FEET).set(ModComponents.ESCAPE_DAMAGE, updated.escapeProgress());

        // La lime s'use
        stack.hurtAndBreak(1, player,
                player.getUsedItemHand() == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        serverLevel.playSound(null, player.blockPosition(),
                SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.7F, 1.2F);

        if (updated.escapeProgress() >= 100) {
            // Les fers cèdent ! Mais briser ses chaînes épuise : Faim + Faiblesse.
            EnslavementService.liberate(player, Component.translatable("slavemc.message.escape_success"));
            player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 1200, 1, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 1200, 0, false, true));
            ownerId.map(id -> serverLevel.getServer().getPlayerList().getPlayer(id))
                    .ifPresent(owner -> owner.displayClientMessage(
                            Component.translatable("slavemc.message.escaped_owner", player.getName()), false));
        } else {
            player.displayClientMessage(Component.translatable(
                    night ? "slavemc.message.escape_progress_night" : "slavemc.message.escape_progress",
                    updated.escapeProgress()), true);
        }
        return stack;
    }
}
