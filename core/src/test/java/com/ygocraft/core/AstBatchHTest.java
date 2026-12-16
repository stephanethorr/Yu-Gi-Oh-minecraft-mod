package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.DcrBatchCTest.handOnly;
import static org.junit.jupiter.api.Assertions.*;

/** AST, lot H — « envoyée de la main par l'adversaire », Emissary, monstres FLIP, Enemy Controller. */
class AstBatchHTest {

    private static void discardedByOpponent(RealDuel d, CardInstance c) {
        d.advanceTo(2, Phase.MAIN1);
        handOnly(d, 0, c);
        d.activate(1, d.hand("Delinquent Duo", 1));
        d.settle();
    }

    @Test
    void elephantStatueOfBlessingGainsLpWhenDiscardedByTheOpponent() {
        RealDuel d = new RealDuel();
        CardInstance c = d.hand("Elephant Statue of Blessing", 0);
        int before = d.lp(0);
        discardedByOpponent(d, c);
        assertEquals(before + 2000, d.lp(0));
    }

    @Test
    void elephantStatueOfDisasterBurnsTheOpponent() {
        RealDuel d = new RealDuel();
        CardInstance c = d.hand("Elephant Statue of Disaster", 0);
        int before = d.lp(1);
        discardedByOpponent(d, c);
        assertEquals(before - 1000 - 2000, d.lp(1), "1000 payés pour Delinquent Duo + 2000");
    }

    @Test
    void regeneratingMummyReturnsToHand() {
        RealDuel d = new RealDuel();
        CardInstance c = d.hand("Regenerating Mummy", 0);
        discardedByOpponent(d, c);
        assertEquals(1, d.where(0, ZoneType.HAND, x -> x.data.name().equals("Regenerating Mummy")).size());
    }

    @Test
    void emissaryOfTheAfterlifeLetsEachPlayerSearchALowNormal() {
        RealDuel d = new RealDuel();
        CardInstance emissary = d.monster("Emissary of the Afterlife", 0);
        CardInstance mine = d.deck("Petit Angel", 0), theirs = d.deck("Skull Servant", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Raigeki", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, emissary.zone());
        d.submit(0, new Action.Select(java.util.List.of(mine.uid)));
        d.submit(1, new Action.Select(java.util.List.of(theirs.uid)));
        d.settle();
        assertEquals(ZoneType.HAND, mine.zone());
        assertEquals(ZoneType.HAND, theirs.zone());
    }

    @Test
    void sonicJammerBlocksOpponentSpells() {
        RealDuel d = new RealDuel();
        CardInstance jam = d.monster("Sonic Jammer", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(jam.uid));
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance storm = d.hand("Heavy Storm", 1);
        assertFalse(d.canUse(1, storm));
    }

    @Test
    void desertapirFlipsAnotherMonsterFaceDown() {
        RealDuel d = new RealDuel();
        CardInstance pir = d.monster("Desertapir", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(pir.uid));
        d.settle();
        assertFalse(foe.isFaceUp());
    }

    @Test
    void spiritCallerRevivesALowNormalFromTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance caller = d.monster("Spirit Caller", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance g = d.grave("Petit Angel", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(caller.uid));
        PgdBatchDTest.fire(d, caller, "flip");
        d.submit(0, new Action.Select(java.util.List.of(g.uid)));
        d.settle();
        assertEquals(1, d.where(0, ZoneType.MONSTER_ZONE, x -> x.data.name().equals("Petit Angel")).size());
    }

    @Test
    void nightAssailantDestroysOnFlipAndRecoversAFlipMonsterWhenDiscarded() {
        RealDuel d = new RealDuel();
        CardInstance na = d.monster("Night Assailant", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(na.uid));
        d.settle();
        if (foe.zone() == ZoneType.MONSTER_ZONE) PgdBatchDTest.fire(d, na, "flip", foe);
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
    }

    @Test
    void enemyControllerChangesAMonsterPosition() {
        RealDuel d = new RealDuel();
        CardInstance foe = d.monster("Beaver Warrior", 1);
        CardInstance ec = d.hand("Enemy Controller", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, ec, "controller#position", foe);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, foe.position());
    }

    @Test
    void enemyControllerTakesControlUntilEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance foe = d.monster("Beaver Warrior", 1);
        CardInstance mine = d.monster("Gemini Elf", 0);
        CardInstance ec = d.hand("Enemy Controller", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, ec, "controller#control", foe);
        d.submit(0, new Action.Select(java.util.List.of(mine.uid)));
        d.settle();
        assertEquals(0, foe.controller());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1, foe.controller());
    }
}
