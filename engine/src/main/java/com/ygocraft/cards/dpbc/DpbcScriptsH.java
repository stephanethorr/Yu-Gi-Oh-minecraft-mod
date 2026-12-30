package com.ygocraft.cards.dpbc;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** Duelist Pack: Battle City (et Judgment Force 2015), lot H. */
final class DpbcScriptsH {
    private DpbcScriptsH() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static List<CardInstance> mine(EffectContext ctx) { return ctx.state().player(ctx.controller()).monsters(); }

    private static List<CardInstance> deck(EffectContext ctx) { return ctx.state().player(ctx.controller()).deck(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    private static boolean synchro(CardInstance c) { return c.data.isMonster() && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO; }

    private static List<CardInstance> tzolkinCalls(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).extraDeck().stream().filter(c -> synchro(c)
                && (Filters.isArchetype(c, "Power Tool") || c.data.monster().race() == MonsterRace.DRAGON
                        && (c.data.monster().level() == 7 || c.data.monster().level() == 8))
                && ctx.canBeSpecialSummonedFromExtra(c)).toList();
    }

    private static boolean shielded(EffectContext ctx) {
        return mine(ctx).stream().anyMatch(c -> c != ctx.source() && c.isFaceUp() && synchro(c));
    }

    private static List<CardInstance> ras(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(p.hand().stream(), p.deck().stream())
                .filter(c -> Filters.hasName(c, "The Winged Dragon of Ra")).toList();
    }

    private static List<CardInstance> jesterSearch(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(p.deck().stream(), p.graveyard().stream())
                .filter(c -> c.isNormalMonster() && c.data.monster().race() == MonsterRace.SPELLCASTER).toList();
    }

    private static boolean tzolkinPair(EffectContext ctx, List<CardInstance> mats) {
        return mats.size() == 2 && mats.stream().allMatch(c -> monsterUp(c) && ctx.level(c) >= 5)
                && ctx.level(mats.getFirst()) == ctx.level(mats.getLast())
                && mats.stream().filter(c -> c.data.monster().isTuner()).count() == 1;
    }

    static void register(CardScriptRegistry r) {
        // Ultimaya Tzolkin (Niveau 12 dans les données)
        add(r, 1686814L,
                on("procedure", CONTINUOUS).procedure(new EffectParts.SummonProcedure(DpbcScriptsH::tzolkinPair,
                        false, 0, null, false, false, List.of(), false, true, false)),
                on("only", CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_BY, (ctx, c) -> false),
                on("call", TRIGGER).optional().oncePerTurn().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.SpellTrapSet s && s.player() == ctx.controller() && monsterUp(ctx.source())
                                && ctx.state().battleStep() != com.ygocraft.engine.phase.BattleStep.DAMAGE)
                        .condition(ctx -> monsterUp(ctx.source()) && !tzolkinCalls(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = tzolkinCalls(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummonFromExtra(c, ctx.choosePosition(c));
                        }),
                on("no_attack_on", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACK_TARGET,
                        (ctx, c) -> c == ctx.source() && shielded(ctx)),
                on("no_target", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED,
                        (ctx, c) -> c == ctx.source() && shielded(ctx)));

        // The Winged Dragon of Ra - Sphere Mode
        add(r, 10000080L,
                on("only", CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_BY, (ctx, c) -> false),
                on("three", CONTINUOUS).restriction(RestrictionKind.NEEDS_THREE_TRIBUTES, (ctx, c) -> false),
                on("either", CONTINUOUS).restriction(RestrictionKind.TRIBUTE_SUMMON_EITHER_SIDE, (ctx, c) -> false),
                on("no_attack", CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c == ctx.source()),
                on("no_attack_on", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> c == ctx.source()),
                on("no_target", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_SOURCE_OPPONENT, (ctx, c) -> c == ctx.source()),
                on("return", CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.uid() != ctx.source().uid
                            || s.type() != SummonType.TRIBUTE && s.type() != SummonType.NORMAL) return;
                    CardInstance me = ctx.source();
                    int life = me.incarnation();
                    ctx.atEndPhaseOfTurn(ctx.state().turnNumber() + 1, later -> {
                        if (me.zone() == ZoneType.MONSTER_ZONE && me.incarnation() == life && me.controller() != me.owner)
                            later.giveControl(me, me.owner);
                    });
                })),
                on("release", IGNITION).specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && !ras(ctx).isEmpty())
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            List<CardInstance> found = ras(ctx);
                            if (!room(ctx) || found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            if (ctx.specialSummonIgnoringConditions(c, ctx.controller(), ctx.choosePosition(c))) {
                                ctx.setFinalAtk(c, 4000);
                                ctx.setFinalDef(c, 4000);
                            }
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Legion the Fiend Jester
        add(r, 25280974L,
                on("act", CONTINUOUS).restriction(RestrictionKind.EXTRA_TRIBUTE_SUMMON,
                        (ctx, c) -> c.data.isMonster() && c.data.monster().race() == MonsterRace.SPELLCASTER && ctx.level(c) >= 5),
                on("encore", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> !jesterSearch(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = jesterSearch(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }));
    }
}
