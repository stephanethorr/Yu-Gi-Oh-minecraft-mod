package com.ygocraft.cards.ioc;

import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

/**
 * IOC, lot D (24h-4) : FLIP, Invocations et recherches — Sacred Crane, Crimson Ninja, Gale Lizard, Witch Doctor of Chaos,
 * Don Turtle, Manju of the Ten Thousand Hands, Levia-Dragon - Daedalus.
 */
public final class IocScriptsD {
    private IocScriptsD() {}

    static void register(CardScriptRegistry r) {
        // Sacred Crane — If this card is Special Summoned: Draw 1 card.
        add(r, SimpleScript.of(30914564L, EffectDefinition.builder("crane", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.SPECIAL)
                .drawsCards().resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));

        // Crimson Ninja — FLIP: Target 1 Trap Card on the field; destroy that target. (Posée : révélée, détruite seulement si Piège.)
        add(r, SimpleScript.of(14618326L, EffectDefinition.builder("flip", EffectType.FLIP)
                .target(Targeting.exactly(1, Filters.setOrFaceUpTrap())).destroysTargets()
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.data.isTrap()) ctx.destroy(t);
                }).build()));

        // Gale Lizard — FLIP: Target 1 monster your opponent controls; return that target to the hand.
        add(r, SimpleScript.of(77491079L, EffectDefinition.builder("flip", EffectType.FLIP)
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .threatensMonsters(EffectParts.MonsterThreat.TARGETED_MONSTER)
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));

        // Witch Doctor of Chaos — FLIP: Select 1 Monster Card from you or your opponent's Graveyard. Remove it from play.
        add(r, SimpleScript.of(75946257L, EffectDefinition.builder("flip", EffectType.FLIP).resolve(ctx -> {
            List<CardInstance> options = new ArrayList<>();
            for (int p = 0; p < 2; p++) ctx.state().player(p).graveyard().stream().filter(c -> c.data.isMonster()).forEach(options::add);
            if (!options.isEmpty()) ctx.banish(ctx.select("ygocraft.select.banish_graveyard", options, 1, 1).getFirst());
        }).build()));

        // Don Turtle — When this card is Normal Summoned or Flip Summoned, you can Special Summon any number of "Don Turtle"(s)
        // from your hand.
        add(r, SimpleScript.of(3493978L, EffectDefinition.builder("turtles", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.FLIP))
                .resolve(ctx -> {
                    List<CardInstance> copies = ctx.state().player(ctx.controller()).hand().stream()
                            .filter(c -> c.data.name().equals(ctx.source().data.name()) && ctx.canBeSpecialSummoned(c)).toList();
                    if (copies.isEmpty()) return;
                    var pos = ctx.choosePosition(copies.getFirst());          // une seule question, avant toute Invocation
                    for (CardInstance c : copies) {
                        if (ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                        ctx.specialSummon(c, ctx.controller(), pos);
                    }
                }).build()));

        // Manju of the Ten Thousand Hands — When this card is Normal or Flip Summoned: You can add 1 Ritual Monster or
        // 1 Ritual Spell from your Deck to your hand.
        add(r, SimpleScript.of(95492061L, EffectDefinition.builder("manju", EffectType.TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.FLIP))
                .resolve(ctx -> {
                    List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream().filter(c -> isRitual(c)).toList();
                    if (found.isEmpty()) return;
                    ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(ctx::returnToHand);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Levia-Dragon - Daedalus — You can send 1 face-up "Umi" you control to the GY; destroy all other cards on the field.
        add(r, SimpleScript.of(37721209L, EffectDefinition.builder("daedalus", EffectType.IGNITION)
                .cost(EffectParts.Cost.of(ctx -> umi(ctx) != null, ctx -> ctx.sendToGraveyard(umi(ctx))))
                .resolve(ctx -> {
                    List<CardInstance> all = new ArrayList<>();
                    for (int p = 0; p < 2; p++) {
                        all.addAll(ctx.state().player(p).monsters());
                        all.addAll(ctx.state().player(p).spellTraps());
                    }
                    all.stream().filter(c -> c != ctx.source()).forEach(ctx::destroy);
                }).threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true).build()));
    }

    private static boolean isRitual(CardInstance c) {
        return c.data.isMonster() ? c.data.monster().frame() == MonsterFrame.RITUAL
                : c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.RITUAL;
    }

    /** Un « Umi » face recto que son contrôleur contrôle (zone Terrain). */
    private static CardInstance umi(EffectContext ctx) {
        return ctx.state().allCards().stream().filter(c -> c.zone() == ZoneType.FIELD_ZONE && c.isFaceUp()
                && c.controller() == ctx.controller() && c.data.name().equals("Umi")).findFirst().orElse(null);
    }

    private static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        IocScripts.SCRIPTED.add(s.cardId());
    }
}
