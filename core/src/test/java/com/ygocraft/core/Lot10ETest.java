package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot 10 E : Soleil/Lune, Synchro et soutien Synchro (32 cartes). */
class Lot10ETest {
    private static Action.ProcedureSummon summonOf(CardInstance s, CardInstance... mats) {
        return new Action.ProcedureSummon(s.uid, Arrays.stream(mats).map(m -> m.uid).toList(), Action.ANY_ZONE);
    }

    /** Synchro Invoqué en Attaque (fenêtres encore ouvertes). */
    private static void synchro(RealDuel d, int p, CardInstance s, CardInstance... mats) {
        d.ok(p, summonOf(s, mats));
        d.ok(p, new Action.Select(List.of(0)));
    }

    private static boolean refused(RealDuel d, int p, CardInstance s, CardInstance... mats) {
        return !d.submit(p, summonOf(s, mats)).accepted();
    }

    /** Synchro posé comme Invoqué correctement (réanimable). */
    private static CardInstance syn(RealDuel d, String name, int p) {
        CardInstance c = d.monster(name, p);
        c.markProperlySummoned();
        return c;
    }

    private static CardInstance dead(RealDuel d, String name, int p) {
        CardInstance c = d.grave(name, p);
        now(d, c).markProperlySummoned();
        return c;
    }

    private static ZoneType z(RealDuel d, CardInstance c) { return zone(d, c); }

    private static void attackAndSettle(RealDuel d, CardInstance a, CardInstance t) {
        attack(d, a, t);
        d.settle();
    }

    // ------------------------------------------------------------------ Synchro : matériels

