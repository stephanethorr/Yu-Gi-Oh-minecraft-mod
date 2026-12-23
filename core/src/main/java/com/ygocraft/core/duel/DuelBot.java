package com.ygocraft.core.duel;

import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.chain.ChainLink;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelState;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.summon.SummonRules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;

/**
 * Adversaire bot à niveaux ({@link BotDifficulty}), côté serveur uniquement. Il lit l'état moteur pour SES cartes et
 * les cartes publiques ; les cartes face verso adverses ne sont jamais lues (valeur estimée {@link #HIDDEN_ESTIMATE}).
 * Toute action proposée est revalidée par le moteur ; l'appelant retombe sur « Phase suivante » / « Passer » si elle
 * est refusée, donc le bot ne bloque jamais un duel.
 */
public final class DuelBot {
    /** Valeur supposée d'un monstre face verso adverse (on ne regarde pas la carte). */
    static final int HIDDEN_ESTIMATE = 1500;

    private final BotDifficulty level;
    private final SplittableRandom rng;

    public DuelBot(BotDifficulty level, long seed) {
        this.level = level;
        this.rng = new SplittableRandom(seed);
    }

    public BotDifficulty level() { return level; }

    public Action choose(DuelEngine engine, int seat) {
        PendingDecision d = engine.pendingDecision();
        DuelState s = engine.state();
        return switch (d) {
            case PendingDecision.RespondWindow w -> respond(engine, s, seat, w.trigger(), w.activatable());
            case PendingDecision.PlaceTrigger t -> new Action.Activate(t.trigger().uid(), t.trigger().effectKey(),
                    pickTargets(engine, s, seat, t.trigger()));
            case PendingDecision.OpenGameState o -> openState(engine, s, seat, o.activatable());
            case PendingDecision.DiscardExcess x -> new Action.Discard(discard(engine, s, x));
            case PendingDecision.SelectCards x -> new Action.Select(select(x));
            case PendingDecision.DuelOver o -> new Action.Pass();
        };
    }

    // ------------------------------------------------------------------ réponses

    private Action respond(DuelEngine engine, DuelState s, int seat, String trigger, List<ActivatableEffect> options) {
        if (level == BotDifficulty.BEGINNER || options.isEmpty()) return new Action.Pass();
        boolean opponentAction = trigger != null && (trigger.startsWith("attack:") || trigger.startsWith("summon:"));
        ChainLink top = s.chain().isEmpty() ? null : s.chain().top();
        boolean opponentChain = top != null && top.controller() != seat;
        // Expert+ : les Pièges sont gardés pour une attaque / une invocation adverse ou pour répondre à l'adversaire
        if (level.atLeast(BotDifficulty.EXPERT) && !opponentAction && !opponentChain) return new Action.Pass();
        List<ActivatableEffect> ordered = new ArrayList<>(options);
        if (level == BotDifficulty.MASTER && opponentChain)                  // Maître : Contre-Pièges d'abord
            ordered.sort(Comparator.comparingInt(e -> isCounter(s.card(e.uid())) ? 0 : 1));
        for (ActivatableEffect e : ordered) {
            if (level == BotDifficulty.EXPERT && isCounter(s.card(e.uid())) && !opponentChain) continue;
            List<Integer> targets = pickTargets(engine, s, seat, e);
            boolean hitsOpponent = targets.stream().allMatch(t -> s.card(t).controller() != seat);
            if (targets.size() >= e.minTargets() && (e.maxTargets() == 0 || hitsOpponent))
                return new Action.Activate(e.uid(), e.effectKey(), targets);
        }
        return new Action.Pass();
    }

    // ------------------------------------------------------------------ tour du bot

