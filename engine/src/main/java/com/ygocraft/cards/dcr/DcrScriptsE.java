package com.ygocraft.cards.dcr;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

/**
 * DCR, lot E (24g-4b-2) : monstres à déclencheur ou à modificateur de combat simple — Fées (Mudora, Keldo, Kelbek, Zolga,
 * Agido), Outstanding Dog Marron, Kaiser Glider, Different Dimension Dragon, Thousand Needles, Maju Garzett (x2).
 * Primitives ajoutées au moteur : {@code CANNOT_BE_DESTROYED_BY_UNTARGETED_SPELL_TRAP}, {@code EffectContext.tributesOf}.
 */
public final class DcrScriptsE {
    private DcrScriptsE() {}

    static void register(CardScriptRegistry r) {
        // Mudora — This card gains 200 ATK for each Fairy-Type monster in your Graveyard.
        add(r, SimpleScript.of(82108372L, EffectDefinition.builder("atk", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                ctx -> 200 * (int) ctx.state().player(ctx.controller()).graveyard().stream()
                        .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.FAIRY).count(), ctx -> 0).build()));

        // Keldo — When this card is destroyed and sent to the Graveyard as a result of battle, select 2 cards from your
        // opponent's Graveyard, add them to your opponent's Deck and the Deck is then shuffled.
        add(r, SimpleScript.of(80441106L, EffectDefinition.builder("keldo", EffectType.TRIGGER)
                .when((ctx, e) -> destroyedByBattleToGraveyard(ctx, e))
                .resolve(ctx -> {
                    List<CardInstance> gy = ctx.state().player(ctx.opponent()).graveyard();
                    int n = Math.min(2, gy.size());
                    if (n == 0) return;
                    List<CardInstance> chosen = ctx.select("ygocraft.select.shuffle_deck", gy, n, n);
                    chosen.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                    ctx.shuffleDeck(ctx.opponent());
                }).build()));

        // Kelbek — A monster that attacks this card returns to the hand. Damage calculation is applied normally.
        add(r, SimpleScript.of(54878498L, EffectDefinition.builder("kelbek", EffectType.CONTINUOUS)
                .afterBeingAttacked((ctx, atk) -> { if (atk.zone() == ZoneType.MONSTER_ZONE) ctx.returnToHand(atk); }).build()));

