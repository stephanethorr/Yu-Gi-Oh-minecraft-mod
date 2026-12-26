package com.ygocraft.cards.ltgy;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.stream.Stream;

/** Lord of the Tachyon Galaxy (et produits spéciaux du lot), lot E. */
final class LtgyScriptsE {
    private LtgyScriptsE() {}

    static void register(CardScriptRegistry r) {
        // Number 107: Galaxy-Eyes Tachyon Dragon
        r.register(SimpleScript.of(88177324L, on("tachyon", EffectType.TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.START
                        && ctx.state().turnPlayer() == ctx.controller() && up(ctx.source()))
                .condition(ctx -> up(ctx.source()) && others(ctx).stream().anyMatch(c -> resettable(ctx, c)))
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    List<CardInstance> found = others(ctx).stream().filter(c -> resettable(ctx, c)).toList();
                    if (found.isEmpty()) return;
                    for (CardInstance c : others(ctx)) {
                        ctx.negateEffects(c);
                        if (ctx.effectiveAtk(c) != ctx.originalAtk(c)) ctx.setFinalAtk(c, ctx.originalAtk(c));
                        if (!c.data.monster().isLink() && ctx.effectiveDef(c) != ctx.originalDef(c)) ctx.setFinalDef(c, ctx.originalDef(c));
                    }
                    CardInstance me = ctx.source();
                    if (!up(me)) return;
                    int life = me.incarnation(), turn = ctx.state().turnNumber(), foe = ctx.opponent();
                    ctx.allowAttacks(me, 2);
                    ctx.watchEvents(turn, (c2, e) -> {
                        CardInstance self = c2.source();
                        if (self.incarnation() != life || !up(self)) return true;
                        if (e instanceof DuelEvent.ChainLinkResolved d && !d.fizzled() && c2.state().phase() == Phase.BATTLE && !c2.effectsNegated(self)
                                && c2.activationsThisTurn().stream().filter(a -> a.uid() == d.uid())
                                .reduce((x, y) -> y).map(a -> a.player() == foe).orElse(false))
                            c2.modifyStatsUntil(self, 1000, 0, EffectContext.Until.END_OF_BATTLE_PHASE);
                        return false;
                    });
                }).build()));

        // Number 69: Heraldry Crest
        r.register(SimpleScript.of(2407234L,
                on("silence", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .resolve(ctx -> others(ctx).stream().filter(c -> c.data.monster().isXyz()).toList().forEach(ctx::negateEffects))
                        .build(),
                on("mimic", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && up(c) && c.data.monster().isXyz()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.copyUntilEndPhase(ctx.source(), t);
                        }).build()));

        // Rank-Up-Magic Barian's Force
        r.register(SimpleScript.of(47660516L, rankUp(
                (ctx, base) -> base.data.monster().isXyz(),
                (ctx, base, x) -> numberC(x) && x.data.monster().race() == ctx.race(base), true)));

        // Rank-Up-Magic Limited Barian's Force
        r.register(SimpleScript.of(92365601L, rankUp(
                (ctx, base) -> base.data.monster().isXyz() && base.data.monster().rank() == 4,
                (ctx, base, x) -> x.data.name().matches("Number C\\d.*"), false)));

        // Number 22: Zombiestein
        r.register(SimpleScript.of(73445448L,
                on("only_xyz", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_BY, (ctx, by) -> false).build(),
                on("curse", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.source().position().isAttack())
                        .cost(Cost.chooseSet("ygocraft.select.detach_and_send",
                                ctx -> Stream.concat(ctx.source().overlayUnits().stream(), hand(ctx).stream()).toList(), 2,
                                ctx -> !ctx.source().overlayUnits().isEmpty() && !hand(ctx).isEmpty(),
                                (ctx, chosen) -> chosen.stream().filter(c -> c.zone() == ZoneType.OVERLAY).count() == 1,
                                (ctx, chosen) -> chosen.stream().sorted((x, y) -> Boolean.compare(x.zone() == ZoneType.OVERLAY, y.zone() == ZoneType.OVERLAY))
                                        .forEach(c -> { if (c.zone() == ZoneType.OVERLAY) ctx.detachMaterial(c); else ctx.sendToGraveyard(c); })))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source(), t = ctx.target(0);
                            if (!up(me) || !me.position().isAttack()) return;
                            ctx.changePosition(me, BattlePosition.FACE_UP_DEFENSE);
                            if (me.position().isAttack() || !ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            int uid = t.uid, life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> c.uid == uid && c.incarnation() == life);
                        }).build()));

        // Number C39: Utopia Ray V
        r.register(SimpleScript.of(66970002L,
                on("legacy", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.destroyedBy(ctx.source()) == ctx.opponent()
                                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && c.data.monster().isXyz()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.shuffleIntoDeckOf(t, t.owner);
                        }).build(),
                on("vee", EffectType.IGNITION).oncePerTurn().inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysTargets()
                        .condition(ctx -> up(ctx.source())
                                && ctx.source().overlayUnits().stream().anyMatch(u -> u.data.name().contains("Utopia")))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            int atk = t.isFaceUp() ? ctx.effectiveAtk(t) : 0;
                            if (ctx.destroy(t) && atk > 0) ctx.inflictDamage(ctx.opponent(), atk);
                        }).build()));

        // ZW - Eagle Claw
        r.register(SimpleScript.of(29353756L,
                on("swoop", EffectType.CONTINUOUS).handSpecialSummon(ctx ->
                        ctx.state().player(ctx.opponent()).lifePoints() >= ctx.state().player(ctx.controller()).lifePoints() + 2000).build(),
                on("unique", EffectType.CONTINUOUS).restriction(RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false).build(),
                on("equip", EffectType.IGNITION)
                        .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && utopia(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source(), t = ctx.target(0);
                            if (!up(me)) return;
                            if (!ctx.isStillValidTarget(t) || !utopia(ctx, t) || !ctx.equipMonster(me, t)) return;
                            ctx.adjustEquipBonus(ctx.state().card(me.uid), 2000, 0);
                        }).build(),
                on("talons", EffectType.CONTINUOUS).restriction(RestrictionKind.NEGATE_ONE_OPPONENT_TRAP_PER_TURN,
                        (ctx, c) -> c == ctx.source() && ctx.equippedMonster(c) != null).build()));
    }

    // ------------------------------------------------------------------ aides

    @FunctionalInterface
    private interface Base { boolean test(EffectContext ctx, CardInstance base); }

    @FunctionalInterface
    private interface Upgrade { boolean test(EffectContext ctx, CardInstance base, CardInstance xyz); }

    /** Cibler un Xyz, Invoquer par-dessus un monstre de Rang +1 ; {@code steal} : puis lui prendre un Matériel adverse. */
    private static EffectDefinition rankUp(Base base, Upgrade upgrade, boolean steal) {
        return on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && base.test(ctx, c)
                        && !upgrades(ctx, c, upgrade).isEmpty()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t) || t.controller() != ctx.controller() || !base.test(ctx, t)) return;
                    List<CardInstance> found = upgrades(ctx, t, upgrade);
                    if (found.isEmpty()) return;
                    CardInstance x = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (!ctx.rankUpSummon(x, t, ctx.choosePosition(x)) || !steal) return;
                    ctx.andThen(next -> {                               // la question vient après l'Invocation
                        List<CardInstance> units = next.state().player(next.opponent()).monsters().stream()
                                .flatMap(m -> m.overlayUnits().stream()).toList();
                        if (up(x) && !units.isEmpty())
                            next.attachMaterial(next.select("ygocraft.select.steal_material", units, 1, 1).getFirst(), x);
                    });
                }).build();
    }

    private static List<CardInstance> upgrades(EffectContext ctx, CardInstance base, Upgrade upgrade) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(x -> x.data.isMonster() && x.data.monster().isXyz() && x.data.monster().rank() == base.data.monster().rank() + 1
                        && upgrade.test(ctx, base, x) && ctx.rankUpSummonable(x, base))
                .toList();
    }

    /** « "Number C" or "CXyz" monster » */
    private static boolean numberC(CardInstance x) { return x.data.name().matches("Number C\\d.*") || x.data.name().startsWith("CXyz"); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean utopia(EffectContext ctx, CardInstance c) {
        return up(c) && c.controller() == ctx.controller() && c.data.name().contains("Utopia");
    }

    private static List<CardInstance> hand(EffectContext ctx) { return ctx.state().player(ctx.controller()).hand(); }

    /** Les autres monstres face recto des deux joueurs. */
    private static List<CardInstance> others(EffectContext ctx) {
        return Stream.of(ctx.controller(), ctx.opponent()).flatMap(p -> ctx.state().player(p).monsters().stream())
                .filter(c -> c != ctx.source() && up(c)).toList();
    }

    /** Ce monstre changerait : effet encore annulable, ou ATK/DEF différentes de celles d'origine. */
    private static boolean resettable(EffectContext ctx, CardInstance c) {
        return ctx.isEffectMonster(c) && !ctx.effectsNegated(c) || ctx.effectiveAtk(c) != ctx.originalAtk(c)
                || !c.data.monster().isLink() && ctx.effectiveDef(c) != ctx.originalDef(c);
    }
}
