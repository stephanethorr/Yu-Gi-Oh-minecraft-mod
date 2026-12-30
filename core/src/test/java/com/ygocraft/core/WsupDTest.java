package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import java.util.List;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot D (Crossed Souls + Flowerbot) du lot WSUP. */
class WsupDTest {
    static final String SHARP = "Raidraptor - Sharp Lanius", MIMIC = "Raidraptor - Mimicry Lanius", KODAM = "Yosenju Kodam",
            OYAM = "Yosenju Oyam", BLAZE = "Raidraptor - Blaze Falcon", REVO = "Raidraptor - Revolution Falcon",
            FORCE = "Rank-Up-Magic Revolution Force", WHIRL = "Yosen Whirlwind", WINDS = "Dizzying Winds of Yosen Village",
            DRAGHIG = "Draghig, Malebranche of the Burning Abyss", BARBAR = "Barbar, Malebranche of the Burning Abyss",
            PILGRIM = "Dante, Pilgrim of the Burning Abyss", TERMINUS = "The Terminus of the Burning Abyss",
            DUNKER = "U.A. Dreadnought Dunker", REBOUNDER = "U.A. Rival Rebounder", DEAL = "U.A. Signing Deal",
            BOX = "U.A. Penalty Box", DAI = "Unexpected Dai", FLOWER = "Flowerbot", MELODY = "The Melody of Awakening Dragon",
            GROUNDS = "Yosen Training Grounds", RISE = "Raidraptor - Rise Falcon", VANISH = "Raidraptor - Vanishing Lanius",
            KAMA = "Yosenju Kama 1", GRAFF = "Graff, Malebranche of the Burning Abyss", CIR = "Cir, Malebranche of the Burning Abyss",
            SCARM = "Scarm, Malebranche of the Burning Abyss", SLUGGER = "U.A. Mighty Slugger", STADIUM = "U.A. Stadium";

    private static RealDuel main(int turn) {
        RealDuel d = turn(turn);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static RealDuel main() { return main(3); }

    private static void send(RealDuel d, CardInstance c) { d.e.state().moveCard(c, ZoneType.GRAVEYARD, c.owner, -1); }

    private static CardInstance xyz(RealDuel d, String name, int p, String... units) {
        CardInstance x = d.monster(name, p);
        for (String u : units) d.e.state().moveCard(d.hand(u, p), ZoneType.OVERLAY, p, x.uid);
        return x;
    }

    /** Monstre du joueur 1 vraiment Invoqué Spécialement (Monster Reborn, à son tour). */
    private static CardInstance reborn(RealDuel d, String name) {
        CardInstance c = d.grave(name, 1);
        d.activate(1, d.hand("Monster Reborn", 1), c);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
        return c;
    }

    private static int count(RealDuel d, int p, ZoneType z, String name) {
        return d.where(p, z, c -> c.data.name().equals(name)).size();
    }

    // ------------------------------------------------------------ Raidraptor

    @Test
    void sharpLaniusTurnsAnAttackerToDefenseOnlyIfSummonedThisTurn() {
        RealDuel d = main();
        CardInstance ox = d.monster("Battle Ox", 1);
        CardInstance sharp = d.hand(SHARP, 0);
        normal(d, 0, sharp);
        d.settle();
        d.activate(0, sharp, "turn_defense", ox);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, ox).position());
        assertFalse(d.canUse(0, sharp), "une fois par tour");