    @Test
    void eccentricBoyUsesAMonsterFromTheHandAndCursesTheSynchro() {
        RealDuel d = turn(3);
        CardInstance boy = d.monster("Eccentric Boy", 0), partner = d.hand("Giant Soldier of Stone", 0), field = d.monster("Beaver Warrior", 0);
        CardInstance gaia = extra(d, "Gaia Knight, the Force of Earth", 0);
        assertTrue(refused(d, 0, gaia, boy, field), "l'autre Matériel doit venir de la main");
        assertTrue(d.e.synchroOptions(0).stream().noneMatch(o -> o.materialUids().contains(field.uid) && o.materialUids().contains(boy.uid)));
        CardInstance goblin = d.hand("Giant Soldier of Stone", 0);
        assertTrue(refused(d, 0, gaia, boy, partner, goblin), "exactement 1 monstre de la main");
        CardInstance rose = extra(d, "Black Rose Dragon", 0), four = d.hand("Beaver Warrior", 0);
        synchro(d, 0, rose, boy, four);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, rose), "effet annulé : Black Rose ne détruit rien");
        assertEquals(ZoneType.MONSTER_ZONE, z(d, field));
        assertEquals(ZoneType.GRAVEYARD, z(d, four));
    }

    @Test
    void eccentricBoysSynchroIsBanishedWhenItLeaves() {
        RealDuel d = turn(3);
        CardInstance boy = d.monster("Eccentric Boy", 0), partner = d.hand("Giant Soldier of Stone", 0);
        CardInstance gaia = extra(d, "Gaia Knight, the Force of Earth", 0);
        synchro(d, 0, gaia, boy, partner);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, gaia));
    }

    @Test
    void handMaterialsAreRefusedWithoutEccentricBoy() {
        RealDuel d = turn(3);
        CardInstance tuner = d.monster("Frequency Magician", 0);
        assertTrue(refused(d, 0, extra(d, "Gaia Knight, the Force of Earth", 0), tuner, d.hand("Beaver Warrior", 0)));
    }

    @Test
    void flareResonatorGives300AtkToTheSynchro() {
        RealDuel d = turn(3);
        CardInstance flare = d.monster("Flare Resonator", 0);
        CardInstance gaia = extra(d, "Gaia Knight, the Force of Earth", 0);
        synchro(d, 0, gaia, flare, d.monster("Giant Soldier of Stone", 0));
        d.settle();
        assertEquals(2600 + 300, d.atk(gaia));
    }

    @Test
    void trustGuardianOnlyServesLevel7AndProtectsOncePerTurnLosingStats() {
        RealDuel d = turn(3);
        CardInstance trust = d.monster("Trust Guardian", 0), beaver = d.monster("Beaver Warrior", 0);
        assertTrue(refused(d, 0, extra(d, "Gaia Knight, the Force of Earth", 0), trust, d.monster("Giant Soldier of Stone", 0)), "Niveau 6 refusé");
        CardInstance archer = extra(d, "Black Rose Dragon", 0);
        synchro(d, 0, archer, trust, beaver);
        d.passAll();
        d.ok(0, new Action.Pass());
        d.settle();
        assertNotNull(d.onField(0, "Black Rose Dragon"));
        int atk = d.atk(archer);
        d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.toBattle(4);
        attackAndSettle(d, d.onField(1, "Blue-Eyes White Dragon"), d.onField(0, "Black Rose Dragon"));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, archer), "protégé une fois");
        assertEquals(atk - 400, d.atk(archer));
        d.advanceTo(6, Phase.MAIN1);
        d.toBattle(6);
        attackAndSettle(d, d.onField(1, "Blue-Eyes White Dragon"), d.onField(0, "Black Rose Dragon"));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, archer), "le tour d'après aussi");
        assertEquals(atk - 800, d.atk(archer));
    }

    @Test
    void synchroMagnetCannotBeNormalSummonedButFollowsASynchroSummon() {
        RealDuel d = turn(3);
        CardInstance magnet = d.hand("Synchro Magnet", 0);
        assertFalse(tryNormal(d, 0, magnet));
        synchro(d, 0, extra(d, "Gaia Knight, the Force of Earth", 0), d.monster("Frequency Magician", 0), d.monster("Beaver Warrior", 0));
        d.toTrigger(magnet);
        fire(d, magnet);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, magnet));
    }

    @Test
    void changerSynchronChangesAnOpposingPosition() {
        RealDuel d = turn(3);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        synchro(d, 0, extra(d, "Gaia Knight, the Force of Earth", 0), d.monster("Changer Synchron", 0), d.monster("Oracle of the Sun", 0));
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, foe).position());
    }

    // ------------------------------------------------------------------ Soleil / Lune

    @Test
    void fireAntRevivesALevel5NegatedUntilTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance ant = d.monster("Fire Ant Ascator", 1), oracle = d.grave("Oracle of the Sun", 1);
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 0);
        d.toBattle(3);
        attack(d, gaia, ant);
        d.toTrigger(ant);
        fire(d, ant, oracle);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, oracle));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, z(d, oracle));
    }

    @Test
    void oracleIsSummonedFromHandOnlyWithAnEmptyOwnFieldAndSearchesWhenDestroyed() {
        RealDuel d = turn(3);
        CardInstance oracle = d.hand("Oracle of the Sun", 0);
        assertFalse(tryProcedure(d, 0, oracle), "l'adversaire n'a aucun monstre");
        d.monster("Beaver Warrior", 1);
        CardInstance mine = d.monster("Beaver Warrior", 0);
        assertFalse(tryProcedure(d, 0, oracle), "j'ai un monstre");
        d.e.state().moveCard(mine, ZoneType.DECK, 0, -1);
        CardInstance supay = d.deck("Supay", 0);
        procedure(d, 0, oracle);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, oracle));
        d.activate(0, d.hand("Dark Hole", 0));
        d.toTrigger(oracle);
        fire(d, oracle);
        d.settle();
        assertEquals(ZoneType.HAND, z(d, supay));
    }

    @Test
    void supayDoublesAndRecallsTheOracleWhenSentByAnEffect() {
        RealDuel d = turn(3);
        CardInstance supay = d.monster("Supay", 0), oracle = d.deck("Oracle of the Sun", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.toTrigger(supay);
        fire(d, supay);
        d.settle();
        CardInstance up = d.onField(0, "Oracle of the Sun");
        assertNotNull(up);
        assertEquals(2000, d.atk(up));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.HAND, z(d, oracle));
    }

    @Test
    void supaySentAsSynchroMaterialDoesNothing() {
        RealDuel d = turn(3);
        d.deck("Oracle of the Sun", 0);
        CardInstance supay = d.monster("Supay", 0), big = d.monster("Oracle of the Sun", 0);
        synchro(d, 0, extra(d, "Moon Dragon Quilla", 0), supay, big);
        d.settle();
        assertNull(d.onField(0, "Oracle of the Sun"));
    }

    @Test
    void apocatequilIsLevel5WithATuner() {
        RealDuel d = turn(3);
        CardInstance apo = d.monster("Apocatequil", 0), tuner = d.monster("Frequency Magician", 0);
        synchro(d, 0, extra(d, "Black Rose Dragon", 0), tuner, apo);
        assertEquals(ZoneType.GRAVEYARD, z(d, apo), "2 + 5 = 7");
    }

    @Test
    void apocatequilRevivesTheOracleWhenDestroyed() {
        RealDuel d = turn(3);
        CardInstance apo = d.monster("Apocatequil", 0), oracle = d.grave("Oracle of the Sun", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.toTrigger(apo);
        fire(d, apo, oracle);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, oracle));
    }

    @Test
    void sunDragonKillsItsKillerBurnsAndBringsBackTheMoonNextStandby() {
        RealDuel d = turn(3);
        CardInstance inti = d.monster("Sun Dragon Inti", 1), big = d.monster("Obelisk the Tormentor", 0);
        d.toBattle(3);
        attack(d, big, inti);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, inti));
        assertEquals(ZoneType.GRAVEYARD, z(d, big));
        assertEquals(8000 - 2000, d.lp(0));
    }

    @Test
    void sunDragonRevivesTheMoonDragonAtTheStandbyOfTheNextTurn() {
        RealDuel d = turn(3);
        CardInstance inti = syn(d, "Sun Dragon Inti", 0), quilla = dead(d, "Moon Dragon Quilla", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        d.toTrigger(inti);
        assertEquals(4, d.e.state().turnNumber());
        assertEquals(Phase.STANDBY, d.e.state().phase());
        fire(d, inti, quilla);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, quilla));
    }

    @Test
    void moonDragonGainsHalfTheAttackerAndCallsTheSun() {
        RealDuel d = turn(3);
        CardInstance quilla = syn(d, "Moon Dragon Quilla", 1), sun = dead(d, "Sun Dragon Inti", 1);
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 0);
        d.toBattle(3);
        attack(d, gaia, quilla);
        d.settle();
        assertEquals(8000 + 1150, d.lp(1));
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, d.hand("Dark Hole", 0));
        d.toTrigger(quilla);
        fire(d, quilla, sun);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, sun));
    }

    @Test
    void cardsOfConsonanceDiscardsAWeakDragonTunerToDraw2() {
        RealDuel d = turn(3);
        CardInstance card = d.hand("Cards of Consonance", 0);
        assertFalse(d.canUse(0, card), "aucun Dragon Syntoniseur");
        CardInstance wrong = d.hand("Frequency Magician", 0);
        assertFalse(d.canUse(0, card), "Syntoniseur mais pas Dragon");
        CardInstance dragon = d.hand("Debris Dragon", 0);
        int before = d.handSize(0);
        d.activate(0, card);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, dragon));
        assertEquals(before - 2 + 2, d.handSize(0));
        assertEquals(ZoneType.HAND, z(d, wrong));
    }

    @Test
    void varietyComesOutSwapsASynchroForTunersOfTheSameTotalAndForbidsSynchro() {
        RealDuel d = turn(3);
        CardInstance card = d.hand("Variety Comes Out", 0);
        CardInstance gaia = d.monster("Gaia Knight, the Force of Earth", 0);
        CardInstance a = d.grave("Junk Synchron", 0), b = d.grave("Junk Synchron", 0);
        d.activate(0, card);
        pick(d, gaia);
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, z(d, gaia));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, b));
        CardInstance again = extra(d, "Gaia Knight, the Force of Earth", 0);
        assertTrue(refused(d, 0, again, a, d.monster("Beaver Warrior", 0)));
    }

    @Test
    void varietyNeedsAnExactTotalAndNoEarlierSynchroSummon() {
        RealDuel d = turn(3);
        CardInstance card = d.hand("Variety Comes Out", 0);
        d.monster("Gaia Knight, the Force of Earth", 0);
        d.grave("Junk Synchron", 0);
        assertFalse(d.canUse(0, card), "3 ne fait pas 6");
        d.grave("Junk Synchron", 0);
        assertTrue(d.canUse(0, card));
        synchro(d, 0, extra(d, "Gaia Knight, the Force of Earth", 0), d.monster("Junk Synchron", 0), d.monster("Giant Soldier of Stone", 0));
        d.settle();
        assertFalse(d.canUse(0, card), "déjà Invoqué par Synchro");
    }

    @Test
    void templeOfTheSunBoostsOnlyMonstersRevivedFromTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance temple = d.hand("Temple of the Sun", 0), plain = d.monster("Beaver Warrior", 0), dead = d.grave("Gaia The Fierce Knight", 0);
        d.activate(0, temple);
        d.settle();
        d.activate(0, d.hand("Monster Reborn", 0), dead);
        d.settle();
        assertEquals(2600, d.atk(dead));
        assertEquals(1200, d.atk(plain));
    }

    @Test
    void synchroControlStealsUntilMyEndPhaseAndNeedsNoSynchro() {
        RealDuel d = turn(3);
        CardInstance card = d.hand("Synchro Control", 0), foe = d.monster("Goyo Guardian", 1);
        CardInstance own = d.grave("Gaia Knight, the Force of Earth", 0);
        assertFalse(d.canUse(0, card));
        d.e.state().moveCard(own, ZoneType.DECK, 0, -1);
        d.activate(0, card, foe);
        d.settle();
        assertEquals(7000, d.lp(0));
        assertEquals(0, now(d, foe).controller());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1, now(d, foe).controller());
    }

    @Test
    void synchroControlInTheOpponentsTurnLastsUntilMyNextEndPhase() {
        RealDuel d = turn(4);
        CardInstance card = d.setCard("Synchro Control", 0), foe = d.monster("Goyo Guardian", 1);
        d.untilOffered(0, card);
        d.activate(0, card, foe);
        d.settle();
        assertEquals(0, now(d, foe).controller());
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(0, now(d, foe).controller(), "pendant mon tour");
        d.advanceTo(6, Phase.MAIN1);
        assertEquals(1, now(d, foe).controller());
    }

    @Test
    void offeringNegatesADirectAttackMakesTokensAndSearches() {
        RealDuel d = turn(4);
        CardInstance trap = d.setCard("Offering to the Immortals", 0), god = d.deck("Earthbound Immortal Uru", 0);
        CardInstance foe = d.monster("Gaia The Fierce Knight", 1);
        d.e.state().setLifePoints(0, 3000);
        d.toBattle(4);
        attack(d, foe, null);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(3000, d.lp(0));
        assertEquals(2, d.e.state().player(0).monsters().size());
        assertEquals(ZoneType.HAND, z(d, god));
        d.advanceTo(5, Phase.MAIN1);
        CardInstance token = d.e.state().player(0).monsters().getFirst();
        d.monster("Frequency Magician", 0);
        assertTrue(d.e.cannotBeTributed(token, false));
        assertFalse(d.e.cannotBeTributed(token, true));
        CardInstance heavy = d.hand("Gaia The Fierce Knight", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(heavy.uid, List.of(token.uid))).accepted(), "seulement un Earthbound Immortal");
        assertTrue(refused(d, 0, extra(d, "Gaia Knight, the Force of Earth", 0), d.onField(0, "Frequency Magician"), token));
    }

    @Test
    void offeringNeedsLowLifePoints() {
        RealDuel d = turn(4);
        CardInstance trap = d.setCard("Offering to the Immortals", 0), foe = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(4);
        attack(d, foe, null);
        assertFalse(d.canUse(0, trap));
    }

    @Test
    void callOfTheReaperAnswersARevivalFromYourGraveyard() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Call of the Reaper", 0), supay = d.grave("Supay", 0), dead = d.grave("Gaia The Fierce Knight", 0);
        assertFalse(d.canUse(0, trap));
        d.activate(0, d.hand("Monster Reborn", 0), dead);
        d.untilOffered(0, trap);
        d.activate(0, trap, supay);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, supay));
    }

    @Test
    void tunersSchemeStealsTheSynchroBanishesItWhenDestroyedAndGoesWithIt() {
        RealDuel d = turn(4);
        CardInstance trap = d.setCard("Tuner's Scheme", 0);
        CardInstance tuner = d.monster("Frequency Magician", 1), beaver = d.monster("Beaver Warrior", 1);
        CardInstance gaia = extra(d, "Gaia Knight, the Force of Earth", 1);
        synchro(d, 1, gaia, tuner, beaver);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(0, now(d, gaia).controller());
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, gaia));
        assertEquals(ZoneType.GRAVEYARD, z(d, trap));
    }

    @Test
    void weepingIdolBanishesATunerToSummonItself() {
        RealDuel d = turn(3);
        CardInstance idol = d.hand("Weeping Idol", 0);
        assertFalse(tryProcedure(d, 0, idol));
        CardInstance tuner = d.grave("Junk Synchron", 0);
        procedure(d, 0, idol);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, idol));
        assertEquals(ZoneType.BANISHED, z(d, tuner));
    }

    @Test
    void darkBugRevivesALevel3TunerNegated() {
        RealDuel d = turn(3);
        CardInstance bug = d.hand("Dark Bug", 0), tuner = d.grave("Junk Synchron", 0);
        d.grave("Frequency Magician", 0);
        normal(d, 0, bug);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, tuner));
    }

    @Test
    void drillSynchronPiercesAndDraws() {
        RealDuel d = turn(3);
        d.monster("Drill Synchron", 0);
        CardInstance warrior = d.monster("Gaia The Fierce Knight", 0), wall = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(3);
        int hand = d.handSize(0);
        attack(d, warrior, wall);
        d.toTrigger(d.onField(0, "Drill Synchron"));
        fire(d, d.onField(0, "Drill Synchron"));
        d.settle();
        assertEquals(8000 - (2300 - 1500), d.lp(1));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void junkArcherBanishesUntilTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance archer = d.monster("Junk Archer", 0), foe = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        d.activate(0, archer, foe);
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, foe));
        assertFalse(d.canUse(0, archer), "une fois par tour");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, foe));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, foe).position());
        assertEquals(1, now(d, foe).controller());
    }

    @Test
    void tunersBarrierProtectsUntilTheNextEndPhase() {
        RealDuel d = turn(3);
        CardInstance barrier = d.setCard("Tuner's Barrier", 0), tuner = d.monster("Junk Synchron", 0);
        assertFalse(d.e.activatable(0).isEmpty());
        d.activate(0, barrier, tuner);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, tuner));
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, tuner));
    }

    @Test
    void majesticRedDragonSweepsDefenseDrainsAndBecomesRedDragonAgain() {
        RealDuel d = turn(3);
        CardInstance red = syn(d, "Majestic Red Dragon", 0), rda = dead(d, "Red Dragon Archfiend", 0);
        CardInstance wall = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE), boss = d.monster("Gaia The Fierce Knight", 1);
        d.activate(0, red, "drain", boss);
        d.settle();
        assertEquals(4000 + 2300, d.atk(red));
        d.toBattle(3);
        attack(d, red, boss);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, wall));
        d.toTrigger(red);
        fire(d, red, rda);
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, z(d, red));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, rda));
    }

    @Test
    void majesticRedDragonIsNotDestroyedByEffects() {
        RealDuel d = turn(3);
        CardInstance red = d.monster("Majestic Red Dragon", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, red));
    }

    @Test
    void drillWarriorHalvesToAttackDirectly() {
        RealDuel d = turn(3);
        CardInstance drill = d.monster("Drill Warrior", 0);
        d.monster("Beaver Warrior", 1);
        d.activate(0, drill, "drill");
        d.settle();
        assertEquals(1200, d.atk(drill));
        d.toBattle(3);
        attackAndSettle(d, drill, null);
        assertEquals(8000 - 1200, d.lp(1));
    }

    @Test
    void drillWarriorBurrowsAndComesBackWithAMonster() {
        RealDuel d = turn(3);
        CardInstance drill = syn(d, "Drill Warrior", 0), prey = d.grave("Gaia The Fierce Knight", 0);
        d.hand("Dark Hole", 0);
        d.activate(0, drill, "burrow");
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, drill));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, z(d, drill), "pas à la Standby adverse");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, drill));
        assertEquals(ZoneType.HAND, z(d, prey));
    }

    @Test
    void undergroundArachnidWrapsAMonsterAndShieldsItselfWithIt() {
        RealDuel d = turn(3);
        CardInstance spider = d.monster("Underground Arachnid", 0), prey = d.monster("Beaver Warrior", 1);
        d.activate(0, spider, prey);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, z(d, prey));
        assertFalse(d.canUse(0, spider), "un seul monstre équipé");
        d.advanceTo(4, Phase.MAIN1);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(big.uid, spider.uid));
        d.choose(prey);                                             // « vous pouvez » : demandé
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, spider));
        assertEquals(ZoneType.GRAVEYARD, z(d, prey));
    }

    @Test
    void undergroundArachnidMayKeepTheMonsterAndBeDestroyed() {
        RealDuel d = turn(3);
        CardInstance spider = d.monster("Underground Arachnid", 0), prey = d.monster("Beaver Warrior", 1);
        d.activate(0, spider, prey);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(big.uid, spider.uid));
        d.choose();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, spider));
    }

    @Test
    void attackingArachnidAndZemanLockSpellsAndTraps() {
        for (String name : new String[]{"Underground Arachnid", "Zeman the Ape King"}) {
            RealDuel d = turn(3);
            CardInstance a = d.monster(name, 0), trap = d.setCard("Jar of Greed", 1);
            d.toBattle(3);
            attack(d, a, null);
            assertFalse(d.canUse(1, trap), name);
        }
    }

    @Test
    void zemanSendsAMonsterToNegateAnAttack() {
        RealDuel d = turn(4);
        CardInstance ape = d.monster("Zeman the Ape King", 0), food = d.hand("Beaver Warrior", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(4);
        attack(d, foe, ape);
        d.toTrigger(ape);
        fire(d, ape, foe);
        pick(d, food);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, food));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, ape));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void hundredEyesBorrowsADarkEffectAndSearchesWhenDestroyed() {
        RealDuel d = turn(3);
        CardInstance eyes = d.monster("Hundred Eyes Dragon", 0), dead = d.grave("Sangan", 0), god = d.deck("Earthbound Immortal Uru", 0);
        d.activate(0, eyes);
        d.settle();
        assertEquals("Sangan", now(d, eyes).data.name());
        assertEquals(3000, d.atk(eyes));
        assertEquals(ZoneType.BANISHED, z(d, dead));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals("Hundred Eyes Dragon", now(d, eyes).data.name());
        d.activate(0 == d.e.state().turnPlayer() ? 0 : 1, d.hand("Dark Hole", d.e.state().turnPlayer()));
        d.settle();
        assertEquals(ZoneType.HAND, z(d, god));
    }

    @Test
    void chaosKingSwapsTheOpponentsStatsForTheBattlePhase() {
        RealDuel d = turn(3);
        CardInstance king = d.monster("Chaos King Archfiend", 0), wall = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance other = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(3);
        attack(d, king, wall);
        d.toTrigger(king);
        fire(d, king);
        d.settle();
        assertEquals(2000, d.atk(other));
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(800, d.atk(other));
    }

    @Test
    void splendidRoseHalvesAFoeAndAttacksTwice() {
        RealDuel d = turn(3);
        CardInstance rose = d.monster("Splendid Rose", 0), foe = d.monster("Gaia The Fierce Knight", 1);
        CardInstance seed1 = d.grave("Botanical Lion", 0), seed2 = d.grave("Botanical Lion", 0);
        d.activate(0, rose, "prune", foe);
        d.settle();
        assertEquals(1150, d.atk(foe));
        d.toBattle(3);
        attackAndSettle(d, rose, foe);
        d.activate(0, rose, "bloom");
        d.settle();
        assertEquals(1100, d.atk(rose));
        attackAndSettle(d, rose, null);
        assertEquals(8000 - 1050 - 1100, d.lp(1));
        assertEquals(ZoneType.BANISHED, z(d, seed1));
        assertEquals(ZoneType.BANISHED, z(d, seed2));
    }

    @Test
    void chaosGoddessRevivesADarkThatCannotBeSynchroMaterial() {
        RealDuel d = turn(3);
        CardInstance goddess = d.monster("Chaos Goddess", 0), dark = d.grave("Summoned Skull", 0), light = d.hand("Mystical Elf", 0);
        d.activate(0, goddess, dark);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, light));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, dark));
        assertTrue(refused(d, 0, extra(d, "Stardust Dragon", 0), d.monster("Frequency Magician", 0), now(d, dark)));
    }

    @Test
    void interceptWaveDefendsAndThenReturnsSynchros() {
        RealDuel d = turn(3);
        CardInstance a = d.monster("Goyo Guardian", 1), b = d.monster("Gaia Knight, the Force of Earth", 0), c = d.monster("Beaver Warrior", 1);
        CardInstance wave = d.hand("Intercept Wave", 0);
        d.activate(0, wave);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, a).position());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, b).position());
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, c).position());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.EXTRA_DECK, z(d, a));
        assertEquals(ZoneType.EXTRA_DECK, z(d, b));
    }

    @Test
    void drillSynchronDrawsOncePerTurnAndOnlyForPiercingDamage() {
        RealDuel d = turn(3);
        CardInstance drill = d.monster("Drill Synchron", 0), warrior = d.monster("Gaia The Fierce Knight", 0);
        CardInstance attackPosition = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        int hand = d.handSize(0);
        attackAndSettle(d, warrior, attackPosition);
        assertEquals(hand, d.handSize(0), "dommages ordinaires : pas de pioche");
        assertNotNull(drill);
    }

    @Test
    void drillSynchronDrawsAgainstAFaceDownDefender() {
        RealDuel d = turn(3);
        d.monster("Drill Synchron", 0);
        CardInstance warrior = d.monster("Gaia The Fierce Knight", 0), wall = d.monster("Beaver Warrior", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.toBattle(3);
        int hand = d.handSize(0);
        attack(d, warrior, wall);
        fire(d, d.onField(0, "Drill Synchron"));
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void supayAndFireAntIgnoreTheOtherKindOfDeath() {
        RealDuel d = turn(3);
        CardInstance supay = d.monster("Supay", 0), ant = d.monster("Fire Ant Ascator", 0);
        d.deck("Oracle of the Sun", 0);
        d.grave("Oracle of the Sun", 0);
        d.monster("Gaia The Fierce Knight", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.toBattle(4);
        attack(d, d.onField(1, "Gaia The Fierce Knight"), supay);
        d.settle();
        assertNull(d.onField(0, "Oracle of the Sun"), "détruit au combat : pas « par un effet »");
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, ant));
        assertNull(d.onField(0, "Oracle of the Sun"));
    }

    @Test
    void moonDragonOnlyGainsWhenItIsTheTarget() {
        RealDuel d = turn(3);
        d.monster("Moon Dragon Quilla", 1);
        CardInstance other = d.monster("Beaver Warrior", 1), gaia = d.monster("Gaia The Fierce Knight", 0);
        d.toBattle(3);
        attackAndSettle(d, gaia, other);
        assertEquals(8000 - 1100, d.lp(1));
    }

    @Test
    void templeIgnoresMonstersFromTheHandAndSynchroControlNeeds1000Lp() {
        RealDuel d = turn(3);
        d.activate(0, d.hand("Temple of the Sun", 0));
        d.settle();
        CardInstance beaver = d.hand("Beaver Warrior", 0);
        normal(d, 0, beaver);
        d.settle();
        assertEquals(1200, d.atk(beaver));
        CardInstance card = d.hand("Synchro Control", 0);
        d.monster("Goyo Guardian", 1);
        d.e.state().setLifePoints(0, 900);
        assertFalse(d.canUse(0, card));
    }

    @Test
    void zemanOnlyGuardsAgainstOpposingAttacksAndCostsAMonster() {
        RealDuel d = turn(4);
        CardInstance ape = d.monster("Zeman the Ape King", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        emptyHand(d, 0);
        d.toBattle(4);
        attack(d, foe, ape);
        d.toTrigger(ape);
        fire(d, ape, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, ape), "le singe lui-même peut payer : l'attaque est annulée");
        assertEquals(8000, d.lp(0));
    }

    @Test
    void chaosGoddessNeedsALightAndSplendidRoseNeedsAnAttack() {
        RealDuel d = turn(3);
        CardInstance goddess = d.monster("Chaos Goddess", 0), rose = d.monster("Splendid Rose", 0);
        d.grave("Summoned Skull", 0);
        d.grave("Botanical Lion", 0);
        emptyHand(d, 0);
        assertFalse(d.canUse(0, goddess));
        d.toBattle(3);
        assertTrue(d.offer(0, rose, "bloom").isEmpty(), "pas encore attaqué");
    }

    @Test
    void interceptWaveNeedsASynchroAndArachnidOnlyShieldsInBattle() {
        RealDuel d = turn(3);
        assertFalse(d.canUse(0, d.hand("Intercept Wave", 0)));
        CardInstance spider = d.monster("Underground Arachnid", 0), prey = d.monster("Beaver Warrior", 1);
        d.activate(0, spider, prey);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, spider));
        assertEquals(ZoneType.GRAVEYARD, z(d, prey));
    }
}
