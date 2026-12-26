package com.ygocraft.core;

import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.AbyrFTest.use;
import static com.ygocraft.core.OrcsEKit.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Cosmo Blazer et Zexal Collection Tin, lot F : les cartes une par une. */
class CblzFTest {

    // ------------------------------------------------------------------ Dododo Bot

    @Test
    void botCanBeSetButNotNormalSummoned() {
        RealDuel d = main();
        CardInstance bot = d.hand("Dododo Bot", 0);
        assertFalse(tryNormal(d, 0, bot));
        d.ok(0, new Action.SetMonster(bot.uid, java.util.List.of()));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bot));
    }

    @Test
    void botIgnoresCardsWhileItAttacks() {
        RealDuel d = turn(2);
        CardInstance bot = d.monster("Dododo Bot", 1), force = d.setCard("Mirror Force", 0);
        d.e.state().moveCard(bot, ZoneType.MONSTER_ZONE, 1, 0);
        attack(d, bot, null);
        d.windowFor(0);
        d.activate(0, force);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bot));
        assertEquals(6200, d.lp(0));
    }

    // ------------------------------------------------------------------ Gogogo Ghost

    @Test
    void ghostRevivesGogogoGolemAndTurnsToDefense() {
        RealDuel d = main();
        CardInstance ghost = d.grave("Gogogo Ghost", 0), golem = d.grave("Gogogo Golem", 0), reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, ghost);
        d.passAll();
        fire(d, ghost, golem);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, golem));
        assertFalse(now(d, golem).position().isAttack());
        assertFalse(now(d, ghost).position().isAttack());
    }

    // ------------------------------------------------------------------ Bacon Saver

    @Test
    void baconSaverNegatesAnAttackFromTheGraveOncePerDuel() {
        RealDuel d = turn(2);
        CardInstance bacon = d.grave("Bacon Saver", 0), second = d.grave("Bacon Saver", 0), foe = d.monster("Gene-Warped Warwolf", 1);
        d.assertNeverOffered(0, bacon);
        attack(d, foe, null);
        d.windowFor(0);
        d.activate(0, bacon);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.BANISHED, zone(d, bacon));
        d.advanceTo(4, Phase.MAIN1);
        attack(d, foe, null);
        d.windowFor(0);
        assertFalse(d.canUse(0, second), "une seule fois par Duel");
    }

    // ------------------------------------------------------------------ Gagaga Clerk

    @Test
    void clerkNeedsAnotherGagaga() {
        RealDuel d = main();
        CardInstance clerk = d.hand("Gagaga Clerk", 0);
        d.monster("Gagaga Clerk", 0);
        assertFalse(tryProcedure(d, 0, clerk), "un autre Clerk ne suffit pas");
        d.monster("Gagaga Girl", 0);
        procedure(d, 0, clerk);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, clerk));
    }

    // ------------------------------------------------------------------ Garbage Ogre

    @Test
    void ogreSearchesGarbageLordFromTheHandOnly() {
        RealDuel d = main();
        CardInstance ogre = d.hand("Garbage Ogre", 0), lord = onDeck(d, "Garbage Lord", 0), second = d.hand("Garbage Ogre", 0);
        d.activate(0, ogre);
        d.passThenPick(lord);
        assertEquals(ZoneType.HAND, zone(d, lord));
        assertEquals(ZoneType.GRAVEYARD, zone(d, ogre));
        assertFalse(d.canUse(0, second), "une fois par tour");
        assertFalse(d.canUse(0, ogre));
    }

    // ------------------------------------------------------------------ Orbital 7

    @Test
    void orbitalGetsACounterOnFlipThenBecomes2000AndIsSentAtTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance orbital = d.monster("Orbital 7", 0, DOWN);
        d.ok(0, new Action.FlipSummon(orbital.uid));
        d.settle();
        d.activate(0, orbital, "overdrive");
        d.settle();
        assertEquals(2000, d.atk(orbital));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(orbital.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, orbital));
    }

    @Test
    void orbitalWithoutCounterOnlyRecoversAPhotonMonster() {
        RealDuel d = main();
        CardInstance orbital = d.monster("Orbital 7", 0), photon = d.grave("Photon Crusher", 0), other = d.grave("Beaver Warrior", 0);
        assertTrue(d.offer(0, orbital, "overdrive").isEmpty());
        var offer = d.offer(0, orbital, "deliver").orElseThrow();
        assertFalse(offer.targetCandidates().contains(other.uid));
        d.activate(0, orbital, "deliver", photon);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, photon));
        assertEquals(ZoneType.GRAVEYARD, zone(d, orbital));
    }

    // ------------------------------------------------------------------ Diamond Dire Wolf

    @Test
    void direWolfDestroysOneOfYourBeastsAndOneOtherCard() {
        RealDuel d = main();
        CardInstance wolf = xyz(d, "Diamond Dire Wolf", 0, 2), trap = d.setCard("Mirror Force", 1), foe = d.monster("Gogogo Giant", 1);
        var offer = d.offer(0, wolf).orElseThrow();
        assertTrue(offer.targetCandidates().contains(wolf.uid), "le Loup est une Bête");
        d.activate(0, wolf, wolf, trap);
        use(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, wolf));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
    }

    // ------------------------------------------------------------------ Zerozerock

    @Test
    void zerozerockProtectsAttackPositionZeroAtkMonstersAndTheDirectAttack() {
        RealDuel d = turn(2);
        field(d, "Zerozerock", 0);
        CardInstance zero = d.monster("Photon Satellite", 0), foe = d.monster("Gogogo Giant", 1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, zero.uid)).accepted());
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT)).accepted());
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        d.ok(1, new Action.DeclareAttack(foe.uid, beaver.uid));
    }

    // ------------------------------------------------------------------ Gagagadraw

    @Test
    void gagagadrawBanishesThreeGagagaAndDrawsTwo() {
        RealDuel d = main();
        CardInstance draw = d.hand("Gagagadraw", 0), a = d.grave("Gagaga Girl", 0), b = d.grave("Gagaga Magician", 0);
        assertFalse(d.canUse(0, draw), "seulement deux");
        CardInstance c = d.grave("Gagaga Clerk", 0);
        int hand = d.handSize(0);
        d.activate(0, draw);
        d.passThenPick(a, b, c);
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, c));
        assertEquals(hand + 1, d.handSize(0));
    }

    // ------------------------------------------------------------------ Goblin Circus

    @Test
    void goblinCircusMovesTheBottomCardAtYourEndPhase() {
        RealDuel d = main();
        field(d, "Goblin Circus", 0);
        CardInstance bottom = d.deck("Gogogo Giant", 0);
        d.ok(0, new Action.NextPhase());
        for (int i = 0; i < 40 && !(d.decision() instanceof PendingDecision.SelectCards); i++) {
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(0, new Action.NextPhase());
            else d.settleOneForTest();
        }
        option(d, 0);
        d.passAll();
        assertEquals("Gogogo Giant", d.e.state().player(0).deck().getFirst().data.name());
    }

    // ------------------------------------------------------------------ Dododo Warrior

    @Test
    void dododoWarriorSummonedWithoutTributeHas1800Original() {
        RealDuel d = main();
        CardInstance w = d.hand("Dododo Warrior", 0);
        normal(d, 0, w);
        d.settle();
        assertEquals(1800, d.atk(w));
    }

    @Test
    void dododoWarriorWithTributeKeeps2300() {
        RealDuel d = main();
        CardInstance w = d.hand("Dododo Warrior", 0);
        normal(d, 0, w, d.monster("Beaver Warrior", 0));
        d.settle();
        assertEquals(2300, d.atk(w));
    }

    @Test
    void dododoWarriorSilencesTheOpposingGraveDuringItsAttack() {
        RealDuel d = turn(3);
        CardInstance w = d.monster("Dododo Warrior", 0), sangan = d.monster("Sangan", 1);
        int hand = d.handSize(1);
        attack(d, w, sangan);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sangan));
        assertEquals(hand, d.handSize(1), "la recherche de Sangan est annulée");
    }

    // ------------------------------------------------------------------ Gagagaback

    @Test
    void gagagabackRevivesEverythingDestroyedByBattleAndHurts() {
        RealDuel d = turn(2);
        CardInstance girl = d.monster("Gagaga Girl", 0), back = d.setCard("Gagagaback", 0), foe = d.monster("Gogogo Giant", 1);
        attack(d, foe, girl);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, girl));
        int lp = d.lp(0);
        d.untilOffered(0, back);
        d.activate(0, back);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, girl));
        assertFalse(now(d, girl).position().isAttack());
        assertEquals(lp - 600, d.lp(0));
    }

    @Test
    void gagagabackNeedsADestroyedGagaga() {
        RealDuel d = turn(2);
        CardInstance beaver = d.monster("Beaver Warrior", 0), back = d.setCard("Gagagaback", 0);
        attack(d, d.monster("Gogogo Giant", 1), beaver);
        d.settle();
        assertFalse(d.canUse(0, back));
    }

    // ------------------------------------------------------------------ Gagagashield

    @Test
    void gagagashieldSavesItsSpellcasterTwicePerTurn() {
        RealDuel d = main();
        CardInstance girl = d.monster("Gagaga Girl", 0), shield = d.setCard("Gagagashield", 0);
        d.activate(0, shield, girl);
        d.passAll();
        assertEquals(girl.uid, now(d, shield).equippedToUid());
        for (int i = 0; i < 2; i++) {
            d.activate(0, d.hand("Dark Hole", 0));
            d.passAll();
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, girl), "protection " + (i + 1));
        }
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, girl));
        assertEquals(ZoneType.GRAVEYARD, zone(d, shield));
    }

    @Test
    void gagagashieldCountsBattleAndEffectsTogether() {
        RealDuel d = turn(2);
        CardInstance girl = d.monster("Gagaga Girl", 0), shield = d.setCard("Gagagashield", 0);
        attack(d, d.monster("Gogogo Giant", 1), girl);
        d.windowFor(0);
        d.activate(0, shield, girl);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, girl), "1re protection : le combat");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, shield));
    }

    // ------------------------------------------------------------------ Photon Pirate

    @Test
    void photonPirateGainsAtMostTwicePerTurnAcrossCopies() {
        RealDuel d = main();
        CardInstance a = d.monster("Photon Pirate", 0), b = d.monster("Photon Pirate", 0);
        for (int i = 0; i < 3; i++) d.grave("Photon Crusher", 0);
        d.activate(0, a);
        d.settle();
        d.activate(0, a);
        d.settle();
        assertEquals(3000, d.atk(a));
        assertFalse(d.canUse(0, a));
        assertFalse(d.canUse(0, b));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1000, d.atk(a));
    }

    // ------------------------------------------------------------------ Photon Satellite

    @Test
    void satelliteSetsBothLevelsToTheSum() {
        RealDuel d = main();
        CardInstance sat = d.monster("Photon Satellite", 0), crusher = d.monster("Photon Crusher", 0), beaver = d.monster("Beaver Warrior", 0);
        var offer = d.offer(0, sat).orElseThrow();
        assertFalse(offer.targetCandidates().contains(beaver.uid));
        d.activate(0, sat, crusher);
        d.settle();
        assertEquals(5, d.e.effectiveLevel(now(d, sat)));
        assertEquals(5, d.e.effectiveLevel(now(d, crusher)));
    }

    // ------------------------------------------------------------------ Photon Slasher

    @Test
    void slasherComesInDefenseWhenAnXyzIsFaceUpAnywhere() {
        RealDuel d = main();
        CardInstance slasher = d.hand("Photon Slasher", 0);
        assertFalse(tryProcedure(d, 0, slasher));
        xyz(d, "Number 39: Utopia", 1, 1);
        procedure(d, 0, slasher);
        d.settle();
        assertFalse(now(d, slasher).position().isAttack());
        assertTrue(now(d, slasher).isFaceUp());
    }

    // ------------------------------------------------------------------ Kuriphoton

    @Test
    void kuriphotonStopsAllDamageThisTurn() {
        RealDuel d = turn(2);
        CardInstance kuri = d.hand("Kuriphoton", 0), foe = d.monster("Gogogo Giant", 1);
        attack(d, foe, null);
        d.windowFor(0);
        d.activate(0, kuri, "shell");
        d.settle();
        assertEquals(6000, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, kuri));
    }

    @Test
    void kuriphotonComesBackByTradingAPhotonFromTheHand() {
        RealDuel d = main();
        CardInstance kuri = d.grave("Kuriphoton", 0);
        assertFalse(d.canUse(0, kuri), "aucun Photon en main");
        CardInstance other = d.hand("Kuriphoton", 0);
        assertFalse(d.canUse(0, kuri), "Kuriphoton exclu");
        CardInstance crusher = d.hand("Photon Crusher", 0);
        d.activate(0, kuri, "grave_fetch");
        d.passThenPick(crusher);
        assertEquals(ZoneType.HAND, zone(d, kuri));
        assertEquals(ZoneType.GRAVEYARD, zone(d, crusher));
        assertEquals(ZoneType.HAND, zone(d, other));
    }

    // ------------------------------------------------------------------ Dimension Wanderer

    @Test
    void wandererBurnsWhenGalaxyEyesBanishes() {
        RealDuel d = turn(3);
        CardInstance wanderer = d.hand("Dimension Wanderer", 0), dragon = d.monster("Galaxy-Eyes Photon Dragon", 0);
        CardInstance foe = d.monster("Gogogo Giant", 1);
        attack(d, dragon, foe);
        d.windowFor(0);
        d.activate(0, dragon, foe);
        d.passAll();
        fire(d, wanderer);
        d.settle();
        assertEquals(5000, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wanderer));
    }

    @Test
    void wandererIgnoresOtherBanishes() {
        RealDuel d = main();
        CardInstance wanderer = d.hand("Dimension Wanderer", 0), pirate = d.monster("Photon Pirate", 0);
        d.grave("Photon Crusher", 0);
        d.activate(0, pirate);
        d.settle();
        assertEquals(8000, d.lp(1));
        assertEquals(ZoneType.HAND, zone(d, wanderer));
    }

    // ------------------------------------------------------------------ Galaxy Wizard

    @Test
    void wizardRaisesItsLevelThenSearchesAGalaxyCard() {
        RealDuel d = main();
        CardInstance wiz = d.monster("Galaxy Wizard", 0), wave = onDeck(d, "Galaxy Wave", 0), twin = onDeck(d, "Galaxy Wizard", 0);
        d.activate(0, wiz, "ascend");
        d.settle();
        assertEquals(8, d.e.effectiveLevel(now(d, wiz)));
        d.activate(0, wiz, "seek");
        d.passThenPick(wave);
        assertEquals(ZoneType.HAND, zone(d, wave));
        assertEquals(ZoneType.DECK, zone(d, twin));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wiz));
    }

    // ------------------------------------------------------------------ Galaxy Knight

    @Test
    void knightWithoutTributeLoses1000AndRevivesGalaxyEyes() {
        RealDuel d = main();
        CardInstance knight = d.hand("Galaxy Knight", 0), dragon = d.grave("Galaxy-Eyes Photon Dragon", 0);
        assertFalse(tryNormal(d, 0, knight));
        d.monster("Photon Crusher", 0);
        normal(d, 0, knight);
        fire(d, knight, dragon);
        d.settle();
        assertEquals(1800, d.atk(knight));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertFalse(now(d, dragon).position().isAttack());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(2800, d.atk(knight));
    }

    @Test
    void knightStillLosesAtkWithoutADragonAndNotWhenTributeSummoned() {
        RealDuel d = main();
        CardInstance knight = d.hand("Galaxy Knight", 0);
        d.monster("Photon Crusher", 0);
        normal(d, 0, knight);
        d.settle();
        assertEquals(1800, d.atk(knight));
        RealDuel t = main();
        CardInstance second = t.hand("Galaxy Knight", 0);
        normal(t, 0, second, t.monster("Beaver Warrior", 0), t.monster("Beaver Warrior", 0));
        t.settle();
        assertEquals(2800, t.atk(second));
    }

    // ------------------------------------------------------------------ Accellight

    @Test
    void accellightSummonsFromTheDeckAndForbidsNormalSummon() {
        RealDuel d = main();
        CardInstance acc = d.hand("Accellight", 0), crusher = onDeck(d, "Photon Crusher", 0), big = onDeck(d, "Galaxy Knight", 0);
        d.activate(0, acc);
        d.passAll();
        pick(d, crusher);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, crusher));
        assertEquals(ZoneType.DECK, zone(d, big));
        CardInstance beaverNo = d.hand("Beaver Warrior", 0);
        for (String key : new String[]{DuelView.Marker.NO_SUMMON_BUTTON, DuelView.Marker.NO_SET_BUTTON})
            assertTrue(d.e.viewFor(0).markersOf(beaverNo.uid).stream().anyMatch(m -> m.key().equals(key)), key);
        assertFalse(tryNormal(d, 0, d.hand("Beaver Warrior", 0)));
        assertFalse(d.submit(0, new Action.SetMonster(d.hand("Beaver Warrior", 0).uid, java.util.List.of())).accepted());
    }

    @Test
    void accellightNeedsAnEmptyFieldAndNoNormalSummonYet() {
        RealDuel d = main();
        onDeck(d, "Photon Crusher", 0);
        CardInstance acc = d.hand("Accellight", 0), beaver = d.hand("Beaver Warrior", 0);
        normal(d, 0, beaver);
        d.settle();
        d.e.state().moveCard(now(d, beaver), ZoneType.GRAVEYARD, 0, -1);
        assertFalse(d.canUse(0, acc));
    }

    // ------------------------------------------------------------------ Galaxy Expedition

    @Test
    void expeditionSummonsAnotherBigPhotonInDefense() {
        RealDuel d = main();
        CardInstance exp = d.hand("Galaxy Expedition", 0), knight = onDeck(d, "Galaxy Knight", 0);
        d.monster("Photon Crusher", 0);
        assertFalse(d.canUse(0, exp), "Niveau 4 : trop petit");
        d.monster("Photon Slasher", 0);
        d.activate(0, exp);
        d.passThenPick(knight);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, knight));
        assertFalse(now(d, knight).position().isAttack());
    }

    // ------------------------------------------------------------------ Galaxy Zero

    @Test
    void galaxyZeroEquipsAFrozenMonsterAndDropsItsAtkWhenItLeaves() {
        RealDuel d = turn(3);
        CardInstance zero = d.hand("Galaxy Zero", 0), crusher = d.grave("Photon Crusher", 0);
        d.activate(0, zero, crusher);
        d.passAll();
        assertEquals(crusher.uid, now(d, zero).equippedToUid());
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(crusher.uid, Action.DeclareAttack.DIRECT)).accepted());
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, now(d, zero));
        d.settle();
        assertEquals(0, d.atk(crusher));
    }

    @Test
    void galaxyZeroCanBeDestroyedInsteadDuringTheBattlePhase() {
        RealDuel d = turn(3);
        CardInstance zero = d.hand("Galaxy Zero", 0), crusher = d.grave("Photon Crusher", 0);
        d.activate(0, zero, crusher);
        d.passAll();
        d.toBattle(3);
        CardInstance foe = d.monster("Galaxy-Eyes Photon Dragon", 1);
        d.ok(1 - 1, new Action.NextPhase());
        d.advanceTo(4, Phase.MAIN1);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(foe.uid, crusher.uid));
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        pick(d, now(d, zero));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, crusher), "la carte est détruite à sa place");
        assertEquals(ZoneType.GRAVEYARD, zone(d, zero));
    }
}