    private Action openState(DuelEngine engine, DuelState s, int seat, List<ActivatableEffect> options) {
        PlayerState me = s.player(seat);
        if (s.phase() == Phase.MAIN1) {
            if (level == BotDifficulty.BEGINNER) return synchro(engine, s, seat).orElseGet(() -> beginnerMain(engine, s, seat, options));
            if (level.atLeast(BotDifficulty.MASTER)) {
                Optional<Action> flip = flip(engine, s, seat);
                if (flip.isPresent()) return flip.get();
            }
            Optional<Action> synchro = synchro(engine, s, seat);
            if (synchro.isPresent()) return synchro.get();
            Optional<Action> summon = bestSummon(engine, s, seat);
            if (summon.isPresent()) return summon.get();
            for (ActivatableEffect e : options) {
                CardInstance c = s.card(e.uid());
                if (!c.data.isSpell()) continue;
                List<Integer> targets = pickTargets(engine, s, seat, e);
                if (targets.size() < e.minTargets()) continue;
                if (level.atLeast(BotDifficulty.EXPERT) && !targets.isEmpty() && !isBeneficial(c)
                        && targets.stream().anyMatch(t -> s.card(t).controller() == seat)) continue;   // jamais contre soi
                return new Action.Activate(e.uid(), e.effectKey(), targets);
            }
            for (CardInstance c : me.hand()) {
                if (c.data.isTrap() && me.freeSpellTrapZone() >= 0) return new Action.SetSpellTrap(c.uid);
            }
        }
        if (s.phase() == Phase.BATTLE && s.battleStep() == BattleStep.BATTLE) {
            Optional<Action> attack = level == BotDifficulty.BEGINNER ? beginnerAttack(s, seat)
                    : level.atLeast(BotDifficulty.EXPERT) ? smartAttack(engine, s, seat) : bestAttack(engine, s, seat);
            if (attack.isPresent()) return attack.get();
        }
        if (s.phase() == Phase.MAIN2 && level.atLeast(BotDifficulty.EXPERT)) {
            Optional<Action> guard = guardPositions(engine, s, seat);
            if (guard.isPresent()) return guard.get();
        }
        return new Action.NextPhase();
    }

    /** Débutant : un monstre au hasard (une fois sur deux), une Magie au hasard, pas de Piège posé. */
    private Action beginnerMain(DuelEngine engine, DuelState s, int seat, List<ActivatableEffect> options) {
        PlayerState me = s.player(seat);
        if (!me.normalSummonUsed() && rng.nextBoolean()) {
            for (CardInstance g : me.monsters()) if (engine.canGeminiSummon(seat, g)) return new Action.NormalSummon(g.uid, List.of());
            List<CardInstance> field = tributable(engine, me, seat);
            List<CardInstance> ok = me.hand().stream().filter(c -> SummonRules.canBeNormalSummoned(c.data) && engine.summonConditionMet(c, seat)).filter(c -> {
                int t = SummonRules.tributesRequired(c.data.monster().level());
                return t == 0 ? me.freeMonsterZone() >= 0 : field.size() >= t;
            }).toList();
            if (!ok.isEmpty()) {
                CardInstance c = ok.get(rng.nextInt(ok.size()));
                int t = SummonRules.tributesRequired(c.data.monster().level());
                List<Integer> tributes = new ArrayList<>(field.stream().map(m -> m.uid).toList());
                if (engine.borrowedTribute(seat) == null) java.util.Collections.shuffle(tributes, new java.util.Random(rng.nextLong()));
                return new Action.NormalSummon(c.uid, tributes.subList(0, t));
            }
        }
        List<ActivatableEffect> spells = options.stream().filter(e -> s.card(e.uid()).data.isSpell()).toList();
        if (!spells.isEmpty() && rng.nextInt(3) == 0) {
            ActivatableEffect e = spells.get(rng.nextInt(spells.size()));
            List<Integer> c = new ArrayList<>(e.targetCandidates());
            java.util.Collections.shuffle(c, new java.util.Random(rng.nextLong()));
            if (c.size() >= e.minTargets()) return new Action.Activate(e.uid(), e.effectKey(), c.subList(0, e.minTargets()));
        }
        return new Action.NextPhase();
    }

