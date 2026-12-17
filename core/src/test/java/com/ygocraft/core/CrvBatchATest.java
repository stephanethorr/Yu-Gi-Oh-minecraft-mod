package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.AstBatchJTest.procedure;
import static com.ygocraft.core.PgdBatchBTest.emptyHand;
import static org.junit.jupiter.api.Assertions.*;

/** CRV, lot A : main vide et conditions simples. */
class CrvBatchATest {

    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    @Test
    void cyberDragonNeedsOnlyTheOpponentToControlAMonster() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance cd = d.hand("Cyber Dragon", 0);
        assertFalse(procedure(d, cd), "aucun monstre adverse");
        d.monster("Beaver Warrior", 1);
        CardInstance mine = d.monster("Beaver Warrior", 0);
        assertFalse(procedure(d, cd), "je contrôle aussi un monstre");
        d.e.state().moveCard(mine, ZoneType.GRAVEYARD, 0, -1);
        assertTrue(procedure(d, cd));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, cd));
    }

    @Test
    void bubblemanSummonsAloneAndDrawsTwoWhenAlone() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        emptyHand(d, 0);
        CardInstance extra = d.hand("Beaver Warrior", 0);
        CardInstance bubble = d.hand("Elemental HERO Bubbleman", 0);
        assertFalse(procedure(d, bubble), "pas la seule carte de la main");
        d.e.state().moveCard(extra, ZoneType.DECK, 0, -1);
        assertTrue(procedure(d, bubble));
        d.ok(0, new Action.Select(java.util.List.of(0)));        // position : Attaque
        PgdBatchDTest.fire(d, bubble, "bubble");
        d.settle();
        assertEquals(2, d.handSize(0));
    }

    @Test
    void bubblemanCannotDrawWithAnotherCardOnTheField() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        emptyHand(d, 0);
        d.setCard("Mystical Space Typhoon", 0);
        CardInstance bubble = d.hand("Elemental HERO Bubbleman", 0);
        assertTrue(procedure(d, bubble));
        d.settle();
        assertEquals(0, d.handSize(0), "déclencheur non proposé");
    }

    @Test
    void cyclopeanGainsAtkOnlyWithAnEmptyHand() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance cy = d.monster("Cybernetic Cyclopean", 0);
        assertEquals(1400, d.atk(cy));
        emptyHand(d, 0);
        assertEquals(2400, d.atk(cy));
    }

    @Test
    void mechanicalHoundStopsOpponentSpellsWhileItsHandIsEmpty() {
        RealDuel d = new RealDuel();
        d.advanceTo(2, Phase.MAIN1);
        d.monster("Mechanical Hound", 0);
        CardInstance pot = d.hand("Pot of Greed", 1);
        assertTrue(d.canUse(1, pot), "main du Hound non vide");
        emptyHand(d, 0);
        assertFalse(d.canUse(1, pot));
    }

    @Test
    void cyberArchfiendDrawsAnExtraCardThenDiesWithAHand() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        emptyHand(d, 0);
        CardInstance arch = d.monster("Cyber Archfiend", 0);
        d.toTrigger(arch);                                         // début de la Draw Phase du tour 3, avant la pioche
        assertEquals(3, d.e.state().turnNumber());
        assertEquals(0, d.handSize(0));
        PgdBatchDTest.fire(d, arch, "draw");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(2, d.handSize(0), "1 + la pioche normale");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, arch), "détruit en End Phase avec une main");
    }

    @Test
    void fireDartsNeedsAnEmptyHandAndRollsThreeDice() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance darts = d.setCard("Fire Darts", 0);
        assertFalse(d.canUse(0, darts));
        emptyHand(d, 0);
        d.activate(0, darts);
        d.settle();
        assertTrue(d.lp(1) >= 8000 - 1800 && d.lp(1) <= 8000 - 300, "3d6 × 100 : " + d.lp(1));
    }

    @Test
    void magicalExplosionCountsSpellsInTheGraveyard() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        emptyHand(d, 0);
        d.grave("Pot of Greed", 0);
        d.grave("Mystical Space Typhoon", 0);
        d.grave("Beaver Warrior", 0);
        d.activate(0, d.setCard("Magical Explosion", 0));
        d.settle();
        assertEquals(7600, d.lp(1));
    }

    @Test
    void potOfGenerosityReturnsTwoCardsToTheDeck() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        int hand = d.handSize(0), deck = d.e.state().player(0).deck().size();
        d.activate(0, d.hand("Pot of Generosity", 0));
        d.settle();
        assertEquals(hand - 2, d.handSize(0));
        assertEquals(deck + 2, d.e.state().player(0).deck().size());
        emptyHand(d, 0);
        d.hand("Beaver Warrior", 0);
        assertFalse(d.canUse(0, d.hand("Pot of Generosity", 0)), "1 seule autre carte en main");
    }

    @Test
    void systemDownBanishesFaceUpMachinesOnTheFieldAndInTheGraveyard() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance up = d.monster("Cyber Dragon", 1), down = d.monster("Cyber Dragon", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance gy = d.grave("Cyber Dragon", 1), beaver = d.monster("Beaver Warrior", 1);
        d.activate(0, d.setCard("System Down", 0));
        d.settle();
        assertEquals(7000, d.lp(0));
        assertEquals(ZoneType.BANISHED, zone(d, up));
        assertEquals(ZoneType.BANISHED, zone(d, gy));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, down), "face verso : Type inconnu");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beaver));
    }

    @Test
    void desCroakingNeedsThreeFaceUpDesFrogs() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        d.monster("Des Frog", 0);
        d.monster("Des Frog", 0);
        CardInstance third = d.monster("Des Frog", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance m = d.monster("Beaver Warrior", 1), s = d.setCard("Mystical Space Typhoon", 1);
        CardInstance croak = d.setCard("Des Croaking", 0);
        assertFalse(d.canUse(0, croak), "la 3e est face verso");
        third.setPosition(BattlePosition.FACE_UP_ATTACK);
        d.activate(0, croak);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, m));
        assertEquals(ZoneType.GRAVEYARD, zone(d, s));
    }

    @Test
    void ebonMagicianCurranBurnsPerOpponentMonsterInOwnStandby() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        d.monster("Ebon Magician Curran", 0);
        d.monster("Beaver Warrior", 1);
        d.monster("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(8000, d.lp(1), "pas pendant la Standby adverse");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(7400, d.lp(1));
    }
}
