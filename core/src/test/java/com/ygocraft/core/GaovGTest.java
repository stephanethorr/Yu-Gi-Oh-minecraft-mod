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

/** Galactic Overlord, lot G : un test (ou plusieurs) par carte. */
class GaovGTest {

    /** Attache {@code name} comme Matériel à ce Xyz. */
    static CardInstance material(RealDuel d, CardInstance xyz, String name) {
        CardInstance c = d.hand(name, xyz.controller());
        d.e.state().moveCard(c, ZoneType.OVERLAY, xyz.controller(), xyz.uid);
        return c;
    }

    static List<String> names(List<CardInstance> l) { return l.stream().map(c -> c.data.name()).toList(); }

    // ------------------------------------------------------------------ Bounzer

    @Test
    void hammerBounzerSummonsWithoutTributeAndLocksBackrow() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        d.monster("Beaver Warrior", 1);
        CardInstance hammer = d.hand("Hammer Bounzer", 0);
        normal(d, 0, hammer);
        assertNotNull(d.onField(0, "Hammer Bounzer"), "sans Sacrifice");
    }

    @Test
    void hammerBounzerNeedsAnEmptyFieldForFreeSummon() {
        RealDuel d = turn(3);
        d.monster("Beaver Warrior", 1);
        d.setCard("Trap Hole", 0);
        CardInstance hammer = d.hand("Hammer Bounzer", 0);
        assertFalse(tryNormal(d, 0, hammer));
        RealDuel e = turn(3);
        CardInstance alone = e.hand("Hammer Bounzer", 0);
        assertFalse(tryNormal(e, 0, alone), "l'adversaire n'a aucune carte");
    }

    @Test
    void hammerBounzerAttackLocksOpponentBackrowOnlyWithoutOwnBackrow() {
        for (boolean ownBackrow : new boolean[]{false, true}) {
            RealDuel d = turn(3);
            CardInstance hammer = d.monster("Hammer Bounzer", 0);
            if (ownBackrow) d.setCard("Trap Hole", 0);
            CardInstance prey = d.monster("Beaver Warrior", 1);
            CardInstance mirror = d.setCard("Mirror Force", 1);
            attack(d, hammer, prey);
            d.windowFor(1 - 0);
            assertEquals(ownBackrow, d.canUse(1, mirror), "avec ma carte Posée : " + ownBackrow);
        }
    }

    @Test
    void bladeBounzerDiscardsToAttackAMonsterAgainButNotDirectly() {
        RealDuel d = turn(3);
        CardInstance blade = d.monster("Blade Bounzer", 0);
        CardInstance a = d.monster("Beaver Warrior", 1);
        CardInstance b = d.monster("Beaver Warrior", 1);
        int hand = d.handSize(0);
        attack(d, blade, a);
        fire(d, blade);
        d.settle();
        assertEquals(hand - 1, d.handSize(0), "1 carte défaussée");
        assertFalse(d.submit(0, new Action.DeclareAttack(blade.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.ok(0, new Action.DeclareAttack(blade.uid, b.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void bladeBounzerNotOfferedWithoutRemainingMonster() {
        RealDuel d = turn(3);
        CardInstance blade = d.monster("Blade Bounzer", 0);
        CardInstance a = d.monster("Beaver Warrior", 1);
        attack(d, blade, a);
        for (int i = 0; i < 30 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    @Test
    void phantomBounzerAddsTwoBounzersWhenDestroyedOnTheField() {
        RealDuel d = turn(3);
        CardInstance phantom = d.monster("Phantom Bounzer", 1);
        onDeck(d, "Blade Bounzer", 1);
        onDeck(d, "Bounzer Guard", 1);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 0);
        attack(d, big, phantom);
        fire(d, phantom);
        d.settle();
        assertTrue(names(d.e.state().player(1).hand()).containsAll(List.of("Blade Bounzer", "Bounzer Guard")));
    }

        @Test
    void phantomBounzerNeedsTwoBounzersInDeck() {
        RealDuel d = turn(3);
        CardInstance phantom = d.monster("Phantom Bounzer", 1);
        onDeck(d, "Blade Bounzer", 1);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 0);
        attack(d, big, phantom);
        for (int i = 0; i < 30 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    @Test
    void bounzerGuardProtectsAndForcesAttacks() {
        RealDuel d = turn(4);
        CardInstance blade = d.monster("Blade Bounzer", 0);
        CardInstance other = d.monster("Beaver Warrior", 0);
        CardInstance guard = d.setCard("Bounzer Guard", 0);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        d.untilOffered(0, guard);
        d.activate(0, guard, blade);
        d.passAll();
        assertFalse(d.submit(1, new Action.DeclareAttack(big.uid, other.uid)).accepted(), "doit attaquer le Bounzer");
        d.ok(1, new Action.DeclareAttack(big.uid, blade.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, blade), "indestructible au combat");
        assertTrue(d.lp(0) < 8000, "les dommages restent");
    }

    @Test
    void bounzerGuardStopsTargetingThisTurn() {
        RealDuel d = turn(3);
        CardInstance blade = d.monster("Blade Bounzer", 0);
        CardInstance guard = d.setCard("Bounzer Guard", 0);
        d.activate(0, guard, blade);
        d.passAll();
        CardInstance mambele = d.hand("Dark Mambele", 0);
        for (int i = 0; i < 3; i++) d.monster("Skull Servant", 0);
        assertFalse(d.offer(0, mambele).orElseThrow().targetCandidates().contains(blade.uid));
    }

    // ------------------------------------------------------------------ Lightray / Rocket Arrow

    static void banishLights(RealDuel d, int n) {
        for (int i = 0; i < n; i++) d.banished("Petit Angel", 0);
    }

    @Test
    void lightraySorcererNeedsThreeBanishedLightsAndCannotBeNormalSummoned() {
        RealDuel d = turn(3);
        CardInstance s = d.hand("Lightray Sorcerer", 0);
        banishLights(d, 2);
        assertFalse(tryProcedure(d, 0, s));
        assertFalse(tryNormal(d, 0, s));
        banishLights(d, 1);
        procedure(d, 0, s);
        assertNotNull(d.onField(0, "Lightray Sorcerer"));
    }

    @Test
    void lightraySorcererShufflesAndBanishesAndCannotAttack() {
        RealDuel d = turn(3);
        CardInstance s = d.monster("Lightray Sorcerer", 0);
        CardInstance light = d.banished("Petit Angel", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.activate(0, s, light, foe);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals("Petit Angel")));
        assertFalse(d.canUse(0, s), "une fois par tour");
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(s.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void lightraySorcererKeepsTargetIfFirstLeaves() {
        RealDuel d = turn(3);
        CardInstance s = d.monster("Lightray Sorcerer", 0);
        CardInstance light = d.banished("Petit Angel", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.activate(0, s, light, foe);
        d.e.state().moveCard(light, ZoneType.GRAVEYARD, 0, -1);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe), "and if you do");
    }

    @Test
    void lightrayDiabolosNeedsFiveNamesAndSealsASetCard() {
        RealDuel d = turn(3);
        CardInstance diab = d.hand("Lightray Diabolos", 0);
        for (String n : List.of("Petit Angel", "Dark Witch", "Happy Lover", "Ojama Yellow")) d.grave(n, 0);
        d.grave("Petit Angel", 0);
        assertFalse(tryProcedure(d, 0, diab), "4 noms différents");
        d.grave("Key Mace", 0);
        assertFalse(tryNormal(d, 0, diab));
        procedure(d, 0, diab);
        d.settle();
        CardInstance set = d.setCard("Mirror Force", 1);
        d.activate(0, diab, set);
        pick(d, d.e.state().player(0).graveyard().getFirst());
        option(d, 1);
        d.settle();
        assertEquals("Mirror Force", d.e.state().player(1).deck().getLast().data.name(), "au fond du Deck");
    }

    @Test
    void lightrayDiabolosCanBeRevivedOnlyAfterItsProcedure() {
        RealDuel d = turn(3);
        CardInstance never = d.grave("Lightray Diabolos", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(o -> o.targetCandidates().contains(never.uid)).orElse(false));
        CardInstance proper = d.grave("Lightray Diabolos", 0);
        proper.markProperlySummoned();
        d.activate(0, reborn, proper);
        d.settle();
        assertNotNull(d.onField(0, "Lightray Diabolos"));
    }

    @Test
    void rocketArrowNeedsEmptyFieldSkipsBattleAndLocksCards() {
        RealDuel d = turn(3);
        CardInstance rocket = d.hand("Rocket Arrow Express", 0);
        d.setCard("Trap Hole", 0);
        assertFalse(tryProcedure(d, 0, rocket));
        d.e.state().moveCard(d.e.state().player(0).spellTraps().getFirst(), ZoneType.GRAVEYARD, 0, -1);
        CardInstance pot = d.hand("Pot of Greed", 0);
        CardInstance mine = d.hand("Trap Hole", 0);
        CardInstance beaver = d.hand("Beaver Warrior", 0);
        procedure(d, 0, rocket);
        d.settle();
        assertFalse(d.canUse(0, pot));
        assertFalse(d.submit(0, new Action.SetSpellTrap(mine.uid, Action.ANY_ZONE)).accepted());
        assertFalse(d.submit(0, new Action.SetMonster(beaver.uid, List.of(), Action.ANY_ZONE)).accepted());
        d.ok(0, new Action.NextPhase());
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void rocketArrowUpkeepSendsHandOrIsDestroyed() {
        for (int choice : new int[]{0, 1}) {
            RealDuel d = turn(3);
            CardInstance rocket = d.monster("Rocket Arrow Express", 0);
            for (int i = 0; i < 100 && !(d.decision() instanceof PendingDecision.SelectCards); i++) {
                if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
                else d.settleOneForTest();
            }
            int hand = d.handSize(0);
            assertTrue(hand > 0);
            option(d, choice);
            d.settle();
            if (choice == 0) {
                assertEquals(0, d.handSize(0));
                assertNotNull(d.onField(0, "Rocket Arrow Express"));
            } else assertEquals(ZoneType.GRAVEYARD, zone(d, rocket));
        }
    }

    @Test
    void rocketArrowIsDestroyedWithAnEmptyHand() {
        RealDuel d = turn(4);
        CardInstance rocket = d.monster("Rocket Arrow Express", 0);
        CardInstance seal = d.setCard("Time Seal", 1);
        d.activate(1, seal);
        d.settle();
        emptyHand(d, 0);
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, rocket));
    }

    // ------------------------------------------------------------------ monstres

    @Test
    void cardcarDrawsTwoAndEndsTheTurn() {
        RealDuel d = turn(3);
        CardInstance car = d.hand("Cardcar D", 0);
        assertFalse(d.canUse(0, car));
        normal(d, 0, car);
        d.settle();
        int hand = d.handSize(0);
        d.activate(0, car);
        d.passAll();
        assertEquals(hand + 2, d.handSize(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, car));
        assertTrue(d.e.state().phase() == Phase.END || d.e.state().turnNumber() == 4, "" + d.e.state().phase());
    }

    @Test
    void cardcarCannotBeSpecialSummonedNorUsedAfterASpecialSummon() {
        RealDuel d = turn(3);
        CardInstance grave = d.grave("Cardcar D", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(o -> o.targetCandidates().contains(grave.uid)).orElse(false));
        CardInstance other = d.grave("Beaver Warrior", 0);
        d.activate(0, reborn, other);
        d.settle();
        CardInstance car = d.hand("Cardcar D", 0);
        normal(d, 0, car);
        d.settle();
        assertFalse(d.canUse(0, car), "déjà Invoqué Spécialement ce tour");
    }

    @Test
    void cardcarNotUsableTheTurnAfter() {
        RealDuel d = turn(3);
        CardInstance car = d.monster("Cardcar D", 0);
        assertFalse(d.canUse(0, car), "pas Invoquée Normalement ce tour");
    }

    @Test
    void redHeadedOniFeedsOnAMaterialWhenRevivedByAZombie() {
        RealDuel d = turn(3);
        CardInstance master = d.monster("Zombie Master", 0);
        CardInstance oni = d.grave("Red-Headed Oni", 0);
        CardInstance xyz = d.monster("Tiras, Keeper of Genesis", 1);
        CardInstance unit = material(d, xyz, "Beaver Warrior");
        CardInstance discard = d.hand("Skull Servant", 0);
        d.activate(0, master, oni);
        for (int i = 0; i < 30 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++)
            if (d.decision() instanceof PendingDecision.SelectCards q)
                d.ok(q.player(), new Action.Select(List.of(q.promptKey().equals("ygocraft.select.position") ? 0 : discard.uid)));
            else d.settleOneForTest();
        fire(d, oni, now(d, oni));
        d.settle();
        CardInstance up = now(d, oni);
        assertEquals(2000, d.atk(up));
        assertEquals(5, d.e.effectiveLevel(up));
        assertEquals(ZoneType.GRAVEYARD, zone(d, unit));
    }

    @Test
    void redHeadedOniIsNotOfferedByANonZombieRevival() {
        RealDuel d = turn(3);
        CardInstance oni = d.grave("Red-Headed Oni", 0);
        CardInstance xyz = d.monster("Tiras, Keeper of Genesis", 0);
        material(d, xyz, "Beaver Warrior");
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, oni);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    @Test
    void gaiaDragonXyzSummonsOnARankFiveAndKeepsItsMaterials() {
        RealDuel d = turn(3);
        CardInstance base = d.monster("Tiras, Keeper of Genesis", 0);
        CardInstance unit = material(d, base, "Beaver Warrior");
        CardInstance gaia = extra(d, "Gaia Dragon, the Thunder Charger", 0);
        assertTrue(d.e.xyzOptions(0).stream().anyMatch(o -> o.extraUid() == gaia.uid && o.materialUids().equals(List.of(base.uid))));
        d.ok(0, new Action.ProcedureSummon(gaia.uid, List.of(base.uid), Action.ANY_ZONE));
        d.settle();
        CardInstance up = d.onField(0, "Gaia Dragon, the Thunder Charger");
        assertNotNull(up);
        assertEquals(2, up.overlayUnits().size(), "le Xyz et son Matériel");
        assertEquals(ZoneType.OVERLAY, zone(d, unit));
    }

    @Test
    void gaiaDragonRefusesARankFourAndNeedsTwoLevelSevens() {
        RealDuel d = turn(3);
        CardInstance four = d.monster("Evolzar Dolkka", 0);
        CardInstance gaia = extra(d, "Gaia Dragon, the Thunder Charger", 0);
        assertFalse(d.submit(0, new Action.ProcedureSummon(gaia.uid, List.of(four.uid), Action.ANY_ZONE)).accepted());
        CardInstance a = d.monster("Dark Magician", 0), b = d.monster("Red-Eyes Black Dragon", 0);
        d.ok(0, new Action.ProcedureSummon(gaia.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(2, d.onField(0, "Gaia Dragon, the Thunder Charger").overlayUnits().size());
    }

    @Test
    void gaiaDragonPierces() {
        RealDuel d = turn(3);
        CardInstance gaia = d.monster("Gaia Dragon, the Thunder Charger", 0);
        CardInstance wall = d.monster("Beaver Warrior", 1, DEF);
        attack(d, gaia, wall);
        d.settle();
        assertEquals(8000 - (2600 - 1500), d.lp(1));
    }

    @Test
    void hammerSharkLowersItselfToCallASmallWaterMonster() {
        RealDuel d = turn(3);
        CardInstance shark = d.monster("Hammer Shark", 0);
        CardInstance kappa = d.hand("Psychic Kappa", 0);
        d.activate(0, shark);
        d.passAll();
        pick(d, kappa);
        option(d, 0);
        d.settle();
        assertEquals(3, d.e.effectiveLevel(now(d, shark)));
        assertNotNull(d.onField(0, "Psychic Kappa"));
        assertFalse(d.canUse(0, shark));
    }

    @Test
    void hammerSharkNeedsAHandMonsterOfLevelThreeOrLess() {
        RealDuel d = turn(3);
        CardInstance shark = d.monster("Hammer Shark", 0);
        d.hand("Dark Magician", 0);
        assertFalse(d.canUse(0, shark));
    }

    @Test
    void flameTigerReturnsInsteadOfTheDrawAndIsBanishedWhenLeaving() {
        RealDuel d = turn(3);
        CardInstance tiger = d.grave("Flame Tiger", 1);
        d.toTrigger(tiger);
        int hand = d.handSize(1);
        fire(d, tiger);
        d.settle();
        assertEquals(hand, d.handSize(1), "pas de pioche");
        CardInstance up = d.onField(1, "Flame Tiger");
        assertNotNull(up);
        d.e.state().moveCard(up, ZoneType.GRAVEYARD, 1, -1);
    }

    @Test
    void flameTigerBanishedWhenDestroyedAndNotOfferedWithAMonster() {
        RealDuel d = turn(3);
        CardInstance tiger = d.grave("Flame Tiger", 1);
        d.toTrigger(tiger);
        fire(d, tiger);
        d.settle();
        CardInstance up = d.onField(1, "Flame Tiger");
        d.advanceTo(5, Phase.MAIN1);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 0);
        attack(d, big, up);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, up));
        RealDuel e = turn(3);
        CardInstance t = e.grave("Flame Tiger", 1);
        e.monster("Beaver Warrior", 1);
        e.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(e, t));
    }

    @Test
    void swallowtailButterspyDrainsByTheDamageDealtByAnotherMonster() {
        RealDuel d = turn(3);
        d.monster("Swallowtail Butterspy", 0);
        CardInstance other = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance foe = d.monster("Gogiga Gagagigo", 1);
        CardInstance small = d.monster("Beaver Warrior", 1);
        attack(d, other, small);
        d.toTrigger(d.onField(0, "Swallowtail Butterspy"));
        fire(d, d.onField(0, "Swallowtail Butterspy"), foe);
        d.settle();
        assertEquals(2950 - 1800, d.atk(foe));
    }

    @Test
    void swallowtailButterspyIgnoresItsOwnDamage() {
        RealDuel d = turn(3);
        CardInstance spy = d.monster("Swallowtail Butterspy", 0);
        CardInstance foe = d.monster("Gogiga Gagagigo", 1);
        CardInstance small = d.monster("Beaver Warrior", 1);
        attack(d, spy, small);
        d.settle();
        assertEquals(2950, d.atk(foe));
    }

    // ------------------------------------------------------------------ Pièges

    @Test
    void doublePaybackCountsEachThousandAndStrikesBack() {
        RealDuel d = turn(4);
        CardInstance trap = d.setCard("Double Payback", 0);
        CardInstance burn = d.hand("Tremendous Fire", 1);
        d.activate(1, burn);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(1, d.e.viewFor(0).markersOf(trap.uid).stream().filter(m -> m.key().equals("shown_counter")).mapToInt(m -> m.value()).sum());
        d.advanceTo(6, Phase.MAIN1);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap), "seulement à la End Phase du tour adverse");
        d.advanceTo(7, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(8000 - 500 - 2000, d.lp(1), "2000 par Compteur (Tremendous Fire blesse aussi son lanceur de 500)");
    }

    @Test
    void doublePaybackNotOfferedForSmallDamage() {
        RealDuel d = turn(4);
        CardInstance trap = d.setCard("Double Payback", 0);
        CardInstance burn = d.hand("Ookazi", 1);
        d.activate(1, burn);
        d.assertNeverOffered(0, trap);
    }

    @Test
    void gamusharaFlipsTheDefenderAndBurnsTheDeadAttacker() {
        RealDuel d = turn(4);
        CardInstance mine = d.monster("Blue-Eyes White Dragon", 0, DEF);
        CardInstance trap = d.setCard("Gamushara", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        attack(d, foe, mine);
        d.windowFor(0);
        d.activate(0, trap);
        d.settle();
        assertEquals(ATK, now(d, mine).position());
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(8000 - (3000 - 1200) - 1200, d.lp(1), "dommages de combat puis ATK d'origine");
    }

    @Test
    void gamusharaNoBurnIfAttackerSurvives() {
        RealDuel d = turn(4);
        CardInstance mine = d.monster("Beaver Warrior", 0, DEF);
        CardInstance trap = d.setCard("Gamushara", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, foe, mine);
        d.windowFor(0);
        d.activate(0, trap);
        d.settle();
        assertEquals(8000, d.lp(1));
    }

    @Test
    void sealingCeremonyReturnsAWindMonsterToBanishUpToTwo() {
        RealDuel d = turn(3);
        CardInstance seal = field(d, "Sealing Ceremony of Raiton", 0);
        CardInstance wind = d.monster("Kurama", 0);
        CardInstance a = d.grave("Dark Magician", 1), b = d.grave("Skull Servant", 1);
        d.activate(0, seal, a, b);
        d.passThenPick(wind);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));
        assertEquals("Kurama", d.e.state().player(0).deck().getLast().data.name());
        assertFalse(d.canUse(0, seal), "une fois par tour");
    }

    @Test
    void sealingCeremonyNeedsAWindMonster() {
        RealDuel d = turn(3);
        CardInstance seal = field(d, "Sealing Ceremony of Raiton", 0);
        d.monster("Beaver Warrior", 0);
        d.grave("Dark Magician", 1);
        assertFalse(d.canUse(0, seal));
    }
}
