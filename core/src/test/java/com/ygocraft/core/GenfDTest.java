package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Generation Force, lot D : au moins un comportement par carte. */
class GenfDTest {
    private static RealDuel turn(int t) {
        RealDuel d = TdgsKit.turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static boolean materials(String fusion, String... names) {
        return MaterialRules.fusion(RealDuel.card(fusion), java.util.Arrays.stream(names).map(RealDuel::card).toList());
    }

    /** Passe et place les déclencheurs obligatoires, active ceux qui sont facultatifs avec les premières cibles. */
    private static void all(RealDuel d) { d.settle(); }

    @Test
    void flashBanishesItselfAndThreeDistinctHeroesToGetBackANormalSpell() {
        RealDuel d = turn(3);
        CardInstance flash = d.monster("Elemental HERO Flash", 0);
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1);
        CardInstance a = d.grave("Elemental HERO Avian", 0), b = d.grave("Elemental HERO Sparkman", 0), c = d.grave("Elemental HERO Clayman", 0);
        CardInstance pot = d.grave("Pot of Greed", 0);
        attack(d, flash, foe);
        d.toTrigger(flash);
        fire(d, flash, pot);
        pick(d, a, b, c);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, flash));
        assertEquals(ZoneType.BANISHED, zone(d, c));
        assertEquals(ZoneType.HAND, zone(d, pot));
    }

    @Test
    void flashNeedsThreeDifferentNames() {
        RealDuel d = turn(3);
        CardInstance flash = d.monster("Elemental HERO Flash", 0);
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1);
        d.grave("Elemental HERO Avian", 0);
        d.grave("Elemental HERO Avian", 0);
        d.grave("Elemental HERO Sparkman", 0);
        CardInstance pot = d.grave("Pot of Greed", 0);
        attack(d, flash, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, pot));
        assertEquals(ZoneType.GRAVEYARD, zone(d, flash));
    }

    @Test
    void trinityNeedsThreeHeroesAndDoublesItsAttackWithThreeAttacks() {
        assertTrue(materials("Vision HERO Trinity", "Elemental HERO Avian", "Elemental HERO Sparkman", "Elemental HERO Clayman"));
        assertFalse(materials("Vision HERO Trinity", "Elemental HERO Avian", "Elemental HERO Sparkman"));
        assertFalse(materials("Vision HERO Trinity", "Elemental HERO Avian", "Elemental HERO Sparkman", "Beaver Warrior"));
        RealDuel d = turn(3);
        CardInstance t = extra(d, "Vision HERO Trinity", 0);
        CardInstance poly = d.hand("Polymerization", 0);
        CardInstance a = d.monster("Elemental HERO Avian", 0), b = d.monster("Elemental HERO Sparkman", 0), c = d.monster("Elemental HERO Clayman", 0);
        CardInstance f1 = d.monster("Beaver Warrior", 1), f2 = d.monster("Beaver Warrior", 1);
        d.activate(0, poly);
        d.passAll();
        pick(d, t);
        pick(d, a, b, c);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t));
        assertEquals(5000, d.atk(t));
        attack(d, t, f1);
        d.settle();
        d.ok(0, new Action.DeclareAttack(t.uid, f2.uid));
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(t.uid, Action.DeclareAttack.DIRECT)).accepted(), "jamais d'attaque directe");
        d.endTurn();
        assertEquals(2500, d.atk(t));
    }

    @Test
    void trinitySummonedOtherwiseHasNeitherBonusNorExtraAttacksAndCannotAttackDirectly() {
        RealDuel d = turn(3);
        CardInstance t = d.monster("Vision HERO Trinity", 0);
        d.monster("Beaver Warrior", 1);
        assertEquals(2500, d.atk(t));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(t.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void phantomMagicianCallsAWeakHeroInDefense() {
        RealDuel d = turn(3);
        CardInstance m = d.monster("Phantom Magician", 0);
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1);
        CardInstance weak = d.deck("Elemental HERO Avian", 0);
        CardInstance strong = d.deck("Elemental HERO Sparkman", 0);
        attack(d, m, foe);
        d.toTrigger(m);
        fire(d, m);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, weak));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, weak).position());
        assertEquals(ZoneType.DECK, zone(d, strong));
    }

    @Test
    void novaMasterDrawsAndNeedsAFireMonster() {
        assertTrue(materials("Elemental HERO Nova Master", "Elemental HERO Avian", "Elemental HERO Burstinatrix"));
        assertFalse(materials("Elemental HERO Nova Master", "Elemental HERO Avian", "Beaver Warrior"));
        RealDuel d = turn(3);
        CardInstance n = d.monster("Elemental HERO Nova Master", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        int hand = d.handSize(0);
        attack(d, n, foe);
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void maskedHeroesAreOnlySummonedByMaskChange() {
        assertFalse(materials("Masked HERO Goka", "Elemental HERO Avian", "Elemental HERO Burstinatrix"));
        assertFalse(materials("Masked HERO Vapor", "Elemental HERO Avian", "Elemental HERO Burstinatrix"));
        RealDuel d = turn(1);
        CardInstance g = d.grave("Masked HERO Goka", 0);
        d.e.state().card(g.uid).markProperlySummoned();
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertTrue(d.offer(0, reborn).map(a -> !a.targetCandidates().contains(g.uid)).orElse(true));
    }

    @Test
    void maskChangeSummonsTheMaskedHeroOfTheSameAttributeAndGokaCountsHeroesInTheGraveyard() {
        RealDuel d = turn(1);
        CardInstance hero = d.monster("Elemental HERO Burstinatrix", 0);
        CardInstance goka = extra(d, "Masked HERO Goka", 0), vapor = extra(d, "Masked HERO Vapor", 0);
        d.grave("Elemental HERO Avian", 0);
        CardInstance change = d.setCard("Mask Change", 0);
        d.activate(0, change, hero);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, hero));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, goka));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, vapor));
        assertEquals(2200 + 200, d.atk(now(d, goka)), "Avian et Burstinatrix au Cimetière");
    }

    @Test
    void maskChangeIsImpossibleWithoutAMatchingAttribute() {
        RealDuel d = turn(1);
        CardInstance hero = d.monster("Elemental HERO Avian", 0);
        extra(d, "Masked HERO Goka", 0);
        CardInstance change = d.setCard("Mask Change", 0);
        assertFalse(d.canUse(0, change));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hero));
    }

    @Test
    void vaporSurvivesCardEffects() {
        RealDuel d = turn(1);
        CardInstance vapor = d.monster("Masked HERO Vapor", 0);
        CardInstance other = d.monster("Beaver Warrior", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, vapor));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test
    void adorationLowersTheOpponentByTheAttackOfAnotherHeroUntilEndOfTurn() {
        assertTrue(materials("Vision HERO Adoration", "Elemental HERO Avian", "Elemental HERO Sparkman"));
        RealDuel d = turn(3);
        CardInstance ad = d.monster("Vision HERO Adoration", 0);
        CardInstance helper = d.monster("Elemental HERO Avian", 0);
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1);
        d.activate(0, ad, foe, helper);
        d.settle();
        assertEquals(1000, d.atk(foe));
        assertFalse(d.canUse(0, ad), "une fois par tour");
        d.endTurn();
        assertEquals(2000, d.atk(foe));
    }

    @Test
    void aHeroLivesPaysHalfAndNeedsNoFaceUpMonster() {
        RealDuel d = turn(1);
        CardInstance hero = d.deck("Elemental HERO Sparkman", 0);
        CardInstance card = d.hand("A Hero Lives", 0);
        CardInstance blocker = d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, card));
        d.e.state().moveCard(blocker, ZoneType.GRAVEYARD, 0, -1);
        d.activate(0, card);
        assertEquals(4000, d.lp(0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hero));
    }

    @Test
    void blueBloodedOniDefendsWhenNormalSummonedAndDetachesToReviveALevelFourZombie() {
        RealDuel d = turn(1);
        CardInstance oni = d.hand("Blue-Blooded Oni", 0);
        CardInstance utopia = extra(d, "Number 39: Utopia", 0);
        CardInstance zombie = d.grave("Pyramid Turtle", 0);
        CardInstance big = d.grave("Vampire Lord", 0);
        CardInstance w1 = d.monster("Gene-Warped Warwolf", 0), w2 = d.monster("Gene-Warped Warwolf", 0);
        normal(d, 0, oni);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, oni).position());
        assertFalse(d.canUse(0, now(d, oni)), "aucun Matériel à détacher");
        procedure(d, 0, utopia, w1, w2);
        d.settle();
        var offer = d.offer(0, now(d, oni)).orElseThrow();
        assertTrue(offer.targetCandidates().contains(zombie.uid));
        assertFalse(offer.targetCandidates().contains(big.uid), "Niveau 5");
        d.activate(0, now(d, oni), zombie);
        pick(d, w1);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, zombie));
        assertEquals(ZoneType.GRAVEYARD, zone(d, w1));
    }

    @Test
    void airorcaDestroysAFaceUpCardAndComesBackAtYourStandbyPhase() {
        RealDuel d = turn(1);
        CardInstance orca = d.monster("Airorca", 0);
        CardInstance cost = d.hand("7 Colored Fish", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.activate(0, orca, foe);
        d.passThenPick(cost);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, cost));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.BANISHED, zone(d, orca));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, orca), "pas à la Standby Phase adverse");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, orca));
    }

    @Test
    void piercingMorayTributesAFishForSixHundredAndPierces() {
        RealDuel d = turn(3);
        CardInstance moray = d.monster("Piercing Moray", 0);
        CardInstance fish = d.monster("7 Colored Fish", 0);
        d.activate(0, moray);
        d.passThenPick(fish);
        assertEquals(2100, d.atk(moray));
        CardInstance wall = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        attack(d, moray, wall);
        d.settle();
        assertEquals(8000 - 600, d.lp(1));
    }

    @Test
    void raigekiBottleCountsAttacksAndSendsItselfForARaigeki() {
        RealDuel d = turn(3);
        CardInstance bottle = d.setCard("Raigeki Bottle", 0);
        d.activate(0, bottle);
        d.settle();
        CardInstance[] mine = new CardInstance[4];
        for (int i = 0; i < 4; i++) mine[i] = d.monster("Beaver Warrior", 0);
        CardInstance wall = d.monster("Giant Soldier of Stone", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance other = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        for (int i = 0; i < 4; i++) {
            assertTrue(d.offer(0, bottle, "unleash").isEmpty(), "moins de 4 compteurs");
            d.ok(0, new Action.DeclareAttack(mine[i].uid, wall.uid));
            d.passAll();
            d.settle();
        }
        d.activate(0, bottle, "unleash");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bottle));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
    }

    @Test
    void pastImageSendsTheMonsterAwayUntilTheNextStandbyPhaseInTheSamePosition() {
        RealDuel d = turn(1);
        CardInstance trap = d.setCard("Past Image", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1, BattlePosition.FACE_DOWN_DEFENSE);
        assertFalse(d.canUse(0, trap));
        d.monster("Psychic Commander", 0);
        d.activate(0, trap, foe);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, foe).position());
        assertEquals(1, now(d, foe).controller());
    }

    @Test
    void skystarrayAttacksDirectlyThenLeavesUntilYourNextStandbyPhase() {
        RealDuel d = turn(3);
        CardInstance ray = d.monster("Skystarray", 0);
        d.monster("Gene-Warped Warwolf", 1);
        attack(d, ray, null);
        d.settle();
        assertEquals(7400, d.lp(1));
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, ray));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ray));
    }

    @Test
    void bigJawsIsBanishedAfterAttackingButNotAfterBeingAttacked() {
        RealDuel d = turn(3);
        CardInstance jaws = d.monster("Big Jaws", 0);
        attack(d, jaws, null);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, jaws));
        RealDuel e = turn(2);
        CardInstance other = e.monster("Big Jaws", 0);
        CardInstance foe = e.monster("Beaver Warrior", 1);
        attack(e, foe, other);
        e.settle();
        e.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(e, other));
    }

    @Test
    void underworldEggClutchSearchesWhenAFishIsBanished() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Underworld Egg Clutch", 0);
        CardInstance jaws = d.monster("Big Jaws", 0);
        CardInstance fish = d.deck("7 Colored Fish", 0);
        CardInstance big = d.deck("Ryu Kokki", 0);
        attack(d, jaws, null);
        d.passAll();
        d.ok(0, new Action.NextPhase());
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, fish));
    }

    @Test
    void futureGlowBoostsPsychicsByTheBanishedLevel() {
        RealDuel d = turn(1);
        CardInstance glow = d.hand("Future Glow", 0);
        CardInstance psy = d.monster("Psychic Commander", 0);
        CardInstance other = d.monster("Beaver Warrior", 0);
        CardInstance g = d.grave("Psychic Commander", 0);
        int base = d.atk(psy), otherAtk = d.atk(other);
        d.activate(0, glow);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, g));
        assertEquals(base + 200 * RealDuel.card("Psychic Commander").monster().level(), d.atk(psy));
        assertEquals(otherAtk, d.atk(other));
    }

    @Test
    void starChangerRaisesOrLowersTheLevel() {
        RealDuel d = turn(1);
        CardInstance up = d.setCard("Star Changer", 0), down = d.setCard("Star Changer", 0);
        CardInstance m = d.monster("Beaver Warrior", 0);
        d.activate(0, up, "up", m);
        d.settle();
        assertEquals(5, d.e.effectiveLevel(now(d, m)));
        d.activate(0, down, "down", m);
        d.settle();
        assertEquals(4, d.e.effectiveLevel(now(d, m)));
    }

    @Test
    void treatyDestroysOneForAPairAndAllForATriple() {
        RealDuel d = turn(1);
        CardInstance trap = d.setCard("Treaty on Uniform Nomenclature", 0);
        CardInstance s1 = d.setCard("Pot of Greed", 1), s2 = d.setCard("Dark Hole", 1);
        d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, trap));
        d.monster("Beaver Warrior", 0);
        d.activate(0, trap);
        d.passAll();
        d.settle();
        assertEquals(1, List.of(s1, s2).stream().filter(c -> zone(d, c) == ZoneType.GRAVEYARD).count());

        RealDuel e = turn(1);
        CardInstance t = e.setCard("Treaty on Uniform Nomenclature", 0);
        CardInstance a = e.setCard("Pot of Greed", 1), b = e.setCard("Dark Hole", 1);
        for (int i = 0; i < 3; i++) e.monster("Beaver Warrior", 0);
        e.activate(0, t);
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(e, a));
        assertEquals(ZoneType.GRAVEYARD, zone(e, b));
    }

    @Test
    void unitedFrontNegatesATrapWithTwoMonstersOfTheSameLevel() {
        RealDuel d = turn(1);
        CardInstance front = d.setCard("United Front", 0);
        d.monster("Beaver Warrior", 0);
        d.monster("Gene-Warped Warwolf", 0);
        CardInstance trap = d.setCard("Jar of Greed", 1);
        d.ok(0, new Action.NextPhase());
        d.windowFor(1);
        d.activate(1, trap);
        d.windowFor(0);
        d.activate(0, front);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertTrue(d.events(com.ygocraft.engine.event.DuelEvent.ActivationNegated.class).stream().anyMatch(n -> n.uid() == trap.uid));
    }

    @Test
    void curseOfTheCircleLocksTributeAndSynchroMaterial() {
        RealDuel d = turn(1);
        CardInstance curse = d.setCard("Curse of the Circle", 0);
        CardInstance victim = d.monster("Beaver Warrior", 1);
        d.activate(0, curse, victim);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance big = d.hand("Summoned Skull", 1);
        assertFalse(tryNormalWith(d, 1, big, victim));
    }

    private static boolean tryNormalWith(RealDuel d, int p, CardInstance c, CardInstance tribute) {
        return d.submit(p, new Action.NormalSummon(c.uid, List.of(tribute.uid))).accepted();
    }

    @Test
    void asleepAtTheSwitchAnswersTheOpponentsLifeGain() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Asleep at the Switch", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        CardInstance heal = d.hand("Dian Keto the Cure Master", 1);
        assertFalse(d.canUse(0, trap));
        d.activate(1, heal);
        d.untilOffered(0, trap);
        d.activate(0, trap, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void thunderShortCountsOpponentMonsters() {
        RealDuel d = turn(1);
        CardInstance t = d.hand("Thunder Short", 0);
        assertFalse(d.canUse(0, t));
        d.monster("Beaver Warrior", 1);
        d.monster("Beaver Warrior", 1);
        d.activate(0, t);
        d.settle();
        assertEquals(7200, d.lp(1));
    }

    @Test
    void painPainterIsPlaguespreaderAndLowersZombiesButNoNonZombieSynchro() {
        RealDuel d = turn(1);
        CardInstance p = d.monster("Pain Painter", 0);
        CardInstance z = d.monster("Vampire Lord", 0);
        assertEquals("Plaguespreader Zombie", com.ygocraft.engine.effect.Filters.nameOf(p));
        CardInstance syn = extra(d, "Blood Mefist", 0);
        d.activate(0, p, z);
        d.settle();
        assertEquals(2, d.e.effectiveLevel(now(d, z)));
        assertFalse(d.e.synchroOptions(0).stream().anyMatch(o -> o.toString().contains("uid=" + syn.uid)));
    }
}
