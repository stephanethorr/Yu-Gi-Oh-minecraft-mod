package com.ygocraft.cards.wira;

import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

/** Wing Raiders, lot B. */
final class WiraScriptsB {
    private WiraScriptsB() {}

    static void register(CardScriptRegistry r) {
        // Booby Trap E
        r.register(SimpleScript.of(24425055L, EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0 || ctx.source().zone().isOnField())
                .cost(Cost.choose("ygocraft.select.discard_cost", WiraScriptsB::discardable, 1,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .resolve(ctx -> {
                    List<CardInstance> found = traps(ctx);
                    if (found.isEmpty()) return;
                    CardInstance t = ctx.select("ygocraft.select.set_card", found, 1, 1).getFirst();
                    if (!ctx.setFromHand(t)) return;
                    int incarnation = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.ACTIVATES_THE_TURN_SET, (x, c) -> c.uid == t.uid && c.incarnation() == incarnation);
                }).build()));
    }

    private static boolean continuousTrap(CardInstance c) { return c.data.isTrap() && c.data.trapType() == TrapType.CONTINUOUS; }

    private static List<CardInstance> traps(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        List<CardInstance> all = new ArrayList<>(me.hand());
        all.addAll(me.graveyard());
        all.removeIf(c -> !continuousTrap(c));
        return all;
    }

    /** La carte défaussée doit laisser un Piège Continu à Poser (elle-même, au Cimetière, ou une autre). */
    private static List<CardInstance> discardable(EffectContext ctx) {
        List<CardInstance> traps = traps(ctx);
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c != ctx.source() && (continuousTrap(c) && ctx.canReachGraveyard(c) || traps.stream().anyMatch(t -> t != c)))
                .toList();
    }
}
