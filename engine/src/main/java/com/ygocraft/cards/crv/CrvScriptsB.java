package com.ygocraft.cards.crv;

import com.ygocraft.cards.rds.RdsScriptsB;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.crv.CrvScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** CRV, lot B : coût Sacrifice/défausse + effet direct (Spiritual Arts…). */
final class CrvScriptsB {
    private CrvScriptsB() {}

    /** « Tribute 1 &lt;attribut&gt; monster » ; {@code before} voit le monstre juste avant le Sacrifice. */
    private static Cost tributeAttribute(Attribute a, java.util.function.BiConsumer<EffectContext, CardInstance> before) {
        return Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> ctx.hasAttribute(c, a)).toList(), 1, (ctx, chosen) -> {
                    before.accept(ctx, chosen.getFirst());
                    ctx.tribute(chosen.getFirst());
                });
    }

    private static boolean hasZone(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    static void register(CardScriptRegistry r) {
        // Spiritual Earth Art - Kurogane — Tribute 1 EARTH monster. Special Summon 1 Level 4 or lower EARTH monster from your
        // Graveyard, except the Tributed monster. (Cible choisie après le coût, comme EDOPro ; le Sacrifié est marqué.)
        add(r, SimpleScript.of(70156997L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .cost(tributeAttribute(Attribute.EARTH, (ctx, m) -> ctx.setCardCounter(m, "kurogane", ctx.source().uid + 1)))
                .target(Targeting.exactly(1, Filters.cardInGraveyard().and(Filters.ownedByYou()).and((ctx, c) -> c.data.isMonster()
                        && ctx.hasAttribute(c, Attribute.EARTH) && ctx.level(c) <= 4
                        && ctx.previousCardCounter(c, "kurogane") != ctx.source().uid + 1)).chosenAfterCost())
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (hasZone(ctx) && ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build()));

        // Spiritual Water Art - Aoi — Tribute 1 WATER monster; look at your opponent's hand, then send 1 card from their hand
        // to the Graveyard.
        add(r, SimpleScript.of(6540606L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !ctx.state().player(ctx.opponent()).hand().isEmpty())
                .cost(tributeAttribute(Attribute.WATER, (ctx, m) -> {}))
                .resolve(ctx -> {
                    List<CardInstance> hand = List.copyOf(ctx.state().player(ctx.opponent()).hand());
                    if (hand.isEmpty()) return;
                    CardInstance chosen = ctx.selectRevealed("ygocraft.select.send_to_graveyard", hand, 1, 1).getFirst();
                    for (CardInstance c : hand) if (c != chosen) ctx.reveal(c);
                    ctx.sendToGraveyard(chosen);
                }).build()));

        // Spiritual Fire Art - Kurenai — Tribute 1 FIRE monster; inflict damage to your opponent equal to that monster's original ATK.
        add(r, SimpleScript.of(42945701L, EffectDefinition.builder("activate", CARD_ACTIVATION).inflictsDamage(DamageThreat.OPPONENT)
                .cost(tributeAttribute(Attribute.FIRE, (ctx, m) -> ctx.setCostValue(Math.max(0, ctx.originalAtk(m)))))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), ctx.costValue())).build()));

        // Spiritual Wind Art - Miyabi — Tribute 1 WIND monster, then target 1 card your opponent controls; place that card on the
        // bottom of the Deck.
        add(r, SimpleScript.of(79333300L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(tributeAttribute(Attribute.WIND, (ctx, m) -> {}))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()).chosenAfterCost())
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToDeckBottom(ctx.target(0)); }).build()));

        // Rising Energy — Discard 1 card, then target 1 face-up monster on the field; that target gains 1500 ATK until the End Phase.
        add(r, SimpleScript.of(78211862L, EffectDefinition.builder("activate", CARD_ACTIVATION).cost(RdsScriptsB.DISCARD_1)
                .target(Targeting.exactly(1, Filters.faceUpMonster()).chosenAfterCost())
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStatsUntil(t, 1500, 0, EffectContext.Until.END_OF_TURN);
                }).build()));

        // Cybernetic Magician — You can discard 1 card to target 1 face-up monster on the field; that target's ATK becomes 2000
        // until the End Phase.
        add(r, SimpleScript.of(59023523L, EffectDefinition.builder("magician", EffectType.IGNITION).cost(RdsScriptsB.DISCARD_1)
                .target(Targeting.exactly(1, Filters.faceUpMonster()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp())
                        ctx.modifyStatsUntil(t, 2000 - ctx.effectiveAtk(t), 0, EffectContext.Until.END_OF_TURN);
                }).build()));

        // Shien's Spy — Select 1 face-up monster you control to activate this card. Give control of the selected monster to your
        // opponent until the End Phase of this turn. (Ciblage, comme EDOPro.)
        add(r, SimpleScript.of(7672244L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().player(ctx.opponent()).freeMonsterZone() >= 0 && ctx.controlCanChange())
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp() && t.controller() == ctx.controller())
                        ctx.giveControlUntilEndOfTurn(t, ctx.opponent());
                }).build()));

        // A Rival Appears! — Select 1 face-up monster your opponent controls. Special Summon 1 monster from your hand that has the
        // same Level as the selected monster. (Ciblage, comme EDOPro.)
        add(r, SimpleScript.of(5728014L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(CrvScriptsB::hasZone)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())
                        .and((ctx, c) -> ctx.level(c) > 0 && !sameLevelInHand(ctx, ctx.level(c)).isEmpty())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!hasZone(ctx) || !ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    List<CardInstance> hand = sameLevelInHand(ctx, ctx.level(t));
                    if (hand.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", hand, 1, 1).getFirst();
                    ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                }).build()));

        // Conscription — Excavate the top card of your opponent's Deck, and if it is a monster that can be Normal Summoned/Set,
        // Special Summon it to your field. Otherwise, add that card to your opponent's hand.
        add(r, SimpleScript.of(31000575L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !ctx.state().player(ctx.opponent()).deck().isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> deck = ctx.state().player(ctx.opponent()).deck();
                    if (deck.isEmpty()) return;
                    CardInstance top = deck.getFirst();
                    boolean summon = ctx.canBeNormalSummonedOrSet(top) && hasZone(ctx) && ctx.canBeSpecialSummoned(top);
                    var pos = summon ? ctx.choosePosition(top) : null;          // question posée avant toute modification
                    ctx.excavate(ctx.opponent(), 1);
                    if (summon && ctx.specialSummon(top, ctx.controller(), pos)) return;
                    if (top.zone() == ZoneType.DECK) ctx.returnToHand(top);
                }).build()));
    }

    private static List<CardInstance> sameLevelInHand(EffectContext ctx, int level) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && ctx.level(c) == level && ctx.canBeSpecialSummoned(c)).toList();
    }
}
