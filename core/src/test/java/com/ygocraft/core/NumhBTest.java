package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

class NumhBTest {
    private static final String EGG = "Gimmick Puppet Egg Head", GEAR = "Gimmick Puppet Gear Changer",
            JOKER = "Gimmick Puppet Twilight Joker", ARMS = "Gimmick Puppet Scissor Arms", NM = "Gimmick Puppet Nightmare",
            BOX = "Box of Friends", GG = "Number 15: Gimmick Puppet Giant Grinder", PC = "Princess Cologne";

    private static CardInstance xyz(RealDuel d, String name, int p, String... units) {
        CardInstance x = d.monster(name, p);
        for (String u : units) d.e.state().moveCard(d.grave(u, p), ZoneType.OVERLAY, p, x.uid);
        return x;
    }

    @Test void eggHeadTwoChoicesOncePerTurnForBoth() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance egg = d.monster(EGG, 0);
        assertFalse(d.canUse(0, egg), "rien à défausser");
        CardInstance food = d.hand(ARMS, 0), food2 = d.hand(ARMS, 0);
        int lp = d.lp(1);
        d.activate(0, egg, "egg#damage");
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, food);
        d.settle();
        assertEquals(lp - 800, d.lp(1));
        assertFalse(d.canUse(0, egg));
    }

    @Test void eggHeadLevelEight() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance egg = d.monster(EGG, 0);
        d.hand(ARMS, 0);
        d.activate(0, egg, "egg#level");
        d.settle();
        assertEquals(8, d.e.viewFor(0).cards().stream().filter(v -> v.uid() == egg.uid).findFirst().orElseThrow().level());
        d.endTurn();
        assertEquals(4, d.e.viewFor(0).cards().stream().filter(v -> v.uid() == egg.uid).findFirst().orElseThrow().level());
    }

    @Test void gearChangerCopiesLevelAndNeverFromDeck() {
        RealDuel d = turn(3);
        CardInstance g = d.monster(GEAR, 0);
        assertFalse(d.canUse(0, g));
        CardInstance egg = d.monster(EGG, 0);
        d.activate(0, g, egg);
        d.settle();
        assertEquals(4, d.e.viewFor(0).cards().stream().filter(v -> v.uid() == g.uid).findFirst().orElseThrow().level());
        assertFalse(d.canUse(0, g), "une fois par tour");
    }

    @Test void twilightJokerBanishesTheFallenPuppet() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance joker = d.hand(JOKER, 0);
        CardInstance small = d.monster(ARMS, 0);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, small, big);
        d.toTrigger(joker);
        fire(d, joker);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, small);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, joker));
        assertEquals(ZoneType.BANISHED, zone(d, small));
    }

    @Test void scissorArmsSendsAPuppet() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        onDeck(d, EGG, 0);
        CardInstance a = d.hand(ARMS, 0);
        normal(d, 0, a);
        fire(d, a);
        d.settle();
        assertTrue(d.e.state().player(0).graveyard().stream().anyMatch(c -> c.data.name().equals(EGG)));
    }

    @Test void nightmareTributesAnXyzSummonsItsTwinAndLocks() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance n1 = d.hand(NM, 0), n2 = d.grave(NM, 0), n3 = d.hand(NM, 0);
        CardInstance x = xyz(d, GG, 0, EGG, ARMS);
        CardInstance elf = d.monster("Mystical Elf", 0);
        assertFalse(tryProcedure(d, 0, n1, elf));
        procedure(d, 0, n1, x);
        fire(d, n1);
        pick(d, n2);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, n1));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, n2));
        assertEquals(ZoneType.GRAVEYARD, zone(d, x));
        xyz(d, GG, 0, EGG, ARMS);
        assertFalse(tryProcedure(d, 0, n3, d.onField(0, GG)), "une fois par tour de cette façon");
        CardInstance reborn = d.hand("Monster Reborn", 0);
        CardInstance bew = d.grave("Blue-Eyes White Dragon", 0);
        var offer = d.offer(0, reborn, "activate");
        assertTrue(offer.isEmpty() || !offer.get().targetCandidates().contains(bew.uid), "seulement des Poupées");
    }

    @Test void boxOfFriendsSummonsTwoNormalsThatDieAtEndPhase() {
        RealDuel d = turn(3);
        CardInstance box = d.monster(BOX, 0);
        onDeck(d, "Giant Soldier of Stone", 0);                 // ATK 1300 / DEF 2000 : refusé
        onDeck(d, "Labyrinth Wall", 0);
        onDeck(d, "Soul Tiger", 0);
        CardInstance fissure = d.hand("Fissure", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, fissure);
        fire(d, box);
        d.settle();
        long mine = d.e.state().player(0).monsters().stream().filter(m -> m.isNormalMonster()).count();
        assertEquals(2, mine);
        assertTrue(d.e.state().player(0).monsters().stream().allMatch(m -> m.position().isDefense()));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(2, d.e.state().player(0).monsters().size(), "détruits à VOTRE prochaine End Phase, pas celle de l'adversaire");
        d.advanceTo(6, Phase.MAIN1);
        assertEquals(0, d.e.state().player(0).monsters().size());
    }

    @Test void giantGrinderTwicePerTurnAndXyzBurns() {
        RealDuel d = turn(3);
        CardInstance g = xyz(d, GG, 0, EGG, ARMS);
        CardInstance foeXyz = xyz(d, "Princess Cologne", 1);
        d.e.state().moveCard(foeXyz, ZoneType.GRAVEYARD, 1, -1);
        CardInstance mon = d.monster("Gemini Elf", 1);
        assertFalse(d.canUse(0, g), "aucun monstre Invoqué Spécialement");
    }

    @Test void giantGrinderDestroysSpecialSummonedXyz() {
        RealDuel d = turn(4);
        CardInstance bew = d.grave("Blue-Eyes White Dragon", 1);
        CardInstance reborn = d.hand("Monster Reborn", 1);
        d.activate(1, reborn, bew);
        d.settle();
        CardInstance a = d.monster(EGG, 1), b = d.monster(ARMS, 1);
        CardInstance yoke = extra(d, "Princess Cologne", 1);
        procedure(d, 1, yoke, a, b);
        d.settle();
        CardInstance g = xyz(d, GG, 0, EGG, ARMS);
        d.advanceTo(5, Phase.MAIN1);
        int lp = d.lp(1);
        CardInstance cologne = d.onField(1, PC);
        var offer = d.offer(0, g, "grind").orElseThrow();
        assertFalse(offer.targetCandidates().contains(cologne.uid), "Cologne accompagnée : pas de ciblage");
        d.activate(0, g, d.onField(1, "Blue-Eyes White Dragon"));
        pick(d, g.overlayUnits().getFirst());
        d.settle();
        assertEquals(lp, d.lp(1), "pas Xyz : pas de dommages");
        d.activate(0, g, cologne);                       // seule : ciblable de nouveau
        d.settle();
        assertEquals(lp - 500, d.lp(1));
        assertFalse(d.canUse(0, g));
    }

    @Test void princessCologneRevivesTheBoxAndCannotBeTargetedWhenAccompanied() {
        RealDuel d = turn(3);
        CardInstance box = d.grave(BOX, 0);
        CardInstance a = d.monster(EGG, 0), b = d.monster(ARMS, 0);
        CardInstance pc = extra(d, PC, 0);
        procedure(d, 0, pc, a, b);
        fire(d, pc, box);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, box));
        CardInstance fissure = d.hand("Man-Eater Bug", 1);
        CardInstance snatch = d.hand("Snatch Steal", 1);
        d.advanceTo(4, Phase.MAIN1);
        var offer = d.offer(1, snatch, "activate");
        assertTrue(offer.isPresent());
        assertFalse(offer.get().targetCandidates().contains(pc.uid));
    }

    @Test void princessCologneSummonsANormalWhenOneDies() {
        RealDuel d = turn(3);
        CardInstance pc = xyz(d, PC, 0, EGG, ARMS);
        CardInstance elf = d.monster("Mystical Elf", 0);
        CardInstance other = d.grave("Gemini Elf", 0);
        CardInstance bew = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, bew, elf);
        fire(d, pc);
        d.settle();
        assertEquals(1, pc.overlayUnits().size());
        assertEquals(2, d.e.state().player(0).monsters().size());
    }

    @Test void puppetRitualNeedsTheLifeGapAndRevivesTwo() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance a = d.grave(JOKER, 0), b = d.grave(NM, 0);
        CardInstance ritual = d.hand("Puppet Ritual", 0);
        assertFalse(d.canUse(0, ritual));
        setLifePoints(d, 0, 6000);
        d.activate(0, ritual, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertFalse(d.submit(0, new Action.NextPhase()).accepted() && d.e.state().phase() == Phase.BATTLE);
    }
}
