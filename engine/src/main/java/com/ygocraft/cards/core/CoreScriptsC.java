package com.ygocraft.cards.core;

import com.ygocraft.cards.sovr.SovrScriptsD;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

/** Clash of Rebellions, lot C. */
final class CoreScriptsC {
    private CoreScriptsC() {}

    private static final String SUMMONED = "own_summon";

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition... effects) {
        r.register(new SimpleScript(id, List.of(effects)));
    }

    static void register(CardScriptRegistry r) {
        // Retaliating "C"
        add(r, 46502744L,
                on("retaliate", EffectType.QUICK).fromHand().specialSummons()
                        .condition(ctx -> {
                            var link = ctx.respondingTo();
                            return ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source())
                                    && link != null && link.source().controller() == ctx.opponent() && link.source().data.isSpell()
                                    && link.effect().type() == EffectType.CARD_ACTIVATION && link.effect().specialSummons();
                        })
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.HAND && room(ctx)
                                    && ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source())))
                                ctx.setCardCounter(ctx.source(), SUMMONED, 1);
                        }).build(),
                on("c_banish", EffectType.CONTINUOUS).restriction(RestrictionKind.BANISH_INSTEAD, (ctx, c) -> {
                    CardInstance me = ctx.source();
                    return me.zone() == ZoneType.MONSTER_ZONE && me.isFaceUp() && ctx.cardCounter(me, SUMMONED) == 1
                            && ctx.cardCounter(me, EffectContext.WAS_FACE_DOWN_COUNTER) == 0;
                }).build(),
                on("c_search", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> !insects(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = insects(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                            ctx.shuffleDeck(ctx.controller());
                        }).build());

        // Risebell the Summoner (Effet Pendule seulement : le monstre est Normal)
        add(r, 45103815L, on("pend_level", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> ctx.state().player(ctx.controller()).pendulumScales().contains(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.data.isMonster()
                        && c.data.monster().hasLevel()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.state().player(ctx.controller()).pendulumScales().contains(ctx.source()) && ctx.isStillValidTarget(t) && t.isFaceUp())
                        SovrScriptsD.changeLevel(ctx, t, 1);
                }).build());

        // Ferret Flames
        add(r, 31044787L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> total(ctx, burning(ctx)) > ctx.state().player(ctx.controller()).lifePoints())
                .resolve(ctx -> {
                    List<CardInstance> pool = burning(ctx);
                    int excess = total(ctx, pool) - ctx.state().player(ctx.controller()).lifePoints();
                    if (excess <= 0) return;
                    List<CardInstance> chosen = null;
                    for (int attempt = 0; attempt < 8 && chosen == null; attempt++) {
                        var pick = ctx.select(ctx.opponent(), "ygocraft.select.ferret_flames", pool, 1, pool.size());
                        if (enough(ctx, pick, excess)) chosen = pick;
                    }
                    if (chosen == null) chosen = smallest(ctx, pool, excess);
                    chosen.forEach(ctx::shuffleIntoDeckByRule);
                }).build());

        // Balance of Judgment
        add(r, 67443336L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().drawsCards()
                .condition(ctx -> surplus(ctx) > 0 && ctx.state().player(ctx.controller()).deck().size() >= surplus(ctx))
                .resolve(ctx -> { if (surplus(ctx) > 0) ctx.draw(ctx.controller(), surplus(ctx)); }).build());

        // Extinction on Schedule
        add(r, 95676943L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> ctx.state().phase() == Phase.MAIN1 || ctx.state().phase() == Phase.MAIN2)
                .cost(Cost.payLp(2000))
                .resolve(ctx -> {
                    int[] phases = {0};
                    ctx.watchEvents(Integer.MAX_VALUE, (c, e) -> {
                        if (!(e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.START)) return false;
                        boolean last = ++phases[0] == 3;
                        c.atEndOfBattlePhase(end -> { if (last) everything(end).forEach(end::sendToGraveyardByRule); });
                        return last;
                    });
                }).build());
    }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static List<CardInstance> insects(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster()
                && c.data.monster().race() == MonsterRace.INSECT && c.data.monster().attribute() == Attribute.EARTH
                && c.data.monster().atk() >= 0 && c.data.monster().atk() <= 1500 && !Filters.hasName(c, "Retaliating \"C\"")).toList();
    }

    /** Monstres adverses face recto avec de l'ATK : les seuls qu'il peut renvoyer. */
    private static List<CardInstance> burning(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(c -> c.isFaceUp() && ctx.effectiveAtk(c) > 0).toList();
    }

    private static int total(EffectContext ctx, List<CardInstance> cards) { return cards.stream().mapToInt(ctx::effectiveAtk).sum(); }

    /** Le choix suffit, sans monstre superflu. */
    private static boolean enough(EffectContext ctx, List<CardInstance> pick, int excess) {
        int sum = total(ctx, pick);
        return sum >= excess && pick.stream().allMatch(c -> sum - ctx.effectiveAtk(c) < excess);
    }

    private static List<CardInstance> smallest(EffectContext ctx, List<CardInstance> pool, int excess) {
        List<CardInstance> out = new ArrayList<>(pool);
        for (CardInstance c : pool.stream().sorted(java.util.Comparator.comparingInt(ctx::effectiveAtk)).toList())
            if (total(ctx, out) - ctx.effectiveAtk(c) >= excess) out.remove(c);
        return out;
    }

    private static List<CardInstance> everything(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.zone() != ZoneType.OVERLAY).toList();
    }

    private static int surplus(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        long theirs = everything(ctx).stream().filter(c -> c.controller() == ctx.opponent()).count();
        long mine = everything(ctx).stream().filter(c -> c.controller() == ctx.controller()).count() + me.hand().size();
        return (int) (theirs - mine);
    }
}
