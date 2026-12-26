package com.ygocraft.cards.phsw;

import com.ygocraft.cards.glas.GlasScriptsB;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Photon Shockwave, lot D (et les produits spéciaux LC02, LCGX, YG09, YCSW11 du même lot). */
final class PhswScriptsD {
    private PhswScriptsD() {}

    private static final String RABBIT = "rabbit", FERVOR = "fervor";

    static void register(CardScriptRegistry r) {
        // Elemental HERO Escuridao
        r.register(SimpleScript.of(33574806L, fusionOnly(),
                on("dusk", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 100 * (int) me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Elemental HERO")).count(),
                        ctx -> 0).build()));

        // Elemental HERO Great Tornado
        r.register(SimpleScript.of(3642509L, fusionOnly(),
                on("gale", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FUSION)
                        .resolve(ctx -> {
                            for (CardInstance c : List.copyOf(foe(ctx).monsters())) {
                                if (!c.isFaceUp()) continue;
                                int atk = ctx.effectiveAtk(c), def = ctx.effectiveDef(c);
                                ctx.modifyStats(c, -(atk / 2), -(def / 2));
                            }
                        }).build()));

        // Cyber Larva
        r.register(SimpleScript.of(35050257L,
                on("shield", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid)
                        .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_TAKES_NO_BATTLE_DAMAGE, CardFilter.ANY)).build(),
                on("brood", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> !larvae(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> options = larvae(ctx);
                            if (options.isEmpty()) return;
                            CardInstance c = options.getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        // Gladiator Beast Lanista
        r.register(SimpleScript.of(2067935L,
                GlasScriptsB.onGladSummon("copy")
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && Filters.isArchetype(c, "Gladiator Beast")))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            String name = t.data.name();
                            ctx.banish(t);
                            if (up(ctx.source())) ctx.renameThisTurn(ctx.source(), name);
                        }).build(),
                GlasScriptsB.battledNote(), GlasScriptsB.swap("Gladiator Beast Lanista")));

        // Rescue Rabbit
        r.register(SimpleScript.of(85138716L,
                on("no_deck", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_DECK, Filters.self()).build(),
                on("rescue", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && !rabbitPairs(ctx).isEmpty()
                                && ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count() >= 1)
                        .cost(Cost.banishing(Cost.of(ctx -> up(ctx.source()), ctx -> ctx.banish(ctx.source()))))
                        .resolve(ctx -> {
                            List<CardInstance> options = rabbitPairs(ctx);
                            if (options.isEmpty() || ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count() < 2) return;
                            CardInstance first = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                            CardInstance second = options.stream().filter(c -> c != first && c.data.name().equals(first.data.name())).findFirst().orElseThrow();
                            var p1 = ctx.choosePosition(first);
                            var p2 = ctx.choosePosition(second);
                            List<Integer> summoned = new ArrayList<>();
                            if (ctx.specialSummon(first, ctx.controller(), p1)) summoned.add(first.uid);
                            if (ctx.specialSummon(second, ctx.controller(), p2)) summoned.add(second.uid);
                            summoned.forEach(uid -> ctx.setCardCounter(ctx.state().card(uid), RABBIT, 1));
                            ctx.shuffleDeck(ctx.controller());
                            ctx.atNextEndPhase(later -> {
                                for (int uid : summoned) {
                                    CardInstance c = later.state().card(uid);
                                    if (c != null && c.zone() == ZoneType.MONSTER_ZONE && later.cardCounter(c, RABBIT) == 1) later.destroy(c);
                                }
                            });
                        }).build()));

        // Blood Mefist
        r.register(SimpleScript.of(30757396L,
                on("tithe", EffectType.TRIGGER).optional().oncePerTurn().inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.opponent() && up(ctx.source()) && foeCards(ctx) > 0)
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 300 * foeCards(ctx))).build(),
                on("watch", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.SpellTrapSet s && s.player() == ctx.opponent() && up(ctx.source())) ctx.inflictDamage(ctx.opponent(), 300);
                }).build()));

        // Fiery Fervor : le bonus est calculé au début de la Damage Step (ATK finale = 2 × ATK d'origine), retiré après
        r.register(SimpleScript.of(68054593L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.equip(ctx.source(), t, 0, 0);
                        }).build(),
                on("surge", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.PhaseChanged p)) return;
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    if (m == null) return;
                    if (p.timing() == DamageStepTiming.START) {
                        int original = ctx.originalAtk(m);
                        boolean stronger = foe(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && ctx.effectiveAtk(c) > original);
                        ctx.setCardCounter(ctx.source(), FERVOR, 0);
                        ctx.setCardCounter(ctx.source(), FERVOR, stronger ? 2 * original - ctx.effectiveAtk(m) + 100_000 : 0);
                    } else if (p.timing() == null) ctx.setCardCounter(ctx.source(), FERVOR, 0);
                }).build(),
                on("heat", EffectType.CONTINUOUS).scalingAura((ctx, c) -> ctx.equippedMonster(ctx.source()) == c,
                        ctx -> {
                            int v = ctx.cardCounter(ctx.source(), FERVOR);
                            return v == 0 || ctx.state().damageTiming() == null ? 0 : v - 100_000;
                        }, ctx -> 0).build()));

        // Icy Crevasse
        r.register(SimpleScript.of(20721759L, on("activate", EffectType.CARD_ACTIVATION).threatensMonsters()
                .inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(ctx -> lostByOpponent(ctx) == 1)
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int uid = t.uid, atk = t.data.monster().atk();
                    ctx.sendToGraveyard(t);
                    CardInstance after = ctx.state().card(uid);
                    if (after != null && after.zone() == ZoneType.GRAVEYARD) ctx.inflictDamage(ctx.opponent(), Math.max(0, atk));
                }).build()));

        // Parallel World Fusion
        r.register(SimpleScript.of(54283059L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !ctx.specialSummonedThisTurn(ctx.controller()) && !parallelFusions(ctx).isEmpty())
                .cost(Cost.of(ctx -> true, ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON, CardFilter.ANY)))
                .resolve(ctx -> {
                    List<CardInstance> fusions = parallelFusions(ctx);
                    if (fusions.isEmpty()) return;
                    CardInstance f = ctx.select("ygocraft.select.special_summon", fusions, 1, 1).getFirst();
                    int n = MaterialRules.fusionCount(f.data);
                    List<CardInstance> mats = ctx.select("ygocraft.select.fusion_materials", banishedMonsters(ctx), n, n);
                    if (!MaterialRules.fusion(f.data, mats.stream().map(ctx::materialData).toList())) return;
                    List<CardInstance> moved = new ArrayList<>();
                    for (CardInstance m : mats) moved.add(ctx.shuffleIntoDeckOf(m, m.owner));
                    ctx.fusionSummonWithSent(f, moved);
                }).build()));

        // Baby Tiragon
        r.register(SimpleScript.of(12533811L, on("dive", EffectType.IGNITION)
                .condition(ctx -> up(ctx.source()) && ctx.state().phase() == Phase.MAIN1)
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && ctx.level(c) == 1))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int uid = t.uid, body = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (x, c) -> c.uid == uid && c.incarnation() == body);
                }).build()));

        // Plasma Ball
        r.register(SimpleScript.of(92595545L,
                on("fly", EffectType.CONTINUOUS).restriction(RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()).build(),
                on("burnout", EffectType.TRIGGER).allowedInDamageStep().threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.victimUid() < 0
                                && b.player() == ctx.opponent() && up(ctx.source()))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.destroy(ctx.source()); }).build()));

        // Cross Attack
        r.register(SimpleScript.of(46961802L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(2, (ctx, c) -> up(c) && c.position().isAttack() && c.controller() == ctx.controller())
                        .withSetRule((ctx, s) -> s.size() == 2 && ctx.effectiveAtk(s.get(0)) == ctx.effectiveAtk(s.get(1))))
                .resolve(ctx -> {
                    List<CardInstance> t = ctx.targets().stream().filter(c -> ctx.isStillValidTarget(c) && up(c) && c.position().isAttack()).toList();
                    if (t.size() != 2) return;
                    CardInstance diver = ctx.select("ygocraft.select.direct_attacker", t, 1, 1).getFirst();
                    CardInstance other = t.get(0) == diver ? t.get(1) : t.get(0);
                    int d = diver.uid, di = diver.incarnation(), o = other.uid, oi = other.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (x, c) -> c.uid == d && c.incarnation() == di);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (x, c) -> c.uid == o && c.incarnation() == oi);
                }).build()));

        // Pinecono
        r.register(SimpleScript.of(67445676L, on("sprout", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                        && acornoSent(ctx))
                .resolve(ctx -> {
                    CardInstance s = ctx.source();
                    if (s.zone() == ZoneType.GRAVEYARD && ctx.canBeSpecialSummoned(s)) ctx.specialSummon(s, ctx.controller(), ctx.choosePosition(s));
                }).build()));

        // Daybreaker
        r.register(SimpleScript.of(29116732L, on("dawn", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && s.type() != SummonType.NORMAL && s.type() != SummonType.TRIBUTE && s.type() != SummonType.FLIP && s.type() != SummonType.SET)
                .condition(ctx -> !handDaybreakers(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = handDaybreakers(ctx);
                    if (options.isEmpty()) return;
                    CardInstance c = options.getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                }).build()));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition fusionOnly() {
        return on("only", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false).build();
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean acornoSent(EffectContext ctx) {
        var by = ctx.sentFromHandBy(ctx.source()) != null ? ctx.sentFromHandBy(ctx.source()) : ctx.sentToGraveyardBy(ctx.source());
        return by != null && by.name().equals("Acorno");
    }

    private static List<CardInstance> larvae(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.name().equals("Cyber Larva") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> handDaybreakers(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.name().equals("Daybreaker") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> rabbitPairs(EffectContext ctx) {
        List<CardInstance> normals = me(ctx).deck().stream().filter(c -> c.isNormalMonster() && c.data.monster().hasLevel()
                && c.data.monster().level() <= 4 && ctx.canBeSpecialSummoned(c)).toList();
        return normals.stream().filter(c -> normals.stream().anyMatch(o -> o != c && o.data.name().equals(c.data.name()))).toList();
    }

    private static int foeCards(EffectContext ctx) {
        return (int) Stream.concat(foe(ctx).monsters().stream(), foe(ctx).spellTraps().stream()).distinct().count();
    }

    /** Monstres à vous détruits par un effet adverse dans l'événement en cours, et envoyés au Cimetière. */
    private static long lostByOpponent(EffectContext ctx) {
        return ctx.recentEvents().stream().filter(e -> {
            if (!(e instanceof DuelEvent.CardDestroyed d) || d.byBattle()) return false;
            CardInstance c = ctx.state().card(d.uid());
            return c != null && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && ctx.destroyedBy(c) == ctx.opponent()
                    && ctx.controllerWhenItLeftTheField(c) == ctx.controller()
                    && ctx.recentEvents().stream().anyMatch(m -> m instanceof DuelEvent.CardMoved v && v.uid() == d.uid()
                    && v.from() == ZoneType.MONSTER_ZONE && v.to() == ZoneType.GRAVEYARD);
        }).count();
    }

    private static List<CardInstance> banishedMonsters(EffectContext ctx) {
        return me(ctx).banished().stream().filter(c -> c.data.isMonster() && c.isFaceUp()).toList();
    }

    private static List<CardInstance> parallelFusions(EffectContext ctx) {
        var pool = banishedMonsters(ctx).stream().map(ctx::materialData).toList();
        return me(ctx).extraDeck().stream().filter(f -> f.data.monster().frame() == MonsterFrame.FUSION
                && Filters.isArchetype(f, "Elemental HERO") && MaterialRules.fusionPossible(f.data, pool)
                && !f.data.text().startsWith("Must be Special Summoned with")).toList();
    }
}