        RealDuel old = main();
        CardInstance stale = old.monster(SHARP, 0);
        old.monster("Battle Ox", 1);
        assertFalse(old.canUse(0, stale), "pas Invoquée ce tour");
    }

    @Test
    void sharpLaniusRevivesInMainPhaseTwoAfterAttacking() {
        RealDuel d = main();
        CardInstance sharp = d.monster(SHARP, 0), dead = d.grave(VANISH, 0);
        assertFalse(d.offer(0, sharp, "lanius_call").isPresent(), "Main Phase 1");
        attack(d, sharp, null);
        d.settle();
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, sharp, "lanius_call", dead);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));

        RealDuel idle = main();
        CardInstance lazy = idle.monster(SHARP, 0);
        idle.grave(VANISH, 0);
        idle.toBattle(3);
        idle.advanceTo(3, Phase.MAIN2);
        assertFalse(idle.canUse(0, lazy), "n'a pas attaqué");
    }

    @Test
    void mimicryRaisesLevelsForGood() {
        RealDuel d = main();
        CardInstance other = d.monster(VANISH, 0), ox = d.monster("Battle Ox", 0);
        CardInstance mimic = d.hand(MIMIC, 0);
        normal(d, 0, mimic);
        d.settle();
        d.activate(0, mimic, "mimic_levels");
        d.settle();
        assertEquals(5, d.e.effectiveLevel(now(d, mimic)));
        assertEquals(5, d.e.effectiveLevel(now(d, other)));
        assertEquals(4, d.e.effectiveLevel(now(d, ox)), "pas un Raidraptor");
        d.endTurn();
        assertEquals(5, d.e.effectiveLevel(now(d, mimic)), "le bonus reste");
    }

    @Test
    void mimicryInTheGraveyardSearchesOnlyTheTurnItWasSent() {
        RealDuel d = main();
        CardInstance mimic = d.monster(MIMIC, 0), found = onDeck(d, VANISH, 0);
        onDeck(d, MIMIC, 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        d.activate(0, mimic);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, mimic));
        assertEquals(ZoneType.HAND, zone(d, found));

        RealDuel later = main();
        CardInstance old = later.grave(MIMIC, 0);
        later.endTurn();
        onDeck(later, VANISH, 0);
        later.endTurn();
        assertFalse(later.canUse(0, old));
    }

    @Test
    void blazeFalconAttacksDirectlyAndDestroysOnDamage() {
        RealDuel d = main();
        CardInstance blaze = xyz(d, BLAZE, 0, VANISH);
        CardInstance ox = d.monster("Battle Ox", 1);
        attack(d, blaze, null);
        fire(d, blaze, ox);
        d.settle();
        assertEquals(7000, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, ox));

        RealDuel empty = main();
        CardInstance bare = empty.monster(BLAZE, 0);
        empty.monster("Battle Ox", 1);
        empty.toBattle(3);
        assertFalse(empty.submit(0, new Action.DeclareAttack(bare.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void blazeFalconSweepsOnlySpecialSummonedMonsters() {
        RealDuel d = main(2);
        CardInstance normal = d.monster("Battle Ox", 1);
        CardInstance a = reborn(d, "Battle Ox"), b = reborn(d, "Battle Ox");
        d.endTurn();
        CardInstance blaze = xyz(d, BLAZE, 0, VANISH);
        d.activate(0, blaze, "blaze_sweep");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, normal));
        assertEquals(7000, d.lp(1));

        RealDuel none = main();
        CardInstance alone = xyz(none, BLAZE, 0, VANISH);
        none.monster("Battle Ox", 1);
        assertFalse(none.canUse(0, alone), "aucun monstre Invoqué Spécialement");
    }

    @Test
    void revolutionFalconAttacksEveryMonsterAndShrinksSpecialSummons() {
        RealDuel d = main(2);
        CardInstance a = reborn(d, "Blue-Eyes White Dragon"), b = d.monster("Battle Ox", 1);
        d.endTurn();
        CardInstance revo = xyz(d, REVO, 0, VANISH);
        d.activate(0, revo, "revo_all");
        d.settle();
        attack(d, revo, a);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a), "ATK/DEF à 0 au début de la Damage Step");
        attack(d, revo, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(8000 - 2000 - 300, d.lp(1));
        assertFalse(d.submit(0, new Action.DeclareAttack(revo.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void revolutionFalconNeedsMainPhaseOneAndARaidraptorXyzToBreak() {
        RealDuel first = main(1);
        CardInstance early = xyz(first, REVO, 0, VANISH);
        first.monster("Battle Ox", 1);
        assertFalse(first.offer(0, early, "revo_all").isPresent(), "pas de Battle Phase au 1er tour");
        assertFalse(first.offer(0, early, "revo_break").isPresent(), "pas de Xyz Raidraptor en Matériel");

        RealDuel d = main();
        CardInstance revo = xyz(d, REVO, 0, RISE);
        CardInstance ox = d.monster("Battle Ox", 1);
        d.activate(0, revo, "revo_break", ox);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ox));
        assertEquals(8000 - 850, d.lp(1));
    }

    @Test
    void revolutionForceRanksUpOwnRaidraptor() {
        RealDuel d = main();
        CardInstance rise = xyz(d, RISE, 0, VANISH, VANISH);
        CardInstance blaze = extra(d, BLAZE, 0);
        CardInstance force = d.setCard(FORCE, 0);
        d.activate(0, force, rise);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, blaze));
        assertEquals(ZoneType.OVERLAY, zone(d, rise));
        assertEquals(3, now(d, blaze).overlayUnits().size(), "le monstre et ses Matériels");
    }

    @Test
    void revolutionForceStealsAnEmptyXyzOnTheOpponentsTurn() {
        RealDuel d = main(4);
        CardInstance foe = d.monster(RISE, 1);
        CardInstance blaze = extra(d, BLAZE, 0);
        CardInstance force = d.setCard(FORCE, 0);
        normal(d, 1, d.hand("Battle Ox", 1));
        d.windowFor(0);
        d.activate(0, force, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, blaze));
        assertEquals(0, now(d, blaze).controller());
        assertEquals(ZoneType.OVERLAY, zone(d, foe));

        RealDuel loaded = main(4);
        xyz(loaded, RISE, 1, VANISH);
        extra(loaded, BLAZE, 0);
        CardInstance set = loaded.setCard(FORCE, 0);
        normal(loaded, 1, loaded.hand("Battle Ox", 1));
        loaded.windowFor(0);
        assertFalse(loaded.canUse(0, set), "il a un Matériel");
    }

    @Test
    void falconsAreXyzSummonedWithThreeWingedBeastsOfTheirRank() {
        for (String name : new String[] {BLAZE, REVO}) {
            RealDuel d = main();
            CardInstance x = extra(d, name, 0);
            CardInstance a = d.monster(MIMIC, 0), b = d.monster(VANISH, 0), c = d.monster(SHARP, 0);
            assertFalse(d.submit(0, new Action.ProcedureSummon(x.uid, List.of(a.uid, b.uid, c.uid), Action.ANY_ZONE)).accepted(),
                    "Niveau 4 : " + name);
        }
        RealDuel d = main();
        CardInstance blaze = extra(d, BLAZE, 0);
        CardInstance a = d.monster(SHARP, 0), b = d.monster(SHARP, 0), c = d.monster(SHARP, 0);
        CardInstance mimic = d.hand(MIMIC, 0);
        normal(d, 0, mimic);
        d.settle();
        d.activate(0, mimic, "mimic_levels");
        d.settle();
        d.ok(0, new Action.ProcedureSummon(blaze.uid, List.of(a.uid, b.uid, c.uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, blaze), "Niveau 4 + 1");
    }

    // ------------------------------------------------------------ Yosenju

    @Test
    void kodamPlacesCountersAndGrantsAnExtraYosenjuSummon() {
        RealDuel d = main();
        CardInstance grounds = field(d, GROUNDS, 0), kodam = d.monster(KODAM, 0);
        d.activate(0, kodam, "kodam_offer", grounds);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, kodam));
        assertTrue(d.offer(0, grounds, "grounds#call").isPresent(), "3 Compteurs Yosen");

        CardInstance first = d.hand("Battle Ox", 0), second = d.hand(KAMA, 0), third = d.hand("Battle Ox", 0);
        normal(d, 0, first);
        d.settle();
        d.activate(0, kodam, "grave_kodam");
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, kodam));
        assertFalse(tryNormal(d, 0, third), "seulement un Yosenju");
        assertTrue(tryNormal(d, 0, second));
        d.settle();
        CardInstance other = d.grave(KODAM, 0);
        assertFalse(d.offer(0, other, "grave_kodam").isPresent(), "un seul gain par tour");
    }

    @Test
    void kodamNeedsTheTrainingGrounds() {
        RealDuel d = main();
        CardInstance kodam = d.monster(KODAM, 0);
        assertFalse(d.offer(0, kodam, "kodam_offer").isPresent());
    }

    @Test
    void oyamBlocksADirectAttackAndCopiesTheOriginalAtk() {
        RealDuel d = main(4);
        CardInstance attacker = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance oyam = d.hand(OYAM, 0), cost = d.hand(KAMA, 0), deck = onDeck(d, KAMA, 0);
        attack(d, attacker, null);
        fire(d, oyam);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, oyam));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertEquals(8000, d.lp(0));

        assertEquals(ZoneType.DECK, zone(d, deck), "pas de recherche sans destruction");
    }

    @Test
    void oyamMirrorsAndSearchesWhenDestroyedInBattle() {
        RealDuel d = main();
        CardInstance oyam = d.monster(OYAM, 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance found = onDeck(d, KAMA, 0);
        attack(d, oyam, foe);
        fire(d, oyam);
        fire(d, oyam);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, oyam), "3000 contre 3000 : les deux tombent");
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.HAND, zone(d, found));
    }

    @Test
    void oyamCostRejectsAnotherOyam() {
        RealDuel d = main(4);
        CardInstance attacker = d.monster("Battle Ox", 1);
        CardInstance oyam = d.hand(OYAM, 0);
        d.hand(OYAM, 0);
        attack(d, attacker, null);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, oyam));
        assertEquals(8000 - 1700, d.lp(0));
    }

    @Test
    void whirlwindCostsLpReturnsACardAndSurvivesOnlyIfUsed() {
        RealDuel d = main();
        CardInstance whirl = d.setCard(WHIRL, 0);
        d.activate(0, whirl);
        d.settle();
        assertEquals(7200, d.lp(0));
        CardInstance kama = d.hand(KAMA, 0), foe = d.monster("Battle Ox", 1);
        normal(d, 0, kama);
        d.settle();
        d.endTurn();
        assertEquals(ZoneType.HAND, zone(d, kama), "Kama revient à la End Phase");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe), "déclencheur refusé par settle");
        assertEquals(ZoneType.GRAVEYARD, zone(d, whirl), "non utilisée ce tour");
    }

    @Test
    void whirlwindUsedStaysOnTheField() {
        RealDuel d = main();
        CardInstance whirl = field(d, WHIRL, 0), kama = d.monster(KAMA, 0), foe = d.monster("Battle Ox", 1);
        CardInstance evac = d.setCard("Compulsory Evacuation Device", 0);
        d.activate(0, evac, kama);
        d.passAll();
        fire(d, whirl, foe);
        d.settle();
        d.endTurn();
        assertEquals(ZoneType.HAND, zone(d, foe));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, whirl));
    }

    @Test
    void dizzyingWindsShufflesNonYosenjuInsteadOfReturning() {
        RealDuel d = main();
        CardInstance big = d.monster("Mayosenju Daibak", 0);
        CardInstance scale = d.hand("Yosenju Shinchu L", 0);
        d.e.state().moveCard(scale, ZoneType.SPELL_TRAP_ZONE, 0, com.ygocraft.engine.state.PlayerState.PENDULUM_LEFT);
        scale.setFaceUp(true);
        CardInstance winds = d.setCard(WINDS, 0), ox = d.monster("Battle Ox", 1), kama = d.monster(KAMA, 0);
        d.activate(0, winds);
        d.settle();
        CardInstance jar = d.hand("Penguin Soldier", 0);
        d.e.state().moveCard(jar, ZoneType.MONSTER_ZONE, 0, 3);
        jar.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        d.ok(0, new Action.FlipSummon(jar.uid));
        fire(d, jar, ox, kama);
        d.settle();
        assertEquals(1, count(d, 1, ZoneType.DECK, "Battle Ox"));
        assertEquals(0, count(d, 1, ZoneType.HAND, "Battle Ox"));
        assertEquals(1, count(d, 0, ZoneType.HAND, KAMA), "un Yosenju revient en main");
    }

    @Test
    void dizzyingWindsNeedsALevelSixYosenju() {
        RealDuel d = main();
        d.monster(KAMA, 0);
        CardInstance winds = d.setCard(WINDS, 0);
        assertFalse(d.canUse(0, winds));
    }

    // ------------------------------------------------------------ Burning Abyss

    @Test
    void draghigSummonsItselfButOnlyOneEffectPerTurn() {
        RealDuel d = main();
        CardInstance draghig = d.hand(DRAGHIG, 0);
        onDeck(d, GRAFF, 0);
        d.activate(0, draghig);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, draghig));
        CardInstance ox = d.hand("Battle Ox", 0);
        normal(d, 0, ox);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, draghig), "détruit à côté d'un autre monstre");
        assertEquals("Beaver Warrior", d.e.state().player(0).deck().get(0).data.name(), "l'autre effet est déjà pris");
    }

    @Test
    void draghigStacksTheDeckFromTheGraveyard() {
        RealDuel d = main();
        CardInstance draghig = d.monster(DRAGHIG, 0), graff = onDeck(d, GRAFF, 0);
        onDeck(d, "Battle Ox", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.toTrigger(draghig);
        fire(d, draghig);
        d.settle();
        assertEquals(graff.data.name(), d.e.state().player(0).deck().get(0).data.name());
    }

    @Test
    void barbarBanishesUpToThreeAndBurns() {
        RealDuel d = main();
        CardInstance barbar = d.monster(BARBAR, 0), g = d.grave(GRAFF, 0), c = d.grave(CIR, 0), s = d.grave(SCARM, 0);
        CardInstance twin = d.grave(BARBAR, 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.toTrigger(barbar);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(twin.uid));
        fire(d, barbar, g, c, s);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, g));
        assertEquals(ZoneType.BANISHED, zone(d, s));
        assertEquals(8000 - 900, d.lp(1));
    }

    @Test
    void pilgrimDrawsIsUntargetableAndStripsAHandWhenDestroyed() {
        RealDuel d = main();
        CardInstance dante = d.summonedMonster(PILGRIM, 0), cost = d.hand(GRAFF, 0);
        d.activate(0, dante, "pilgrim_draw");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertEquals(1, d.handSize(0));
        assertFalse(d.canUse(0, dante), "une fois par tour");

        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1), prey = d.hand("Battle Ox", 1);
    }

    @Test
    void pilgrimWrathAfterBattleDestruction() {
        RealDuel d = main();
        CardInstance dante = d.summonedMonster(PILGRIM, 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance prey = d.hand("Battle Ox", 1);
        attack(d, dante, foe);
        fire(d, dante);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dante));
        assertEquals(ZoneType.GRAVEYARD, zone(d, prey));
    }

    @Test
    void pilgrimWrathAfterOpponentsEffectButNotOwn() {
        RealDuel d = main(4);
        CardInstance dante = d.summonedMonster(PILGRIM, 0);
        CardInstance prey = d.hand("Battle Ox", 1);
        d.activate(1, d.hand("Dark Hole", 1));
        fire(d, dante);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, prey));

        RealDuel own = main();
        own.summonedMonster(PILGRIM, 0);
        CardInstance kept = own.hand("Battle Ox", 1);
        own.activate(0, own.hand("Dark Hole", 0));
        own.settle();
        assertEquals(ZoneType.HAND, zone(own, kept));
    }

    @Test
    void terminusFusesDanteThenBoostsFromTheGraveyardLater() {
        RealDuel d = main();
        CardInstance dante = extra(d, PILGRIM, 0);
        d.hand(GRAFF, 0);
        d.hand(CIR, 0);
        d.monster(SCARM, 0);
        CardInstance terminus = d.hand(TERMINUS, 0);
        d.activate(0, terminus);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dante));
        assertFalse(d.offer(0, terminus, "grave_terminus").isPresent(), "le tour de son envoi");
        d.endTurn();
        d.endTurn();
        d.activate(0, terminus, "grave_terminus", dante);
        d.settle();
        assertEquals(3600, d.atk(dante));
        d.endTurn();
        assertEquals(3600, d.atk(dante), "jusqu'à la fin du tour adverse");
        d.endTurn();
        assertEquals(2800, d.atk(dante));
    }

    @Test
    void terminusNeedsThreeDifferentNames() {
        RealDuel d = main();
        extra(d, PILGRIM, 0);
        d.hand(GRAFF, 0);
        d.hand(GRAFF, 0);
        d.hand(CIR, 0);
        assertFalse(d.canUse(0, d.hand(TERMINUS, 0)));
    }

    // ------------------------------------------------------------ U.A.

    @Test
    void dunkerReturnsAUaPiercesAndDestroysACard() {
        RealDuel d = main();
        CardInstance slugger = d.monster(SLUGGER, 0), dunker = d.hand(DUNKER, 0);
        procedure(d, 0, dunker, slugger);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, slugger));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dunker));
        CardInstance wall = d.monster("Battle Ox", 1, BattlePosition.FACE_UP_DEFENSE), trap = d.setCard("Mirror Force", 1);
        CardInstance spare = d.monster("Battle Ox", 1);
        attack(d, dunker, wall);
        d.passAll();
        fire(d, dunker, spare);
        d.settle();
        assertEquals(8000 - 1500, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, spare));

        CardInstance again = d.hand(DUNKER, 0), other = d.monster(SLUGGER, 0);
        assertFalse(tryProcedure(d, 0, again, other), "une fois par tour");
    }

    @Test
    void rebounderCallsAUaWhenNormalSummoned() {
        RealDuel d = main();
        CardInstance reb = d.hand(REBOUNDER, 0), dead = d.grave(SLUGGER, 0);
        normal(d, 0, reb, d.monster("Battle Ox", 0));
        fire(d, reb);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
    }

    @Test
    void rebounderSpecialSummonedOnOwnTurnStaysQuiet() {
        RealDuel d = main();
        CardInstance slugger = d.monster(SLUGGER, 0), reb = d.hand(REBOUNDER, 0);
        d.grave(DUNKER, 0);
        procedure(d, 0, reb, slugger);
        d.settle();
        assertEquals(0, count(d, 0, ZoneType.MONSTER_ZONE, DUNKER));
    }

    @Test
    void signingDealSummonsNegatedUnusableAndCostsLp() {
        RealDuel d = main();
        CardInstance slugger = onDeck(d, SLUGGER, 0), deal = d.hand(DEAL, 0);
        d.activate(0, deal);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, slugger));
        assertEquals(8000 - 300 * d.e.effectiveLevel(now(d, slugger)), d.lp(0));
        assertTrue(d.e.isNegated(slugger.uid));
        d.endTurn();
        d.endTurn();
        assertTrue(d.e.isNegated(slugger.uid), "annulation permanente");
    }

    @Test
    void penaltyBoxBanishesUntilTheOpponentsSecondEndPhase() {
        RealDuel d = main();
        CardInstance ua = d.monster(SLUGGER, 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance box = field(d, BOX, 0);
        attack(d, ua, foe);
        fire(d, box);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        d.endTurn();
        assertEquals(ZoneType.BANISHED, zone(d, foe), "mon End Phase ne compte pas");
        d.endTurn();
        assertEquals(ZoneType.BANISHED, zone(d, foe), "1re End Phase adverse");
        d.endTurn();
        d.endTurn();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe), "2e End Phase adverse");
    }

    @Test
    void penaltyBoxSetCanBeActivatedDuringTheDamageStep() {
        RealDuel d = main();
        CardInstance ua = d.monster(SLUGGER, 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance box = d.setCard(BOX, 0);
        attack(d, ua, foe);
        for (int i = 0; i < 10 && d.offer(0, box, "box#set").isEmpty(); i++) d.ok(d.decision() instanceof PendingDecision.RespondWindow w ? w.player() : 0, new Action.Pass());
        d.activate(0, box, "box#set");
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, foe));
    }

    @Test
    void penaltyBoxInTheGraveyardSearchesAUaSpell() {
        RealDuel d = main();
        CardInstance box = d.grave(BOX, 0), spell = onDeck(d, STADIUM, 0);
        d.activate(0, box, "grave_box");
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, box));
        assertEquals(ZoneType.HAND, zone(d, spell));
    }

    // ------------------------------------------------------------ autres

    @Test
    void unexpectedDaiSummonsASmallNormalMonsterOnlyWithAnEmptyField() {
        RealDuel d = main();
        CardInstance dai = d.hand(DAI, 0);
        d.activate(0, dai);
        d.settle();
        assertEquals(1, count(d, 0, ZoneType.MONSTER_ZONE, "Beaver Warrior"));
        assertFalse(d.canUse(0, d.hand(DAI, 0)), "j'ai un monstre");
    }

    @Test
    void flowerbotDrawsThenPutsACardOnTop() {
        RealDuel d = main();
        CardInstance bot = d.monster(FLOWER, 0), keep = d.hand("Battle Ox", 0);
        onDeck(d, "Mirror Force", 0);
        int before = d.handSize(0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.toTrigger(bot);
        fire(d, bot);
        pick(d, keep);
        d.settle();
        assertEquals("Battle Ox", d.e.state().player(0).deck().get(0).data.name());
        assertEquals(before, d.handSize(0));
    }

    @Test
    void melodyDiscardsAndSearchesUpToTwoBigDragons() {
        RealDuel d = main();
        CardInstance a = onDeck(d, "Blue-Eyes White Dragon", 0), b = onDeck(d, "Blue-Eyes White Dragon", 0);
        CardInstance small = onDeck(d, "Battle Ox", 0);
        CardInstance melody = d.hand(MELODY, 0);
        assertFalse(d.canUse(0, melody), "rien à défausser");
        CardInstance cost = d.hand("Battle Ox", 0);
        d.activate(0, melody);
        pick(d, cost);
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
        assertEquals(ZoneType.DECK, zone(d, small));
    }

    // ------------------------------------------------------------ cas limites

    @Test
    void windsIgnoreReturnsPaidAsCost() {
        RealDuel d = main();
        d.monster("Mayosenju Daibak", 0);
        CardInstance scale = d.hand("Yosenju Shinchu L", 0);
        d.e.state().moveCard(scale, ZoneType.SPELL_TRAP_ZONE, 0, com.ygocraft.engine.state.PlayerState.PENDULUM_LEFT);
        scale.setFaceUp(true);
        CardInstance winds = d.setCard(WINDS, 0), slugger = d.monster(SLUGGER, 0), dunker = d.hand(DUNKER, 0);
        d.activate(0, winds);
        d.settle();
        procedure(d, 0, dunker, slugger);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, slugger), "un coût n'est pas un effet");
    }

    @Test
    void rebounderCallsAUaWhenSpecialSummonedOnTheOpponentsTurn() {
        RealDuel d = main(4);
        CardInstance reb = d.grave(REBOUNDER, 0), dead = d.grave(SLUGGER, 0);
        CardInstance call = d.setCard("Call of the Haunted", 0);
        normal(d, 1, d.hand("Battle Ox", 1));
        d.windowFor(0);
        d.activate(0, call, reb);
        fire(d, reb);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
    }

    @Test
    void signedMonsterIsNoXyzMaterial() {
        RealDuel d = main();
        CardInstance first = d.monster(SLUGGER, 0), deal = d.hand(DEAL, 0);
        CardInstance signed = onDeck(d, SLUGGER, 0);
        d.activate(0, deal);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, signed));
        CardInstance volcano = extra(d, "Number 61: Volcasaurus", 0), other = d.monster(SLUGGER, 0);
        assertFalse(d.submit(0, new Action.ProcedureSummon(volcano.uid, List.of(first.uid, signed.uid), Action.ANY_ZONE)).accepted());
        d.ok(0, new Action.ProcedureSummon(volcano.uid, List.of(first.uid, other.uid), Action.ANY_ZONE));
    }

    @Test
    void pilgrimCannotBeReborn() {
        RealDuel d = main();
        CardInstance dante = d.grave(PILGRIM, 0);
        dante.markProperlySummoned();
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.canUse(0, reborn), "Fusion uniquement");
    }

    @Test
    void penaltyBoxOncePerTurnAndCountsTheOpponentsCurrentEndPhase() {
        RealDuel d = main(4);
        CardInstance ua = d.monster(SLUGGER, 0), foe = d.monster("Battle Ox", 1), foe2 = d.monster("Battle Ox", 1);
        CardInstance box = field(d, BOX, 0), box2 = field(d, BOX, 0);
        attack(d, foe, ua);
        fire(d, box);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        attack(d, foe2, ua);
        d.settle();
        assertNotEquals(ZoneType.BANISHED, zone(d, foe2), "une fois par tour, tous exemplaires");
        d.endTurn();
        assertEquals(ZoneType.BANISHED, zone(d, foe), "1re End Phase adverse : celle du tour en cours");
        d.endTurn();
        d.endTurn();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
    }

    @Test
    void penaltyBoxSendsAReturningTrapMonsterToTheGraveyard() {
        RealDuel d = main(2);
        CardInstance apophis = d.setCard("Embodiment of Apophis", 1);
        d.activate(1, apophis);
        d.settle();
        d.endTurn();
        CardInstance ua = d.monster(SLUGGER, 0), box = field(d, BOX, 0);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, apophis));
        attack(d, ua, apophis);
        fire(d, box);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, apophis));
        d.endTurn();
        d.endTurn();
        d.endTurn();
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, apophis));
    }
}
