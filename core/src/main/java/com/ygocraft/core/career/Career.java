package com.ygocraft.core.career;

import com.ygocraft.core.catalog.CardSetInfo;
import com.ygocraft.core.duel.BotDifficulty;
import com.ygocraft.core.duelist.DuelistPersona;
import com.ygocraft.core.duelist.DuelistRoster;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Carrière solo : des duellistes de plus en plus forts, rangés par époque, un boss à la fin de chacune. La progression
 * est linéaire : le profil ne retient que le nombre de paliers gagnés ({@code PlayerProfile.careerCleared}), et chaque
 * palier ne récompense qu'une fois. Ajouter une époque = l'ajouter à la FIN de {@link #ERAS}.
 */
public final class Career {
    private Career() {}

    /** @param booster booster offert (1 par palier, {@link #BOSS_BOOSTERS} pour le boss) */
    public record Era(String id, LocalDate from, LocalDate to, String booster, List<Step> steps) {
        public String nameKey() { return "ygocraft.career.era." + id; }

        /** Cartes des decks de cette époque : extensions sorties pendant elle. */
        public boolean covers(CardSetInfo set) {
            LocalDate d = set.releaseDate();
            return d != null && !d.isBefore(from) && !d.isAfter(to);
        }
    }

    /**
     * @param index rang du palier dans toute la carrière (0 = premier)
     * @param card  carte vedette du duelliste (Monstre Normal de son époque), toujours mise dans son deck
     */
    public record Step(int index, String persona, BotDifficulty level, boolean boss, long money, int boosters, long card) {
        public DuelistPersona duelist() { return DuelistRoster.byId(persona); }
        /** Numéro unique du don : une seule récompense par palier. */
        public String grantId() { return "career:" + index; }
    }

    public static final int BOSS_BOOSTERS = 3;

    public static final List<Era> ERAS = build();

    private static List<Era> build() {
        var b = BotDifficulty.BEGINNER;
        var c = BotDifficulty.CONFIRMED;
        var e = BotDifficulty.EXPERT;
        var m = BotDifficulty.MASTER;
        int[] next = {0};
        return List.of(
                era(next, "dm", "2000-01-01", "2004-09-30", "ygocraft:lob_classic", 100, 500,
                        List.of("feuillage", "ferraille", "forgefer", "ravel"), List.of(b, b, c, e),
                        List.of(4179849L, 62651957L, 6368038L, 89631139L)),
                era(next, "gx", "2004-10-01", "2008-08-31", "ygocraft:sod_classic", 150, 750,
                        List.of("maree", "brasier", "feuillage", "selune"), List.of(c, c, e, e),
                        List.of(97240270L, 33112041L, 23635815L, 49563947L)),
                era(next, "5ds", "2008-09-01", "2011-01-31", "ygocraft:tdgs_classic", 200, 1000,
                        List.of("ferraille", "forgefer", "maree", "ombrelame"), List.of(c, e, e, m),
                        List.of(68505803L, 74093656L, 39674352L, 70781052L)),
                era(next, "zexal", "2011-02-01", "2014-12-31", "ygocraft:stor_classic", 250, 1500,
                        List.of("brasier", "selune", "ombrelame", "ravel"), List.of(e, e, m, m),
                        List.of(91731841L, 38999506L, 24311372L, 95788410L)));
    }

    private static Era era(int[] next, String id, String from, String to, String booster, long money, long bossMoney,
                           List<String> personas, List<BotDifficulty> levels, List<Long> cards) {
        var steps = new ArrayList<Step>();
        for (int i = 0; i < personas.size(); i++) {
            boolean boss = i == personas.size() - 1;
            steps.add(new Step(next[0]++, personas.get(i), levels.get(i), boss, boss ? bossMoney : money,
                    boss ? BOSS_BOOSTERS : 1, cards.get(i)));
        }
        return new Era(id, LocalDate.parse(from), LocalDate.parse(to), booster, List.copyOf(steps));
    }

    public static int size() { return ERAS.stream().mapToInt(x -> x.steps().size()).sum(); }

    /** Époque du palier (null hors carrière). */
    public static Era eraOf(int index) {
        for (Era x : ERAS) for (Step s : x.steps()) if (s.index() == index) return x;
        return null;
    }

    public static Step step(int index) {
        Era x = eraOf(index);
        return x == null ? null : x.steps().get(index - x.steps().getFirst().index());
    }

    /** Boss qui tient l'arène placée à {@code seed} (sa position) : toujours le même, d'une partie à l'autre. */
    public static Step championAt(long seed) {
        Era x = ERAS.get(new java.util.SplittableRandom(seed).nextInt(ERAS.size()));
        return x.steps().getLast();
    }

    /**
     * Paliers jouables sur ce serveur : les époques à la suite dont une extension classique est débloquée (la carrière
     * s'arrête à la première époque pas encore arrivée).
     */
    public static int playable(List<CardSetInfo> sets, Predicate<CardSetInfo> unlocked) {
        int n = 0;
        for (Era x : ERAS) {
            if (sets.stream().noneMatch(s -> s.isClassic() && x.covers(s) && unlocked.test(s))) break;
            n += x.steps().size();
        }
        return n;
    }
}