    /** Débutant : attaque au hasard (parfois pas du tout), même contre plus fort que lui. */
    private Optional<Action> beginnerAttack(DuelState s, int seat) {
        if (s.turnNumber() <= 1 || rng.nextInt(4) == 0) return Optional.empty();
        List<CardInstance> theirs = s.player(DuelState.opponentOf(seat)).monsters();
        for (CardInstance a : s.player(seat).monsters()) {
            if (a.position() != BattlePosition.FACE_UP_ATTACK || a.attacksThisTurn() > 0) continue;
            if (theirs.isEmpty()) return Optional.of(new Action.DeclareAttack(a.uid, Action.DeclareAttack.DIRECT));
            return Optional.of(new Action.DeclareAttack(a.uid, theirs.get(rng.nextInt(theirs.size())).uid));
        }
        return Optional.empty();
    }

    /** Valeur d'un monstre adverse telle que le bot peut la connaître. */
    private static int defenseValue(DuelEngine engine, CardInstance t) {
        if (t.position().isAttack()) return engine.effectiveAtk(t);
        return t.isFaceUp() ? engine.effectiveDef(t) : HIDDEN_ESTIMATE;
    }

    private static int threat(DuelEngine engine, CardInstance t) {
        return t.isFaceUp() ? engine.effectiveAtk(t) : HIDDEN_ESTIMATE;
    }

    private static int strongestOpponentAtk(DuelEngine engine, DuelState s, int seat) {
        return s.player(DuelState.opponentOf(seat)).monsters().stream()
                .filter(m -> m.position().isAttack()).mapToInt(engine::effectiveAtk).max().orElse(0);
    }

    /** Sacrifices possibles, du plus faible au plus fort (Jetons Ojama exclus) ; Soul Exchange : le monstre adverse imposé d'abord. */
    private static List<CardInstance> tributable(DuelEngine engine, PlayerState me, int seat) {
        List<CardInstance> out = new ArrayList<>(me.monsters().stream().filter(m -> !engine.cannotBeTributed(m, true)).toList());
        out.sort(Comparator.comparingInt(engine::effectiveAtk));
        CardInstance lent = engine.borrowedTribute(seat);
        if (lent == null || engine.cannotBeTributed(lent, true)) return out;
        if (me.freeMonsterZone() < 0) return new ArrayList<>();            // ce Sacrifice ne libère aucune de nos zones
        out.addFirst(lent);
        return out;
    }

    /** Invocation Synchro la plus forte, si le Synchro bat chacun de ses matériels (le Débutant aussi). */
    static Optional<Action> synchro(DuelEngine engine, DuelState s, int seat) {
        return engine.synchroOptions(seat).stream()
                .filter(o -> o.materialUids().stream().allMatch(u -> engine.effectiveAtk(s.card(u)) <= s.card(o.extraUid()).data.monster().atk()))
                .max(Comparator.comparingInt(o -> s.card(o.extraUid()).data.monster().atk())).map(o -> (Action) o);
    }

    private Optional<Action> bestSummon(DuelEngine engine, DuelState s, int seat) {
        PlayerState me = s.player(seat);
        if (me.normalSummonUsed()) return Optional.empty();
        for (CardInstance g : me.monsters()) if (engine.canGeminiSummon(seat, g)) return Optional.of(new Action.NormalSummon(g.uid, List.of()));
        List<CardInstance> fieldByAtk = tributable(engine, me, seat);
        Optional<CardInstance> best = me.hand().stream()
                .filter(c -> SummonRules.canBeNormalSummoned(c.data) && engine.summonConditionMet(c, seat))
                .filter(c -> {
                    int t = SummonRules.tributesRequired(c.data.monster().level());
                    if (t == 0) return me.freeMonsterZone() >= 0;
                    if (fieldByAtk.size() < t) return false;
                    if (!level.atLeast(BotDifficulty.EXPERT)) return true;
                    // Expert : on ne sacrifie que si le nouveau monstre vaut plus que ce qu'on perd
                    int lost = fieldByAtk.subList(0, t).stream().filter(m -> m.controller() == seat).mapToInt(engine::effectiveAtk).sum();
                    return c.data.monster().atk() > lost;
                })
                .max(Comparator.comparingInt(c -> c.data.monster().atk()));
        if (best.isEmpty()) return Optional.empty();
        CardInstance c = best.get();
        int t = SummonRules.tributesRequired(c.data.monster().level());
        List<Integer> tributes = fieldByAtk.subList(0, t).stream().map(m -> m.uid).toList();
        if (level.atLeast(BotDifficulty.EXPERT) && c.data.monster().atk() < strongestOpponentAtk(engine, s, seat)
                && c.data.monster().def() >= c.data.monster().atk() - 400)
            return Optional.of(new Action.SetMonster(c.uid, tributes));          // trop faible : posé en défense
        return Optional.of(new Action.NormalSummon(c.uid, tributes));
    }

