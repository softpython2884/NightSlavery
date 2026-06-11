package fr.night.slavemc.registry;

import fr.night.slavemc.SlaveMC;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

/**
 * Gamerules du mod — namespacées depuis le refactor registre de 1.21.11
 * (ex. en jeu : /gamerule slavemc:enable_player_slavery).
 * Lecture : level.getGameRules().get(ModGameRules.X)
 */
public final class ModGameRules {
    private ModGameRules() {
    }

    // --- Booléens ---
    public static final GameRule<Boolean> ENABLE_PLAYER_SLAVERY = GameRuleBuilder.forBoolean(true)
            .category(GameRuleCategory.PLAYER).buildAndRegister(SlaveMC.id("enable_player_slavery"));

    public static final GameRule<Boolean> ALLOW_KO_LOOTING = GameRuleBuilder.forBoolean(true)
            .category(GameRuleCategory.PLAYER).buildAndRegister(SlaveMC.id("allow_ko_looting"));

    public static final GameRule<Boolean> KO_ON_LETHAL = GameRuleBuilder.forBoolean(true)
            .category(GameRuleCategory.PLAYER).buildAndRegister(SlaveMC.id("ko_on_lethal"));

    public static final GameRule<Boolean> QUIT_PUNISHMENT = GameRuleBuilder.forBoolean(true)
            .category(GameRuleCategory.PLAYER).buildAndRegister(SlaveMC.id("quit_punishment"));

    public static final GameRule<Boolean> SELF_LIBERATION = GameRuleBuilder.forBoolean(true)
            .category(GameRuleCategory.PLAYER).buildAndRegister(SlaveMC.id("self_liberation"));

    // --- Entiers ---
    public static final GameRule<Integer> CAGE_CAPTURE_SECONDS = GameRuleBuilder.forInteger(30)
            .category(GameRuleCategory.MISC).buildAndRegister(SlaveMC.id("cage_capture_seconds"));

    public static final GameRule<Integer> KO_SELF_RECOVER_SECONDS = GameRuleBuilder.forInteger(8)
            .category(GameRuleCategory.PLAYER).buildAndRegister(SlaveMC.id("ko_self_recover_seconds"));

    public static final GameRule<Integer> DEFAULT_MAX_DISTANCE = GameRuleBuilder.forInteger(300)
            .category(GameRuleCategory.MISC).buildAndRegister(SlaveMC.id("default_max_distance"));

    public static final GameRule<Integer> ANCHOR_RADIUS_DEFAULT = GameRuleBuilder.forInteger(32)
            .category(GameRuleCategory.MISC).buildAndRegister(SlaveMC.id("anchor_radius_default"));

    public static final GameRule<Integer> QUIT_PENALTY_SECONDS = GameRuleBuilder.forInteger(90)
            .category(GameRuleCategory.PLAYER).buildAndRegister(SlaveMC.id("quit_penalty_seconds"));

    public static final GameRule<Integer> ESCAPE_PER_USE = GameRuleBuilder.forInteger(25)
            .category(GameRuleCategory.PLAYER).buildAndRegister(SlaveMC.id("escape_per_use"));

    public static final GameRule<Integer> ESCAPE_NIGHT_MULTIPLIER = GameRuleBuilder.forInteger(2)
            .category(GameRuleCategory.PLAYER).buildAndRegister(SlaveMC.id("escape_night_multiplier"));

    /** Anti-grief : durée max d'esclavage d'un JOUEUR (minutes) avant auto-libération. 0 = illimité. */
    public static final GameRule<Integer> MAX_SLAVERY_MINUTES = GameRuleBuilder.forInteger(0)
            .category(GameRuleCategory.PLAYER).buildAndRegister(SlaveMC.id("max_slavery_minutes"));

    /** Prix d'achat d'un esclave villageois au marché (émeraudes). */
    public static final GameRule<Integer> SLAVE_PRICE = GameRuleBuilder.forInteger(30)
            .category(GameRuleCategory.MISC).buildAndRegister(SlaveMC.id("slave_price"));

    public static void init() {
        // Chargement de classe = enregistrement (buildAndRegister).
    }
}
