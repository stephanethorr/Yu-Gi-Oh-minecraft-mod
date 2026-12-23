package com.ygocraft.cards.ioc;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Condition;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.ioc.IocScripts.add;
import static com.ygocraft.cards.ioc.IocScripts.spell;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * IOC, lot F (24h-7) : Pièges — continus (Tower of Babel, Curse of Darkness, Begone Knave!, DNA Transplant, Robbin' Zombie),
 * Contre-Pièges (Cursed Seal of the Forbidden Spell, Trap Jammer) et Pièges Normaux.
 */
public final class IocScriptsF {
    private IocScriptsF() {}

    static void register(CardScriptRegistry r) {
        continuous(r);
        counters(r);
        normal(r);
    }

    // ================================================================================================ continus

    private static void continuous(CardScriptRegistry r) {
        // Tower of Babel — Each time a Spell Card is activated, place 1 Spell Counter on this card when that Spell Card resolves.
        // If the 4th Spell Counter is placed on this card: Destroy this card, and if you do, the player who activated the Spell
        // Card at that time takes 3000 damage.
        add(r, new SimpleScript(94256039L, List.of(act().build(),
                EffectDefinition.builder("tower", EffectType.CONTINUOUS).onEvent((ctx, e) -> spellResolved(ctx, e, who -> {
                    int n = ctx.cardCounter(ctx.source(), "tower") + 1;
                    ctx.setCardCounter(ctx.source(), "tower", n);
                    if (n >= 4 && ctx.destroy(ctx.source())) ctx.inflictDamage(who, 3000);
                })).build())));

        // Curse of Darkness — Each time a Spell Card is activated, immediately after it resolves, the player that activated it
        // takes 1000 damage.
        add(r, new SimpleScript(84970821L, List.of(act().build(),
                EffectDefinition.builder("curse", EffectType.CONTINUOUS).onEvent((ctx, e) -> spellResolved(ctx, e,
                        who -> ctx.inflictDamage(who, 1000))).build())));

        // Begone, Knave! — If a monster inflicts battle damage to a player: Return that monster to the hand.
        add(r, new SimpleScript(20374520L, List.of(act().build(),
                EffectDefinition.builder("knave", EffectType.TRIGGER).eitherPlayer()
                        .when((ctx, e) -> faceUp(ctx.source()) && e instanceof DuelEvent.BattleDamage b && b.sourceUid() >= 0 && monsterOf(ctx, b.sourceUid()) != null)
                        .resolve(ctx -> ctx.recentEvents().stream().filter(e -> e instanceof DuelEvent.BattleDamage)
                                .map(e -> monsterOf(ctx, ((DuelEvent.BattleDamage) e).sourceUid())).filter(m -> m != null).distinct()
                                .forEach(ctx::returnToHand)).build())));

        // DNA Transplant — Activate by declaring 1 monster Attribute. All face-up monsters become that Attribute.
        add(r, new SimpleScript(56769674L, List.of(
                act().resolve(ctx -> {
                    List<Attribute> options = java.util.Arrays.stream(Attribute.values()).filter(a -> a != Attribute.DIVINE).toList();
                    int chosen = ctx.chooseOption(ctx.controller(), "ygocraft.select.declare_attribute", options.stream()
                            .map(a -> "ygocraft.attribute." + a.name().toLowerCase(java.util.Locale.ROOT)).toList());
                    ctx.declareAttribute(options.get(chosen));
                }).build(),
                EffectDefinition.builder("dna", EffectType.CONTINUOUS).restriction(RestrictionKind.BECOMES_DECLARED_ATTRIBUTE,
                        (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()).build())));

        // Spatial Collapse — You can only activate this card if both you and your opponent each have 5 or less cards on the field.
        // The maximum number of cards that each player can have on the field is 5.
        add(r, new SimpleScript(20644748L, List.of(
                act().condition(ctx -> ctx.state().player(0).cardsOnField() <= 5 && ctx.state().player(1).cardsOnField() <= 5).build(),
                EffectDefinition.builder("cap", EffectType.CONTINUOUS).restriction(RestrictionKind.MAX_FIVE_CARDS_ON_FIELD, (ctx, c) -> false).build())));

        // Robbin' Zombie — If your monster inflicts battle damage to your opponent: Send the top card of their Deck to the GY.
        add(r, new SimpleScript(83258273L, List.of(act().build(),
                EffectDefinition.builder("zombie", EffectType.TRIGGER)
                        .when((ctx, e) -> faceUp(ctx.source()) && e instanceof DuelEvent.BattleDamage b && b.player() == ctx.opponent() && b.sourceUid() >= 0
                                && monsterOf(ctx, b.sourceUid()) != null && monsterOf(ctx, b.sourceUid()).controller() == ctx.controller())
                        .resolve(ctx -> ctx.sendTopOfDeckToGraveyard(ctx.opponent(), 1)).build())));
    }

    // ================================================================================================ Contre-Pièges

    private static void counters(CardScriptRegistry r) {
        // Cursed Seal of the Forbidden Spell — When a Spell Card is activated: Discard 1 Spell; negate the activation, and if you
        // do, destroy it, and if you do that, your opponent cannot activate Spell Cards with that name for the rest of this Duel.
        add(r, SimpleScript.of(58851034L, act()
                .condition(ctx -> activationBelow(ctx, true))
                .cost(EffectParts.Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                        .filter(c -> c.data.isSpell()).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .makesDiscard()
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    String name = link.source().data.name();
                    ctx.negateActivation(link);
                    ctx.lockCardName(link.controller(), name);
                }).build()));

        // Trap Jammer — When your opponent activates a Trap Card during the Battle Phase: Negate the activation, and if you do, destroy it.
        add(r, SimpleScript.of(19252988L, act()
                .condition(ctx -> activationBelow(ctx, false) && ctx.state().phase() == Phase.BATTLE && ctx.respondingTo().controller() == ctx.opponent())
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build()));
    }

    // ================================================================================================ normaux

    private static void normal(CardScriptRegistry r) {
        // Big Burn — You can only activate this card when your opponent activates a card that targets a monster in the
        // Graveyard. Remove from play all monsters in both players' Graveyards.
        add(r, spell(95472621L, ctx -> {
            var link = ctx.respondingTo();
            return link != null && link.controller() == ctx.opponent() && link.targetUids().stream().map(u -> ctx.state().card(u))
                    .anyMatch(c -> c != null && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster());
        }, Targeting.NONE, ctx -> {
            for (int p = 0; p < 2; p++) ctx.state().player(p).graveyard().stream().filter(c -> c.data.isMonster()).forEach(ctx::banish);
        }));

        // Blasting the Ruins — You can only activate this card if there are 30 or more cards in your Graveyard. Inflict 3000
        // points of damage to your opponent's Life Points.
        add(r, spell(21466326L, ctx -> ctx.state().player(ctx.controller()).graveyard().size() >= 30, Targeting.NONE,
                ctx -> ctx.inflictDamage(ctx.opponent(), 3000)).inflictsDamage("activate", EffectParts.DamageThreat.OPPONENT));

        // Chain Disappearance — When a monster(s) with 1000 or less ATK is Summoned: Banish that monster(s) with 1000 or less ATK,
        // then your opponent banishes all cards with the same name as that card(s) from their hand and Deck.
        add(r, SimpleScript.of(57139487L, act().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> !weakSummoned(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> weak = weakSummoned(ctx);
                    List<String> names = weak.stream().map(c -> c.data.name()).distinct().toList();
                    weak.forEach(ctx::banish);
                    for (String n : names) {
                        List<CardInstance> same = new ArrayList<>(ctx.state().player(ctx.opponent()).hand());
                        same.addAll(ctx.state().player(ctx.opponent()).deck());
                        same.stream().filter(c -> c.data.name().equals(n)).forEach(ctx::banish);
                    }
                    ctx.shuffleDeck(ctx.opponent());
                }).build()));

        // Zero Gravity — Change the battle positions of all face-up monsters on the field.
        add(r, spell(83133491L, ctx -> ctx.state().monstersOnField().stream().anyMatch(CardInstance::isFaceUp), Targeting.NONE,
                ctx -> ctx.state().monstersOnField().stream().filter(CardInstance::isFaceUp).toList().forEach(m ->
                        ctx.changePosition(m, m.position() == BattlePosition.FACE_UP_ATTACK ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK))));

        // Dark Mirror Force — When an opponent's monster declares an attack: Banish all Defense Position monsters your opponent controls.
        add(r, SimpleScript.of(20522190L, act().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> opponentJustAttacked(ctx) && !opponentDefenders(ctx).isEmpty())
                .resolve(ctx -> opponentDefenders(ctx).forEach(ctx::banish)).build()));

        // Energy Drain — Target 1 face-up monster you control; it gains 200 ATK/DEF for each card your opponent currently has in
        // their hand, until the end of this turn.
        add(r, SimpleScript.of(56916805L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou()))).resolve(ctx -> {
            CardInstance t = ctx.target(0);
            if (!ctx.isStillValidTarget(t)) return;
            int n = 200 * ctx.state().player(ctx.opponent()).hand().size();
            ctx.modifyStatsUntil(t, n, n, EffectContext.Until.END_OF_TURN);
        }).build()));

        // Destruction Ring — Destroy 1 face-up monster on your side of the field to inflict 1000 points of damage to both
        // players' Life Points.
        add(r, SimpleScript.of(21219755L, act().threatensMonsters(MonsterThreat.ANY_MONSTER)
                .inflictsDamage(EffectParts.DamageThreat.BOTH)
                .condition(ctx -> !myFaceUp(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> mine = myFaceUp(ctx);
                    if (mine.isEmpty()) return;
                    CardInstance m = mine.size() == 1 ? mine.getFirst() : ctx.select("ygocraft.select.destroy", mine, 1, 1).getFirst();
                    if (!ctx.destroy(m)) return;
                    ctx.inflictDamage(ctx.opponent(), 1000);
                    ctx.inflictDamage(ctx.controller(), 1000);
                }).build()));

        // Fiend's Hand Mirror — Switch the opponent's Spell Card effect that targets 1 Spell or Trap Card to another correct target.
        add(r, SimpleScript.of(58607704L, act()
                .condition(ctx -> !otherTargets(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = otherTargets(ctx);
                    if (options.isEmpty() || ctx.respondingTo() == null) return;
                    ctx.retarget(ctx.respondingTo(), ctx.select("ygocraft.select.new_target", options, 1, 1).getFirst());
                }).build()));

        // Compulsory Evacuation Device — Target 1 monster on the field; return that target to the hand.
        add(r, spell(94192409L, Condition.ALWAYS, Targeting.exactly(1, Filters.monsterOnField()),
                ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); })
                .threatensMonsters("activate", MonsterThreat.TARGETED_MONSTER));

        // A Hero Emerges — When an opponent's monster declares an attack: Your opponent chooses 1 random card from your hand, then
        // if it is a monster that can be Special Summoned, Special Summon it. Otherwise, send it to the Graveyard.
        add(r, SimpleScript.of(21597117L, act().specialSummons()
                .condition(ctx -> opponentJustAttacked(ctx) && !ctx.state().player(ctx.controller()).hand().isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> hand = List.copyOf(ctx.state().player(ctx.controller()).hand());
                    if (hand.isEmpty()) return;
                    CardInstance c = hand.get(ctx.randomIndex(hand.size()));
                    if (c.data.isMonster() && ctx.canBeSpecialSummoned(c)) ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    else ctx.sendToGraveyard(c);
                }).build()));

        // Self-Destruct Button — You can only activate this card while your Life Points are lower than your opponent's Life Points
        // and the difference is 7000 points or more. Both players' Life Points become 0.
        add(r, SimpleScript.of(57585212L, act().inflictsDamage(EffectParts.DamageThreat.BOTH)
                .condition(ctx -> ctx.state().player(ctx.opponent()).lifePoints() - ctx.state().player(ctx.controller()).lifePoints() >= 7000)
                .resolve(ctx -> {
                    ctx.inflictDamage(ctx.controller(), ctx.state().player(ctx.controller()).lifePoints());
                    ctx.inflictDamage(ctx.opponent(), ctx.state().player(ctx.opponent()).lifePoints());
                }).build()));
    }

    // ================================================================================================ aides

    private static EffectDefinition.Builder act() { return EffectDefinition.builder("activate", CARD_ACTIVATION); }

    private static boolean faceUp(CardInstance c) { return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp(); }

    private static CardInstance monsterOf(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.data.isMonster() ? c : null;
    }

    /** Écoute « chaque Magie activée » : à sa résolution (non annulée), appelle {@code then} avec le joueur qui l'a activée. */
    private static void spellResolved(EffectContext ctx, DuelEvent e, java.util.function.IntConsumer then) {
        if (!faceUp(ctx.source())) return;
        if (e instanceof DuelEvent.ChainLinkAdded a) {
            ctx.setCardCounter(ctx.source(), "spell_by_" + a.number(), ctx.isSpellCardActivation(a) && a.uid() != ctx.source().uid ? 1 + a.player() : 0);   // sa propre activation ne compte pas
        } else if (e instanceof DuelEvent.ChainLinkResolved res) {
            int by = ctx.cardCounter(ctx.source(), "spell_by_" + res.number());
            if (by == 0) return;
            ctx.setCardCounter(ctx.source(), "spell_by_" + res.number(), 0);
            if (!res.fizzled()) then.accept(by - 1);
        }
    }

    /** Une carte Magie (ou Piège) vient d'être activée juste en dessous dans la chaîne. */
    private static boolean activationBelow(EffectContext ctx, boolean spell) {
        var link = ctx.respondingTo();
        return link != null && link.effect().type() == CARD_ACTIVATION && (spell ? link.source().data.isSpell() : link.source().data.isTrap());
    }

    private static List<CardInstance> weakSummoned(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (DuelEvent e : ctx.recentEvents())
            if (e instanceof DuelEvent.Summoned s) {
                CardInstance m = ctx.state().card(s.uid());
                if (m != null && m.zone() == ZoneType.MONSTER_ZONE && m.isFaceUp() && ctx.effectiveAtk(m) <= 1000 && !out.contains(m)) out.add(m);
            }
        return out;
    }

    private static boolean opponentJustAttacked(EffectContext ctx) {
        for (DuelEvent e : ctx.recentEvents())
            if (e instanceof DuelEvent.AttackDeclared a) {
                CardInstance attacker = ctx.state().card(a.attackerUid());
                if (attacker != null && attacker.controller() == ctx.opponent() && attacker.zone() == ZoneType.MONSTER_ZONE) return true;
            }
        return false;
    }

    private static List<CardInstance> opponentDefenders(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(m -> m.position() != null && !m.position().isAttack()).toList();
    }

    private static List<CardInstance> myFaceUp(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(CardInstance::isFaceUp).toList();
    }

    /** Autres Magies/Pièges du Terrain que la Magie adverse en dessous pourrait cibler à la place de sa cible unique. */
    private static List<CardInstance> otherTargets(EffectContext ctx) {
        var link = ctx.respondingTo();
        if (link == null || link.controller() != ctx.opponent() || !link.source().data.isSpell() || link.targetUids().size() != 1) return List.of();
        CardInstance current = ctx.state().card(link.targetUids().getFirst());
        if (current == null || current.data.isMonster()) return List.of();
        return ctx.state().allCards().stream().filter(c -> c != current && c != ctx.source() && ctx.isAppropriateTarget(link, c)).toList();
    }
}
