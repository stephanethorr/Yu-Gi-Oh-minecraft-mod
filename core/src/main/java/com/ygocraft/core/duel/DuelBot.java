package com.ygocraft.core.duel;

import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.chain.ChainLink;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelState;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonRules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
    /** Effets déjà activés ce tour depuis l'état ouvert : jamais deux fois (pas de boucle). */
    private final Set<String> used = new HashSet<>();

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
            case PendingDecision.PlaceTrigger t -> {
                List<Integer> targets = pickTargets(engine, s, seat, t.trigger());
                yield t.optional() && !worth(engine, s, seat, t.trigger(), targets) ? new Action.Pass()
                        : new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), targets);
            }
            case PendingDecision.OpenGameState o -> openState(engine, s, seat, o.activatable());
            case PendingDecision.DiscardExcess x -> new Action.Discard(discard(s, x));
            case PendingDecision.SelectCards x -> new Action.Select(select(engine, s, seat, x));
            case PendingDecision.DuelOver o -> new Action.Pass();
        };
    }

    // ------------------------------------------------------------------ réponses

    /**
     * Seulement face à une attaque, une Invocation ou une activation ADVERSE, et jamais par-dessus son propre maillon.
     * Débutant / Confirmé répondent à la première occasion ; Expert+ gardent leurs cartes contre les vraies menaces.
     */
    private Action respond(DuelEngine engine, DuelState s, int seat, String trigger, List<ActivatableEffect> options) {
        ChainLink top = s.chain().isEmpty() ? null : s.chain().top();
        if (options.isEmpty() || top != null && top.controller() == seat) return new Action.Pass();
        boolean opponentChain = top != null;
        CardInstance event = null;
        if (trigger != null && (trigger.startsWith("attack:") || trigger.startsWith("summon:")))
            event = s.card(Integer.parseInt(trigger.substring(7)));
        if (!opponentChain && (event == null || event.controller() == seat)) return new Action.Pass();
        if (level.atLeast(BotDifficulty.EXPERT) && !opponentChain && trigger.startsWith("summon:")
                && event.isFaceUp() && engine.effectiveAtk(event) < 1500) return new Action.Pass();
        // Expert+ : l'attaque qui échoue toute seule (notre monstre la gagne) ne coûte pas un Piège
        if (level.atLeast(BotDifficulty.EXPERT) && !opponentChain && trigger.startsWith("attack:")) {
            CardInstance target = s.card(engine.attackTarget());
            if (target != null && target.zone() == ZoneType.MONSTER_ZONE && target.isFaceUp() && defenseValue(engine, target) > engine.effectiveAtk(event)) return new Action.Pass();
        }
        List<ActivatableEffect> ordered = new ArrayList<>(options);
        if (level.atLeast(BotDifficulty.MASTER) && opponentChain)            // Maître : Contre-Pièges d'abord
            ordered.sort(Comparator.comparingInt(e -> isCounter(s.card(e.uid())) ? 0 : 1));
        // Légende : contre une seule menace, le piège de masse (Mirror Force…) est gardé s'il a une réponse plus ciblée
        if (level == BotDifficulty.LEGEND && !opponentChain)
            ordered.sort(Comparator.comparingInt(e -> isSweeper(engine, s, e) == (s.player(DuelState.opponentOf(seat)).monsters().size() >= 2) ? 0 : 1));
        for (ActivatableEffect e : ordered) {
            List<Integer> targets = pickTargets(engine, s, seat, e);
            if (worth(engine, s, seat, e, targets)) return new Action.Activate(e.uid(), e.effectKey(), targets);
        }
        return new Action.Pass();
    }

    // ------------------------------------------------------------------ tour du bot

    private Action openState(DuelEngine engine, DuelState s, int seat, List<ActivatableEffect> options) {
        PlayerState me = s.player(seat);
        if (s.phase() == Phase.MAIN1 || s.phase() == Phase.MAIN2) {
            boolean legend = level == BotDifficulty.LEGEND;
            Optional<Action> a = (legend ? forLethal(engine, s, seat) : Optional.<Action>empty())
                    .or(() -> flip(engine, s, seat))
                    .or(() -> synchro(engine, s, seat))
                    .or(() -> spell(engine, s, seat, options, false))
                    .or(() -> legend ? monsterEffect(engine, s, seat, options) : Optional.empty())
                    .or(() -> pendulum(engine, s, seat, options))
                    .or(() -> bestSummon(engine, s, seat))
                    .or(() -> legend ? spell(engine, s, seat, options, true) : Optional.empty())
                    .or(() -> positions(engine, s, seat));
            if (a.isPresent()) return a.get();
            for (CardInstance c : me.hand()) {
                if ((c.data.isTrap() || c.data.isSpell() && c.data.spellType() == SpellType.QUICK_PLAY) && me.freeSpellTrapZone() >= 0
                        && engine.canPayToPlay(seat, c))
                    return new Action.SetSpellTrap(c.uid);
            }
        }
        if (s.phase() == Phase.BATTLE && s.battleStep() == BattleStep.BATTLE) {
            Optional<Action> attack = attack(engine, s, seat);
            if (attack.isPresent()) return attack.get();
        }
        return new Action.NextPhase();
    }

    /**
     * @param equips Légende seulement : les Équipements attendent l'Invocation, pour aller sur le meilleur monstre
     */
    private Optional<Action> spell(DuelEngine engine, DuelState s, int seat, List<ActivatableEffect> options, boolean equips) {
        boolean legend = level == BotDifficulty.LEGEND;
        List<ActivatableEffect> ordered = new ArrayList<>(options);
        if (legend) ordered.sort(Comparator.comparingInt(e -> priority(engine, e)));
        for (ActivatableEffect e : ordered) {
            CardData d = s.card(e.uid()).data;
            if (!d.isSpell() || legend && (d.spellType() == SpellType.EQUIP) != equips) continue;
            String key = s.turnNumber() + ":" + e.uid() + ":" + e.effectKey();
            if (used.contains(key)) continue;
            List<Integer> targets = pickTargets(engine, s, seat, e);
            if (!worth(engine, s, seat, e, targets)) continue;
            used.add(key);
            // Débutant : ne voit pas toujours ce qu'il pourrait faire de sa carte ce tour
            if (level == BotDifficulty.BEGINNER && rng.nextBoolean()) continue;
            return Optional.of(new Action.Activate(e.uid(), e.effectKey(), targets));
        }
        return Optional.empty();
    }

    /** Ordre des Magies : pioche, puis Magies / Pièges adverses, puis monstres adverses, puis Invocations, puis le reste. */
    private static int priority(DuelEngine engine, ActivatableEffect e) {
        EffectDefinition d = engine.effect(e.uid(), e.effectKey());
        if (d == null) return 4;
        return d.drawsCards() ? 0 : d.destroysSpellTraps() != null ? 1 : d.monsterThreat() != null ? 2 : d.specialSummons() ? 3 : 4;
    }

    /**
     * Légende : effets d'Ignition de ses monstres qui piochent, détruisent ou blessent, sans Sacrifice ni paiement de LP.
     * shortcut: le coût est lu dans le texte anglais ; les autres effets (boosts, déplacements) restent inutilisés.
     */
    private Optional<Action> monsterEffect(DuelEngine engine, DuelState s, int seat, List<ActivatableEffect> options) {
        PlayerState them = s.player(DuelState.opponentOf(seat));
        for (ActivatableEffect e : options) {
            CardInstance c = s.card(e.uid());
            EffectDefinition d = engine.effect(e.uid(), e.effectKey());
            if (c.zone() != ZoneType.MONSTER_ZONE || d == null || d.type() != EffectType.IGNITION) continue;
            if (!(d.drawsCards() || d.damageThreat() != null || d.destroysTargets() || d.monsterThreat() != null && !them.monsters().isEmpty()
                    || d.destroysSpellTraps() != null && !them.spellTraps().isEmpty())) continue;
            String t = text(c.data);
            if (t.contains("tribute") || t.contains("pay ")) continue;
            String key = s.turnNumber() + ":" + e.uid() + ":" + e.effectKey();
            if (used.contains(key)) continue;
            List<Integer> targets = pickTargets(engine, s, seat, e);
            if (!worth(engine, s, seat, e, targets)) continue;
            used.add(key);
            return Optional.of(new Action.Activate(e.uid(), e.effectKey(), targets));
        }
        return Optional.empty();
    }

    /** Ce Piège détruit des monstres sans les cibler (Mirror Force, Torrential Tribute). */
    private static boolean isSweeper(DuelEngine engine, DuelState s, ActivatableEffect e) {
        EffectDefinition d = engine.effect(e.uid(), e.effectKey());
        return e.maxTargets() == 0 && d != null && d.monsterThreat() != null && text(s.card(e.uid()).data).contains("monsters");
    }

    /** Invocation Pendule dès qu'elle est possible ; sinon pose une Échelle utile. */
    private Optional<Action> pendulum(DuelEngine engine, DuelState s, int seat, List<ActivatableEffect> options) {
        PlayerState me = s.player(seat);
        List<Integer> ready = engine.pendulumCandidates(seat);
        int free = (int) java.util.stream.IntStream.range(0, PlayerState.MONSTER_ZONES).filter(me::monsterZoneUsable).count();
        if (!ready.isEmpty() && free > 0) {
            List<Integer> chosen = ready.stream()
                    .sorted(Comparator.comparingInt((Integer u) -> s.card(u).data.monster().atk()).reversed())
                    .collect(java.util.ArrayList::new, (l, u) -> { l.add(u); if (l.size() > free || !engine.sameScales(seat, l)) l.removeLast(); },
                            java.util.ArrayList::addAll);
            String key = s.turnNumber() + ":pendulum";
            if (used.add(key)) return Optional.of(new Action.PendulumSummon(chosen));
        }
        List<CardInstance> scales = me.pendulumScales();
        for (ActivatableEffect e : options) {
            if (!e.effectKey().equals(DuelEngine.SCALE_KEY) || scales.size() >= 2) continue;
            CardInstance c = s.card(e.uid());
            if (!scales.isEmpty() && me.hand().stream().noneMatch(m -> m != c && m.data.isMonster() && m.data.monster().level() > Math.min(
                    c.data.monster().pendulumScale(), engine.pendulumScale(scales.getFirst().uid)) && m.data.monster().level() < Math.max(
                    c.data.monster().pendulumScale(), engine.pendulumScale(scales.getFirst().uid)))) continue;
            if (used.add(s.turnNumber() + ":" + e.uid() + ":scale"))
                return Optional.of(new Action.Activate(e.uid(), e.effectKey(), List.of()));
        }
        return Optional.empty();
    }

    // ------------------------------------------------------------------ utilité d'un effet

    private static final Pattern BOOST = Pattern.compile("gains? (\\d+) atk");

    private static String text(CardData d) {
        return d.text() == null ? "" : d.text().toLowerCase(Locale.ROOT);
    }

    /** Effet qu'on vise sur SES cartes : Équipement ou gain d'ATK (hors cartes qui prennent ou affaiblissent l'adversaire). */
    private static boolean beneficial(CardInstance src) {
        String t = text(src.data);
        boolean equip = src.data.isSpell() && src.data.spellType() == SpellType.EQUIP;
        return (equip || BOOST.matcher(t).find()) && !t.contains("your opponent controls") && !t.contains(" loses ")
                && !t.contains("destroy");
    }

    /**
     * L'activation sert-elle à quelque chose ? Jamais un effet nuisible sur ses cartes, ni une destruction qui lui coûte
     * plus qu'à l'adversaire, ni un soin ou un boost sans effet. Aucune carte face verso adverse n'est lue.
     * shortcut: heuristique sur les déclarations de l'effet et le texte anglais, sans simuler la résolution.
     */
    private boolean worth(DuelEngine engine, DuelState s, int seat, ActivatableEffect e, List<Integer> targets) {
        if (targets.size() < e.minTargets() || !engine.targetsAccepted(seat, e.uid(), e.effectKey(), targets)) return false;
        CardInstance src = s.card(e.uid());
        EffectDefinition def = engine.effect(e.uid(), e.effectKey());
        String t = text(src.data);
        PlayerState me = s.player(seat), them = s.player(DuelState.opponentOf(seat));
        boolean good = beneficial(src);
        for (int uid : targets) {
            CardInstance c = s.card(uid);
            if (c.zone().isOnField() && (c.controller() == seat) != good) return false;
        }
        if (def == null) return true;
        if (targets.isEmpty()) {
            if (def.monsterThreat() != null && t.contains("destroy")) {
                if (them.monsters().isEmpty()) return false;
                if (t.contains("monsters on the field") && total(engine, me.monsters()) >= total(engine, them.monsters())) return false;
                // Expert+ : la destruction de masse est gardée pour plusieurs monstres ou une menace qu'il ne bat pas
                if (level.atLeast(BotDifficulty.EXPERT) && src.data.isSpell() && them.monsters().size() < 2
                        && them.monsters().stream().allMatch(m -> me.monsters().stream()
                        .anyMatch(o -> engine.effectiveAtk(o) > threat(engine, m)))) return false;
            }
            if (def.destroysSpellTraps() != null && t.contains("destroy")) {
                long mine = me.spellTraps().stream().filter(c -> c.uid != src.uid).count();
                if (them.spellTraps().size() <= (t.contains("your opponent controls") ? 0 : mine)) return false;
            }
            if (t.contains("cannot declare an attack") && them.monsters().isEmpty()) return false;
        }
        if (def.recoveryThreat() != null && def.damageThreat() == null && !def.drawsCards() && me.lifePoints() >= 8000) return false;
        if (src.data.isSpell() && src.data.spellType() == SpellType.FIELD && t.contains("gain") && me.monsters().isEmpty()) return false;
        // boost temporaire : seulement s'il change l'issue d'un combat
        Matcher boost = BOOST.matcher(t);
        if (good && !targets.isEmpty() && src.data.spellType() != SpellType.EQUIP && boost.find()) {
            int n = Integer.parseInt(boost.group(1));
            return targets.stream().map(s::card).anyMatch(c -> c.zone() == ZoneType.MONSTER_ZONE && them.monsters().stream()
                    .anyMatch(m -> engine.effectiveAtk(c) <= defenseValue(engine, m) && engine.effectiveAtk(c) + n > defenseValue(engine, m)));
        }
        return true;
    }

    private static int total(DuelEngine engine, List<CardInstance> monsters) {
        return monsters.stream().mapToInt(m -> threat(engine, m)).sum();
    }

    // ------------------------------------------------------------------ valeurs

    /** Ce qu'il faut dépasser pour gagner le combat contre ce monstre adverse, tel que le bot peut le savoir. */
    private static int defenseValue(DuelEngine engine, CardInstance t) {
        if (!t.isFaceUp()) return HIDDEN_ESTIMATE;
        return t.position().isAttack() ? engine.effectiveAtk(t) : engine.effectiveDef(t);
    }

    private static int threat(DuelEngine engine, CardInstance t) {
        return t.isFaceUp() ? engine.effectiveAtk(t) : HIDDEN_ESTIMATE;
    }

    /** Plus forte ATK adverse visible (un monstre en Défense peut repasser en Attaque). */
    private static int danger(DuelEngine engine, DuelState s, int seat) {
        return s.player(DuelState.opponentOf(seat)).monsters().stream()
                .filter(CardInstance::isFaceUp).mapToInt(engine::effectiveAtk).max().orElse(0);
    }

    /** Il peut attaquer utilement : terrain adverse vide, ou un monstre qu'il bat. */
    private static boolean useful(DuelEngine engine, DuelState s, int seat, int atk) {
        if (s.turnNumber() <= 1 || atk <= 0) return false;
        List<CardInstance> theirs = s.player(DuelState.opponentOf(seat)).monsters();
        return theirs.isEmpty() || theirs.stream().anyMatch(m -> atk > defenseValue(engine, m));
    }

    /** Sacrifices possibles, du plus faible au plus fort (Jetons Ojama exclus) ; Soul Exchange : le monstre adverse imposé d'abord. */
    private static List<CardInstance> tributable(DuelEngine engine, PlayerState me, int seat) {
        List<CardInstance> out = new ArrayList<>(me.monsters().stream().filter(m -> !engine.cannotBeTributed(m, true)).toList());
        out.sort(Comparator.comparingInt(engine::effectiveAtk));
        CardInstance lent = engine.borrowedTribute(seat);
        engine.state().player(1 - seat).monsters().stream().filter(m -> m != lent && engine.stormTributable(seat, m)
                && !engine.cannotBeTributed(m, true)).findFirst().ifPresent(out::addFirst);
        if (lent == null || engine.cannotBeTributed(lent, true)) return out;
        if (me.freeMonsterZone() < 0) return new ArrayList<>();            // ce Sacrifice ne libère aucune de nos zones
        out.addFirst(lent);
        return out;
    }

    // ------------------------------------------------------------------ monstres

    /** Invocation Synchro la plus forte, si le Synchro bat chacun de ses matériels (le Débutant aussi). */
    static Optional<Action> synchro(DuelEngine engine, DuelState s, int seat) {
        return java.util.stream.Stream.concat(engine.synchroOptions(seat).stream(), engine.xyzOptions(seat).stream())
                .filter(o -> o.materialUids().stream().allMatch(u -> engine.effectiveAtk(s.card(u)) <= s.card(o.extraUid()).data.monster().atk()))
                .max(Comparator.comparingInt(o -> s.card(o.extraUid()).data.monster().atk())).map(o -> (Action) o);
    }

    /**
     * Le meilleur monstre utile : en Attaque s'il tient face à ce qu'on voit ou peut attaquer utilement, sinon le
     * meilleur mur, Posé. Jamais un Sacrifice pour un monstre moins bon (Expert+ : que la somme des Sacrifiés).
     */
    private Optional<Action> bestSummon(DuelEngine engine, DuelState s, int seat) {
        PlayerState me = s.player(seat);
        if (me.normalSummonUsed()) return Optional.empty();
        for (CardInstance g : me.monsters()) if (engine.canGeminiSummon(seat, g)) return Optional.of(new Action.NormalSummon(g.uid, List.of()));
        List<CardInstance> field = tributable(engine, me, seat);
        int danger = danger(engine, s, seat);
        // ce que le moteur accepterait : un monstre qui ne peut qu'être Posé (ou Invoqué) reste dans la bonne colonne
        List<CardInstance> ok = me.hand().stream().filter(c -> c.data.isMonster() && SummonRules.canBeNormalSummoned(c.data))
                .filter(c -> {
                    List<Integer> tributes = tributes(c, field);
                    if (tributes == null) return false;
                    var own = tributes.stream().map(s::card).filter(m -> m.controller() == seat).mapToInt(engine::effectiveAtk);
                    return tributes.isEmpty() || c.data.monster().atk() > own.max().orElse(-1);
                }).toList();
        Comparator<CardInstance> byAtk = Comparator.comparingInt(c -> c.data.monster().atk());
        Optional<CardInstance> attacker = ok.stream()
                .filter(c -> engine.canNormalSummon(seat, c, tributes(c, field), false))
                .filter(c -> !(level.atLeast(BotDifficulty.EXPERT) && (text(c.data).startsWith("flip:") || c.data.monster().atk() < 1500 && c.data.monster().def() > c.data.monster().atk()) && engine.canNormalSummon(seat, c, tributes(c, field), true)))
                .filter(c -> c.data.monster().atk() >= danger
                        || useful(engine, s, seat, c.data.monster().atk())).max(byAtk);
        // Expert+ : au premier tour (personne n'attaque), un petit monstre reste caché plutôt qu'exposé
        if (level.atLeast(BotDifficulty.EXPERT) && s.turnNumber() <= 1 && attacker.isPresent() && attacker.get().data.monster().atk() < 1800
                && engine.canNormalSummon(seat, attacker.get(), tributes(attacker.get(), field), true)) attacker = Optional.empty();
        if (attacker.isPresent())
            return Optional.of(new Action.NormalSummon(attacker.get().uid, tributes(attacker.get(), field)));
        return ok.stream().filter(c -> engine.canNormalSummon(seat, c, tributes(c, field), true))
                .max(Comparator.<CardInstance>comparingInt(m -> m.data.monster().def()).thenComparing(byAtk))
                .map(c -> new Action.SetMonster(c.uid, tributes(c, field)));
    }

    /** Les Sacrifices les plus faibles pour ce monstre, ou null s'il n'y en a pas assez. */
    private static List<Integer> tributes(CardInstance c, List<CardInstance> field) {
        int t = SummonRules.tributesRequired(c.data.monster().level());
        return field.size() < t ? null : field.subList(0, t).stream().map(m -> m.uid).toList();
    }

    /**
     * En Attaque face à plus fort sans attaque utile (ou après la Battle Phase) : en Défense. En Défense et capable
     * d'attaquer sans s'exposer : en Attaque.
     */
    private static Optional<Action> positions(DuelEngine engine, DuelState s, int seat) {
        int danger = danger(engine, s, seat);
        boolean main1 = s.phase() == Phase.MAIN1;
        for (CardInstance m : s.player(seat).monsters()) {
            if (m.attacksThisTurn() > 0 || !engine.canChangePosition(seat, m)) continue;
            int atk = engine.effectiveAtk(m);
            boolean change = m.position() == BattlePosition.FACE_UP_ATTACK
                    ? atk < danger && !(main1 && useful(engine, s, seat, atk))
                    : main1 && atk > 0 && atk >= danger && useful(engine, s, seat, atk);
            if (change) return Optional.of(new Action.ChangePosition(m.uid));
        }
        return Optional.empty();
    }

    /**
     * Retourne un monstre Posé qui frappera directement (terrain adverse vide) ou, à partir d'Expert, qui bat tout ce
     * que l'adversaire montre. Sur un terrain vide, pas les effets FLIP : ils se retourneraient contre lui.
     */
    private Optional<Action> flip(DuelEngine engine, DuelState s, int seat) {
        if (s.phase() != Phase.MAIN1 || s.turnNumber() <= 1) return Optional.empty();
        boolean empty = s.player(DuelState.opponentOf(seat)).monsters().isEmpty();
        if (!empty && !level.atLeast(BotDifficulty.EXPERT)) return Optional.empty();
        int danger = danger(engine, s, seat);
        for (CardInstance m : s.player(seat).monsters()) {
            if (m.position() != BattlePosition.FACE_DOWN_DEFENSE || !m.data.isMonster() || !engine.canFlipSummon(seat, m)) continue;
            int atk = m.data.monster().atk();
            if (empty ? atk > 0 && !text(m.data).contains("flip:") : atk > danger && useful(engine, s, seat, atk))
                return Optional.of(new Action.FlipSummon(m.uid));
        }
        return Optional.empty();
    }

    // ------------------------------------------------------------------ attaques

    /**
     * Jamais un combat perdant (ATK / DEF réelles du moteur). Attaque directe dès qu'elle est permise. Débutant : une
     * cible au hasard parmi celles qu'il bat, et il lui arrive d'en oublier une. Confirmé : la plus grosse cible qu'il
     * bat. Expert+ : la plus grosse menace avec le plus PETIT attaquant qui la bat. Maître : échange aussi à égalité
     * contre une grosse menace.
     */
    private Optional<Action> attack(DuelEngine engine, DuelState s, int seat) {
        List<CardInstance> attackers = new ArrayList<>(s.player(seat).monsters());
        if (level == BotDifficulty.LEGEND) return plannedAttack(engine, s, seat);
        if (level.atLeast(BotDifficulty.EXPERT)) attackers.sort(Comparator.comparingInt(engine::effectiveAtk));
        List<CardInstance> theirs = new ArrayList<>(s.player(DuelState.opponentOf(seat)).monsters());
        theirs.sort(Comparator.comparingInt((CardInstance t) -> threat(engine, t)).reversed());
        for (CardInstance a : attackers)
            if (engine.effectiveAtk(a) > 0 && engine.canAttack(seat, a.uid, Action.DeclareAttack.DIRECT))
                return Optional.of(new Action.DeclareAttack(a.uid, Action.DeclareAttack.DIRECT));
        if (level == BotDifficulty.BEGINNER) {
            for (CardInstance a : attackers) {
                List<CardInstance> beaten = theirs.stream().filter(t -> engine.effectiveAtk(a) > defenseValue(engine, t)
                        && engine.canAttack(seat, a.uid, t.uid)).toList();
                if (!beaten.isEmpty() && rng.nextInt(3) > 0)
                    return Optional.of(new Action.DeclareAttack(a.uid, beaten.get(rng.nextInt(beaten.size())).uid));
            }
            return Optional.empty();
        }
        for (CardInstance t : theirs)
            for (CardInstance a : attackers)
                // Expert+ : il sonde aussi un monstre Posé avec un attaquant moyen
                if ((engine.effectiveAtk(a) > defenseValue(engine, t) || level.atLeast(BotDifficulty.EXPERT) && !t.isFaceUp()
                        && engine.effectiveAtk(a) >= (level == BotDifficulty.MASTER ? 1000 : 1400)) && engine.canAttack(seat, a.uid, t.uid))
                    return Optional.of(new Action.DeclareAttack(a.uid, t.uid));
        if (level == BotDifficulty.MASTER) {
            for (CardInstance t : theirs)
                for (CardInstance a : attackers)
                    if (t.isFaceUp() && t.position().isAttack() && engine.effectiveAtk(a) == engine.effectiveAtk(t)
                            && engine.effectiveAtk(t) >= 1500 && engine.canAttack(seat, a.uid, t.uid))
                        return Optional.of(new Action.DeclareAttack(a.uid, t.uid));
        }
        return Optional.empty();
    }

    // ------------------------------------------------------------------ plan d'attaque (Légende)

    /** Un monstre adverse tel que le plan le voit : {@code value} à dépasser (inconnue, donc estimée, s'il est Posé). */
    private record Foe(int uid, int value, boolean attackPosition, boolean hidden, int threat) {}

    private record Plan(double score, boolean lethal, int attacker, int target) {}

    private static final double LETHAL = 1e9;

    private static List<Foe> foes(DuelEngine engine, DuelState s, int seat) {
        return s.player(DuelState.opponentOf(seat)).monsters().stream()
                .map(t -> new Foe(t.uid, defenseValue(engine, t), t.isFaceUp() && t.position().isAttack(), !t.isFaceUp(), threat(engine, t)))
                .sorted(Comparator.comparingInt(Foe::threat).reversed()).toList();
    }

    /** La meilleure suite d'attaques : le létal d'abord, sinon le plus de menaces détruites et de dommages. */
    private Optional<Action> plannedAttack(DuelEngine engine, DuelState s, int seat) {
        Plan p = plan(engine, s.player(seat).monsters(), foes(engine, s, seat), 0, 0,
                s.player(DuelState.opponentOf(seat)).lifePoints(), seat, true);
        return p.attacker() < 0 ? Optional.empty() : Optional.of(new Action.DeclareAttack(p.attacker(), p.target()));
    }

    /**
     * Recherche exhaustive (5 attaquants, 5 cibles au plus). {@code real} = premier coup d'une Battle Phase : le moteur
     * doit l'accepter. Un monstre Posé n'est jamais compté dans un létal.
     * shortcut: ni les Pièges adverses ni les attaques multiples ne sont prévus ; le plan est refait après chaque attaque.
     */
    private static Plan plan(DuelEngine engine, List<CardInstance> attackers, List<Foe> foes, int usedA, int gone, int lp,
                             int seat, boolean real) {
        Plan best = new Plan(0, false, -1, -1);
        boolean clear = gone == (1 << foes.size()) - 1;
        for (int i = 0; i < attackers.size(); i++) {
            CardInstance a = attackers.get(i);
            int atk = engine.effectiveAtk(a);
            if ((usedA & 1 << i) != 0 || atk <= 0) continue;
            for (int j = -1; j < foes.size(); j++) {
                Foe f = j < 0 ? null : foes.get(j);
                if (f != null && (gone & 1 << j) != 0) continue;
                int target = f == null ? Action.DeclareAttack.DIRECT : f.uid();
                if (real ? !engine.canAttack(seat, a.uid, target) : f == null && !clear) continue;
                double gain;
                int damage = 0, taken = 0;
                if (f == null) gain = damage = atk;
                else if (f.hidden()) {                              // sonder avec le plus fort : le plus de chances
                    if (atk < 1000) continue;
                    gain = 100 + atk / 10.0;
                    taken = 1 << j;
                } else if (atk > f.value()) {
                    damage = f.attackPosition() ? atk - f.value() : 0;
                    gain = 1000 + f.threat() + damage - atk / 1000.0;       // à dommages égaux, le plus petit suffisant
                    taken = 1 << j;
                } else continue;
                if (damage >= lp) return new Plan(LETHAL, true, a.uid, target);
                Plan next = plan(engine, attackers, foes, usedA | 1 << i, gone | taken, lp - damage, seat, false);
                boolean lethal = next.lethal() && (f == null || !f.hidden());
                double score = lethal ? LETHAL : gain + (next.lethal() ? 0 : next.score());
                if (score > best.score()) best = new Plan(score, lethal, a.uid, target);
            }
        }
        return best;
    }

    /**
     * Légende, Main Phase 1 : si le létal est là en comptant ses monstres encore en Défense, il les passe en Attaque
     * (ou les retourne) avant toute autre chose.
     */
    private Optional<Action> forLethal(DuelEngine engine, DuelState s, int seat) {
        if (s.phase() != Phase.MAIN1 || s.turnNumber() <= 1) return Optional.empty();
        List<CardInstance> ready = s.player(seat).monsters().stream().filter(m -> m.position() == BattlePosition.FACE_UP_ATTACK
                || engine.canChangePosition(seat, m) || engine.canFlipSummon(seat, m)).toList();
        if (!plan(engine, ready, foes(engine, s, seat), 0, 0, s.player(DuelState.opponentOf(seat)).lifePoints(), seat, false).lethal())
            return Optional.empty();
        for (CardInstance m : ready) {
            if (m.position() == BattlePosition.FACE_UP_ATTACK || engine.effectiveAtk(m) <= 0) continue;
            if (engine.canChangePosition(seat, m)) return Optional.of(new Action.ChangePosition(m.uid));
            if (engine.canFlipSummon(seat, m)) return Optional.of(new Action.FlipSummon(m.uid));
        }
        return Optional.empty();
    }

    // ------------------------------------------------------------------ choix

    /** Défausse les monstres les plus faibles d'abord ; Magies et Pièges sont gardés. */
    private static List<Integer> discard(DuelState s, PendingDecision.DiscardExcess x) {
        List<Integer> hand = new ArrayList<>(x.handUids());
        hand.sort(Comparator.comparingInt(uid -> {
            CardInstance c = s.card(uid);
            return c.data.isMonster() ? c.data.monster().atk() : 5000;
        }));
        return hand.subList(0, x.count());
    }

    /** Coût (Sacrifice, défausse) : ses cartes les moins chères ; sinon l'adverse d'abord, la plus forte. */
    private List<Integer> select(DuelEngine engine, DuelState s, int seat, PendingDecision.SelectCards x) {
        if (x.isOption()) return x.candidates().size() > 6 ? List.of(rng.nextInt(x.candidates().size()))  // Type, nom, zone déclarés
                : x.candidates().subList(0, x.min());
        List<Integer> suggested = engine.pendingSuggestedSelection();
        if (suggested != null) return suggested;
        String prompt = x.promptKey().toLowerCase(Locale.ROOT);
        Comparator<Integer> byValue = Comparator.comparingInt(uid -> value(engine, seat, s.card(uid)));
        Comparator<Integer> mine = Comparator.comparingInt(uid -> s.card(uid) != null && s.card(uid).controller() == seat ? 1 : 0);
        List<Integer> c = new ArrayList<>(x.candidates());
        c.sort(prompt.contains("tribute") || prompt.contains("discard") ? byValue : mine.thenComparing(byValue.reversed()));
        if (engine.pendingTargetsAllowed(c.subList(0, x.min()))) return c.subList(0, x.min());
        for (int mask = 1; mask < 1 << Math.min(c.size(), 12); mask++) {       // « total des Niveaux = N » : 1er ensemble accepté
            List<Integer> set = new ArrayList<>();
            for (int i = 0; i < c.size() && i < 12; i++) if ((mask & 1 << i) != 0) set.add(c.get(i));
            if (set.size() >= x.min() && set.size() <= x.max() && engine.pendingTargetsAllowed(set)) return set;
        }
        List<Integer> any = c.size() > 12 ? acceptedSet(engine, c, new ArrayList<>(), 0, x.min()) : null;   // au-delà des 12 préférées
        return any != null ? any : c.subList(0, x.min());
    }

    private static List<Integer> acceptedSet(DuelEngine engine, List<Integer> from, List<Integer> chosen, int start, int size) {
        if (chosen.size() == size) return engine.pendingTargetsAllowed(chosen) ? chosen : null;
        if (size > 3) return null;                       // shortcut: au-delà de 3 cartes la recherche complète coûte trop cher
        for (int i = start; i < from.size(); i++) {
            chosen.add(from.get(i));
            if (acceptedSet(engine, from, chosen, i + 1, size) != null) return chosen;
            chosen.removeLast();
        }
        return null;
    }

    private static boolean isCounter(CardInstance c) {
        return c.data.isTrap() && c.data.trapType() == TrapType.COUNTER;
    }

    /** Les cibles préférées : ses cartes pour un bienfait, celles de l'adversaire sinon, la plus forte d'abord. */
    List<Integer> pickTargets(DuelEngine engine, DuelState s, int seat, ActivatableEffect e) {
        if (e.maxTargets() == 0) return List.of();
        List<Integer> sorted = new ArrayList<>(e.targetCandidates());
        boolean good = beneficial(s.card(e.uid()));
        Comparator<Integer> side = Comparator.comparingInt(uid -> {
            CardInstance c = s.card(uid);
            return c.zone().isOnField() && (c.controller() == seat) != good ? 1 : 0;
        });
        // Légende : à ATK égale, un monstre à effet visible est la plus grosse menace (ou le meilleur à reprendre)
        Comparator<Integer> byValue = Comparator.comparingInt(uid -> value(engine, seat, s.card(uid))
                + (level == BotDifficulty.LEGEND && effectMonster(s.card(uid), seat) ? 300 : 0));
        sorted.sort(side.thenComparing(byValue.reversed()));
        List<Integer> best = sorted.subList(0, Math.min(e.minTargets(), sorted.size()));
        if (engine.targetsAccepted(seat, e.uid(), e.effectKey(), best)) return best;
        // règle d'ensemble (Dark Cat : 2 adverses + 1 à soi) : premier ensemble accepté, les préférées d'abord
        List<Integer> legal = firstAccepted(engine, seat, e, sorted, new ArrayList<>(), 0);
        return legal == null ? best : legal;
    }

    private static List<Integer> firstAccepted(DuelEngine engine, int seat, ActivatableEffect e, List<Integer> from,
                                               List<Integer> chosen, int start) {
        if (chosen.size() == e.minTargets()) return engine.targetsAccepted(seat, e.uid(), e.effectKey(), chosen) ? chosen : null;
        for (int i = start; i < from.size(); i++) {
            chosen.add(from.get(i));
            if (firstAccepted(engine, seat, e, from, chosen, i + 1) != null) return chosen;
            chosen.removeLast();
        }
        return null;
    }

    private static boolean effectMonster(CardInstance c, int seat) {
        boolean visible = c.controller() == seat || c.isFaceUp() || c.zone() == ZoneType.GRAVEYARD;
        return visible && c.data.isMonster() && !c.data.isNormalMonster();
    }

    /** Valeur d'une carte telle que le bot peut la connaître : une carte adverse cachée n'est pas lue. */
    private static int value(DuelEngine engine, int seat, CardInstance c) {
        if (c == null) return 0;
        if (c.controller() != seat && !c.isFaceUp() && c.zone() != ZoneType.GRAVEYARD) return HIDDEN_ESTIMATE;
        if (c.zone() == ZoneType.MONSTER_ZONE) return engine.effectiveAtk(c);
        return c.data.isMonster() ? c.data.monster().atk() : 1000;
    }
}
