package com.ygocraft.cards.drl2;

import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

/** Dragons of Legend 2, lot E. */
final class Drl2ScriptsE {
    private Drl2ScriptsE() {}

    static void register(CardScriptRegistry r) {
        // Reverse Reuse
        r.register(SimpleScript.of(93775296L, EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> freeZones(ctx) > 0)
                .target(Targeting.upTo(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                        && c.data.monster().abilities().contains(MonsterAbility.FLIP)
                        && ctx.canBeSpecialSummonedBy(c, ctx.opponent(), BattlePosition.FACE_UP_DEFENSE))
                        .withSetRule((ctx, set) -> set.size() <= freeZones(ctx)))
                .resolve(ctx -> {
                    List<CardInstance> back = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                    if (back.isEmpty() || back.size() > freeZones(ctx)) return;
                    List<BattlePosition> positions = back.stream().map(c -> ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                            List.of("ygocraft.option.defense", "ygocraft.option.defense_set")) == 1
                            ? BattlePosition.FACE_DOWN_DEFENSE : BattlePosition.FACE_UP_DEFENSE).toList();
                    ctx.specialSummonTogether(back, ctx.opponent(), positions);
                }).build()));

        // Double Magical Arm Bind
        r.register(SimpleScript.of(72621670L, EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> ctx.controlCanChange())
                .cost(Cost.chooseSet("ygocraft.select.tribute_cost", Drl2ScriptsE::tributable, 2,
                        ctx -> tributable(ctx).size() >= 2, (ctx, chosen) -> chosen.size() == 2,
                        (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance a = ctx.target(0), b = ctx.target(1);
                    if (!ctx.isStillValidTarget(a) || !a.isFaceUp() || !ctx.isStillValidTarget(b) || !b.isFaceUp()) return;
                    borrow(ctx, a);
                    borrow(ctx, b);
                }).build()));
    }

    /** « Until your End Phase » : la fin de ce tour, ou, activée au tour adverse, la End Phase de votre prochain tour. */
    private static void borrow(EffectContext ctx, CardInstance c) {
        int from = c.controller();
        if (ctx.state().turnPlayer() == ctx.controller()) {
            ctx.takeControl(c, EffectContext.Until.END_OF_TURN);
            return;
        }
        if (!ctx.takeControl(c, null)) return;
        giveBackAtEndPhase(ctx, c, c.incarnation(), from, ctx.controller());
    }

    /** Si ce n'est pas encore « votre » End Phase (tour sauté), on attend le tour suivant. */
    private static void giveBackAtEndPhase(EffectContext ctx, CardInstance c, int life, int from, int me) {
        ctx.atEndPhaseOfTurn(ctx.state().turnNumber() + 1, next -> {
            if (c.incarnation() != life || c.zone() != ZoneType.MONSTER_ZONE || c.controller() == from) return;
            if (next.state().turnPlayer() == me) next.giveControl(c, from);
            else giveBackAtEndPhase(next, c, life, from, me);
        });
    }

    private static List<CardInstance> tributable(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(ctx::canBeTributed).toList();
    }

    private static int freeZones(EffectContext ctx) {
        var p = ctx.state().player(ctx.opponent());
        int n = 0;
        for (int i = 0; i < 5; i++) if (p.monsterZoneUsable(i)) n++;
        return p.roomForMonster(0) ? n : 0;
    }
}
