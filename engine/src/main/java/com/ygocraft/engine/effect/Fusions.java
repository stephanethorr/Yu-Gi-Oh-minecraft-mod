package com.ygocraft.engine.effect;

import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Choix d'une Invocation Fusion par un effet, à partir d'un vivier de matériels (« Fusion Summon 1 "X" Fusion Monster…,
 * using / by banishing … »). L'appelant fait l'Invocation : {@code ctx.fusionSummonFromField(f, mats)} etc.
 */
public final class Fusions {
    private Fusions() {}

    /** Fusions de l'Extra Deck qui acceptent {@code wanted} et pour lesquelles {@code pool} contient des matériels. */
    public static List<CardInstance> options(EffectContext ctx, Predicate<CardInstance> wanted, List<CardInstance> pool) {
        if (ctx.isRuleActive(EffectParts.RestrictionKind.NO_FUSION_SUMMONS)) return List.of();
        return ctx.state().player(ctx.controller()).extraDeck().stream().filter(f -> f.data.monster().frame() == MonsterFrame.FUSION
                && wanted.test(f) && ctx.canBeFusionSummoned(f) && !ctx.controlsUniqueCopy(f) && !sets(ctx, f, pool).isEmpty()).toList();
    }

    /** Le joueur choisit les matériels, un par un, puis les éventuels matériels en plus (« 1 or more »). */
    public static List<CardInstance> materials(EffectContext ctx, CardInstance f, List<CardInstance> pool) {
        List<List<CardInstance>> sets = sets(ctx, f, pool);
        List<CardInstance> chosen = new ArrayList<>();
        int n = sets.getFirst().size();
        while (chosen.size() < n) {
            List<CardInstance> next = sets.stream().filter(s -> s.containsAll(chosen)).flatMap(List::stream)
                    .filter(c -> !chosen.contains(c)).distinct().toList();
            chosen.add(ctx.select("ygocraft.select.fusion_materials", next, 1, 1).getFirst());
        }
        if (MaterialRules.openEnded(f.data)) {
            List<CardInstance> extra = pool.stream().filter(c -> !chosen.contains(c) && MaterialRules.extraMaterial(f.data, ctx.materialData(c))).toList();
            if (!extra.isEmpty()) chosen.addAll(ctx.select("ygocraft.select.fusion_materials", extra, 0, extra.size()));
        }
        return chosen;
    }

    private static List<List<CardInstance>> sets(EffectContext ctx, CardInstance f, List<CardInstance> pool) {
        List<CardInstance> usable = pool.stream().filter(c -> MaterialRules.fusionMaterial(f.data, ctx.materialData(c))).toList();
        List<List<CardInstance>> out = new ArrayList<>();
        combine(ctx, f, usable, new ArrayList<>(), 0, MaterialRules.fusionCount(f.data), out);
        return out;
    }

    private static void combine(EffectContext ctx, CardInstance f, List<CardInstance> pool, List<CardInstance> chosen, int from, int n,
                                List<List<CardInstance>> out) {
        if (chosen.size() == n) {
            boolean room = ctx.state().player(ctx.controller()).freeMonsterZone() >= 0
                    || chosen.stream().anyMatch(c -> c.zone() == ZoneType.MONSTER_ZONE);
            if (room && MaterialRules.fusion(f.data, chosen.stream().map(ctx::materialData).toList())) out.add(List.copyOf(chosen));
            return;
        }
        for (int i = from; i < pool.size(); i++) {
            chosen.add(pool.get(i));
            combine(ctx, f, pool, chosen, i + 1, n, out);
            chosen.removeLast();
        }
    }
}
