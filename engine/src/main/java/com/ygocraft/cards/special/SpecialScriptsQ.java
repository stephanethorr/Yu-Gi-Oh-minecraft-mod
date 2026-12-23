package com.ygocraft.cards.special;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.state.CardInstance;

import java.util.List;

import static com.ygocraft.cards.special.SpecialScriptsJ.rule;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** Janvier 2006 : Duelist League 9, GX Duel Academy (les Hobby League, Jump et Mattel ne sont que des réimpressions). */
final class SpecialScriptsQ {
    private SpecialScriptsQ() {}

    static void register(CardScriptRegistry r) {
        // Last Day of Witch — détruisez tous les monstres Magicien face recto.
        r.register(SimpleScript.of(90330453L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                .condition(ctx -> !spellcasters(ctx).isEmpty())
                .resolve(ctx -> spellcasters(ctx).forEach(ctx::destroy)).build()));

        // Elemental HERO Necroshade — depuis le Cimetière, une fois : un « Elemental HERO » de Niveau 5+ sans Sacrifice.
        r.register(new SimpleScript(89252153L, List.of(
                rule("grave_waiver", RestrictionKind.GRAVEYARD_WAIVES_TRIBUTES, (ctx, c) -> Filters.isArchetype(c, "Elemental HERO")))));

        // Hero Ring — équipez un Guerrier de 1500 ATK ou moins ; les monstres adverses de 1900 ATK ou plus ne l'attaquent pas.
        r.register(new SimpleScript(26647858L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, Filters.faceUpMonster()
                                .and((ctx, c) -> ctx.race(c) == MonsterRace.WARRIOR && ctx.effectiveAtk(c) <= 1500)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.equip(ctx.source(), t, 0, 0);
                        }).build(),
                rule("guard", RestrictionKind.EQUIPPED_CANNOT_BE_ATTACKED_BY,
                        (ctx, c) -> c.controller() != ctx.controller() && ctx.effectiveAtk(c) >= 1900))));
    }

    private static List<CardInstance> spellcasters(EffectContext ctx) {
        return java.util.stream.IntStream.of(0, 1).boxed().flatMap(p -> ctx.state().player(p).monsters().stream())
                .filter(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.SPELLCASTER).toList();
    }
}
