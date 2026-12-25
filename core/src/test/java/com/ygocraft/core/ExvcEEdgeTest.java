package com.ygocraft.core;

import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot E d'EXVC : cas limites. */
class ExvcEEdgeTest {
    private static RealDuel main() { return turn(3); }

    private static void play(RealDuel d, String spell, CardInstance... targets) {
        d.activate(0, d.hand(spell, 0), targets);
        d.settle();
    }

    @Test
    void neosKnightCannotBeSummonedByOtherWays() {
        RealDuel d = main();
        CardInstance k = d.grave("Elemental HERO Neos Knight", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(o -> o.targetCandidates().contains(k.uid)).orElse(false));
    }

    @Test
    void neosKnightCannotBeRevivedEvenAfterItsFusionSummon() {
        RealDuel d = main();
        CardInstance k = extra(d, "Elemental HERO Neos Knight", 0);
        CardInstance neos = d.monster("Elemental HERO Neos", 0), w = d.monster("Warrior Dai Grepher", 0);
        d.activate(0, d.hand("Polymerization", 0));
        d.passAll();
        pick(d, k);
        d.passAll();
        pick(d, neos, w);
        d.settle();
        play(d, "Dark Hole");
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(o -> o.targetCandidates().contains(k.uid)).orElse(false), "« Must be Fusion Summoned »");
    }

    @Test
    void witchHasNoTriggerWithoutAMonsterInTheOpponentsGraveyard() {
        RealDuel d = main();
        CardInstance witch = d.grave("Sorciere de Fleur", 0);
        d.grave("Mystical Elf", 0);
        play(d, "Monster Reborn", witch);
        assertNotNull(d.onField(0, "Sorciere de Fleur"));
        assertNull(d.onField(0, "Mystical Elf"));
    }

    @Test
    void hyperionDestroysASetSpellTrap() {
        RealDuel d = main();
        CardInstance h = d.monster("Master Hyperion", 0);
        d.grave("The Agent of Mystery - Earth", 0);
        CardInstance set = d.setCard("Trap Hole", 1);
        d.activate(0, h, set);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
    }

    @Test
    void hyperionProcedureRefusesAFaceDownAgentAndACardThatIsNotAnAgent() {
        RealDuel d = main();
        CardInstance h = d.hand("Master Hyperion", 0);
        CardInstance hidden = d.monster("The Agent of Mystery - Earth", 0, DOWN);
        CardInstance elf = d.hand("Mystical Elf", 0);
        assertFalse(tryProcedure(d, 0, h, hidden));
        assertFalse(tryProcedure(d, 0, h, elf));
    }

    @Test
    void earthSpecialSummonedDoesNotSearch() {
        RealDuel d = main();
        CardInstance j = d.deck("The Agent of Miracles - Jupiter", 0);
        CardInstance earth = d.grave("The Agent of Mystery - Earth", 0);
        play(d, "Monster Reborn", earth);
        assertEquals(ZoneType.DECK, zone(d, j));
    }

    @Test
    void jupiterNeedsAnAgentInTheGraveyard() {
        RealDuel d = main();
        CardInstance j = d.monster("The Agent of Miracles - Jupiter", 0);
        assertTrue(d.offer(0, j, "agent_atk").isEmpty());
    }

    @Test
    void overmindKeepsItsCardsWhileItOnlyReturnsToTheHand() {
        RealDuel d = main();
        CardInstance o = d.monster("Overmind Archfiend", 0);
        CardInstance a = d.grave("Mind Protector", 0);
        d.activate(0, o, a);
        d.settle();
        d.e.state().moveCard(d.e.state().card(o.uid), ZoneType.HAND, 0, -1);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, a));
    }

    @Test
    void esperGirlDoesNotRecoverWhenItLeavesByBanishment() {
        RealDuel d = main();
        CardInstance o = d.monster("Overmind Archfiend", 0);
        CardInstance girl = d.grave("Esper Girl", 0);
        d.activate(0, o, girl);
        d.settle();
        CardInstance top = d.e.state().player(0).deck().getFirst();
        play(d, "Dark Hole");
        CardInstance back = d.onField(0, "Esper Girl");
        d.e.state().moveCard(back, ZoneType.BANISHED, 0, -1);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, top));
    }

    @Test
    void tourGuideNeedsATargetAndAFreeZone() {
        RealDuel d = main();
        CardInstance guide = d.hand("Tour Guide From the Underworld", 0);
        normal(d, 0, guide);
        d.settle();
        assertEquals(1, d.where(0, ZoneType.MONSTER_ZONE, c -> true).size());
    }

    @Test
    void mysticPiperCannotBeUsedWithAnEmptyDeck() {
        RealDuel d = main();
        CardInstance piper = d.monster("Mystic Piper", 0);
        for (CardInstance c : List.copyOf(d.e.state().player(0).deck())) d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1);
        assertFalse(d.canUse(0, piper));
    }

    @Test
    void tradetoadNeedsAFrogInTheGraveyard() {
        RealDuel d = main();
        CardInstance toad = d.monster("Tradetoad", 0);
        d.grave("Mystical Elf", 0);
        assertFalse(d.canUse(0, toad));
    }

    @Test
    void vylonMaterialSetAndDestroyedSearchesNothing() {
        RealDuel d = main();
        CardInstance matter = d.deck("Vylon Matter", 0);
        CardInstance card = d.setCard("Vylon Material", 0);
        play(d, "Mystical Space Typhoon", card);
        assertEquals(ZoneType.DECK, zone(d, matter));
    }

    @Test
    void cubeDoesNotSearchForASynchroThatIsNotLight() {
        RealDuel d = main();
        CardInstance axe = d.deck("Axe of Despair", 0);
        CardInstance syn = extra(d, "Gaia Knight, the Force of Earth", 0);        // TERRE, Niveau 6
        CardInstance cube = d.monster("Vylon Cube", 0), mate = d.monster("Mind Protector", 0);
        SynchroTest.synchro(d, syn, cube, mate);
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, axe));
    }

    @Test
    void necroDefenderCannotTargetTheOpponentsMonsterAndIsNotUsableFromTheHand() {
        RealDuel d = main();
        d.monster("Beaver Warrior", 1);
        CardInstance inHand = d.hand("Necro Defender", 0);
        assertFalse(d.canUse(0, inHand));
        CardInstance nd = d.grave("Necro Defender", 0);
        assertFalse(d.canUse(0, nd), "aucun monstre à vous");
    }

    @Test
    void mokutonDoesNotWorkWithoutAFaceUpEarthMonster() {
        RealDuel d = main();
        CardInstance seal = field(d, "Sealing Ceremony of Mokuton", 0);
        d.monster("Beaver Warrior", 0, DOWN);
        d.grave("Mystical Elf", 1);
        assertTrue(d.offer(0, seal, "seal").isEmpty());
        d.advanceTo(4, Phase.MAIN1);
    }
}
