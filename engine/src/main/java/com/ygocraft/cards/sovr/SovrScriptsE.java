package com.ygocraft.cards.sovr;

import com.ygocraft.cards.ioc.IocScriptsB;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectParts.TriggerWhen;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** Stardust Overdrive, lot E : produits hors Ancient Prophecy (Hidden Arsenal, Barrière de Glace, Vallée de Brume…). */
final class SovrScriptsE {
    private SovrScriptsE() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }
    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean named(CardInstance c, String x) { return c.data.isMonster() && Filters.isArchetype(c, x); }

    private static boolean diedInBattle(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    static void register(CardScriptRegistry r) {
        sabers(r);
        flamvells(r);
        iceBarrier(r);
        mistValley(r);
        darkness(r);
    }

    private static void sabers(CardScriptRegistry r) {
        // XX-Saber Gardestrike
        add(r, 42024143L, on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty() && me(ctx).monsters().isEmpty()
                && me(ctx).graveyard().stream().filter(c -> named(c, "X-Saber")).count() >= 2));

        // X-Saber Axel
        add(r, 53100061L, on("draw", TRIGGER).allowedInDamageStep().drawsCards()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle() || !monsterUp(ctx.source())) return false;
                    CardInstance c = ctx.state().card(d.uid());
                    return c != null && c.zone() == ZoneType.GRAVEYARD && named(c, "Saber");
                })
                .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // X-Saber Uruz
        add(r, 26993374L, on("bury", TRIGGER).optional().canMissTiming().allowedInDamageStep()
                .when((ctx, e) -> monsterUp(ctx.source()) && e instanceof DuelEvent.CardDestroyed d && d.byBattle()
                        && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent()))
                .cost(Cost.tributing(Cost.of(ctx -> monsterUp(ctx.source()), ctx -> {
                    ctx.setCostValue(ctx.destroyedByBattleThisTurn(ctx.source()).stream().filter(c -> c.owner == ctx.opponent())
                            .reduce((a, b) -> b).map(c -> c.uid).orElse(-1));
                    ctx.tribute(ctx.source());
                })))
                .resolve(ctx -> {
                    CardInstance c = ctx.state().card(ctx.costValue());
                    if (c != null && c.zone() == ZoneType.GRAVEYARD) ctx.sendToDeckTop(c);
                }));
    }

    private static List<CardInstance> dragnovs(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.hasName(c, "Flamvell Dragnov")).toList();
    }

    private static void flamvells(CardScriptRegistry r) {
        // Flamvell Dragnov
        add(r, 68226653L,
                on("burn", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .when(TriggerWhen.by(SovrScriptsE::diedInBattle, (ctx, e) -> ctx.controllerWhenItLeftTheField(ctx.source())))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)),
                on("grave_search", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard() && !dragnovs(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> me(ctx).monsters().stream()
                                        .filter(c -> c.isFaceUp() && ctx.hasAttribute(c, Attribute.FIRE)).toList(), 1,
                                (ctx, chosen) -> {
                                    chosen.forEach(ctx::banish);
                                    ctx.banish(ctx.source());
                                }))
                        .resolve(ctx -> {
                            List<CardInstance> found = dragnovs(ctx);
                            if (!found.isEmpty()) ctx.returnToHand(ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Flamvell Magician
        add(r, 95621257L, on("ally", CONTINUOUS).scalingAura(Filters.self(),
                ctx -> me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && named(c, "Ally of Justice")) ? 400 : 0, ctx -> 0));

        // Flamvell Uruquizas
        add(r, 53714009L,
                on("pierce", CONTINUOUS).restriction(RestrictionKind.PIERCING, Filters.self()),
                on("grow", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid
                                && b.player() == ctx.opponent() && monsterUp(ctx.source()))
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.modifyStats(ctx.source(), 300, 0); }));
    }

    private static void iceBarrier(CardScriptRegistry r) {
        // Blizzed, Defender of the Ice Barrier
        add(r, 60161788L, on("draw", TRIGGER).allowedInDamageStep().drawsCards()
                .when(TriggerWhen.by(SovrScriptsE::diedInBattle, (ctx, e) -> ctx.controllerWhenItLeftTheField(ctx.source())))
                .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Cryomancer of the Ice Barrier
        add(r, 23950192L, on("frost", CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE
                && me(ctx).monsters().stream().anyMatch(o -> o != ctx.source() && o.isFaceUp() && named(o, "Ice Barrier"))
                && ctx.level(c) >= 4));

        // Brionac, Dragon of the Ice Barrier
        CardFilter foeCard = (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent();
        add(r, 50321796L, on("freeze", IGNITION).hardOncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.chooseUpTo("ygocraft.select.discard_cost", ctx -> me(ctx).hand(),
                        (java.util.function.ToIntFunction<EffectContext>) ctx -> (int) ctx.state().allCards().stream()
                                .filter(c -> foeCard.test(ctx, c) && ctx.canBeTargeted(c)).count(),
                        (ctx, chosen) -> {
                            ctx.setCostValue(chosen.size());
                            chosen.forEach(ctx::discard);
                        }))
                .target(new Targeting(1, 20, foeCard).withSetRule((ctx, s) -> ctx.costValue() == 0 || s.size() == ctx.costValue())
                        .chosenAfterCost())
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)));
    }

    private static void mistValley(CardScriptRegistry r) {
        // Mist Valley Thunderbird
        add(r, 69448290L, on("return", TRIGGER).specialSummons()
                .when(TriggerWhen.by((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.from() == ZoneType.MONSTER_ZONE && m.to() == ZoneType.HAND
                                && ctx.wasFaceUpWhenItLeftTheField(ctx.source()),
                        (ctx, e) -> ctx.source().owner))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() != ZoneType.HAND || me(ctx).freeMonsterZone() < 0 || !ctx.canBeSpecialSummoned(self)) return;
                    if (ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self)))
                        ctx.forbidAttackUntilTurn(ctx.state().card(self.uid), ctx.state().turnNumber());
                }));

        // Mist Valley Shaman
        add(r, 95443805L, on("gale", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.choose("ygocraft.select.return_to_hand", ctx -> me(ctx).monsters().stream().filter(c -> c != ctx.source()).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::returnToHand)))
                .resolve(ctx -> {
                    if (monsterUp(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 500, 0, EffectContext.Until.END_OF_TURN);
                }));

        // Mist Valley Soldier
        r.register(IocScriptsB.afterBattle(22837504L, "gust", (ctx, foe) -> foe.controller() == ctx.opponent(), (ctx, foe) -> ctx.returnToHand(foe)));
    }

    private static List<CardInstance> infernities(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> named(c, "Infernity") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void darkness(CardScriptRegistry r) {
        // Blackwing - Silverwind the Ascendant
        add(r, 33236860L,
                on("gale", TRIGGER).optional().destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SYNCHRO)
                        .condition(ctx -> ctx.state().phase() != Phase.MAIN2)
                        .target(Targeting.upTo(2, (ctx, c) -> monsterUp(c) && ctx.effectiveDef(c) < ctx.effectiveAtk(ctx.source())))
                        .cost(Cost.of(ctx -> ctx.state().phase() != Phase.MAIN2, EffectContext::noBattlePhaseThisTurn))
                        .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(c -> ctx.isStillValidTarget(c) && c.isFaceUp()).toList())),
                on("guard", CONTINUOUS).restriction(RestrictionKind.FIRST_BATTLE_VICTIM_SAVED_PER_OPPONENT_TURN,
                        (ctx, c) -> c.controller() == ctx.controller() && monsterUp(c) && named(c, "Blackwing")));

        // Infernity Necromancer
        add(r, 56209279L,
                on("kneel", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .resolve(ctx -> {
                            if (monsterUp(ctx.source()) && ctx.source().position() == BattlePosition.FACE_UP_ATTACK)
                                ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE);
                        }),
                on("raise", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && me(ctx).hand().isEmpty() && me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && named(c, "Infernity") && !Filters.hasName(c, "Infernity Necromancer") && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));

        // Infernity Force
        add(r, 18712704L, on("activate", CARD_ACTIVATION).specialSummons().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> {
                    CardInstance t = ctx.attackTarget();
                    return ctx.attacker() != null && t != null && t.controller() == ctx.controller() && monsterUp(t)
                            && named(t, "Infernity") && me(ctx).hand().isEmpty() && ctx.state().damageTiming() == null
                            && me(ctx).freeMonsterZone() >= 0 && !infernities(ctx).isEmpty();
                })
                .resolve(ctx -> {
                    List<CardInstance> found = infernities(ctx);
                    CardInstance back = found.isEmpty() || me(ctx).freeMonsterZone() < 0 ? null
                            : ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    BattlePosition pos = back == null ? null : ctx.choosePosition(back);
                    CardInstance a = ctx.attacker();
                    if (a != null) ctx.destroy(a);
                    if (back != null) ctx.specialSummon(back, ctx.controller(), pos);
                }));
    }
}
