package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Écarts de fidélité, lot E : Royal Oppression contre les Invocations différées, Dice Re-Roll sur un 2e dé, Last Turn,
 * Double Spell imbriqué (référence EDOPro). */
class FidGapsETest {

    static CardInstance faceUpOppression(RealDuel d, int p) {
        CardInstance o = d.setCard("Royal Oppression", p);
        o.setFaceUp(true);
        return o;
    }

    // ================================================================== Revival Jam (EDOPro : Invocation sans chaîne → EVENT_SPSUMMON)

    @Test
    void royalOppressionNegatesRevivalJamComingBackAtTheStandbyPhase() {
        RealDuel d = new RealDuel();
        CardInstance jam = d.monster("Revival Jam", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance skull = d.monster("Summoned Skull", 1);
        CardInstance oppression = faceUpOppression(d, 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, jam.uid));
        PgdBatchDTest.fire(d, jam, "revive");
        d.settle();
        assertEquals(7000, d.lp(0));
        assertTrue(d.offer(1, oppression, "oppress").isEmpty(), "rien à annuler avant la Standby Phase");
        d.untilOffered(1, oppression);
        assertEquals(Phase.STANDBY, d.e.state().phase());
        CardInstance back = d.onField(0, "Revival Jam");
        assertNotNull(back, "revenu sans chaîne au début de la Standby Phase");
        d.activate(1, oppression, "oppress");
        d.settle();
        assertNull(d.onField(0, "Revival Jam"), "Invocation annulée, Revival Jam détruit");
        assertEquals(8000 - 800, d.lp(1));
    }

    @Test
    void royalOppressionIsNotOfferedAtTheStandbyPhaseWithoutASummon() {
        RealDuel d = new RealDuel();
        CardInstance oppression = faceUpOppression(d, 1);
        d.monster("Revival Jam", 0, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(d.offer(1, oppression, "oppress").isEmpty());
    }

    // ================================================================== Vampire Lord (EDOPro : déclencheur SPECIAL_SUMMON à la Standby Phase)

    @Test
    void royalOppressionNegatesVampireLordAtTheStandbyPhaseNotWhenItIsDestroyed() {
        RealDuel d = new RealDuel();
        CardInstance vampire = d.monster("Vampire Lord", 0);
        CardInstance oppression = faceUpOppression(d, 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Dark Hole", 1));
        assertTrue(d.offer(0, oppression, "oppress").isEmpty());
        d.passAll();
        assertTrue(d.offer(0, oppression, "oppress").isEmpty() && d.offer(1, oppression, "oppress").isEmpty(),
                "la destruction n'Invoque rien : rien à annuler");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, vampire.zone());
        d.untilOffered(1, oppression);
        assertEquals(3, d.e.state().turnNumber());
        assertEquals(Phase.STANDBY, d.e.state().phase());
        d.activate(1, oppression, "oppress");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, vampire.zone(), "résurrection annulée");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, vampire.zone(), "seulement la PROCHAINE Standby Phase");
    }

    @Test
    void vampireLordDestroyedDuringItsOwnersTurnComesBackAtTheirNextStandbyPhase() {
        RealDuel d = new RealDuel();
        CardInstance vampire = d.hand("Vampire Lord", 0);
        CardInstance hole = d.setCard("Trap Hole", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(vampire.uid, java.util.List.of(d.monster("Beaver Warrior", 0).uid)));
        d.activate(1, hole, d.onField(0, "Vampire Lord"));
        d.settle();
        CardInstance dead = d.e.state().player(0).graveyard().stream()
                .filter(c -> c.data.name().equals("Vampire Lord")).findFirst().orElseThrow();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, dead.zone(), "pas pendant la Standby Phase adverse");
        d.advanceTo(5, Phase.MAIN1);
        assertNotNull(d.onField(0, "Vampire Lord"), "revenue à la prochaine Standby Phase de son propriétaire");
    }

    // ================================================================== Dice Re-Roll (EDOPro : n'importe quel dé de l'effet)

    @Test
    void diceReRollCanRerollTheSecondDieOfDiceJar() {
        RealDuel d = new RealDuel(9);
        CardInstance jar = d.monster("Dice Jar", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance reroll = d.setCard("Dice Re-Roll", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, reroll);
        d.settle();
        d.ok(0, new Action.FlipSummon(jar.uid));
        d.passAll();
        while (d.decision() instanceof PendingDecision.PlaceTrigger t)
            d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
        d.passAll();
        PendingDecision.SelectCards first = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals("ygocraft.select.dice_reroll", first.promptKey());
        d.ok(0, new Action.Select(List.of(first.candidates().get(0))));     // garder le 1er dé
        PendingDecision.SelectCards second = assertInstanceOf(PendingDecision.SelectCards.class, d.decision(), "2e dé proposé");
        assertEquals("ygocraft.select.dice_reroll", second.promptKey());
        d.ok(0, new Action.Select(List.of(second.candidates().get(1))));    // relancer le 2e
        d.settle();
        List<DuelEvent.DiceRolled> dice = d.events(DuelEvent.DiceRolled.class);
        assertTrue(dice.size() >= 2 && dice.size() % 2 == 0, "un résultat par dé, sans doublon : " + dice);
        assertEquals(0, dice.get(0).player());
        assertEquals(1, dice.get(1).player());
        assertTrue(d.lp(0) < 8000 || d.lp(1) < 8000, "Dice Jar s'est résolu");
    }

    // ================================================================== Double Spell (EDOPro : un Double Spell copié peut en copier un autre)

    @Test
    void doubleSpellCanCopyTheOpponentsDoubleSpellWhichCopiesPotOfGreed() {
        RealDuel d = new RealDuel();
        CardInstance other = d.grave("Double Spell", 1);
        CardInstance pot = d.grave("Pot of Greed", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.hand("Dark Hole", 0);
        d.hand("Dark Hole", 0);
        CardInstance ds = d.hand("Double Spell", 0);
        int before = d.handSize(0);
        assertTrue(d.offer(0, ds).isPresent());
        d.activate(0, ds, other);
        d.settle();                                                       // défausses, cible de la copie (Pot of Greed)
        assertEquals(before - 3 + 2, d.handSize(0), "Double Spell + 2 Magies défaussées sortent, 2 cartes piochées");
        assertEquals(ZoneType.GRAVEYARD, pot.zone());
        assertEquals(ZoneType.GRAVEYARD, other.zone());
        assertEquals(1, pot.owner);
    }
}
