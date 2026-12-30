package com.ygocraft.core.tutorial;

import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.profile.ProfileGrants;
import com.ygocraft.engine.DuelConfig;
import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardRepository;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Duels guidés : deck dans un ordre fixe (joueur en place 0, il commence), adversaire scripté en place 1, et des étapes
 * lues sur la vue du joueur (le client les affiche, sans rien ajouter au protocole). Jamais obligatoire.
 */
public final class Tutorial {
    private Tutorial() {}

    static final long CELTIC = 91152256L, SKULL = 70781052L, ELF = 15025844L, HINOTAMA = 96851799L, OX = 5053103L,
            SOLDIER = 13039848L, IMP = 41392891L, POT = 55144522L, SWORD = 61854111L, TRAP_HOLE = 4206964L,
            WABOKU = 12607053L, MST = 5318639L, STARGAZER = 94415058L, TIMEGAZER = 20409757L;

    /** Préfixe de l'étiquette de la place de l'adversaire : c'est elle qui dit au client quelle leçon est jouée. */
    public static final String TAG = "ygocraft.tutorial.tag.";

    /** Une consigne, et la condition (vue du joueur) qui la valide. */
    public record Step(String key, Predicate<DuelView> done) {}

    /** Points gagnés à la première réussite de chaque leçon. */
    public static final long REWARD = 50;

    /** Verse la récompense une seule fois par joueur et par leçon. @return points réellement crédités (0 si déjà reçue) */
    public static long reward(PlayerProfile p, Lesson lesson, long maxBalance) {
        p.lock().lock();
        try {
            long before = p.wallet();
            ProfileGrants.apply(p, grantId(lesson), REWARD, Map.of(), Map.of(), maxBalance, c -> false, b -> false);
            return p.wallet() - before;
        } finally {
            p.lock().unlock();
        }
    }

    /** Première leçon pas encore réussie, ou {@code null} (une leçon ajoutée par une mise à jour réapparaît ici). */
    public static Lesson next(PlayerProfile p) {
        p.lock().lock();
        try {
            for (Lesson l : Lesson.values()) if (!p.grants().contains(grantId(l))) return l;
            return null;
        } finally {
            p.lock().unlock();
        }
    }

    private static String grantId(Lesson l) { return "ygocraft:tutorial/" + l.id(); }

    public enum Lesson {
        SUMMON(1900, deck(CELTIC, SKULL, SOLDIER, IMP, ELF), deck(HINOTAMA, ELF, ELF, ELF, ELF),
                v -> onField(v, CELTIC),
                v -> v.turnNumber() >= 3,
                v -> onField(v, SKULL),
                null),
        SPELLS(1700, deck(POT, CELTIC, SWORD, TRAP_HOLE, SOLDIER), deck(OX, ELF, ELF, ELF, ELF),
                v -> in(v, POT, ZoneType.GRAVEYARD),
                v -> onField(v, CELTIC),
                v -> in(v, SWORD, ZoneType.SPELL_TRAP_ZONE),
                v -> in(v, TRAP_HOLE, ZoneType.SPELL_TRAP_ZONE),
                v -> in(v, TRAP_HOLE, ZoneType.GRAVEYARD),
                null),
        CHAIN(800, deck(WABOKU, CELTIC, ELF, ELF, ELF, SKULL), deck(OX, MST, ELF, ELF, ELF),
                v -> in(v, WABOKU, ZoneType.SPELL_TRAP_ZONE),
                v -> onField(v, CELTIC),
                v -> in(v, WABOKU, ZoneType.GRAVEYARD),
                v -> onField(v, SKULL),
                null),
        PENDULUM(2500, deck(STARGAZER, TIMEGAZER, CELTIC, SKULL, ELF), deck(ELF, ELF, ELF, ELF, ELF),
                v -> in(v, STARGAZER, ZoneType.SPELL_TRAP_ZONE),
                v -> in(v, TIMEGAZER, ZoneType.SPELL_TRAP_ZONE),
                v -> onField(v, CELTIC) && onField(v, SKULL),
                null);

