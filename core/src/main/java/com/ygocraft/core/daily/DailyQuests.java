package com.ygocraft.core.daily;

import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterRace;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Random;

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

    public enum Kind { PLAY, WIN, WIN_DUELIST, WIN_RACE }

    /** @param race type de monstre du deck pour {@link Kind#WIN_RACE}, sinon null */
    public record Quest(String id, Kind kind, MonsterRace race, int target) {}

    /** Ce qu'un duel terminé a été pour un joueur. {@code deck} : ses cartes (hors jetons). */
    public record DuelSummary(boolean won, boolean surrendered, boolean vsDuelist, int turns, Collection<CardData> deck) {}

    /** Un deck « Dragon » : au moins ce nombre de monstres Dragon, et au moins la moitié de ses monstres. */
    static final int MIN_RACE_MONSTERS = 8;

    private static final List<Quest> POOL = pool();

    private static List<Quest> pool() {
        List<Quest> p = new ArrayList<>();
        p.add(new Quest("play", Kind.PLAY, null, 2));
        p.add(new Quest("win", Kind.WIN, null, 1));
        p.add(new Quest("win_duelist", Kind.WIN_DUELIST, null, 1));
        for (MonsterRace r : List.of(MonsterRace.DRAGON, MonsterRace.SPELLCASTER, MonsterRace.WARRIOR, MonsterRace.FIEND,
                MonsterRace.ZOMBIE, MonsterRace.BEAST, MonsterRace.MACHINE))
            p.add(new Quest("win_" + r.name().toLowerCase(java.util.Locale.ROOT), Kind.WIN_RACE, r, 1));
        return List.copyOf(p);
    }

    /** Les défis du jour. */
    public static List<Quest> of(LocalDate day, int count) {
        List<Quest> p = new ArrayList<>(POOL);
        // multiplication : deux jours voisins ne doivent pas donner des tirages voisins
        Collections.shuffle(p, new Random(day.toEpochDay() * 0x9E3779B97F4A7C15L));
        return List.copyOf(p.subList(0, Math.clamp(count, 0, p.size())));
    }

    static boolean matches(Quest q, DuelSummary d) {
        return switch (q.kind()) {
            case PLAY -> true;
            case WIN -> d.won();
            case WIN_DUELIST -> d.won() && d.vsDuelist();
            case WIN_RACE -> d.won() && isRaceDeck(d.deck(), q.race());
        };
    }

    static boolean isRaceDeck(Collection<CardData> deck, MonsterRace race) {
        int monsters = 0, matching = 0;
        for (CardData c : deck) {
            if (!c.isMonster()) continue;
            monsters++;
            if (c.monster().race() == race) matching++;
        }
        return matching >= MIN_RACE_MONSTERS && matching * 2 >= monsters;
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
    public static List<Quest> record(PlayerProfile p, Settings s, LocalDate day, DuelSummary d) {
        if (!s.enabled() || d.turns() < s.minTurns() || d.surrendered() && !d.won()) return List.of();
        List<Quest> done = new ArrayList<>();
        p.lock().lock();
        try {
            for (Quest q : of(day, s.count())) {
                if (!matches(q, d)) continue;
                int now = progress(p, day, q.id());
                if (now >= q.target()) continue;
                p.setDailyProgress(day.toEpochDay(), q.id(), now + 1);
                if (now + 1 >= q.target()) done.add(q);
            }
        } finally {
            p.lock().unlock();
        }
        return done;
    }
}