        // Zolga — When a monster is Tribute Summoned by Tributing this card: The owner of this card gains 2000 Life Points.
        add(r, SimpleScript.of(16268841L, EffectDefinition.builder("zolga", EffectType.TRIGGER)
                .recoversLp(EffectParts.DamageThreat.CONTROLLER)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.TRIBUTE
                        && ctx.state().card(s.uid()) != null && ctx.tributedForSummonOf(ctx.source(), ctx.state().card(s.uid())))
                .resolve(ctx -> ctx.gainLifePoints(ctx.source().owner, 2000)).build()));

        // Agido — When this card is destroyed and sent to the Graveyard as a result of battle, roll a six-sided die. You can
        // Special Summon 1 Fairy-Type monster from your Graveyard whose Level is equal to the number rolled. (If the result
        // is 6, you can Special Summon a Level 6 or higher monster.)
        add(r, SimpleScript.of(16135253L, EffectDefinition.builder("agido", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> destroyedByBattleToGraveyard(ctx, e))
                .resolve(ctx -> {
                    int die = ctx.rollDie();
                    ctx.andThen(c2 -> {
                        List<CardInstance> fairies = c2.state().player(c2.controller()).graveyard().stream()
                                .filter(c -> c.data.isMonster() && c2.race(c) == MonsterRace.FAIRY && c != c2.source()
                                        && (die == 6 ? c2.level(c) >= 6 : c2.level(c) == die) && c2.canBeSpecialSummoned(c)).toList();
                        if (fairies.isEmpty() || c2.state().player(c2.controller()).freeMonsterZone() < 0) return;
                        List<CardInstance> pick = c2.select("ygocraft.select.special_summon_graveyard", fairies, 0, 1);
                        if (!pick.isEmpty()) c2.specialSummon(pick.getFirst(), c2.controller(), c2.choosePosition(pick.getFirst()));
                    });
                }).build()));

        // Outstanding Dog Marron — When this card is sent to your Graveyard, add it to your Deck and shuffle it.
        add(r, SimpleScript.of(11548522L, EffectDefinition.builder("marron", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> {
                    if (ctx.source().zone() != ZoneType.GRAVEYARD) return;
                    int owner = ctx.source().owner;
                    ctx.shuffleIntoDeckOf(ctx.source(), owner);
                    ctx.shuffleDeck(owner);
                }).build()));

        // Kaiser Glider — Cannot be destroyed by battle with a monster that has the same ATK. If this card is destroyed and
        // sent to the Graveyard: Target 1 monster on the field; return that target to the hand.
        add(r, new SimpleScript(52824910L, List.of(
                EffectDefinition.builder("same_atk", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> c == ctx.source() && battleOpponentAtk(ctx, c) == ctx.effectiveAtk(c)).build(),
                EffectDefinition.builder("return", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.MONSTER_ZONE
                                && m.to() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(ctx.source()))
                        .target(Targeting.exactly(1, Filters.monsterOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build())));

        // Different Dimension Dragon — This card cannot be destroyed by Spell/Trap effects that do not target it. This card
        // cannot be destroyed by battle with a monster that has 1900 or less ATK.
        add(r, new SimpleScript(50939127L, List.of(
                EffectDefinition.builder("untargeted", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_UNTARGETED_SPELL_TRAP, Filters.self()).build(),
                EffectDefinition.builder("sturdy", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> c == ctx.source() && battleOpponentAtk(ctx, c) != Integer.MIN_VALUE
                                && battleOpponentAtk(ctx, c) <= 1900).build())));

        // Thousand Needles — When this Defense Position card is attacked and if the DEF of this card is higher than the ATK
        // of the attacking monster, destroy the attacking monster at the end of the Damage Step.
        add(r, SimpleScript.of(33977496L, EffectDefinition.builder("needles", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.DESTROYS_WEAKER_ATTACKERS, Filters.self()).build()));

        // Maju Garzett — The ATK of this card becomes equal to the combined original ATK of the 2 monsters you Tributed for
        // the Tribute Summon of this card.
        add(r, SimpleScript.of(8794435L, EffectDefinition.builder("maju", EffectType.CONTINUOUS)
                .onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE)
                        ctx.setOriginalAtk(ctx.source(), ctx.tributesOf(ctx.source()).stream().mapToInt(c -> Math.max(0, ctx.originalAtk(c))).sum(), null);
                })).build()));

        // Great Maju Garzett — The ATK of this card becomes twice the original ATK of 1 monster that you Tributed for the
        // Tribute Summon of this card.
        add(r, SimpleScript.of(47942531L, EffectDefinition.builder("great_maju", EffectType.CONTINUOUS)
                .onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE)
                        ctx.tributesOf(ctx.source()).stream().findFirst()
                                .ifPresent(t -> ctx.setOriginalAtk(ctx.source(), 2 * Math.max(0, ctx.originalAtk(t)), null));
                })).build()));
    }

    /** « destroyed and sent to the Graveyard as a result of battle ». */
    private static boolean destroyedByBattleToGraveyard(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    /** ATK actuelle du monstre adverse du combat en cours ({@code Integer.MIN_VALUE} : aucun combat pour cette carte). */
    private static int battleOpponentAtk(EffectContext ctx, CardInstance c) {
        CardInstance other = ctx.attacker() == c ? ctx.attackTarget() : ctx.attackTarget() == c ? ctx.attacker() : null;
        return other != null && other.zone() == ZoneType.MONSTER_ZONE ? ctx.effectiveAtk(other) : Integer.MIN_VALUE;
    }

    private static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        DcrScripts.SCRIPTED.add(s.cardId());
    }
}
