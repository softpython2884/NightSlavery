package fr.night.slavemc.item;

import fr.night.slavemc.economy.EconomyTuning;
import fr.night.slavemc.registry.ModComponents;
import fr.night.slavemc.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/** Avis de recherche — généré par un prisonnier, revendable au marché selon son niveau. */
public class WantedPosterItem extends Item {
    public WantedPosterItem(Item.Properties properties) {
        super(properties);
    }

    public static ItemStack make(int tier, String prisonerName) {
        ItemStack stack = new ItemStack(ModItems.WANTED_POSTER);
        stack.set(ModComponents.WANTED_TIER, Math.max(1, Math.min(5, tier)));
        stack.set(DataComponents.CUSTOM_NAME, Component.translatable("slavemc.poster.named", prisonerName, tier)
                .withColor(EconomyTuning.posterColor(tier)));
        return stack;
    }

    public static int tier(ItemStack stack) {
        Integer t = stack.get(ModComponents.WANTED_TIER);
        return t == null ? 1 : t;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        int tier = tier(stack);
        tooltip.accept(Component.translatable("slavemc.poster.tier", tier).withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("slavemc.poster.value", EconomyTuning.posterValue(tier))
                .withStyle(ChatFormatting.GREEN));
    }
}
