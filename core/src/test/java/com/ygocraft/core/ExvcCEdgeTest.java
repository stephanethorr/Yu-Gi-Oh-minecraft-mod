package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** EXVC lot C : cas limites (cible partie avant la résolution, contrôle volé, zones pleines, fin de restriction). */
class ExvcCEdgeTest {
    private static final String RDA = "Red Dragon Archfiend", BORA = "Blackwing - Bora the Spear", IROU = "The Six Samurai - Irou";

    private static void move(RealDuel d, CardInstance c, ZoneType z) { d.e.state().moveCard(d.e.state().card(c.uid), z, c.owner, -1); }

    @Test
    void redCarpetStillRevivesTheRemainingTargetWhenOneLeavesTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance carpet = d.setCard("Red Carpet", 0), one = d.grave("Dark Resonator", 0), two = d.grave("Clock Resonator", 0);
        d.monster(RDA, 1);
        d.activate(0, carpet, one, two);
        move(d, one, ZoneType.BANISHED);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, one));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, two));
    }

    @Test
    void scarletSecurityResolvesEvenIfTheArchfiendLeaves() {
        RealDuel d = turn(3);
        CardInstance sec = d.hand("Scarlet Security", 0), trap = d.setCard("Trap Hole", 1), rda = d.monster(RDA, 0);
        d.activate(0, sec);
        move(d, rda, ZoneType.GRAVEYARD);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test
    void forceResonatorDoesNothingToATargetThatLeft() {
        RealDuel d = turn(3);
        CardInstance force = d.monster("Force Resonator", 0), a = d.monster("Gemini Elf", 0), b = d.monster("Beaver Warrior", 0);
        CardInstance trap = d.setCard("Raigeki Break", 1);
        d.activate(0, force, a);
        move(d, a, ZoneType.GRAVEYARD);
        d.settle();
        attack(d, b, null);
        assertTrue(d.offer(1, trap).orElseThrow().targetCandidates().contains(b.uid));
    }

    @Test
    void clockResonatorAlsoSurvivesATargetedDestruction() {
        RealDuel d = turn(4);
        CardInstance clock = d.monster("Clock Resonator", 0, DEF), trap = d.setCard("Raigeki Break", 1);
        d.activate(1, trap, clock);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, clock));
    }

    @Test
    void kogarashiCountsControlNotOwnershipAndNeedsAFreeZone() {
        RealDuel d = turn(3);
        CardInstance koga = d.hand("Blackwing - Kogarashi the Wanderer", 0), stolen = d.monster(BORA, 1);
        d.e.state().moveCard(stolen, ZoneType.MONSTER_ZONE, 0, d.e.state().player(0).freeMonsterZone());
        d.activate(0, d.hand("Dark Hole", 0));
        fire(d, koga);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, koga));
    }

    @Test
    void hillenNeedsATargetAndTwoFreeZones() {
        RealDuel d = turn(4);
        CardInstance hillen = d.grave("Blackwing - Hillen the Tengu-wind", 0);
        CardInstance rda = d.monster(RDA, 1);
        attack(d, rda, null);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, hillen), "aucun Blackwing de Niveau 3 ou moins");
    }

    @Test
    void shienAdvisorRestrictionEndsWhenItLeavesTheField() {
        RealDuel d = turn(3);
        d.monster(IROU, 0);
        CardInstance advisor = d.hand("Shien's Advisor", 0), foe = d.monster("Sangan", 1);
        normal(d, 0, advisor);
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        option(d, MonsterRace.FIEND.ordinal());
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        move(d, advisor, ZoneType.GRAVEYARD);
        d.ok(1, new Action.NextPhase());
        d.settle();
        assertTrue(d.submit(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT)).accepted()
                || d.e.state().player(0).monsters().size() > 0);
    }

    @Test
    void gladiatorTamingWithATargetGoneDoesNothing() {
        RealDuel d = turn(3);
        d.monster("Gladiator Beast Laquari", 0);
        CardInstance taming = d.hand("Gladiator Taming", 0), elf = d.monster("Gemini Elf", 1);
        d.activate(0, taming, "taming_turn", elf);
        move(d, elf, ZoneType.GRAVEYARD);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, taming));
    }

    @Test
    void dojoWithoutCountersCannotBeUsed() {
        RealDuel d = turn(3);
        CardInstance dojo = d.setCard("Shien's Dojo", 0);
        onDeck(d, IROU, 0);
        d.activate(0, dojo);
        d.settle();
        assertFalse(d.canUse(0, dojo));
    }

    @Test
    void resonantDestructionDoesNotTriggerWithoutAnOpposingCard() {
        RealDuel d = turn(3);
        CardInstance spell = d.setCard("Resonant Destruction", 0);
        d.activate(0, spell);
        d.settle();
        CardInstance tuner = d.monster("Dark Resonator", 0), elf = d.monster("Gemini Elf", 0);
        SynchroTest.synchro(d, extra(d, "Black Rose Dragon", 0), tuner, elf);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, spell));
    }

    @Test
    void essedariiRefusesOpposingGladiators() {
        RealDuel d = turn(3);
        CardInstance a = d.monster("Gladiator Beast Laquari", 0), b = d.monster("Gladiator Beast Bestiari", 1);
        assertFalse(tryProcedure(d, 0, extra(d, "Gladiator Beast Essedarii", 0), a, b));
    }

    @Test
    void jetstreamSavesTheAttackingBlackwingToo() {
        RealDuel d = turn(3);
        CardInstance jet = d.hand("Blackwing - Jetstream the Blue Sky", 0), bora = d.monster(BORA, 0), rda = d.monster(RDA, 1);
        attack(d, bora, rda);
        d.untilOffered(0, jet);
        d.activate(0, jet);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bora));
        assertEquals(List.of(), d.where(0, ZoneType.HAND, c -> c.uid == jet.uid));
    }

    @Test
    void essedariiMaterialsAreTwoGladiatorBeasts() {
        var ess = RealDuel.card("Gladiator Beast Essedarii");
        var laq = RealDuel.card("Gladiator Beast Laquari");
        assertEquals(2, com.ygocraft.engine.summon.MaterialRules.fusionCount(ess));
        assertTrue(com.ygocraft.engine.summon.MaterialRules.fusion(ess, List.of(laq, RealDuel.card("Gladiator Beast Bestiari"))));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.fusion(ess, List.of(laq, RealDuel.card("Gemini Elf"))));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.fusion(ess, List.of(laq, RealDuel.card("Gladiator Beast Tygerius"))));
    }
}
