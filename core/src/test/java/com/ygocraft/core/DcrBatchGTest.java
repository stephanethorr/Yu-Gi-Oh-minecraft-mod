package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.MfcBatchATerTest.windowFor;
import static org.junit.jupiter.api.Assertions.*;

/** DCR, 24g-4b-2 lot G — Exodia Necross, Berserk Dragon, Mirage Knight (+ leurs cartes), Lunatite, Blast Held by a Tribute. */
class DcrBatchGTest {

    private static final List<String> EXODIA = List.of("Exodia the Forbidden One", "Right Arm of the Forbidden One",
            "Left Arm of the Forbidden One", "Right Leg of the Forbidden One", "Left Leg of the Forbidden One");

    // ================================================================== Contract with Exodia / Exodia Necross

    @Test
    void contractWithExodiaNeedsAllFivePiecesInTheGraveyard() {
        RealDuel d = new RealDuel();
        EXODIA.subList(0, 4).forEach(n -> d.grave(n, 0));
        d.advanceTo(1, Phase.MAIN1);
        CardInstance necross = d.hand("Exodia Necross", 0);
        CardInstance contract = d.hand("Contract with Exodia", 0);
        assertFalse(d.canUse(0, contract), "il manque une pièce");
        d.grave(EXODIA.get(4), 0);
        assertTrue(d.canUse(0, contract));
        d.activate(0, contract);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, necross.zone());
    }

    @Test
    void exodiaNecrossCannotBeSummonedByAnyOtherMeans() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance necross = d.hand("Exodia Necross", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(necross.uid, List.of(), Action.ANY_ZONE)).accepted());
        assertFalse(d.submit(0, new Action.SetMonster(necross.uid, List.of(), Action.ANY_ZONE)).accepted());
    }

    @Test
    void exodiaNecrossSurvivesBattleAndSpellsAndGainsAtkEachStandby() {
        RealDuel d = new RealDuel();
        EXODIA.forEach(n -> d.grave(n, 0));
        CardInstance necross = d.monster("Exodia Necross", 0);
        necross.markProperlySummoned();
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, necross.zone(), "Dark Hole : indestructible par les effets de Magie");
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, necross.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, necross.zone(), "indestructible au combat");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(1800 + 500, d.e.effectiveAtk(necross), "+500 ATK à la Standby Phase");
    }

    @Test
    void exodiaNecrossIsDestroyedAtStandbyWhenAPieceIsMissing() {
        RealDuel d = new RealDuel();
        EXODIA.subList(0, 4).forEach(n -> d.grave(n, 0));
        CardInstance necross = d.monster("Exodia Necross", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, necross.zone());
    }

    // ================================================================== A Deal with Dark Ruler / Berserk Dragon

    @Test
    void aDealWithDarkRulerNeedsALevelEightMonsterSentToTheGraveyardThisTurn() {
        RealDuel d = new RealDuel();
        CardInstance blue = d.monster("Blue-Eyes White Dragon", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance berserk = d.deck("Berserk Dragon", 0);
        CardInstance deal = d.hand("A Deal with Dark Ruler", 0);
        assertFalse(d.canUse(0, deal), "rien envoyé au Cimetière");
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, blue.zone());
        assertTrue(d.canUse(0, deal));
        d.activate(0, deal);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, berserk.zone());
    }

    @Test
    void berserkDragonCanOnlyBeSummonedByTheDealAndLosesAtkEachEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance berserk = d.monster("Berserk Dragon", 0);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(3500 - 500, d.e.effectiveAtk(berserk), "−500 à la fin du tour 1");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(3500 - 500, d.e.effectiveAtk(berserk), "pas à l'End Phase adverse");
        d.advanceTo(3, Phase.END);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(3500 - 1000, d.e.effectiveAtk(berserk));
    }

    @Test
    void berserkDragonIsRefusedFromTheHandOutsideItsProcedure() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance berserk = d.hand("Berserk Dragon", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(berserk.uid, List.of(), Action.ANY_ZONE)).accepted());
    }

    // ================================================================== Dark Flare Knight / Mirage Knight

    @Test
    void darkFlareKnightSummonsMirageKnightWhenDestroyedByBattleAndSavesYourLifePoints() {
        RealDuel d = new RealDuel();
        CardInstance knight = d.monster("Dark Flare Knight", 0);
        CardInstance mirage = d.deck("Mirage Knight", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, knight.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, knight.zone());
        assertEquals(8000, d.lp(0), "aucun dommage de combat");
        assertEquals(ZoneType.MONSTER_ZONE, mirage.zone());
    }

    @Test
    void mirageKnightGainsTheOpponentsOriginalAtkOnlyDuringDamageCalculation() {
        RealDuel d = new RealDuel();
        CardInstance mirage = d.monster("Mirage Knight", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        assertEquals(2800, d.e.effectiveAtk(mirage), "hors combat : ATK de base");
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, mirage.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, foe.zone(), "2800 + 2500 contre 2500");
        assertEquals(ZoneType.MONSTER_ZONE, mirage.zone());
        assertEquals(8000 - 0, d.lp(0), "l'attaquant subit 2800 + 2500 − 2500 = 2800");
        assertEquals(8000 - 2800, d.lp(1));
    }

    @Test
    void mirageKnightIsBanishedAtTheEndPhaseOfATurnItWasAttackedInOrAttacked() {
        RealDuel d = new RealDuel();
        CardInstance mirage = d.monster("Mirage Knight", 0);
        CardInstance foe = d.monster("Petit Angel", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, mirage.uid));
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, mirage.zone());
    }

    @Test
    void mirageKnightStaysIfItNeverBattled() {
        RealDuel d = new RealDuel();
        CardInstance mirage = d.monster("Mirage Knight", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, mirage.zone());
    }

    // ================================================================== Lunatite

    @Test
    void lunatiteEquipsToAnyMonsterAndMakesItUnaffectedByTheOpponentsSpells() {
        RealDuel d = new RealDuel();
        CardInstance lunatite = d.monster("Metallizing Parasite - Lunatite", 0);
        CardInstance host = d.monster("Celtic Guardian", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, lunatite, "union_equip", host);
        d.settle();
        assertEquals(host.uid, lunatite.equippedToUid());
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Dark Hole", 1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, host.zone(), "insensible aux Magies de l'adversaire");
    }

    @Test
    void lunatiteHostStillFeelsItsOwnControllersSpells() {
        RealDuel d = new RealDuel();
        CardInstance lunatite = d.monster("Metallizing Parasite - Lunatite", 0);
        CardInstance host = d.monster("Celtic Guardian", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, lunatite, "union_equip", host);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, host.zone(), "ses propres Magies l'affectent");
    }

    // ================================================================== Blast Held by a Tribute

    @Test
    void blastHeldByATributeDestroysTheAttackPositionMonstersOfATributeSummonerAndInflicts1000() {
        RealDuel d = new RealDuel();
        CardInstance blast = d.setCard("Blast Held by a Tribute", 0);
        CardInstance fodder = d.monster("Beaver Warrior", 1);
        CardInstance other = d.monster("Celtic Guardian", 1);
        CardInstance wall = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance skull = d.hand("Summoned Skull", 1);
        d.ok(1, new Action.NormalSummon(skull.uid, List.of(fodder.uid), Action.ANY_ZONE));
        d.settle();
        skull.setTurnPlaced(0);
        d.ok(1, new Action.NextPhase());
        d.settle();
        d.ok(1, new Action.DeclareAttack(skull.uid, Action.DeclareAttack.DIRECT));
        windowFor(d, 0);
        d.activate(0, blast);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, skull.zone());
        assertEquals(ZoneType.GRAVEYARD, other.zone());
        assertEquals(ZoneType.MONSTER_ZONE, wall.zone(), "Position de Défense : épargné");
        assertEquals(7000, d.lp(1));
    }

    @Test
    void blastHeldByATributeIsNotOfferedAgainstAMonsterThatWasNotTributeSummoned() {
        RealDuel d = new RealDuel();
        CardInstance blast = d.setCard("Blast Held by a Tribute", 0);
        CardInstance plain = d.monster("Celtic Guardian", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(plain.uid, Action.DeclareAttack.DIRECT));
        windowFor(d, 0);
        assertTrue(d.offer(0, blast).isEmpty());
    }
}
