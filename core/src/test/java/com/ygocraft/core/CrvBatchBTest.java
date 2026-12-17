package com.ygocraft.core;

import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.MfcBatchATest.pick;
import static org.junit.jupiter.api.Assertions.*;

/** CRV, lot B : coût Sacrifice/défausse + effet direct. */
class CrvBatchBTest {

    private static RealDuel main1() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        return d;
    }

    private static CardInstance inGrave(RealDuel d, int p, String name) {
        return d.e.state().player(p).graveyard().stream().filter(c -> c.data.name().equals(name)).findFirst().orElseThrow();
    }

    /** Carte posée sur le dessus du Deck de {@code p} (nouvelle instance). */
    private static CardInstance onTop(RealDuel d, String name, int p) {
        return d.e.state().moveCard(d.hand(name, p), ZoneType.DECK, p, 0);
    }

    @Test
    void kuroganeRevivesAnEarthMonsterButNotTheTributedOne() {
        RealDuel d = main1();
        CardInstance beaver = d.grave("Beaver Warrior", 0);
        CardInstance giant = d.monster("Giant Soldier of Stone", 0);
        d.activate(0, d.setCard("Spiritual Earth Art - Kurogane", 0));
        pick(d, giant);                                            // coût
        CardInstance tributed = inGrave(d, 0, "Giant Soldier of Stone");
        assertFalse(LodBatchBTest.question(d).candidates().contains(tributed.uid), "le Sacrifié est exclu");
        pick(d, beaver);                                           // cible choisie après le coût
        d.settle();
        assertNotNull(d.onField(0, "Beaver Warrior"));
    }

    @Test
    void aoiSendsAChosenCardFromTheOpponentsHand() {
        RealDuel d = main1();
        CardInstance fish = d.monster("7 Colored Fish", 0);
        CardInstance dm = d.hand("Dark Magician", 1);
        d.activate(0, d.setCard("Spiritual Water Art - Aoi", 0));
        pick(d, fish);                                             // coût
        d.passAll();
        pick(d, dm);
        d.settle();
        assertEquals("Dark Magician", inGrave(d, 1, "Dark Magician").data.name());
    }

    @Test
    void kurenaiInflictsTheOriginalAtkOfTheTributedFireMonster() {
        RealDuel d = main1();
        d.monster("Flame Manipulator", 0);
        d.activate(0, d.setCard("Spiritual Fire Art - Kurenai", 0));
        d.settle();
        assertEquals(8000 - 900, d.lp(1));
    }

    @Test
    void miyabiPutsAnOpponentCardOnTheBottomOfTheDeck() {
        RealDuel d = main1();
        CardInstance harpie = d.monster("Harpie Lady", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.activate(0, d.setCard("Spiritual Wind Art - Miyabi", 0));
        pick(d, harpie);
        pick(d, elf);
        d.settle();
        assertEquals("Mystical Elf", d.e.state().player(1).deck().getLast().data.name());
    }

    @Test
    void risingEnergyGivesFifteenHundredAtkUntilTheEndPhase() {
        RealDuel d = main1();
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        CardInstance dm = d.hand("Dark Magician", 0);
        d.activate(0, d.setCard("Rising Energy", 0));
        pick(d, dm);
        pick(d, beaver);
        d.settle();
        assertEquals(1200 + 1500, d.atk(beaver));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1200, d.atk(beaver));
    }

    @Test
    void cyberneticMagicianSetsAtkToTwoThousand() {
        RealDuel d = main1();
        CardInstance mag = d.monster("Cybernetic Magician", 0);
        CardInstance foe = d.monster("Dark Magician", 1);
        CardInstance fodder = d.hand("Beaver Warrior", 0);
        d.activate(0, mag, foe);
        pick(d, fodder);                                           // coût : défausse
        d.settle();
        assertEquals(2000, d.atk(foe));
        inGrave(d, 0, "Beaver Warrior");                           // défaussé
    }

    @Test
    void shiensSpyLendsAMonsterUntilTheEndPhase() {
        RealDuel d = main1();
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        d.activate(0, d.hand("Shien's Spy", 0), beaver);
        d.settle();
        assertEquals(1, d.e.state().card(beaver.uid).controller());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(0, d.e.state().card(beaver.uid).controller(), "rendu à la fin du tour");
    }

    @Test
    void aRivalAppearsSummonsAMonsterOfTheSameLevel() {
        RealDuel d = main1();
        CardInstance elf = d.monster("Mystical Elf", 1);           // Niveau 4
        CardInstance fish = d.hand("7 Colored Fish", 0);           // Niveau 4
        CardInstance dm = d.hand("Dark Magician", 0);              // Niveau 7
        d.activate(0, d.setCard("A Rival Appears!", 0), elf);
        d.passAll();
        assertFalse(LodBatchBTest.question(d).candidates().contains(dm.uid), "Niveau différent");
        pick(d, fish);
        d.settle();
        assertNotNull(d.onField(0, "7 Colored Fish"));
    }

    @Test
    void conscriptionTakesASummonableMonsterElseGivesTheCard() {
        RealDuel d = main1();
        onTop(d, "Mystical Elf", 1);
        d.activate(0, d.setCard("Conscription", 0));
        d.settle();
        CardInstance elf = d.onField(1, "Mystical Elf");                 // onField = propriétaire
        assertNotNull(elf);
        assertEquals(0, elf.controller(), "Invoqué de mon côté");

        int hand = d.handSize(1);
        onTop(d, "Pot of Greed", 1);
        d.activate(0, d.setCard("Conscription", 0));
        d.settle();
        assertEquals(hand + 1, d.handSize(1));
        assertTrue(d.e.state().player(1).hand().stream().anyMatch(c -> c.data.name().equals("Pot of Greed")));
    }
}
