package fr.night.slavemc.entity.data;

import net.minecraft.resources.Identifier;

import java.util.Arrays;
import java.util.List;

/**
 * Presets de tâche d'ouvrier choisis depuis le panneau (le bouton « Tâche » les
 * fait défiler). Chaque preset = un type de tâche + une liste de blocs cibles
 * (vide = comportement par défaut : toutes les bûches pour COUPER, le preset
 * minerais pour MINER, toutes les cultures pour CULTIVER).
 */
public enum WorkPreset {
    NONE("none", WorkTaskType.NONE),
    WOOD("wood", WorkTaskType.CHOP),
    CROPS("crops", WorkTaskType.FARM),
    WHEAT("wheat", WorkTaskType.FARM, "minecraft:wheat"),
    POTATO("potato", WorkTaskType.FARM, "minecraft:potatoes"),
    CARROT("carrot", WorkTaskType.FARM, "minecraft:carrots"),
    BEETROOT("beetroot", WorkTaskType.FARM, "minecraft:beetroots"),
    ORES("ores", WorkTaskType.MINE),
    STONE("stone", WorkTaskType.MINE, "minecraft:stone", "minecraft:deepslate"),
    COAL("coal", WorkTaskType.MINE, "minecraft:coal_ore", "minecraft:deepslate_coal_ore"),
    IRON("iron", WorkTaskType.MINE, "minecraft:iron_ore", "minecraft:deepslate_iron_ore"),
    COPPER("copper", WorkTaskType.MINE, "minecraft:copper_ore", "minecraft:deepslate_copper_ore"),
    GOLD("gold", WorkTaskType.MINE, "minecraft:gold_ore", "minecraft:deepslate_gold_ore", "minecraft:nether_gold_ore"),
    REDSTONE("redstone", WorkTaskType.MINE, "minecraft:redstone_ore", "minecraft:deepslate_redstone_ore"),
    DIAMOND("diamond", WorkTaskType.MINE, "minecraft:diamond_ore", "minecraft:deepslate_diamond_ore");

    public final String key;
    public final WorkTaskType task;
    public final List<Identifier> targets;

    WorkPreset(String key, WorkTaskType task, String... ids) {
        this.key = key;
        this.task = task;
        this.targets = Arrays.stream(ids).map(Identifier::parse).toList();
    }

    public WorkPreset next() {
        return values()[(ordinal() + 1) % values().length];
    }

    /** Retrouve le preset correspondant à une config (pour l'affichage / le cycle). */
    public static WorkPreset from(WorkTaskType task, List<Identifier> targets) {
        for (WorkPreset p : values()) {
            if (p.task == task && p.targets.size() == targets.size() && targets.containsAll(p.targets)) {
                return p;
            }
        }
        for (WorkPreset p : values()) {
            if (p.task == task && p.targets.isEmpty()) {
                return p; // liste custom non reconnue → preset générique du même type
            }
        }
        return NONE;
    }
}
