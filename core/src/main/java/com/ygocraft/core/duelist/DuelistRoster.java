package com.ygocraft.core.duelist;

import java.util.List;
import java.util.SplittableRandom;
import java.util.UUID;

/**
 * Les duellistes errants : personnages originaux inspirés des grands archétypes de duellistes (dompteur de dragons,
 * mage, guerrier, démoniste…). Le personnage d'un PNJ est tiré de son UUID d'entité : stable entre les
 * sauvegardes et identique côté client (l'UUID voyage avec l'entité), donc aucune donnée en plus à synchroniser.
 */
public final class DuelistRoster {
    private DuelistRoster() {}

    public static final List<DuelistPersona> ALL = List.of(
            new DuelistPersona("ravel", "Kael Ravel", "dragon", 0xD8A27E, 0x2A2A33, 0x8E1E22, 0xD9A53A, 0x2E2424, 0x4A2E1A),
            new DuelistPersona("selune", "Mira Sélune", "spellcaster", 0xF0C8A8, 0xD9D9E8, 0x2C2F7A, 0x9FD6FF, 0x1E1F44, 0x3A2A5A),
            new DuelistPersona("forgefer", "Brann Forgefer", "warrior", 0xB98260, 0x8A4B22, 0x8C939C, 0x2F6B3A, 0x3C3C44, 0x3A2A1C),
            new DuelistPersona("ombrelame", "Nyx Ombrelame", "fiend", 0xE6C2B0, 0x111116, 0x1B1420, 0xB0122E, 0x16121A, 0x2A0E14),
            new DuelistPersona("maree", "Coralie Marée", "aqua", 0xC48E6A, 0x1F5D6E, 0x1E7F86, 0xF2E6B8, 0x24445A, 0x6B5A3A),
            new DuelistPersona("ferraille", "Gus Ferraille", "machine", 0xD4A07A, 0xB04A1C, 0x5A6470, 0xF2B024, 0x3A4A5E, 0x1E1E1E),
            new DuelistPersona("feuillage", "Sylve Feuillage", "plant", 0xA87452, 0x5A7A22, 0x3E7A2E, 0xE5C04A, 0x4A3A22, 0x2E4A1C),
            new DuelistPersona("brasier", "Ignis Brasier", "pyro", 0xC08A66, 0xE0601A, 0xC4501A, 0xFFD24A, 0x3A2014, 0x2A1A10));

    /** Personnage d'une entité, tiré de son UUID (stable, réparti uniformément). */
    public static DuelistPersona forUuid(UUID uuid) {
        return ALL.get(indexFor(uuid));
    }

    static int indexFor(UUID uuid) {
        long h = uuid.getMostSignificantBits() * 0x9E3779B97F4A7C15L ^ uuid.getLeastSignificantBits();
        h ^= h >>> 31;
        return (int) Math.floorMod(h, (long) ALL.size());
    }

    /** UUID aléatoire dont le personnage est {@code persona} (apparition d'un personnage précis : tests, commandes). */
    public static UUID uuidFor(DuelistPersona persona, SplittableRandom rng) {
        int want = ALL.indexOf(persona);
        if (want < 0) throw new IllegalArgumentException("persona inconnu : " + persona.id());
        while (true) {
            UUID u = new UUID(rng.nextLong(), rng.nextLong());
            if (indexFor(u) == want) return u;
        }
    }

    /**
     * Niveau de jeu d'un duelliste, tiré de son UUID (stable, indépendant du personnage) : Débutant 35 %, Confirmé 30 %,
     * Expert 25 %, Maître 10 % ; jamais Légende (réservée au Gardien). Inconnu du joueur avant le duel (annoncé au début).
     */
    public static com.ygocraft.core.duel.BotDifficulty difficultyFor(UUID uuid) {
        long h = uuid.getLeastSignificantBits() * 0xC2B2AE3D27D4EB4FL ^ uuid.getMostSignificantBits();
        h ^= h >>> 29;
        int roll = (int) Math.floorMod(h, 100L);
        var d = com.ygocraft.core.duel.BotDifficulty.values();
        return roll < 35 ? d[0] : roll < 65 ? d[1] : roll < 90 ? d[2] : d[3];
    }

    /** Recherche par identifiant (null si inconnu). */
    public static DuelistPersona byId(String id) {
        for (DuelistPersona p : ALL) if (p.id().equals(id)) return p;
        return null;
    }
}
