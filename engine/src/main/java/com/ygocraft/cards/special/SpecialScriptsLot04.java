package com.ygocraft.cards.special;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.cards.potd.PotdScriptsA.*;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Lot 4 : GLAS Special Edition (Phantom of Chaos, Vortex Trooper). */
final class SpecialScriptsLot04 {
    private SpecialScriptsLot04() {}

    private static boolean effectMonster(CardInstance c) {
        return c.data.isMonster() && !c.data.isNormalMonster() && !c.data.isExtraDeck();
    }

    static void register(CardScriptRegistry r) {
        add(r, SimpleScript.of(30312361L, EffectDefinition.builder("phantom", IGNITION).oncePerTurn()      // Phantom of Chaos
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && effectMonster(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0), self = ctx.source();
                            if (!ctx.isStillValidTarget(t) || !up(self)) return;
                            ctx.banish(t);
                            if (t.zone() != ZoneType.BANISHED) return;
                            ctx.setOriginalAtk(self, Math.max(0, t.data.monster().atk()), EffectContext.Until.END_OF_TURN);
                            ctx.copyUntilEndPhase(self, t);
                            int turn = ctx.state().turnNumber();
                            ctx.watchEvents(turn, (c2, e) -> { noDamage(c2, e, self); return false; });
                        }).build(),
                EffectDefinition.builder("veil", com.ygocraft.engine.effect.EffectType.CONTINUOUS)
                        .onEvent((ctx, e) -> noDamage(ctx, e, ctx.source())).build()));

        add(r, SimpleScript.of(7736719L,                                                                  // Vortex Trooper
                EffectDefinition.builder("cycle", TRIGGER).optional().drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() != SummonType.SPECIAL && s.type() != SummonType.FLIP)
                        .condition(ctx -> me(ctx).hand().size() >= 2)
                        .resolve(ctx -> {
                            if (me(ctx).hand().size() < 2) return;
                            List<CardInstance> back = ctx.select("ygocraft.select.deck_return", me(ctx).hand(), 2, 2);
                            back.forEach(c -> ctx.shuffleIntoDeckOf(c, ctx.controller()));
                            ctx.draw(ctx.controller(), 2);
                        }).build(),
                EffectDefinition.builder("last_breath", TRIGGER).drawsCards().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid)
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));
    }

    private static void noDamage(EffectContext ctx, DuelEvent e, CardInstance self) {
        if (e instanceof DuelEvent.AttackDeclared a && (a.attackerUid() == self.uid || a.targetUid() == self.uid))
            ctx.preventBattleDamage(1 - self.controller());
    }

    private static void add(CardScriptRegistry r, SimpleScript s) { r.register(s); }
}
