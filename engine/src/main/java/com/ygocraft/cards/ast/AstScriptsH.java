package com.ygocraft.cards.ast;

import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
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

import java.util.List;

import static com.ygocraft.cards.ast.AstScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * AST, lot H : cartes « envoyée de la main au Cimetière par un effet adverse » (Elephant Statue ×2, Regenerating Mummy), «envoyée du
 * Terrain au Cimetière » (Emissary of the Afterlife), les 4 monstres FLIP et Enemy Controller.
 */
public final class AstScriptsH {
    private AstScriptsH() {}

    static void register(CardScriptRegistry r) {
        // Elephant Statue of Blessing — When this card is sent from your hand to your Graveyard by an opponent's card effect: You gain 2000 LP.
        add(r, SimpleScript.of(85166216L, EffectDefinition.builder("blessing", EffectType.TRIGGER).recoversLp(DamageThreat.CONTROLLER)
                .when(AstScriptsH::sentFromHandByOpponent)
                .resolve(ctx -> ctx.gainLifePoints(ctx.source().owner, 2000)).build()));
        // Elephant Statue of Disaster — … Inflict 2000 damage to your opponent.
        add(r, SimpleScript.of(12160911L, EffectDefinition.builder("disaster", EffectType.TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                .when(AstScriptsH::sentFromHandByOpponent)
                .resolve(ctx -> ctx.inflictDamage(1 - ctx.source().owner, 2000)).build()));
        // Regenerating Mummy — … Return this card to the hand.
        add(r, SimpleScript.of(70821187L, EffectDefinition.builder("regenerate", EffectType.TRIGGER)
                .when(AstScriptsH::sentFromHandByOpponent)
                .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source()); }).build()));

        // Emissary of the Afterlife — When this card is sent from the field to the Graveyard: Each player adds 1 Level 3 or lower
        // Normal Monster from their Deck to their hand.
        add(r, SimpleScript.of(75043725L, EffectDefinition.builder("emissary", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.MONSTER_ZONE
                        && m.to() == ZoneType.GRAVEYARD)
                .resolve(ctx -> {
                    List<List<CardInstance>> picks = new java.util.ArrayList<>();
                    for (int p = 0; p < 2; p++) {                // chaque joueur choisit dans son propre Deck (questions avant toute modification)
                        List<CardInstance> pool = ctx.state().player(p).deck().stream().filter(c -> c.data.isNormalMonster() && c.data.monster().level() <= 3).toList();
                        picks.add(pool.isEmpty() ? List.of() : ctx.select(p, "ygocraft.select.add_to_hand", pool, 1, 1));
                    }
                    picks.forEach(l -> l.forEach(ctx::returnToHand));
                }).build()));

        // Sonic Jammer — FLIP: Your opponent cannot activate any Spell Cards until the end of the End Phase of the next turn.
        add(r, SimpleScript.of(84550200L, EffectDefinition.builder("flip", EffectType.FLIP)
                .resolve(ctx -> ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_BE_ACTIVATED,
                        (c2, c) -> c.controller() == c2.opponent() && c.data.isSpell(), ctx.state().turnNumber() + 1)).build()));

        // Desertapir — FLIP: Flip 1 face-up monster on the field into face-down Defense Position. You cannot select "Desertapir".
        add(r, SimpleScript.of(13409151L, EffectDefinition.builder("flip", EffectType.FLIP)
                .resolve(ctx -> {
                    List<CardInstance> pool = ctx.state().monstersOnField().stream()
                            .filter(m -> m.isFaceUp() && !m.data.name().equals("Desertapir") && ctx.faceDownAllowed()).toList();
                    if (!pool.isEmpty()) ctx.changePosition(ctx.select("ygocraft.select.flip_face_down", pool, 1, 1).getFirst(),
                            BattlePosition.FACE_DOWN_DEFENSE);
                }).build()));

        // Spirit Caller — FLIP: You can Special Summon 1 Level 3 or lower Normal Monster from your Graveyard to your side of the field.
        add(r, SimpleScript.of(48659020L, EffectDefinition.builder("flip", EffectType.FLIP).optional().specialSummons()
                .condition(ctx -> !calls(ctx).isEmpty() && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    List<CardInstance> pool = calls(ctx);
                    if (!pool.isEmpty()) ctx.specialSummon(ctx.select("ygocraft.select.special_summon", pool, 1, 1).getFirst(), ctx.controller(),
                            BattlePosition.FACE_UP_ATTACK);
                }).build()));

        // Night Assailant — FLIP: Target 1 monster your opponent controls; destroy that target. When this card is sent from the hand
        // to the Graveyard: Target 1 Flip Effect Monster in your Graveyard, except this card; return that target to the hand.
        add(r, new SimpleScript(16226786L, List.of(
                EffectDefinition.builder("flip", EffectType.FLIP).destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build(),
                EffectDefinition.builder("discarded", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.HAND
                                && m.to() == ZoneType.GRAVEYARD)
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && c.data.monster().abilities().contains(MonsterAbility.FLIP)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build())));

        // Enemy Controller — Activate 1 of these effects. ● Target 1 face-up monster your opponent controls; change that target's
        // battle position. ● Tribute 1 monster, then target 1 face-up monster your opponent controls; take control of that target
        // until the End Phase.
        add(r, new SimpleScript(98045062L, List.of(
                EffectDefinition.builder("controller#position", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.changePosition(t, t.position() == BattlePosition.FACE_UP_ATTACK
                                    ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                        }).build(),
                EffectDefinition.builder("controller#control", CARD_ACTIVATION)
                        .cost(EffectParts.Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent()).and(Filters.controlCanChange())))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.takeControl(ctx.target(0), EffectContext.Until.END_OF_TURN); }).build())));
    }

    // ------------------------------------------------------------------ aides

    /** Cette carte vient d'être envoyée de la main au Cimetière par un effet de l'adversaire de son propriétaire. */
    private static boolean sentFromHandByOpponent(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid && s.from() == ZoneType.HAND
                && s.byPlayer() != ctx.source().owner && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static List<CardInstance> calls(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream()
                .filter(c -> c.data.isNormalMonster() && c.data.monster().level() <= 3 && ctx.canBeSpecialSummoned(c)).toList();
    }
}
