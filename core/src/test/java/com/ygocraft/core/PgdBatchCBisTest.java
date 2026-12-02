package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.ygocraft.core.PgdBatchBTest.until;
import static com.ygocraft.core.PgdBatchCTest.attack;
import static org.junit.jupiter.api.Assertions.*;

/**
 * PGD, lot C' (24e-4-bis) — les cartes qui demandaient une mécanique nouvelle : Maiden of the Aqua, Mucus Yolk, Moisture
 * Creature, Wandering Mummy, Great Dezard et Fushioh Richie, avec les vraies données ({@link RealDuel}).
 */
class PgdBatchCBisTest {

    // ================================================================== Maiden of the Aqua

    @Test
    void maidenOfTheAquaMakesTheFieldUmiWithoutItsBonus() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance wall = d.setCard("Tornado Wall", 0);
        assertFalse(d.canUse(0, wall), "Tornado Wall : il faut « Umi »");
        CardInstance maiden = d.monster("Maiden of the Aqua", 0);
        assertTrue(d.canUse(0, wall), "Maiden face recto : le Terrain est traité comme « Umi »");
        assertEquals(700, d.e.effectiveAtk(maiden), "pas de bonus d'Umi (Aqua)");
        assertEquals(2000, d.e.effectiveDef(maiden));
    }

    @Test
    void maidenOfTheAquaStopsWorkingUnderAnActiveFieldSpell() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance wall = d.setCard("Tornado Wall", 0);
        d.monster("Maiden of the Aqua", 0);
        CardInstance forest = d.hand("Forest", 1);
        d.e.state().moveCard(forest, ZoneType.FIELD_ZONE, 1, 0);
        forest.setFaceUp(true);
        assertFalse(d.canUse(0, wall), "une Magie de Terrain face recto : plus d'« Umi »");
    }

    @Test
    void maidenOfTheAquaFaceDownDoesNothing() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance wall = d.setCard("Tornado Wall", 0);
        d.monster("Maiden of the Aqua", 0, BattlePosition.FACE_DOWN_DEFENSE);
        assertFalse(d.canUse(0, wall));
    }

    @Test
    void deepseaWarriorIsUnaffectedBySpellsWithMaiden() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        d.monster("Maiden of the Aqua", 0);
        CardInstance warrior = d.monster("Deepsea Warrior", 0);
        CardInstance moon = d.hand("Book of Moon", 0);
        if (d.offer(0, moon).map(a -> a.targetCandidates().contains(warrior.uid)).orElse(false)) {
            d.activate(0, moon, warrior);
            d.settle();
        }
        assertTrue(warrior.isFaceUp(), "Deepsea Warrior n'est pas affecté par les Magies quand « Umi » est là");
    }

    // ================================================================== Mucus Yolk

    @Test
    void mucusYolkAttacksDirectlyAndGrowsAtYourNextStandbyPhase() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance yolk = d.monster("Mucus Yolk", 0);
        d.monster("Gemini Elf", 1);
        d.activate(0, d.hand("Axe of Despair", 0), yolk);                 // +1000 : sinon 0 dommage
        d.settle();
        assertEquals(1000, d.e.effectiveAtk(yolk));
        d.toBattle(3);
        attack(d, 0, yolk, null);
        assertEquals(8000 - 1000, d.lp(1), "attaque directe malgré Gemini Elf");
        assertEquals(1000, d.e.effectiveAtk(yolk), "pas avant votre prochaine Standby Phase");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1000, d.e.effectiveAtk(yolk), "la Standby Phase adverse ne compte pas");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(2000, d.e.effectiveAtk(yolk), "+1000 à votre Standby Phase");
        d.toBattle(5);
        attack(d, 0, yolk, null);
        d.advanceTo(7, Phase.MAIN1);
        assertEquals(3000, d.e.effectiveAtk(yolk), "chaque fois : cumulé");
    }

    @Test
    void mucusYolkLosesItsGrowthWhenItLeavesTheField() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance yolk = d.monster("Mucus Yolk", 0);
        d.activate(0, d.hand("Axe of Despair", 0), yolk);
        d.settle();
        d.toBattle(3);
        attack(d, 0, yolk, null);
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(2000, d.e.effectiveAtk(yolk));
        d.e.state().moveCard(yolk, ZoneType.HAND, 0, -1);
        d.e.state().moveCard(yolk, ZoneType.MONSTER_ZONE, 0, d.e.state().player(0).freeMonsterZone());
        yolk.setPosition(BattlePosition.FACE_UP_ATTACK);
        assertEquals(0, d.e.effectiveAtk(yolk), "nouvelle carte : la hausse est perdue");
    }

    // ================================================================== Moisture Creature

    static RealDuel moistureBoard(List<CardInstance> tributes, List<CardInstance> theirs) {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        for (String n : List.of("Celtic Guardian", "Gemini Elf", "Beaver Warrior", "Mystical Elf")) tributes.add(d.monster(n, 0));
        theirs.add(d.setCard("Dark Hole", 1));
        theirs.add(d.setCard("Mirror Force", 1));
        return d;
    }

    @Test
    void moistureCreatureWithThreeTributesDestroysTheOpponentsSpellsAndTraps() {
        List<CardInstance> mine = new java.util.ArrayList<>(), theirs = new java.util.ArrayList<>();
        RealDuel d = moistureBoard(mine, theirs);
        CardInstance mc = d.hand("Moisture Creature", 0);
        d.ok(0, new Action.NormalSummon(mc.uid, List.of(mine.get(0).uid, mine.get(1).uid, mine.get(2).uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, mc.zone());
        for (CardInstance c : theirs) assertEquals(ZoneType.GRAVEYARD, c.zone(), c + " détruite");
    }

    @Test
    void moistureCreatureWithTwoTributesIsJustATributeSummon() {
        List<CardInstance> mine = new java.util.ArrayList<>(), theirs = new java.util.ArrayList<>();
        RealDuel d = moistureBoard(mine, theirs);
        CardInstance mc = d.hand("Moisture Creature", 0);
        d.ok(0, new Action.NormalSummon(mc.uid, List.of(mine.get(0).uid, mine.get(1).uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, mc.zone());
        for (CardInstance c : theirs) assertEquals(ZoneType.SPELL_TRAP_ZONE, c.zone(), c + " reste");
    }

    @Test
    void onlyMoistureCreatureMayUseThreeTributesAndNeverFour() {
        List<CardInstance> mine = new java.util.ArrayList<>(), theirs = new java.util.ArrayList<>();
        RealDuel d = moistureBoard(mine, theirs);
        CardInstance mc = d.hand("Moisture Creature", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(mc.uid, mine.stream().map(c -> c.uid).toList())).accepted(), "4 Sacrifices : non");
        CardInstance dragon = d.hand("Blue-Eyes White Dragon", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(dragon.uid, List.of(mine.get(0).uid, mine.get(1).uid, mine.get(2).uid))).accepted(),
                "un autre monstre de Niveau 7+ : toujours 2 Sacrifices");
    }

    // ================================================================== Wandering Mummy

    @Test
    void wanderingMummyGoesFaceDownAndShufflesTheFaceDownMonsters() {
        boolean moved = false;
        for (long seed = 1; seed <= 12; seed++) {
            RealDuel d = new RealDuel(seed);
            d.advanceTo(3, Phase.MAIN1);
            CardInstance mummy = d.monster("Wandering Mummy", 0);
            CardInstance x = d.monster("Celtic Guardian", 0, BattlePosition.FACE_DOWN_DEFENSE);
            CardInstance y = d.monster("Gemini Elf", 0, BattlePosition.FACE_DOWN_DEFENSE);
            CardInstance shown = d.monster("Beaver Warrior", 0);              // face recto : ne bouge pas
            int shownSeq = shown.sequence();
            Set<Integer> zones = Set.of(mummy.sequence(), x.sequence(), y.sequence());
            int[] before = {mummy.sequence(), x.sequence(), y.sequence()};
            Set<Integer> oldUids = Set.of(mummy.uid, x.uid, y.uid);
            d.activate(0, mummy);
            d.settle();
            for (CardInstance c : List.of(mummy, x, y)) {
                assertEquals(BattlePosition.FACE_DOWN_DEFENSE, c.position());
                assertFalse(oldUids.contains(c.uid), "nouvel identifiant : l'adversaire ne suit pas la carte");
            }
            assertEquals(zones, new HashSet<>(List.of(mummy.sequence(), x.sequence(), y.sequence())), "mêmes zones");
            assertEquals(shownSeq, shown.sequence());
            if (before[0] != mummy.sequence() || before[1] != x.sequence()) moved = true;
            for (CardView v : d.e.viewFor(1).cards())
                if (v.controller() == 0 && v.zone() == ZoneType.MONSTER_ZONE && zones.contains(v.sequence()))
                    assertEquals(CardView.HIDDEN, v.cardId(), "l'adversaire ne voit pas quelle carte est où");
        }
        assertTrue(moved, "les monstres face verso changent de place");
    }

    @Test
    void wanderingMummyOncePerTurnAndOnlyFaceUp() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance mummy = d.monster("Wandering Mummy", 0);
        assertTrue(d.canUse(0, mummy));
        d.activate(0, mummy);
        d.settle();
        assertFalse(d.canUse(0, mummy), "face verso : plus d'effet");
    }

    // ================================================================== Great Dezard & Fushioh Richie

    /** Great Dezard qui a détruit {@code wins} monstres au combat (une attaque par tour : tours 3, 5…), en Main Phase 2. */
    static CardInstance dezardWith(RealDuel d, int wins) {
        d.advanceTo(3, Phase.MAIN1);
        CardInstance dezard = d.monster("Great Dezard", 0);
        for (int i = 0; i < wins; i++) {
            int turn = 3 + 2 * i;
            d.advanceTo(turn, Phase.MAIN1);
            CardInstance victim = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_ATTACK);   // 800 ATK
            d.toBattle(turn);
            attack(d, 0, dezard, victim);
            assertEquals(ZoneType.GRAVEYARD, victim.zone());
        }
        d.ok(0, new Action.NextPhase());
        d.settle();
        return dezard;
    }

    @Test
    void greatDezardNegatesTargetingSpellsAfterOneWin() {
        RealDuel d = new RealDuel();
        CardInstance dezard = dezardWith(d, 0);
        CardInstance moon = d.hand("Book of Moon", 0);
        d.activate(0, moon, dezard);
        d.settle();
        assertFalse(dezard.isFaceUp(), "sans victoire : Book of Moon fonctionne");

        RealDuel w = new RealDuel();
        CardInstance won = dezardWith(w, 1);
        assertEquals(Phase.MAIN2, w.e.state().phase());
        CardInstance moon2 = w.hand("Book of Moon", 0);
        w.activate(0, moon2, won);
        w.settle();
        assertTrue(won.isFaceUp(), "1 victoire : la Magie qui le cible est annulée");
        assertEquals(ZoneType.GRAVEYARD, moon2.zone(), "… et détruite");
        assertTrue(w.offer(0, won, "two").isEmpty(), "il faut 2 victoires pour Fushioh Richie");
    }

    @Test
    void greatDezardWithTwoWinsTributesItselfForFushiohRichie() {
        RealDuel d = new RealDuel();
        CardInstance richie = d.deck("Fushioh Richie", 0);
        CardInstance dezard = dezardWith(d, 2);
        assertTrue(d.offer(0, dezard, "two").isPresent(), "2 victoires : l'effet est proposé");
        d.activate(0, dezard, "two");
        PendingDecision.SelectCards pick = until(d, "ygocraft.select.special_summon");
        assertTrue(pick.candidates().contains(richie.uid));
        d.ok(0, new Action.Select(List.of(richie.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, dezard.zone(), "Great Dezard Sacrifié");
        assertEquals(ZoneType.MONSTER_ZONE, richie.zone(), "Fushioh Richie Invoqué depuis le Deck");
    }

    @Test
    void fushiohRichieCannotBeSummonedAnyOtherWay() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance inHand = d.hand("Fushioh Richie", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(inHand.uid, List.of())).accepted(), "pas d'Invocation Normale");
        CardInstance mummyCall = d.hand("Call of the Mummy", 0);          // Zombie de la main, sans monstre
        d.activate(0, mummyCall);
        d.settle();
        assertTrue(d.offer(0, mummyCall, "mummy").isEmpty(), "Call of the Mummy ne peut pas l'Invoquer (seul Zombie en main)");

        CardInstance dead = d.grave("Fushioh Richie", 0);
        dead.markProperlySummoned();                                     // même après une Invocation correcte
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertTrue(d.offer(0, reborn).map(a -> !a.targetCandidates().contains(dead.uid)).orElse(true),
                "jamais ressuscité (« Must be Special Summoned by »)");
    }

    @Test
    void fushiohRichieNegatesTargetingTrapsAndRaisesAZombieWhenFlipped() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance zombie = d.grave("Pyramid Turtle", 0);
        CardInstance richie = d.monster("Fushioh Richie", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.ok(0, new Action.FlipSummon(richie.uid));
        PendingDecision.PlaceTrigger t = assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision());
        assertTrue(t.optional(), "« you can »");
        assertTrue(t.trigger().targetCandidates().contains(zombie.uid));
        d.ok(0, new Action.Activate(richie.uid, "rise", List.of(zombie.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zombie.zone(), "Zombie de votre Cimetière Invoqué");

        RealDuel w = new RealDuel();
        w.advanceTo(3, Phase.MAIN1);
        CardInstance r2 = w.monster("Fushioh Richie", 0);
        CardInstance foe = w.monster("Gemini Elf", 1);
        CardInstance breakCard = w.setCard("Raigeki Break", 0);
        w.hand("Beaver Warrior", 0);                                      // coût : défausser 1 carte
        assertTrue(w.offer(0, breakCard).orElseThrow().targetCandidates().contains(r2.uid), "il peut être ciblé…");
        w.activate(0, breakCard, r2);
        PendingDecision x = w.decision();
        if (x instanceof PendingDecision.SelectCards sel) w.ok(0, new Action.Select(List.of(sel.candidates().getFirst())));
        w.settle();
        assertEquals(ZoneType.MONSTER_ZONE, r2.zone(), "… mais le Piège qui le cible est annulé");
        assertEquals(ZoneType.GRAVEYARD, breakCard.zone(), "et détruit");
        assertEquals(ZoneType.MONSTER_ZONE, foe.zone());
    }
}