    /** Confirmé : premier attaquant qui bat la cible la plus forte qu'il peut battre. */
    private static Optional<Action> bestAttack(DuelEngine engine, DuelState s, int seat) {
        if (s.turnNumber() <= 1) return Optional.empty();
        List<CardInstance> theirs = s.player(DuelState.opponentOf(seat)).monsters();
        for (CardInstance a : s.player(seat).monsters()) {
            if (a.position() != BattlePosition.FACE_UP_ATTACK || a.attacksThisTurn() > 0) continue;
            int atk = engine.effectiveAtk(a);
            if (theirs.isEmpty()) return Optional.of(new Action.DeclareAttack(a.uid, Action.DeclareAttack.DIRECT));
            Optional<CardInstance> target = theirs.stream()
                    .filter(t -> atk > defenseValue(engine, t))
                    .max(Comparator.comparingInt(engine::effectiveAtk));
            if (target.isPresent()) return Optional.of(new Action.DeclareAttack(a.uid, target.get().uid));
        }
        return Optional.empty();
    }

    /**
     * Expert / Maître : la plus grosse menace d'abord, avec le plus PETIT attaquant qui la bat (les gros restent pour
     * la suite) ; attaque directe dès que le terrain adverse est vide. Maître : si les attaques directes suffisent à
     * gagner, elles passent avant tout.
     */
    private Optional<Action> smartAttack(DuelEngine engine, DuelState s, int seat) {
        if (s.turnNumber() <= 1) return Optional.empty();
        List<CardInstance> attackers = s.player(seat).monsters().stream()
                .filter(a -> a.position() == BattlePosition.FACE_UP_ATTACK && a.attacksThisTurn() == 0)
                .sorted(Comparator.comparingInt(engine::effectiveAtk)).toList();
        if (attackers.isEmpty()) return Optional.empty();
        List<CardInstance> theirs = new ArrayList<>(s.player(DuelState.opponentOf(seat)).monsters());
        if (theirs.isEmpty())
            return Optional.of(new Action.DeclareAttack(attackers.getLast().uid, Action.DeclareAttack.DIRECT));
        theirs.sort(Comparator.comparingInt((CardInstance t) -> threat(engine, t)).reversed());
        for (CardInstance t : theirs) {
            int need = defenseValue(engine, t);
            for (CardInstance a : attackers)
                if (engine.effectiveAtk(a) > need) return Optional.of(new Action.DeclareAttack(a.uid, t.uid));
        }
        if (level == BotDifficulty.MASTER) {
            // échange à égalité contre une menace qui ferait plus de dégâts que notre monstre (on la retire du jeu)
            for (CardInstance t : theirs)
                for (CardInstance a : attackers)
                    if (t.position().isAttack() && engine.effectiveAtk(a) == engine.effectiveAtk(t) && engine.effectiveAtk(t) >= 1500)
                        return Optional.of(new Action.DeclareAttack(a.uid, t.uid));
        }
        return Optional.empty();
    }

    /** Main 2 (Expert+) : un monstre en ATK qui se ferait battre au prochain tour repasse en DEF si sa DEF tient mieux. */
    private static Optional<Action> guardPositions(DuelEngine engine, DuelState s, int seat) {
        int danger = strongestOpponentAtk(engine, s, seat);
        if (danger == 0) return Optional.empty();
        for (CardInstance m : s.player(seat).monsters()) {
            if (m.position() != BattlePosition.FACE_UP_ATTACK || m.summonedThisTurn() || m.positionChangedThisTurn()
                    || m.attacksThisTurn() > 0) continue;
            if (engine.effectiveAtk(m) < danger && engine.effectiveDef(m) > engine.effectiveAtk(m))
                return Optional.of(new Action.ChangePosition(m.uid));
        }
        return Optional.empty();
    }

