package fr.night.slavemc.registry;

import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.world.level.GameRules;

/**
 * Gamerules du mod — toutes les valeurs d'équilibrage côté serveur.
 * VERIFY(1.21.11) : les gamerules sont passées sur le système de Registry en
 * 1.21.11 ; l'API Fabric GameRuleRegistry/GameRuleFactory reste le point d'entrée
 * — si la signature a bougé, seul ce fichier change.
 */
public final class ModGameRules {
    private ModGameRules() {
    }

    // --- Booléens ---
    public static final GameRules.Key<GameRules.BooleanValue> ENABLE_PLAYER_SLAVERY =
            GameRuleRegistry.register("slavemcEnablePlayerSlavery", GameRules.Category.PLAYER, GameRuleFactory.createBooleanRule(true));

    public static final GameRules.Key<GameRules.BooleanValue> ALLOW_KO_LOOTING =
            GameRuleRegistry.register("slavemcAllowKoLooting", GameRules.Category.PLAYER, GameRuleFactory.createBooleanRule(true));

    public static final GameRules.Key<GameRules.BooleanValue> KO_ON_LETHAL =
            GameRuleRegistry.register("slavemcKoOnLethal", GameRules.Category.PLAYER, GameRuleFactory.createBooleanRule(true));

    public static final GameRules.Key<GameRules.BooleanValue> QUIT_PUNISHMENT =
            GameRuleRegistry.register("slavemcQuitPunishment", GameRules.Category.PLAYER, GameRuleFactory.createBooleanRule(true));

    public static final GameRules.Key<GameRules.BooleanValue> SELF_LIBERATION =
            GameRuleRegistry.register("slavemcSelfLiberation", GameRules.Category.PLAYER, GameRuleFactory.createBooleanRule(true));

    // --- Entiers ---
    public static final GameRules.Key<GameRules.IntegerValue> CAGE_CAPTURE_SECONDS =
            GameRuleRegistry.register("slavemcCageCaptureSeconds", GameRules.Category.MISC, GameRuleFactory.createIntRule(45, 1));

    public static final GameRules.Key<GameRules.IntegerValue> KO_SELF_RECOVER_SECONDS =
            GameRuleRegistry.register("slavemcKoSelfRecoverSeconds", GameRules.Category.PLAYER, GameRuleFactory.createIntRule(8, 1));

    public static final GameRules.Key<GameRules.IntegerValue> DEFAULT_MAX_DISTANCE =
            GameRuleRegistry.register("slavemcDefaultMaxDistance", GameRules.Category.MISC, GameRuleFactory.createIntRule(300, 4));

    public static final GameRules.Key<GameRules.IntegerValue> ANCHOR_RADIUS_DEFAULT =
            GameRuleRegistry.register("slavemcAnchorRadiusDefault", GameRules.Category.MISC, GameRuleFactory.createIntRule(300, 4));

    public static final GameRules.Key<GameRules.IntegerValue> QUIT_PENALTY_SECONDS =
            GameRuleRegistry.register("slavemcQuitPenaltySeconds", GameRules.Category.PLAYER, GameRuleFactory.createIntRule(90, 0));

    public static final GameRules.Key<GameRules.IntegerValue> ESCAPE_PER_USE =
            GameRuleRegistry.register("slavemcEscapePerUse", GameRules.Category.PLAYER, GameRuleFactory.createIntRule(8, 1, 100));

    public static final GameRules.Key<GameRules.IntegerValue> ESCAPE_NIGHT_MULTIPLIER =
            GameRuleRegistry.register("slavemcEscapeNightMultiplier", GameRules.Category.PLAYER, GameRuleFactory.createIntRule(2, 1, 10));

    public static void init() {
        // Chargement de classe = enregistrement.
    }
}