        private final int lifePoints;
        private final DuelDeck player, opponent;
        private final List<Step> steps;

        @SafeVarargs
        Lesson(int lifePoints, DuelDeck player, DuelDeck opponent, Predicate<DuelView>... done) {
            this.lifePoints = lifePoints;
            this.player = player;
            this.opponent = opponent;
            List<Step> list = new ArrayList<>();
            for (int i = 0; i < done.length; i++) {
                Predicate<DuelView> p = done[i] != null ? done[i] : v -> v.lifePoints().get(1) < lifePoints;   // l'attaque finale
                list.add(new Step("ygocraft.tutorial." + id() + "." + (i + 1), p));
            }
            this.steps = List.copyOf(list);
        }

        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
        public String nameKey() { return "ygocraft.tutorial." + id() + ".name"; }
        public String tag() { return TAG + id(); }
        public List<Step> steps() { return steps; }
        public DuelDeck playerDeck() { return player; }
        public DuelDeck opponentDeck() { return opponent; }

        public DuelEngine engine(CardRepository cards, CardScriptRegistry scripts, long seed) {
            DuelEngine e = new DuelEngine(cards, scripts, new DuelConfig(lifePoints, 5, false), seed);
            e.keepDeckOrder();
            return e;
        }

        public static Lesson byTag(String tag) {
            for (Lesson l : values()) if (l.tag().equals(tag)) return l;
            return null;
        }

        /** Étape à afficher, à partir de {@code from} (on ne revient jamais en arrière) ; {@code steps().size()} = fini. */
        public int step(DuelView v, int from) {
            int i = from;
            while (i < steps.size() && steps.get(i).done().test(v)) i++;
            return i;
        }
    }

    /**
     * Adversaire docile : Invoque son monstre ; dans la leçon sur la chaîne, vise le Piège posé avec Typhon d'Espace
     * Mystique puis attaque. Il ne répond jamais.
     */
    public static Action opponent(Lesson lesson, DuelEngine e, int seat) {
        PendingDecision d = e.pendingDecision();
        if (d instanceof PendingDecision.DiscardExcess x) return new Action.Discard(x.handUids().subList(0, x.count()));
        if (d instanceof PendingDecision.SelectCards x) return new Action.Select(x.candidates().subList(0, x.min()));
        if (!(d instanceof PendingDecision.OpenGameState open)) return new Action.Pass();
        var state = e.state();
        for (CardInstance c : List.copyOf(state.player(seat).hand()))
            if ((c.data.id() == HINOTAMA || c.data.id() == OX) && e.canNormalSummon(seat, c, List.of(), false))
                return new Action.NormalSummon(c.uid, List.of());
        if (lesson == Lesson.CHAIN) {
            for (var a : open.activatable()) {
                if (state.card(a.uid()).data.id() != MST) continue;
                for (CardInstance c : state.allCards())
                    if (c.controller() == 0 && c.zone() == ZoneType.SPELL_TRAP_ZONE && c.data.id() == WABOKU)
                        return new Action.Activate(a.uid(), a.effectKey(), List.of(c.uid));
            }
            if (state.phase() == Phase.BATTLE)
                for (CardInstance mine : state.allCards())
                    for (CardInstance target : state.allCards())
                        if (mine.controller() == seat && target.controller() != seat && target.zone() == ZoneType.MONSTER_ZONE
                                && e.canAttack(seat, mine.uid, target.uid))
                            return new Action.DeclareAttack(mine.uid, target.uid);
        }
        return new Action.NextPhase();
    }

    private static DuelDeck deck(long... top) {
        List<Long> main = new ArrayList<>();
        for (long id : top) main.add(id);
        for (int i = 0; i < 10; i++) main.add(ELF);                 // de quoi piocher si le joueur traîne
        return new DuelDeck(main, List.of());
    }

    private static boolean onField(DuelView v, long card) { return in(v, card, ZoneType.MONSTER_ZONE); }

    private static boolean in(DuelView v, long card, ZoneType zone) {
        return v.cards().stream().anyMatch(c -> c.cardId() == card && c.zone() == zone && c.controller() == 0);
    }
}
