package com.ygocraft.cards.tlm;

import com.ygocraft.cards.mrl.MrlScripts;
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
import com.ygocraft.engine.state.CardInstance;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.tlm.TlmScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** TLM, lot B : Ancient Gear (pas de Magie/Piège adverse pendant son attaque), Charmers (contrôle tant que face recto), vol jusqu'à la End Phase. */
final class TlmScriptsB {
    private TlmScriptsB() {}

    /** « If this card attacks, your opponent cannot activate any Spell/Trap Cards until the end of the Damage Step. » */
    // shortcut: CANNOT_BE_ACTIVATED bloque aussi les effets des Magies/Pièges déjà face recto (le texte ne vise que les activations de cartes).
    static EffectDefinition gearLock() {
        return EffectDefinition.builder("gear_lock", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.CANNOT_BE_ACTIVATED, (ctx, c) -> c.controller() == ctx.opponent()
                        && (c.data.isSpell() || c.data.isTrap()) && ctx.attacker() != null && ctx.attacker().uid == ctx.source().uid).build();
    }

    private static EffectDefinition noSpecialSummon() {
        return EffectDefinition.builder("no_special", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()).build();
    }

    private static boolean faceUpOf(EffectContext ctx, CardInstance c, Attribute a) { return c.isFaceUp() && ctx.hasAttribute(c, a); }

    /** « FLIP: While this card is face-up on the field, take control of 1 [a] monster your opponent controls. » (sans cible) */
    private static EffectDefinition charmer(Attribute a) {
        return EffectDefinition.builder("flip", EffectType.FLIP).resolve(ctx -> {
            if (!ctx.controlCanChange()) return;
            List<CardInstance> pool = ctx.state().player(ctx.opponent()).monsters().stream().filter(c -> faceUpOf(ctx, c, a)).toList();
            if (!pool.isEmpty()) ctx.takeControlWhileFaceUp(ctx.select("ygocraft.select.target", pool, 1, 1).getFirst());
        }).build();
    }

    /** « FLIP: Target 1 face-up [a] monster your opponent controls; take control of that target while this card is face-up on the field. » */
    private static EffectDefinition targetingCharmer(Attribute a) {
        return EffectDefinition.builder("flip", EffectType.FLIP)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent()).and(Filters.controlCanChange())
                        .and((ctx, c) -> ctx.hasAttribute(c, a))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && faceUpOf(ctx, t, a)) ctx.takeControlWhileFaceUp(t);
                }).build();
    }

    static void register(CardScriptRegistry r) {
        // Ancient Gear Golem — Cannot be Special Summoned. If this card attacks, your opponent cannot activate any Spell/Trap
        // Cards until the end of the Damage Step. If this card attacks a Defense Position monster, inflict piercing battle damage.
        add(r, new SimpleScript(83104731L, List.of(noSpecialSummon(), gearLock(),
                EffectDefinition.builder("pierce", EffectType.CONTINUOUS).restriction(RestrictionKind.PIERCING, Filters.self()).build())));
        // Ancient Gear Beast — Cannot be Special Summoned. If this card attacks, … Negate the effects of an opponent's monster
        // destroyed by battle with this card (including in the Graveyard).
        add(r, new SimpleScript(10509340L, List.of(noSpecialSummon(), gearLock(),
                EffectDefinition.builder("negate", EffectType.CONTINUOUS).restriction(RestrictionKind.NEGATE_BATTLE_VICTIMS, Filters.self()).build())));
        // Ancient Gear Soldier — If this card attacks, your opponent cannot activate any Spell/Trap Cards until the end of the Damage Step.
        add(r, SimpleScript.of(56094445L, gearLock()));

        add(r, SimpleScript.of(37970940L, charmer(Attribute.EARTH)));          // Aussa the Earth Charmer
        add(r, SimpleScript.of(37744402L, charmer(Attribute.WIND)));           // Wynn the Wind Charmer
        add(r, SimpleScript.of(74364659L, targetingCharmer(Attribute.WATER))); // Eria the Water Charmer
        add(r, SimpleScript.of(759393L, targetingCharmer(Attribute.FIRE)));    // Hiita the Fire Charmer

        // Brain Control — Pay 800 LP, then target 1 face-up monster your opponent controls that can be Normal Summoned/Set; take
        // control of that target until the End Phase.
        add(r, SimpleScript.of(87910978L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.payLp(800))
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent()).and(Filters.controlCanChange())
                        .and((ctx, c) -> ctx.canBeNormalSummonedOrSet(c))))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.takeControl(ctx.target(0), EffectContext.Until.END_OF_TURN); }).build()));

        // Reshef the Dark Being — This card can only be Ritual Summoned with the Ritual Spell Card, "Final Ritual of the Ancients"
        // (règle du moteur). Once per turn, by discarding 1 Spell Card from your hand, take control of 1 monster on your
        // opponent's side of the field until the end of this turn.
        add(r, SimpleScript.of(62420419L, EffectDefinition.builder("steal", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> ctx.controlCanChange() && !ctx.state().player(ctx.opponent()).monsters().isEmpty()
                        && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost",
                        ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isSpell()).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .resolve(ctx -> {
                    List<CardInstance> foes = new ArrayList<>(ctx.state().player(ctx.opponent()).monsters());
                    if (!foes.isEmpty() && ctx.controlCanChange())
                        ctx.takeControl(ctx.select("ygocraft.select.target", foes, 1, 1).getFirst(), EffectContext.Until.END_OF_TURN);
                }).build()));
        // Final Ritual of the Ancients — Ritual Summon "Reshef the Dark Being" (Niveaux ≥ 8).
        add(r, MrlScripts.ritualSpell(60369732L, 62420419L));
    }
}
