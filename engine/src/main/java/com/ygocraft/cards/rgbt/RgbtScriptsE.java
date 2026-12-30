package com.ygocraft.cards.rgbt;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectParts.TriggerWhen;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** Raging Battle, lot E : Plantes, Aquatiques. */
final class RgbtScriptsE {
    private RgbtScriptsE() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, EffectParts.CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f).build();
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }
    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }
    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }
    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean plant(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.PLANT; }
    private static boolean self(EffectContext ctx, DuelEvent.CardDestroyed d) { return d.uid() == ctx.source().uid; }

    private static void add(CardScriptRegistry r, long id, EffectDefinition... effects) { r.register(SimpleScript.of(id, effects)); }

    /** Retient, sans chaîne, le tour où ce monstre a attaqué. */
    private static EffectDefinition attackNote() {
        return on("attacked", CONTINUOUS).onEvent((ctx, e) -> {
            if (e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid)
                ctx.setCardCounter(ctx.source(), "attacked", ctx.state().turnNumber());
        }).build();
    }

    private static boolean afterCalculation(DuelEvent e) {
        return e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION;
    }

    private static List<CardInstance> handAmaryllis(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> Filters.hasName(c, "Phoenixian Cluster Amaryllis") && ctx.canBeSpecialSummonedProperly(c)).toList();
    }

    private static List<CardInstance> gravePlants(EffectContext ctx) {
        return ctx.banishableGraveyardMonsters((x, c) -> c != x.source() && plant(x, c));
    }

    private static List<CardInstance> deckThorns(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.hasName(c, "Evil Thorn") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> divaTargets(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.SEA_SERPENT && ctx.levelAtMost(c, 3)
                && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean archerHolds(EffectContext ctx, CardInstance equip) {
        return ctx.cardCounter(equip, "archer") == ctx.source().uid + 1 && ctx.equippedMonster(equip) == ctx.source();
    }

    private static boolean archerBusy(EffectContext ctx) {
        return ctx.state().allCards().stream().anyMatch(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE && archerHolds(ctx, c));
    }

    private static boolean otterBeast(EffectContext ctx) {
        return me(ctx).monsters().stream().anyMatch(c -> c != ctx.source() && c.isFaceUp() && ctx.race(c) == MonsterRace.BEAST);
    }

    /** Le monstre du contrôleur qui combat (attaquant ou attaqué), sinon null. */
    private static CardInstance myBattler(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        if (a != null && a.controller() == ctx.controller() && monsterUp(a)) return a;
        return t != null && t.controller() == ctx.controller() && monsterUp(t) ? t : null;
    }

    static void register(CardScriptRegistry r) {
        // Phoenixian Seed
        add(r, 96553688L, on("bloom", IGNITION).specialSummons()
                .condition(ctx -> monsterUp(ctx.source()) && !handAmaryllis(ctx).isEmpty())
                .cost(Cost.sending(Cost.of(ctx -> monsterUp(ctx.source()), ctx -> ctx.sendToGraveyard(ctx.source()))))
                .resolve(ctx -> {
                    List<CardInstance> hand = handAmaryllis(ctx);
                    if (hand.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", hand, 1, 1).getFirst();
                    ctx.specialSummonProperly(c, ctx.controller(), ctx.choosePosition(c));
                }).build());

        // Phoenixian Cluster Amaryllis
        add(r, 23558733L,
                rule("only_by", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                attackNote(),
                on("wither", TRIGGER).threatensMonsters().allowedInDamageStep()
                        .when((ctx, e) -> afterCalculation(e) && monsterUp(ctx.source())
                                && ctx.cardCounter(ctx.source(), "attacked") == ctx.state().turnNumber())
                        .resolve(ctx -> {
                            ctx.setCardCounter(ctx.source(), "attacked", 0);
                            if (monsterUp(ctx.source())) ctx.destroy(ctx.source());
                        }).build(),
                on("burst", TRIGGER).allowedInDamageStep().inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .when(TriggerWhen.by((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && self(ctx, d)
                                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.triggerEvents().stream()
                                        .anyMatch(o -> o instanceof DuelEvent.CardMoved m && m.uid() == d.uid() && m.from() == ZoneType.MONSTER_ZONE),
                                (ctx, e) -> ctx.controllerWhenItLeftTheField(ctx.source())))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 800)).build(),
                on("rebirth", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummonedProperly(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.banish_cost", RgbtScriptsE::gravePlants, 1,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD)
                                ctx.specialSummonProperly(ctx.source(), ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }).build());

        // Rose Tentacles
        add(r, 41160533L,
                rule("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                on("lash", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.START
                                && ctx.state().turnPlayer() == ctx.controller() && monsterUp(ctx.source())
                                && foe(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && plant(ctx, c)))
                        .resolve(ctx -> {
                            if (monsterUp(ctx.source())) ctx.allowAttacks(ctx.source(),
                                    1 + (int) foe(ctx).monsters().stream().filter(c -> c.isFaceUp() && plant(ctx, c)).count());
                        }).build(),
                on("prey", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.AttackDeclared a) || a.targetUid() < 0) return;
                    int other = a.attackerUid() == ctx.source().uid ? a.targetUid() : a.targetUid() == ctx.source().uid ? a.attackerUid() : -1;
                    CardInstance o = other < 0 ? null : ctx.state().card(other);
                    if (other >= 0) ctx.setCardCounter(ctx.source(), "prey", o != null && monsterUp(o) && plant(ctx, o) ? other + 1 : 0);
                }).build(),
                on("thorns", TRIGGER).allowedInDamageStep().inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && monsterUp(ctx.source()) && !self(ctx, d)
                                && (ctx.cardCounter(ctx.source(), "prey") == d.uid() + 1
                                || ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && plant(ctx, c))))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 300)).build());

        // Hedge Guard
        add(r, 59042331L, on("shelter", QUICK).fromHand().allowedInDamageStep()
                .condition(ctx -> ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION && ctx.source().zone() == ZoneType.HAND
                        && myBattler(ctx) != null)
                .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                .resolve(ctx -> {
                    CardInstance m = myBattler(ctx);
                    if (m == null) return;
                    ctx.surviveThisBattle(m);
                    ctx.modifyStatsUntil(m, -(ctx.effectiveAtk(m) / 2), 0, EffectContext.Until.END_OF_TURN);
                }).build());

        // Evil Thorn
        add(r, 85431040L, on("burst", IGNITION).specialSummons().inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .condition(ctx -> monsterUp(ctx.source()) && ctx.cardCounter(ctx.source(), "muted") == 0)
                .cost(Cost.tributeSelf())
                .resolve(ctx -> {
                    ctx.inflictDamage(ctx.opponent(), 300);
                    ctx.andThen(next -> {
                        List<CardInstance> deck = deckThorns(next);
                        int free = (int) next.freeMonsterZoneCodes().stream().filter(z -> z / 5 == next.controller()).count();
                        if (deck.isEmpty() || free == 0) return;
                        List<CardInstance> chosen = next.select("ygocraft.select.special_summon", deck, 0, Math.min(2, Math.min(free, deck.size())));
                        for (CardInstance c : chosen)
                            if (next.specialSummon(c, next.controller(), BattlePosition.FACE_UP_ATTACK)) next.setCardCounter(c, "muted", 1);
                        next.shuffleDeck(next.controller());
                    });
                }).build());

        // Thorn of Malice
        EffectParts.CardFilter thornHost = (ctx, c) -> Filters.hasName(c, "Black Rose Dragon") || plant(ctx, c);
        add(r, 65079854L, MrdScripts.equipActivation(thornHost, 600, 0), LobScripts.equipOnlyTo(thornHost),
                rule("pierce", RestrictionKind.PIERCING, (ctx, c) -> c == ctx.equippedMonster(ctx.source())),
                rule("spare", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source()), a = ctx.attacker(), t = ctx.attackTarget();
                    return m != null && c.controller() != m.controller() && (c == a && m == t || c == t && m == a);
                }),
                on("note", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    if (m != null && e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == m.uid)
                        ctx.setCardCounter(ctx.source(), "lashed", a.targetUid() < 0 ? 0 : ctx.state().turnNumber());
                }).build(),
                on("wilt", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> afterCalculation(e)
                                && (up(ctx.source()) ? ctx.cardCounter(ctx.source(), "lashed") : ctx.previousCardCounter(ctx.source(), "lashed"))
                                == ctx.state().turnNumber())
                        .resolve(ctx -> {
                            if (up(ctx.source())) ctx.setCardCounter(ctx.source(), "lashed", 0);
                            foe(ctx).monsters().stream().filter(ctx::foughtInLastBattle).findFirst()
                                    .ifPresent(c -> ctx.modifyStats(c, -600, -600));
                        }).build());

        // Supremacy Berry
        add(r, 98380593L, on("activate", CARD_ACTIVATION)
                .recoversLp(EffectParts.DamageThreat.CONTROLLER).inflictsDamage(EffectParts.DamageThreat.CONTROLLER)
                .cost(Cost.of(ctx -> me(ctx).lifePoints() != foe(ctx).lifePoints(),
                        ctx -> ctx.setCostValue(me(ctx).lifePoints() < foe(ctx).lifePoints() ? 1 : 0)))
                .resolve(ctx -> {
                    if (ctx.costValue() == 1) ctx.gainLifePoints(ctx.controller(), 2000);
                    else ctx.inflictDamage(ctx.controller(), 1000);
                }).build());

        // Dark Verger
        add(r, 50164989L, on("sprout", TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.player() != ctx.controller()
                            || s.type() != SummonType.NORMAL && s.type() != SummonType.TRIBUTE) return false;
                    CardInstance c = ctx.state().card(s.uid());
                    return c != null && plant(ctx, c) && c.data.monster().has(MonsterAbility.TUNER) && ctx.source().zone() == ZoneType.GRAVEYARD;
                })
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0
                        && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    if (ctx.source().zone() == ZoneType.GRAVEYARD)
                        ctx.specialSummon(ctx.source(), ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                }).build());

        // Snowman Eater
        add(r, 91133740L, on("devour", FLIP).destroysTargets().threatensMonsters()
                .target(Targeting.exactly(1, Filters.faceUpMonster()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build());

        // Tree Otter
        add(r, 71759912L, on("cheer", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()) && otterBeast(ctx))
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (otterBeast(ctx) && ctx.isStillValidTarget(t) && monsterUp(t))
                        ctx.modifyStatsUntil(t, 1000, 0, EffectContext.Until.END_OF_TURN);
                }).build());

        // Spined Gillman
        add(r, 42463414L, on("school", CONTINUOUS).aura(new EffectParts.StatAura((ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()
                && (ctx.race(c) == MonsterRace.FISH || ctx.race(c) == MonsterRace.SEA_SERPENT || ctx.race(c) == MonsterRace.AQUA), 400, 0)).build());

        // Deep Sea Diva
        add(r, 78868119L, on("song", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !divaTargets(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> deck = divaTargets(ctx);
                    if (deck.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", deck, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    ctx.shuffleDeck(ctx.controller());
                }).build());

        // Mermaid Archer — shortcut: le monstre équipé est toujours détruit à sa place, sans demander (comme les Unions)
        add(r, 4252828L,
                on("capture", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && me(ctx).freeSpellTrapZone() >= 0 && !archerBusy(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && c != ctx.source()
                                && !c.isToken() && ctx.levelAtMost(c, 3)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (monsterUp(ctx.source()) && !archerBusy(ctx) && ctx.isStillValidTarget(t) && ctx.equipMonster(t, ctx.source()))
                                ctx.setCardCounter(t, "archer", ctx.source().uid + 1);
                        }).build(),
                on("bow", CONTINUOUS).scalingAura((ctx, c) -> c == ctx.source(), ctx -> archerBusy(ctx) ? 800 : 0, ctx -> 0).build(),
                rule("ransom", RestrictionKind.DESTROYS_EQUIP_INSTEAD, RgbtScriptsE::archerHolds));

        // Against the Wind
        add(r, 64952266L, on("activate", CARD_ACTIVATION).inflictsDamage(EffectParts.DamageThreat.CONTROLLER)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && Filters.isArchetype(c, "Blackwing")))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    ctx.inflictDamage(ctx.controller(), Math.max(0, t.data.monster().atk()));
                    ctx.returnToHand(t);
                }).build());
    }
}
