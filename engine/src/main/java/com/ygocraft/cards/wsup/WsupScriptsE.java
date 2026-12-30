package com.ygocraft.cards.wsup;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

/** World Superstars, lot E. */
final class WsupScriptsE {
    private WsupScriptsE() {}

    private static final List<Attribute> ROAR = List.of(Attribute.EARTH, Attribute.WATER, Attribute.FIRE, Attribute.WIND);

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    static void register(CardScriptRegistry r) {
        // Heavy Knight of the Flame (Gemini) : attaque un monstre Invoqué Spécialement → le bannir au début de la Damage Step.
        r.register(SimpleScript.of(34761062L, on("flame", EffectType.TRIGGER).optional().allowedInDamageStep()
                .threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && foe(ctx) != null)
                .cost(Cost.of(ctx -> foe(ctx) != null, ctx -> ctx.setCostValue(foe(ctx).uid)))
                .resolve(ctx -> {
                    CardInstance t = ctx.state().card(ctx.costValue());
                    if (t != null && t.zone() == ZoneType.MONSTER_ZONE && ctx.canBanish()) ctx.banish(t);
                }).build()));

        // Naturia Gaiastrio : annule ce qui cible exactement 1 carte du Terrain, coût 1 carte de la main au Cimetière.
        r.register(SimpleScript.of(90555947L, on("gaiastrio", EffectType.QUICK).allowedInDamageStep()
                .condition(ctx -> {
                    var l = ctx.respondingTo();
                    if (ctx.source().zone() != ZoneType.MONSTER_ZONE || !ctx.source().isFaceUp() || l == null
                            || l.targetUids().size() != 1) return false;
                    CardInstance t = ctx.state().card(l.targetUids().getFirst());
                    return t != null && t.zone().isOnField() && t.zone() != ZoneType.OVERLAY;
                })
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard",
                        ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(ctx::canReachGraveyard).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard))))
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); }).build()));

        // Guerilla Kite
        r.register(SimpleScript.of(54629413L, on("grave_kite", EffectType.TRIGGER).hardOncePerTurn().allowedInDamageStep()
                .inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                        && m.to() == ZoneType.GRAVEYARD)
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)).build()));

        // Dragoroar : ne cible pas.
        r.register(SimpleScript.of(34898052L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> !others(ctx).isEmpty() && ctx.canBanishFromGraveyard())
                .cost(Cost.chooseSet("ygocraft.select.banish_graveyard", WsupScriptsE::roarPool, 4,
                        ctx -> ROAR.stream().allMatch(a -> roarPool(ctx).stream().anyMatch(c -> ctx.hasAttribute(c, a))),
                        (ctx, chosen) -> chosen.stream().map(ctx::attribute).distinct().count() == 4,
                        (ctx, chosen) -> chosen.forEach(ctx::banish)))
                .threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                .resolve(ctx -> {
                    List<CardInstance> field = others(ctx);
                    if (field.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.shuffle_into_deck", field, 1, 1).getFirst();
                    ctx.shuffleIntoDeckOf(c, c.owner);
                }).build()));
    }

    private static List<CardInstance> others(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c != ctx.source() && c.zone().isOnField() && c.zone() != ZoneType.OVERLAY).toList();
    }

    private static List<CardInstance> roarPool(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream()
                .filter(c -> c.data.isMonster() && ROAR.contains(ctx.attribute(c))).toList();
    }

    /** Le monstre Invoqué Spécialement que Heavy Knight attaque ({@code null} sinon). */
    private static CardInstance foe(EffectContext ctx) {
        CardInstance t = ctx.attackTarget();
        return ctx.attacker() == ctx.source() && t != null && t.zone() == ZoneType.MONSTER_ZONE && ctx.wasSpecialSummoned(t) ? t : null;
    }
}
