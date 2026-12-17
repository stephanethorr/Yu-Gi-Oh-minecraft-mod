package com.ygocraft.cards.fet;

import com.ygocraft.engine.card.MonsterFrame;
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
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.fet.FetScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** FET, lot D : Équipements qui réaniment, contrôle, Gearfried, Ben Kei. */
final class FetScriptsD {
    private FetScriptsD() {}

    /**
     * « Activate this card by paying 800 LP, then target 1 &lt;frame&gt; Monster in your GY; Special Summon it and equip it with
     * this card. When this card is destroyed, banish the equipped monster. » (modèle : Premature Burial)
     */
    static SimpleScript reviveAndEquip(long id, MonsterFrame frame) {
        return new SimpleScript(id, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons().cost(EffectParts.Cost.payLp(800))
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> c.data.monster().frame() == frame && ctx.canBeSpecialSummoned(c))))
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            BattlePosition pos = ctx.choosePosition(t);
                            if (!ctx.specialSummon(t, ctx.controller(), pos)) return;
                            ctx.equip(ctx.source(), t, 0, 0);
                            ctx.setCardCounter(ctx.source(), "linked", t.uid + 1);
                        }).build(),
                EffectDefinition.builder("destroyed", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid)
                        .resolve(ctx -> {
                            int linked = ctx.previousCardCounter(ctx.source(), "linked");
                            CardInstance m = linked > 0 ? ctx.state().card(linked - 1) : null;
                            if (m != null && m.zone() == ZoneType.MONSTER_ZONE && m.isFaceUp()) ctx.banish(m);
                        }).build()));
    }

    static void register(CardScriptRegistry r) {
        // Fulfillment of the Contract — Activate this card by paying 800 LP, then target 1 Ritual Monster in your GY; Special
        // Summon it and equip it with this card. When this card is destroyed, banish the equipped monster.
        add(r, reviveAndEquip(48206762L, MonsterFrame.RITUAL));

        // Re-Fusion — Activate this card by paying 800 LP, then target 1 Fusion Monster in your GY; Special Summon it and
        // equip it with this card. When this card is destroyed, banish the equipped monster.
        add(r, reviveAndEquip(74694807L, MonsterFrame.FUSION));

        // Brain Jacker — FLIP: Equip this card to a monster on your opponent's side of the field and treat it as an Equip Card.
        // Take control of the equipped monster. Your opponent gains 500 Life Points during each of their Standby Phases.
        add(r, new SimpleScript(40267580L, List.of(
                EffectDefinition.builder("flip", EffectType.FLIP)
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent()).and(Filters.controlCanChange())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp() || !FetScriptsB.faceUp(ctx.source())) return;
                            if (ctx.takeControlWhileOnField(t)) ctx.equipMonster(ctx.source(), t);
                        }).build(),
                EffectDefinition.builder("lp", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.opponent() && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE
                                && ctx.source().isFaceUp() && ctx.equippedMonster(ctx.source()) != null)
                        .recoversLp((ctx, p) -> p == ctx.opponent())
                        .resolve(ctx -> ctx.gainLifePoints(ctx.opponent(), 500)).build())));

        // Release Restraint — Tribute 1 "Gearfried the Iron Knight"; Special Summon 1 "Gearfried the Swordmaster" from your
        // hand or Deck.
        add(r, SimpleScript.of(75417459L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .cost(EffectParts.Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(c -> Filters.hasName(c, "Gearfried the Iron Knight")).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .condition(ctx -> !swordmasters(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = swordmasters(ctx);
                    if (options.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    boolean fromDeck = m.zone() == ZoneType.DECK;
                    ctx.specialSummonProperly(m, ctx.controller(), ctx.choosePosition(m));
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Gearfried the Swordmaster — Cannot be Normal Summoned/Set. Must be Special Summoned with "Release Restraint". Each
        // time an Equip Card(s) is equipped to this card: Target 1 monster your opponent controls; destroy that target.
        add(r, new SimpleScript(57046845L, List.of(
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS).cannotNormalSummon().build(),
                EffectDefinition.builder("only", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false).build(),
                EffectDefinition.builder("slash", TRIGGER).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> FetScriptsB.faceUp(ctx.source()) && (e instanceof DuelEvent.Equipped q && q.monsterUid() == ctx.source().uid
                                || e instanceof DuelEvent.EquipMoved m && m.toUid() == ctx.source().uid))
                        .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build())));

        // Armed Samurai - Ben Kei — For each Equip Card equipped to this card, it gains 1 additional attack during each Battle Phase.
        add(r, SimpleScript.of(84430950L, EffectDefinition.builder("attacks", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.EXTRA_ATTACK_PER_EQUIP, Filters.self()).build()));
    }

    private static List<CardInstance> swordmasters(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        List<CardInstance> out = new ArrayList<>();
        for (CardInstance c : me.hand()) if (c.data.name().equals("Gearfried the Swordmaster") && ctx.canBeSpecialSummonedProperly(c)) out.add(c);
        for (CardInstance c : me.deck()) if (c.data.name().equals("Gearfried the Swordmaster") && ctx.canBeSpecialSummonedProperly(c)) out.add(c);
        return out;
    }
}
