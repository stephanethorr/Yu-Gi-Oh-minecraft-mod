package com.ygocraft.cards.numh;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.Arrays;
import java.util.List;

/** Number Hunters, lot B. */
final class NumhScriptsB {
    private NumhScriptsB() {}

    static void register(CardScriptRegistry r) {
        puppets(r);
        friends(r);
    }

    private static void puppets(CardScriptRegistry r) {
        // Gimmick Puppet Egg Head
        add(r, 20032555L,
                egg("egg#damage").inflictsDamage(DamageThreat.OPPONENT)
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 800)),
                egg("egg#level")
                        .resolve(ctx -> { if (up(ctx.source())) ctx.setLevelThisTurn(ctx.source(), 8); }));

        // Gimmick Puppet Gear Changer
        add(r, 56427559L,
                on("no_deck", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_DECK, Filters.self()),
                on("gear", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && up(c) && c.controller() == ctx.controller()
                                && puppet(c) && c.data.monster().hasLevel()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0), me = ctx.source();
                            if (!up(me) || !ctx.isStillValidTarget(t) || !up(t)) return;
                            ctx.setCardCounter(me, EffectContext.LEVEL_COUNTER,
                                    ctx.cardCounter(me, EffectContext.LEVEL_COUNTER) + ctx.level(t) - ctx.level(me));
                        }));

        // Gimmick Puppet Twilight Joker
        add(r, 92821268L, on("joker", EffectType.TRIGGER).optional().canMissTiming().allowedInDamageStep().fromHand()
                .hardOncePerTurn().specialSummons()
                .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                        && fallen(ctx, d.uid()) != null)
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                        && ctx.canBeSpecialSummoned(ctx.source()) && !fallenNow(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.banish_cost", NumhScriptsB::fallenNow, 1, (ctx, l) -> ctx.banish(l.getFirst())))
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (me.zone() == ZoneType.HAND && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(me))
                        ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me));
                }));

        // Gimmick Puppet Scissor Arms
        add(r, 29216967L, on("send", EffectType.TRIGGER).optional().canMissTiming()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                .condition(ctx -> !deckPuppets(ctx).isEmpty())
                .resolve(ctx -> {
                    var found = deckPuppets(ctx);
                    if (found.isEmpty()) return;
                    ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", found, 1, 1).getFirst());
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Gimmick Puppet Nightmare
        add(r, 55204071L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon((ctx, mats) -> ctx.source().zone() == ZoneType.HAND
                        && !ctx.usedOncePerDuel(nightmareTurn(ctx)) && mats.size() == 1 && up(mats.getFirst())
                        && mats.getFirst().controller() == ctx.controller() && mats.getFirst().data.monster().isXyz()),
                // « If this card is Special Summoned » : noté avant l'effet « When you do »
                on("alone", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid || !s.type().isSpecial()) return;
                    if (ctx.summonedByOwnProcedure(ctx.source())) ctx.markUsedOncePerDuel(nightmareTurn(ctx));
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, (x, c) -> !puppet(c));
                }),
                on("twin", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial()
                                && ctx.summonedByOwnProcedure(ctx.source()))
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !twins(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = twins(ctx);
                            if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }));

        // Number 15: Gimmick Puppet Giant Grinder
        add(r, 88120966L, on("grind", EffectType.IGNITION).ignitionDuring(Phase.MAIN1)
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysTargets().inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> up(ctx.source()) && !ctx.usedThisTurn("grind2"))
                .cost(Cost.detachAnd(1, ctx -> true, ctx -> ctx.markUsedThisTurn(ctx.usedThisTurn("grind1") ? "grind2" : "grind1")))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                        && ctx.wasSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || t.zone() != ZoneType.MONSTER_ZONE) return;
                    boolean xyz = t.data.monster().isXyz();
                    int atk = xyz ? Math.max(0, ctx.originalAtk(t)) : 0;
                    if (!ctx.destroy(t) || atk <= 0) return;
                    ctx.then();
                    ctx.inflictDamage(ctx.opponent(), atk);
                }));

        // Puppet Ritual
        add(r, 1969506L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.state().player(ctx.opponent()).lifePoints() - ctx.state().player(ctx.controller()).lifePoints() >= 2000
                        && !ctx.battlePhaseThisTurn() && twoZones(ctx))
                .cost(Cost.of(ctx -> true, ctx -> ctx.noBattlePhaseThisTurn()))
                .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && puppet(c) && c.data.monster().level() == 8 && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    var back = java.util.stream.IntStream.range(0, 2).mapToObj(ctx::target).filter(ctx::isStillValidTarget)
                            .filter(ctx::canBeSpecialSummoned).toList();
                    var positions = back.stream().map(ctx::choosePosition).toList();           // les questions avant toute Invocation
                    for (int i = 0; i < back.size(); i++)
                        if (ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                            ctx.specialSummon(back.get(i), ctx.controller(), positions.get(i));
                }));
    }

    private static void friends(CardScriptRegistry r) {
        // Box of Friends
        add(r, 81587028L, on("box", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> twoZones(ctx) && twoNames(ctx))
                .resolve(ctx -> {
                    if (!twoZones(ctx) || !twoNames(ctx)) return;
                    CardInstance a = ctx.select("ygocraft.select.special_summon", zeroNormals(ctx), 1, 1).getFirst();
                    CardInstance b = ctx.select("ygocraft.select.special_summon", zeroNormals(ctx).stream()
                            .filter(c -> !c.data.name().equals(a.data.name())).toList(), 1, 1).getFirst();
                    int me = ctx.controller(), turn = ctx.state().turnNumber();
                    if (ctx.state().turnPlayer() != me) turn++;
                    else if (ctx.state().phase() == Phase.END) turn += 2;
                    for (CardInstance c : List.of(a, b))
                        if (ctx.specialSummon(c, me, com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE)) {
                            ctx.forbidSynchroMaterial(c);
                            ctx.destroyAtEndPhaseOfTurn(c, turn);
                        }
                    ctx.shuffleDeck(me);
                }));

        // Princess Cologne
        add(r, 75574498L,
                on("open", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.XYZ)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && Filters.hasName(c, "Box of Friends") && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                                    && ctx.canBeSpecialSummoned(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }),
                on("shy", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, NumhScriptsB::accompanied),
                on("shy_attack", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACK_TARGET, NumhScriptsB::accompanied),
                on("mourn", EffectType.TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.CardDestroyed d && lostNormal(ctx, d.uid()))
                        .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                                && !normals(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            var found = normals(ctx);
                            if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            ctx.specialSummon(c, ctx.controller(), com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }));
    }

    private static boolean twoZones(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return p.freeMonsterZone() >= 0 && p.roomForMonster(-1);
    }

    private static boolean accompanied(EffectContext ctx, CardInstance c) {
        return c == ctx.source() && ctx.state().player(ctx.controller()).monsters().size() >= 2;
    }

    private static boolean lostNormal(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.zone() == ZoneType.GRAVEYARD && c.isNormalMonster() && ctx.wasFaceUpWhenItLeftTheField(c)
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
    }

    private static List<CardInstance> normals(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(p.deck().stream(), p.graveyard().stream())
                .filter(c -> c.data.isMonster() && c.isNormalMonster() && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> zeroNormals(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster() && c.isNormalMonster()
                && (c.data.monster().atk() == 0 || c.data.monster().def() == 0) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean twoNames(EffectContext ctx) {
        return zeroNormals(ctx).stream().map(c -> c.data.name()).distinct().count() >= 2;
    }

    /** Le « Gimmick Puppet » détruit au combat : à moi sur le Terrain et maintenant dans mon Cimetière, sinon null. */
    private static CardInstance fallen(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c != ctx.source() && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && puppet(c)
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller() ? c : null;
    }

    private static List<CardInstance> fallenNow(EffectContext ctx) {
        return ctx.triggerEvents().stream().filter(e -> e instanceof DuelEvent.CardDestroyed d && d.byBattle())
                .map(e -> fallen(ctx, ((DuelEvent.CardDestroyed) e).uid())).filter(java.util.Objects::nonNull).toList();
    }

    private static EffectDefinition.Builder egg(String key) {
        return on(key, EffectType.IGNITION).hardOncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                        .filter(c -> c.data.isMonster() && puppet(c)).toList(), 1, (ctx, l) -> ctx.discard(l.getFirst())));
    }

    private static String nightmareTurn(EffectContext ctx) { return "nightmare:" + ctx.state().turnNumber(); }

    private static List<CardInstance> twins(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(p.hand().stream(), p.graveyard().stream())
                .filter(c -> Filters.hasName(c, "Gimmick Puppet Nightmare") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> deckPuppets(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster() && puppet(c)).toList();
    }

    private static boolean puppet(CardInstance c) { return Filters.isArchetype(c, "Gimmick Puppet"); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }
}
