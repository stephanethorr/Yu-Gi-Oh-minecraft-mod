package com.ygocraft.cards.special;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import static com.ygocraft.engine.effect.EffectType.*;

/** Produits spéciaux et booster Duel Terminal de janvier à mai 2010, lot E. */
final class SpecialScripts10E {
    private SpecialScripts10E() {}

    static void register(CardScriptRegistry r) {
        // Eccentric Boy : matériel depuis la main et Synchro annulé, géré par le moteur.
        r.register(SimpleScript.of(16825874L,
                EffectDefinition.builder("partner", CONTINUOUS).restriction(RestrictionKind.SYNCHRO_HAND_PARTNER, Filters.self()).build()));

        // Junk Archer
        r.register(SimpleScript.of(42810973L, EffectDefinition.builder("arrow", IGNITION).oncePerTurn()
                .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int uid = t.uid, side = t.controller();
                    BattlePosition pos = t.position();
                    ctx.banish(t);
                    CardInstance gone = ctx.state().card(uid);
                    if (gone == null || gone.zone() != ZoneType.BANISHED) return;
                    int life = gone.incarnation();
                    ctx.atEndPhase(c2 -> {
                        CardInstance back = c2.state().card(uid);
                        if (back != null && back.zone() == ZoneType.BANISHED && back.incarnation() == life) c2.returnToField(back, side, pos);
                    });
                }).build()));

        // Tuner's Barrier
        r.register(SimpleScript.of(5609226L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller()
                        && c.data.monster().isTuner()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int life = t.incarnation(), last = ctx.state().turnNumber() + 1;
                    for (RestrictionKind k : new RestrictionKind[]{RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                            RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT})
                        ctx.restrictUntilEndOfTurn(k, (x, c) -> c == t && c.incarnation() == life, last);
                }).build()));

        // Hundred Eyes Dragon
        r.register(SimpleScript.of(95453143L,
                EffectDefinition.builder("gaze", IGNITION).oncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                        .cost(Cost.choose("ygocraft.select.banish_graveyard",
                                ctx -> ctx.banishableGraveyardMonsters((x, c) -> x.isEffectMonster(c) && x.levelAtMost(c, 6)
                                        && x.hasAttribute(c, Attribute.DARK)), 1, (ctx, l) -> {
                                    ctx.setCostValue(l.getFirst().uid);
                                    ctx.banish(l.getFirst());
                                }))
                        .resolve(ctx -> {
                            CardInstance of = ctx.state().card(ctx.costValue());
                            if (of != null) ctx.copyUntilEndPhase(ctx.source(), of);
                        }).build(),
                EffectDefinition.builder("search", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> {
                            var found = ctx.state().player(ctx.controller()).deck().stream()
                                    .filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Earthbound Immortal")).toList();
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));
    }
}
