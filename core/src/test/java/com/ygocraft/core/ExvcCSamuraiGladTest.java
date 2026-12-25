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

/** EXVC, lot C : Six Samouraïs, Bêtes Gladiateurs et les autres. */
class ExvcCSamuraiGladTest {
    private static final String IROU = "The Six Samurai - Irou", YAICHI = "The Six Samurai - Yaichi",
            LAQUARI = "Gladiator Beast Laquari", BESTIARI = "Gladiator Beast Bestiari";

    @Test
    void elderSpecialSummonsOnlyWhenTheOpponentHasMonstersAndYouDoNot() {
        RealDuel d = turn(3);
        CardInstance elder = d.hand("Elder of the Six Samurai", 0);
        assertFalse(tryProcedure(d, 0, elder));
        d.monster("Sangan", 1);
        procedure(d, 0, elder);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elder));
        assertFalse(tryProcedure(d, 0, d.hand("Elder of the Six Samurai", 0)), "vous contrôlez un monstre");
    }

    @Test
    void advisorDeclaresATypeThatCannotAttackNorBeSpecialSummoned() {
        RealDuel d = turn(3);
        d.monster(IROU, 0);
        CardInstance advisor = d.hand("Shien's Advisor", 0), foe = d.monster("Sangan", 1), dead = d.grave("Sangan", 1);
        normal(d, 0, advisor);
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        option(d, MonsterRace.FIEND.ordinal());
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        d.ok(1, new Action.NextPhase());
        d.settle();
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, advisor.uid)).accepted());
        d.advanceTo(4, Phase.MAIN2);
        CardInstance reborn = d.hand("Monster Reborn", 1);
        assertTrue(d.offer(1, reborn).map(o -> !o.targetCandidates().contains(dead.uid)).orElse(true));
    }

    @Test
    void advisorWithoutASixSamuraiDeclaresNothing() {
        RealDuel d = turn(3);
        CardInstance advisor = d.hand("Shien's Advisor", 0);
        normal(d, 0, advisor);
        d.settle();
        assertTrue(d.decision() instanceof PendingDecision.OpenGameState);
    }

    @Test
    void dojoCountsSummonsAndCallsASamuraiByLevel() {
        RealDuel d = turn(3);
        CardInstance dojo = d.setCard("Shien's Dojo", 0);
        d.activate(0, dojo);
        d.settle();
        CardInstance irou = d.hand(IROU, 0), yaichi = onDeck(d, YAICHI, 0), shien = onDeck(d, "Great Shogun Shien", 0);
        normal(d, 0, irou);
        d.settle();
        assertFalse(d.canUse(0, dojo), "1 compteur : aucun Niveau 1");
        for (int i = 0; i < 2; i++) {
            CardInstance elder = d.hand("Elder of the Six Samurai", 0);
            d.e.state().moveCard(d.e.state().card(irou.uid), ZoneType.GRAVEYARD, 0, -1);
            d.monster("Sangan", 1);
            for (CardInstance m : List.copyOf(d.e.state().player(0).monsters())) d.e.state().moveCard(m, ZoneType.GRAVEYARD, 0, -1);
            procedure(d, 0, elder);
            d.settle();
        }
        d.activate(0, dojo);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dojo));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, now(d, yaichi)));
        assertEquals(ZoneType.DECK, zone(d, now(d, shien)), "Niveau 7 > 3");
    }

    @Test
    void dualWieldReturnsTwoCardsWhenOnlyOneSamuraiAttacks() {
        RealDuel d = turn(3);
        CardInstance wield = d.setCard("Six Style - Dual Wield", 0), irou = d.monster(IROU, 0);
        CardInstance a = d.monster("Sangan", 1), b = d.setCard("Mirror Force", 1);
        d.activate(0, wield, a, b);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));

        RealDuel two = turn(3);
        CardInstance w = two.setCard("Six Style - Dual Wield", 0);
        two.monster(IROU, 0);
        two.monster("Sangan", 0);
        two.monster("Sangan", 1);
        two.setCard("Mirror Force", 1);
        assertFalse(two.canUse(0, w), "deux monstres");
        RealDuel def = turn(3);
        CardInstance w2 = def.setCard("Six Style - Dual Wield", 0);
        def.monster(IROU, 0, DEF);
        def.monster("Sangan", 1);
        def.setCard("Mirror Force", 1);
        assertFalse(def.canUse(0, w2), "en Défense");
        assertNotNull(irou);
    }

    @Test
    void tygeriusSearchesAfterAGladiatorSummonsIt() {
        RealDuel d = turn(3);
        CardInstance laq = d.monster(LAQUARI, 0), tig = onDeck(d, "Gladiator Beast Tygerius", 0), best = onDeck(d, BESTIARI, 0);
        CardInstance cost = d.hand(LAQUARI, 0);
        attack(d, laq, null);
        d.settle();
        for (int i = 0; i < 60 && d.e.state().card(tig.uid).zone() != ZoneType.MONSTER_ZONE; i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t) d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
            else if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(0, new Action.NextPhase());
            else if (d.decision() instanceof PendingDecision.SelectCards s)
                d.ok(s.player(), new Action.Select(s.candidates().contains(tig.uid) ? List.of(tig.uid) : s.candidates().subList(0, s.min())));
            else d.settleOneForTest();
        }
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, now(d, tig)));
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) d.settleOneForTest();
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            if (d.decision() instanceof PendingDecision.SelectCards s)
                d.ok(s.player(), new Action.Select(s.candidates().contains(cost.uid) ? List.of(cost.uid)
                        : s.candidates().contains(best.uid) ? List.of(best.uid) : s.candidates().subList(0, s.min())));
            else d.settleOneForTest();
        }
        assertEquals(ZoneType.GRAVEYARD, zone(d, now(d, cost)));
    }

    @Test
    void tygeriusNormalSummonedHasNoEffectAndIsNeverFusionMaterial() {
        RealDuel d = turn(3);
        CardInstance tig = d.hand("Gladiator Beast Tygerius", 0);
        onDeck(d, BESTIARI, 0);
        d.hand(LAQUARI, 0);
        normal(d, 0, tig);
        d.settle();
        assertTrue(d.decision() instanceof PendingDecision.OpenGameState);
        CardInstance other = d.monster(LAQUARI, 0), ess = extra(d, "Gladiator Beast Essedarii", 0);
        assertFalse(tryProcedure(d, 0, ess, tig, other));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.fusionMaterial(RealDuel.card("Gladiator Beast Gyzarus"),
                RealDuel.card("Gladiator Beast Tygerius")));
    }

    @Test
    void essedariiShufflesItsTwoMaterialsAndCannotBeRebornUnlessProperlySummoned() {
        RealDuel d = turn(3);
        CardInstance a = d.monster(LAQUARI, 0), b = d.monster(BESTIARI, 0), ess = extra(d, "Gladiator Beast Essedarii", 0);
        procedure(d, 0, ess, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ess));
        assertTrue(d.where(0, ZoneType.DECK, c -> c.data.name().equals(LAQUARI)).size() == 1);
        RealDuel g = turn(3);
        CardInstance dead = g.grave("Gladiator Beast Essedarii", 0), reborn = g.hand("Monster Reborn", 0);
        assertTrue(g.offer(0, reborn).map(o -> !o.targetCandidates().contains(dead.uid)).orElse(true));
    }

    @Test
    void essedariiNeedsTwoGladiators() {
        RealDuel d = turn(3);
        CardInstance a = d.monster(LAQUARI, 0), b = d.monster("Gemini Elf", 0), ess = extra(d, "Gladiator Beast Essedarii", 0);
        assertFalse(tryProcedure(d, 0, ess, a, b));
    }

    @Test
    void gladiatorTamingTurnsOrStealsUntilTheEndPhase() {
        RealDuel d = turn(3);
        d.monster(LAQUARI, 0);
        CardInstance taming = d.hand("Gladiator Taming", 0), elf = d.monster("Gemini Elf", 1);
        d.activate(0, taming, "taming_turn", elf);
        d.settle();
        assertTrue(d.e.state().card(elf.uid).position().isDefense());

        RealDuel s = turn(3);
        CardInstance t2 = s.hand("Gladiator Taming", 0), theirs = s.monster(BESTIARI, 1), elf2 = s.monster("Gemini Elf", 1);
        assertFalse(s.offer(0, t2, "taming_take").orElseThrow().targetCandidates().contains(elf2.uid));
        s.activate(0, t2, "taming_take", theirs);
        s.settle();
        assertEquals(0, s.e.state().card(theirs.uid).controller());
        s.advanceTo(4, Phase.MAIN1);
        assertEquals(1, s.e.state().card(theirs.uid).controller());
    }

    @Test
    void gladiatorTamingNeedsAFaceUpGladiator() {
        RealDuel d = turn(3);
        CardInstance taming = d.hand("Gladiator Taming", 0);
        d.monster("Gemini Elf", 1);
        assertFalse(d.canUse(0, taming));
    }

    @Test
    void blueRoseRevivesAPlantOrBlackRoseWhenDestroyedOnTheField() {
        RealDuel d = turn(3);
        CardInstance blue = d.monster("Blue Rose Dragon", 0), rose = d.grave("Black Rose Dragon", 0), elf = d.grave("Gemini Elf", 0);
        d.e.state().card(rose.uid).markProperlySummoned();
        d.activate(0, d.hand("Dark Hole", 0));
        d.toTrigger(blue);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertTrue(t.trigger().targetCandidates().contains(rose.uid));
        assertFalse(t.trigger().targetCandidates().contains(elf.uid));
        fire(d, blue, rose);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rose));
    }

    @Test
    void blueRoseDoesNotTriggerWhenDiscarded() {
        RealDuel d = turn(3);
        CardInstance blue = d.grave("Blue Rose Dragon", 0);
        d.grave("Black Rose Dragon", 0);
        d.settle();
        assertFalse(d.canUse(0, blue));
    }

    @Test
    void axeDragonuteGoesToDefenseAfterAttacking() {
        RealDuel d = turn(3);
        CardInstance axe = d.monster("Axe Dragonute", 0);
        attack(d, axe, null);
        d.settle();
        assertTrue(d.e.state().card(axe.uid).position().isDefense());
        assertEquals(6000, d.lp(1));
    }

    @Test
    void axeDragonuteStaysInAttackWhenItOnlyGetsAttacked() {
        RealDuel d = turn(4);
        CardInstance axe = d.monster("Axe Dragonute", 0), elf = d.monster("Gemini Elf", 1);
        attack(d, elf, axe);
        d.settle();
        assertFalse(d.e.state().card(axe.uid).position().isDefense());
    }

    @Test
    void localizedTornadoShufflesHandAndGraveyard() {
        RealDuel d = turn(3);
        CardInstance t = d.setCard("Localized Tornado", 0);
        d.grave("Gemini Elf", 0);
        d.hand("Sangan", 0);
        d.activate(0, t);
        d.settle();
        assertEquals(0, d.handSize(0));
        assertEquals(1, d.graveSize(0), "seul le Piège lui-même reste");
    }

    @Test
    void localizedTornadoNeedsSomethingToShuffle() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance t = d.setCard("Localized Tornado", 0);
        assertFalse(d.canUse(0, t));
    }
}
