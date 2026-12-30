package com.ygocraft.cards.tlm;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.tlm.TlmScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** TLM, lot E : Magies Normales à coût (Double Attack, Gift of the Martyr), Level Conversion Lab, Card of Sanctity. */
final class TlmScriptsE {
    private TlmScriptsE() {}

    private static List<CardInstance> myFaceUp(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(CardInstance::isFaceUp).toList();
    }

    private static List<CardInstance> handMonsters(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isMonster()).toList();
    }

    static void register(CardScriptRegistry r) {
        // Double Attack — Discard 1 Monster Card from your hand to the Graveyard. Select 1 monster on your side of the field with
        // a lower Level than the discarded monster. The selected monster can attack twice this turn.
        add(r, SimpleScript.of(34187685L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().turnPlayer() == ctx.controller() && ctx.state().phase() == Phase.MAIN1)
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost",
                        ctx -> handMonsters(ctx).stream().filter(h -> myFaceUp(ctx).stream()
                                .anyMatch(m -> ctx.level(m) > 0 && ctx.levelAtMost(m, ctx.level(h) - 1))).toList(), 1,
                        (ctx, chosen) -> { ctx.setCostValue(ctx.level(chosen.getFirst())); ctx.discard(chosen.getFirst()); }))
                .target(new Targeting(1, 1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()
                        && c.isFaceUp() && ctx.level(c) > 0 && (ctx.costValue() == 0 || ctx.levelAtMost(c, ctx.costValue() - 1))).chosenAfterCost())
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int inc = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.SECOND_ATTACK, (c2, m) -> m == t && m.incarnation() == inc);
                }).build()));

        // Gift of the Martyr — Send 1 monster on your side of the field to the Graveyard. Select 1 monster on your side of the
        // field. The selected monster gains ATK equal to the ATK of the sent monster until the end of this turn.
        // ATK du monstre envoyé = ATK imprimée (EDOPro : GetTextAttack).
        add(r, SimpleScript.of(98792570L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.sending(EffectParts.Cost.choose("ygocraft.select.send_to_graveyard",
                        ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                                .filter(m -> m.data.monster().atk() > 0 && myFaceUp(ctx).stream().anyMatch(o -> o != m)).toList(), 1,
                        (ctx, chosen) -> { ctx.setCostValue(chosen.getFirst().data.monster().atk()); ctx.sendToGraveyard(chosen.getFirst()); })))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()
                        && c.isFaceUp()).chosenAfterCost())
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp())
                        ctx.modifyStatsUntil(t, ctx.costValue(), 0, EffectContext.Until.END_OF_TURN);
                }).build()));

        // Level Conversion Lab — Select 1 monster in your hand and show it to your opponent, then roll a six-sided die. If the
        // result is 1, send the selected monster to the Graveyard. If the result is 2-6, the Level of the selected monster
        // becomes equal to the result until the end of this turn.
        add(r, SimpleScript.of(84397023L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !handMonsters(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> hand = handMonsters(ctx);
                    if (hand.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.target", hand, 1, 1).getFirst();
                    ctx.reveal(m);
                    int die = ctx.rollDie();
                    if (die == 1) ctx.sendToGraveyard(m);
                    else ctx.setLevelThisTurn(m, die);
                }).build()));

        // Card of Sanctity — Banish all other cards you control and in your hand (min. 1 from each); draw until you have 2
        // cards in your hand.
        // shortcut: les interdictions de bannir (aucune carte de ce pool ne bannit l'envoi depuis la main/le Terrain) ne sont pas vérifiées.
        add(r, SimpleScript.of(42664989L, EffectDefinition.builder("activate", CARD_ACTIVATION).drawsCards()
                .cost(EffectParts.Cost.of(
                        ctx -> !sanctityField(ctx).isEmpty() && !sanctityHand(ctx).isEmpty(),
                        ctx -> {
                            List<CardInstance> all = new ArrayList<>(sanctityField(ctx));
                            all.addAll(sanctityHand(ctx));
                            all.forEach(ctx::banish);
                        }))
                .resolve(ctx -> {
                    int n = 2 - ctx.state().player(ctx.controller()).hand().size();
                    if (n > 0) ctx.draw(ctx.controller(), n);
                }).build()));
    }

    private static List<CardInstance> sanctityField(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c != ctx.source() && c.controller() == ctx.controller()
                && c.zone().isOnField()).toList();
    }

    private static List<CardInstance> sanctityHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c != ctx.source()).toList();
    }
}
