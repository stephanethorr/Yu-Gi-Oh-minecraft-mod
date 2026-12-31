package com.ygocraft.cards.core;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

/** Clash of Rebellions, lot B. (Dragong est un Pendule Normal : aucun script.) */
final class CoreScriptsB {
    private CoreScriptsB() {}

    static void register(CardScriptRegistry r) {
        // Odd-Eyes Rebellion Dragon
        r.register(new SimpleScript(45627618L, List.of(
                EffectDefinition.builder("pend_oe_scale", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> inPendulumZone(ctx.source()) && ctx.state().player(ctx.controller()).pendulumScales().size() == 1
                                && !pendulumsInDeck(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (!inPendulumZone(ctx.source()) || ctx.state().player(ctx.controller()).pendulumScales().size() != 1) return;
                            List<CardInstance> found = pendulumsInDeck(ctx);
                            if (found.isEmpty()) return;
                            ctx.placeInPendulumZone(ctx.select("ygocraft.select.pendulum_zone", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                rule("as_level_7", RestrictionKind.PENDULUM_SUMMONS_AS_LEVEL_7, Filters.self()),
                EffectDefinition.builder("oe_rebellion", EffectType.TRIGGER).allowedInDamageStep()
                        .threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() == com.ygocraft.engine.summon.SummonType.XYZ
                                && ctx.source().overlayUnits().stream().anyMatch(u -> u.data.monster() != null && u.data.monster().frame() == MonsterFrame.XYZ))
                        .resolve(ctx -> {
                            List<CardInstance> victims = ctx.state().player(ctx.opponent()).monsters().stream()
                                    .filter(m -> m.isFaceUp() && ctx.levelAtMost(m, 7)).toList();
                            ctx.destroyAll(victims);
                            int destroyed = (int) victims.stream().filter(m -> m.zone() != ZoneType.MONSTER_ZONE).count();
                            if (destroyed > 0) ctx.inflictDamage(ctx.opponent(), 1000 * destroyed);
                            CardInstance self = ctx.source();
                            if (self.zone() != ZoneType.MONSTER_ZONE || !self.isFaceUp()) return;
                            int incarnation = self.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.THIRD_ATTACK, (k, c) -> c == self && c.incarnation() == incarnation);
                        }).build(),
                EffectDefinition.builder("oe_fall", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.zoneWhenItLeftTheField(ctx.source()) == ZoneType.MONSTER_ZONE
                                && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .condition(ctx -> !ctx.state().player(ctx.controller()).pendulumScales().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> scales = List.copyOf(ctx.state().player(ctx.controller()).pendulumScales());
                            ctx.destroyAll(scales);
                            if (scales.stream().anyMatch(c -> !inPendulumZone(c))) ctx.placeInPendulumZone(ctx.source());
                        }).build())));

        // Magical Abductor — Compteurs Magie dans la Zone Pendule comme dans la Zone Monstre.
        r.register(new SimpleScript(10239627L, List.of(MfcScripts.spellCounterCharger(), MfcScripts.spellCounterCharger("pend_spell_charge"),
                EffectDefinition.builder("power", EffectType.CONTINUOUS)
                        .scalingAura(Filters.self(), ctx -> 100 * MfcScripts.spellCounters(ctx, ctx.source()), ctx -> 0).build(),
                EffectDefinition.builder("pend_ma_search", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> inPendulumZone(ctx.source()) && !pendulumsInDeck(ctx).isEmpty())
                        .cost(MfcScripts.removeOwnCounters(3))
                        .resolve(ctx -> search(ctx, pendulumsInDeck(ctx))).build(),
                EffectDefinition.builder("ma_apprentice", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> faceUpMonster(ctx.source()) && !apprentices(ctx).isEmpty())
                        .cost(MfcScripts.removeOwnCounters(3))
                        .resolve(ctx -> search(ctx, apprentices(ctx))).build())));

        // Keeper of the Shrine
        r.register(new SimpleScript(66752837L, List.of(
                rule("double", RestrictionKind.DOUBLE_TRIBUTE, (ctx, summoned) -> ctx.race(summoned) == MonsterRace.DRAGON),
                EffectDefinition.builder("shrine", EffectType.TRIGGER).optional().fromHand().allowedInDamageStep().hardOncePerTurn()
                        .specialSummons()
                        .when((ctx, e) -> (ctx.source().zone() == ZoneType.HAND || ctx.source().zone() == ZoneType.GRAVEYARD)
                                && fallenDragon(ctx, e) != null && ctx.canBeSpecialSummoned(ctx.source()))
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .cost(EffectParts.Cost.of(EffectParts.Condition.ALWAYS, ctx -> ctx.setCostValue(
                                ctx.recentEvents().stream().map(e -> fallenDragon(ctx, e)).anyMatch(c -> c != null && c.data.isNormalMonster()) ? 1 : 0)))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() != ZoneType.HAND && self.zone() != ZoneType.GRAVEYARD || !ctx.canBeSpecialSummoned(self)
                                    || !ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self)) || ctx.costValue() != 1) return;
                            List<CardInstance> normals = ctx.state().player(ctx.controller()).graveyard().stream()
                                    .filter(c -> c.data.isNormalMonster() && ctx.race(c) == MonsterRace.DRAGON).toList();
                            if (normals.isEmpty()) return;
                            ctx.select("ygocraft.select.add_to_hand", normals, 0, 1).forEach(ctx::returnToHand);
                        }).build())));

        // Sky Dragoons of Draconia — Effet Pendule seulement (Monstre Normal).
        r.register(SimpleScript.of(68182934L, EffectDefinition.builder("pend_sky_strike", EffectType.TRIGGER).optional().oncePerTurn()
                .allowedInDamageStep()
                .when((ctx, e) -> inPendulumZone(ctx.source()) && e instanceof DuelEvent.BattleDamage b && b.player() == ctx.opponent()
                        && ctx.state().card(b.sourceUid()) != null && ctx.state().card(b.sourceUid()).data.isNormalMonster()
                        && ctx.state().card(b.sourceUid()).controller() == ctx.controller())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                .destroysTargets()
                .threatensMonsters(EffectParts.MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                .resolve(ctx -> { if (inPendulumZone(ctx.source()) && ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Archfiend Eccentrick
        r.register(new SimpleScript(57624336L, List.of(
                EffectDefinition.builder("pend_ec_break", EffectType.IGNITION).hardOncePerTurn().destroysTargets()
                        .condition(ctx -> inPendulumZone(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE && c != ctx.source()))
                        .resolve(ctx -> {
                            if (inPendulumZone(ctx.source()) && ctx.isStillValidTarget(ctx.target(0)))
                                ctx.destroyAll(List.of(ctx.target(0), ctx.source()));
                        }).build(),
                EffectDefinition.builder("ec_tribute", EffectType.IGNITION).hardOncePerTurn().destroysTargets()
                        .threatensMonsters(EffectParts.MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> faceUpMonster(ctx.source()))
                        .cost(EffectParts.Cost.tributing(EffectParts.Cost.of(ctx -> ctx.canBeTributed(ctx.source()), ctx -> ctx.tribute(ctx.source()))))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c != ctx.source()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())));

        // Bird of Paradise Lost
        r.register(new SimpleScript(84845628L, List.of(
                EffectDefinition.builder("choir", EffectType.CONTINUOUS)
                        .scalingAura(Filters.self(), ctx -> 100 * tuners(ctx), ctx -> 100 * tuners(ctx)).build(),
                EffectDefinition.builder("paradise_lure", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> faceUpMonster(ctx.source()))
                        .cost(EffectParts.Cost.sending(EffectParts.Cost.choose("ygocraft.select.send_to_grave",
                                ctx -> ctx.state().player(ctx.controller()).hand().stream()
                                        .filter(c -> c.data.isMonster() && ctx.isTuner(c)).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                                && Filters.controlCanChange().test(ctx, c)))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.takeControl(ctx.target(0), EffectContext.Until.END_OF_TURN);
                        }).build())));

        // Escher the Frost Vassal
        r.register(SimpleScript.of(24326617L, EffectDefinition.builder("procedure", EffectType.CONTINUOUS)
                .handSpecialSummon(ctx -> ctx.state().player(ctx.opponent()).spellTraps().stream()
                        .filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE).count() >= 2).build()));
    }

    /** Dragon (pas « Keeper of the Shrine ») face recto parti du Terrain au Cimetière, par un effet ou détruit au combat. */
    private static CardInstance fallenDragon(EffectContext ctx, DuelEvent e) {
        int uid;
        if (e instanceof DuelEvent.GraveByCardEffect g && g.from() == ZoneType.MONSTER_ZONE) uid = g.uid();
        else if (e instanceof DuelEvent.CardDestroyed d && d.byBattle()) uid = d.uid();
        else return null;
        CardInstance c = ctx.state().card(uid);
        return c != null && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && !c.data.name().equals("Keeper of the Shrine")
                && ctx.wasFaceUpWhenItLeftTheField(c) && ctx.raceWhenItLeftTheField(c) == MonsterRace.DRAGON ? c : null;
    }

    private static boolean inPendulumZone(CardInstance c) {
        return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && c.isPendulumCard();
    }

    private static boolean faceUpMonster(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static List<CardInstance> pendulumsInDeck(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && c.data.monster().isPendulum()).toList();
    }

    private static List<CardInstance> apprentices(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.SPELLCASTER && ctx.level(c) == 1).toList();
    }

    private static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        ctx.returnToHand(ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
        ctx.shuffleDeck(ctx.controller());
    }

    private static int tuners(EffectContext ctx) {
        return (int) ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.isMonster() && ctx.isTuner(c)).count();
    }

    private static EffectDefinition rule(String key, RestrictionKind kind, EffectParts.CardFilter affected) {
        return EffectDefinition.builder(key, EffectType.CONTINUOUS).restriction(kind, affected).build();
    }
}
