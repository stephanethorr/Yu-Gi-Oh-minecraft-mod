package com.ygocraft.cards.special;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.phase.Phase;

import java.util.Set;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** Produits spéciaux, août 2005 : avant-première Cybernetic Revolution. */
final class SpecialScriptsN {
    private SpecialScriptsN() {}

    static void register(CardScriptRegistry r) {
        // Embodiment of Apophis — During either player's Main Phase: Special Summon this card as a Normal Monster
        // (Reptile-Type/EARTH/Level 4/ATK 1600/DEF 1800). (This card is also still a Trap Card.)
        MonsterData apophis = new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH, MonsterRace.REPTILE, 4, 1600, 1800);
        r.register(SimpleScript.of(28649820L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> (ctx.state().phase() == Phase.MAIN1 || ctx.state().phase() == Phase.MAIN2)
                        && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .resolve(ctx -> ctx.specialSummonAsTrapMonster(apophis, ctx.choosePosition(ctx.source()))).build()));
    }
}
