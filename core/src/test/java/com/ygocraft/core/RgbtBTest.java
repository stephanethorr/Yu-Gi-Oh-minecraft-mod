package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Raging Battle et Spellcaster's Command, lot B. */
class RgbtBTest {
    private static final String CITADEL = "Magical Citadel of Endymion", ENDYMION = "Endymion, the Master Magician",
            GALE = "Blackwing - Gale the Whirlwind", BORA = "Blackwing - Bora the Spear", SHURA = "Blackwing - Shura the Blue Flame",
            BREAKER = "Breaker the Magical Warrior", WING = "Beaver Warrior";

    private static int counters(RealDuel d, CardInstance c) {
        return d.e.viewFor(0).markersOf(c.uid).stream().filter(m -> m.key().equals("shown_spell")).mapToInt(m -> m.value()).sum();
    }

    private static CardInstance citadel(RealDuel d, int p) {
        CardInstance c = d.hand(CITADEL, p);
        d.activate(p, c);
        d.settle();
        return now(d, c);
    }

    private static void answer(RealDuel d, CardInstance... cards) {
        var s = (PendingDecision.SelectCards) d.decision();
        d.ok(s.player(), new Action.Select(java.util.Arrays.stream(cards).map(x -> x.uid).toList()));
    }

    private static void charge(RealDuel d, int times) {
        for (int i = 0; i < times; i++) {
            d.activate(d.e.state().turnPlayer(), d.hand("Pot of Greed", d.e.state().turnPlayer()));
            d.settle();
        }
    }

