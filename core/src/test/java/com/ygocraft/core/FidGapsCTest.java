package com.ygocraft.core;

import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.MfcBatchATerTest.windowFor;
import static com.ygocraft.core.MfcBatchATest.pick;
import static com.ygocraft.core.PgdBatchATest.option;
import static org.junit.jupiter.api.Assertions.*;

/** Écarts de fidélité (référence EDOPro relue), avec les vraies données ({@link RealDuel}). */
class FidGapsCTest {

    // ================================================================== Dramatic Rescue (EDOPro : tous les ciblés)

    @Test
    void dramaticRescueReturnsEveryTargetedAmazoness() {
        RealDuel d = new RealDuel();
        CardInstance fighter = d.monster("Amazoness Fighter", 0);
        CardInstance swords = d.monster("Amazoness Swords Woman", 0);
        CardInstance theirs = d.monster("Celtic Guardian", 1);
        CardInstance prong = d.setCard("Two-Pronged Attack", 0);
        CardInstance rescue = d.setCard("Dramatic Rescue", 0);
        CardInstance guardian = d.hand("Gemini Elf", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, prong, fighter, swords, theirs);
        windowFor(d, 0);
        d.activate(0, rescue);
        d.passAll();
        pick(d, guardian);
        option(d, "ygocraft.option.attack");
        d.settle();
        assertEquals(ZoneType.HAND, d.e.state().card(fighter.uid).zone());
        assertEquals(ZoneType.HAND, d.e.state().card(swords.uid).zone());
        assertEquals(ZoneType.MONSTER_ZONE, guardian.zone());
    }

    @Test
    void dramaticRescueNeedsAMonsterToSummonFromTheHand() {
        RealDuel d = new RealDuel();
        CardInstance fighter = d.monster("Amazoness Fighter", 0);
        CardInstance rescue = d.setCard("Dramatic Rescue", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.e.state().player(0).hand().stream().filter(c -> c.data.isMonster()).toList()
                .forEach(c -> d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1));
        d.activate(1, d.hand("Change of Heart", 1), fighter);
        windowFor(d, 0);
        assertTrue(d.offer(0, rescue).isEmpty(), "EDOPro : un monstre de la main doit pouvoir être Invoqué");
    }

    // ================================================================== Pitch-Black Power Stone (EDOPro : effet rapide, votre tour)

    @Test
    void powerStoneIsAQuickEffectDuringYourTurnOnly() {
        RealDuel d = new RealDuel();
        CardInstance breaker = d.monster("Breaker the Magical Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance stone = MfcSpellCounterTest.powerStone(d, 0);
        d.advanceTo(2, Phase.MAIN1);
        assertTrue(d.offer(0, stone, "power_stone").isEmpty(), "pas pendant le tour adverse");
        d.toBattle(3);
        d.activate(0, stone, "power_stone", breaker);
        d.settle();
        assertEquals(1, MfcSpellCounterTest.counters(d, 0, breaker), "utilisable en Battle Phase");
        assertEquals(2, MfcSpellCounterTest.counters(d, 0, stone));
    }

    // ================================================================== Butterfly Dagger - Elma (EDOPro : détruite AVEC son monstre)

    @Test
    void elmaDestroyedTogetherWithItsMonsterReturns() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance elma = MfcBatchATest.equip(d, "Butterfly Dagger - Elma", 0, celtic);
        d.advanceTo(2, Phase.MAIN1);
        while (d.e.state().player(1).hand().size() < 6) d.hand("Beaver Warrior", 1);
        d.activate(1, d.hand("Final Destiny", 1));
        var cost = assertInstanceOf(com.ygocraft.engine.decision.PendingDecision.SelectCards.class, d.decision());
        d.ok(1, new com.ygocraft.engine.action.Action.Select(cost.candidates().subList(0, 5)));
        assertTrue(DcrBatchATest.triggerOffered(d, elma), "détruite en même temps que le monstre, encore équipée : proposé");
        assertEquals(ZoneType.GRAVEYARD, celtic.zone());
    }

    // ================================================================== Abyssal Designator (EDOPro : déclarations à l'activation)

    @Test
    void abyssalDesignatorDeclaresBeforeTheOpponentCanRespond() {
        RealDuel d = new RealDuel();
        CardInstance designator = d.hand("Abyssal Designator", 0);
        CardInstance dm = d.hand("Dark Magician", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, designator);
        option(d, "ygocraft.attribute.dark");
        option(d, "ygocraft.race.spellcaster");
        assertInstanceOf(com.ygocraft.engine.decision.PendingDecision.RespondWindow.class, d.decision(), "l'adversaire répond en connaissant la déclaration");
        assertEquals(8000 - 1000, d.lp(0));
        d.passAll();
        d.ok(1, new com.ygocraft.engine.action.Action.Select(java.util.List.of(dm.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, dm.zone());
    }
}
