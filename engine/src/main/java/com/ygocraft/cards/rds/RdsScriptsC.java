package com.ygocraft.cards.rds;

import com.ygocraft.cards.sod.SodScriptsA;
import com.ygocraft.cards.sod.SodScriptsA.LvTiming;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static com.ygocraft.cards.rds.RdsScripts.add;
import static com.ygocraft.cards.sod.SodScriptsA.faceUp;
import static com.ygocraft.cards.sod.SodScriptsC.attributeOnField;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** RDS, lot C : auras continues, attributs (Element, Homunculus), Ballista, Ultimate Insect LV3 (patrons SOD réutilisés). */
public final class RdsScriptsC {
    private RdsScriptsC() {}

    /** « When this card is flipped face-up » (Invocation Flip ou retournée par une attaque / un effet). */
    public static boolean flippedFaceUp(EffectContext ctx, DuelEvent e) {
        if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid) return s.type() == SummonType.FLIP;
        return e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null && !p.from().isFaceUp()
                && p.position().isFaceUp();
    }

    private static boolean faceUpWith(EffectContext ctx, CardInstance c, Attribute a) {
        return faceUp(c) && ctx.hasAttribute(c, a);
    }

    static void register(CardScriptRegistry r) {
        // Harpie Lady 1 — (This card's name is always treated as "Harpie Lady".) All WIND monsters gain 300 ATK.
        add(r, SimpleScript.of(91932350L, EffectDefinition.builder("wind", EffectType.CONTINUOUS)
                .scalingAura((ctx, c) -> faceUpWith(ctx, c, Attribute.WIND), ctx -> 300, ctx -> 0).build()));

        // Harpie Lady 2 — (This card's name is always treated as "Harpie Lady".) Negate the effects of Flip monsters this card
        // destroys by battle.
        add(r, SimpleScript.of(27927359L, EffectDefinition.builder("negate", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.NEGATE_FLIP_BATTLE_VICTIMS, Filters.self()).build()));

        // Perfect Machine King — This card gains 500 ATK for each other Machine-Type monster on the field.
        add(r, SimpleScript.of(18891691L, EffectDefinition.builder("king", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                ctx -> 500 * (int) ctx.state().monstersOnField().stream()
                        .filter(m -> m != ctx.source() && m.isFaceUp() && ctx.race(m) == MonsterRace.MACHINE).count(), ctx -> 0).build()));

        // Nightmare Penguin — All face-up WATER monsters you control gain 200 ATK. When this card is flipped face-up: Target 1
        // card your opponent controls; return that target to the hand.
        add(r, new SimpleScript(81306586L, List.of(
                EffectDefinition.builder("water", EffectType.CONTINUOUS).scalingAura((ctx, c) -> c.controller() == ctx.controller()
                        && faceUpWith(ctx, c, Attribute.WATER), ctx -> 200, ctx -> 0).build(),
                EffectDefinition.builder("bounce", EffectType.TRIGGER).when(RdsScriptsC::flippedFaceUp)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build())));

        // Element Magician — This monster gets the following effect(s) while there is a monster(s) with the following
        // Attribute(s) on the field: ● WATER: Control of this card cannot switch. ● WIND: If this card destroyed your
        // opponent's monster by battle, it can attack once again in a row. (Modèles : Element Soldier, Element Dragon.)
        add(r, new SimpleScript(65260293L, List.of(
                EffectDefinition.builder("water", EffectType.CONTINUOUS).restriction(RestrictionKind.CONTROL_LOCKED,
                        (ctx, c) -> c == ctx.source() && attributeOnField(ctx, Attribute.WATER, null)).build(),
                EffectDefinition.builder("wind", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && faceUp(ctx.source())
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent())
                                && attributeOnField(ctx, Attribute.WIND, null))
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.allowAttackAgain(ctx.source()); }).build())));

        // Element Saurus — Gains the following effect(s) while there is a monster(s) with the following Attribute(s) on the
        // field. ● FIRE: This card gains 500 ATK. ● EARTH: Negate the effects of Effect Monsters destroyed by battle with this card.
        add(r, new SimpleScript(92755808L, List.of(
                EffectDefinition.builder("fire", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> attributeOnField(ctx, Attribute.FIRE, null) ? 500 : 0, ctx -> 0).build(),
                EffectDefinition.builder("earth", EffectType.CONTINUOUS).restriction(RestrictionKind.NEGATE_BATTLE_VICTIMS,
                        (ctx, c) -> c == ctx.source() && attributeOnField(ctx, Attribute.EARTH, null)).build())));

        // Homunculus the Alchemic Being — Once per turn: You can change the Attribute of this card.
        add(r, new SimpleScript(40410110L, List.of(
                EffectDefinition.builder("attribute", EffectType.IGNITION).oncePerTurn()
                        .cost(com.ygocraft.engine.effect.EffectParts.Cost.declaring("ygocraft.select.declare_attribute",   // à l'activation
                                ctx -> otherAttributes(ctx).stream().map(a -> "ygocraft.attribute." + a.name().toLowerCase(Locale.ROOT)).toList()))
                        .resolve(ctx -> {
                            if (faceUp(ctx.source())) ctx.declareAttribute(otherAttributes(ctx).get(ctx.costValue()));
                        }).build(),
                EffectDefinition.builder("becomes", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.BECOMES_DECLARED_ATTRIBUTE, Filters.self()).build())));

        // Ballista of Rampart Smashing — If the equipped monster attacks a face-down Defense Position monster, it gains 1500 ATK
        // during damage calculation only.
        add(r, new SimpleScript(242146L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, Filters.faceUpMonster()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, 0, 0);
                        }).build(),
                EffectDefinition.builder("ballista", EffectType.CONTINUOUS)
                        .scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()), ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m != null && ctx.state().damageTiming() == DamageStepTiming.CALCULATION && ctx.attacker() == m
                                    && ctx.attackTarget() != null && ctx.attackTargetWasFaceDown() && ctx.attackTarget().zone() == ZoneType.MONSTER_ZONE && ctx.attackTarget().position().isDefense() ? 1500 : 0;
                        }, ctx -> 0).build())));

        // Ultimate Insect LV3 — If this card was Special Summoned by the effect of "Ultimate Insect LV1", while it remains on the
        // field all of your opponent's monsters lose 300 ATK. During your Standby Phase, by sending this face-up card to the
        // Graveyard, Special Summon 1 "Ultimate Insect LV5" from your hand or Deck. (You cannot activate this effect the turn
        // this card is Normal Summoned, Special Summoned, or flipped face-up.)
        add(r, new SimpleScript(34088136L, List.of(
                EffectDefinition.builder("weaken", EffectType.CONTINUOUS)
                        .scalingAura((ctx, c) -> faceUp(c) && c.controller() == ctx.opponent(),
                                ctx -> ctx.cardCounter(ctx.source(), "by_lv1") > 0 ? -300 : 0, ctx -> 0).build(),
                SodScriptsA.lvUp("lv", "Ultimate Insect LV5", LvTiming.OWN_STANDBY, false,
                        ctx -> !ctx.summonedThisTurn(ctx.source()) && ctx.source().turnPlaced() != ctx.state().turnNumber(),
                        (ctx, m) -> ctx.setCardCounter(m, "by_lv3", 1)))));
    }
    private static List<Attribute> otherAttributes(com.ygocraft.engine.effect.EffectContext ctx) {
        Attribute now = ctx.attribute(ctx.source());
        return Arrays.stream(Attribute.values()).filter(a -> a != Attribute.DIVINE && a != now).toList();
    }

}