    /** Maître : retourne un monstre posé s'il bat (en ATK) tout ce que l'adversaire montre. */
    private static Optional<Action> flip(DuelEngine engine, DuelState s, int seat) {
        int danger = strongestOpponentAtk(engine, s, seat);
        for (CardInstance m : s.player(seat).monsters()) {
            if (m.position() != BattlePosition.FACE_DOWN_DEFENSE || m.turnPlaced() >= s.turnNumber()) continue;
            if (m.data.isMonster() && m.data.monster().atk() > danger) return Optional.of(new Action.FlipSummon(m.uid));
        }
        return Optional.empty();
    }

    // ------------------------------------------------------------------ choix

    private List<Integer> discard(DuelEngine engine, DuelState s, PendingDecision.DiscardExcess x) {
        List<Integer> hand = new ArrayList<>(x.handUids());
        if (level == BotDifficulty.BEGINNER) {
            java.util.Collections.shuffle(hand, new java.util.Random(rng.nextLong()));
            return hand.subList(0, x.count());
        }
        if (level.atLeast(BotDifficulty.MASTER)) {
            // garde Magies/Pièges et gros monstres : défausse les monstres les plus faibles d'abord
            hand.sort(Comparator.comparingInt(uid -> {
                CardInstance c = s.card(uid);
                return c.data.isMonster() ? c.data.monster().atk() : 5000;
            }));
            return hand.subList(0, x.count());
        }
        return hand.subList(hand.size() - x.count(), hand.size());        // les dernières cartes piochées
    }

    private List<Integer> select(PendingDecision.SelectCards x) {
        if (x.isOption() && x.candidates().size() > 6) return List.of(rng.nextInt(x.candidates().size()));   // Type, nom, zone déclarés
        if (level != BotDifficulty.BEGINNER) return x.candidates().subList(0, x.min());
        List<Integer> c = new ArrayList<>(x.candidates());
        java.util.Collections.shuffle(c, new java.util.Random(rng.nextLong()));
        return c.subList(0, x.min());
    }

    private static boolean isCounter(CardInstance c) {
        return c.data.isTrap() && c.data.trapType() == TrapType.COUNTER;
    }

    private static boolean isBeneficial(CardInstance src) {
        return src.data.isSpell() && src.data.spellType() == SpellType.EQUIP;
    }

    /**
     * Cibles : Débutant = au hasard ; sinon d'abord les cartes adverses (ou les siennes pour un Équipement) ;
     * Expert+ : parmi elles, la plus grosse menace (ou, pour un Équipement, son meilleur monstre).
     */
    List<Integer> pickTargets(DuelEngine engine, DuelState s, int seat, ActivatableEffect e) {
        if (e.maxTargets() == 0) return List.of();
        List<Integer> sorted = new ArrayList<>(e.targetCandidates());
        if (level == BotDifficulty.BEGINNER) {
            java.util.Collections.shuffle(sorted, new java.util.Random(rng.nextLong()));
            return sorted.subList(0, Math.min(e.minTargets(), sorted.size()));
        }
        CardInstance src = s.card(e.uid());
        boolean beneficial = isBeneficial(src);
        Comparator<Integer> side = Comparator.comparingInt(uid -> (s.card(uid).controller() == seat) != beneficial ? 1 : 0);
        if (level.atLeast(BotDifficulty.EXPERT))
            side = side.thenComparing(Comparator.comparingInt((Integer uid) -> value(engine, s.card(uid))).reversed());
        sorted.sort(side);
        return sorted.subList(0, Math.min(e.minTargets(), sorted.size()));
    }

    /** Valeur d'une cible (connue) : ATK d'un monstre face recto, estimation sinon. */
    private static int value(DuelEngine engine, CardInstance c) {
        if (c.zone() == com.ygocraft.engine.state.ZoneType.MONSTER_ZONE) return threat(engine, c);
        return 1000;
    }
}
