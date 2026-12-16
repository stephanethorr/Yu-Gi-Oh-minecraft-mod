package com.ygocraft.cards.ast;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.ast.AstScripts.add;
import static com.ygocraft.cards.ast.AstScripts.dealtBattleDamage;
import static com.ygocraft.cards.ast.AstScripts.killedFoe;

/**
 * AST, lot C : déclencheurs de combat — « quand cette carte détruit un monstre au combat » (KA-2 Des Scissors, Needle
 * Burrower, Absorbing Kid, Ghost Knight of Jackal, Legacy Hunter), « quand elle inflige des dommages de combat » (Vampire
 * Lady, Aswan Apparition, Nubian Guard) et Atomic Firefly (détruit au combat). Aucune primitive moteur nouvelle.
 */
public final class AstScriptsC {
    private AstScriptsC() {}

    static void register(CardScriptRegistry r) {
        // KA-2 Des Scissors / Needle Burrower — When this card destroys a monster and sends it to the Graveyard as a result of
        // battle, inflict damage to your opponent's Life Points equal to the Level of the destroyed monster x 500 points.
        for (long id : new long[]{52768103L, 98162242L})
            add(r, SimpleScript.of(id, EffectDefinition.builder("scissors", EffectType.TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                    .when((ctx, e) -> killedFoe(ctx, e) != null)
                    .resolve(ctx -> {
                        int level = lastFoeLevel(ctx);
                        if (level > 0) ctx.inflictDamage(ctx.opponent(), 500 * level);
                    }).build()));

        // Absorbing Kid from the Sky — When this card destroys a monster and sends it to the Graveyard as a result of battle,
        // increase your Life Points by the Level of the destroyed monster x 300 points.
        add(r, SimpleScript.of(49771608L, EffectDefinition.builder("absorb", EffectType.TRIGGER).recoversLp(DamageThreat.CONTROLLER)
                .when((ctx, e) -> killedFoe(ctx, e) != null)
                .resolve(ctx -> {
                    int level = lastFoeLevel(ctx);
                    if (level > 0) ctx.gainLifePoints(ctx.controller(), 300 * level);
                }).build()));

        // Ghost Knight of Jackal — You can Special Summon an opponent's monster that is destroyed and sent to the Graveyard by
        // this card as a result of battle to your side of the field in face-up Defense Position.
        add(r, SimpleScript.of(13386503L, EffectDefinition.builder("jackal", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> killedFoe(ctx, e) != null)
                .resolve(ctx -> {
                    CardInstance foe = lastFoe(ctx);
                    if (foe != null && foe.zone() == ZoneType.GRAVEYARD && ctx.canBeSpecialSummoned(foe, BattlePosition.FACE_UP_DEFENSE))
                        ctx.specialSummon(foe, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                }).build()));

        // Legacy Hunter — When this card attacks a face-down Defense Position monster and destroys it and sends it to the
        // Graveyard as a result of battle, your opponent returns 1 random card from their hand to their Deck. Their Deck is
        // then shuffled.
        add(r, new SimpleScript(87010442L, List.of(
                EffectDefinition.builder("track", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid)
                        ctx.setCardCounter(ctx.source(), "hunter_fd", ctx.attackTargetWasFaceDown() ? 1 : 0);   // la cible est détruite avant le déclencheur
                })).build(),
                EffectDefinition.builder("hunter", EffectType.TRIGGER)
                        .when((ctx, e) -> killedFoe(ctx, e) != null && ctx.cardCounter(ctx.source(), "hunter_fd") == 1)
                        .resolve(ctx -> {
                            List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                            if (hand.isEmpty()) return;
                            ctx.shuffleIntoDeckOf(hand.get(ctx.randomIndex(hand.size())), ctx.opponent());
                            ctx.shuffleDeck(ctx.opponent());
                        }).build())));

        // Vampire Lady — When this card inflicts battle damage to your opponent: Declare 1 card type (Monster, Spell, or Trap);
        // your opponent sends 1 card of that type from their Deck to the Graveyard.
        add(r, SimpleScript.of(26495087L, EffectDefinition.builder("vampire", EffectType.TRIGGER)
                .when(AstScripts::dealtBattleDamage)
                .cost(EffectParts.Cost.declaring(EffectParts.Cost.of(ctx -> true, ctx -> { }), "ygocraft.select.vampire_declare",
                        ctx -> List.of("ygocraft.option.card_monster", "ygocraft.option.card_spell", "ygocraft.option.card_trap")))
                .resolve(ctx -> {
                    int type = ctx.costValue();
                    List<CardInstance> deck = ctx.state().player(ctx.opponent()).deck().stream()
                            .filter(c -> type == 0 ? c.data.isMonster() : type == 1 ? c.data.isSpell() : c.data.isTrap()).toList();
                    if (!deck.isEmpty()) ctx.select(ctx.opponent(), "ygocraft.select.vampire_send", deck, 1, 1).forEach(ctx::sendToGraveyard);
                }).build()));

        // Aswan Apparition — If this card inflicts Battle Damage to your opponent's Life Points, you can return 1 Trap Card
        // from your Graveyard to the top of your Deck.
        add(r, returnAfterDamage(88236094L, c -> c.data.isTrap()));
        // Nubian Guard — … you can return 1 Continuous Spell Card from your Graveyard to the top of your Deck.
        add(r, returnAfterDamage(51616747L, c -> c.data.isSpell() && c.data.spellType() == SpellType.CONTINUOUS));

        // Atomic Firefly — When this face-up card on the field attacks or is attacked and it is destroyed as a result of
        // battle, the player who destroyed it takes 1000 points of damage.
        add(r, SimpleScript.of(87340664L, EffectDefinition.builder("firefly", EffectType.TRIGGER).inflictsDamage(DamageThreat.BOTH)
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                .resolve(ctx -> ctx.inflictDamage(1 - ctx.controllerWhenItLeftTheField(ctx.source()), 1000)).build()));
    }

    // ------------------------------------------------------------------ aides

    /** Le dernier monstre adverse que cette carte a détruit au combat ce tour-ci. */
    private static CardInstance lastFoe(EffectContext ctx) {
        List<CardInstance> l = ctx.destroyedByBattleThisTurn(ctx.source()).stream().filter(c -> c.owner == ctx.opponent()).toList();
        return l.isEmpty() ? null : l.getLast();
    }

    private static int lastFoeLevel(EffectContext ctx) {
        CardInstance f = lastFoe(ctx);
        return f == null || !f.data.isMonster() ? 0 : f.data.monster().level();
    }

    /** « If this card inflicts battle damage to your opponent, you can return 1 card (qui convient) from your GY to the top of your Deck. » */
    private static SimpleScript returnAfterDamage(long id, java.util.function.Predicate<CardInstance> kind) {
        return SimpleScript.of(id, EffectDefinition.builder("recycle", EffectType.TRIGGER).optional().canMissTiming()
                .when(AstScripts::dealtBattleDamage)
                .condition(ctx -> ctx.state().player(ctx.controller()).graveyard().stream().anyMatch(kind))
                .resolve(ctx -> {
                    List<CardInstance> gy = ctx.state().player(ctx.controller()).graveyard().stream().filter(kind).toList();
                    if (!gy.isEmpty()) ctx.sendToDeckTop(ctx.select("ygocraft.select.return_to_deck", gy, 1, 1).getFirst());
                }).build());
    }
}
