package com.ygocraft.cards.hsrd;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

/** High-Speed Riders, lot E : Red Wyvern. */
final class HsrdScriptsE {
    private HsrdScriptsE() {}

    static void register(CardScriptRegistry r) {
        r.register(SimpleScript.of(76547525L, EffectDefinition.builder("wyvern_strike", EffectType.QUICK)
                .destroysTargets().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> up(ctx.source()) && ctx.synchroMaterialCount(ctx.source()) > 0
                        && !ctx.usedWhileFaceUp("wyvern_strike")
                        && faceUp(ctx).stream().anyMatch(c -> ctx.effectiveAtk(c) > ctx.effectiveAtk(ctx.source())))
                .cost(Cost.of(ctx -> true, ctx -> ctx.markUsedWhileFaceUp("wyvern_strike")))
                .resolve(ctx -> {
                    List<CardInstance> all = faceUp(ctx);
                    int max = all.stream().mapToInt(ctx::effectiveAtk).max().orElse(-1);
                    List<CardInstance> top = all.stream().filter(c -> ctx.effectiveAtk(c) == max).toList();
                    if (top.isEmpty()) return;
                    ctx.destroy(top.size() == 1 ? top.getFirst() : ctx.select("ygocraft.select.destroy", top, 1, 1).getFirst());
                }).build()));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static List<CardInstance> faceUp(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList();
    }
}
