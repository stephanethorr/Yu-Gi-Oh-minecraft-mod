package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Écarts de fidélité, lot H : TLM et CRV (référence EDOPro). */
class FidGapsHTest {

    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static void attack(RealDuel d, int p, CardInstance a, CardInstance t) {
        d.ok(p, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid));
    }

    /** Magie/Piège déjà face recto du joueur 1. */
    private static CardInstance faceUp(RealDuel d, String name) {
        CardInstance c = d.setCard(name, 1);
        c.setFaceUp(true);
        return c;
    }

    // ================================================================== TLM

    @Test
    void ancientGearOnlyStopsCardActivations() {
        for (String gear : List.of("Ancient Gear Soldier", "Ancient Gear Beast", "Ancient Gear Golem")) {
            RealDuel d = new RealDuel();
            CardInstance attacker = d.monster(gear, 0), force = d.setCard("Mirror Force", 1);
            CardInstance lair = faceUp(d, "Skull Lair");
            for (int i = 0; i < 8; i++) d.grave("Beaver Warrior", 1);
            d.toBattle(3);
            attack(d, 0, attacker, null);
            assertFalse(d.canUse(1, force), gear);
            assertTrue(d.canUse(1, lair), gear + " : effet d'un Piège déjà face recto");
        }
    }

    @Test
    void criosphinxMakesAPlayerDiscardOnceForTwoMonsters() {
        RealDuel d = new RealDuel();
        d.monster("Criosphinx", 0);
        CardInstance sphinx = d.monster("Guardian Sphinx", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.monster("Summoned Skull", 1);
        d.monster("Mystical Elf", 1);
        d.advanceTo(3, Phase.MAIN1);
        int hand = d.handSize(1), grave = d.graveSize(1);
        d.ok(0, new Action.FlipSummon(sphinx.uid));
        d.settle();
        assertEquals(hand + 2 - 1, d.handSize(1));
        assertEquals(grave + 1, d.graveSize(1));
    }

    @Test
    void loneWolfIgnoresTheAurasOfOpponentMonsters() {
        RealDuel d = new RealDuel();
        CardInstance monk = d.monster("Monk Fighter", 0), wolf = d.setCard("Lone Wolf", 0);
        d.monster("Milus Radiant", 1);                                      // Terre : +500
        d.advanceTo(3, Phase.MAIN1);
        int base = monk.data.monster().atk();
        assertEquals(base + 500, d.atk(monk));
        d.activate(0, wolf, monk);
        d.settle();
        assertEquals(base, d.atk(monk));
        d.monster("Milus Radiant", 0);
        assertEquals(base + 500, d.atk(monk), "vos propres monstres l'affectent");
    }

    @Test
    void graveLureLeavesTheCardFaceUpInTheDeck() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance top = d.e.state().player(1).deck().getFirst();
        d.activate(0, d.setCard("Grave Lure", 0));
        d.settle();
        d.e.state().reorderDeckTop(1, List.of(top));                         // sa place se voit quand elle arrive sur le dessus
        for (int viewer = 0; viewer < 2; viewer++)
            assertEquals(List.of(top.uid), d.e.viewFor(viewer).cards().stream().filter(v -> v.zone() == ZoneType.DECK).map(CardView::uid).toList());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, top));
    }

    @Test
    void midShieldGardnaNegatesEvenIfTurnedFaceUpInTheChain() {
        RealDuel d = new RealDuel();
        CardInstance gardna = d.monster("Mid Shield Gardna", 1, BattlePosition.FACE_DOWN_DEFENSE), fire = d.setCard("Ceasefire", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Change of Heart", 0), gardna);
        d.activate(1, fire);
        d.settle();
        assertEquals(1, d.e.state().card(gardna.uid).controller(), "décidé à l'activation de la Magie");
        assertEquals(BattlePosition.FACE_UP_DEFENSE, d.e.state().card(gardna.uid).position());
    }

    @Test
    void midShieldGardnaTurnedFaceDownAfterTheActivationDoesNotNegate() {
        RealDuel d = new RealDuel();
        CardInstance gardna = d.monster("Mid Shield Gardna", 1), moon = d.setCard("Book of Moon", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Change of Heart", 0), gardna);
        d.activate(1, moon, gardna);
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, d.e.state().card(gardna.uid).position());
        assertTrue(d.log.stream().noneMatch(e -> e instanceof DuelEvent.ActivationNegated));
    }

    @Test
    void kozakysButtonHurtsWhoeverDestroyedItEvenIfItIsBanished() {
        for (int destroyer = 0; destroyer < 2; destroyer++) {
            RealDuel d = new RealDuel();
            CardInstance button = d.setCard("Kozaky's Self-Destruct Button", 0);
            d.monster("Banisher of the Light", 0);
            d.advanceTo(destroyer + 1, Phase.MAIN1);
            d.activate(destroyer, d.hand("Mystical Space Typhoon", destroyer), button);
            d.settle();
            assertEquals(ZoneType.BANISHED, zone(d, button));
            assertEquals(7000, d.lp(destroyer));
            assertEquals(8000, d.lp(1 - destroyer));
        }
    }

    // ================================================================== CRV

    @Test
    void mechanicalHoundOnlyStopsSpellCardActivations() {
        RealDuel d = new RealDuel();
        CardInstance driver = faceUp(d, "Mass Driver");
        d.monster("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.monster("Mechanical Hound", 0);
        for (CardInstance c : List.copyOf(d.e.state().player(0).hand())) d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1);
        assertFalse(d.canUse(1, d.hand("Pot of Greed", 1)));
        assertTrue(d.canUse(1, driver));
    }

    @Test
    void kuroganeWorksWithAFullMonsterZone() {
        RealDuel d = new RealDuel();
        CardInstance tribute = d.monster("Beaver Warrior", 0);
        for (int i = 0; i < 4; i++) d.monster("Mystical Elf", 0);
        CardInstance back = d.grave("Milus Radiant", 0), art = d.setCard("Spiritual Earth Art - Kurogane", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.canUse(0, art), "le Sacrifice libère la zone");
        d.activate(0, art);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, tribute));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, back));
    }

    @Test
    void ddTrapHoleAnswersAMonsterTurnedFaceDownByTheOpponent() {
        RealDuel d = new RealDuel();
        CardInstance hole = d.setCard("D.D. Trap Hole", 0), skull = d.monster("Summoned Skull", 0), mine = d.monster("Beaver Warrior", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Book of Moon", 1), skull);
        d.untilOffered(0, hole);
        d.activate(0, hole, skull, mine);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, skull));
        assertEquals(ZoneType.BANISHED, zone(d, mine));

        RealDuel own = new RealDuel();
        CardInstance hole2 = own.setCard("D.D. Trap Hole", 0), skull2 = own.monster("Summoned Skull", 0);
        own.monster("Beaver Warrior", 0);
        own.advanceTo(1, Phase.MAIN1);
        own.activate(0, own.hand("Book of Moon", 0), skull2);
        for (int i = 0; i < 20 && own.decision() instanceof PendingDecision.RespondWindow; i++) {
            assertFalse(own.canUse(0, hole2), "retourné par votre propre effet");
            own.settleOneForTest();
        }
    }

    @Test
    void ddTrapHoleAnswersAFaceDownSpecialSummon() {
        RealDuel d = new RealDuel();
        CardInstance hole = d.setCard("D.D. Trap Hole", 0), mine = d.monster("Beaver Warrior", 0), elf = d.grave("Mystical Elf", 1);
        d.grave("Summoned Skull", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("The Shallow Grave", 1));
        d.untilOffered(0, hole);
        d.activate(0, hole, elf, mine);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, elf));
        assertEquals(ZoneType.BANISHED, zone(d, mine));
    }

    @Test
    void jetroidOpensTheHandOnlyInTheChainThatAnswersTheAttack() {
        RealDuel d = new RealDuel();
        CardInstance jet = d.monster("Jetroid", 0), gaia = d.monster("Gaia The Fierce Knight", 1), moon = d.setCard("Jar of Greed", 0);
        CardInstance force = d.hand("Mirror Force", 0);
        d.toBattle(2);
        attack(d, 1, gaia, jet);
        d.untilOffered(0, force);
        d.activate(0, moon);                                                // la chaîne qui répond à l'attaque
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            if (d.e.state().chain().isEmpty()) assertFalse(d.canUse(0, force), "chaîne résolue");
            d.ok(w.player(), new Action.Pass());
        }
        assertEquals(ZoneType.HAND, zone(d, force));
    }

    @Test
    void dimensionWallSurvivesAReplay() {
        RealDuel d = new RealDuel();
        CardInstance wall = d.setCard("Dimension Wall", 0), device = d.setCard("Compulsory Evacuation Device", 1);
        CardInstance beaver = d.monster("Beaver Warrior", 0), gaia = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(2);
        attack(d, 1, gaia, beaver);
        d.untilOffered(0, wall);
        d.activate(0, wall);
        d.activate(1, device, beaver);
        d.settle();
        assertEquals(gaia.uid, d.e.replayAttacker());
        attack(d, 1, gaia, null);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(8000 - 2300, d.lp(1));
    }

    @Test
    void desFrogAsksAPositionForEachFrog() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        d.grave("T.A.D.P.O.L.E.", 0);
        d.grave("T.A.D.P.O.L.E.", 0);
        CardInstance f1 = d.deck("Des Frog", 0), f2 = d.deck("Des Frog", 0), tribute = d.monster("Beaver Warrior", 0), frog = d.hand("Des Frog", 0);
        d.ok(0, new Action.NormalSummon(frog.uid, List.of(tribute.uid)));
        PgdBatchDTest.fire(d, frog, "frogs");
        d.passAll();
        d.ok(0, new Action.Select(List.of(f1.uid, f2.uid)));
        PgdBatchATest.option(d, "ygocraft.option.attack");
        PgdBatchATest.option(d, "ygocraft.option.defense");
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, d.e.state().card(f1.uid).position());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, d.e.state().card(f2.uid).position());
    }
}
