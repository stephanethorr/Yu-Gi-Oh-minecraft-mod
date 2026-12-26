package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.core.FetBatchATest.windowFor;
import static com.ygocraft.core.LodBatchBTest.question;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot 10 H (ABPF, TSHD, DP09, JUMP) : combat, Damage Step, dommages et Pièges divers. */
class Lot10HTest {
    private static void declare(RealDuel d, int p, CardInstance a, CardInstance t) {
        d.ok(p, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid));
    }

    private static boolean tryDeclare(RealDuel d, int p, CardInstance a, CardInstance t) {
        return d.submit(p, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid)).accepted();
    }

    private static ZoneType z(RealDuel d, CardInstance c) { return zone(d, c); }

    // ------------------------------------------------------------------ Scrubbed Raid

    @Test
    void scrubbedRaidSendsAnotherCardToEndTheBattlePhase() {
        RealDuel d = new RealDuel();
        CardInstance raid = d.setCard("Scrubbed Raid", 0), fodder = d.monster("Beaver Warrior", 0);
        CardInstance attacker = d.monster("Gaia The Fierce Knight", 1);
        raid.setFaceUp(true);
        d.toBattle(2);
        declare(d, 1, attacker, fodder);
        windowFor(d, 0);
        d.activate(0, raid, "raid");
        pick(d, fodder);
        d.settle();
        assertEquals(Phase.MAIN2, d.e.state().phase());
        assertEquals(ZoneType.GRAVEYARD, z(d, fodder));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, z(d, raid));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void scrubbedRaidNeedsAnotherCardAndTheBattlePhase() {
        RealDuel d = turn(3);
        CardInstance raid = d.setCard("Scrubbed Raid", 0);
        d.activate(0, raid, "activate");
        d.settle();
        assertFalse(d.canUse(0, raid), "Main Phase");
        d.toBattle(3);
        assertFalse(d.canUse(0, raid), "aucune autre carte à envoyer");
        CardInstance m = d.monster("Beaver Warrior", 0);
        assertTrue(d.canUse(0, raid));
        d.activate(0, raid);
        d.settle();
        assertEquals(Phase.MAIN2, d.e.state().phase());
        assertEquals(ZoneType.GRAVEYARD, z(d, m));
    }

    // ------------------------------------------------------------------ Ogre of the Scarlet Sorrow

    @Test
    void ogreComesOnTheSecondDirectAttackCopiesTheFirstAttackerAndTakesTheAttacks() {
        RealDuel d = new RealDuel();
        CardInstance ogre = d.hand("Ogre of the Scarlet Sorrow", 0);
        CardInstance first = d.monster("Gaia The Fierce Knight", 1), second = d.monster("Celtic Guardian", 1), third = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        declare(d, 1, first, null);
        d.settle();
        assertEquals(ZoneType.HAND, z(d, ogre), "pas à la première attaque directe");
        declare(d, 1, second, null);
        fire(d, ogre);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, ogre));
        assertEquals(2300, d.atk(ogre));
        assertEquals(2100, d.e.effectiveDef(now(d, ogre)));
        assertEquals(5700, d.lp(0), "la 2e attaque est rejouée");
        assertFalse(tryDeclare(d, 1, third, null), "seul l'Ogre peut être attaqué");
        assertTrue(tryDeclare(d, 1, third, now(d, ogre)));
    }

    // ------------------------------------------------------------------ Battle Fader

    @Test
    void battleFaderEndsTheBattlePhaseAndIsBanishedWhenItLeaves() {
        RealDuel d = new RealDuel();
        CardInstance fader = d.hand("Battle Fader", 0), attacker = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(2);
        declare(d, 1, attacker, null);
        fire(d, fader);
        d.passAll();
        option(d, 0);
        d.settle();
        assertEquals(Phase.MAIN2, d.e.state().phase());
        assertEquals(ZoneType.MONSTER_ZONE, z(d, fader));
        assertEquals(8000, d.lp(0));
        d.advanceTo(3, Phase.MAIN1);                                    // au tour suivant, toujours bannie en partant
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, fader));
    }

    @Test
    void battleFaderIgnoresAttacksOnMonsters() {
        RealDuel d = new RealDuel();
        CardInstance fader = d.hand("Battle Fader", 0), mine = d.monster("Mystical Elf", 0, DEF), a = d.monster("Celtic Guardian", 1);
        d.toBattle(2);
        declare(d, 1, a, mine);
        d.settle();
        assertEquals(ZoneType.HAND, z(d, fader));
    }

    // ------------------------------------------------------------------ Power Supplier

    @Test
    void powerSupplierBoostsOncePerMonsterWhileFaceUp() {
        RealDuel d = turn(3);
        CardInstance supplier = d.monster("Power Supplier", 0), a = d.monster("Celtic Guardian", 0);
        d.activate(0, supplier, a);
        d.settle();
        assertEquals(1800, d.atk(a));
        assertFalse(d.canUse(0, supplier), "une fois par tour");
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.offer(0, supplier).map(o -> o.targetCandidates().contains(a.uid)).orElse(false), "pas deux fois le même monstre");
        assertTrue(d.offer(0, supplier).map(o -> o.targetCandidates().contains(supplier.uid)).orElse(false));
        d.activate(0, d.hand("Tribute to the Doomed", 0), supplier);
        d.settle();
        assertEquals(1400, d.atk(a), "plus de Power Supplier face recto");
    }

    // ------------------------------------------------------------------ Magic Hole Golem

    @Test
    void magicHoleGolemHalvesAttackAllowsADirectAttackAndForbidsTheOthers() {
        RealDuel d = turn(3);
        CardInstance golem = d.monster("Magic Hole Golem", 0), a = d.monster("Gaia The Fierce Knight", 0), other = d.monster("Celtic Guardian", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.activate(0, golem, a);
        d.settle();
        assertEquals(1150, d.atk(a));
        d.toBattle(3);
        assertFalse(tryDeclare(d, 0, other, foe), "seul le monstre choisi attaque");
        declare(d, 0, a, null);
        d.settle();
        assertEquals(6850, d.lp(1));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2300, d.atk(a));
    }

    @Test
    void magicHoleGolemOathHoldsEvenIfTheChosenMonsterLeavesBeforeResolution() {
        RealDuel d = turn(3);
        CardInstance golem = d.monster("Magic Hole Golem", 0), a = d.monster("Gaia The Fierce Knight", 0), other = d.monster("Celtic Guardian", 0);
        CardInstance foe = d.monster("Summoned Skull", 1), moon = d.setCard("Book of Moon", 1);
        d.activate(0, golem, a);
        d.activate(1, moon, a);
        d.settle();
        d.toBattle(3);
        assertFalse(tryDeclare(d, 0, other, foe), "serment : seul le monstre choisi peut attaquer");
    }

    // ------------------------------------------------------------------ Power Invader

    @Test
    void powerInvaderNeedsTwoOpposingMonstersToSkipTheTribute() {
        RealDuel d = turn(3);
        CardInstance invader = d.hand("Power Invader", 0);
        d.monster("Beaver Warrior", 1);
        assertFalse(tryNormal(d, 0, invader));
        d.monster("Celtic Guardian", 1);
        assertTrue(tryNormal(d, 0, invader));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, invader));
    }

    // ------------------------------------------------------------------ Sword Master

    @Test
    void swordMasterJoinsWhenAWarriorFailsToDestroyAndPiercesWhenAttacking() {
        RealDuel d = new RealDuel();
        CardInstance master = d.hand("Sword Master", 0), gaia = d.monster("Celtic Guardian", 0);
        CardInstance wall = d.monster("Mystical Elf", 1, DEF);                        // DEF 2000 > 1400
        d.toBattle(3);
        declare(d, 0, gaia, wall);
        fire(d, master);
        d.passAll();
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, master));
    }

    @Test
    void swordMasterStaysInHandWhenTheOpposingMonsterDies() {
        RealDuel d = new RealDuel();
        CardInstance master = d.hand("Sword Master", 0), gaia = d.monster("Gaia The Fierce Knight", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        declare(d, 0, gaia, foe);
        d.settle();
        assertEquals(ZoneType.HAND, z(d, master));
    }

    @Test
    void swordMasterDoesNotAnswerANonWarriorAndPiercesADefense() {
        RealDuel d = new RealDuel();
        CardInstance master = d.hand("Sword Master", 0), elf = d.monster("Mystical Elf", 0), wall = d.monster("Mystical Elf", 1, DEF);
        d.toBattle(3);
        declare(d, 0, elf, wall);
        d.settle();
        assertEquals(ZoneType.HAND, z(d, master));
        CardInstance attacking = d.monster("Sword Master", 0), soft = d.monster("Sangan", 1, DEF);   // DEF 600 < 1200
        d.advanceTo(5, Phase.MAIN1);
        d.toBattle(5);
        int lp = d.lp(1);
        declare(d, 0, attacking, soft);
        d.settle();
        assertEquals(lp - 600, d.lp(1));
    }

    // ------------------------------------------------------------------ Black Potan

    @Test
    void blackPotanSurvivesWithATunerAndGainsLifeWhenATunerLeaves() {
        RealDuel d = new RealDuel();
        CardInstance potan = d.monster("Black Potan", 0), tuner = d.monster("Sword Master", 0);
        CardInstance foe = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(2);
        declare(d, 1, foe, potan);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, potan));
        assertEquals(8000 - 2100, d.lp(0));
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Tribute to the Doomed", 0), tuner);
        d.settle();
        assertEquals(8000 - 2100 + 800, d.lp(0));
    }

    @Test
    void blackPotanWithoutATunerIsDestroyed() {
        RealDuel d = new RealDuel();
        CardInstance potan = d.monster("Black Potan", 0), foe = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(2);
        declare(d, 1, foe, potan);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, potan));
    }

    @Test
    void blackPotanSeesAMonsterTreatedAsATuner() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        d.monster("Black Potan", 0);
        CardInstance elf = d.monster("Mystical Elf", 0);
        d.activate(0, d.hand("Lightwave Tuning", 0), elf);
        d.settle();
        d.activate(0, d.hand("Tribute to the Doomed", 0), elf);
        d.settle();
        assertEquals(8800, d.lp(0));
    }

    // ------------------------------------------------------------------ Pot of Benevolence

    @Test
    void potOfBenevolenceShufflesTwoCardsBackBanishesItselfAndOnlyOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance mine = d.grave("Celtic Guardian", 0), theirs = d.grave("Gaia The Fierce Knight", 1);
        CardInstance pot = d.hand("Pot of Benevolence", 0), second = d.hand("Pot of Benevolence", 0);
        d.grave("Beaver Warrior", 0);
        d.activate(0, pot, mine, theirs);
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, pot));
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals("Celtic Guardian")));
        assertTrue(d.e.state().player(1).deck().stream().anyMatch(c -> c.data.name().equals("Gaia The Fierce Knight")));
        d.grave("Mystical Elf", 0);
        assertFalse(d.canUse(0, second), "un seul par tour");
    }

    @Test
    void potOfBenevolenceNeedsTwoCards() {
        RealDuel d = turn(3);
        d.grave("Celtic Guardian", 0);
        assertFalse(d.canUse(0, d.hand("Pot of Benevolence", 0)));
    }

    // ------------------------------------------------------------------ Changing Destiny

    private static RealDuel destiny(int choice) {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Changing Destiny", 0), gaia = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(2);
        declare(d, 1, gaia, null);
        windowFor(d, 0);
        d.activate(0, trap, gaia);
        d.passAll();
        assertEquals(1, question(d).player(), "l'adversaire de celui qui active choisit");
        option(d, choice);
        d.settle();
        assertEquals(DEF, now(d, gaia).position());
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(d.submit(1, new Action.ChangePosition(gaia.uid)).accepted(), "position figée");
        return d;
    }

    @Test
    void changingDestinyOpponentGainsHalf() {
        RealDuel d = destiny(0);
        assertEquals(8000 + 1150, d.lp(1));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void changingDestinyActivatorTakesHalf() {
        RealDuel d = destiny(1);
        assertEquals(8000, d.lp(1));
        assertEquals(8000 - 1150, d.lp(0));
    }

    // ------------------------------------------------------------------ Fiendish Chain

    @Test
    void fiendishChainBindsAnEffectMonsterAndLeavesWithIt() {
        RealDuel d = turn(3);
        CardInstance chain = d.setCard("Fiendish Chain", 0), cyber = d.monster("Cyber Dragon", 1);
        CardInstance normal = d.monster("Celtic Guardian", 1);
        assertFalse(d.offer(0, chain).orElseThrow().targetCandidates().contains(normal.uid), "monstre à effet seulement");
        d.activate(0, chain, cyber);
        d.settle();
        assertTrue(d.e.viewFor(0) != null);
        d.advanceTo(4, Phase.MAIN1);
        d.toBattle(4);
        assertFalse(tryDeclare(d, 1, cyber, null), "ne peut pas attaquer");
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, d.hand("Tribute to the Doomed", 0), cyber);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, chain), "détruite avec le monstre");
    }

    @Test
    void fiendishChainNegatesTheMonsterEffect() {
        RealDuel d = turn(3);
        CardInstance chain = d.setCard("Fiendish Chain", 0), library = d.monster("Royal Magical Library", 1);
        d.activate(0, chain, library);
        d.settle();
        CardInstance spell = d.hand("Dark Hole", 0);
        d.activate(0, spell);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, library));
        assertEquals(ZoneType.GRAVEYARD, z(d, chain));
    }

    // ------------------------------------------------------------------ Nature's Reflection

    @Test
    void naturesReflectionTurnsTheOpponentsBurnAgainstThem() {
        RealDuel d = turn(2);
        CardInstance mirror = d.setCard("Nature's Reflection", 0), burn = d.hand("Ookazi", 1), again = d.hand("Ookazi", 1);
        d.activate(1, burn);
        windowFor(d, 0);
        d.activate(0, mirror);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(7200, d.lp(1));
        d.activate(1, again);                                            // tout le tour
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(6400, d.lp(1));
    }

    @Test
    void naturesReflectionEndsWithTheTurnAndLeavesMyBurnAlone() {
        RealDuel d = turn(3);
        d.activate(0, d.setCard("Nature's Reflection", 0));
        d.settle();
        d.activate(0, d.hand("Ookazi", 0));
        d.settle();
        assertEquals(7200, d.lp(1));
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Ookazi", 1));
        d.settle();
        assertEquals(7200, d.lp(0));
    }

    // ------------------------------------------------------------------ Meteor Flare

    @Test
    void meteorFlareCostsTwoCardsInflictsDamageThenReturnsInsteadOfTheDraw() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance flare = d.setCard("Meteor Flare", 0), a = d.hand("Celtic Guardian", 0), b = d.hand("Mystical Elf", 0);
        d.activate(0, flare);
        pick(d, a, b);
        d.settle();
        assertEquals(6000, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, z(d, a));
        assertEquals(ZoneType.GRAVEYARD, z(d, flare));
        d.advanceTo(4, Phase.MAIN1);
        int hand = d.handSize(0);
        fire(d, flare);
        d.passAll();
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.HAND, z(d, flare));
        assertEquals(hand + 1, d.handSize(0), "récupérée à la place de la pioche");
    }

    @Test
    void meteorFlareNeedsMoreThan3000AndTwoCards() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance flare = d.setCard("Meteor Flare", 0);
        d.hand("Celtic Guardian", 0);
        assertFalse(d.canUse(0, flare), "une seule carte");
        d.hand("Mystical Elf", 0);
        assertTrue(d.canUse(0, flare));
        d.e.state().setLifePoints(1, 3000);
        assertFalse(d.canUse(0, flare));
    }

    // ------------------------------------------------------------------ Destruct Potion

    @Test
    void destructPotionDestroysMyMonsterForItsAttack() {
        RealDuel d = turn(3);
        CardInstance potion = d.setCard("Destruct Potion", 0), mine = d.monster("Gaia The Fierce Knight", 0), theirs = d.monster("Celtic Guardian", 1);
        assertFalse(d.offer(0, potion).orElseThrow().targetCandidates().contains(theirs.uid));
        d.activate(0, potion, mine);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, mine));
        assertEquals(10300, d.lp(0));
    }

    // ------------------------------------------------------------------ Widespread Dud

    @Test
    void widespreadDudTakesTheOtherMonsterWhenOneLeaves() {
        RealDuel d = turn(3);
        CardInstance dud = d.setCard("Widespread Dud", 0), mine = d.monster("Celtic Guardian", 0), foe = d.monster("Gaia The Fierce Knight", 1);
        d.activate(0, dud, mine, foe);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, z(d, dud));
        d.activate(0, d.hand("Tribute to the Doomed", 0), mine);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, dud));
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
    }

    @Test
    void widespreadDudDestroyedDestroysBothButNotAttackPositionTargetsOnly() {
        RealDuel d = turn(3);
        CardInstance dud = d.setCard("Widespread Dud", 0), mine = d.monster("Celtic Guardian", 0), foe = d.monster("Gaia The Fierce Knight", 1);
        CardInstance defending = d.monster("Mystical Elf", 1, DEF);
        assertFalse(d.offer(0, dud).orElseThrow().targetCandidates().contains(defending.uid), "Position d'Attaque seulement");
        d.activate(0, dud, mine, foe);
        d.settle();
        d.activate(0, d.hand("Mystical Space Typhoon", 0), now(d, dud));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, mine));
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, defending));
    }

    // ------------------------------------------------------------------ Inverse Universe

    @Test
    void inverseUniverseSwapsEffectMonstersOnly() {
        RealDuel d = turn(3);
        CardInstance universe = d.setCard("Inverse Universe", 0), cyber = d.monster("Cyber Dragon", 0), normal = d.monster("Celtic Guardian", 1);
        CardInstance hidden = d.monster("Sangan", 1, DOWN);
        d.activate(0, universe);
        d.settle();
        assertEquals(1600, d.atk(cyber));
        assertEquals(2100, d.e.effectiveDef(now(d, cyber)));
        assertEquals(1400, d.atk(normal), "monstre Normal inchangé");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1600, d.atk(cyber), "sans durée limite");
        assertEquals(DOWN, now(d, hidden).position());
    }

    // ------------------------------------------------------------------ Alchemist of Black Spells

    @Test
    void alchemistTurnsToDefenseAndPlacesASpellCounter() {
        RealDuel d = turn(3);
        CardInstance alchemist = d.monster("Alchemist of Black Spells", 0);
        assertFalse(d.canUse(0, alchemist), "aucune carte ne peut recevoir de compteur");
        CardInstance library = d.monster("Royal Magical Library", 0);
        d.activate(0, alchemist);
        d.settle();
        assertEquals(DEF, now(d, alchemist).position());
        assertTrue(d.e.viewFor(0).markersOf(library.uid).toString().contains("1"));
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.canUse(0, alchemist), "en Défense");
    }

    // ------------------------------------------------------------------ Earthbound Linewalker

    @Test
    void earthboundLinewalkerKeepsImmortalsAliveWithoutAFieldSpell() {
        RealDuel d = turn(3);
        d.monster("Earthbound Linewalker", 0);
        CardInstance aslla = d.monster("Earthbound Immortal Aslla piscu", 0);
        d.activate(0, d.setCard("Jar of Greed", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, aslla));
    }

    @Test
    void withoutLinewalkerTheImmortalDestroysItself() {
        RealDuel d = turn(3);
        CardInstance aslla = d.monster("Earthbound Immortal Aslla piscu", 0);
        d.activate(0, d.setCard("Jar of Greed", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, aslla));
    }

    // ------------------------------------------------------------------ Viser Des

    @Test
    void viserDesDestroysItsTargetOnTheThirdOwnStandby() {
        RealDuel d = turn(3);
        CardInstance viser = d.hand("Viser Des", 0), foe = d.monster("Gaia The Fierce Knight", 1);
        normal(d, 0, viser);
        fire(d, viser, foe);
        d.passAll();
        d.settle();
        d.advanceTo(4, Phase.MAIN1);                                        // le monstre visé attaque : Viser Des résiste
        d.toBattle(4);
        declare(d, 1, foe, now(d, viser));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, viser));
        d.advanceTo(7, Phase.MAIN1);                                        // 2e Standby (tours 5 et 7)
        assertEquals(ZoneType.MONSTER_ZONE, z(d, foe));
        d.advanceTo(9, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
    }

    @Test
    void viserDesStillDestroysWhenItIsGone() {
        RealDuel d = turn(3);
        CardInstance viser = d.hand("Viser Des", 0), foe = d.monster("Gaia The Fierce Knight", 1);
        normal(d, 0, viser);
        fire(d, viser, foe);
        d.passAll();
        d.activate(0, d.hand("Tribute to the Doomed", 0), now(d, viser));
        d.settle();
        d.advanceTo(9, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
    }

    // ------------------------------------------------------------------ Evil Blast

    @Test
    void evilBlastEquipsTheSpecialSummonedMonsterAndBurnsEachOpposingStandby() {
        RealDuel d = turn(2);
        CardInstance blast = d.setCard("Evil Blast", 0), cyber = d.hand("Cyber Dragon", 1);
        d.monster("Beaver Warrior", 0);
        d.ok(1, new Action.ProcedureSummon(cyber.uid, List.of(), Action.ANY_ZONE));
        d.untilOffered(0, blast);
        d.activate(0, blast);
        d.settle();
        assertEquals(2600, d.atk(cyber));
        int lp = d.lp(1);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(lp - 500, d.lp(1));
        d.activate(1, d.hand("Tribute to the Doomed", 1), now(d, cyber));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, blast), "l'Équipement part avec le monstre");
    }

    // ------------------------------------------------------------------ Skull Conductor

    @Test
    void skullConductorIsDestroyedAtTheEndOfTheBattlePhase() {
        RealDuel d = new RealDuel();
        d.toBattle(3);
        CardInstance conductor = d.monster("Skull Conductor", 0);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, conductor));
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, conductor));
    }

    @Test
    void skullConductorSummonsZombiesWhoseAttackAddsUpTo2000() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance conductor = d.hand("Skull Conductor", 0), tower = d.hand("Soul-Absorbing Bone Tower", 0), dragon = d.hand("Dragon Zombie", 0);
        CardInstance useless = d.hand("Armored Zombie", 0);
        d.activate(0, conductor);
        d.passAll();
        assertFalse(question(d).candidates().contains(useless.uid), "1500 sans partenaire");
        pick(d, tower);
        pick(d, dragon);
        while (d.decision() instanceof PendingDecision.SelectCards) option(d, 0);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, conductor));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, tower));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, dragon));
        assertEquals(ZoneType.HAND, z(d, useless));
    }

    @Test
    void skullConductorNeedsAValidCombination() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance conductor = d.hand("Skull Conductor", 0);
        d.hand("Armored Zombie", 0);
        assertFalse(d.canUse(0, conductor));
    }

    // ------------------------------------------------------------------ Transforming Sphere

    @Test
    void transformingSphereAbsorbsGainsAttackRestsAndReleases() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance sphere = d.monster("Transforming Sphere", 0), foe = d.monster("Gaia The Fierce Knight", 1, DEF);
        CardInstance attacked = d.monster("Celtic Guardian", 1, ATK);
        assertFalse(d.canUse(0, sphere), "aucune carte à défausser");
        CardInstance discard = d.hand("Mystical Elf", 0);
        assertFalse(d.offer(0, sphere).orElseThrow().targetCandidates().contains(attacked.uid), "Défense seulement");
        d.activate(0, sphere, foe);
        pick(d, discard);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, z(d, foe));
        assertEquals(ZoneType.GRAVEYARD, z(d, discard));
        assertEquals(2400, d.atk(sphere));
        d.toBattle(3);
        declare(d, 0, sphere, attacked);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(DEF, now(d, sphere).position());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, foe), "rendu pendant la End Phase");
        assertEquals(1, now(d, foe).controller());
        assertEquals(DEF, now(d, foe).position());
        assertEquals(100, d.atk(sphere));
    }

    // ------------------------------------------------------------------ Fairy Archer

    @Test
    void fairyArcherBurnsPerLightMonsterThenCannotAttack() {
        RealDuel d = turn(3);
        CardInstance archer = d.monster("Fairy Archer", 0), elf = d.monster("Mystical Elf", 0), second = d.monster("Fairy Archer", 0);
        d.monster("Gaia The Fierce Knight", 0);
        d.activate(0, archer);
        d.settle();
        assertEquals(8000 - 1200, d.lp(1));
        assertFalse(d.canUse(0, second), "une seule par tour");
        d.toBattle(3);
        assertFalse(tryDeclare(d, 0, archer, null));
        assertTrue(tryDeclare(d, 0, elf, null));
    }

    @Test
    void fairyArcherCannotActivateAfterAttacking() {
        RealDuel d = new RealDuel();
        CardInstance archer = d.monster("Fairy Archer", 0);
        d.toBattle(3);
        declare(d, 0, archer, null);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(Phase.MAIN2, d.e.state().phase());
        assertFalse(d.canUse(0, archer));
    }

    @Test
    void lifeforceHarmonizerDestroysTheArcherAndDeclaresIt() {
        RealDuel d = turn(3);
        CardInstance archer = d.monster("Fairy Archer", 0), harmonizer = d.hand("Lifeforce Harmonizer", 1);
        d.activate(0, archer);
        windowFor(d, 1);
        d.activate(1, harmonizer);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, archer));
        assertEquals(8000, d.lp(1));
    }

    // ------------------------------------------------------------------ Memory Crush King

    @Test
    void memoryCrushKingBanishesSynchrosOnADirectAttack() {
        RealDuel d = new RealDuel();
        CardInstance king = d.monster("Memory Crush King", 0);
        CardInstance dragon = d.grave("Stardust Dragon", 1), junk = d.grave("Junk Warrior", 1), other = d.grave("Celtic Guardian", 1);
        d.toBattle(3);
        declare(d, 0, king, null);
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, dragon));
        assertEquals(ZoneType.BANISHED, z(d, junk));
        assertEquals(ZoneType.GRAVEYARD, z(d, other));
        assertEquals(8000 - 2000 - 2000, d.lp(1));
    }

    @Test
    void memoryCrushKingNeedsADirectAttack() {
        RealDuel d = new RealDuel();
        CardInstance king = d.monster("Memory Crush King", 0), foe = d.monster("Beaver Warrior", 1);
        CardInstance dragon = d.grave("Stardust Dragon", 1);
        d.toBattle(3);
        declare(d, 0, king, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, dragon));
    }

    // ------------------------------------------------------------------ Ronintoadin

    @Test
    void ronintoadinReturnsByBanishingAFrogAndIsCalledDesFrogOnTheField() {
        RealDuel d = turn(3);
        CardInstance toad = d.grave("Ronintoadin", 0);
        assertFalse(d.canUse(0, toad), "aucune Grenouille");
        CardInstance frog = d.grave("Treeborn Frog", 0);
        d.activate(0, toad);
        pick(d, frog);
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, frog));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, toad));
        assertTrue(com.ygocraft.engine.effect.Filters.hasName(now(d, toad), "Des Frog"));
    }

    @Test
    void ronintoadinCannotBeASynchroMaterial() {
        RealDuel d = turn(3);
        d.monster("Junk Synchron", 0);
        d.monster("Ronintoadin", 0);
        CardInstance junk = extra(d, "Junk Warrior", 0);
        assertTrue(d.e.synchroOptions(0).stream().noneMatch(o -> o.toString().contains("" + junk.uid)));
    }

    // ------------------------------------------------------------------ Pyramid of Wonders

    private static CardInstance pyramid(RealDuel d) {
        CardInstance p = d.hand("Pyramid of Wonders", 0);
        d.activate(0, p);
        d.settle();
        return p;
    }

    @Test
    void pyramidOfWondersBoostsZombiesAndTakesTheBlow() {
        RealDuel d = turn(3);
        CardInstance p = pyramid(d), zombie = d.monster("Dragon Zombie", 0);
        d.monster("Celtic Guardian", 1);
        d.monster("Beaver Warrior", 1);
        assertEquals(2000, d.atk(zombie));
        CardInstance fodder = d.hand("Celtic Guardian", 0);
        d.activate(0, d.hand("Tribute to the Doomed", 0), zombie);
        pick(d, fodder);
        pick(d, now(d, p));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, zombie));
        assertEquals(ZoneType.GRAVEYARD, z(d, p));
    }

    @Test
    void pyramidOfWondersDoesNothingWhenSeveralCardsAreDestroyed() {
        RealDuel d = turn(3);
        CardInstance p = pyramid(d), zombie = d.monster("Dragon Zombie", 0), other = d.monster("Celtic Guardian", 1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, zombie));
        assertEquals(ZoneType.GRAVEYARD, z(d, other));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, z(d, p));
    }

    // ------------------------------------------------------------------ The Fountain in the Sky

    @Test
    void fountainInTheSkyBanishesTheFallenLightMonsterForLife() {
        RealDuel d = new RealDuel();
        CardInstance fountain = d.hand("The Fountain in the Sky", 0), elf = d.monster("Mystical Elf", 0), foe = d.monster("Gaia The Fierce Knight", 1);
        d.activate(0, fountain);
        d.settle();
        d.toBattle(2);
        declare(d, 1, foe, elf);
        fire(d, fountain);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, elf));
        assertEquals(8000 - 1500 + 800, d.lp(0));
    }

    // ------------------------------------------------------------------ Leeching the Light

    @Test
    void leechingTheLightAddsTheAttackToAttackPositionMonsters() {
        RealDuel d = turn(3);
        CardInstance spell = d.hand("Leeching the Light", 0), mine = d.monster("Celtic Guardian", 0), guard = d.monster("Gaia The Fierce Knight", 0, DEF);
        CardInstance light = d.monster("Cyber Dragon", 1), dark = d.monster("Summoned Skull", 1);
        assertFalse(d.offer(0, spell).orElseThrow().targetCandidates().contains(dark.uid), "LUMIÈRE seulement");
        d.activate(0, spell, light);
        d.settle();
        assertEquals(3500, d.atk(mine));
        assertEquals(2300, d.atk(guard));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1400, d.atk(mine));
    }

    // ------------------------------------------------------------------ Power Frame

    @Test
    void powerFrameNegatesTheAttackAndEquipsTheDifference() {
        RealDuel d = new RealDuel();
        CardInstance frame = d.setCard("Power Frame", 0), mine = d.monster("Celtic Guardian", 0), foe = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(2);
        declare(d, 1, foe, mine);
        windowFor(d, 0);
        d.activate(0, frame, mine);
        d.settle();
        assertEquals(2300, d.atk(mine));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, mine));
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, z(d, frame));
    }

    @Test
    void powerFrameNeedsAStrongerAttacker() {
        RealDuel d = new RealDuel();
        CardInstance frame = d.setCard("Power Frame", 0), mine = d.monster("Gaia The Fierce Knight", 0), foe = d.monster("Celtic Guardian", 1);
        d.toBattle(2);
        declare(d, 1, foe, mine);
        assertFalse(d.canUse(0, frame));
    }

    // ------------------------------------------------------------------ Assault Spirits

    @Test
    void assaultSpiritsPumpsTheAttackingMonsterDuringTheDamageStep() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance spirits = d.setCard("Assault Spirits", 0), mine = d.monster("Celtic Guardian", 0), foe = d.monster("Gaia The Fierce Knight", 1);
        CardInstance small = d.hand("Sangan", 0), big = d.hand("Summoned Skull", 0);
        d.activate(0, spirits, mine);
        d.settle();
        assertFalse(d.canUse(0, spirits), "hors de la Damage Step");
        d.toBattle(3);
        declare(d, 0, mine, foe);
        for (int i = 0; i < 6 && !d.canUse(0, spirits); i++) {
            var w = assertInstanceOf(PendingDecision.RespondWindow.class, d.decision());
            d.ok(w.player(), new Action.Pass());
        }
        d.activate(0, spirits);
        if (d.decision() instanceof PendingDecision.SelectCards s) {
            assertFalse(s.candidates().contains(big.uid), "1000 ATK au plus");
            d.ok(0, new Action.Select(List.of(small.uid)));
        }
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, small));
        assertEquals(2400, d.atk(mine));
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
        assertEquals(7900, d.lp(1));
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void ogreKeepsZeroStatsIfTheFirstAttackerIsGoneAndProtectionEndsWithTheTurn() {
        RealDuel d = new RealDuel();
        CardInstance ogre = d.hand("Ogre of the Scarlet Sorrow", 0);
        CardInstance first = d.monster("Gaia The Fierce Knight", 1), second = d.monster("Celtic Guardian", 1);
        CardInstance tribute = d.setCard("Destruct Potion", 1);
        d.toBattle(2);
        declare(d, 1, first, null);
        d.settle();
        d.activate(1, tribute, first);
        d.settle();
        declare(d, 1, second, null);
        fire(d, ogre);
        d.passAll();
        option(d, 0);
        d.settle();
        assertEquals(0, d.atk(ogre));
        d.advanceTo(3, Phase.MAIN1);
        CardInstance mine = d.monster("Mystical Elf", 0);
        d.toBattle(4);
        assertTrue(tryDeclare(d, 1, second, mine), "le tour suivant, les autres monstres sont attaquables");
    }

    @Test
    void fountainOnlyTakesMyLightMonsters() {
        RealDuel d = new RealDuel();
        CardInstance fountain = d.hand("The Fountain in the Sky", 0), dark = d.monster("Sangan", 0);
        CardInstance foe = d.monster("Gaia The Fierce Knight", 1);
        d.activate(0, fountain);
        d.settle();
        d.toBattle(2);
        declare(d, 1, foe, dark);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, dark));
        d.advanceTo(3, Phase.MAIN1);
        CardInstance knight = d.monster("Gaia The Fierce Knight", 0), theirs = d.monster("Mystical Elf", 1);
        d.toBattle(3);
        declare(d, 0, knight, theirs);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, theirs), "monstre LUMIÈRE adverse : rien");
    }

    @Test
    void pyramidNeedsExactlyOneZombie() {
        RealDuel d = turn(3);
        CardInstance p = pyramid(d), zombie = d.monster("Dragon Zombie", 0);
        d.monster("Armored Zombie", 0);
        CardInstance fodder = d.hand("Celtic Guardian", 0);
        d.activate(0, d.hand("Tribute to the Doomed", 0), zombie);
        pick(d, fodder);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, zombie));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, z(d, p));
    }

    @Test
    void assaultSpiritsOnlyOncePerTurnAndOnlyForTheEquippedAttacker() {
        RealDuel d = turn(3);
        CardInstance spirits = d.setCard("Assault Spirits", 0), mine = d.monster("Celtic Guardian", 0), other = d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster("Mystical Elf", 1, DEF);
        d.hand("Sangan", 0);
        d.activate(0, spirits, mine);
        d.settle();
        d.toBattle(3);
        declare(d, 0, other, foe);
        for (int i = 0; i < 6 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(0, spirits), "attaquant non équipé");
            d.ok(w.player(), new Action.Pass());
        }
    }

    // ------------------------------------------------------------------ fuzz

    private static void fuzz(int duels, long seed, boolean tag) {
        String[] cards = {"Scrubbed Raid", "Ogre of the Scarlet Sorrow", "Battle Fader", "Power Supplier", "Magic Hole Golem", "Power Invader",
                "Sword Master", "Black Potan", "Pot of Benevolence", "Changing Destiny", "Fiendish Chain", "Nature's Reflection", "Meteor Flare",
                "Destruct Potion", "Widespread Dud", "Inverse Universe", "Alchemist of Black Spells", "Earthbound Linewalker", "Viser Des",
                "Evil Blast", "Skull Conductor", "Transforming Sphere", "Fairy Archer", "Memory Crush King", "Ronintoadin", "Pyramid of Wonders",
                "The Fountain in the Sky", "Leeching the Light", "Power Frame", "Assault Spirits"};
        String[] support = {"Celtic Guardian", "Mystical Elf", "Dragon Zombie", "Treeborn Frog", "Junk Synchron", "Royal Magical Library",
                "Dark Hole", "Ookazi", "Mystical Space Typhoon", "Cyber Dragon"};
        List<Long> pool = java.util.Arrays.stream(cards).map(n -> RealDuel.card(n).id()).toList();
        List<Long> other = java.util.Arrays.stream(support).map(n -> RealDuel.card(n).id()).toList();
        List<Long> extra = List.of(RealDuel.card("Junk Warrior").id(), RealDuel.card("Stardust Dragon").id());
        FocusFuzzTest.run(duels, seed, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) {
                List<Long> from = rng.nextInt(4) == 0 ? other : pool;
                long id = from.get(rng.nextInt(from.size()));
                if (ids.stream().filter(x -> x == id).count() < 3) ids.add(id);
            }
            return new DuelDeck(ids, extra);
        }, tag);
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() { fuzz(120, 1_010_001, false); }

    @Test
    void randomTagDuelsWithTheseCardsNeverBreakTheEngine() { fuzz(30, 1_020_001, true); }
}
