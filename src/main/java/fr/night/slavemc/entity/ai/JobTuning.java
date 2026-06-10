package fr.night.slavemc.entity.ai;

/** Constantes d'équilibrage de l'IA des villageois (un seul endroit à régler). */
public final class JobTuning {
    private JobTuning() {
    }

    // --- Énergie / ravitaillement (ouvrier) ---
    public static final int ENERGY_MAX = 100;
    public static final int ENERGY_PER_BLOCK = 1;
    public static final int EAT_THRESHOLD = 20;      // sous ce seuil → va manger
    public static final int FOOD_ENERGY_FACTOR = 8;  // énergie ≈ nutrition × ce facteur
    public static final int EAT_DURATION_TICKS = 32;

    // --- Inventaire interne ouvrier ---
    public static final int WORKER_INV_SIZE = 27;
    public static final int DEPOSIT_THRESHOLD_SLOTS = 22; // ~80 % plein → va déposer

    // --- Déplacement ---
    public static final double WORK_SPEED = 0.5D;
    public static final double GUARD_SPEED = 0.55D;
    public static final double REACH = 3.0D;
    public static final double REACH_SQ = REACH * REACH;

    // --- Cassage de bloc ---
    public static final float HARDNESS_TICK_FACTOR = 30.0F;
    public static final int STUCK_TICKS = 80;

    // --- Scan de zone (perf) ---
    public static final int SCAN_COOLDOWN_TICKS = 30;
    public static final int SCAN_BUDGET = 6000;
    public static final int SCAN_RADIUS = 12;   // rayon de recherche autour de l'ouvrier (clampé à l'ancre)
    public static final int ANCHOR_SLACK = 6;

    // --- Garde ---
    public static final double GUARD_SCAN_RANGE = 16.0D;
    public static final int WAYPOINT_HOLD_TICKS = 60;

    // --- Prisonnier ---
    public static final double PRISON_RADIUS = 2.5D;
    public static final int PACE_INTERVAL_TICKS = 80;
    public static final int POTATO_INTERVAL_TICKS = 6000;   // ~5 min
    public static final int POSTER_INTERVAL_TICKS = 12000;  // ~10 min
    public static final int POSTER_TIER_INTERVAL_TICKS = 18000; // ~15 min → +1 tier
    public static final int POSTER_MAX_TIER = 5;
}