    @Test
    void citadelCountsSpellsAndInheritsCounters() {
        RealDuel d = turn(3);
        CardInstance citadel = citadel(d, 0);
        assertEquals(0, counters(d, citadel), "pas sa propre activation");
        charge(d, 2);
        assertEquals(2, counters(d, citadel));
        CardInstance breaker = d.hand(BREAKER, 0);
        normal(d, 0, breaker);
        d.settle();
        assertEquals(1, counters(d, breaker));
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, breaker));
        assertEquals(4, counters(d, citadel), "2 + celui du Breaker détruit + Dark Hole");
    }

    @Test
    void citadelPaysItsOwnDestructionAndCostsOfOtherCards() {
        RealDuel d = turn(3);
        CardInstance citadel = citadel(d, 0);
        charge(d, 3);
        CardInstance breaker = d.hand(BREAKER, 0), target = d.setCard("Jar of Greed", 1);
        normal(d, 0, breaker);
        d.settle();
        d.activate(0, breaker, target);
        answer(d, citadel);
        d.settle();
        assertEquals(1, counters(d, breaker));
        assertEquals(2, counters(d, citadel));
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, citadel);
        d.settle();
        assertEquals(ZoneType.FIELD_ZONE, zone(d, citadel), "1 compteur payé");
        assertEquals(2, counters(d, citadel), "2 - 1, puis +1 pour le Typhon");
    }

    @Test
    void endymionComesFromHandOrGraveyardForSixCounters() {
        RealDuel d = turn(3);
        CardInstance endymion = d.grave(ENDYMION, 0);
        CardInstance citadel = citadel(d, 0);
        charge(d, 5);
        assertFalse(tryProcedure(d, 0, endymion), "5 compteurs seulement");
        charge(d, 1);
        procedure(d, 0, endymion);
        var pot = d.e.state().player(0).graveyard().stream().filter(c -> c.data.name().equals("Pot of Greed")).findFirst().orElseThrow();
        fire(d, endymion, pot);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, endymion));
        assertEquals(0, counters(d, citadel));
        assertEquals(ZoneType.HAND, zone(d, pot));
    }

    @Test
    void endymionDiscardsASpellToDestroyOnceAndDoesNotRecoverWhenNormalSummoned() {
        RealDuel d = turn(3);
        d.grave("Pot of Greed", 0);
        CardInstance a = d.monster(WING, 0), b = d.monster(WING, 0), endymion = d.hand(ENDYMION, 0), foe = d.monster(WING, 1);
        CardInstance spell = d.hand("Dark Hole", 0);
        normal(d, 0, endymion, a, b);
        d.settle();
        assertEquals(1, d.e.state().player(0).graveyard().stream().filter(c -> c.data.name().equals("Pot of Greed")).count());
        d.activate(0, endymion, foe);
        answer(d, spell);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertFalse(d.canUse(0, endymion));
    }

    @Test
    void disenchanterReturnsASpellByRemovingACounter() {
        RealDuel d = turn(3);
        CardInstance dis = d.monster("Disenchanter", 0);
        CardInstance swords = d.setCard("Swords of Revealing Light", 1);
        swords.setFaceUp(true);
        assertFalse(d.canUse(0, dis), "aucun compteur");
        CardInstance citadel = citadel(d, 0);
        charge(d, 1);
        d.activate(0, dis, swords);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, swords));
        assertEquals(0, counters(d, citadel));
        assertFalse(d.canUse(0, dis));
    }

    @Test
    void defenderSavesSpellcastersOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance defender = d.hand("Defender, the Magical Knight", 0);
        normal(d, 0, defender);
        d.settle();
        assertEquals(1, counters(d, defender));
        CardInstance witch = d.monster("Violet Witch", 1);
        d.activate(0, d.hand("Fissure", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, witch), "le compteur sauve aussi un Magicien adverse");
        assertEquals(0, counters(d, defender));
        d.activate(0, d.hand("Fissure", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, witch));
    }

    @Test
    void defenderNeedsOneCounterPerSpellcaster() {
        RealDuel d = turn(3);
        CardInstance defender = d.hand("Defender, the Magical Knight", 0);
        normal(d, 0, defender);
        d.settle();
        CardInstance other = d.monster("Violet Witch", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, defender));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test
    void summonerMonkKneelsCannotBeTributedAndCalls() {
        RealDuel d = turn(3);
        CardInstance monk = d.hand("Summoner Monk", 0);
        CardInstance four = onDeck(d, "Violet Witch", 0);
        CardInstance spell = d.hand("Dark Hole", 0);
        normal(d, 0, monk);
        d.settle();
        assertEquals(DEF, now(d, monk).position());
        assertFalse(d.submit(0, new Action.NormalSummon(d.hand("Summoned Skull", 0).uid, List.of(monk.uid))).accepted());
        d.activate(0, monk);
        answer(d, spell);
        for (int i = 0; i < 4 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.passAll();
        answer(d, four);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, four));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(four.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void spellPowerGraspPlacesACounterAndSearchesOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance breaker = d.monster(BREAKER, 0), first = d.hand("Spell Power Grasp", 0), second = d.hand("Spell Power Grasp", 0);
        CardInstance copy = onDeck(d, "Spell Power Grasp", 0);
        d.activate(0, first, breaker);
        d.passAll();
        answer(d, copy);
        d.settle();
        assertEquals(1, counters(d, breaker));
        assertEquals(ZoneType.HAND, zone(d, copy));
        assertFalse(d.canUse(0, second), "1 par tour");
    }

    @Test
    void shuraSummonsANegatedBlackwingAfterAKill() {
        RealDuel d = turn(3);
        CardInstance shura = d.monster(SHURA, 0), foe = d.monster(WING, 1);
        CardInstance gale = onDeck(d, GALE, 0);
        onDeck(d, BORA, 0);
        attack(d, shura, foe);
        fire(d, shura);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gale));
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertFalse(d.canUse(0, gale), "effets annulés");
    }

    @Test
    void blizzardRevivesABlackwingAndCannotBeSpecialSummoned() {
        RealDuel d = turn(3);
        CardInstance bora = d.grave(BORA, 0), sirocco = d.grave("Blackwing - Sirocco the Dawn", 0);
        CardInstance blizzard = d.hand("Blackwing - Blizzard the Far North", 0);
        normal(d, 0, blizzard);
        d.toTrigger(blizzard);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(sirocco.uid), "Niveau 5");
        fire(d, blizzard, bora);
        d.settle();
        assertEquals(DEF, now(d, bora).position());
        CardInstance dead = d.grave("Blackwing - Blizzard the Far North", 0), reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(a -> a.targetCandidates().contains(dead.uid)).orElse(false));
    }

    @Test
    void kalutBoostsAnAttackingOrAttackedBlackwing() {
        RealDuel d = turn(3);
        CardInstance bora = d.monster(BORA, 0), foe = d.monster("Summoned Skull", 1), kalut = d.hand("Blackwing - Kalut the Moon Shadow", 0);
        attack(d, bora, foe);
        d.untilOffered(0, kalut);
        d.activate(0, kalut);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, kalut));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(3100, d.atk(bora));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1700, d.atk(bora));
    }

    @Test
    void elphinNeedsNoTributeWithABlackwingAndChangesPositions() {
        RealDuel d = turn(3);
        CardInstance elphin = d.hand("Blackwing - Elphin the Raven", 0), foe = d.monster(WING, 1);
        assertFalse(tryNormal(d, 0, elphin));
        d.monster(BORA, 0);
        normal(d, 0, elphin);
        fire(d, elphin, foe);
        d.settle();
        assertEquals(DEF, now(d, foe).position());
    }

    @Test
    void armedWingGainsAtkAndPiercesAgainstDefense() {
        RealDuel d = turn(3);
        CardInstance arm = extra(d, "Blackwing Armed Wing", 0), gale = d.monster(GALE, 0), witch = d.monster("Night Wing Sorceress", 0);
        procedure(d, 0, arm, gale, witch);
        d.settle();
        CardInstance wall = d.monster("Big Shield Gardna", 1, DEF);
        attack(d, arm, wall);
        d.settle();
        assertEquals(8000 - 200, d.lp(1), "2800 contre 2600");
        assertEquals(2300, d.atk(arm));
    }

    @Test
    void blackWhirlwindSearchesAWeakerBlackwing() {
        RealDuel d = turn(3);
        CardInstance whirl = d.setCard("Black Whirlwind", 0);
        whirl.setFaceUp(true);
        CardInstance gale = onDeck(d, GALE, 0), shura = onDeck(d, SHURA, 0);
        CardInstance bora = d.hand(BORA, 0);
        normal(d, 0, bora);
        fire(d, whirl);
        d.passAll();
        var s = (PendingDecision.SelectCards) d.decision();
        assertEquals(List.of(gale.uid), s.candidates());
        answer(d, gale);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, gale));
        assertEquals(ZoneType.DECK, zone(d, shura));
    }

    @Test
    void deltaCrowDestroysSetCardsAndWorksFromTheHandWithExactlyThree() {
        RealDuel d = turn(3);
        CardInstance crow = d.hand("Delta Crow - Anti Reverse", 0), set = d.setCard("Jar of Greed", 1), open = d.setCard("Swords of Revealing Light", 1);
        open.setFaceUp(true);
        d.monster(BORA, 0);
        d.monster(GALE, 0);
        assertFalse(d.canUse(0, crow), "2 Ailes Noires seulement");
        d.monster(SHURA, 0);
        d.activate(0, crow);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, open));
    }

    @Test
    void fakeFeatherCopiesANormalTrapFromTheOpposingGraveyard() {
        RealDuel d = turn(3);
        CardInstance feather = d.setCard("Fake Feather", 0), wing = d.hand(BORA, 0), jar = d.grave("Jar of Greed", 1);
        int hand = d.handSize(0);
        d.activate(0, feather);
        answer(d, wing, jar);
        d.settle();
        assertEquals(hand, d.handSize(0), "Aile Noire envoyée, 1 carte piochée");
        assertEquals(ZoneType.GRAVEYARD, zone(d, wing));
        assertEquals(ZoneType.GRAVEYARD, zone(d, jar));
    }

    @Test
    void fakeFeatherTargetsWithTheCopiedTrapAndNeedsItsCondition() {
        RealDuel d = turn(3);
        CardInstance feather = d.setCard("Fake Feather", 0), wing = d.hand(BORA, 0);
        d.grave("Mirror Force", 1);
        assertFalse(d.canUse(0, feather), "aucune attaque");
        CardInstance dust = d.grave("Dust Tornado", 1), set = d.setCard("Jar of Greed", 1);
        d.activate(0, feather);
        answer(d, wing, dust);
        if (d.decision() instanceof PendingDecision.SelectCards) answer(d, set);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
    }

    @Test
    void calmingMagicStopsEverySummonUntilTheEndOfTheTurn() {
        RealDuel d = turn(3);
        CardInstance calm = d.hand("Calming Magic", 0), beaver = d.hand(WING, 0);
        d.monster(GALE, 0);
        CardInstance bora = d.hand(BORA, 0);
        d.activate(0, calm);
        d.settle();
        assertFalse(tryNormal(d, 0, beaver));
        assertFalse(tryProcedure(d, 0, bora));
        assertTrue(d.submit(0, new Action.SetMonster(beaver.uid, List.of())).accepted(), "Poser n'est pas Invoquer");
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(tryNormal(d, 1, d.hand(WING, 1)));
    }

    @Test
    void calmingMagicOnlyAtTheStartOfMainPhase1() {
        RealDuel d = turn(3);
        CardInstance calm = d.hand("Calming Magic", 0);
        normal(d, 0, d.hand(WING, 0));
        d.settle();
        assertFalse(d.canUse(0, calm));
    }

    @Test
    void summonerMonkAlsoKneelsWhenFlipSummoned() {
        RealDuel d = turn(3);
        CardInstance monk = d.monster("Summoner Monk", 0, DOWN);
        d.ok(0, new Action.FlipSummon(monk.uid));
        d.settle();
        assertEquals(DEF, now(d, monk).position());
    }

    @Test
    void deltaCrowSetNeedsOnlyOneBlackwingAndKalutWorksWhenAttacked() {
        RealDuel d = turn(3);
        CardInstance crow = d.setCard("Delta Crow - Anti Reverse", 1), set = d.setCard("Jar of Greed", 0);
        CardInstance bora = d.monster(BORA, 1), beaver = d.monster("Summoned Skull", 0), kalut = d.hand("Blackwing - Kalut the Moon Shadow", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(beaver.uid, bora.uid));
        d.untilOffered(1, kalut);
        assertTrue(d.canUse(1, kalut));
        d.activate(1, kalut);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, beaver), "1700 + 1400 > 2500");
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, crow);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
    }

    @Test
    void botsPlayTheLot() {
        String[] cards = {"Blackwing - Gale the Whirlwind", "Blackwing - Bora the Spear", "Blackwing - Sirocco the Dawn", "Blackwing - Shura the Blue Flame", "Blackwing - Blizzard the Far North", "Blackwing - Kalut the Moon Shadow", "Blackwing - Elphin the Raven", "Black Whirlwind", "Delta Crow - Anti Reverse", "Fake Feather", "Calming Magic", "Mirror Force", "Dust Tornado", "Jar of Greed", "Dark Hole", "Endymion, the Master Magician", "Disenchanter", "Defender, the Magical Knight", "Summoner Monk", "Magical Citadel of Endymion", "Magical Citadel of Endymion", "Spell Power Grasp", "Breaker the Magical Warrior", "Pot of Greed", "Mystical Space Typhoon", "Sakuretsu Armor"};
        FocusFuzzTest.run(120, 820001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.List.of(RealDuel.card("Blackwing Armor Master").id(),
                    RealDuel.card("Blackwing Armed Wing").id(), RealDuel.card("Arcanite Magician").id()));
        });
    }

    @Test
    void citadelPaysForAnotherCardOnlyOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance citadel = citadel(d, 0);
        charge(d, 3);
        CardInstance first = d.hand(BREAKER, 0), a = d.setCard("Jar of Greed", 1), b = d.setCard("Jar of Greed", 1);
        normal(d, 0, first);
        d.settle();
        d.activate(0, first, a);
        answer(d, citadel);
        d.settle();
        CardInstance second = d.monster(BREAKER, 0);
        assertFalse(d.canUse(0, second), "sans compteur sur lui, la Citadelle a déjà payé ce tour");
        d.activate(0, first, b);
        d.settle();
        assertEquals(0, counters(d, first), "pas de choix la 2e fois : son propre compteur");
    }
}
