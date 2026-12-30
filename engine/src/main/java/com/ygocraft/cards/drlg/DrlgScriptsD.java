package com.ygocraft.cards.drlg;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

/** Dragons of Legend, lot D. */
final class DrlgScriptsD {
    private DrlgScriptsD() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }
    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }
    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }
    private static int freeZones(EffectContext ctx) {
        return (int) java.util.stream.IntStream.range(0, 5).filter(i -> ctx.state().player(ctx.controller()).monsterZone(i) == null).count();
    }
    private static boolean high(EffectContext ctx, CardInstance c) { return up(c) && !c.data.monster().isXyz() && ctx.level(c) >= 10; }

    static void register(CardScriptRegistry r) {
        // Lillybot
        add(r, 68812773L,
                on("orbital", EffectType.TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == com.ygocraft.engine.summon.SummonType.NORMAL || s.type() == com.ygocraft.engine.summon.SummonType.TRIBUTE
                                || s.type() == com.ygocraft.engine.summon.SummonType.FLIP)
                                || e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null
                                && !p.from().isFaceUp() && p.position().isFaceUp())
                        .condition(ctx -> room(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && Filters.hasName(c, "Orbital 7") && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!room(ctx) || !ctx.isStillValidTarget(t)) return;
                            boolean attack = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                                    List.of("ygocraft.option.attack", "ygocraft.option.face_down_defense")) == 0;
                            ctx.specialSummon(t, ctx.controller(), attack ? BattlePosition.FACE_UP_ATTACK : BattlePosition.FACE_DOWN_DEFENSE);
                        }),
                on("convoy", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && !passengers(ctx).isEmpty())
                        .cost(Cost.chooseUpTo("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                        .filter(c -> ctx.race(c) == MonsterRace.MACHINE && ctx.canBeTributed(c)).toList(),
                                ctx -> passengers(ctx).size(), (ctx, chosen) -> {
                                    ctx.setCostValue(chosen.size());
                                    chosen.forEach(ctx::tribute);
                                }))
                        .resolve(ctx -> {
                            var hand = passengers(ctx);
                            int n = Math.min(Math.min(ctx.costValue(), freeZones(ctx)), hand.size());
                            if (n <= 0) return;
                            var chosen = ctx.select("ygocraft.select.special_summon", hand, n, n);
                            var positions = chosen.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < chosen.size(); i++) ctx.specialSummon(chosen.get(i), ctx.controller(), positions.get(i));
                        }));

        // Mound of the Bound Creator
        add(r, 269012L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("untargetable", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED, DrlgScriptsD::high),
                on("sturdy", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, DrlgScriptsD::high),
                on("toll", EffectType.TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.BOTH)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && ctx.source().isFaceUp() && toll(ctx, d.uid()) != null)
                        .resolve(ctx -> ctx.triggerEvents().stream().filter(e -> e instanceof DuelEvent.CardDestroyed d && d.byBattle())
                                .map(e -> toll(ctx, ((DuelEvent.CardDestroyed) e).uid())).filter(java.util.Objects::nonNull)
                                .forEach(c -> ctx.inflictDamage(ctx.controllerWhenItLeftTheField(c), 1000))),
                on("divine", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.zoneWhenItLeftTheField(ctx.source()) != null
                                && ctx.zoneWhenItLeftTheField(ctx.source()).isOnField())   // Posé aussi : « on the field »
                        .condition(ctx -> !divines(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = divines(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Train Connection
        CardFilter train = (ctx, c) -> up(c) && ctx.race(c) == MonsterRace.MACHINE && ctx.hasAttribute(c, Attribute.EARTH);
        add(r, 60879050L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> ctx.banishableGraveyardMonsters((x, c) ->
                                        x.race(c) == MonsterRace.MACHINE && c.data.monster().level() >= 10 && !c.data.monster().isXyz())
                                .stream().filter(c -> c.owner == ctx.controller()).toList(), 2,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .target(Targeting.exactly(1, train))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && train.test(ctx, t)) ctx.equip(ctx.source(), t, 0, 0);
                        }),
                on("locked", EffectType.CONTINUOUS).restriction(RestrictionKind.EQUIPPED_ONLY_BY_ITSELF, (ctx, c) -> false),
                on("fit", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance m = ctx.source().zone().isOnField() ? ctx.equippedMonster(ctx.source()) : null;
                    if (m != null && !train.test(ctx, m)) ctx.destroy(ctx.source());
                }),
                on("double", EffectType.CONTINUOUS).scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()),
                        ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m == null ? 0 : ctx.originalAtk(m);
                        }, ctx -> 0),
                on("pierce", EffectType.CONTINUOUS).restriction(RestrictionKind.PIERCING, (ctx, c) -> c == ctx.equippedMonster(ctx.source())),
                on("alone", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK,
                        (ctx, c) -> c.controller() == ctx.controller() && ctx.equippedMonster(ctx.source()) != null
                                && c != ctx.equippedMonster(ctx.source())));

        // Soul Charge
        add(r, 54447022L,
                on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.state().phase() == com.ygocraft.engine.phase.Phase.MAIN1 && room(ctx))
                        .cost(Cost.of(ctx -> true, ctx -> ctx.restrictThisTurn(RestrictionKind.NO_BATTLE_PHASE,
                                (x, c) -> x.state().turnPlayer() == x.controller())))
                        .target(new Targeting(1, 5, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && ctx.canBeSpecialSummoned(c))
                                .withSetRule((ctx, s) -> s.size() <= freeZones(ctx)))
                        .resolve(ctx -> {
                            var still = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                            if (freeZones(ctx) < still.size())
                                still = ctx.select("ygocraft.select.special_summon", still, freeZones(ctx), freeZones(ctx));
                            var positions = still.stream().map(ctx::choosePosition).toList();
                            int n = 0;
                            for (int i = 0; i < still.size(); i++) if (ctx.specialSummon(still.get(i), ctx.controller(), positions.get(i))) n++;
                            if (n > 0) ctx.setLifePoints(ctx.controller(),
                                    Math.max(0, ctx.state().player(ctx.controller()).lifePoints() - 1000 * n));
                        }));

        // Assault Dog
        add(r, 72714226L,
                on("pack", EffectType.TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> room(ctx) && !dogs(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = dogs(ctx);
                            int max = Math.min(found.size(), freeZones(ctx));
                            if (max <= 0) return;
                            var chosen = ctx.select("ygocraft.select.special_summon", found, 1, max);
                            var positions = chosen.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < chosen.size(); i++) ctx.specialSummon(chosen.get(i), ctx.controller(), positions.get(i));
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Shooting Star
        add(r, 47264717L,
                on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep().destroysTargets().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> ctx.state().monstersOnField().stream().anyMatch(c -> c.isFaceUp() && Filters.isArchetype(c, "Stardust")))
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone().isOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));
    }

    private static List<CardInstance> passengers(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isMonster()
                && (Filters.isArchetype(c, "Photon") || Filters.isArchetype(c, "Galaxy")) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> dogs(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> Filters.hasName(c, "Assault Dog") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> divines(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().attribute() == Attribute.DIVINE).toList();
    }

    /** Le monstre {@code uid}, détruit au combat par un monstre de Niveau 10 ou plus encore sur le Terrain et envoyé au Cimetière. */
    private static CardInstance toll(EffectContext ctx, int uid) {
        CardInstance victim = ctx.state().card(uid);
        if (victim == null || victim.zone() != ZoneType.GRAVEYARD) return null;
        return ctx.state().monstersOnField().stream().anyMatch(m -> high(ctx, m)
                && ctx.destroyedByBattleThisTurn(m).stream().anyMatch(v -> v.uid == uid)) ? victim : null;
    }
}
