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

/** EXVC lot F : Psychiques, Magies, Pièges et cartes diverses. */
class ExvcFCardsTest {

    private static CardInstance banished(RealDuel d, String name, int p) {
        CardInstance c = d.hand(name, p);
        d.e.state().moveCard(c, ZoneType.BANISHED, p, -1);
        c.setFaceUp(true);
        return c;
    }

    private static boolean inHand(RealDuel d, int p, String name) {
        return d.e.state().player(p).hand().stream().anyMatch(c -> c.data.name().equals(name));
    }

    /** Détruit un monstre par Raigeki Break (le joueur 0 le Pose, défausse 1 carte). */
    private static void raigekiBreak(RealDuel d, CardInstance target) {
        CardInstance rb = d.setCard("Raigeki Break", 0);
        CardInstance fodder = d.hand("Beaver Warrior", 0);
        d.untilOffered(0, rb);
        d.activate(0, rb, target);
        pick(d, fodder);
    }

    // ------------------------------------------------------------ Psychiques

    @Test
    void silentWizardBanishesThenRevivesTheSameMonster() {
        RealDuel d = turn(3);
        CardInstance krebons = d.grave("Krebons", 0);
        CardInstance wizard = d.hand("Silent Psychic Wizard", 0);
        normal(d, 0, wizard);
        fire(d, wizard, krebons);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, krebons));
        raigekiBreak(d, wizard);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, krebons), "revient quand le Magicien quitte le Terrain");
    }

    @Test
    void silentWizardOnlyTargetsOwnPsychics() {
        RealDuel d = turn(3);
        d.grave("Krebons", 1);
        d.grave("Summoned Skull", 0);
        CardInstance wizard = d.hand("Silent Psychic Wizard", 0);
        normal(d, 0, wizard);
        d.settle();
        assertNull(d.e.state().player(1).banished().stream().findAny().orElse(null));
    }

    @Test
    void sereneWitchBanishesFromDeckAndSummonsAtTheNextStandby() {
        RealDuel d = turn(3);
        CardInstance witch = d.monster("Serene Psychic Witch", 0);
        CardInstance small = onDeck(d, "Krebons", 0);
        onDeck(d, "Psychic Emperor", 0);        // ATK > 2000 ? non proposé
        raigekiBreak(d, witch);
        fire(d, witch);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, small));
        assertEquals(ZoneType.GRAVEYARD, zone(d, witch));
        d.advanceTo(4, Phase.MAIN1);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small), "à la prochaine Standby Phase");
    }

    @Test
    void sereneWitchDoesNotReviveIfSheLeftTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance witch = d.monster("Serene Psychic Witch", 0);
        CardInstance small = onDeck(d, "Krebons", 0);
        raigekiBreak(d, witch);
        fire(d, witch);
        d.passAll();
        d.e.state().moveCard(now(d, witch), ZoneType.HAND, 0, -1);
        d.advanceTo(4, Phase.MAIN1);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, small));
    }

    @Test
    void sereneWitchSentFromHandDoesNothing() {
        RealDuel d = turn(3);
        CardInstance witch = d.hand("Serene Psychic Witch", 0);
        onDeck(d, "Krebons", 0);
        CardInstance cleric = d.monster("Hushed Psychic Cleric", 0, DEF);
        d.grave("Psychic Commander", 0);
        d.activate(0, cleric);
        pick(d, witch);
        pick(d, d.e.state().player(0).graveyard().stream().filter(c -> c.data.name().equals("Psychic Commander")).findFirst().orElseThrow());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, witch));
        assertTrue(d.e.state().player(0).banished().stream().noneMatch(c -> c.data.name().equals("Krebons")));
    }

    @Test
    void hushedClericTurnsToDefenseAndBringsBackWhatItBanished() {
        RealDuel d = turn(3);
        CardInstance krebons = d.grave("Krebons", 0);
        CardInstance cleric = d.hand("Hushed Psychic Cleric", 0);
        CardInstance fodder = d.hand("Beaver Warrior", 0);
        normal(d, 0, cleric);
        d.settle();
        assertTrue(now(d, cleric).position().isDefense());
        d.activate(0, cleric);
        pick(d, fodder);
        pick(d, krebons);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, krebons));
        assertFalse(d.canUse(0, now(d, cleric)), "une fois par tour");
        raigekiBreak(d, cleric);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, krebons));
    }

    @Test
    void hushedClericKeepsEveryBanishedMonsterAndChoosesOne() {
        RealDuel d = turn(3);
        CardInstance cleric = d.monster("Hushed Psychic Cleric", 0, DEF);
        CardInstance a = d.grave("Krebons", 0), b = d.grave("Psychic Commander", 0);
        d.activate(0, cleric);
        pick(d, d.e.state().player(0).hand().getFirst());
        pick(d, a);
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, cleric);
        pick(d, d.e.state().player(0).hand().getFirst());
        pick(d, b);
        d.settle();
        raigekiBreak(d, cleric);
        d.toTrigger(cleric);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(List.of(a.uid, b.uid).stream().sorted().toList(), t.trigger().targetCandidates().stream().sorted().toList());
    }

    @Test
    void psiBeastTakesTheLevelOfTheBanishedMonster() {
        RealDuel d = turn(3);
        CardInstance beast = d.hand("Psi-Beast", 0);
        CardInstance snail = onDeck(d, "Psychic Snail", 0);
        normal(d, 0, beast);
        fire(d, beast);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, snail));
        assertEquals(4, d.e.effectiveLevel(now(d, beast)));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(4, d.e.effectiveLevel(now(d, beast)), "permanent");
    }

    @Test
    void psiBeastCanBeRefused() {
        RealDuel d = turn(3);
        CardInstance beast = d.hand("Psi-Beast", 0);
        onDeck(d, "Psychic Snail", 0);
        normal(d, 0, beast);
        d.settle();
        assertEquals(2, d.e.effectiveLevel(now(d, beast)));
    }

    @Test
    void mentalSeekerBanishesOneOfTheTopThree() {
        RealDuel d = turn(3);
        CardInstance seeker = banished(d, "Mental Seeker", 0);
        CardInstance trap = d.setCard("Brain Hazard", 0);
        int deck = d.e.state().player(1).deck().size();
        d.activate(0, trap, seeker);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, seeker));
        assertEquals(deck - 1, d.e.state().player(1).deck().size());
        assertEquals(1, d.e.state().player(1).banished().size());
    }

    @Test
    void mentalSeekerNormalSummonedDoesNothing() {
        RealDuel d = turn(3);
        CardInstance seeker = d.hand("Mental Seeker", 0);
        normal(d, 0, seeker);
        d.settle();
        assertEquals(0, d.e.state().player(1).banished().size());
    }

    // ------------------------------------------------------------ Magies

    @Test
    void espAmplifierBoostsPerBanishedPsychicThenBanishesAtTheEnd() {
        RealDuel d = turn(3);
        CardInstance mine = d.monster("Psychic Snail", 0);
        banished(d, "Krebons", 0);
        banished(d, "Psychic Commander", 0);
        CardInstance amp = d.setCard("ESP Amplifier", 0);
        d.activate(0, amp);
        d.passAll();
        assertEquals(1900 + 600, d.atk(mine));
        CardInstance late = d.monster("Grapple Blocker", 0);
        assertEquals(1200, d.atk(late), "pas les monstres arrivés après l'activation");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, mine));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, late));
    }

    @Test
    void espAmplifierWithNothingBanishedBanishesNobody() {
        RealDuel d = turn(3);
        CardInstance mine = d.monster("Psychic Snail", 0);
        CardInstance amp = d.hand("ESP Amplifier", 0);
        d.activate(0, amp);
        d.passAll();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
    }

    @Test
    void espAmplifierNeedsAPsychic() {
        RealDuel d = turn(3);
        d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, d.hand("ESP Amplifier", 0)));
    }

    @Test
    void psychicFeelZoneReturnsAPairAndSummonsTheMatchingSynchro() {
        RealDuel d = turn(3);
        CardInstance tuner = banished(d, "Krebons", 0), other = banished(d, "Psychic Snail", 0);       // 2 + 4
        CardInstance nightmare = extra(d, "Psychic Nightmare", 0);
        extra(d, "Magical Android", 0);
        CardInstance zone = d.hand("Psychic Feel Zone", 0);
        d.activate(0, zone, tuner, other);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, tuner));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, nightmare));
        assertTrue(now(d, nightmare).position().isDefense());
    }

    @Test
    void psychicFeelZoneNeedsAMatchingLevel() {
        RealDuel d = turn(3);
        banished(d, "Krebons", 0);
        banished(d, "Psychic Snail", 0);
        extra(d, "Magical Android", 0);      // Niveau 5
        assertFalse(d.canUse(0, d.hand("Psychic Feel Zone", 0)));
    }

    @Test
    void aquamirrorLooksAtSetCardsAndReordersADeck() {
        RealDuel d = turn(3);
        d.monster("Aqua Madoor", 0);
        d.setCard("Trap Hole", 1);
        CardInstance mirror = d.hand("Contact with the Aquamirror", 0);
        d.activate(0, mirror);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mirror));
    }

    @Test
    void aquamirrorReordersTheOpponentsDeck() {
        RealDuel d = turn(3);
        d.monster("Aqua Madoor", 0);
        CardInstance mirror = d.hand("Contact with the Aquamirror", 0);
        var deck = d.e.state().player(1).deck();
        int first = deck.get(0).uid, second = deck.get(1).uid;
        d.activate(0, mirror);
        option(d, 1);                                  // Deck adverse (aucune carte Posée : seule option « Deck »)
        var q = (PendingDecision.SelectCards) d.decision();
        d.ok(0, new Action.Select(List.of(second, first)));
        assertNotNull(q);
        assertEquals(second, d.e.state().player(1).deck().get(0).uid);
        assertEquals(first, d.e.state().player(1).deck().get(1).uid);
    }

    @Test
    void aquamirrorWithARitualWaterMonsterOffersBoth() {
        RealDuel d = turn(3);
        d.monster("Fortress Whale", 0);
        d.setCard("Trap Hole", 1);
        CardInstance mirror = d.hand("Contact with the Aquamirror", 0);
        d.activate(0, mirror);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(3, q.candidates().size(), "cartes Posées, Deck, ou les deux");
        d.ok(q.player(), new Action.Select(List.of(2)));
        d.settle();
    }

    @Test
    void aquamirrorNeedsAFaceUpWaterMonster() {
        RealDuel d = turn(3);
        d.monster("Aqua Madoor", 0, DOWN);
        d.setCard("Trap Hole", 1);
        assertFalse(d.canUse(0, d.hand("Contact with the Aquamirror", 0)));
    }

    @Test
    void soundproofedStopsSynchrosUntilTheOpponentsEndPhase() {
        RealDuel d = turn(3);
        CardInstance sound = d.hand("Soundproofed", 0);
        d.activate(0, sound);
        d.passAll();
        CardInstance tuner = d.monster("Krebons", 0), body = d.monster("Psychic Snail", 0);
        CardInstance synchro = extra(d, "Psychic Nightmare", 0);
        assertFalse(d.e.synchroOptions(0).stream().anyMatch(o -> o.toString().contains(String.valueOf(synchro.uid))));
        assertTrue(d.e.synchroOptions(0).isEmpty());
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(d.e.state().player(0).monsters().isEmpty());
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.e.synchroOptions(0).isEmpty(), "fini après la End Phase adverse");
    }

    @Test
    void soundproofedNeedsTheStartOfMainPhaseAndNoSynchro() {
        RealDuel d = turn(3);
        d.monster("Magical Android", 0);
        CardInstance sound = d.hand("Soundproofed", 0);
        assertFalse(d.canUse(0, sound));
        RealDuel later = turn(3);
        CardInstance s2 = later.hand("Soundproofed", 0);
        normal(later, 0, later.hand("Beaver Warrior", 0));
        later.settle();
        assertFalse(later.canUse(0, s2), "plus au début de la Main Phase 1");
    }

    @Test
    void outOfTheBlueIsDestroyedByAGraveTargetAndShufflesTheGraveyard() {
        RealDuel d = turn(4);
        CardInstance blue = field(d, "Out of the Blue", 0);
        CardInstance target = d.grave("Summoned Skull", 1);
        CardInstance other = d.grave("Krebons", 1);
        CardInstance reborn = d.hand("Monster Reborn", 1);
        d.activate(1, reborn, target);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, blue));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, target));
        assertTrue(d.e.state().player(1).deck().stream().anyMatch(c -> c.data.name().equals("Krebons")));
        assertTrue(d.e.state().player(1).graveyard().isEmpty());
    }

    @Test
    void outOfTheBlueIgnoresYourOwnGraveTargets() {
        RealDuel d = turn(3);
        CardInstance blue = field(d, "Out of the Blue", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        CardInstance target = d.grave("Summoned Skull", 0);
        d.activate(0, reborn, target);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, blue));
    }

    @Test
    void outOfTheBlueDestroyedOtherwiseShufflesNothing() {
        RealDuel d = turn(3);
        CardInstance blue = field(d, "Out of the Blue", 0);
        CardInstance other = d.grave("Krebons", 1);
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, blue);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, blue));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test
    void selfMummificationSendsYourMonsterAsAnEffect() {
        RealDuel d = turn(3);
        CardInstance egg = d.monster("Naturia Eggplant", 0), foe = d.monster("Summoned Skull", 1);
        CardInstance mum = d.hand("Self-Mummification", 0);
        assertFalse(d.offer(0, mum).orElseThrow().targetCandidates().contains(foe.uid));
        d.activate(0, mum, egg);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, egg));
    }

    @Test
    void zOneRecoversAContinuousSpellWhenDestroyedWhileSet() {
        RealDuel d = turn(3);
        CardInstance z = d.setCard("Z-ONE", 0);
        CardInstance blue = d.grave("Out of the Blue", 0);
        d.grave("Dark Hole", 0);
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, z);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, blue));
    }

    @Test
    void zOneDoesNothingWhenSentFromHand() {
        RealDuel d = turn(3);
        CardInstance z = d.hand("Z-ONE", 0);
        CardInstance blue = d.grave("Out of the Blue", 0);
        CardInstance cleric = d.monster("Hushed Psychic Cleric", 0, DEF);
        CardInstance k = d.grave("Krebons", 0);
        d.activate(0, cleric);
        pick(d, z);
        pick(d, k);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, blue));
    }

    // ------------------------------------------------------------ Pièges

    @Test
    void safeZoneProtectsAndTheTwoDieTogether() {
        RealDuel d = turn(3);
        CardInstance snail = d.monster("Psychic Snail", 0), foe = d.monster("Summoned Skull", 1);
        CardInstance safe = d.setCard("Safe Zone", 0);
        d.activate(0, safe, snail);
        d.settle();
        attack(d, snail, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, snail), "pas détruit au combat");
        d.advanceTo(4, Phase.MAIN1);
        CardInstance mst = d.hand("Mystical Space Typhoon", 1);
        d.activate(1, mst, safe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, snail), "la carte part : le monstre est détruit");
    }

    @Test
    void safeZoneStopsOpponentTargetingAndDirectAttacks() {
        RealDuel d = turn(3);
        CardInstance snail = d.monster("Psychic Snail", 0);
        CardInstance safe = d.setCard("Safe Zone", 0);
        d.activate(0, safe, snail);
        d.settle();
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(snail.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.advanceTo(4, Phase.MAIN1);
        CardInstance fissure = d.setCard("Raigeki Break", 1);
        d.hand("Beaver Warrior", 1);
        d.monster("Beaver Warrior", 1);
        d.untilOffered(1, fissure);
        assertFalse(d.offer(1, fissure).orElseThrow().targetCandidates().contains(snail.uid));
    }

    @Test
    void safeZoneDestroyedWhenItsMonsterLeaves() {
        RealDuel d = turn(3);
        CardInstance snail = d.monster("Psychic Snail", 0);
        CardInstance safe = d.setCard("Safe Zone", 0);
        d.activate(0, safe, snail);
        d.settle();
        CardInstance mum = d.hand("Self-Mummification", 0);
        d.activate(0, mum, snail);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, safe));
    }

    @Test
    void psychicReactorBanishesBothBattlers() {
        RealDuel d = turn(3);
        CardInstance snail = d.monster("Psychic Snail", 0), foe = d.monster("Summoned Skull", 1);
        CardInstance reactor = d.setCard("Psychic Reactor", 0);
        d.activate(0, reactor);
        d.passAll();
        attack(d, snail, foe);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        assertEquals(ZoneType.BANISHED, zone(d, snail));
    }

    @Test
    void psychicReactorOnlyLastsThisTurnAndNeedsAPsychic() {
        RealDuel d = turn(3);
        CardInstance reactor = d.setCard("Psychic Reactor", 0);
        assertFalse(d.canUse(0, reactor));
        CardInstance snail = d.monster("Psychic Snail", 0), foe = d.monster("Beaver Warrior", 1);
        d.activate(0, reactor);
        d.passAll();
        d.advanceTo(5, Phase.MAIN1);
        attack(d, snail, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, snail));
    }

    @Test
    void psychicShockwaveAnswersAnOpposingTrapWithJinzo() {
        RealDuel d = turn(3);
        CardInstance wave = d.setCard("Psychic Shockwave", 0);
        CardInstance fodder = d.hand("Trap Hole", 0);
        CardInstance jinzo = onDeck(d, "Jinzo", 0);
        d.monster("Beaver Warrior", 1);
        CardInstance rb = d.setCard("Raigeki Break", 1);
        d.hand("Beaver Warrior", 1);
        normal(d, 0, d.hand("Beaver Warrior", 0));
        d.untilOffered(1, rb);
        var target = d.offer(1, rb).orElseThrow().targetCandidates().getFirst();
        d.ok(1, new Action.Activate(rb.uid, d.offer(1, rb).orElseThrow().effectKey(), List.of(target)));
        var q = (PendingDecision.SelectCards) d.decision();
        d.ok(q.player(), new Action.Select(List.of(q.candidates().getFirst())));
        d.untilOffered(0, wave);
        d.activate(0, wave);
        pick(d, fodder);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, jinzo));
    }

    @Test
    void psychicShockwaveDoesNotAnswerASpell() {
        RealDuel d = turn(4);
        CardInstance wave = d.setCard("Psychic Shockwave", 0);
        d.hand("Trap Hole", 0);
        onDeck(d, "Jinzo", 0);
        d.monster("Beaver Warrior", 0);
        d.activate(1, d.hand("Dark Hole", 1));
        assertFalse(d.canUse(0, wave));
    }

    @Test
    void wNebulaTurnsFaceDownMonstersUpThenReptilesDownDrawsAndCalls() {
        RealDuel d = turn(3);
        CardInstance worm = d.monster("Worm Cartaros", 0, DOWN), other = d.monster("Beaver Warrior", 1, DOWN);
        CardInstance zero = onDeck(d, "Worm Queen", 0);
        CardInstance neb = d.setCard("W Nebula Meteorite", 0);
        d.activate(0, neb);
        d.settle();
        assertTrue(now(d, worm).isFaceUp() && now(d, other).isFaceUp());
        int hand = d.handSize(0);
        for (int i = 0; i < 60 && !(d.decision() instanceof PendingDecision.SelectCards); i++)
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(0, new Action.NextPhase());
            else d.settleOneForTest();
        pick(d, zero);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, zero));
        assertFalse(now(d, worm).isFaceUp());
        assertTrue(now(d, other).isFaceUp(), "seuls les Reptiles LUMIÈRE retournent");
        assertTrue(d.handSize(0) >= hand);
    }

    @Test
    void divinePunishmentNegatesAMonsterEffectOnlyUnderTheSanctuary() {
        RealDuel d = turn(4);
        CardInstance punish = d.setCard("Divine Punishment", 0);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.monster("Beaver Warrior", 0);
        d.activate(1, hole);
        assertFalse(d.canUse(0, punish), "sans le Sanctuaire");
        d.passAll();
        RealDuel d2 = turn(4);
        CardInstance p2 = d2.setCard("Divine Punishment", 0);
        field(d2, "The Sanctuary in the Sky", 1);
        CardInstance mine = d2.monster("Beaver Warrior", 0);
        CardInstance h2 = d2.hand("Dark Hole", 1);
        d2.activate(1, h2);
        d2.activate(0, p2);
        d2.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d2, mine), "activation annulée");
    }

    @Test
    void divinePunishmentNegatesAndDestroysAMonsterEffect() {
        RealDuel d = turn(4);
        CardInstance punish = d.setCard("Divine Punishment", 0);
        field(d, "The Sanctuary in the Sky", 0);
        CardInstance cleric = d.monster("Hushed Psychic Cleric", 1, DEF);
        CardInstance food = d.hand("Beaver Warrior", 1);
        CardInstance k = d.grave("Krebons", 1);
        d.activate(1, cleric);
        pick(d, food);
        pick(d, k);
        for (int i = 0; i < 5 && !d.canUse(0, punish); i++) d.settleOneForTest();
        d.activate(0, punish);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cleric));
    }

    @Test
    void brainHazardRevivesAndTheyDieTogether() {
        RealDuel d = turn(3);
        CardInstance snail = banished(d, "Psychic Snail", 0);
        CardInstance brain = d.setCard("Brain Hazard", 0);
        d.activate(0, brain, snail);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, snail));
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, brain);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, snail));
    }

    @Test
    void brainHazardLeavesWhenItsMonsterIsDestroyedButNotWhenReturned() {
        RealDuel d = turn(3);
        CardInstance snail = banished(d, "Psychic Snail", 0);
        CardInstance brain = d.setCard("Brain Hazard", 0);
        d.activate(0, brain, snail);
        d.settle();
        raigekiBreak(d, snail);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, brain));
    }

    // ------------------------------------------------------------ monstres divers

    @Test
    void naturiaEggplantRecoversAnotherNaturia() {
        RealDuel d = turn(3);
        CardInstance egg = d.monster("Naturia Eggplant", 0);
        CardInstance other = d.grave("Naturia Antjaw", 0);
        d.grave("Naturia Eggplant", 0);
        raigekiBreak(d, egg);
        fire(d, egg, other);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, other));
    }

    @Test
    void rebornTenguCallsAnotherWheneverItLeavesFaceUp() {
        RealDuel d = turn(3);
        CardInstance tengu = d.monster("Reborn Tengu", 0);
        CardInstance second = onDeck(d, "Reborn Tengu", 0);
        CardInstance mum = d.hand("Self-Mummification", 0);
        d.activate(0, mum, tengu);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, second));
    }

    @Test
    void rebornTenguFaceDownDoesNotCall() {
        RealDuel d = turn(3);
        CardInstance tengu = d.monster("Reborn Tengu", 0, DOWN);
        CardInstance second = onDeck(d, "Reborn Tengu", 0);
        CardInstance mum = d.hand("Self-Mummification", 0);
        d.activate(0, mum, tengu);
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, second));
    }

    @Test
    void darkHighlanderStripsEquipsAndBurns() {
        RealDuel d = turn(3);
        CardInstance high = d.monster("Dark Highlander", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        CardInstance e1 = d.hand("Axe of Despair", 0), e2 = d.hand("Malevolent Nuzzler", 0);
        d.activate(0, e1, foe);
        d.settle();
        d.activate(0, e2, foe);
        d.settle();
        int lp = d.lp(1);
        d.activate(0, high, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, e1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, e2));
        assertTrue(d.lp(1) <= lp - 800);
        assertFalse(d.canUse(0, high));
    }

    @Test
    void darkHighlanderForbidsSynchroSummons() {
        RealDuel d = turn(3);
        d.monster("Krebons", 0);
        d.monster("Psychic Snail", 0);
        extra(d, "Psychic Nightmare", 0);
        assertFalse(d.e.synchroOptions(0).isEmpty());
        d.monster("Dark Highlander", 1);
        assertTrue(d.e.synchroOptions(0).isEmpty());
    }

    @Test
    void busterBlasterEquipsWeakensAndWipesTheDestroyedType() {
        RealDuel d = turn(3);
        CardInstance buster = d.monster("Buster Blaster", 0), host = d.monster("Summoned Skull", 0);
        CardInstance foe = d.monster("Krebons", 1), twin = d.monster("Psychic Snail", 1), safe = d.monster("Beaver Warrior", 1);
        d.activate(0, buster, host);
        d.passAll();
        assertEquals(2000, d.atk(host));
        attack(d, host, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, twin), "même Type que le détruit");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, safe));
    }

    @Test
    void busterBlasterCanUnequipInAttackPosition() {
        RealDuel d = turn(3);
        CardInstance buster = d.monster("Buster Blaster", 0), host = d.monster("Summoned Skull", 0);
        d.activate(0, buster, host);
        d.passAll();
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, now(d, buster));
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, buster));
        assertTrue(now(d, buster).position().isAttack());
        assertEquals(2500, d.atk(host));
    }

    @Test
    void outOfTheBlueIsDestroyedAsSoonAsTheTargetingLinkResolves() {
        RealDuel d = turn(4);
        CardInstance blue = field(d, "Out of the Blue", 0);
        CardInstance wall = d.monster("Beaver Warrior", 0), target = d.grave("Summoned Skull", 1);
        CardInstance book = d.setCard("Book of Moon", 0), reborn = d.hand("Monster Reborn", 1);
        d.activate(1, d.hand("Pot of Greed", 1));
        d.settle();
        d.activate(1, reborn, target);
        d.windowFor(0);
        d.activate(0, book, wall);
        d.settle();
        int destroyed = -1, last = -1;
        for (int i = 0; i < d.log.size(); i++) {
            if (d.log.get(i) instanceof com.ygocraft.engine.event.DuelEvent.CardDestroyed c && c.uid() == blue.uid) destroyed = i;
            if (d.log.get(i) instanceof com.ygocraft.engine.event.DuelEvent.ChainResolved) last = i;
        }
        assertTrue(destroyed >= 0 && destroyed < last, "détruite pendant la chaîne, pas après");
    }

}
