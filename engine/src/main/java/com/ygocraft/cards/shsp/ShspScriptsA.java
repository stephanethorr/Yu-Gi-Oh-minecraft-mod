package com.ygocraft.cards.shsp;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.summon.SummonType;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

/** Shadow Specters, lot A : les « Ghostrick » et les cartes voisines. */
final class ShspScriptsA {
    private ShspScriptsA() {}

    static void register(CardScriptRegistry r) {
        ghostrickMonsters(r);
        ghostrickCards(r);
        others(r);
    }

    private static void ghostrickMonsters(CardScriptRegistry r) {
        // Ghostrick Ghoul
        r.register(SimpleScript.of(85463083L, needsGhostrick(), hide(),
                on("howl", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN1)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && ghostrick(c)))
                        .cost(Cost.of(ctx -> true, ctx -> {                        // serment : dès l'activation (EDOPro)
                            int uid = ctx.target(0).uid, life = ctx.target(0).incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK,
                                    (c2, c) -> c.controller() == c2.controller() && (c.uid != uid || c.incarnation() != life));
                        }))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int sum = ctx.state().allCards().stream().filter(c -> up(c) && ghostrick(c))
                                    .mapToInt(ctx::originalAtk).sum();
                            ctx.setFinalAtkUntilTurn(t, sum, ctx.state().turnNumber() + 1);
                        }).build()));

        // Ghostrick Lantern
        r.register(SimpleScript.of(54512827L, needsGhostrick(), hide(),
                on("guard", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> (e instanceof DuelEvent.AttackDeclared || e instanceof DuelEvent.AttackRedirected)
                                && ctx.source().zone() == ZoneType.HAND
                                && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent()
                                && (ctx.attackTarget() == null || ownGhostrick(ctx, ctx.attackTarget())))
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.negateAttack() && ctx.source().zone() == ZoneType.HAND && room(ctx)
                                    && ctx.canBeSpecialSummoned(ctx.source()))
                                ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
                        }).build()));

        // Ghostrick Specter — destruction par l'adversaire (effet, ou combat pendant SON tour : c'est lui qui attaque).
        r.register(SimpleScript.of(81907872L, needsGhostrick(), hide(),
                on("haunt", EffectType.TRIGGER).optional().canMissTiming().allowedInDamageStep().specialSummons().drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && ctx.source().zone() == ZoneType.HAND
                                && lostGhostrick(ctx, d))
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source())
                                && !ctx.state().player(ctx.controller()).deck().isEmpty())
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source())
                                    && ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE))
                                ctx.draw(ctx.controller(), 1);
                        }).build()));

        // Ghostrick Witch
        r.register(SimpleScript.of(27491571L, needsGhostrick(), hide(),
                on("turn_down", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.faceDownAllowed())
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && !c.isToken()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.changePosition(t, BattlePosition.FACE_DOWN_DEFENSE);
                        }).build()));

        // Ghostrick Yuki-onna
        r.register(SimpleScript.of(54490275L, needsGhostrick(), hide(),
                on("frost", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.faceDownAllowed() && killer(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance k = killer(ctx);
                            if (k == null || !ctx.faceDownAllowed()) return;
                            ctx.changePosition(k, BattlePosition.FACE_DOWN_DEFENSE);
                            if (k.isFaceUp()) return;
                            int uid = k.uid, life = k.incarnation();
                            ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_CHANGE_POSITION,
                                    (c2, c) -> c.uid == uid && c.incarnation() == life, Integer.MAX_VALUE);
                        }).build()));

        // Ghostrick Jiangshi
        r.register(SimpleScript.of(80885284L, needsGhostrick(), hide(),
                on("ghost_call", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> flippedUp(ctx, e))
                        .condition(ctx -> !jiangshiChoices(ctx).isEmpty())
                        .resolve(ctx -> search(ctx, jiangshiChoices(ctx))).build()));

        // Ghostrick Stein
        r.register(SimpleScript.of(16279989L, needsGhostrick(), hide(),
                on("loot", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage d && d.sourceUid() == ctx.source().uid
                                && d.player() == ctx.opponent() && up(ctx.source()))
                        .condition(ctx -> !steinChoices(ctx).isEmpty())
                        .resolve(ctx -> search(ctx, steinChoices(ctx))).build()));

        // Ghostrick Alucard
        r.register(SimpleScript.of(75367227L,
                rule("veil", RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> c != ctx.source() && c.controller() == ctx.controller()
                        && c.zone() == ZoneType.MONSTER_ZONE && (!c.isFaceUp() || ghostrick(c))).build(),
                on("bite", EffectType.IGNITION).hardOncePerTurn().destroysTargets()
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER).threatensTraps((ctx, p) -> true)
                        .destroysSpellTraps(ctx -> true)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && !c.isFaceUp() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && !t.isFaceUp()) ctx.destroy(t);
                        }).build(),
                on("ghost_legacy", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> sentHere(ctx, e))
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.GRAVEYARD
                                && c.owner == ctx.controller() && ghostrick(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));
    }

    private static void ghostrickCards(CardScriptRegistry r) {
        // Ghostrick Mansion — champ : pas d'attaque sur les monstres face verso, dommages divisés par 2.
        r.register(SimpleScript.of(99795159L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                rule("shut", RestrictionKind.CANNOT_BE_ATTACKED, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && !c.isFaceUp()).build(),
                rule("half_battle", RestrictionKind.HALVE_BATTLE_DAMAGE_DEALT, (ctx, c) -> c.data.isMonster() && !ghostrick(c)).build(),
                rule("half_effect", RestrictionKind.HALVE_EFFECT_DAMAGE, (ctx, c) -> false).build()));

        // Ghostrick Vanish
        r.register(SimpleScript.of(50527144L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> !ghostrickMonstersInHand(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.reveal", ShspScriptsA::ghostrickMonstersInHand, 1,
                        (ctx, l) -> ctx.reveal(l.getFirst())))
                .resolve(ctx -> {
                    int me = ctx.controller();
                    CardFilter veiled = (c2, c) -> c.controller() == me && c.zone().isOnField()
                            && (c.isFaceUp() ? ghostrick(c) : c.zone() == ZoneType.MONSTER_ZONE);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_TARGETED, veiled);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, veiled);
                }).build()));

        // Ghostrick Scare — les monstres adverses sont choisis AVANT de retourner les siens (ensuite : plus de question).
        r.register(SimpleScript.of(86516889L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.upTo(5, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && !c.isFaceUp() && c.controller() == ctx.controller()))
                .resolve(ctx -> {
                    List<CardInstance> mine = ctx.targets().stream()
                            .filter(t -> ctx.isStillValidTarget(t) && t.zone() == ZoneType.MONSTER_ZONE && !t.isFaceUp()).toList();
                    int n = (int) mine.stream().filter(ShspScriptsA::ghostrick).count();
                    List<CardInstance> foes = ctx.state().player(ctx.opponent()).monsters().stream()
                            .filter(c -> up(c) && !c.isToken()).toList();
                    List<CardInstance> picked = n == 0 || foes.isEmpty() || !ctx.faceDownAllowed() ? List.of()
                            : ctx.select("ygocraft.select.set_face_down", foes, 1, Math.min(n, foes.size()));
                    mine.forEach(c -> ctx.changePosition(c, BattlePosition.FACE_UP_DEFENSE));
                    picked.forEach(c -> ctx.changePosition(c, BattlePosition.FACE_DOWN_DEFENSE));
                }).build()));
    }

    private static void others(CardScriptRegistry r) {
        // Dragard
        r.register(SimpleScript.of(65737274L,
                on("call", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .condition(ctx -> room(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isNormalMonster() && c.data.monster().atk() <= 1000 && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx))
                                ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }).build(),
                on("grow", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                .filter(d -> ctx.race(d) == MonsterRace.DRAGON && ctx.state().player(ctx.controller()).monsters()
                                        .stream().anyMatch(o -> o != d && growable(ctx, o))).toList(), 1,
                                (ctx, l) -> ctx.tribute(l.getFirst())))
                        .target(Targeting.exactly(1, ShspScriptsA::growable).chosenAfterCost())
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !growable(ctx, t)) return;
                            ctx.setLevelThisTurn(t, 8);
                            if (ctx.level(t) == 8) ctx.modifyStatsUntil(t, 800, 0, EffectContext.Until.END_OF_TURN);
                        }).build()));

        // Kidmodo Dragon
        r.register(SimpleScript.of(35629124L,
                on("hatch", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> sentHere(ctx, e))
                        .condition(ctx -> !ctx.battlePhaseThisTurn() && room(ctx) && !dragonsInHand(ctx).isEmpty()
                                && !ctx.specialSummonedOtherRaceThisTurn(ctx.controller(), MonsterRace.DRAGON))
                        .cost(Cost.of(ctx -> true, ctx -> {
                            ctx.noBattlePhaseThisTurn();
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                                    (c2, c) -> c2.race(c) != MonsterRace.DRAGON);
                        }))
                        .resolve(ctx -> {
                            List<CardInstance> hand = dragonsInHand(ctx);
                            if (hand.isEmpty() || !room(ctx)) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", hand, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }).build()));

        // Yellow-Bellied Oni
        r.register(SimpleScript.of(53090623L,
                on("appear", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.XYZ && s.player() == ctx.controller()
                                && ctx.source().zone() == ZoneType.HAND)
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }).build(),
                on("drain", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.detach", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                .flatMap(c -> c.overlayUnits().stream()).toList(), 1, (ctx, l) -> ctx.detachMaterial(l.getFirst())))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.rank() > 1))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t) || t.rank() <= 1) return;
                            ctx.reduceRank(t, 1);
                            ctx.modifyStats(t, -300, 0);
                        }).build()));

        // Sinister Yorishiro
        r.register(SimpleScript.of(72497366L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                rule("host", RestrictionKind.WAIVES_ONE_TRIBUTE_SUMMON_EACH_TURN,
                        (ctx, c) -> c.data.isMonster() && ctx.race(c) == MonsterRace.FIEND && ctx.level(c) >= 5).build(),
                rule("ward", RestrictionKind.SENT_INSTEAD_OF_ONE_DESTRUCTION,
                        (ctx, m) -> up(m) && ctx.race(m) == MonsterRace.FIEND && ctx.level(m) >= 5
                                && ctx.cardCounter(m, EffectContext.NORMAL_SUMMONED_COUNTER) == 1).build()));

        // Pot of Dichotomy
        r.register(SimpleScript.of(98672567L, on("activate", EffectType.CARD_ACTIVATION).drawsCards()
                .condition(ctx -> ctx.atStartOfMainPhase1() && ctx.state().player(ctx.controller()).deck().size() >= 2)
                .cost(Cost.of(ctx -> true, EffectContext::noBattlePhaseThisTurn))
                .target(new Targeting(3, 3, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster(),
                        (ctx, l) -> l.stream().map(ctx::race).distinct().count() == l.size()))
                .resolve(ctx -> {
                    List<CardInstance> back = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    if (back.size() != 3) return;
                    back.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                    ctx.then();
                    ctx.draw(ctx.controller(), 2);
                }).build()));

        // Giganticastle
        r.register(SimpleScript.of(63422098L, on("walls", EffectType.CONTINUOUS)
                .scalingAura((ctx, c) -> c == ctx.source(), ShspScriptsA::castleBonus, ShspScriptsA::castleBonus).build()));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f);
    }

    /** « Cannot be Normal Summoned, unless you control a "Ghostrick" monster » (la Pose reste permise). */
    private static EffectDefinition needsGhostrick() {
        return rule("needs", RestrictionKind.NORMAL_SUMMON_REQUIRES, (ctx, c) -> ctx.state().player(ctx.controller()).monsters()
                .stream().anyMatch(m -> m.isFaceUp() && ghostrick(m))).build();
    }

    /** « Once per turn: You can change this card to face-down Defense Position. » */
    private static EffectDefinition hide() {
        return on("hide", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && ctx.faceDownAllowed())
                .resolve(ctx -> { if (up(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_DOWN_DEFENSE); }).build();
    }

    private static boolean ghostrick(CardInstance c) { return Filters.isArchetype(c, "Ghostrick"); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean ownGhostrick(EffectContext ctx, CardInstance c) {
        return c != null && up(c) && c.controller() == ctx.controller() && ghostrick(c);
    }

    private static boolean lostGhostrick(EffectContext ctx, DuelEvent.CardDestroyed d) {
        CardInstance c = ctx.state().card(d.uid());
        return c != null && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster() && ghostrick(c)
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller()
                && (d.byBattle() ? ctx.state().turnPlayer() != ctx.controller() : ctx.destroyedBy(c) != ctx.controller());
    }

    /** Le monstre qui vient de détruire la source au combat, encore face recto sur le Terrain. */
    private static CardInstance killer(EffectContext ctx) {
        return ctx.state().allCards().stream()
                .filter(m -> up(m) && !m.isToken() && ctx.destroyedByBattleThisTurn(m).contains(ctx.source()))
                .findFirst().orElse(null);
    }

    private static boolean flippedUp(EffectContext ctx, DuelEvent e) {
        if (e instanceof DuelEvent.Summoned s) return s.uid() == ctx.source().uid && s.type() == SummonType.FLIP;
        return e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null && !p.from().isFaceUp()
                && p.position().isFaceUp();
    }

    private static boolean sentHere(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static List<CardInstance> deck(EffectContext ctx) { return ctx.state().player(ctx.controller()).deck(); }

    private static List<CardInstance> jiangshiChoices(EffectContext ctx) {
        int n = (int) ctx.state().player(ctx.controller()).monsters().stream().filter(c -> c.isFaceUp() && ghostrick(c)).count();
        return deck(ctx).stream().filter(c -> c.data.isMonster() && ghostrick(c) && ctx.levelAtMost(c, n)).toList();
    }

    private static List<CardInstance> steinChoices(EffectContext ctx) {
        return deck(ctx).stream().filter(c -> !c.data.isMonster() && ghostrick(c)).toList();
    }

    private static List<CardInstance> ghostrickMonstersInHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isMonster() && ghostrick(c)).toList();
    }

    private static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    private static boolean growable(EffectContext ctx, CardInstance c) {
        return up(c) && c.controller() == ctx.controller() && ctx.level(c) > 0 && ctx.level(c) != 8;
    }

    private static List<CardInstance> dragonsInHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static int castleBonus(EffectContext ctx) {
        return ctx.cardCounter(ctx.source(), EffectContext.WAS_FACE_DOWN_COUNTER) == 1 ? 0
                : 200 * Math.max(0, ctx.synchroMaterialCount(ctx.source()) - 1);
    }
}
