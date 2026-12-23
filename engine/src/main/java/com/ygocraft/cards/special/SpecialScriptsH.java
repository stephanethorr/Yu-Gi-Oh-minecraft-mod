package com.ygocraft.cards.special;

import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** Produits de 2004 : Hobby League, Starter Decks Kaiba et Yugi Evolution. */
final class SpecialScriptsH {
    private SpecialScriptsH() {}

    static void register(CardScriptRegistry r) {
        // Greenkappa — FLIP : détruit 2 Magies/Pièges Posés.
        r.register(SimpleScript.of(61831093L, EffectDefinition.builder("flip", EffectType.FLIP)
                .target(Targeting.exactly(2, (ctx, c) -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE) && !c.isFaceUp()))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::destroy)).build()));
        // Kaiser Sea Horse — 2 Sacrifices pour un monstre LUMIÈRE.
        r.register(SimpleScript.of(17444133L, EffectDefinition.builder("double", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.DOUBLE_TRIBUTE, (ctx, summoned) -> ctx.hasAttribute(summoned, Attribute.LIGHT)).build()));
        // Shadow Spell — le monstre adverse visé perd 700 ATK, ne peut ni attaquer ni changer de position.
        r.register(new SimpleScript(29267084L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep().condition(EffectContext::damageNotYetCalculated)
                        .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                        .resolve(ctx -> {
                            if (!ctx.isStillValidTarget(ctx.target(0))) return;
                            ctx.setCardCounter(ctx.source(), "bound", ctx.target(0).uid);
                            ctx.setCardCounter(ctx.source(), "bound_inc", ctx.target(0).incarnation() + 1);
                        }).build(),
                EffectDefinition.builder("weaken", EffectType.CONTINUOUS).scalingAura(SpecialScriptsH::bound, ctx -> -700, ctx -> 0).build(),
                EffectDefinition.builder("no_attack", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK, SpecialScriptsH::bound).build(),
                EffectDefinition.builder("no_position", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_CHANGE_POSITION, SpecialScriptsH::bound).build(),
                EffectDefinition.builder("broken", EffectType.TRIGGER)
                        .when((ctx, e) -> ctx.source().zone().isOnField() && ctx.source().isFaceUp() && e instanceof DuelEvent.CardMoved m
                                && m.from() == ZoneType.MONSTER_ZONE && m.uid() != 0 && m.uid() == ctx.cardCounter(ctx.source(), "bound"))
                        .resolve(ctx -> { if (ctx.source().zone().isOnField()) ctx.destroy(ctx.source()); }).build())));
        r.register(MrlScripts.ritualSpell(55761792L, 5405694L));     // Black Luster Ritual → Black Luster Soldier
        r.register(SimpleScript.of(5405694L));
    }

    private static boolean bound(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.uid == ctx.cardCounter(ctx.source(), "bound")
                && c.incarnation() + 1 == ctx.cardCounter(ctx.source(), "bound_inc");
    }
}
