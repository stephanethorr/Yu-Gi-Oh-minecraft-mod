package com.ygocraft.cards.crv;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.crv.CrvScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** CRV, lot A : main vide et conditions simples, sur primitives existantes. */
final class CrvScriptsA {
    private CrvScriptsA() {}

    private static boolean faceUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    static boolean emptyHand(EffectContext ctx) { return ctx.state().player(ctx.controller()).hand().isEmpty(); }

    private static boolean phaseOfController(EffectContext ctx, DuelEvent e, Phase phase) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == phase && ctx.state().turnPlayer() == ctx.controller();
    }

    private static List<CardInstance> fieldOf(EffectContext ctx, int p) {
        List<CardInstance> all = new ArrayList<>(ctx.state().player(p).monsters());
        all.addAll(ctx.state().player(p).spellTraps());
        return all;
    }

    /** Bubbleman : aucune autre carte contrôlée et main vide. */
    private static boolean bubblemanAlone(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().isEmpty() && fieldOf(ctx, ctx.controller()).stream().allMatch(c -> c == ctx.source());
    }

    private static List<CardInstance> opponentMachines(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(ctx.state().player(ctx.opponent()).monsters().stream()
                .filter(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.MACHINE).toList());
        ctx.state().player(ctx.opponent()).graveyard().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.MACHINE).forEach(out::add);
        return out;
    }

    private static long spellsInGraveyard(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.isSpell()).count();
    }

    static void register(CardScriptRegistry r) {
        // Cyber Dragon — If only your opponent controls a monster, you can Special Summon this card (from your hand).
        add(r, SimpleScript.of(70095154L, EffectDefinition.builder("procedure", EffectType.CONTINUOUS)
                .handSpecialSummon((ctx, mats) -> mats.isEmpty() && ctx.state().player(ctx.controller()).monsters().isEmpty()
                        && !ctx.state().player(ctx.opponent()).monsters().isEmpty()).build()));

        // Cyber Twin / Cyber End Dragon (Fusions : hors de SCRIPTED, qui fournit les decks principaux du fuzz).
        // Cyber Twin Dragon — This card can make a second attack during each Battle Phase.
        r.register(SimpleScript.of(74157028L, EffectDefinition.builder("twice", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.SECOND_ATTACK, Filters.self()).build()));

        // Cyber End Dragon — If this card attacks a Defense Position monster, inflict piercing battle damage.
        r.register(SimpleScript.of(1546123L, EffectDefinition.builder("pierce", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.PIERCING, Filters.self()).build()));

        // Elemental HERO Bubbleman — If this is the only card in your hand, you can Special Summon it (from your hand). When
        // this card is Summoned: You can draw 2 cards. You must control no other cards and have no cards in your hand to
        // activate and to resolve this effect.
        add(r, new SimpleScript(79979666L, List.of(
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS)
                        .handSpecialSummon((ctx, mats) -> mats.isEmpty() && ctx.state().player(ctx.controller()).hand().size() == 1).build(),
                EffectDefinition.builder("bubble", TRIGGER).optional().canMissTiming().drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid)
                        .condition(CrvScriptsA::bubblemanAlone)
                        .resolve(ctx -> { if (bubblemanAlone(ctx)) ctx.draw(ctx.controller(), 2); }).build())));

        // Cybernetic Cyclopean — While you have no cards in your hand, this card gains 1000 ATK.
        add(r, SimpleScript.of(96428622L, EffectDefinition.builder("atk", EffectType.CONTINUOUS)
                .scalingAura(Filters.self(), ctx -> emptyHand(ctx) ? 1000 : 0, ctx -> 0).build()));

        // Mechanical Hound — While you have no cards in your hand, your opponent cannot activate Spell Cards.
        add(r, SimpleScript.of(22512237L, EffectDefinition.builder("hound", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (ctx, c) -> c.data.isSpell() && c.controller() == ctx.opponent()
                        && emptyHand(ctx)).build()));

        // Cyber Archfiend — At the beginning of your Draw Phase, if you have no cards in your hand, draw 1 more card in
        // addition to your normal draw. During your End Phase, if you have 1 or more card(s) in your hand, destroy this card.
        add(r, new SimpleScript(59907935L, List.of(
                EffectDefinition.builder("draw", TRIGGER).optional().drawsCards()
                        .when((ctx, e) -> faceUp(ctx.source()) && phaseOfController(ctx, e, Phase.DRAW) && emptyHand(ctx))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build(),
                EffectDefinition.builder("destroy", TRIGGER).threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> faceUp(ctx.source()) && phaseOfController(ctx, e, Phase.END) && !emptyHand(ctx))
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.destroy(ctx.source()); }).build())));

        // Fire Darts — Activate only while you have no cards in your hand. Roll a six-sided die 3 times, and inflict damage to
        // your opponent equal to the sum of the die rolls × 100.
        add(r, SimpleScript.of(43061293L, EffectDefinition.builder("activate", CARD_ACTIVATION).inflictsDamage(DamageThreat.OPPONENT)
                .condition(CrvScriptsA::emptyHand)
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 100 * (ctx.rollDie() + ctx.rollDie() + ctx.rollDie()))).build()));

        // Magical Explosion — Activate only while you have no cards in your hand. Inflict 200 damage to your opponent for each
        // Spell Card in your Graveyard.
        add(r, SimpleScript.of(32723153L, EffectDefinition.builder("activate", CARD_ACTIVATION).inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> emptyHand(ctx) && spellsInGraveyard(ctx) > 0)
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 200 * (int) spellsInGraveyard(ctx))).build()));

        // Pot of Generosity — Return 2 cards from your hand to your Deck. Then shuffle your Deck.
        add(r, SimpleScript.of(70278545L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(c -> c != ctx.source()).count() >= 2)
                .resolve(ctx -> {
                    List<CardInstance> hand = ctx.state().player(ctx.controller()).hand();
                    if (hand.size() < 2) return;
                    ctx.select("ygocraft.select.shuffle_into_deck", hand, 2, 2).forEach(ctx::sendToDeckTop);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // System Down — Pay 1000 LP; banish all Machine-Type monsters your opponent controls and in their Graveyard.
        add(r, SimpleScript.of(18895832L, EffectDefinition.builder("activate", CARD_ACTIVATION).cost(EffectParts.Cost.payLp(1000))
                .threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> !opponentMachines(ctx).isEmpty())
                .resolve(ctx -> opponentMachines(ctx).forEach(ctx::banish)).build()));

        // Des Croaking — Activate only while you control 3 face-up "Des Frogs". Destroy all cards your opponent controls.
        add(r, SimpleScript.of(44883830L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .threatensMonsters(MonsterThreat.ANY_MONSTER).threatensTraps((ctx, p) -> p == ctx.opponent())
                .destroysSpellTraps(ctx -> !ctx.state().player(ctx.opponent()).spellTraps().isEmpty())
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream().filter(c -> c.isFaceUp() && Filters.hasName(c, "Des Frog")).count() >= 3
                        && !fieldOf(ctx, ctx.opponent()).isEmpty())
                .resolve(ctx -> fieldOf(ctx, ctx.opponent()).forEach(ctx::destroy)).build()));

        // Ebon Magician Curran — During your Standby Phase, inflict 300 damage to your opponent for each monster they control.
        add(r, SimpleScript.of(46128076L, EffectDefinition.builder("curran", TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                .when((ctx, e) -> faceUp(ctx.source()) && phaseOfController(ctx, e, Phase.STANDBY))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 300 * ctx.state().player(ctx.opponent()).monsters().size())).build()));
    }
}
