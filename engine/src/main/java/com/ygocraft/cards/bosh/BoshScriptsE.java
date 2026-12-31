package com.ygocraft.cards.bosh;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import java.util.ArrayList;
import java.util.List;

/** Breakers of Shadow, lot E. */
final class BoshScriptsE {
    private BoshScriptsE() {}

    private static final List<MonsterFrame> FRAMES = List.of(MonsterFrame.FUSION, MonsterFrame.SYNCHRO, MonsterFrame.XYZ);

    static void register(CardScriptRegistry r) {
        // Bad Luck Blast
        r.register(SimpleScript.of(76004142L,
                EffectDefinition.builder("activate", CARD_ACTIVATION).hardOncePerTurn()
                        .inflictsDamage(DamageThreat.BOTH)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                                && c.controller() != ctx.controller() && ctx.effectiveAtk(c) > 0))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            int me = ctx.controller();
                            int before = ctx.state().player(me).lifePoints();
                            ctx.inflictDamage(me, ctx.effectiveAtk(t) / 2);
                            int taken = before - ctx.state().player(me).lifePoints();
                            if (taken > 0 && ctx.state().player(me).lifePoints() > 0) {
                                ctx.then();
                                ctx.inflictDamage(ctx.opponent(), taken);
                            }
                        }).build(),
                EffectDefinition.builder("blast_revenge", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.zoneWhenItLeftTheField(ctx.source()) == ZoneType.SPELL_TRAP_ZONE
                                && ctx.sentToGraveyardByOpponentThisTurn(ctx.source()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)).build()));

        // Forbidden Apocrypha
        r.register(SimpleScript.of(3211439L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !declarable(ctx).isEmpty())
                .cost(Cost.declaringEncoded("ygocraft.select.card_type",
                        ctx -> declarable(ctx).stream().map(f -> "ygocraft.option.type_" + f.name().toLowerCase(java.util.Locale.ROOT)).toList(),
                        (ctx, i) -> FRAMES.indexOf(declarable(ctx).get(i))))
                .resolve(ctx -> {
                    int pick = ctx.costValue();
                    MonsterFrame frame = FRAMES.get(pick);
                    List<CardInstance> found = ofFrame(ctx, frame);
                    if (found.size() < 2) return;
                    List<CardInstance> ordered = new ArrayList<>(found);
                    ordered.sort(java.util.Comparator.comparing(c -> c.controller() != ctx.controller()));
                    ordered.forEach(ctx::sendToGraveyardByRule);
                }).build()));
    }

    private static List<CardInstance> ofFrame(EffectContext ctx, MonsterFrame frame) {
        return ctx.state().monstersOnField().stream().filter(c -> c.isFaceUp() && c.data.isMonster() && c.data.monster().frame() == frame).toList();
    }

    private static List<MonsterFrame> declarable(EffectContext ctx) {
        return FRAMES.stream().filter(f -> ofFrame(ctx, f).size() >= 2).toList();
    }
}
