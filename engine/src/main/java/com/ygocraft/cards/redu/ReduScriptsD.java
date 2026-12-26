package com.ygocraft.cards.redu;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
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
import com.ygocraft.engine.card.Attribute;

import java.util.List;

/** Return of the Duelist, lot D : Lightray Madoor, Turnabout, Cold Feet. */
final class ReduScriptsD {
    private ReduScriptsD() {}

    static void register(CardScriptRegistry r) {
        // Lightray Madoor — 3 monstres LUMIÈRE bannis : Invocation Spéciale depuis la main ; 1 fois par tour pas détruit au combat.
        r.register(SimpleScript.of(82579942L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> ctx.state().player(ctx.controller()).banished().stream()
                        .filter(c -> c.isFaceUp() && c.data.isMonster() && ctx.hasAttribute(c, Attribute.LIGHT)).count() >= 3).build(),
                rule("aegis", RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE, Filters.self())));

        // Turnabout — si un monstre face recto a un Niveau différent de son Niveau d'origine : tous en Défense face verso.
        r.register(SimpleScript.of(74611888L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> ctx.state().monstersOnField().stream().anyMatch(c -> c.isFaceUp() && c.data.isMonster()
                        && c.data.monster().hasLevel() && ctx.level(c) != c.data.monster().level()))
                .resolve(ctx -> ctx.state().monstersOnField().stream().toList()
                        .forEach(c -> ctx.changePosition(c, BattlePosition.FACE_DOWN_DEFENSE))).build()));

        // Cold Feet — ce tour : vous ne pouvez ni activer ni Poser de Magie / Piège, ni utiliser leurs effets.
        r.register(SimpleScript.of(40383551L, on("activate", EffectType.CARD_ACTIVATION)
                .resolve(ctx -> {
                    int me = ctx.controller();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED,
                            (c2, c) -> c.controller() == me && (c.data.isSpell() || c.data.isTrap()));
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SET_SPELL_TRAPS, (c2, c) -> false);
                }).build()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter filter) { return on(key, EffectType.CONTINUOUS).restriction(kind, filter).build(); }
}
