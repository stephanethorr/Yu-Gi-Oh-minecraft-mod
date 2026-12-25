package com.ygocraft.cards.phsw;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

/** Photon Shockwave, lot A : Wind-Up, Watt, Pièges. */
final class PhswScriptsA {
    private PhswScriptsA() {}

    static void register(CardScriptRegistry r) {
        windUp(r);
        monsters(r);
        spellsAndTraps(r);
    }

    private static void windUp(CardScriptRegistry r) {
        // Wind-Up Warrior
        r.register(SimpleScript.of(53540729L, on("wind", EffectType.IGNITION)
                .condition(ctx -> up(ctx.source()))
                .cost(onceWhileFaceUp())
                .target(Targeting.exactly(1, (ctx, c) -> mineUp(ctx, c) && windUp(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    if (!t.data.monster().isXyz()) ctx.changeLevelThisTurn(t, 1);
                    ctx.modifyStatsUntil(t, 600, 0, EffectContext.Until.END_OF_TURN);
                }).build()));

        // Wind-Up Knight
        r.register(SimpleScript.of(80538728L, on("guard", EffectType.TRIGGER).optional()
                .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.AttackDeclared a && a.targetUid() >= 0
                        && windUpTarget(ctx, a.targetUid()))
                .cost(onceWhileFaceUp())
                .resolve(ctx -> ctx.negateAttack()).build()));

        // Wind-Up Hunter
        r.register(SimpleScript.of(16923472L, on("hunt", EffectType.IGNITION)
                .condition(ctx -> up(ctx.source()) && !ctx.state().player(ctx.opponent()).hand().isEmpty())
                .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> ctx.usedWhileFaceUp("once") ? List.<CardInstance>of() : prey(ctx),
                        1, (ctx, l) -> {
                            ctx.markUsedWhileFaceUp("once");
                            ctx.tribute(l.getFirst());
                        }))
                .resolve(ctx -> {
                    List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                    if (!hand.isEmpty()) ctx.sendToGraveyard(hand.get(ctx.randomIndex(hand.size())));
                }).build()));

        // Wind-Up Bat
        r.register(SimpleScript.of(42328171L, on("fetch", EffectType.IGNITION)
                .condition(ctx -> up(ctx.source()) && ctx.source().position().isAttack())
                .cost(onceWhileFaceUp())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && windUp(c)))
                .resolve(ctx -> {
                    if (!up(ctx.source()) || !ctx.source().position().isAttack()) return;
                    ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE);
                    if (!ctx.source().position().isAttack() && ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0));
                }).build()));

        // Wind-Up Kitten
        r.register(SimpleScript.of(25716180L, on("paw", EffectType.IGNITION)
                .condition(ctx -> up(ctx.source()))
                .cost(onceWhileFaceUp())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));

        // Wind-Up Rabbit
        r.register(SimpleScript.of(42874792L, on("hop", EffectType.QUICK)
                .condition(ctx -> up(ctx.source()))
                .cost(onceWhileFaceUp())
                .target(Targeting.exactly(1, (ctx, c) -> mineUp(ctx, c) && windUp(c)))
                .resolve(ctx -> {
                    if (ctx.isStillValidTarget(ctx.target(0))) ctx.banishUntilNextStandby(ctx.target(0), ctx.controller());
                }).build()));

        // Wind-Up Zenmaines — 1 Matériel à la place de la destruction ; à la End Phase de ce tour, détruisez 1 carte.
        r.register(SimpleScript.of(78156759L,
                rule("shell", RestrictionKind.MAY_DETACH_INSTEAD, Filters.self()),
                on("saw", EffectType.TRIGGER).oncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> isEnd(e) && up(ctx.source()) && ctx.usedThisTurn(EffectContext.DETACH_INSTEAD_USED))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));
    }

    private static void monsters(CardScriptRegistry r) {
        // Wattcobra
        r.register(SimpleScript.of(88205593L,
                rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()),
                on("search", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.player() == ctx.opponent() && b.amount() > 0
                                && b.sourceUid() == ctx.source().uid && b.victimUid() < 0)
                        .resolve(ctx -> {
                            List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream().filter(PhswScriptsA::watt).toList();
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        // Goblin Pothole Squad — à son Invocation Normale, aucun Piège ; les « Trap Hole » jamais à une Invocation.
        r.register(SimpleScript.of(12755462L,
                on("no_traps", EffectType.CONTINUOUS).restriction(RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (ctx, c) -> c.data.isTrap()
                        && (ctx.beingNormalSummoned(ctx.source()) || c.data.name().contains("Trap Hole")
                        && !c.data.name().equals("Dark Trap Hole") && !ctx.beingSummoned().isEmpty())).build()));

        // Lightserpent — envoyée de la main au Cimetière : vous pouvez l'Invoquer. (Matériel Synchro interdit : texte lu.)
        r.register(SimpleScript.of(55501446L, on("slither", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.HAND
                        && m.to() == ZoneType.GRAVEYARD)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx))
                        ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                }).build()));

        // Tribe-Shocking Virus
        r.register(SimpleScript.of(86361354L, on("virus", EffectType.IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                        .filter(c -> c.data.isMonster()).toList(), 1, (ctx, l) -> {
                            ctx.setCostValue(l.getFirst().data.monster().race().ordinal());
                            ctx.banish(l.getFirst());
                        }))
                .resolve(ctx -> ctx.destroyAll(ctx.state().monstersOnField().stream()
                        .filter(c -> up(c) && ctx.race(c).ordinal() == ctx.costValue()).toList())).build()));

        // Acorno — envoyez 1 « Pinecono » de la main au Cimetière, Invoquez cette carte depuis la main.
        r.register(SimpleScript.of(21051977L, on("sprout", EffectType.IGNITION).fromHand().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source())
                        && !pinecones(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = pinecones(ctx);
                    if (ctx.source().zone() != ZoneType.HAND || !room(ctx) || found.isEmpty()) return;
                    BattlePosition position = ctx.choosePosition(ctx.source());
                    ctx.sendToGraveyard(found.getFirst());
                    ctx.specialSummon(ctx.source(), ctx.controller(), position);
                }).build()));

        // Creepy Coney
        r.register(SimpleScript.of(49144107L, on("flip", EffectType.FLIP).inflictsDamage((ctx, p) -> p == ctx.opponent())
                .resolve(ctx -> {
                    long n = ctx.state().player(ctx.controller()).monsters().stream()
                            .filter(c -> c.isFaceUp() && c.isNormalMonster() && !c.isToken()).count();
                    if (n > 0) ctx.inflictDamage(ctx.opponent(), (int) n * 1000);
                }).build()));
    }

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Zenmailfunction
        r.register(SimpleScript.of(61011311L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> room(ctx))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && windUp(c)
                        && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE)) return;
                    ctx.negateEffects(t);
                    ctx.forbidTribute(t, false);
                    ctx.forbidSynchroMaterial(t);
                }).build()));

        // Zenmairch
        r.register(SimpleScript.of(29999161L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .target(Targeting.exactly(1, (ctx, c) -> mineUp(ctx, c) && windUp(c) && ctx.levelAtMost(c, 4)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int level = ctx.level(t);
                    ctx.returnToHand(t);
                    if (t.zone() == ZoneType.MONSTER_ZONE) return;
                    ctx.andThen(next -> {                                          // la question vient après le retour en main
                        List<CardInstance> found = next.state().player(next.controller()).hand().stream()
                                .filter(c -> windUp(c) && next.level(c) == level && next.canBeSpecialSummoned(c)).toList();
                        if (found.isEmpty() || !room(next)) return;
                        CardInstance c = next.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                        next.specialSummon(c, next.controller(), next.choosePosition(c));
                    });
                }).build()));

        // Wattcancel
        r.register(SimpleScript.of(56993276L, on("activate", EffectType.CARD_ACTIVATION)
                .threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> !opponentSummoning(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                        .filter(PhswScriptsA::watt).toList(), 1, (ctx, l) -> ctx.discard(l.getFirst())))
                .resolve(ctx -> opponentSummoning(ctx).forEach(ctx::negateSummon)).build()));

        // Deep Dark Trap Hole (marqués à l'activation, sans cibler)
        r.register(SimpleScript.of(28654932L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> !abyssVictims(ctx).isEmpty())
                .cost(Cost.of(ctx -> true, ctx -> abyssVictims(ctx).forEach(m -> ctx.setCardCounter(m, "abyss_" + ctx.source().uid, 1))))
                .resolve(ctx -> ctx.state().monstersOnField().stream()
                        .filter(m -> ctx.cardCounter(m, "abyss_" + ctx.source().uid) == 1 && deepVictim(ctx, m)).toList()
                        .forEach(ctx::banish)).build()));

        // Poisonous Winds
        CardFilter wind = (ctx, c) -> c.data.isMonster() && ctx.hasAttribute(c, Attribute.WIND);
        r.register(SimpleScript.of(95561280L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                rule("lock", RestrictionKind.SPECIAL_SUMMON_BLOCKED, wind),
                on("weaken", EffectType.CONTINUOUS).aura(new StatAura((ctx, c) -> up(c) && wind.test(ctx, c), -500, 0)).build()));

        // Attraffic Control
        r.register(SimpleScript.of(46083380L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                rule("jam", RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c.controller() == ctx.opponent()
                        && ctx.state().player(ctx.opponent()).monsters().size() >= 3)));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f).build();
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean mineUp(EffectContext ctx, CardInstance c) { return up(c) && c.controller() == ctx.controller(); }

    private static boolean windUp(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Wind-Up"); }

    private static boolean watt(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Watt"); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).roomForMonster(-1); }

    private static boolean isEnd(DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == com.ygocraft.engine.phase.Phase.END;
    }

    private static Cost onceWhileFaceUp() {
        return Cost.of(ctx -> !ctx.usedWhileFaceUp("once"), ctx -> ctx.markUsedWhileFaceUp("once"));
    }

    private static boolean windUpTarget(EffectContext ctx, int uid) {
        CardInstance t = ctx.state().card(uid);
        return t != null && mineUp(ctx, t) && windUp(t);
    }

    private static List<CardInstance> prey(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> c.isFaceUp() && windUp(c) && !Filters.hasName(c, "Wind-Up Hunter") && ctx.canBeTributed(c)).toList();
    }

    private static List<CardInstance> pinecones(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> Filters.hasName(c, "Pinecono")).toList();
    }

    /** Monstres que l'adversaire est en train d'Invoquer Normalement ou Spécialement (pas par retournement). */
    private static List<CardInstance> opponentSummoning(EffectContext ctx) {
        List<Integer> flipped = ctx.recentEvents().stream()
                .filter(e -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.FLIP)
                .map(e -> ((DuelEvent.Summoned) e).uid()).toList();
        return ctx.beingSummoned().stream().filter(c -> c.controller() == ctx.opponent() && !flipped.contains(c.uid)).toList();
    }

    private static boolean deepVictim(EffectContext ctx, CardInstance c) {
        return up(c) && !c.data.monster().isXyz() && ctx.level(c) >= 5 && ctx.isEffectMonster(c);
    }

    private static List<CardInstance> abyssVictims(EffectContext ctx) {
        return ctx.recentEvents().stream()
                .filter(e -> e instanceof DuelEvent.Summoned s && s.type().isSpecial())
                .map(e -> ctx.state().card(((DuelEvent.Summoned) e).uid()))
                .filter(c -> c != null && deepVictim(ctx, c)).distinct().toList();
    }
}
