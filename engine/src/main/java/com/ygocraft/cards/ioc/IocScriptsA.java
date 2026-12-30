package com.ygocraft.cards.ioc;

import com.ygocraft.engine.card.Attribute;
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
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

/**
 * IOC, lot A (24h-1) : les 7 monstres « Invocation Spéciale depuis la main en bannissant des monstres du Cimetière »
 * (Chaos Emperor Dragon, Black Luster Soldier, Chaos Sorcerer, Inferno, Fenrir, Gigantes, Silpheed).
 * Primitive ajoutée au moteur : {@code banishingEachProcedure} (« 1 LIGHT et 1 DARK » : un monstre par filtre).
 */
public final class IocScriptsA {
    private IocScriptsA() {}

    static void register(CardScriptRegistry r) {
        // Chaos Emperor Dragon - Envoy of the End — Cannot be Normal Summoned/Set. Must be Special Summoned (from your hand) by
        // banishing 1 LIGHT and 1 DARK monster from your GY. Once per turn: You can pay 1000 LP; send as many cards in both
        // players' hands and on the field as possible to the GY, then inflict 300 damage to your opponent for each card sent
        // to the opponent's GY by this effect. You cannot activate other cards or effects during the turn you activate this effect.
        add(r, SimpleScript.of(82301904L, procedure(), EffectDefinition.builder("chaos", EffectType.IGNITION).oncePerTurn()
                .inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .condition(ctx -> faceUpOnField(ctx.source()))
                .cost(EffectParts.Cost.of(ctx -> ctx.state().player(ctx.controller()).lifePoints() >= 1000, ctx -> {
                    ctx.payLifePoints(1000);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED,
                            (c2, c) -> c != c2.source() && c.controller() == c2.controller());
                }))
                .resolve(ctx -> {
                    List<CardInstance> all = new ArrayList<>();
                    for (int p = 0; p < 2; p++) {
                        all.addAll(ctx.state().player(p).hand());
                        all.addAll(ctx.state().player(p).monsters());
                        all.addAll(ctx.state().player(p).spellTraps());
                    }
                    all.forEach(ctx::sendToGraveyard);
                    long sent = all.stream().distinct().filter(c -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent()).count();
                    if (sent > 0) ctx.inflictDamage(ctx.opponent(), (int) (300 * sent));
                }).build()));

        // Black Luster Soldier - Envoy of the Beginning — (même procédure). Once per turn, you can activate 1 of these effects.
        // ● Target 1 monster on the field; banish it. This card cannot attack the turn this effect is activated.
        // ● If this attacking card destroys an opponent's monster by battle: It can make a second attack in a row.
        add(r, SimpleScript.of(72989439L, procedure(),
                EffectDefinition.builder("blsBanish", EffectType.IGNITION)
                        .condition(ctx -> faceUpOnField(ctx.source()) && !ctx.usedThisTurn("bls"))
                        .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.notSelf())))
                        .resolve(ctx -> banishAndStopAttacking(ctx)).build(),
                EffectDefinition.builder("blsAgain", EffectType.TRIGGER)
                        .when((ctx, e) -> killedByThisCard(ctx, e) && !ctx.usedThisTurn("bls")
                                && ctx.state().turnPlayer() == ctx.controller())       // « attacking card » : pendant votre tour
                        .resolve(ctx -> {
                            if (!faceUpOnField(ctx.source())) return;
                            ctx.markUsedThisTurn("bls");
                            ctx.allowAttackAgain(ctx.source());
                        }).build()));

        // Chaos Sorcerer — (même procédure). Once per turn: You can target 1 face-up monster on the field; banish that target.
        // This card cannot attack the turn you activate this effect.
        add(r, SimpleScript.of(9596126L, procedure(), EffectDefinition.builder("sorcerer", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> faceUpOnField(ctx.source()))
                .target(Targeting.exactly(1, Filters.faceUpMonster()))
                .resolve(ctx -> banishAndStopAttacking(ctx)).build()));

        // Inferno — Cannot be Normal Summoned/Set. Must first be Special Summoned (from your hand) by banishing 1 FIRE monster
        // from your GY. If this card destroys an opponent's monster by battle and sends it to the GY: Inflict 1500 damage.
        add(r, SimpleScript.of(74823665L, banishing(Attribute.FIRE), EffectDefinition.builder("inferno", EffectType.TRIGGER)
                .inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .when((ctx, e) -> killedByThisCard(ctx, e))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1500)).build()));

        // Fenrir — (banishing 2 WATER monsters). When this card destroys an opponent's monster as a result of battle, your
        // opponent skips their next Draw Phase.
        add(r, SimpleScript.of(218704L, banishing(2, Attribute.WATER), EffectDefinition.builder("fenrir", EffectType.TRIGGER)
                .when((ctx, e) -> killedByThisCard(ctx, e))
                .resolve(ctx -> ctx.skipNextPhase(ctx.opponent(), Phase.DRAW)).build()));

        // Gigantes — (banishing 1 EARTH monster). If this card is destroyed by battle and sent to the GY: Destroy all Spells
        // and Traps on the field.
        add(r, SimpleScript.of(47606319L, banishing(Attribute.EARTH), EffectDefinition.builder("gigantes", EffectType.TRIGGER).destroysSpellTraps(ctx -> true)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> {
                    for (int p = 0; p < 2; p++) ctx.state().player(p).spellTraps().forEach(ctx::destroy);
                }).build()));

        // Silpheed — (banishing 1 WIND monster). When this card is destroyed as a result of battle and sent to the GY, your
        // opponent discards 1 random card from their hand.
        add(r, SimpleScript.of(73001017L, banishing(Attribute.WIND), EffectDefinition.builder("silpheed", EffectType.TRIGGER).makesDiscard()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> ctx.discardRandom(ctx.opponent(), 1)).build()));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition procedure() {
        return EffectDefinition.builder("procedure", EffectType.CONTINUOUS)
                .banishingEachProcedure(Filters.attribute(Attribute.LIGHT), Filters.attribute(Attribute.DARK)).build();
    }

    private static EffectDefinition banishing(Attribute a) { return banishing(1, a); }

    private static EffectDefinition banishing(int count, Attribute a) {
        return EffectDefinition.builder("procedure", EffectType.CONTINUOUS).banishingProcedure(count, Filters.attribute(a)).build();
    }

    private static boolean faceUpOnField(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static void banishAndStopAttacking(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        if (!ctx.isStillValidTarget(t) || t.zone() != ZoneType.MONSTER_ZONE) return;
        ctx.markUsedThisTurn("bls");
        ctx.banish(t);
        if (ctx.source().zone() == ZoneType.MONSTER_ZONE) ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber());
    }

    /** Un monstre de l'adversaire vient d'être détruit au combat par cette carte (encore au Cimetière ou non). */
    private static boolean killedByThisCard(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && ctx.source().zone() == ZoneType.MONSTER_ZONE
                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && c.owner == ctx.opponent());
    }

    private static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        IocScripts.SCRIPTED.add(s.cardId());
    }
}
