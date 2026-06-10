package fr.night.slavemc.economy;

import fr.night.slavemc.entity.data.JobRole;

/** Valeurs économiques (marché, primes). */
public final class EconomyTuning {
    private EconomyTuning() {
    }

    /** Prix de revente d'un captif villageois selon son rôle. */
    public static int captiveSalePrice(JobRole role) {
        return switch (role) {
            case GUARD -> 16;
            case WORKER -> 12;
            default -> 8;
        };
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
