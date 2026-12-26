package com.ygocraft.cards.abyr;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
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

import java.util.List;
import java.util.stream.Stream;

/** Abyss Rising, lot D : Fire King et Hazy Flame du deck de structure Onslaught of the Fire Kings (SDOK). */
final class AbyrScriptsD {
    private AbyrScriptsD() {}

    private static final String STANDBY = "next_standby", REVIVED = "revived_by_itself";

    static void register(CardScriptRegistry r) {
        // Garunix
        card(r, 23015896L,
                destroyedMark(),
                nextStandby("revive").specialSummons()
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (me.zone() != ZoneType.GRAVEYARD || ctx.state().player(ctx.controller()).freeMonsterZone() < 0
                                    || !ctx.canBeSpecialSummoned(me)) return;
                            if (ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me))) ctx.setCardCounter(me, REVIVED, 1);
                        }),
                on("inferno", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SPECIAL
                                && ctx.cardCounter(ctx.source(), REVIVED) == 1)
                        .resolve(ctx -> ctx.destroyAll(ctx.state().monstersOnField().stream().filter(c -> c != ctx.source()).toList())),
                on("heir", EffectType.TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !heirs(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (ctx.state().player(ctx.controller()).freeMonsterZone() < 0 || heirs(ctx).isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", heirs(ctx), 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Barong
        card(r, 69000994L,
                fromHandWhenKingDies(),
                destroyedMark(),
                nextStandby("herald")
                        .resolve(ctx -> {
                            List<CardInstance> found = deck(ctx, c -> fireKing(c) && !Filters.hasName(c, "Fire King Avatar Barong"));
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Kirin
        card(r, 96594609L,
                fromHandWhenKingDies(),
                on("ember", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> !deck(ctx, c -> fire(ctx, c)).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = deck(ctx, c -> fire(ctx, c));
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_grave", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Hazy Flame Hyppogrif
        card(r, 31303283L,
                on("untargetable", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, Filters.self()),
                on("feast", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.tributesAllowed())
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                .filter(c -> c != ctx.source() && fire(ctx, c) && ctx.canBeTributed(c)).toList(), 1,
                                (ctx, chosen) -> ctx.tribute(chosen.getFirst())))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStats(ctx.source(), 300, 0); }));

        // Onslaught of the Fire Kings
        card(r, 22993208L,
                on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> !ctx.state().player(ctx.opponent()).monsters().isEmpty()
                                && ctx.state().player(ctx.controller()).monsters().isEmpty() && !warriors(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (ctx.state().player(ctx.controller()).freeMonsterZone() < 0 || warriors(ctx).isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", warriors(ctx), 1, 1).getFirst();
                            if (!ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) return;
                            ctx.negateEffects(c);
                            int life = c.incarnation();
                            ctx.atEndPhase(x -> {
                                if (c.incarnation() == life && c.zone() == ZoneType.MONSTER_ZONE) x.destroy(c);
                            });
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Circle of the Fire Kings
        card(r, 59388357L,
                on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons().destroysTargets()
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .target(Targeting.oneEach(
                                (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller() && fire(ctx, c),
                                (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && fire(ctx, c)
                                        && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance out = null, in = null;
                            for (CardInstance t : ctx.targets()) {
                                if (!ctx.isStillValidTarget(t)) continue;
                                if (t.zone() == ZoneType.MONSTER_ZONE) out = t;
                                else if (t.zone() == ZoneType.GRAVEYARD) in = t;
                            }
                            if (out == null || out.controller() != ctx.controller()) return;
                            var pos = in == null ? null : ctx.choosePosition(in);
                            if (!ctx.destroy(out) || in == null) return;
                            ctx.then();
                            if (ctx.state().player(ctx.controller()).freeMonsterZone() >= 0) ctx.specialSummon(in, ctx.controller(), pos);
                        }));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean fire(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.hasAttribute(c, Attribute.FIRE); }

    private static boolean fireKing(CardInstance c) { return Filters.isArchetype(c, "Fire King"); }

    private static List<CardInstance> deck(EffectContext ctx, java.util.function.Predicate<CardInstance> p) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(p).toList();
    }

    private static List<CardInstance> heirs(EffectContext ctx) {
        return deck(ctx, c -> c.data.isMonster() && fireKing(c) && !Filters.hasName(c, "Fire King High Avatar Garunix")
                && ctx.canBeSpecialSummoned(c));
    }

    private static List<CardInstance> warriors(EffectContext ctx) {
        return deck(ctx, c -> fire(ctx, c) && Stream.of(MonsterRace.BEAST, MonsterRace.BEAST_WARRIOR, MonsterRace.WINGED_BEAST)
                .anyMatch(x -> x == ctx.race(c)) && ctx.canBeSpecialSummoned(c));
    }

    /** « During the next Standby Phase after this card was destroyed by a card effect and sent to the GY » : note le tour visé. */
    private static EffectDefinition.Builder destroyedMark() {
        return on("marked", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.alsoJustSentToGraveyard((ctx, e) -> {
            CardInstance me = ctx.source();
            if (e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == me.uid && me.zone() == ZoneType.GRAVEYARD)
                ctx.setCardCounter(me, STANDBY, ctx.state().turnNumber() + (ctx.state().phase() == Phase.DRAW ? 0 : 1));
        }));
    }

    private static EffectDefinition.Builder nextStandby(String key) {
        return on(key, EffectType.TRIGGER).when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.cardCounter(ctx.source(), STANDBY) == ctx.state().turnNumber());
    }

    /** « If a face-up "Fire King" monster you control is destroyed by a card effect: You can Special Summon this card from your hand. » */
    private static EffectDefinition.Builder fromHandWhenKingDies() {
        return on("leap", EffectType.TRIGGER).optional().fromHand().specialSummons()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d) || d.byBattle() || ctx.source().zone() != ZoneType.HAND) return false;
                    CardInstance c = ctx.state().card(d.uid());
                    return c != null && c != ctx.source() && c.data.isMonster() && fireKing(c)
                            && ctx.wasFaceUpWhenItLeftTheField(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                })
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance me = ctx.source();
                    if (me.zone() == ZoneType.HAND && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                            && ctx.canBeSpecialSummoned(me)) ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me));
                });
    }
}
