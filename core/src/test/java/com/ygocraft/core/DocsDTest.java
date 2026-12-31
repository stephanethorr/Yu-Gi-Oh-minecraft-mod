package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.AbyrATest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** DOCS lot D : un comportement par carte, plus les cas limites. */
class DocsDTest {
    static final String VANISH = "Raidraptor - Vanishing Lanius", EAGLE = "Raidraptor - Skull Eagle";

    @Test
    void wildVultureTributesForTwoRaidraptorsOfTotalLevelSix() {
        RealDuel d = main();
        CardInstance vulture = d.hand("Raidraptor - Wild Vulture", 0);
        d.monster(ELF, 0);                                       // Niveau 6 : un Sacrifice
        CardInstance tribute = d.where(0, ZoneType.MONSTER_ZONE, c -> true).getFirst();
        normal(d, 0, vulture, tribute);
        finish(d);
        CardInstance a = d.grave(EAGLE, 0), b = d.hand(EAGLE, 0), big = d.grave("Raidraptor - Wild Vulture", 0);
        d.activate(0, vulture);
        finish(d, a, b);
        assertEquals(ZoneType.GRAVEYARD, zone(d, vulture));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, big), "Niveau 6 : pas de partenaire");
    }

    @Test
    void wildVultureOnlyTheTurnItWasSummoned() {
        RealDuel d = main();
        CardInstance vulture = d.monster("Raidraptor - Wild Vulture", 0);
        d.grave(EAGLE, 0);
        d.grave(EAGLE, 0);
        assertFalse(d.canUse(0, vulture));
    }

    @Test
    void skullEagleGainsThreeHundredAndReturnsARaidraptorWhenDetached() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance foe = d.grave(ELF, 1), reborn = d.hand("Monster Reborn", 1);
        d.activate(1, reborn, foe);
        finish(d);
        d.advanceTo(3, Phase.MAIN1);
        emptyHand(d, 0);
        CardInstance fiend = extra(d, "Raidraptor - Fiend Eagle", 0);
        CardInstance a = d.monster(EAGLE, 0), b = d.monster(EAGLE, 0);
        d.ok(0, new Action.ProcedureSummon(fiend.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        if (d.decision() instanceof PendingDecision.SelectCards q) d.ok(q.player(), new Action.Select(List.of(0)));
        d.settle();
        assertEquals(1000 + 600, d.e.effectiveAtk(now(d, fiend)), "deux Skull Eagle : +300 chacun");
        CardInstance found = d.grave(VANISH, 0);
        d.activate(0, fiend, now(d, foe));
        finish(d, a);                                             // Matériel détaché en coût
        CardInstance sent = zone(d, a) == ZoneType.OVERLAY ? b : a;
        d.toTrigger(sent);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(sent.uid, t.trigger().effectKey(), List.of(found.uid)));
        finish(d);
        assertEquals(8000 - 1900, d.lp(1));
        assertEquals(ZoneType.HAND, zone(d, found));
        assertEquals(ZoneType.BANISHED, zone(d, sent));
    }

    @Test
    void fiendEagleNeedsASpecialSummonedTarget() {
        RealDuel d = main();
        CardInstance x = xyz(d, "Raidraptor - Fiend Eagle", 0, EAGLE, EAGLE);
        d.monster(ELF, 1);
        assertFalse(d.canUse(0, x));
    }

    @Test
    void kunaiIsATunerWhenSummonedByTributingABlackwingAndSetsALevel() {
        RealDuel d = main();
        CardInstance kunai = d.hand("Assault Blackwing - Kunai the Drizzle", 0), fodder = d.monster("Blackwing - Bora the Spear", 0);
        CardInstance syn = d.summonedMonster("Assault Blackwing - Raikiri the Rain Shower", 0);
        procedure(d, 0, kunai, fodder);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kunai));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        d.activate(0, kunai, syn);
        option(d, 1);
        finish(d);
        assertEquals(2, level(d, syn));
        assertFalse(d.canUse(0, kunai), "1 fois par tour");
    }

    @Test
    void kunaiNormalSummonedIsNotATuner() {
        RealDuel d = main();
        CardInstance kunai = d.hand("Assault Blackwing - Kunai the Drizzle", 0);
        CardInstance lv4 = d.monster("Blackwing - Bora the Spear", 0);
        CardInstance syn = extra(d, "Stardust Dragon", 0);
        d.monster("Sangan", 0);
        normal(d, 0, kunai, lv4);
        d.settle();
        assertFalse(tryProcedure(d, 0, syn, kunai, d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Sangan")).getFirst()),
                "aucun Syntoniseur");
    }

    @Test
    void raikiriDestroysAsManyCardsAsOtherBlackwings() {
        RealDuel d = main();
        CardInstance raikiri = d.summonedMonster("Assault Blackwing - Raikiri the Rain Shower", 0);
        CardInstance a = d.monster(ELF, 1), b = d.setCard("Jar of Greed", 1), c = d.monster("Sangan", 1);
        assertFalse(d.canUse(0, raikiri), "aucun autre Blackwing");
        d.monster("Blackwing - Bora the Spear", 0);
        d.monster("Blackwing - Gale the Whirlwind", 0);
        d.activate(0, raikiri);
        pick(d, a, b);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
        assertFalse(d.canUse(0, raikiri));
    }

    @Test
    void raidForceRanksUpAndItsGraveEffectRecoversARankUpMagic() {
        RealDuel d = main();
        CardInstance base = xyz(d, "Raidraptor - Fiend Eagle", 0, EAGLE, EAGLE);
        CardInstance rise = extra(d, "Raidraptor - Rise Falcon", 0);
        CardInstance force = d.hand("Rank-Up-Magic Raid Force", 0);
        d.activate(0, force, base);
        finish(d, rise);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rise));
        assertEquals(3, now(d, rise).overlayUnits().size(), "ancien Xyz + 2 Matériels");
        CardInstance rum = d.grave("Rank-Up-Magic Raptor's Force", 0), card = d.hand(VANISH, 0);
        assertEquals(ZoneType.GRAVEYARD, zone(d, force));
        d.activate(0, force, rum);
        finish(d, card);
        assertEquals(ZoneType.BANISHED, zone(d, force));
        assertEquals(ZoneType.BANISHED, zone(d, card));
        assertEquals(ZoneType.HAND, zone(d, rum));
    }

    @Test
    void maceBoostsAndSearchesWhenAttackedByAStrongerMonster() {
        RealDuel d = main();
        CardInstance mine = d.monster(VANISH, 0);
        CardInstance mace = d.equip("Raptor's Ultimate Mace", 0, mine);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance rum = d.deck("Rank-Up-Magic Raid Force", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        int before = d.lp(0);
        attack(d, foe, mine);
        fire(d, mace);
        finish(d, rum);
        assertEquals(ZoneType.HAND, zone(d, rum));
        assertEquals(before, d.lp(0), "aucun dommage de combat");
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
    }

    @Test
    void maceEquipsOnlyRaidraptorsAndGivesAThousand() {
        RealDuel d = main();
        CardInstance elf = d.monster(ELF, 0), bird = d.monster(VANISH, 0), mace = d.hand("Raptor's Ultimate Mace", 0);
        assertFalse(d.offer(0, mace).orElseThrow().targetCandidates().contains(elf.uid));
        d.activate(0, mace, bird);
        finish(d);
        assertEquals(RealDuel.card(VANISH).monster().atk() + 1000, d.e.effectiveAtk(now(d, bird)));
    }

    @Test
    void painfulDecisionSendsAndSearchesTheSameName() {
        RealDuel d = main();
        CardInstance decision = d.hand("Painful Decision", 0), first = d.deck(ELF, 0), second = d.deck(ELF, 0);
        d.activate(0, decision);
        finish(d, first, second);
        assertEquals(1, java.util.stream.Stream.of(first, second).filter(c -> zone(d, c) == ZoneType.GRAVEYARD).count());
        assertEquals(1, java.util.stream.Stream.of(first, second).filter(c -> zone(d, c) == ZoneType.HAND).count());
        CardInstance again = d.hand("Painful Decision", 0);
        d.deck(ELF, 0);
        d.deck(ELF, 0);
        assertFalse(d.canUse(0, again), "1 activation par tour");
    }

    @Test
    void painfulDecisionNeedsASecondCopy() {
        RealDuel d = main();
        for (CardInstance c : List.copyOf(d.e.state().player(0).deck())) d.e.state().moveCard(c, ZoneType.BANISHED, 0, -1);
        d.deck(ELF, 0);
        assertFalse(d.canUse(0, d.hand("Painful Decision", 0)));
    }

    @Test
    void psychicBladePaysLifePointsForStats() {
        RealDuel d = main();
        CardInstance elf = d.monster(ELF, 0), blade = d.hand("Psychic Blade", 0);
        d.activate(0, blade, elf);
        option(d, 19);
        finish(d);
        assertEquals(6000, d.lp(0));
        assertEquals(1900 + 2000, d.e.effectiveAtk(now(d, elf)));
        assertEquals(900 + 2000, d.e.effectiveDef(now(d, elf)));
        assertFalse(d.canUse(0, d.hand("Psychic Blade", 0)), "1 par tour");
    }

    @Test
    void psychicBladeCapsTheChoiceAtTheLifePointsOwned() {
        RealDuel d = main();
        setLifePoints(d, 0, 250);
        CardInstance elf = d.monster(ELF, 0), blade = d.hand("Psychic Blade", 0);
        d.activate(0, blade, elf);
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        assertEquals(2, ((PendingDecision.SelectCards) d.decision()).optionKeys().size());
    }

    @Test
    void raikiriSynchroSummonedWithABlackwingIsATuner() {
        RealDuel d = main();
        CardInstance gale = d.monster("Blackwing - Gale the Whirlwind", 0), bora = d.monster("Blackwing - Bora the Spear", 0);
        CardInstance raikiri = extra(d, "Assault Blackwing - Raikiri the Rain Shower", 0);
        procedure(d, 0, raikiri, gale, bora);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, raikiri));
        CardInstance next = extra(d, "Stardust Dragon", 0);
        CardInstance kuri = d.monster("Kuriboh", 0);
        procedure(d, 0, next, now(d, raikiri), kuri);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, next), "Raikiri (7) Syntoniseur + Kuriboh (1)");
    }

    @Test
    void eagleDoesNothingWhenSentByACardEffect() {
        RealDuel d = main();
        CardInstance eagle = d.deck(EAGLE, 0);
        d.grave(VANISH, 0);
        CardInstance decision = d.hand("Foolish Burial", 0);
        d.activate(0, decision);
        finish(d, eagle);
        assertEquals(ZoneType.GRAVEYARD, zone(d, eagle));
    }
}
