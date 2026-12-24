package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot C (J801 → The Shining Darkness) : X-Saber, Genex, Flamvell, Allies de la Justice, petits Démons et Guerriers. */
class Lot10CTest {

    private static CardInstance byName(RealDuel d, int p, ZoneType z, String name) {
        return d.where(p, z, c -> c.data.name().equals(name)).stream().findFirst().orElse(null);
    }

    private static boolean inHand(RealDuel d, int p, String name) { return byName(d, p, ZoneType.HAND, name) != null; }

    /** Attaque de {@code a} et tout ce qui suit (déclencheurs obligatoires résolus). */
    private static void battle(RealDuel d, CardInstance a, CardInstance t) {
        attack(d, a, t);
        d.settle();
    }

    /** La première fenêtre de déclencheur optionnel de {@code c} est refusée. */
    private static void never(RealDuel d, CardInstance c, String key) { PgdBatchDTest.neverOffered(d, c, key); }

    // ================================================================== Genex

    @Test
    void undineSendsAWaterMonsterAndFetchesGenexController() {
        RealDuel d = turn(3);
        CardInstance undine = d.hand("Genex Undine", 0);
        d.deck("Genex Controller", 0);
        CardInstance water = d.deck("Mother Grizzly", 0);
        normal(d, 0, undine);
        d.toTrigger(undine);
        fire(d, undine);
        pick(d, water);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, water));
        assertTrue(inHand(d, 0, "Genex Controller"));
    }

    @Test
    void undineNeedsAWaterMonsterAndAControllerAndMayDecline() {
        RealDuel d = turn(3);
        CardInstance undine = d.hand("Genex Undine", 0);
        d.deck("Genex Controller", 0);                       // aucun monstre EAU
        normal(d, 0, undine);
        never(d, undine, "search");

        RealDuel d2 = turn(3);
        CardInstance u2 = d2.hand("Genex Undine", 0);
        d2.deck("Mother Grizzly", 0);                        // pas de Genex Controller
        normal(d2, 0, u2);
        never(d2, u2, "search");

        RealDuel d3 = turn(3);
        CardInstance u3 = d3.hand("Genex Undine", 0);
        d3.deck("Genex Controller", 0);
        CardInstance water = d3.deck("Mother Grizzly", 0);
        normal(d3, 0, u3);
        d3.toTrigger(u3);
        d3.ok(0, new Action.Pass());
        d3.settle();
        assertEquals(ZoneType.DECK, zone(d3, water));
        assertFalse(inHand(d3, 0, "Genex Controller"));
    }

    @Test
    void powerPlannerFetchesOnlyALevel3GenexEffectMonster() {
        RealDuel d = turn(3);
        CardInstance planner = d.hand("Genex Power Planner", 0);
        d.deck("Genex Controller", 0);                       // Niveau 3 mais Normal
        d.deck("Genex Searcher", 0);                         // Effet mais Niveau 4
        normal(d, 0, planner);
        never(d, planner, "search");

        RealDuel d2 = turn(3);
        CardInstance p2 = d2.hand("Genex Power Planner", 0);
        d2.deck("Genex Controller", 0);
        d2.deck("Genex Undine", 0);
        normal(d2, 0, p2);
        d2.toTrigger(p2);
        fire(d2, p2);
        d2.settle();
        assertTrue(inHand(d2, 0, "Genex Undine"));
        assertFalse(inHand(d2, 0, "Genex Controller"));
    }

    @Test
    void genexSearcherRecruitsAWeakGenexInAttackPositionWhenKilled() {
        RealDuel d = turn(3);
        CardInstance searcher = d.monster("Genex Searcher", 1), gaia = d.monster("Gaia The Fierce Knight", 0);
        d.deck("Genex Worker", 1);
        attack(d, gaia, searcher);
        d.toTrigger(searcher);
        fire(d, searcher);
        d.settle();
        CardInstance w = d.onField(1, "Genex Worker");
        assertNotNull(w);
        assertEquals(BattlePosition.FACE_UP_ATTACK, w.position());
    }

    @Test
    void genexSearcherIgnoresStrongGenexAndNonBattleDeaths() {
        RealDuel d = turn(3);
        CardInstance searcher = d.monster("Genex Searcher", 1);
        d.deck("Genex Neutron", 1);                           // 1800 ATK
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 0);
        attack(d, gaia, searcher);
        never(d, searcher, "recruit");

        RealDuel d2 = turn(3);
        CardInstance s2 = d2.monster("Genex Searcher", 1);
        d2.deck("Genex Worker", 1);
        d2.activate(0, d2.hand("Dark Hole", 0));
        never(d2, s2, "recruit");
        assertNull(d2.onField(1, "Genex Worker"));
    }

    @Test
    void genexWorkerTributesItselfToSummonAGenexFromTheHand() {
        RealDuel d = turn(3);
        CardInstance worker = d.monster("Genex Worker", 0);
        assertFalse(d.canUse(0, worker), "aucun Genex en main");
        CardInstance undine = d.hand("Genex Undine", 0);
        d.activate(0, worker);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, worker));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, undine));
    }

    @Test
    void genexWorkerUsesItsOwnZoneWhenTheFieldIsFull() {
        RealDuel d = turn(3);
        CardInstance worker = d.monster("Genex Worker", 0);
        for (int i = 0; i < 4; i++) d.monster("Beaver Warrior", 0);
        d.hand("Genex Undine", 0);
        d.activate(0, worker);
        d.settle();
        assertNotNull(d.onField(0, "Genex Undine"));
    }

    @Test
    void hydroGenexNeedsControllerAndWaterAndHealsByTheDestroyedAtk() {
        RealDuel d = turn(3);
        CardInstance hydro = extra(d, "Hydro Genex", 0), ctl = d.monster("Genex Controller", 0);
        CardInstance fire = d.monster("Flamvell Poun", 0), water = d.monster("Genex Undine", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(hydro, ctl, fire)).accepted(), "non-Syntoniseur EAU exigé");
        SynchroTest.synchro(d, hydro, ctl, water);
        d.settle();
        CardInstance foe = d.monster("Gaia The Fierce Knight", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance weak = d.monster("Kuriboh", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(hydro.uid, weak.uid));
        d.settle();
        assertEquals(8000 + 300, d.lp(0));
        assertNotNull(foe);
    }

    @Test
    void hydroGenexRefusesANonControllerTuner() {
        RealDuel d = turn(3);
        CardInstance hydro = extra(d, "Hydro Genex", 0), junk = d.monster("Junk Synchron", 0), water = d.monster("Genex Undine", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(hydro, junk, water)).accepted());
    }

    @Test
    void genexNeutronFetchesAMachineTunerAtTheEndOfItsNormalSummonTurn() {
        RealDuel d = turn(3);
        CardInstance neutron = d.hand("Genex Neutron", 0);
        d.deck("Genex Controller", 0);
        normal(d, 0, neutron);
        d.settle();
        d.toTrigger(neutron);
        assertEquals(Phase.END, d.e.state().phase());
        fire(d, neutron);
        d.settle();
        assertTrue(inHand(d, 0, "Genex Controller"));
    }

    @Test
    void genexNeutronDoesNothingWhenNotNormalSummonedThisTurn() {
        RealDuel d = turn(3);
        CardInstance neutron = d.monster("Genex Neutron", 0);
        d.deck("Genex Controller", 0);
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(inHand(d, 0, "Genex Controller"));
        assertNotNull(neutron);
    }

    // ================================================================== Flamvell

    @Test
    void flamvellPounFetchesATwoHundredDefMonsterWhenKilled() {
        RealDuel d = turn(3);
        CardInstance poun = d.monster("Flamvell Poun", 1), gaia = d.monster("Gaia The Fierce Knight", 0);
        CardInstance found = d.deck("Flamvell Archer", 1);
        attack(d, gaia, poun);
        d.toTrigger(poun);
        fire(d, poun);
        d.settle();
        assertTrue(inHand(d, 1, "Flamvell Archer"));
        assertNotNull(found);
    }

    @Test
    void flamvellPounIsSilentWhenDestroyedByAnEffect() {
        RealDuel d = turn(3);
        CardInstance poun = d.monster("Flamvell Poun", 1);
        d.deck("Flamvell Archer", 1);
        d.activate(0, d.hand("Dark Hole", 0));
        never(d, poun, "search");
        assertFalse(inHand(d, 1, "Flamvell Archer"));
    }

    @Test
    void flamvellArcherTributesAPyroAndBoostsFlamvellMonstersUntilTheTurnEnds() {
        RealDuel d = turn(3);
        CardInstance archer = d.monster("Flamvell Archer", 0), poun = d.monster("Flamvell Poun", 0), mine = d.monster("Flamvell Poun", 1);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        d.activate(0, archer);
        pick(d, poun);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, poun));
        assertEquals(1800, d.atk(archer));
        assertEquals(1000, d.atk(mine), "les Flamvell des deux côtés");
        assertEquals(1200, d.atk(beaver));
        assertFalse(d.canUse(0, archer), "une fois par tour");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1000, d.atk(archer));
    }

    @Test
    void flamvellArcherCanTributeItselfAndOnlyPyros() {
        RealDuel d = turn(3);
        CardInstance archer = d.monster("Flamvell Archer", 0);
        d.monster("Beaver Warrior", 0);
        d.activate(0, archer);
        d.settle();                                           // seul Pyro : lui-même
        assertEquals(ZoneType.GRAVEYARD, zone(d, archer));
    }

    @Test
    void flamvellFiendBurns200PerPyroInTheGraveyardOnBattleDamage() {
        RealDuel d = turn(3);
        CardInstance fiend = d.monster("Flamvell Fiend", 0);
        d.grave("Flamvell Poun", 0);
        d.grave("Flamvell Archer", 0);
        d.grave("Beaver Warrior", 0);
        d.grave("Flamvell Poun", 1);                          // pas le sien
        d.toBattle(3);
        battle(d, fiend, null);
        assertEquals(8000 - 2100 - 400, d.lp(1));
    }

    // ================================================================== X-Saber

    @Test
    void palomuroComesBackWhenAnotherSaberDiesAndPays500() {
        RealDuel d = turn(4);
        CardInstance palo = d.grave("X-Saber Palomuro", 0), saber = d.monster("XX-Saber Emmersblade", 0);
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(4);
        attack(d, gaia, saber);
        d.toTrigger(palo);
        fire(d, palo);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, palo));
        assertEquals(8000 - 500 - (2300 - 1300), d.lp(0));
    }

    @Test
    void palomuroIgnoresNonSaberDeathsAndItsOwn() {
        RealDuel d = turn(4);
        CardInstance palo = d.grave("X-Saber Palomuro", 0), beaver = d.monster("Beaver Warrior", 0);
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(4);
        attack(d, gaia, beaver);
        never(d, palo, "revive");

        RealDuel d2 = turn(4);
        CardInstance p2 = d2.monster("X-Saber Palomuro", 0), g2 = d2.monster("Gaia The Fierce Knight", 1);
        d2.toBattle(4);
        attack(d2, g2, p2);
        never(d2, p2, "revive");
    }

    @Test
    void pashuulSurvivesBattleAndHurtsItsControllerOnlyInDefenseDuringTheOpponentsStandby() {
        RealDuel d = turn(3);
        CardInstance pashuul = d.monster("X-Saber Pashuul", 0, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(7000, d.lp(0));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(7000, d.lp(0), "pas pendant sa propre Standby Phase");
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
        d.advanceTo(6, Phase.MAIN1);
        assertEquals(6000, d.lp(0));
        d.toBattle(6);
        battle(d, gaia, pashuul);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pashuul), "indestructible au combat");
        assertEquals(6000, d.lp(0));
    }

    @Test
    void pashuulInAttackPositionCostsNothing() {
        RealDuel d = turn(3);
        d.monster("X-Saber Pashuul", 0);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(8000, d.lp(0));
    }

    @Test
    void wayneCallsALevel4OrLowerWarriorFromTheHand() {
        RealDuel d = turn(3);
        CardInstance wayne = extra(d, "X-Saber Wayne", 0), bell = d.monster("XX-Saber Emmersblade", 0), pashuul = d.monster("X-Saber Pashuul", 0);
        emptyHand(d, 0);
        CardInstance captain = d.hand("Marauding Captain", 0), gaia = d.hand("Gaia The Fierce Knight", 0);
        SynchroTest.synchro(d, wayne, pashuul, bell);
        d.toTrigger(wayne);
        fire(d, wayne);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, captain));
        assertEquals(ZoneType.HAND, zone(d, gaia), "Niveau 7 refusé");
    }

    @Test
    void wayneOffersNothingWithoutAWarriorInHand() {
        RealDuel d = turn(3);
        CardInstance wayne = extra(d, "X-Saber Wayne", 0), blade = d.monster("XX-Saber Emmersblade", 0), pashuul = d.monster("X-Saber Pashuul", 0);
        SynchroTest.synchro(d, wayne, pashuul, blade);
        never(d, wayne, "call");
    }

    @Test
    void boggartKnightCallsALowXSaberAndOnlyMaterialsXSaberSynchros() {
        RealDuel d = turn(3);
        CardInstance knight = d.hand("XX-Saber Boggart Knight", 0);
        emptyHand(d, 0);
        knight = d.hand("XX-Saber Boggart Knight", 0);
        CardInstance bell = d.hand("X-Saber Airbellum", 0), heavy = d.hand("XX-Saber Gardestrike", 0);
        normal(d, 0, knight);
        d.toTrigger(knight);
        fire(d, knight);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bell));
        assertEquals(ZoneType.HAND, zone(d, heavy), "Niveau 5 refusé");
    }

    @Test
    void boggartKnightIsMaterialOnlyForXSaberSynchros() {
        RealDuel d = turn(3);
        CardInstance knight = d.monster("XX-Saber Boggart Knight", 0), tuner = d.monster("X-Saber Pashuul", 0);
        CardInstance other = extra(d, "Armory Arm", 0), hyunlei = extra(d, "XX-Saber Hyunlei", 0);
        CardInstance junk = d.monster("Junk Synchron", 0), wild = extra(d, "Black Rose Dragon", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(wild, junk, knight)).accepted(), "Synchro non X-Saber");
        SynchroTest.synchro(d, hyunlei, tuner, knight);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, knight));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hyunlei));
        assertNotNull(other);
    }

    @Test
    void hyunleiNeedsXSaberNonTunersAndDestroysUpToThreeSpellTraps() {
        RealDuel d = turn(3);
        CardInstance hyunlei = extra(d, "XX-Saber Hyunlei", 0), bell = d.monster("X-Saber Airbellum", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 0), blade = d.monster("XX-Saber Emmersblade", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(hyunlei, bell, beaver)).accepted(), "non-Syntoniseur X-Saber exigé");
        CardInstance a = d.setCard("Mirror Force", 1), b = d.setCard("Sakuretsu Armor", 1), mine = d.setCard("Jar of Greed", 0);
        SynchroTest.synchro(d, hyunlei, bell, blade);
        d.toTrigger(hyunlei);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(3, t.trigger().maxTargets());
        fire(d, hyunlei, a, b, mine);
        d.settle();
        for (CardInstance c : List.of(a, b, mine)) assertEquals(ZoneType.GRAVEYARD, zone(d, c));
    }

    @Test
    void hyunleiCanDeclineAndNeedsATarget() {
        RealDuel d = turn(3);
        CardInstance hyunlei = extra(d, "XX-Saber Hyunlei", 0), bell = d.monster("X-Saber Airbellum", 0), blade = d.monster("XX-Saber Emmersblade", 0);
        SynchroTest.synchro(d, hyunlei, bell, blade);
        never(d, hyunlei, "sweep");
    }

    @Test
    void garsemGrowsAndSearchesWhenDestroyedByAnEffect() {
        RealDuel d = turn(3);
        CardInstance garsem = d.monster("XX-Saber Garsem", 0);
        assertEquals(1600, d.atk(garsem), "lui-même compte");
        d.monster("X-Saber Pashuul", 0);
        d.monster("X-Saber Airbellum", 1);
        assertEquals(1800, d.atk(garsem), "seulement les vôtres");
        d.deck("XX-Saber Emmersblade", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertTrue(inHand(d, 0, "XX-Saber Emmersblade"));
    }

    @Test
    void garsemDoesNotSearchWhenDestroyedByBattleOrFromTheHand() {
        RealDuel d = turn(4);
        CardInstance garsem = d.monster("XX-Saber Garsem", 0), gaia = d.monster("Gaia The Fierce Knight", 1);
        d.deck("XX-Saber Emmersblade", 0);
        d.toBattle(4);
        battle(d, gaia, garsem);
        assertEquals(ZoneType.GRAVEYARD, zone(d, garsem));
        assertFalse(inHand(d, 0, "XX-Saber Emmersblade"));
    }

    @Test
    void emmersbladeRecruitsALowXSaberWhenKilled() {
        RealDuel d = turn(3);
        CardInstance blade = d.monster("XX-Saber Emmersblade", 1), gaia = d.monster("Gaia The Fierce Knight", 0);
        d.deck("XX-Saber Gardestrike", 1);                    // Niveau 5
        CardInstance bell = d.deck("X-Saber Airbellum", 1);
        attack(d, gaia, blade);
        d.toTrigger(blade);
        fire(d, blade);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bell));
    }

    @Test
    void darksoulSearchesInTheEndPhaseOfTheTurnItLeftTheField() {
        RealDuel d = turn(3);
        CardInstance soul = d.monster("XX-Saber Darksoul", 0);
        d.deck("XX-Saber Emmersblade", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        d.toTrigger(soul);
        assertEquals(Phase.END, d.e.state().phase());
        fire(d, soul);
        d.settle();
        assertTrue(inHand(d, 0, "XX-Saber Emmersblade"));
    }

    @Test
    void darksoulSentFromTheHandOrEarlierDoesNothing() {
        RealDuel d = turn(3);
        CardInstance soul = d.grave("XX-Saber Darksoul", 0);
        d.deck("XX-Saber Emmersblade", 0);
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(inHand(d, 0, "XX-Saber Emmersblade"));
        assertEquals(ZoneType.GRAVEYARD, zone(d, soul));
    }

    @Test
    void saberVaultScalesWithTheLevelOfEveryFaceUpXSaber() {
        RealDuel d = turn(3);
        CardInstance bell = d.monster("X-Saber Airbellum", 0), theirs = d.monster("XX-Saber Emmersblade", 1), beaver = d.monster("Beaver Warrior", 0);
        CardInstance down = d.monster("XX-Saber Garsem", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.activate(0, d.hand("Saber Vault", 0));
        d.settle();
        assertEquals(1600 + 300, d.atk(bell));
        assertEquals(1300 + 300, d.atk(theirs));
        assertEquals(800 - 300, d.e.effectiveDef(now(d, theirs)));
        assertEquals(1200, d.atk(beaver));
        assertEquals(400, d.e.effectiveDef(now(d, down)), "face verso : rien");
    }

    @Test
    void saberHoleNegatesAndDestroysASummon() {
        RealDuel d = turn(3);
        d.monster("X-Saber Airbellum", 1);
        CardInstance hole = d.setCard("Saber Hole", 1), gaia = d.hand("Beaver Warrior", 0);
        normal(d, 0, gaia);
        d.activate(1, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gaia));
    }

    @Test
    void saberHoleNeedsAFaceUpXSaber() {
        RealDuel d = turn(3);
        d.monster("X-Saber Airbellum", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance hole = d.setCard("Saber Hole", 1), beaver = d.hand("Beaver Warrior", 0);
        normal(d, 0, beaver);
        assertFalse(d.canUse(1, hole));
    }

    // ================================================================== Alliés de la Justice

    @Test
    void allySalvoDestroysTwoCardsOnlyWhenKilledByALightMonster() {
        RealDuel d = turn(4);
        CardInstance salvo = d.monster("Ally Salvo", 0), angel = d.monster("Shining Angel", 1), trap = d.setCard("Mirror Force", 1);
        d.toBattle(4);
        attack(d, angel, salvo);
        d.toTrigger(salvo);
        fire(d, salvo, angel, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, salvo));
        assertEquals(ZoneType.GRAVEYARD, zone(d, angel));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test
    void allySalvoIsSilentAgainstADarkKiller() {
        RealDuel d = turn(4);
        CardInstance salvo = d.monster("Ally Salvo", 0), skull = d.monster("Summoned Skull", 1);
        d.setCard("Mirror Force", 1);
        d.toBattle(4);
        battle(d, skull, salvo);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
    }

    @Test
    void thousandArmsAttacksEveryFaceUpLightMonsterOnce() {
        RealDuel d = turn(3);
        CardInstance arms = d.monster("Ally of Justice Thousand Arms", 0);
        CardInstance a = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE), b = d.monster("Shining Angel", 1);
        CardInstance skull = d.monster("Kuriboh", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(arms.uid, b.uid));
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(arms.uid, skull.uid)).accepted(), "pas de non-LUMIÈRE ensuite");
        assertFalse(d.submit(0, new Action.DeclareAttack(arms.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.ok(0, new Action.DeclareAttack(arms.uid, a.uid));    // 1700 < 2000 DEF : il survit
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(arms.uid, a.uid)).accepted(), "une fois chacun");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, arms));
    }

    @Test
    void thousandArmsDestroysItselfBeforeDamageAgainstANonLightMonster() {
        RealDuel d = turn(3);
        CardInstance arms = d.monster("Ally of Justice Thousand Arms", 0), skull = d.monster("Kuriboh", 1);
        d.toBattle(3);
        battle(d, arms, skull);
        assertEquals(ZoneType.GRAVEYARD, zone(d, arms));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
        assertEquals(8000, d.lp(1));
    }

    @Test
    void thousandArmsAlsoDiesWhenAttacked() {
        RealDuel d = turn(4);
        CardInstance arms = d.monster("Ally of Justice Thousand Arms", 0), beaver = d.monster("Beaver Warrior", 1);
        d.toBattle(4);
        battle(d, beaver, arms);
        assertEquals(ZoneType.GRAVEYARD, zone(d, arms));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beaver));
    }

    @Test
    void unknownCrusherBanishesALightOpponentEvenAsItDies() {
        RealDuel d = turn(3);
        CardInstance crusher = d.monster("Ally of Justice Unknown Crusher", 0), elf = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(3);
        battle(d, crusher, elf);
        assertEquals(ZoneType.BANISHED, zone(d, elf));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, crusher));

        RealDuel d2 = turn(3);
        CardInstance c2 = d2.monster("Ally of Justice Unknown Crusher", 0), angel = d2.monster("Shining Angel", 1);
        d2.toBattle(3);
        battle(d2, c2, angel);                                 // 1200 contre 1400 : il meurt, la cible est bannie quand même
        assertEquals(ZoneType.GRAVEYARD, zone(d2, c2));
        assertEquals(ZoneType.BANISHED, zone(d2, angel));
    }

    @Test
    void unknownCrusherLeavesADarkOpponentAlone() {
        RealDuel d = turn(3);
        CardInstance crusher = d.monster("Ally of Justice Unknown Crusher", 0), k = d.monster("Kuriboh", 1);
        d.toBattle(3);
        battle(d, crusher, k);
        assertEquals(ZoneType.GRAVEYARD, zone(d, k));
    }

    @Test
    void coreDestroyerDestroysALightMonsterAtTheStartOfTheDamageStep() {
        RealDuel d = turn(3);
        CardInstance core = d.monster("Ally of Justice Core Destroyer", 0), angel = d.monster("Shining Angel", 1);
        d.toBattle(3);
        battle(d, core, angel);
        assertEquals(ZoneType.GRAVEYARD, zone(d, angel));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, core), "détruit avant le calcul : 1200 ATK survit");
        assertEquals(8000, d.lp(0));
    }

    @Test
    void coreDestroyerDoesNotIdentifyAFaceDownOrDarkMonster() {
        RealDuel d = turn(3);
        CardInstance core = d.monster("Ally of Justice Core Destroyer", 0), elf = d.monster("Mystical Elf", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.toBattle(3);
        battle(d, core, elf);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elf), "face verso au début du Damage Step");
    }

    @Test
    void lightGazerCountsOnlyTheOpponentsLightMonsters() {
        RealDuel d = turn(3);
        CardInstance gazer = extra(d, "Ally of Justice Light Gazer", 0), bell = d.monster("X-Saber Airbellum", 0);
        CardInstance fiend = d.monster("Flamvell Fiend", 0);
        d.grave("Shining Angel", 1);
        d.grave("Mystical Elf", 1);
        d.grave("Kuriboh", 1);
        d.grave("Shining Angel", 0);
        SynchroTest.synchro(d, gazer, bell, fiend);
        d.settle();
        assertEquals(2400 + 400, d.atk(gazer));
    }

    // ================================================================== Démons, Guerriers et autres

    @Test
    void samuraiSwordBaronDragsADefenderIntoAttackOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance baron = d.monster("Samurai Sword Baron", 0), elf = d.monster("Mystical Elf", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance attacker = d.monster("Kuriboh", 1);
        d.activate(0, baron, elf);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, elf).position());
        assertFalse(d.canUse(0, baron));
        assertFalse(d.offer(0, baron).isPresent());
        assertNotNull(attacker);
    }

    @Test
    void samuraiSwordBaronNeedsADefender() {
        RealDuel d = turn(3);
        CardInstance baron = d.monster("Samurai Sword Baron", 0);
        d.monster("Kuriboh", 1);
        assertFalse(d.canUse(0, baron));
    }

    @Test
    void stygianSecurityMustSummonALevel1Fiend() {
        RealDuel d = turn(3);
        CardInstance guard = d.monster("Stygian Security", 1), gaia = d.monster("Gaia The Fierce Knight", 0);
        d.deck("Summoned Skull", 1);
        CardInstance fader = d.deck("Battle Fader", 1);
        attack(d, gaia, guard);
        d.settle();                                            // obligatoire : aucune question à refuser
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fader));
    }

    @Test
    void stygianSergeantsGainsPowerAndAttacksAgain() {
        RealDuel d = turn(3);
        CardInstance sarge = extra(d, "Stygian Sergeants", 0), res = d.monster("Dark Resonator", 0), k1 = d.monster("Kuriboh", 0), k2 = d.monster("Kuriboh", 0);
        SynchroTest.synchro(d, sarge, res, k1, k2);
        d.settle();
        CardInstance a = d.monster("Kuriboh", 1), b = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(sarge.uid, a.uid));
        d.toTrigger(sarge);
        fire(d, sarge);
        d.settle();
        assertEquals(3000, d.atk(sarge));
        d.ok(0, new Action.DeclareAttack(sarge.uid, b.uid));
        d.toTrigger(sarge);
        d.ok(0, new Action.Pass());                              // « You can » : refusé la 2e fois
        d.settle();
        assertEquals(3000, d.atk(sarge));
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(2200, d.atk(sarge), "jusqu'à la fin de la Battle Phase");
    }

    @Test
    void stygianSergeantsNeedsAFiendTuner() {
        RealDuel d = turn(3);
        CardInstance sarge = extra(d, "Stygian Sergeants", 0), junk = d.monster("Junk Synchron", 0), k1 = d.monster("Kuriboh", 0), k2 = d.monster("Kuriboh", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(sarge, junk, k1, k2)).accepted());
    }

    @Test
    void pandaborgPays800ToSummonALevel4Psychic() {
        RealDuel d = turn(3);
        CardInstance panda = d.monster("Pandaborg", 1), gaia = d.monster("Gaia The Fierce Knight", 0);
        d.deck("Krebons", 1);                                  // Niveau 2
        CardInstance other = d.deck("Pandaborg", 1);
        attack(d, gaia, panda);
        d.toTrigger(panda);
        fire(d, panda);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
        assertEquals(8000 - 600 - 800, d.lp(1));
    }

    @Test
    void psiCurseDestroysTheAttackerAndBurnsByLevel() {
        RealDuel d = turn(4);
        CardInstance krebons = d.monster("Krebons", 0), gaia = d.monster("Gaia The Fierce Knight", 1), curse = d.setCard("Psi-Curse", 0);
        d.toBattle(4);
        attack(d, gaia, krebons);
        d.untilOffered(0, curse);
        d.activate(0, curse, gaia);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gaia));
        assertEquals(8000 - 600, d.lp(1));
    }

    @Test
    void psiCurseIgnoresNonPsychicVictims() {
        RealDuel d = turn(4);
        CardInstance beaver = d.monster("Beaver Warrior", 0), gaia = d.monster("Gaia The Fierce Knight", 1), curse = d.setCard("Psi-Curse", 0);
        d.toBattle(4);
        attack(d, gaia, beaver);
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(0, curse));
            d.ok(w.player(), new Action.Pass());
        }
    }

    @Test
    void dreadDragonAndKeyMouseSearchOnlySmallMonstersOfTheirType() {
        for (String[] card : new String[][]{{"Dread Dragon", "Dread Dragon", "Blue-Eyes White Dragon"},
                {"Key Mouse", "Key Mouse", "Gaia The Fierce Knight"}}) {
            RealDuel d = turn(3);
            CardInstance source = d.monster(card[0], 1), gaia = d.monster("Gaia The Fierce Knight", 0);
            d.deck(card[2], 1);
            CardInstance good = d.deck(card[1], 1);
            attack(d, gaia, source);
            d.toTrigger(source);
            fire(d, source);
            d.settle();
            assertEquals(ZoneType.HAND, zone(d, good), card[0]);
        }
    }

    @Test
    void keyMouseSearchesBeastsNotDragons() {
        RealDuel d = turn(3);
        CardInstance mouse = d.monster("Key Mouse", 1), gaia = d.monster("Gaia The Fierce Knight", 0);
        d.deck("Dread Dragon", 1);
        attack(d, gaia, mouse);
        never(d, mouse, "search");
        assertEquals(Attribute.EARTH, mouse.data.monster().attribute());
    }

    // ================================================================== cas limites

    @Test
    void palomuroCannotBePaidWith500LpOrLess() throws ReflectiveOperationException {
        RealDuel d = turn(4);
        CardInstance palo = d.grave("X-Saber Palomuro", 0), saber = d.monster("XX-Saber Emmersblade", 0), gaia = d.monster("Gaia The Fierce Knight", 1);
        var lp = com.ygocraft.engine.state.PlayerState.class.getDeclaredField("lifePoints");
        lp.setAccessible(true);
        lp.setInt(d.e.state().player(0), 1400);                          // 400 après le combat
        d.toBattle(4);
        attack(d, gaia, saber);
        never(d, palo, "revive");
        assertEquals(ZoneType.GRAVEYARD, zone(d, palo));
    }

    @Test
    void emmersbladeAndStygianSecurityIgnoreEffectDestruction() {
        RealDuel d = turn(3);
        d.monster("XX-Saber Emmersblade", 0);
        d.monster("Stygian Security", 0);
        CardInstance bell = d.deck("X-Saber Airbellum", 0), fader = d.deck("Battle Fader", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, bell));
        assertEquals(ZoneType.DECK, zone(d, fader));
    }

    @Test
    void garsemDiscardedFromTheHandDoesNotSearch() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance garsem = d.hand("XX-Saber Garsem", 0);
        d.deck("XX-Saber Emmersblade", 0);
        d.activate(0, d.hand("Card Destruction", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, garsem));
    }

    @Test
    void saberVaultBonusLeavesWithTheField() {
        RealDuel d = turn(3);
        CardInstance bell = d.monster("X-Saber Airbellum", 0), vault = d.hand("Saber Vault", 0);
        d.activate(0, vault);
        d.settle();
        assertEquals(1900, d.atk(bell));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), now(d, vault));
        d.settle();
        assertEquals(1600, d.atk(bell));
    }

    @Test
    void saberHoleNegatesASynchroSummon() {
        RealDuel d = turn(3);
        d.monster("X-Saber Airbellum", 1);
        CardInstance hole = d.setCard("Saber Hole", 1);
        CardInstance wayne = extra(d, "X-Saber Wayne", 0), blade = d.monster("XX-Saber Emmersblade", 0), pashuul = d.monster("X-Saber Pashuul", 0);
        SynchroTest.synchro(d, wayne, pashuul, blade);
        d.activate(1, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wayne));
    }

    @Test
    void thousandArmsDoesNotChainOntoAFaceDownLight() {
        RealDuel d = turn(3);
        CardInstance arms = d.monster("Ally of Justice Thousand Arms", 0), a = d.monster("Shining Angel", 1);
        CardInstance hidden = d.monster("Mystical Elf", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(arms.uid, a.uid));
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(arms.uid, hidden.uid)).accepted());
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Genex Undine", "Genex Power Planner", "Genex Searcher", "Genex Worker", "Genex Controller", "Genex Neutron",
                "Flamvell Poun", "Flamvell Archer", "Flamvell Fiend", "X-Saber Palomuro", "X-Saber Pashuul", "X-Saber Airbellum",
                "XX-Saber Garsem", "XX-Saber Emmersblade", "XX-Saber Boggart Knight", "XX-Saber Darksoul", "Saber Vault", "Saber Hole",
                "Ally Salvo", "Ally of Justice Thousand Arms", "Ally of Justice Unknown Crusher", "Ally of Justice Core Destroyer",
                "Pandaborg", "Krebons", "Psi-Curse", "Samurai Sword Baron", "Stygian Security", "Dread Dragon", "Key Mouse",
                "Shining Angel", "Mystical Elf", "Battle Fader", "Dark Resonator", "Dark Hole", "Mystical Space Typhoon"};
        String[] extras = {"Hydro Genex", "X-Saber Wayne", "XX-Saber Hyunlei", "Ally of Justice Light Gazer", "Stygian Sergeants", "XX-Saber Gottoms"};
        fuzz(cards, extras, 120, 810_100, false);
        fuzz(cards, extras, 20, 810_900, true);
    }

    private static void fuzz(String[] cards, String[] extras, int duels, long seed, boolean tag) {
        FocusFuzzTest.run(duels, seed, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>(), ex = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            for (String n : extras) ex.add(RealDuel.card(n).id());
            return new com.ygocraft.engine.DuelDeck(ids, ex);
        }, tag);
    }

    @Test
    void pyroClockDeclaresThatItCanDestroyAMonster() {             // trouvé par le fuzz « toutes les cartes » (Steel Scorpion)
        assertNotNull(RealDuel.scripts().effectsOf(1082946L).getFirst().monsterThreat());
    }
}
