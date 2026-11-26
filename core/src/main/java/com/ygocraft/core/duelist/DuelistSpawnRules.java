package com.ygocraft.core.duelist;

/**
 * Règles d'apparition des duellistes errants (pures, testées en JUnit ; le mod ne fait que compter les PNJ et
 * chercher un emplacement libre) :
 * <ul>
 *   <li><b>villages</b> : chaque village a toujours entre {@code villageMin} et {@code villageMax} duellistes ; le nombre
 *       visé est fixe pour un village donné (tiré de sa position), on en fait venir un à la fois jusqu'à l'atteindre ;</li>
 *   <li><b>partout ailleurs</b> (toutes les dimensions) : de temps en temps, avec une probabilité, un duelliste apparaît
 *       près d'un joueur, sans jamais dépasser {@code wildCapPerZone} duellistes « errants » dans la zone.</li>
 * </ul>
 */
public final class DuelistSpawnRules {
    private DuelistSpawnRules() {}

    /**
     * Réglages ({@code server.json}, section {@code duelists}).
     * @param zoneRadius        rayon (blocs) d'une « zone » pour le plafond des duellistes errants
     * @param wildIntervalSeconds intervalle entre deux tentatives d'apparition par joueur
     * @param wildChance        probabilité d'apparition à chaque tentative (0 à 1)
     * @param despawnDistance   un duelliste sans joueur à moins de cette distance repart (disparaît)
     * @param rewardDailyCap    victoires contre des duellistes récompensées par joueur et par jour (anti-farm)
     */
    public record Settings(boolean enabled, int villageMin, int villageMax, int wildCapPerZone, int zoneRadius,
                           int wildIntervalSeconds, double wildChance, int despawnDistance, int rewardDailyCap) {
        public static final Settings DEFAULTS = new Settings(true, 2, 4, 2, 64, 30, 0.25, 96, 10);

        public Settings(boolean enabled, int villageMin, int villageMax, int wildCapPerZone, int zoneRadius,
                        int wildIntervalSeconds, double wildChance, int despawnDistance) {
            this(enabled, villageMin, villageMax, wildCapPerZone, zoneRadius, wildIntervalSeconds, wildChance, despawnDistance,
                    DEFAULTS.rewardDailyCap());
        }

        public Settings {
            villageMin = Math.clamp(villageMin, 0, 4);
            villageMax = Math.clamp(villageMax, villageMin, 4);          // « 2 à 4, pas plus »
            wildCapPerZone = Math.max(0, wildCapPerZone);
            zoneRadius = Math.clamp(zoneRadius, 16, 256);
            wildIntervalSeconds = Math.max(1, wildIntervalSeconds);
            wildChance = Double.isNaN(wildChance) ? 0 : Math.clamp(wildChance, 0, 1);
            despawnDistance = Math.clamp(despawnDistance, 32, 512);
            rewardDailyCap = Math.max(0, rewardDailyCap);
        }
    }

    /** Nombre de duellistes visé pour un village (toujours le même pour une position de village donnée). */
    public static int villageTarget(long villageKey, Settings s) {
        long h = villageKey * 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        h *= 0x94D049BB133111EBL;
        h ^= h >>> 32;
        return s.villageMin() + (int) Math.floorMod(h, (long) (s.villageMax() - s.villageMin() + 1));
    }

    /** Clé d'un village à partir de sa position (bloc d'origine de sa structure). */
    public static long villageKey(int x, int z) { return ((long) x << 32) ^ (z & 0xFFFFFFFFL); }

    /** Combien en faire venir maintenant (au plus un par vérification, pour ne pas les faire apparaître en paquet). */
    public static int villageToSpawn(int present, long villageKey, Settings s) {
        if (!s.enabled()) return 0;
        return present < villageTarget(villageKey, s) ? 1 : 0;
    }

    /** Un duelliste errant apparaît-il près de ce joueur ? {@code roll} ∈ [0, 1). */
    public static boolean wildShouldSpawn(int wildInZone, double roll, Settings s) {
        return s.enabled() && wildInZone < s.wildCapPerZone() && roll < s.wildChance();
    }

    /** Un duelliste errant (pas celui d'un village, pas en duel) repart-il ? */
    public static boolean shouldDespawn(double nearestPlayerDistance, boolean inDuel, Settings s) {
        return !inDuel && nearestPlayerDistance > s.despawnDistance();
    }
}
