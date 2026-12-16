package com.ygocraft.cards.dcr;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * DCR, lot G (24g-4b-2) : Invocations Spéciales « uniquement avec … » (Contract with Exodia / Exodia Necross, A Deal
 * with Dark Ruler / Berserk Dragon, Dark Flare Knight / Mirage Knight), Metallizing Parasite - Lunatite (Union sur
 * n'importe quel monstre) et Blast Held by a Tribute.
 * Primitives : {@code CANNOT_BE_DESTROYED_BY_SPELL_TRAP}, {@code EffectContext.monstersSentToGraveyardThisTurn}
 * (+ {@code wasTributeSummoned} et {@code UNAFFECTED_BY_OPPONENT_SPELLS} de la branche lot-H).
 */
public final class DcrScriptsG {
    private DcrScriptsG() {}

    static final List<String> EXODIA = List.of("Exodia the Forbidden One", "Right Arm of the Forbidden One",
            "Left Arm of the Forbidden One", "Right Leg of the Forbidden One", "Left Leg of the Forbidden One");

    static void register(CardScriptRegistry r) {
        // Contract with Exodia — If you have all 5 of "Exodia the Forbidden One", "Right Arm of the Forbidden One", "Left Arm of
        // the Forbidden One", "Right Leg of the Forbidden One", and "Left Leg of the Forbidden One" in your Graveyard:
        // Special Summon 1 "Exodia Necross" from your hand.
        add(r, SimpleScript.of(33244944L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> allExodiaInGraveyard(ctx) && !necrossInHand(ctx).isEmpty() && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .resolve(ctx -> summonFromHand(ctx, necrossInHand(ctx))).build()));

        // Exodia Necross — Cannot be Normal Summoned/Set. Must be Special Summoned with "Contract with Exodia", and cannot be
        // Special Summoned by other ways. Cannot be destroyed by battle or Spell/Trap effect. Once per turn, during your
        // Standby Phase: This card gains 500 ATK. Destroy this card unless all 5 of these cards are in your Graveyard.
        add(r, new SimpleScript(12600382L, List.of(
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS).cannotNormalSummon().build(),
                EffectDefinition.builder("only", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false).build(),
                EffectDefinition.builder("battle", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()).build(),
                EffectDefinition.builder("spells", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_SPELL_TRAP, Filters.self()).build(),
                EffectDefinition.builder("necross", EffectType.TRIGGER).oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.MONSTER_ZONE || !ctx.source().isFaceUp()) return;
                            ctx.modifyStats(ctx.source(), 500, 0);
                            if (!allExodiaInGraveyard(ctx)) ctx.destroy(ctx.source());
                        }).build())));

        // A Deal with Dark Ruler — (This card is always treated as an "Archfiend" card.) If a Level 8 or higher monster under
        // your control was sent to the Graveyard this turn: Special Summon 1 "Berserk Dragon" from your hand or Deck.
        add(r, SimpleScript.of(6850209L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> highLevelSentThisTurn(ctx) && !berserkAvailable(ctx).isEmpty()
                        && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    List<CardInstance> options = berserkAvailable(ctx);
                    if (options.isEmpty()) return;
                    boolean fromDeck = options.getFirst().zone() == ZoneType.DECK;
                    summonFromHand(ctx, options);
                    if (fromDeck) ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Berserk Dragon — Cannot be Normal Summoned/Set. Must be Special Summoned with "A Deal with Dark Ruler" and cannot be
        // Special Summoned by other ways. This card can attack all monsters your opponent controls once each. During each of
        // your End Phases, this card loses 500 ATK.
        add(r, new SimpleScript(85605684L, List.of(
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS).cannotNormalSummon().build(),
                EffectDefinition.builder("only", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false).build(),
                EffectDefinition.builder("all", EffectType.CONTINUOUS).restriction(RestrictionKind.ATTACKS_ALL_MONSTERS, Filters.self()).build(),
                EffectDefinition.builder("weaken", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().turnPlayer() == ctx.controller() && ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp())
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp()) ctx.modifyStats(ctx.source(), -500, 0); }).build())));

        // Dark Flare Knight — "Dark Magician" + "Flame Swordsman". You take no Battle Damage from battles involving this card.
        // When this card is destroyed by battle and sent to the Graveyard: Special Summon 1 "Mirage Knight" from your hand or Deck.
        add(r, new SimpleScript(13722870L, List.of(
                EffectDefinition.builder("no_damage", EffectType.CONTINUOUS).restriction(RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES, Filters.self()).build(),
                EffectDefinition.builder("mirage", EffectType.TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> !mirageAvailable(ctx).isEmpty() && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            List<CardInstance> options = mirageAvailable(ctx);
                            if (options.isEmpty()) return;
                            boolean fromDeck = options.getFirst().zone() == ZoneType.DECK;
                            summonFromHand(ctx, options);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }).build())));

        // Mirage Knight — Cannot be Normal Summoned/Set. Must be Special Summoned by "Dark Flare Knight" and cannot be Special
        // Summoned by other ways. During damage calculation only, this card gains ATK equal to the original ATK of the
        // opponent's monster it is battling. During the End Phase of a turn this card attacked or was attacked: Banish this card.
        add(r, new SimpleScript(49217579L, List.of(
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS).cannotNormalSummon().build(),
                EffectDefinition.builder("only", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false).build(),
                EffectDefinition.builder("mirror", EffectType.CONTINUOUS).scalingAura(Filters.self(), ctx -> {
                    if (ctx.state().damageTiming() != DamageStepTiming.CALCULATION) return 0;
                    CardInstance foe = ctx.attacker() == ctx.source() ? ctx.attackTarget() : ctx.attackTarget() == ctx.source() ? ctx.attacker() : null;
                    return foe == null ? 0 : Math.max(0, ctx.originalAtk(foe));
                }, ctx -> 0).build(),
                EffectDefinition.builder("track", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a && (a.attackerUid() == ctx.source().uid || a.targetUid() == ctx.source().uid))
                        ctx.setCardCounter(ctx.source(), "mirage_turn", ctx.state().turnNumber());
                })).build(),
                EffectDefinition.builder("vanish", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && ctx.source().zone() == ZoneType.MONSTER_ZONE
                                && ctx.cardCounter(ctx.source(), "mirage_turn") == ctx.state().turnNumber())
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.MONSTER_ZONE) ctx.banish(ctx.source()); }).build())));

        // Metallizing Parasite - Lunatite — Once per turn, during your Main Phase, if you control this monster on the field, you
        // can equip it to a face-up monster on your side of the field as an Equip Spell Card, OR unequip the Union equipment and
        // Special Summon this card in face-up Attack Position. While equipped to a monster by this card's effect, that monster
        // will be unaffected by the effects of Spell Cards controlled by your opponent. (1 monster can only be equipped with 1
        // Union Monster at a time. If the monster that this card is equipped to is destroyed as a result of battle, destroy
        // this card instead.)
        add(r, new SimpleScript(7369217L, MfcScripts.union(
                Filters.faceUpMonster().and(Filters.controlledByYou()).and(Filters.notSelf()), 0, 0, true, true,
                EffectDefinition.builder("unaffected", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.UNAFFECTED_BY_OPPONENT_SPELLS, (ctx, c) -> c == ctx.unionHolder(ctx.source())).build())));

        // Blast Held by a Tribute — When an opponent's monster that was Tribute Summoned declares an attack: Destroy as many
        // face-up Attack Position monsters they control as possible, and if you do, inflict 1000 damage to your opponent.
        add(r, SimpleScript.of(89041555L, EffectDefinition.builder("activate", CARD_ACTIVATION).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .threatensMonsters(EffectParts.MonsterThreat.ANY_MONSTER)
                .condition(ctx -> com.ygocraft.cards.lon.LonScripts.opponentDeclaredAttack(ctx) && ctx.wasTributeSummoned(ctx.attacker()))
                .resolve(ctx -> {
                    List<CardInstance> victims = ctx.state().player(ctx.opponent()).monsters().stream()
                            .filter(m -> m.isFaceUp() && m.position().isAttack()).toList();
                    int destroyed = 0;
                    for (CardInstance m : victims) if (ctx.destroy(m)) destroyed++;
                    if (destroyed > 0) ctx.inflictDamage(ctx.opponent(), 1000);
                }).build()));
    }

    // ------------------------------------------------------------------ aides

    private static boolean allExodiaInGraveyard(EffectContext ctx) {
        List<String> names = ctx.state().player(ctx.controller()).graveyard().stream().map(c -> c.data.name()).toList();
        return names.containsAll(EXODIA);
    }

    private static List<CardInstance> necrossInHand(EffectContext ctx) {
        return summonable(ctx, "Exodia Necross", false);
    }

    private static List<CardInstance> berserkAvailable(EffectContext ctx) {
        return summonable(ctx, "Berserk Dragon", true);
    }

    private static List<CardInstance> mirageAvailable(EffectContext ctx) {
        return summonable(ctx, "Mirage Knight", true);
    }

    /** Cartes de ce nom dans la main (et le Deck) que la procédure peut Invoquer Spécialement. */
    private static List<CardInstance> summonable(EffectContext ctx, String name, boolean withDeck) {
        List<CardInstance> out = new ArrayList<>();
        List<List<CardInstance>> zones = withDeck ? List.of(ctx.state().player(ctx.controller()).hand(), ctx.state().player(ctx.controller()).deck())
                : List.of(ctx.state().player(ctx.controller()).hand());
        for (List<CardInstance> zone : zones)
            for (CardInstance c : zone) if (c.data.name().equals(name) && ctx.canBeSpecialSummonedProperly(c)) out.add(c);
        return out;
    }

    private static void summonFromHand(EffectContext ctx, List<CardInstance> options) {
        if (options.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
        CardInstance chosen = options.size() == 1 ? options.getFirst() : ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
        ctx.specialSummonProperly(chosen, ctx.controller(), ctx.choosePosition(chosen));
    }

    private static boolean highLevelSentThisTurn(EffectContext ctx) {
        return ctx.monstersSentToGraveyardThisTurn(ctx.controller()).stream()
                .anyMatch(c -> c.data.isMonster() && c.data.monster().level() >= 8);
    }

    private static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        DcrScripts.SCRIPTED.add(s.cardId());
    }
}
