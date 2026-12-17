package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.decision.PendingDecision;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.MfcBatchATest.pick;
import static org.junit.jupiter.api.Assertions.*;

/** FET, lot A : Magies / Pièges ponctuels. */
class FetBatchATest {

    /** Passe les fenêtres jusqu'à ce que {@code p} puisse répondre. */
    static void windowFor(RealDuel d, int p) {
        for (int i = 0; i < 10; i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) {
                if (w.player() == p) return;
                d.ok(w.player(), new Action.Pass());
            } else fail("pas de fenêtre pour " + p + " : " + d.decision());
        }
    }

    @Test
    void lightningVortexDestroysOnlyFaceUpOpponentMonsters() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Mystical Elf", 1);
        CardInstance hidden = d.monster("Dark Gray", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Lightning Vortex", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(elf.uid).zone());
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(hidden.uid).zone());
    }

    @Test
    void meteorOfDestructionInflicts1000() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Meteor of Destruction", 0));
        d.settle();
        assertEquals(7000, d.lp(1));
    }

    @Test
    void featherOfThePhoenixCanReturnTheDiscardedCard() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance dm = d.hand("Dark Magician", 0);
        d.grave("Mystical Elf", 0);
        d.activate(0, d.hand("A Feather of the Phoenix", 0));
        pick(d, dm);                                   // coût
        pick(d, dm);                                   // cible choisie après le coût
        d.settle();
        assertEquals("Dark Magician", d.e.state().player(0).deck().getFirst().data.name());
    }

    @Test
    void phoenixWingWindBlastPutsAnOpponentCardOnTopOfTheDeck() {
        RealDuel d = new RealDuel();
        CardInstance foe = d.monster("Mystical Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.setCard("Phoenix Wing Wind Blast", 0), foe);
        d.settle();
        assertEquals("Mystical Elf", d.e.state().player(1).deck().getFirst().data.name());
    }

    @Test
    void threateningRoarStopsAttackDeclarations() {
        RealDuel d = new RealDuel();
        CardInstance roar = d.setCard("Threatening Roar", 0);
        CardInstance elf = d.monster("Mystical Elf", 1), gray = d.monster("Dark Gray", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(elf.uid, Action.DeclareAttack.DIRECT));
        windowFor(d, 0);
        d.activate(0, roar);           // l'attaque déjà déclarée continue
        d.settle();
        assertFalse(d.submit(1, new Action.DeclareAttack(gray.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void ddDynamiteCountsOpponentBanishedCards() {
        RealDuel d = new RealDuel();
        for (String n : new String[]{"Mystical Elf", "Dark Gray"}) d.e.state().moveCard(d.grave(n, 1), ZoneType.BANISHED, 1, -1);
        CardInstance dyn = d.setCard("D.D. Dynamite", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, dyn);
        d.settle();
        assertEquals(8000 - 600, d.lp(1));
    }

    @Test
    void assaultOnGhqDestroysYourMonsterThenMillsTwo() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Dark Gray", 0);
        CardInstance ghq = d.setCard("Assault on GHQ", 0);
        d.advanceTo(1, Phase.MAIN1);
        int grave = d.graveSize(1);
        d.activate(0, ghq, mine);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(mine.uid).zone());
        assertEquals(grave + 2, d.graveSize(1));
    }

    @Test
    void elementalBurstNeedsOneOfEachAttributeThenClearsTheOpponentSide() {
        RealDuel d = new RealDuel();
        CardInstance wind = d.monster("Harpie Lady", 0), water = d.monster("Turtle Tiger", 0), fire = d.monster("Flame Manipulator", 0);
        CardInstance earth = d.monster("Silver Fang", 0), earth2 = d.monster("Giant Soldier of Stone", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);
        CardInstance trap = d.setCard("Threatening Roar", 1);
        CardInstance burst = d.setCard("Elemental Burst", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, burst);
        var q = LodBatchBTest.question(d);
        assertFalse(d.submit(0, new Action.Select(java.util.List.of(wind.uid, water.uid, earth.uid, earth2.uid))).accepted(), "2 EARTH : refusé");
        if (!(d.decision() instanceof PendingDecision.SelectCards)) d.activate(0, burst);
        pick(d, wind, water, fire, earth);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(elf.uid).zone());
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(trap.uid).zone());
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(earth2.uid).zone());
        assertNotNull(q);
    }

    @Test
    void elementalBurstIsNotOfferedWithoutAllFourAttributes() {
        RealDuel d = new RealDuel();
        d.monster("Harpie Lady", 0); d.monster("Turtle Tiger", 0); d.monster("Silver Fang", 0); d.monster("Giant Soldier of Stone", 0);
        CardInstance burst = d.setCard("Elemental Burst", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, burst));
    }

    @Test
    void forcedCeasefireStopsTrapActivationsThisTurn() {
        RealDuel d = new RealDuel();
        CardInstance roar = d.setCard("Threatening Roar", 0);
        CardInstance ceasefire = d.setCard("Forced Ceasefire", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.canUse(0, roar));
        d.activate(0, ceasefire);
        d.settle();
        assertFalse(d.canUse(0, roar));
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(d.canUse(0, roar), "fini au tour suivant");
    }

    @Test
    void goodGoblinHousekeepingDrawsOnePlusCopiesThenReturnsOne() {
        RealDuel d = new RealDuel();
        d.grave("Good Goblin Housekeeping", 0);
        CardInstance ggh = d.setCard("Good Goblin Housekeeping", 0);
        d.advanceTo(1, Phase.MAIN1);
        int hand = d.handSize(0);
        d.activate(0, ggh);
        d.settle();
        assertEquals(hand + 2 - 1, d.handSize(0));
    }

    @Test
    void bigMarchOfAnimalsCountsYourBeasts() {
        RealDuel d = new RealDuel();
        CardInstance a = d.monster("Silver Fang", 0), b = d.monster("Dark Gray", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("The Big March of Animals", 0));
        d.settle();
        assertEquals(1200 + 400, d.atk(a));
        assertEquals(800 + 400, d.atk(b));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1200, d.atk(a), "jusqu'à la fin du tour");
    }

    private static RealDuel penaltyDuel() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        d.e.state().moveCard(d.e.state().player(1).hand().getFirst(), ZoneType.GRAVEYARD, 1, -1);
        assertEquals(4, d.handSize(1));
        return d;
    }

    @Test
    void penaltyGameCanSkipTheOpponentsNextDraw() {
        RealDuel d = penaltyDuel();
        CardInstance pg = d.setCard("Penalty Game!", 0);
        d.activate(0, pg, "pgame#nodraw");
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(4, d.handSize(1), "pas de pioche");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(5, d.handSize(1), "seulement la prochaine");
    }

    @Test
    void penaltyGameCanLockOpponentSpellsAndTraps() {
        RealDuel d = penaltyDuel();
        CardInstance foeTrap = d.setCard("Threatening Roar", 1);
        CardInstance pg = d.setCard("Penalty Game!", 0);
        d.activate(0, pg, "pgame#nospell");
        d.settle();
        d.activate(0, d.hand("Meteor of Destruction", 0));
        windowFor(d, 1);
        assertFalse(d.canUse(1, foeTrap));
    }

    @Test
    void penaltyGameNeedsExactlyFourCards() {
        RealDuel d = new RealDuel();
        CardInstance pg = d.setCard("Penalty Game!", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, pg));
    }

    @Test
    void beastSoulSwapSwapsForABeastOfTheSameLevel() {
        RealDuel d = new RealDuel();
        CardInstance fang = d.monster("Silver Fang", 0);
        CardInstance gray = d.hand("Dark Gray", 0);
        d.hand("Frenzied Panda", 0);                    // Niveau 4 : pas proposé
        CardInstance swap = d.setCard("Beast Soul Swap", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, swap, fang);
        d.passAll();
        var q = LodBatchBTest.question(d);
        assertEquals(2, q.candidates().size(), "Dark Gray et Silver Fang revenue");
        pick(d, gray);
        d.settle();
        assertEquals(ZoneType.HAND, d.e.state().card(fang.uid).zone());
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(gray.uid).zone());
    }
}
