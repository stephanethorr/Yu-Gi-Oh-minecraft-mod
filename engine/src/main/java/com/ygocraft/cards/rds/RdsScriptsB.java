package com.ygocraft.cards.rds;

import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.function.Predicate;

import static com.ygocraft.cards.rds.RdsScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** RDS, lot B : « Discard 1 card » en coût (destructions, retour au Deck, récupération) et annulations (Divine Wrath, A-Team). */
public final class RdsScriptsB {
    private RdsScriptsB() {}

    /** Coût « Discard 1 card » (modèle : Magic Jammer). */
    public static final EffectParts.Cost DISCARD_1 = EffectParts.Cost.choose("ygocraft.select.discard_cost",
            ctx -> ctx.state().player(ctx.controller()).hand(), 1, (ctx, chosen) -> chosen.forEach(ctx::discard));

    static boolean faceUpContinuousTrap(CardInstance c) {
        return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && c.data.isTrap() && c.data.trapType() == TrapType.CONTINUOUS;
    }

    static boolean faceUpContinuousSpell(CardInstance c) {
        return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && c.data.isSpell() && c.data.spellType() == SpellType.CONTINUOUS;
    }

    private static List<CardInstance> onField(EffectContext ctx, Predicate<CardInstance> f) {
        return ctx.state().allCards().stream().filter(f).toList();
    }

    static void register(CardScriptRegistry r) {
        // Malice Dispersion — Discard 1 card from your hand. Destroy all face-up Continuous Trap Cards.
        add(r, SimpleScript.of(13626450L, EffectDefinition.builder("activate", CARD_ACTIVATION).cost(DISCARD_1)
                .destroysSpellTraps(ctx -> !onField(ctx, RdsScriptsB::faceUpContinuousTrap).isEmpty())
                .threatensTraps((ctx, p) -> onField(ctx, c -> faceUpContinuousTrap(c) && c.controller() == p).size() > 0)
                .resolve(ctx -> onField(ctx, RdsScriptsB::faceUpContinuousTrap).forEach(ctx::destroy)).build()));

        // Spell Purification — Discard 1 card from your hand. Destroy all face-up Continuous Spell Cards.
        add(r, SimpleScript.of(1669772L, EffectDefinition.builder("activate", CARD_ACTIVATION).cost(DISCARD_1)
                .resolve(ctx -> onField(ctx, RdsScriptsB::faceUpContinuousSpell).forEach(ctx::destroy)).build()));

        // Monster Reincarnation — Discard 1 card, then target 1 monster in your GY; add it to your hand.
        add(r, SimpleScript.of(74848038L, EffectDefinition.builder("activate", CARD_ACTIVATION).cost(DISCARD_1)
                .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.controlledByYou())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));

        // Back to Square One — Discard 1 card, then target 1 monster on the field; place that target on the top of the Deck.
        add(r, SimpleScript.of(47453433L, EffectDefinition.builder("activate", CARD_ACTIVATION).cost(DISCARD_1)
                .target(Targeting.exactly(1, Filters.monsterOnField()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToDeckTop(ctx.target(0)); }).build()));

        // Divine Wrath — When a monster effect is activated: Discard 1 card; negate the activation, and if you do, destroy that monster.
        add(r, SimpleScript.of(49010598L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().source().data.isMonster()
                        && ctx.respondingTo().effect().type() != CARD_ACTIVATION)
                .cost(DISCARD_1).threatensMonsters(EffectParts.MonsterThreat.NEGATED_MONSTER)
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build()));

        // A-Team: Trap Disposal Unit — This effect can be used during either player's turn. When your opponent activates a
        // Trap Card, Tribute this face-up card to negate the activation of the Trap Card and destroy it.
        add(r, SimpleScript.of(13026402L, EffectDefinition.builder("negate", EffectType.QUICK).allowedInDamageStep()
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().effect().type() == CARD_ACTIVATION
                        && ctx.respondingTo().source().data.isTrap() && ctx.respondingTo().controller() == ctx.opponent())
                .cost(EffectParts.Cost.tributing(EffectParts.Cost.of(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp(),
                        ctx -> ctx.tribute(ctx.source()))))
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build()));
    }
}
