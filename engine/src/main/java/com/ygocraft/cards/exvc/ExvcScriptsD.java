package com.ygocraft.cards.exvc;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Extreme Victory, lot D. */
final class ExvcScriptsD {
    private ExvcScriptsD() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static List<CardInstance> tuners(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(me.hand().stream(), me.graveyard().stream())
                .filter(c -> c.data.isMonster() && c.data.monster().isTuner() && ctx.canBeSpecialSummoned(c)).toList();
    }

    static void register(CardScriptRegistry r) {
        // Aurora Paragon — Neither player can Special Summon monsters. When another monster is Normal Summoned, destroy this card.
        r.register(new SimpleScript(22386234L, List.of(
                on("no_special", CONTINUOUS).restriction(RestrictionKind.NO_SPECIAL_SUMMONS, (ctx, c) -> false).build(),
                on("fade", TRIGGER).threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE)
                                && s.uid() != ctx.source().uid && ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp()) ctx.destroy(ctx.source()); })
                        .build())));

        // Mara of the Nordic Alfar — the other Synchro Materials must be 2 "Nordic" monsters in your hand.
        r.register(SimpleScript.of(73417207L, on("partners", CONTINUOUS)
                .restriction(RestrictionKind.TWO_SYNCHRO_PARTNERS_FROM_HAND, (ctx, c) -> Filters.isArchetype(c, "Nordic")).build()));

        // Salvage Warrior — When this card is Tribute Summoned, you can Special Summon 1 Tuner monster from your hand or Graveyard.
        r.register(SimpleScript.of(41705642L, on("salvage", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.TRIBUTE && s.uid() == ctx.source().uid)
                .condition(ctx -> !tuners(ctx).isEmpty() && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    var found = tuners(ctx);
                    if (found.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                }).build()));

        // Debunk — When a monster effect is activated in the hand or GY: Negate the activation, and if you do, banish it.
        r.register(SimpleScript.of(65703851L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && link.source().data.isMonster() && (ctx.activatedFromHand(link) || ctx.activatedFromGraveyard(link));
                })
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link == null || !ctx.negateActivationOnly(link)) return;
                    CardInstance c = ctx.state().card(link.source().uid);
                    if (c != null && c.zone() != ZoneType.BANISHED) ctx.banish(c);
                }).build()));
    }
}
