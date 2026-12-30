package com.ygocraft.core.daily;

import com.ygocraft.core.daily.DuelStats.Stat;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterRace;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * Défis quotidiens (Java pur, testé) : quelques défis tirés chaque jour (les mêmes pour tout le monde), vérifiés à la fin
 * d'un duel, récompensés une seule fois par jour. La progression vit dans le profil.
 */
public final class DailyQuests {
    private DailyQuests() {}

    /** Réglages {@code daily} de server.json. */
    public record Settings(boolean enabled, int count, long reward, int minTurns) {
        public static final Settings DEFAULTS = new Settings(true, 3, 100, 5);
    }

    /**
     * @param tier     0 facile, 1 moyen, 2 difficile : le tirage en prend un de chaque
     * @param target   total à atteindre (dans la journée)
     * @param from     date du format à partir de laquelle le défi est faisable (null = toujours)
     * @param label    fin de la clé du texte ; {@code arg} : clé du type ou de l'attribut, sinon null
     * @param measure  ce qu'un duel ajoute à la progression
     */
    public record Quest(String id, int tier, int target, LocalDate from, String label, String arg,
                        ToIntFunction<DuelSummary> measure) {
        /** {@code base} ({@code daily.reward}) est le prix d'un défi moyen : un facile vaut la moitié, un difficile le double. */
        public long reward(long base) { return tier == 0 ? base / 2 : tier == 1 ? base : base * 2; }
    }

    /** Ce qu'un duel terminé a été pour un joueur. {@code deck} : ses cartes (hors jetons), {@code camp} : 0 ou 1. */
    public record DuelSummary(boolean won, boolean surrendered, boolean vsDuelist, int turns, Collection<CardData> deck,
                              DuelStats stats, int camp, int lifePoints) {
        int stat(Stat s) { return stats.get(camp, s); }
    }

    /** Un deck « Dragon » : au moins ce nombre de monstres Dragon, et au moins la moitié de ses monstres. */
    static final int MIN_THEME_MONSTERS = 8;

    private static final List<Quest> POOL = pool();

    private static List<Quest> pool() {
        List<Quest> p = new ArrayList<>();
        // faciles : se cumulent sur la journée, victoire non exigée
        p.add(new Quest("play", 0, 2, null, "play", null, d -> 1));
        p.add(new Quest("play_3", 0, 3, null, "play", null, d -> 1));
        p.add(new Quest("win", 0, 1, null, "win", null, d -> d.won() ? 1 : 0));
        total(p, "damage_5000", Stat.DAMAGE, 5000, "damage");
        total(p, "special_5", Stat.SPECIAL, 5, "special");
        total(p, "tribute_2", Stat.TRIBUTE, 2, "tribute");
        total(p, "kills_5", Stat.KILLS, 5, "kills");
        total(p, "spells_5", Stat.SPELLS, 5, "spells");
        total(p, "traps_3", Stat.TRAPS, 3, "traps");
        total(p, "effects_5", Stat.EFFECTS, 5, "effects");
        // moyens
        sum(p, "damage_10000", 1, Stat.DAMAGE, 10000, "damage", null);
        sum(p, "spells_10", 1, Stat.SPELLS, 10, "spells", null);
        sum(p, "traps_5", 1, Stat.TRAPS, 5, "traps", null);
        win(p, "long", 1, d -> d.turns() >= 15);
        win(p, "no_trap", 1, d -> d.stat(Stat.TRAPS) == 0);
        win(p, "no_special", 1, d -> d.stat(Stat.SPECIAL) == 0);
        sum(p, "effects_10", 1, Stat.EFFECTS, 10, "effects", null);
        sum(p, "fusion_2", 1, Stat.FUSION, 2, "fusions", null);
        sum(p, "synchro_3", 1, Stat.SYNCHRO, 3, "synchros", LocalDate.of(2008, 8, 1));
        sum(p, "xyz_3", 1, Stat.XYZ, 3, "xyzs", LocalDate.of(2011, 8, 1));
        win(p, "win_duelist", 1, DuelSummary::vsDuelist);
        p.add(new Quest("win_2", 1, 2, null, "wins", null, d -> d.won() ? 1 : 0));
        for (MonsterRace r : List.of(MonsterRace.DRAGON, MonsterRace.SPELLCASTER, MonsterRace.WARRIOR, MonsterRace.FIEND,
                MonsterRace.ZOMBIE, MonsterRace.BEAST, MonsterRace.MACHINE, MonsterRace.AQUA, MonsterRace.DINOSAUR,
                MonsterRace.FAIRY, MonsterRace.INSECT, MonsterRace.ROCK))
            theme(p, "race", r, c -> c.monster().race() == r);
        for (Attribute a : List.of(Attribute.LIGHT, Attribute.DARK, Attribute.EARTH, Attribute.WATER, Attribute.FIRE, Attribute.WIND))
            theme(p, "attribute", a, c -> c.monster().attribute() == a);
        best(p, "hit_2000", 1, Stat.BEST_HIT, 2000, "hit", null);
        best(p, "turn_4000", 1, Stat.BEST_TURN, 4000, "turn", null);
        best(p, "fusion", 1, Stat.FUSION, 1, "fusion", null);
        best(p, "ritual", 1, Stat.RITUAL, 1, "ritual", null);
        best(p, "synchro", 1, Stat.SYNCHRO, 1, "synchro", LocalDate.of(2008, 8, 1));
        best(p, "xyz", 1, Stat.XYZ, 1, "xyz", LocalDate.of(2011, 8, 1));
        // difficiles
        win(p, "no_damage", 2, d -> d.stat(Stat.DAMAGE_TAKEN) == 0);
        win(p, "no_damage_turn_3000", 2, d -> d.stat(Stat.DAMAGE_TAKEN) == 0 && d.stat(Stat.BEST_TURN) >= 3000);
        best(p, "hit_3000", 2, Stat.BEST_HIT, 3000, "hit", null);
        best(p, "turn_8000", 2, Stat.BEST_TURN, 8000, "turn", null);
        win(p, "low_lp", 2, d -> d.lifePoints() <= 1000);
        win(p, "fast", 2, d -> d.turns() <= 8);
        win(p, "no_spell", 2, d -> d.stat(Stat.SPELLS) == 0);
        return List.copyOf(p);
    }

