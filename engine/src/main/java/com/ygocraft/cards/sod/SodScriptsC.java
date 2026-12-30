package com.ygocraft.cards.sod;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.sod.SodScripts.add;
import static com.ygocraft.cards.sod.SodScriptsA.faceUp;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** SOD, lot C : stats continues ou conditionnelles, Équipements « Equip only to », Ninjitsu Art of Decoy. */
public final class SodScriptsC {
    private SodScriptsC() {}

    /** Un monstre face recto de cet Attribut est sur le Terrain ({@code except} exclu). */
    public static boolean attributeOnField(EffectContext ctx, Attribute a, CardInstance except) {
        return ctx.state().monstersOnField().stream().anyMatch(m -> m != except && m.isFaceUp() && ctx.hasAttribute(m, a));
    }

    /** Monstre adverse du combat en cours de {@code c}, sinon null. */
    private static CardInstance battleFoe(EffectContext ctx, CardInstance c) {
        return ctx.attacker() == c ? ctx.attackTarget() : ctx.attackTarget() == c ? ctx.attacker() : null;
    }

    /** Équipement « Equip only to a Level 6 or lower {@code frame} Monster » : +1500 ATK/DEF, détruit par la règle sinon. */
    private static SimpleScript weapon(long id, MonsterFrame frame) {
        EffectParts.CardFilter ok = (ctx, m) -> m.zone() == ZoneType.MONSTER_ZONE && m.isFaceUp() && m.data.isMonster()
                && m.data.monster().frame() == frame && ctx.levelAtMost(m, 6);
        return new SimpleScript(id, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).target(Targeting.exactly(1, ok)).resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.source().isFaceUp() && ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(ctx.source(), t, 1500, 1500);
                }).build(),
                EffectDefinition.builder("only", EffectType.CONTINUOUS).restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> {
                    CardInstance m = ctx.equippedMonster(ctx.source());
                    return m == null || ok.test(ctx, m);
                }).build()));
    }

    static void register(CardScriptRegistry r) {
        // Enraged Muka Muka — This card gains 400 ATK and DEF for each card in your hand.
        add(r, SimpleScript.of(91862578L, EffectDefinition.builder("scaling", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), ctx -> 400 * ctx.state().player(ctx.controller()).hand().size(),
                        ctx -> 400 * ctx.state().player(ctx.controller()).hand().size()).build()));

        // Ultimate Baseball Kid — This card gains 1000 ATK for each face-up FIRE monster on the field, except this card. You can
        // send 1 other face-up FIRE monster you control to the Graveyard; inflict 500 damage to your opponent.
        add(r, new SimpleScript(67934141L, List.of(
                EffectDefinition.builder("scaling", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 1000 * (int) ctx.state().monstersOnField().stream()
                                .filter(m -> m != ctx.source() && m.isFaceUp() && ctx.hasAttribute(m, Attribute.FIRE)).count(), ctx -> 0).build(),
                EffectDefinition.builder("burn", EffectType.IGNITION).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .condition(ctx -> faceUp(ctx.source()))
                        .cost(EffectParts.Cost.sending(EffectParts.Cost.choose("ygocraft.select.send_to_graveyard",
                                ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                        .filter(m -> m != ctx.source() && m.isFaceUp() && ctx.hasAttribute(m, Attribute.FIRE)).toList(), 1,
                                (ctx, chosen) -> ctx.sendToGraveyard(chosen.getFirst()))))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build())));

        // Penumbral Soldier Lady — If this card battles a LIGHT monster, this card gains 1000 ATK during the Damage Step only.
        add(r, SimpleScript.of(64751286L, EffectDefinition.builder("scaling", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), ctx -> {
                    CardInstance foe = battleFoe(ctx, ctx.source());
                    return foe != null && foe.isFaceUp() && ctx.hasAttribute(foe, Attribute.LIGHT)
                            && ctx.state().battleStep() == BattleStep.DAMAGE ? 1000 : 0;
                }, ctx -> 0).build()));

        // Element Dragon — This monster gets the following effect(s) while there is a monster(s) with the following
        // Attribute(s) on the field: ● FIRE: This card gains 500 ATK. ● WIND: If this card destroyed your opponent's monster
        // by battle, it can attack once again in a row.
        add(r, new SimpleScript(30314994L, List.of(
                EffectDefinition.builder("fire", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> attributeOnField(ctx, Attribute.FIRE, null) ? 500 : 0, ctx -> 0).build(),
                EffectDefinition.builder("wind", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && faceUp(ctx.source())
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent())
                                && attributeOnField(ctx, Attribute.WIND, null))
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.allowAttackAgain(ctx.source()); }).build())));

        // Element Soldier — This monster gets the following effect(s) while there is a monster(s) with the following
        // Attribute(s) on the field: ● WATER: Control of this card cannot switch. ● EARTH: Negate the effect of an Effect
        // Monster that this card destroyed by battle.
        add(r, new SimpleScript(66712593L, List.of(
                EffectDefinition.builder("water", EffectType.CONTINUOUS).restriction(RestrictionKind.CONTROL_LOCKED,
                        (ctx, c) -> c == ctx.source() && attributeOnField(ctx, Attribute.WATER, null)).build(),
                EffectDefinition.builder("earth", EffectType.CONTINUOUS).restriction(RestrictionKind.NEGATE_BATTLE_VICTIMS,
                        (ctx, c) -> c == ctx.source() && attributeOnField(ctx, Attribute.EARTH, null)).build())));

        // Fusion Weapon — Equip only to a Level 6 or lower Fusion Monster. The equipped monster gains 1500 ATK and DEF.
        add(r, weapon(27967615L, MonsterFrame.FUSION));

        // Ritual Weapon — Equip only to a Level 6 or lower Ritual Monster. It gains 1500 ATK and DEF.
        add(r, weapon(54351224L, MonsterFrame.RITUAL));

        // Ninjitsu Art of Decoy — Target 1 face-up "Ninja" monster you control; it cannot be destroyed by battle.
        add(r, new SimpleScript(89628781L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()
                                && c.isFaceUp() && c.data.name().contains("Ninja")))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.setCardCounter(ctx.target(0), "decoy", ctx.source().uid + 1);
                        }).build(),
                EffectDefinition.builder("decoy", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && ctx.cardCounter(c, "decoy") == ctx.source().uid + 1).build())));
    }
}
