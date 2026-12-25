package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** DT05, lot D : Chevaliers-Gemmes, Laval, Eternal Drought. */
class Dt05DCardsTest {
    private static final String[] LAVALS = {"Laval Miller", "Laval Burner", "Laval Forest Sprite", "Laval Judgment Lord"};

    /** {@code n} « Laval » de noms différents au Cimetière de {@code p}. */
    private static void lavalGrave(RealDuel d, int p, int n) { for (int i = 0; i < n; i++) d.grave(LAVALS[i], p); }

    private static List<String> names(List<CardInstance> l) { return l.stream().map(c -> c.data.name()).toList(); }

    private static void chooseFirst(RealDuel d) {
        for (int i = 0; i < 20; i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(s.candidates().subList(0, Math.max(1, s.min()))));
            else return;
        }
    }

    // ------------------------------------------------------------ Gem-Knight

    @Test
    void alexandriteTributesItselfAndCallsAGemKnightNormal() {
        RealDuel d = turn(3);
        CardInstance alex = d.monster("Gem-Knight Alexandrite", 0);
        CardInstance garnet = d.deck("Gem-Knight Garnet", 0);
        d.deck("Gem-Armadillo", 0);
        d.activate(0, alex);
        chooseFirst(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, alex));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, garnet));
    }

    @Test
    void alexandriteNeedsAGemKnightNormalInDeck() {
        RealDuel d = turn(3);
        CardInstance alex = d.monster("Gem-Knight Alexandrite", 0);
        d.deck("Gem-Armadillo", 0);   // à effet : pas un Monstre Normal
        assertFalse(d.canUse(0, alex));
    }

    @Test
    void armadilloSearchesOnNormalSummonOnly() {
        RealDuel d = turn(3);
        CardInstance arm = d.hand("Gem-Armadillo", 0);
        CardInstance garnet = d.deck("Gem-Knight Garnet", 0);
        normal(d, 0, arm);
        fire(d, arm);
        chooseFirst(d);
        assertEquals(ZoneType.HAND, zone(d, garnet));
    }

    @Test
    void armadilloWithoutGemKnightInDeckDoesNotTrigger() {
        RealDuel d = turn(3);
        CardInstance arm = d.hand("Gem-Armadillo", 0);
        normal(d, 0, arm);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, arm));
    }

    @Test
    void merchantBoostsMyEarthNormalMonsterInTheDamageStep() {
        RealDuel d = turn(3);
        CardInstance garnet = d.monster("Gem-Knight Garnet", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance merchant = d.hand("Gem-Merchant", 0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(garnet.uid, foe.uid));
        d.untilOffered(0, merchant);
        d.activate(0, merchant);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, merchant));
        assertEquals(2900, d.atk(garnet));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, garnet));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        d.endTurn();
        assertEquals(1900, d.atk(garnet));
    }

    @Test
    void merchantIsNotForEffectMonstersNorOutsideTheDamageStep() {
        RealDuel d = turn(3);
        CardInstance arm = d.monster("Gem-Armadillo", 0);
        CardInstance merchant = d.hand("Gem-Merchant", 0);
        assertFalse(d.canUse(0, merchant));
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(arm.uid, Action.DeclareAttack.DIRECT));
        for (int i = 0; i < 30 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(0, merchant));
            d.ok(w.player(), new Action.Pass());
        }
    }

    private static CardInstance ruby(RealDuel d) {
        CardInstance fusion = extra(d, "Gem-Knight Ruby", 0);
        CardInstance poly = d.hand("Gem-Knight Fusion", 0);
        d.hand("Gem-Knight Garnet", 0);
        d.hand("Gem-Knight Sapphire", 0);
        d.activate(0, poly);
        chooseFirst(d);
        return now(d, fusion);
    }

    @Test
    void gemKnightFusionSummonsFromHandAndReturnsFromTheGraveyard() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance r = ruby(d);
        assertEquals(ZoneType.MONSTER_ZONE, r.zone());
        CardInstance poly = d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("Gem-Knight Fusion")).getFirst();
        d.activate(0, poly, "grave_return");
        chooseFirst(d);
        assertEquals(ZoneType.HAND, zone(d, poly));
        assertEquals(1, d.where(0, ZoneType.BANISHED, c -> true).size());
    }

    @Test
    void gemKnightFusionNeedsMaterialsAndCannotReturnWithoutGemKnights() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        extra(d, "Gem-Knight Ruby", 0);
        CardInstance poly = d.hand("Gem-Knight Fusion", 0);
        d.hand("Gem-Knight Garnet", 0);
        assertFalse(d.canUse(0, poly));
        CardInstance dead = d.grave("Gem-Knight Fusion", 0);
        assertFalse(d.canUse(0, dead));
    }

    @Test
    void rubyTributesAGemMonsterForItsAtkAndPierces() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance r = ruby(d);
        CardInstance tour = d.monster("Gem-Knight Tourmaline", 0);
        CardInstance wall = d.monster("Gem-Knight Sapphire", 1, DEF);
        d.activate(0, r);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, tour);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, tour));
        assertEquals(4100, d.atk(r));
        assertFalse(d.canUse(0, r), "une fois par tour");
        attack(d, r, wall);
        d.settle();
        assertEquals(8000 - 2000, d.lp(1));
    }

    @Test
    void rubyCannotBeRevivedWithoutAProperSummonAndRejectsSubstitutes() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance r = d.grave("Gem-Knight Ruby", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(a -> a.targetCandidates().contains(r.uid)).orElse(false));
    }

    private static CardInstance fuse(RealDuel d, String fusion, String named) {
        CardInstance f = extra(d, fusion, 0);
        CardInstance poly = d.hand("Gem-Knight Fusion", 0);
        d.hand(named, 0);
        d.hand("Gem-Knight Garnet", 0);
        d.activate(0, poly);
        chooseFirst(d);
        return now(d, f);
    }

    @Test
    void aquamarineTurnsToDefenseAfterAttackingAndBouncesWhenSentFromTheField() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance a = fuse(d, "Gem-Knight Aquamarine", "Gem-Knight Sapphire");
        assertEquals(ZoneType.MONSTER_ZONE, a.zone());
        attack(d, a, null);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertTrue(now(d, a).position().isDefense());
        CardInstance drought = d.hand("Dark Hole", 0);
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, drought);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
    }

    @Test
    void aquamarineReturnsAnOpponentCardToHand() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance a = fuse(d, "Gem-Knight Aquamarine", "Gem-Knight Sapphire");
        CardInstance set = d.setCard("Dark Hole", 1);
        CardInstance fissure = d.hand("Fissure", 1);
        d.endTurn();
        d.activate(1, fissure);
        d.passAll();
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.PlaceTrigger t; i++) {
            d.ok(t.player(), new Action.Activate(a.uid, t.trigger().effectKey(), List.of(set.uid)));
            d.passAll();
        }
        assertEquals(ZoneType.HAND, zone(d, set));
    }

    @Test
    void topazAttacksTwiceAndBurnsWithTheDestroyedAtk() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance t = fuse(d, "Gem-Knight Topaz", "Gem-Knight Tourmaline");
        CardInstance a = d.monster("Gem-Knight Sapphire", 1);                  // ATK 0
        CardInstance b = d.monster("Gem-Armadillo", 1);                        // ATK 1700
        attack(d, t, b);
        d.settle();
        assertEquals(8000 - 100 - 1700, d.lp(1));
        attack(d, t, a);
        d.settle();
        assertEquals(8000 - 100 - 1700 - 1800, d.lp(1));
    }

    @Test
    void gemEnhancementTributesThenRevives() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Gem-Enhancement", 0);
        CardInstance arm = d.monster("Gem-Knight Sapphire", 0);
        CardInstance garnet = d.grave("Gem-Knight Garnet", 0);
        d.activate(0, trap);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, arm);
        var s = (PendingDecision.SelectCards) d.decision();
        assertTrue(s.candidates().contains(garnet.uid));
        d.ok(0, new Action.Select(List.of(garnet.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, arm));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, garnet));
    }

    @Test
    void gemEnhancementNeedsAGemKnightToTribute() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Gem-Enhancement", 0);
        d.monster("Laval Miller", 0);
        d.grave("Gem-Knight Garnet", 0);
        assertFalse(d.canUse(0, trap));
    }

    // ------------------------------------------------------------ Laval

    @Test
    void millerSendsTwoLavalsWhenDestroyedByBattle() {
        RealDuel d = turn(3);
        CardInstance m = d.monster("Laval Miller", 0);
        CardInstance x = d.deck("Laval Burner", 0), y = d.deck("Laval Warrior", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        attack(d, m, foe);
        fire(d, m);
        chooseFirst(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, x));
        assertEquals(ZoneType.GRAVEYARD, zone(d, y));
    }

    @Test
    void millerNeedsTwoLavalsInDeck() {
        RealDuel d = turn(3);
        CardInstance m = d.monster("Laval Miller", 0);
        CardInstance x = d.deck("Laval Burner", 0);
        attack(d, m, d.monster("Summoned Skull", 1));
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, x));
    }

    private static CardInstance synchro(RealDuel d, String name, CardInstance... mats) {
        CardInstance s = extra(d, name, 0);
        SynchroTest.synchro(d, s, mats);
        return s;
    }

    @Test
    void eagleComesBackAfterASynchroWithThreeLavalsAndIsBanishedLater() {
        RealDuel d = turn(3);
        lavalGrave(d, 0, 3);
        CardInstance eagle = d.monster("Soaring Eagle Above the Searing Land", 0);
        CardInstance burner = d.monster("Laval Burner", 0);
        CardInstance greater = extra(d, "Laval the Greater", 0);
        SynchroTest.synchro(d, greater, eagle, burner);
        fire(d, eagle);
        chooseFirst(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, eagle));
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        chooseFirst(d);
        assertEquals(ZoneType.BANISHED, zone(d, eagle));
    }

    @Test
    void eagleStaysDeadWithOnlyTwoLavalNames() {
        RealDuel d = turn(3);
        d.grave("Laval Miller", 0);
        d.grave("Laval Miller", 0);
        d.grave("Laval Warrior", 0);
        CardInstance eagle = d.monster("Soaring Eagle Above the Searing Land", 0);
        synchro(d, "Laval the Greater", eagle, d.monster("Laval Burner", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, eagle));
    }

    @Test
    void greaterSendsACardFromHandWhenSynchroSummoned() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance card = d.hand("Dark Hole", 0);
        synchro(d, "Laval the Greater", d.monster("Soaring Eagle Above the Searing Land", 0), d.monster("Laval Burner", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, card));
    }

    @Test
    void greaterBanishesALavalInsteadOfBeingDestroyedByAnEffect() {
        RealDuel d = turn(3);
        CardInstance greater = d.monster("Laval the Greater", 0);
        CardInstance lav = d.grave("Laval Miller", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(List.of(lav.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, greater));
        assertEquals(ZoneType.BANISHED, zone(d, lav));
    }

    @Test
    void greaterIsNotProtectedFromBattleNorWithoutALaval() {
        RealDuel d = turn(3);
        CardInstance greater = d.monster("Laval the Greater", 0);
        CardInstance lav = d.grave("Laval Miller", 0);
        CardInstance big = d.monster("Gem-Knight Ruby", 1);                    // 2500
        attack(d, greater, big);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, greater));
        assertEquals(ZoneType.GRAVEYARD, zone(d, lav));
        RealDuel d2 = turn(3);
        CardInstance g2 = d2.monster("Laval the Greater", 0);
        d2.activate(0, d2.hand("Dark Hole", 0));
        d2.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d2, g2));
    }

    @Test
    void warriorBurnsOnlyWithFourNames() {
        RealDuel d = turn(3);
        lavalGrave(d, 0, 4);
        CardInstance w = d.monster("Laval Warrior", 0);
        CardInstance foe = d.monster("Gem-Armadillo", 1);
        attack(d, w, foe);
        d.settle();
        assertEquals(8000 - 100 - 1700, d.lp(1));
        RealDuel d3 = turn(3);
        lavalGrave(d3, 0, 3);
        CardInstance w3 = d3.monster("Laval Warrior", 0);
        attack(d3, w3, d3.monster("Gem-Armadillo", 1));
        d3.settle();
        assertEquals(8000 - 100, d3.lp(1));
    }

    @Test
    void prominenceGainsAtkOncePerTurnByBanishing() {
        RealDuel d = turn(3);
        CardInstance p = d.monster("Prominence, Molten Swordsman", 0);
        assertFalse(d.canUse(0, p), "rien à bannir");
        CardInstance lav = d.grave("Laval Miller", 0);
        d.grave("Laval Burner", 0);
        d.activate(0, p);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, lav);
        d.settle();
        assertEquals(2100, d.atk(p));
        assertEquals(ZoneType.BANISHED, zone(d, lav));
        assertFalse(d.canUse(0, p));
        d.endTurn();
        assertEquals(1800, d.atk(p));
    }

    @Test
    void forestSpriteBoostsLavalsWhenSentFromTheField() {
        RealDuel d = turn(3);
        CardInstance sprite = d.monster("Laval Forest Sprite", 0);
        CardInstance w = d.monster("Laval Warrior", 0);
        d.grave("Laval Miller", 0);
        CardInstance hole = d.hand("Tribute to the Doomed", 0);
        CardInstance fodder = d.hand("Dark Hole", 0);
        d.activate(0, hole, sprite);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sprite));
        assertEquals(1800 + 400, d.atk(w));                                     // Miller + Sprite au Cimetière
        d.endTurn();
        assertEquals(1800, d.atk(w));
    }

    @Test
    void kayennBanishesItselfAndBoostsForGood() {
        RealDuel d = turn(3);
        CardInstance k = d.grave("Kayenn, the Master Magma Blacksmith", 0);
        assertFalse(d.canUse(0, k), "aucun Laval face recto");
        CardInstance w = d.monster("Laval Warrior", 0);
        d.activate(0, k);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, k));
        assertEquals(2200, d.atk(w));
        d.endTurn();
        assertEquals(2200, d.atk(w));
    }

    @Test
    void burnerSpecialSummonsWithThreeNames() {
        RealDuel d = turn(3);
        CardInstance burner = d.hand("Laval Burner", 0);
        lavalGrave(d, 0, 2);
        assertFalse(tryProcedure(d, 0, burner));
        d.grave("Laval Warrior", 0);
        procedure(d, 0, burner);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, burner));
    }

    @Test
    void judgmentLordBurnsAndCannotAttack() {
        RealDuel d = turn(3);
        CardInstance lord = d.monster("Laval Judgment Lord", 0);
        CardInstance lav = d.grave("Laval Miller", 0);
        d.grave("Laval Burner", 0);
        d.activate(0, lord);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, lav);
        d.settle();
        assertEquals(7000, d.lp(1));
        assertFalse(d.canUse(0, lord), "une fois par tour");
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(lord.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void lavalvalShufflesTwoAndReturnsAnOpponentCard() {
        RealDuel d = turn(3);
        CardInstance drag = d.monster("Lavalval Dragon", 0);
        CardInstance foe = d.setCard("Dark Hole", 1);
        d.grave("Laval the Greater", 0);                                       // Synchro : ne va pas au Main Deck
        d.grave("Laval Miller", 0);
        assertFalse(d.canUse(0, drag), "un seul Laval du Main Deck");
        CardInstance b = d.grave("Laval Burner", 0);
        d.activate(0, drag, foe);
        chooseFirst(d);
        assertEquals(ZoneType.HAND, zone(d, foe));
        assertEquals(1, d.where(0, ZoneType.GRAVEYARD, c -> true).size());
    }

    @Test
    void fireWallMakesAsManyTokensAsBanished() {
        RealDuel d = turn(3);
        CardInstance wall = d.setCard("Searing Fire Wall", 0);
        CardInstance a = d.grave("Laval Miller", 0), b = d.grave("Laval Burner", 0);
        d.activate(0, wall);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, a, b);
        d.settle();
        assertEquals(2, d.where(0, ZoneType.MONSTER_ZONE, c -> c.isToken() && c.position().isDefense()).size());
        assertEquals(ZoneType.BANISHED, zone(d, a));
    }

    @Test
    void fireWallIsLimitedByFreeZonesAndNeedsALaval() {
        RealDuel d = turn(3);
        CardInstance wall = d.setCard("Searing Fire Wall", 0);
        assertFalse(d.canUse(0, wall));
        for (int i = 0; i < 4; i++) d.monster("Gem-Armadillo", 0);
        d.grave("Laval Miller", 0);
        d.grave("Laval Burner", 0);
        d.activate(0, wall);
        var s = (PendingDecision.SelectCards) d.decision();
        assertEquals(1, s.max());
    }

    @Test
    void whirlwindWallBoostsPerLavalInGraveyard() {
        RealDuel d = turn(3);
        CardInstance wall = d.setCard("Molten Whirlwind Wall", 0);
        CardInstance w = d.monster("Laval Warrior", 0);
        CardInstance arm = d.monster("Gem-Armadillo", 0);
        d.grave("Laval Miller", 0);
        d.grave("Laval Burner", 0);
        d.activate(0, wall);
        d.settle();
        assertEquals(2000, d.atk(w));
        assertEquals(1700, d.atk(arm));
    }

    @Test
    void stolenAlexandriteCallsFromTheNewControllersDeck() {
        RealDuel d = turn(3);
        CardInstance alex = d.monster("Gem-Knight Alexandrite", 1);
        CardInstance change = d.hand("Change of Heart", 0);
        CardInstance garnet = d.deck("Gem-Knight Garnet", 0);
        d.activate(0, change, alex);
        d.settle();
        d.activate(0, alex);
        chooseFirst(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, garnet));
        assertEquals(1, now(d, alex).owner);
        assertEquals(ZoneType.GRAVEYARD, zone(d, alex));
    }

    @Test
    void merchantAlsoWorksWhenMyMonsterIsAttackedOnTheOpponentsTurn() {
        RealDuel d = turn(3);
        CardInstance garnet = d.monster("Gem-Knight Garnet", 1);
        CardInstance foe = d.monster("Summoned Skull", 0);
        CardInstance merchant = d.hand("Gem-Merchant", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(foe.uid, garnet.uid));
        d.untilOffered(1, merchant);
        d.activate(1, merchant);
        d.settle();
        assertEquals(2900, d.atk(garnet));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void lavalvalTargetThatLeavesIsNotReturned() {
        RealDuel d = turn(3);
        CardInstance drag = d.monster("Lavalval Dragon", 0);
        CardInstance foe = d.setCard("Jar of Greed", 1);
        d.grave("Laval Miller", 0);
        d.grave("Laval Burner", 0);
        d.activate(0, drag, foe);
        for (int i = 0; i < 4 && d.decision() instanceof PendingDecision.SelectCards s; i++) d.ok(s.player(), new Action.Select(s.candidates().subList(0, s.min())));
        d.activate(1, foe);                                    // la cible part en réponse
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void tokensFromTheFireWallAreNotLavalMonstersInTheGraveyardAndCanBeSwept() {
        RealDuel d = turn(3);
        CardInstance wall = d.setCard("Searing Fire Wall", 0);
        d.grave("Laval Miller", 0);
        d.activate(0, wall);
        chooseFirst(d);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(0, d.where(0, ZoneType.MONSTER_ZONE, c -> true).size());
        assertEquals(0, d.where(0, ZoneType.GRAVEYARD, c -> c.isToken()).size());
    }

    @Test
    void forestSpriteDestroyedByBattleStillBoosts() {
        RealDuel d = turn(3);
        CardInstance sprite = d.monster("Laval Forest Sprite", 0);
        CardInstance w = d.monster("Laval Warrior", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        attack(d, sprite, foe);
        d.settle();
        assertEquals(1800 + 200, d.atk(w));
    }

    // ------------------------------------------------------------ Eternal Drought

    @Test
    void eternalDroughtDestroysFaceUpFishOnBothSides() {
        RealDuel d = turn(3);
        CardInstance card = d.hand("Eternal Drought", 0);
        assertFalse(d.canUse(0, card));
        CardInstance mine = d.monster("Terrorking Salmon", 0), theirs = d.monster("Torpedo Fish", 1);
        CardInstance down = d.monster("Nimble Sunfish", 1, DOWN), other = d.monster("Gem-Armadillo", 1);
        d.activate(0, card);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, down));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
    }
}
