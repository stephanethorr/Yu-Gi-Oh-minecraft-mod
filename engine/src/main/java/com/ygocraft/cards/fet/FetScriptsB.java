package com.ygocraft.cards.fet;

import com.ygocraft.cards.ioc.IocScriptsB;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.cards.fet.FetScripts.add;
import static com.ygocraft.cards.sod.SodScriptsC.attributeOnField;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** FET, lot B : monstres à effet simples (déclencheurs, ignitions, restrictions, Element). */
final class FetScriptsB {
    private FetScriptsB() {}

    static boolean faceUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean summoned(EffectContext ctx, DuelEvent e, SummonType type) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == type;
    }

    private static boolean destroyedToGraveyard(EffectContext ctx, DuelEvent e, boolean byBattle) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() == byBattle && d.uid() == ctx.source().uid
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static final Targeting OPPONENT_MONSTER = Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent()));

    // ---- Element : effets selon les Attributs sur le Terrain (modèles : Element Saurus, Element Magician) ----
    static EffectDefinition elementFire500() {
        return EffectDefinition.builder("fire", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                ctx -> attributeOnField(ctx, Attribute.FIRE, null) ? 500 : 0, ctx -> 0).build();
    }

    static EffectDefinition elementWaterControlLocked() {
        return EffectDefinition.builder("water", EffectType.CONTINUOUS).restriction(RestrictionKind.CONTROL_LOCKED,
                (ctx, c) -> c == ctx.source() && attributeOnField(ctx, Attribute.WATER, null)).build();
    }

    static EffectDefinition elementEarthNegatesVictims() {
        return EffectDefinition.builder("earth", EffectType.CONTINUOUS).restriction(RestrictionKind.NEGATE_BATTLE_VICTIMS,
                (ctx, c) -> c == ctx.source() && attributeOnField(ctx, Attribute.EARTH, null)).build();
    }

    static EffectDefinition elementWindAttacksAgain() {
        return EffectDefinition.builder("wind", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && faceUp(ctx.source())
                        && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent())
                        && attributeOnField(ctx, Attribute.WIND, null))
                .resolve(ctx -> { if (faceUp(ctx.source())) ctx.allowAttackAgain(ctx.source()); }).build();
    }

    static void register(CardScriptRegistry r) {
        // Granmarg the Rock Monarch — If this card is Tribute Summoned: Target 1 Set card on the field; destroy that target.
        add(r, SimpleScript.of(60229110L, EffectDefinition.builder("granmarg", TRIGGER).destroysTargets()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER).threatensTraps((ctx, p) -> true)
                .when((ctx, e) -> summoned(ctx, e, SummonType.TRIBUTE))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && !c.isFaceUp()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Golem Sentry — Once per turn: You can change this card to face-down Defense Position. When this card is Flip
        // Summoned: Target 1 monster your opponent controls; return that target to the hand. (Modèle : Stealth Bird.)
        add(r, new SimpleScript(52323207L, List.of(
                EffectDefinition.builder("hide", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> faceUp(ctx.source()) && ctx.faceDownAllowed())
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_DOWN_DEFENSE); }).build(),
                EffectDefinition.builder("bounce", TRIGGER).when((ctx, e) -> summoned(ctx, e, SummonType.FLIP)).target(OPPONENT_MONSTER)
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build())));

        // Abare Ushioni — Once per turn, you can toss a coin and call it. If you call it right, inflict 1000 damage to your
        // opponent. If you call it wrong, you take 1000 damage.
        add(r, SimpleScript.of(89718302L, EffectDefinition.builder("coin", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> faceUp(ctx.source())).inflictsDamage(EffectParts.DamageThreat.BOTH)
                .resolve(ctx -> ctx.inflictDamage(ctx.callCoin() ? ctx.opponent() : ctx.controller(), 1000)).build()));

        // Shadowslayer — If all monsters your opponent controls are in Defense Position, this card can attack your opponent directly.
        add(r, SimpleScript.of(20939559L, EffectDefinition.builder("direct", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.CAN_ATTACK_DIRECTLY, (ctx, c) -> {
                    List<CardInstance> foes = ctx.state().player(ctx.opponent()).monsters();
                    return c == ctx.source() && !foes.isEmpty() && foes.stream().allMatch(m -> m.position().isDefense());
                }).build()));

        // Big-Tusked Mammoth — Monsters your opponent controls cannot attack the turn they are Summoned.
        add(r, SimpleScript.of(59380081L, EffectDefinition.builder("lock", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.CANNOT_ATTACK, (ctx, c) -> c.controller() == ctx.opponent() && ctx.summonedThisTurn(c)).build()));

        // Catnipped Kitty — This card cannot be attacked if there is another Beast-Type monster on your side of the field. Once
        // per turn, you can make the DEF of 1 monster on your opponent's side of the field 0 until the end of this turn.
        // (shortcut: « DEF devient 0 » = moins sa DEF actuelle, jusqu'à la fin du tour ; à revoir si un gain de DEF suit)
        add(r, new SimpleScript(96501677L, List.of(
                EffectDefinition.builder("hide", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACKED,
                        (ctx, c) -> c == ctx.source() && ctx.state().player(ctx.controller()).monsters().stream()
                                .anyMatch(m -> m != ctx.source() && m.isFaceUp() && ctx.race(m) == MonsterRace.BEAST)).build(),
                EffectDefinition.builder("def0", EffectType.IGNITION).oncePerTurn().condition(ctx -> faceUp(ctx.source()))
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp())
                                ctx.modifyStatsUntil(t, 0, -ctx.effectiveDef(t), EffectContext.Until.END_OF_TURN);
                        }).build())));

        // Chiron the Mage — Once per turn: You can discard 1 Spell Card, then target 1 Spell/Trap Card your opponent controls;
        // destroy that target.
        add(r, SimpleScript.of(16956455L, EffectDefinition.builder("chiron", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> faceUp(ctx.source()))
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                        .filter(c -> c.data.isSpell()).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .target(Targeting.exactly(1, Filters.spellTrapOnField().and(Filters.controlledByOpponent())))
                .destroysTargets().threatensTraps((ctx, p) -> p == ctx.opponent())
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Mecha-Dog Marron — When this card is destroyed by battle and sent to the Graveyard, inflict 1000 damage to both
        // players. When this card on the field is destroyed and sent to the Graveyard except by battle, inflict 1000 damage
        // to your opponent.
        add(r, new SimpleScript(94667532L, List.of(
                EffectDefinition.builder("battle", TRIGGER).inflictsDamage(EffectParts.DamageThreat.BOTH)
                        .when((ctx, e) -> destroyedToGraveyard(ctx, e, true))
                        .resolve(ctx -> { ctx.inflictDamage(ctx.controller(), 1000); ctx.inflictDamage(ctx.opponent(), 1000); }).build(),
                EffectDefinition.builder("effect", TRIGGER).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> destroyedToGraveyard(ctx, e, false) && ctx.destroyedOnFieldThisTurn(ctx.source()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)).build())));

        // Hyena — When this card is destroyed by battle and sent to the Graveyard: You can Special Summon any number of
        // "Hyenas" from your Deck.
        add(r, SimpleScript.of(22873798L, EffectDefinition.builder("hyena", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> destroyedToGraveyard(ctx, e, true))
                .condition(ctx -> !hyenas(ctx).isEmpty() && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    var ps = ctx.state().player(ctx.controller());
                    int room = (int) java.util.stream.IntStream.range(0, 5).filter(ps::monsterZoneUsable).count();
                    List<CardInstance> options = hyenas(ctx);
                    if (options.isEmpty() || room <= 0) return;
                    List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", options, 1, Math.min(room, options.size()));
                    List<BattlePosition> pos = chosen.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < chosen.size(); i++) ctx.specialSummon(chosen.get(i), ctx.controller(), pos.get(i));
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Blade Rabbit — When this card is changed from Attack Position to face-up Defense Position, destroy 1 monster on your
        // opponent's side of the field.
        add(r, SimpleScript.of(58268433L, EffectDefinition.builder("rabbit", TRIGGER).destroysTargets()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid
                        && p.from() == BattlePosition.FACE_UP_ATTACK && p.position() == BattlePosition.FACE_UP_DEFENSE)
                .target(OPPONENT_MONSTER)
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Kangaroo Champ — A monster that battles with this card is changed to Defense Position after damage calculation.
        add(r, IocScriptsB.afterBattle(95789089L, "kangaroo", (ctx, foe) -> foe.isFaceUp() && foe.position().isAttack(),
                (ctx, foe) -> ctx.changePosition(foe, BattlePosition.FACE_UP_DEFENSE)));

        // Element Valkyrie — (This card is not treated as a "Valkyrie" card.) ● FIRE: This card gains 500 ATK. ● WATER: Control
        // of this card cannot switch.
        add(r, new SimpleScript(97623219L, List.of(elementFire500(), elementWaterControlLocked())));

        // Element Doom — ● EARTH: Negate the effect of an Effect Monster that this card destroyed by battle. ● WIND: If this
        // card destroyed your opponent's monster by battle, it can attack once again in a row.
        add(r, new SimpleScript(23118924L, List.of(elementEarthNegatesVictims(), elementWindAttacksAgain())));
    }

    private static List<CardInstance> hyenas(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> Filters.hasName(c, "Hyena") && ctx.canBeSpecialSummoned(c)).toList();
    }
}
