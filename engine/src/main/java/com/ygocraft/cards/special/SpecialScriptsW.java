package com.ygocraft.cards.special;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import static com.ygocraft.cards.special.SpecialScriptsJ.rule;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** Automne 2006 : Collectible Tins 2006, Pharaoh Tour 2006, Shonen Jump 4-11, Sneak Peek CDIP. */
final class SpecialScriptsW {
    private SpecialScriptsW() {}

    static void register(CardScriptRegistry r) {
        // Magician's Valkyria — l'adversaire ne peut pas attaquer vos autres Magiciens face recto.
        r.register(SimpleScript.of(80304126L,
                rule("guard", RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> c != ctx.source() && c.isFaceUp()
                        && c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.SPELLCASTER)));

        // Justi-Break — attaque déclarée sur un de vos Monstres Normaux face recto : détruit tout sauf les Normaux en Attaque.
        r.register(SimpleScript.of(62271284L,
                EffectDefinition.builder("activate", CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> {
                            if (!(e instanceof DuelEvent.AttackDeclared a)) return false;
                            CardInstance attacker = ctx.state().card(a.attackerUid()), target = ctx.state().card(a.targetUid());
                            return attacker != null && attacker.controller() == ctx.opponent() && target != null
                                    && target.controller() == ctx.controller() && target.zone() == ZoneType.MONSTER_ZONE
                                    && target.isFaceUp() && target.data.isNormalMonster();
                        }))
                        .resolve(ctx -> ctx.state().monstersOnField().stream()
                                .filter(m -> !(m.isFaceUp() && m.data.isNormalMonster() && m.position().isAttack()))
                                .toList().forEach(ctx::destroy)).build()));
    }
}
