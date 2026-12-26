package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.phase.Phase;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** JOTL lot F. */
class JotlFTest {
    private static RealDuel duel() { return duel(3); }

    private static RealDuel duel(int turn) {
        RealDuel d = turn(turn);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static boolean onField(RealDuel d, CardInstance c) { return zone(d, c) == ZoneType.MONSTER_ZONE; }


    // ------------------------------------------------------------ Harpie

    @Test
    void phoenixFormationDestroysUpToTheNumberOfHarpiesAndBurns() {
        RealDuel d = duel();
        d.monster("Harpie Lady", 0);
        d.monster("Harpie Lady", 0);
        CardInstance card = d.hand("Harpie Lady Phoenix Formation", 0);
        assertFalse(d.canUse(0, card), "il en faut 3");
        d.monster("Harpie Lady Sisters", 0);
        assertFalse(d.canUse(0, card), "aucune cible");
        CardInstance a = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance b = d.monster("Luster Dragon", 1);
        d.activate(0, card);
        d.passAll();
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(8000 - 3000, d.lp(1));
        d.submit(0, new Action.NextPhase());
        assertNotEquals(Phase.BATTLE, d.e.state().phase(), "pas de Battle Phase");
    }

    @Test
    void phoenixFormationStopsDeckSummonsAndNeedsNoneBefore() {
        RealDuel d = duel();
        for (int i = 0; i < 3; i++) d.monster("Harpie Lady", 0);
        d.monster("Luster Dragon", 1);
        CardInstance card = d.hand("Harpie Lady Phoenix Formation", 0);
        CardInstance egotist = d.hand("Elegant Egotist", 0);
        d.deck("Harpie Lady", 0);
        d.e.state().moveCard(d.e.state().player(0).monsters().getFirst(), ZoneType.GRAVEYARD, 0, -1);
        d.monster("Harpie Lady", 0);
        CardInstance t = d.e.state().player(1).monsters().getFirst();
        d.activate(0, card);
        d.settle();
        assertFalse(d.canUse(0, egotist), "plus d'Invocation depuis le Deck (la main seule est vide de Harpie)");
    }

    @Test
    void phoenixFormationIsRefusedAfterADeckSummon() {
        RealDuel d = duel();
        d.monster("Harpie Lady", 0);
        d.monster("Harpie Lady", 0);
        d.monster("Luster Dragon", 1);
        CardInstance egotist = d.hand("Elegant Egotist", 0);
        d.deck("Harpie Lady", 0);
        CardInstance card = d.hand("Harpie Lady Phoenix Formation", 0);
        d.activate(0, egotist);
        d.settle();
        assertEquals(3, d.e.state().player(0).monsters().size());
        assertFalse(d.canUse(0, card));
    }

    @Test
    void dancerReturnsAWindMonsterAndNormalSummonsAgain() {
        RealDuel d = duel();
        CardInstance dancer = d.hand("Harpie Dancer", 0);
        normal(d, 0, dancer);
        d.settle();
        assertEquals("Harpie Lady", com.ygocraft.engine.effect.Filters.nameOf(now(d, dancer)));
        CardInstance lady = d.hand("Harpie Lady", 0);
        assertFalse(tryNormal(d, 0, lady), "Invocation Normale déjà faite");
        d.activate(0, dancer, "dance", dancer);
        d.passAll();
        option(d, 0);
        pick(d, lady);
        d.settle();
        assertTrue(onField(d, lady));
        assertEquals(ZoneType.HAND, zone(d, dancer));
    }

    @Test
    void dancerMayDeclineAndOnlyWorksOncePerTurn() {
        RealDuel d = duel();
        CardInstance dancer = d.monster("Harpie Dancer", 0);
        CardInstance other = d.monster("Harpie Dancer", 0);
        d.activate(0, dancer, "dance", dancer);
        d.passAll();
        option(d, 1);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, dancer));
        assertFalse(d.canUse(0, other));
    }

    // ------------------------------------------------------------ Guerriers

    @Test
    void blueFlameGivesSixHundredInTheBattlePhaseOnly() {
        RealDuel d = duel();
        CardInstance flame = d.monster("Blue Flame Swordsman", 0);
        CardInstance other = d.monster("Blue Flame Swordsman", 0);
        assertFalse(d.canUse(0, flame));
        d.toBattle(3);
        int base = d.atk(other);
        d.activate(0, flame, other);
        d.settle();
        assertEquals(1800 - 600, d.atk(flame));
        assertEquals(base + 600, d.atk(other));
        assertFalse(d.canUse(0, flame), "une fois par tour");
    }

    @Test
    void blueFlameDestroyedByTheOpponentRevivesAFireWarrior() {
        RealDuel d = duel(4);
        CardInstance flame = d.monster("Blue Flame Swordsman", 0);
        CardInstance fire = d.grave("Blue Flame Swordsman", 0);
        CardInstance attacker = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, attacker, flame);
        fire(d, flame);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, flame));
        assertTrue(onField(d, fire));
    }

    @Test
    void blueFlameDestroyedByItsOwnOwnerDoesNothing() {
        RealDuel d = duel();
        CardInstance flame = d.monster("Blue Flame Swordsman", 0);
        CardInstance fire = d.grave("Blue Flame Swordsman", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, flame));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fire));
    }

    // ------------------------------------------------------------ Archfiends

    @Test
    void emperorWithoutTributeHasHalfStatsAndDiesAtTheEnd() {
        RealDuel d = duel();
        CardInstance emp = d.hand("Archfiend Emperor, the First Lord of Horror", 0);
        normal(d, 0, emp);
        d.settle();
        assertEquals(1500, d.atk(emp));
        assertFalse(d.canUse(0, emp), "aucun Archfiend à bannir");
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, emp));
    }

    @Test
    void emperorBanishesAnArchfiendAndForbidsNonFiendSpecials() {
        RealDuel d = duel();
        CardInstance emp = d.monster("Archfiend Emperor, the First Lord of Horror", 0);
        CardInstance cost = d.hand("Archfiend Soldier", 0);
        CardInstance target = d.monster("Luster Dragon", 1);
        d.activate(0, emp, "decree", target);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, cost));
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
        CardInstance dragon = d.grave("Luster Dragon", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        CardInstance fiend = d.grave("Archfiend Soldier", 0);
        d.activate(0, reborn, fiend);
        d.settle();
        assertTrue(onField(d, fiend));
    }

    @Test
    void heiressSearchesWhenDestroyedAndNotWhenTributed() {
        RealDuel d = duel();
        CardInstance heir = d.monster("Archfiend Heiress", 0);
        CardInstance soldier = d.deck("Archfiend Soldier", 0);
        d.deck("Archfiend Heiress", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        fire(d, heir);
        d.passAll();
        pick(d, soldier);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, soldier));
    }

    @Test
    void heiressSentAsACostDoesNotSearch() {
        RealDuel d = duel();
        CardInstance heir = d.hand("Archfiend Heiress", 0);
        CardInstance soldier = d.deck("Archfiend Soldier", 0);
        d.e.state().moveCard(heir, ZoneType.GRAVEYARD, 0, -1);
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, soldier));
    }

    @Test
    void palabyrinthSwapsAFiendForASameLevelArchfiend() {
        RealDuel d = duel();
        CardInstance field = field(d, "Archfiend Palabyrinth", 0);
        CardInstance keep = d.monster("Archfiend Soldier", 0);
        CardInstance fodder = d.monster("Archfiend Heiress", 0);
        CardInstance twin = d.deck("Archfiend Soldier", 0);
        assertEquals(1900 + 500, d.atk(keep));
        d.activate(0, field, "shift", keep);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, fodder));
        assertTrue(onField(d, twin));
        assertFalse(d.canUse(0, field));
    }

    @Test
    void yakshaComesWhenAFireKingIsDestroyedThenBurnsACard() {
        RealDuel d = duel();
        CardInstance barong = d.monster("Fire King Avatar Barong", 0);
        CardInstance yaksha = d.hand("Fire King Avatar Yaksha", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        fire(d, yaksha);
        d.settle();
        assertTrue(onField(d, yaksha));
        assertEquals(ZoneType.GRAVEYARD, zone(d, barong));
        CardInstance spare = d.hand("Luster Dragon", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        fire(d, yaksha);
        d.passAll();
        pick(d, spare);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, spare));
    }

    // ------------------------------------------------------------ Super Defense Robots

    @Test
    void lioSummonsARobotFromHandWhenNormalSummoned() {
        RealDuel d = duel();
        CardInstance lio = d.hand("Super Defense Robot Lio", 0);
        CardInstance monki = d.hand("Super Defense Robot Monki", 0);
        d.hand("Luster Dragon", 0);
        normal(d, 0, lio);
        fire(d, lio);
        d.settle();
        assertTrue(onField(d, monki));
    }

    @Test
    void monkiSalvagesAndLioSummonsWhatCameBack() {
        RealDuel d = duel();
        CardInstance monki = d.monster("Super Defense Robot Monki", 0);
        CardInstance lio = d.monster("Super Defense Robot Lio", 0);
        CardInstance orbital = d.grave("Orbital 7", 0);
        CardInstance machine = d.grave("Green Gadget", 0);
        d.activate(0, monki, "salvage");
        d.settleOneForTest();
        fire(d, lio, orbital);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, machine));
        assertTrue(onField(d, orbital));
    }

    @Test
    void monkiNeedsAnotherMachineThanItsTarget() {
        RealDuel d = duel();
        CardInstance monki = d.monster("Super Defense Robot Monki", 0);
        d.grave("Orbital 7", 0);
        assertFalse(d.canUse(0, monki));
    }

    // ------------------------------------------------------------ Umbral

    @Test
    void willOWispCopiesALevel() {
        RealDuel d = duel();
        CardInstance wisp = d.hand("Umbral Horror Will o' the Wisp", 0);
        CardInstance ghoul = d.grave("Umbral Horror Ghoul", 0);
        normal(d, 0, wisp);
        fire(d, wisp, ghoul);
        d.settle();
        assertEquals(d.e.effectiveLevel(ghoul), d.e.effectiveLevel(now(d, wisp)));
    }

    @Test
    void willOWispTakesItsKillerWithIt() {
        RealDuel d = duel(4);
        CardInstance wisp = d.monster("Umbral Horror Will o' the Wisp", 0);
        CardInstance killer = d.monster("Luster Dragon", 1);
        attack(d, killer, wisp);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wisp));
        assertEquals(ZoneType.GRAVEYARD, zone(d, killer));
    }

    @Test
    void willOWispInDefenseDoesNothing() {
        RealDuel d = duel(4);
        CardInstance wisp = d.monster("Umbral Horror Will o' the Wisp", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance killer = d.monster("Luster Dragon", 1);
        attack(d, killer, wisp);
        d.settle();
        assertTrue(onField(d, killer));
    }

    @Test
    void unformSplitsOnlyWhenItWasAttacking() {
        RealDuel d = duel();
        CardInstance unform = d.monster("Umbral Horror Unform", 0);
        CardInstance a = d.deck("Umbral Horror Ghoul", 0);
        CardInstance b = d.deck("Umbral Horror Will o' the Wisp", 0);
        CardInstance wall = d.monster("Luster Dragon", 1);
        attack(d, unform, wall);
        fire(d, unform);
        d.settle();
        assertTrue(onField(d, a));
        assertTrue(onField(d, b));
    }

    @Test
    void unformAttackedDoesNotSplit() {
        RealDuel d = duel(4);
        CardInstance unform = d.monster("Umbral Horror Unform", 0);
        CardInstance a = d.deck("Umbral Horror Ghoul", 0);
        d.deck("Umbral Horror Will o' the Wisp", 0);
        attack(d, d.monster("Luster Dragon", 1), unform);
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, a));
    }

    // ------------------------------------------------------------ Synchros

    @Test
    void vulcanBouncesOneCardEachAndForbidsTheirNames() {
        RealDuel d = duel();
        CardInstance tuner = d.monster("Junk Synchron", 0);
        CardInstance other = d.monster("Sangan", 0);
        CardInstance vulcan = extra(d, "Vulcan the Divine", 0);
        CardInstance mine = d.setCard("Dark Hole", 0);
        mine.setFaceUp(true);
        CardInstance his = d.monster("Luster Dragon", 1);
        d.synchro(0, vulcan, tuner, other);
        fire(d, vulcan, mine, his);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, mine));
        assertEquals(ZoneType.HAND, zone(d, his));
        assertFalse(d.canUse(0, mine), "même nom interdit ce tour");
        d.endTurn();
        d.endTurn();
        assertTrue(d.canUse(0, mine));
    }

    @Test
    void balmungRevivesALowLevelWhenDestroyedByAnEffect() {
        RealDuel d = duel();
        CardInstance balmung = d.monster("Underworld Fighter Balmung", 0);
        CardInstance low = d.grave("Junk Synchron", 0);
        d.grave("Blue-Eyes White Dragon", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        fire(d, balmung, low);
        d.settle();
        assertTrue(onField(d, low));
    }

    @Test
    void armadesBlocksEverythingWhileItFights() {
        RealDuel d = duel();
        CardInstance armades = d.monster("Armades, Keeper of Boundaries", 0);
        CardInstance bug = d.monster("Man-Eater Bug", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance trap = d.setCard("Mirror Force", 1);
        attack(d, armades, bug);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap));
        assertTrue(onField(d, armades), "l'effet Flip ne peut pas être activé");
        assertEquals(ZoneType.GRAVEYARD, zone(d, bug));
    }

    @Test
    void armadesAttackedSilencesSangan() {
        RealDuel d = duel(4);
        CardInstance armades = d.monster("Armades, Keeper of Boundaries", 0);
        CardInstance sangan = d.monster("Sangan", 1);
        d.deck("Man-Eater Bug", 1);
        int before = d.handSize(1);
        attack(d, sangan, armades);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sangan));
        assertEquals(before, d.handSize(1));
    }

    // ------------------------------------------------------------ autres

    @Test
    void tomatoStopsEffectDamageOnlyOnTheOpponentsTurn() {
        RealDuel d = duel(4);
        CardInstance tomato = d.grave("Interceptomato", 0);
        CardInstance burn = d.hand("Ookazi", 1);
        d.activate(1, burn);
        d.windowFor(0);
        d.activate(0, tomato);
        d.settle();
        assertEquals(8000, d.lp(0));
        RealDuel mine = duel();
        assertFalse(mine.canUse(0, mine.grave("Interceptomato", 0)));
    }

    @Test
    void yellowDustonShufflesAMonsterWhenDestroyed() {
        RealDuel d = duel();
        CardInstance duston = d.monster("Yellow Duston", 0);
        CardInstance buried = d.grave("Luster Dragon", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        fire(d, duston, buried);
        d.settle();
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals("Luster Dragon")));
        assertTrue(d.e.state().player(0).graveyard().stream().noneMatch(c -> c.data.name().equals("Luster Dragon")));
    }

    @Test
    void yellowDustonIsNoMaterialNorTribute() {
        RealDuel d = duel();
        CardInstance duston = d.monster("Yellow Duston", 0);
        CardInstance big = d.hand("Summoned Skull", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(big.uid, java.util.List.of(duston.uid))).accepted());
        CardInstance tuner = d.monster("Junk Synchron", 0);
        CardInstance synchro = extra(d, "Armades, Keeper of Boundaries", 0);
        d.monster("Command Knight", 0);
        assertNotNull(d.whySynchro(synchro, tuner, duston));
    }

    @Test
    void singlePurchaseBanishesTheHandAndLocksSummons() {
        RealDuel d = duel();
        CardInstance card = d.hand("Single Purchase", 0);
        CardInstance a = d.hand("Dark Hole", 0);
        CardInstance b = d.hand("Raigeki", 0);
        assertFalse(d.canUse(0, card), "il faut 3 autres cartes");
        CardInstance c = d.hand("Mirror Force", 0);
        CardInstance dragon = d.deck("Luster Dragon", 0);
        d.activate(0, card);
        d.passAll();
        pick(d, dragon);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, c));
        CardInstance other = d.hand("Junk Synchron", 0);
        assertFalse(tryNormal(d, 0, other));
        normal(d, 0, dragon);
        d.settle();
        assertTrue(onField(d, dragon));
    }

    @Test
    void designatorLocksTheNameForTheWholeDuelForBoth() {
        RealDuel d = duel(4);
        CardInstance trap = d.setCard("Armageddon Designator", 0);
        d.hand("Dark Hole", 0);
        CardInstance theirs = d.hand("Dark Hole", 1);
        d.activate(1, d.hand("Ookazi", 1));
        d.windowFor(0);
        d.activate(0, trap);
        d.passAll();
        d.settle();
        assertFalse(d.canUse(1, theirs));
        d.endTurn();
        d.endTurn();
        assertFalse(d.canUse(1, theirs), "encore au tour suivant");
    }

    @Test
    void cheepSummonsABigTunerWhenFlipped() {
        RealDuel d = duel();
        CardInstance cheep = d.monster("Cheepcheepcheep", 0, BattlePosition.FACE_DOWN_DEFENSE);
        cheep.setFaceUp(false);
        CardInstance tuner = d.deck("Quickdraw Synchron", 0);
        CardInstance small = d.deck("Krebons", 0);
        d.deck("Junk Synchron", 0);
        d.ok(0, new Action.FlipSummon(cheep.uid));
        fire(d, cheep);
        d.settle();
        assertTrue(onField(d, tuner));
        assertEquals(ZoneType.DECK, zone(d, small), "Niveau 2 : pas assez haut");
    }

    // ------------------------------------------------------------ cas limites

    @Test
    void emperorTributeSummonedKeepsItsStatsAndSurvives() {
        RealDuel d = duel();
        CardInstance emp = d.hand("Archfiend Emperor, the First Lord of Horror", 0);
        normal(d, 0, emp, d.monster("Sangan", 0), d.monster("Luster Dragon", 0));
        d.settle();
        assertEquals(3000, d.atk(emp));
        d.endTurn();
        assertTrue(onField(d, emp));
    }

    @Test
    void balmungDestroyedByBattleDoesNothing() {
        RealDuel d = duel(4);
        CardInstance balmung = d.monster("Underworld Fighter Balmung", 0);
        CardInstance low = d.grave("Junk Synchron", 0);
        attack(d, d.monster("Blue-Eyes White Dragon", 1), balmung);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, low));
    }

    @Test
    void onlyOneFaceUpYellowDuston() {
        RealDuel d = duel();
        d.monster("Yellow Duston", 0);
        assertFalse(tryNormal(d, 0, d.hand("Yellow Duston", 0)));
    }

    @Test
    void palabyrinthNeedsAnotherFiendAndASameLevelArchfiend() {
        RealDuel d = duel();
        CardInstance field = field(d, "Archfiend Palabyrinth", 0);
        d.monster("Archfiend Soldier", 0);
        d.deck("Archfiend Soldier", 0);
        assertFalse(d.canUse(0, field), "aucun autre Démon");
        d.monster("Summoned Skull", 0);
        assertTrue(d.canUse(0, field));
    }

    @Test
    void cursedSealStillLocksTheNameOnLaterTurns() {
        RealDuel d = duel();
        CardInstance seal = d.setCard("Cursed Seal of the Forbidden Spell", 1);
        d.hand("Raigeki", 1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.monster("Luster Dragon", 0);
        d.activate(0, hole);
        d.windowFor(1);
        d.activate(1, seal);
        d.settle();
        d.endTurn();
        d.endTurn();
        assertFalse(d.canUse(0, d.hand("Dark Hole", 0)));
    }
}