    private static void total(List<Quest> p, String id, Stat stat, int target, String label) {
        sum(p, id, 0, stat, target, label, null);
    }

    /** Se cumule sur la journée. */
    private static void sum(List<Quest> p, String id, int tier, Stat stat, int target, String label, LocalDate from) {
        p.add(new Quest(id, tier, target, from, label, null, d -> d.stat(stat)));
    }

    private static void win(List<Quest> p, String id, int tier, Predicate<DuelSummary> condition) {
        p.add(new Quest(id, tier, 1, null, id, null, d -> d.won() && condition.test(d) ? 1 : 0));
    }

    /** Un exploit dans un seul duel, gagné ou non. */
    private static void best(List<Quest> p, String id, int tier, Stat stat, int min, String label, LocalDate from) {
        // la cible affichée est le seuil ; la progression passe d'un coup de 0 à la cible
        p.add(new Quest(id, tier, min, from, label, null, d -> d.stat(stat) >= min ? min : 0));
    }

    private static void theme(List<Quest> p, String kind, Enum<?> value, Predicate<CardData> is) {
        String name = value.name().toLowerCase(Locale.ROOT);
        p.add(new Quest("win_" + name, 1, 1, null, "win_" + kind, "ygocraft." + kind + "." + name,
                d -> d.won() && isThemeDeck(d.deck(), is) ? 1 : 0));
    }

    public static List<Quest> all() { return POOL; }

    /** Les défis du jour : un facile, un moyen, un difficile, et ainsi de suite. */
    public static List<Quest> of(LocalDate day, LocalDate formatDate, int count) {
        // multiplication : deux jours voisins ne doivent pas donner des tirages voisins
        Random random = new Random(day.toEpochDay() * 0x9E3779B97F4A7C15L);
        List<List<Quest>> tiers = new ArrayList<>();
        for (int t = 0; t < 3; t++) {
            int tier = t;
            List<Quest> l = new ArrayList<>(POOL.stream()
                    .filter(q -> q.tier() == tier && (q.from() == null || !formatDate.isBefore(q.from()))).toList());
            Collections.shuffle(l, random);
            tiers.add(l);
        }
        List<Quest> out = new ArrayList<>();
        for (int i = 0; out.size() < count && i < 3 * POOL.size(); i++) {
            List<Quest> l = tiers.get(i % 3);
            if (i / 3 < l.size()) out.add(l.get(i / 3));
        }
        return List.copyOf(out);
    }

    static boolean isThemeDeck(Collection<CardData> deck, Predicate<CardData> is) {
        int monsters = 0, matching = 0;
        for (CardData c : deck) {
            if (!c.isMonster()) continue;
            monsters++;
            if (is.test(c)) matching++;
        }
        return matching >= MIN_THEME_MONSTERS && matching * 2 >= monsters;
    }

    public static int progress(PlayerProfile p, LocalDate day, String questId) {
        p.lock().lock();
        try {
            return p.dailyDay() == day.toEpochDay() ? p.dailyProgress().getOrDefault(questId, 0) : 0;
        } finally {
            p.lock().unlock();
        }
    }

    /**
     * Compte un duel terminé. Rien ne compte avant {@code min_turns} tours (abandon immédiat, duel arrangé), ni pour
     * celui qui abandonne.
     * @return les défis que ce duel vient de terminer (chacun une seule fois par jour) : à récompenser
     */
    public static List<Quest> record(PlayerProfile p, Settings s, LocalDate day, LocalDate formatDate, DuelSummary d) {
        if (!s.enabled() || d.turns() < s.minTurns() || d.surrendered() && !d.won()) return List.of();
        List<Quest> done = new ArrayList<>();
        p.lock().lock();
        try {
            for (Quest q : of(day, formatDate, s.count())) {
                int now = progress(p, day, q.id()), add = q.measure().applyAsInt(d);
                if (add <= 0 || now >= q.target()) continue;
                int next = (int) Math.min(q.target(), (long) now + add);
                p.setDailyProgress(day.toEpochDay(), q.id(), next);
                if (next >= q.target()) done.add(q);
            }
        } finally {
            p.lock().unlock();
        }
        return done;
    }
}
