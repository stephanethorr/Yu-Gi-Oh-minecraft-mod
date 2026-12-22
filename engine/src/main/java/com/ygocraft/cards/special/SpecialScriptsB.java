package com.ygocraft.cards.special;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** Promos et packs de tournoi de 2002 (DDS…). */
final class SpecialScriptsB {
    private SpecialScriptsB() {}

    static void register(CardScriptRegistry r) {
        // Salamandra : équipée à un monstre FIRE, +700 ATK.
        EffectParts.CardFilter fire = Filters.faceUpMonster().and((ctx, c) -> ctx.hasAttribute(c, Attribute.FIRE));
        r.register(new SimpleScript(32268901L, List.of(MrdScripts.equipActivation(fire, 700, 0), LobScripts.equipOnlyTo(fire))));
        // Acid Trap Hole — Target 1 face-down Defense Position monster; flip it face-up, then destroy it if its DEF is
        // 2000 or less, or return it face-down if its DEF is more than 2000.
        r.register(SimpleScript.of(41356845L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && !c.isFaceUp()))
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || t.isFaceUp()) return;
                    ctx.changePosition(t, BattlePosition.FACE_UP_DEFENSE);
                    if (ctx.effectiveDef(t) <= 2000) ctx.destroy(t);
                    else ctx.changePosition(t, BattlePosition.FACE_DOWN_DEFENSE);
                }).build()));
    }
}
