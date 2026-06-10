package fr.night.slavemc.economy;

/** Valeurs économiques (marché, primes). */
public final class EconomyTuning {
    private EconomyTuning() {
    }

    /** Émeraudes par avis de recherche selon le niveau (1..5). */
    public static int posterValue(int tier) {
        int t = Math.max(1, Math.min(5, tier));
        return t * 2; // 2 / 4 / 6 / 8 / 10
    }

    /** Couleur d'affichage selon le niveau (blanc → vert → bleu → violet → or). */
    public static int posterColor(int tier) {
        return switch (Math.max(1, Math.min(5, tier))) {
            case 2 -> 0x55FF55;
            case 3 -> 0x5555FF;
            case 4 -> 0xAA00AA;
            case 5 -> 0xFFAA00;
            default -> 0xFFFFFF;
        };
    }
}
