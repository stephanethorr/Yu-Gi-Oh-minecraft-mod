package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** AST, lot G — famille « Sarcophagus ». */
class AstBatchGTest {

    private static CardInstance first(RealDuel d) {
        CardInstance first = d.setCard("The First Sarcophagus", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, first);
        d.settle();
        assertTrue(first.isFaceUp());
        return first;
    }

    @Test
    void sarcophagiCannotBePlacedByThePlayer() {
        RealDuel d = new RealDuel();
        CardInstance second = d.hand("The Second Sarcophagus", 0), third = d.hand("The Third Sarcophagus", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, second));
        assertFalse(d.canUse(0, third));
        assertFalse(d.submit(0, new Action.SetSpellTrap(second.uid, -1)).accepted());
    }

    @Test
    void firstSarcophagusPlacesTheNextCardEachOpponentEndPhaseThenSummonsThePharaoh() {
        RealDuel d = new RealDuel();
        CardInstance second = d.deck("The Second Sarcophagus", 0), third = d.hand("The Third Sarcophagus", 0);
        CardInstance spirit = d.hand("Spirit of the Pharaoh", 0);
        CardInstance first = first(d);
        d.advanceTo(3, Phase.MAIN1);                         // fin du tour 2 (adversaire) : place « Second »
        assertEquals(ZoneType.SPELL_TRAP_ZONE, second.zone());
        assertEquals(ZoneType.HAND, third.zone(), "un seul placement par End Phase");
        assertTrue(second.isFaceUp());
        d.advanceTo(5, Phase.MAIN1);                         // fin du tour 4 : place « Third » puis Invoque le Pharaon
        assertEquals(ZoneType.MONSTER_ZONE, spirit.zone());
        for (CardInstance c : List.of(first, second, third)) assertEquals(ZoneType.GRAVEYARD, c.zone(), c.data.name());
    }

    @Test
    void removingOneSarcophagusSendsTheOthersToTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance second = d.deck("The Second Sarcophagus", 0);
        CardInstance first = first(d);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, second.zone());
        CardInstance storm = d.hand("Heavy Storm", 1);
        d.activate(1, storm);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, first.zone());
        assertEquals(ZoneType.GRAVEYARD, second.zone());
    }

    @Test
    void pharaohCannotBeSummonedByOtherMeansAndRevivesZombies() {
        RealDuel d = new RealDuel();
        CardInstance spirit = d.hand("Spirit of the Pharaoh", 0);
        d.grave("Skull Servant", 0);
        d.grave("Skull Servant", 0);
        d.grave("Beaver Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.NormalSummon(spirit.uid, List.of())).accepted(), "ni Invocation Normale");
        assertFalse(d.submit(0, new Action.SetMonster(spirit.uid, List.of())).accepted(), "ni Pose");
        CardInstance second = d.deck("The Second Sarcophagus", 0), third = d.deck("The Third Sarcophagus", 0);
        first(d);
        d.advanceTo(3, Phase.MAIN1);
        d.toTrigger(spirit);
        assertEquals(ZoneType.MONSTER_ZONE, spirit.zone());
        PgdBatchDTest.fire(d, spirit, "pharaoh");
        d.passAll();
        d.ok(0, new Action.Select(d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("Skull Servant")).stream().map(c -> c.uid).toList()));
        d.settle();
        long zombies = d.e.state().player(0).monsters().stream().filter(m -> m.data.name().equals("Skull Servant")).count();
        assertEquals(2, zombies, "les 2 Zombies Normaux de Niveau ≤ 2 ; pas le Beaver Warrior");
        assertNotNull(second);
        assertNotNull(third);
    }
}
