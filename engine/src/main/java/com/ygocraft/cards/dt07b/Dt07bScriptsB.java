package com.ygocraft.cards.dt07b;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

/** Duel Terminal 7b, lot B. */
final class Dt07bScriptsB {
    private Dt07bScriptsB() {}

    static void register(CardScriptRegistry r) {
        // Gearspring Spirit
        r.register(SimpleScript.of(45458027L,
                on("only", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, Filters.self()).build(),
                on("procedure", EffectType.CONTINUOUS).cannotNormalSummon().handSpecialSummon(ctx -> {
                    var monsters = ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.isMonster()).toList();
                    return !monsters.isEmpty() && monsters.stream().allMatch(c -> ctx.race(c) == MonsterRace.MACHINE);
                }).build(),
                on("rust", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && ctx.effectiveAtk(c) > 0))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.setFinalAtkThisTurn(t, 0);
                        }).build()));

        // Iron Call
        r.register(SimpleScript.of(64662453L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !ctx.freeMonsterZoneCodes().isEmpty() && ctx.state().player(ctx.controller()).monsters().stream()
                        .anyMatch(c -> up(c) && ctx.race(c) == MonsterRace.MACHINE))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && ctx.race(c) == MonsterRace.MACHINE && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || ctx.freeMonsterZoneCodes().isEmpty()
                            || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                    ctx.negateEffects(t);
                    ctx.setCardCounter(t, "eot:iron_call", 1);
                    int uid = t.uid, life = t.incarnation();
                    ctx.atNextEndPhase(end -> {
                        CardInstance c = end.state().card(uid);
                        if (c != null && c.incarnation() == life && c.zone() == ZoneType.MONSTER_ZONE
                                && end.cardCounter(c, "eot:iron_call") == 1) end.destroy(c);
                    });
                }).build()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
}
