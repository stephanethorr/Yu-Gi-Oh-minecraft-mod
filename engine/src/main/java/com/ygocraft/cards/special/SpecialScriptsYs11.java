package com.ygocraft.cards.special;

import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

/** Starter Deck: Dawn of the Xyz (YS11), les premiers monstres Xyz. */
final class SpecialScriptsYs11 {
    private SpecialScriptsYs11() {}

    static void register(CardScriptRegistry r) {
        // Number 39: Utopia — détachez 1 Matériel pour annuler l'attaque ; attaquée sans Matériel, elle est détruite.
        r.register(SimpleScript.of(84013238L,
                on("negate", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared && up(ctx.source()))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> ctx.negateAttack()).build(),
                on("frail", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid && up(ctx.source())
                                && ctx.overlayCount(ctx.source()) == 0)
                        .resolve(ctx -> { if (up(ctx.source()) && ctx.overlayCount(ctx.source()) == 0) ctx.destroy(ctx.source()); }).build()));

        // Gachi Gachi Gantetsu — un Matériel à la place de la destruction ; +200 ATK/DEF par Matériel à vos monstres.
        r.register(SimpleScript.of(10002346L,
                on("shell", EffectType.CONTINUOUS).restriction(RestrictionKind.MAY_DETACH_INSTEAD, (ctx, c) -> c == ctx.source()).build(),
                on("rally", EffectType.CONTINUOUS).scalingAura((ctx, c) -> c.controller() == ctx.controller() && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(),
                        ctx -> 200 * ctx.overlayCount(ctx.source()), ctx -> 200 * ctx.overlayCount(ctx.source())).build()));

        // Grenosaurus — après une destruction au combat : détachez 1 Matériel, 1000 dommages.
        r.register(SimpleScript.of(47506081L, on("bite", EffectType.TRIGGER).optional().inflictsDamage((ctx, p) -> p == ctx.opponent())
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                        && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && ctx.controllerWhenItLeftTheField(c) == ctx.opponent()
                        && c.zone() == ZoneType.GRAVEYARD))
                .cost(Cost.detach(1))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)).build()));

        // Zubaba Knight — détruit le monstre face recto en Défense qu'il attaque, au début de la Damage Step.
        r.register(SimpleScript.of(97896503L, on("slash", EffectType.TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && defending(ctx) != null)
                .allowedInDamageStep()
                .resolve(ctx -> { CardInstance t = defending(ctx); if (t != null) ctx.destroy(t); }).build()));

        // Ganbara Knight — visé par une attaque en Position d'Attaque : passe en Défense.
        r.register(SimpleScript.of(24291651L, on("brace", EffectType.TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid && inAttack(ctx.source()))
                .resolve(ctx -> { if (inAttack(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE); }).build()));

        // Feedback Warrior — Invoqué Normalement ou Spécialement : 1 de vos monstres devient Niveau 3.
        r.register(SimpleScript.of(50785356L, on("echo", EffectType.TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP
                        && s.type() != SummonType.SET)
                .target(Targeting.exactly(1, (ctx, c) -> mineUp(ctx, c) && c.data.monster().hasLevel()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.setCardCounter(t, DuelEngine.LEVEL_FIXED_KEY, 3);
                }).build()));

        // Key Man the Key Warrior — Niveau 3 jusqu'à la End Phase.
        r.register(SimpleScript.of(23168060L, on("turn", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .resolve(ctx -> { if (up(ctx.source())) ctx.setLevelThisTurn(ctx.source(), 3); }).build()));

        // Speed Bird — détruit au combat : Invoquez 2 monstres de Niveau 2 du Cimetière, effets annulés.
        r.register(SimpleScript.of(86174055L, on("flock", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> {
                    var me = ctx.state().player(ctx.controller());
                    return me.roomForMonster(-1) && java.util.stream.IntStream.range(0, 5).filter(me::monsterZoneUsable).count() >= 2;
                })
                .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && ctx.level(c) == 2 && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    List<CardInstance> found = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    List<BattlePosition> positions = found.stream().map(ctx::choosePosition).toList();   // questions d'abord
                    for (int i = 0; i < found.size(); i++) {
                        if (ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                        if (ctx.specialSummon(found.get(i), ctx.controller(), positions.get(i))) ctx.negateEffects(found.get(i));
                    }
                }).build()));

        // Tenshin — +400 ATK par monstre de Niveau 2 face recto que vous contrôlez.
        r.register(SimpleScript.of(59563768L, on("halo", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                ctx -> 400 * (int) ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(c -> c.isFaceUp() && ctx.level(c) == 2).count(),
                ctx -> 0).build()));

        // Shine Knight — Niveau 4 en Défense face recto. shortcut: +1 Niveau (3 imprimé), à revoir si un effet fixe son Niveau.
        r.register(SimpleScript.of(86952477L, on("guard", EffectType.CONTINUOUS).restriction(RestrictionKind.LEVEL_PLUS_ONE,
                (ctx, c) -> c == ctx.source() && c.isFaceUp() && !c.position().isAttack()).build()));

        // Blustering Winds
        r.register(SimpleScript.of(22346472L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> mineUp(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp())
                        ctx.modifyStatsUntil(t, 1000, 1000, EffectContext.Until.NEXT_OWN_STANDBY);
                }).build()));

        // Harmonic Waves
        r.register(SimpleScript.of(58441120L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and((ctx, c) -> c.data.monster().hasLevel())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.setLevelThisTurn(t, 4);
                }).build()));

        // Xyz Energy — détachez 1 de vos Matériels : détruisez 1 monstre adverse face recto.
        r.register(SimpleScript.of(85839825L, on("activate", EffectType.CARD_ACTIVATION).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .cost(Cost.choose("ygocraft.select.detach", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .flatMap(c -> c.overlayUnits().stream()).toList(), 1, (ctx, l) -> ctx.detachMaterial(l.getFirst())))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp()) ctx.destroy(ctx.target(0)); }).build()));

        // Reinforced Space — +300 ATK par Matériel à chacun de vos Xyz, jusqu'à la End Phase.
        r.register(SimpleScript.of(11224934L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> !loadedXyz(ctx).isEmpty())
                .resolve(ctx -> loadedXyz(ctx).forEach(c ->
                        ctx.modifyStatsUntil(c, 300 * ctx.overlayCount(c), 0, EffectContext.Until.END_OF_TURN))).build()));

        // Xyz Effect — quand vous Invoquez un Xyz : détruisez 1 carte du Terrain.
        r.register(SimpleScript.of(58628539L, on("activate", EffectType.CARD_ACTIVATION).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s
                        && s.type() == SummonType.XYZ && s.player() == ctx.controller()))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c != ctx.source()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean inAttack(CardInstance c) { return up(c) && c.position().isAttack(); }

    private static boolean mineUp(EffectContext ctx, CardInstance c) { return up(c) && c.controller() == ctx.controller(); }

    /** Le monstre en Défense face recto que la source attaque, ou null. */
    private static CardInstance defending(EffectContext ctx) {
        CardInstance t = ctx.attackTarget();
        return up(ctx.source()) && ctx.attacker() == ctx.source() && t != null && up(t) && !t.position().isAttack() ? t : null;
    }

    private static List<CardInstance> loadedXyz(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> c.isFaceUp() && c.data.monster().isXyz() && ctx.overlayCount(c) > 0).toList();
    }
}
