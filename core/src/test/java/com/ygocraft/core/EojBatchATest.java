package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.SoiBatchATest.attack;
import static com.ygocraft.core.SoiBatchATest.zone;
import static org.junit.jupiter.api.Assertions.*;

/** EOJ, lot A : Magies et Pièges sur des primitives existantes. */
class EojBatchATest {

    /** Règle le duel en choisissant ces cartes quand elles sont proposées. */
    static void settleChoosing(RealDuel d, CardInstance... wanted) {
        List<Integer> w = java.util.Arrays.stream(wanted).map(c -> c.uid).toList();
        for (int i = 0; i < 60; i++) {
            if (d.decision() instanceof PendingDecision.OpenGameState) return;
            if (d.decision() instanceof PendingDecision.SelectCards s) {
                List<Integer> pick = s.candidates().stream().filter(w::contains).limit(s.max()).toList();
                if (!pick.isEmpty()) { d.ok(s.player(), new Action.Select(pick)); continue; }
            }
            int before = d.log.size();
            var was = d.decision();
            d.settleOneForTest();
            if (d.decision() == was && d.log.size() == before) return;
        }
    }

    @Test
    void dimensionalFissureBanishesOnlyMonsters() {
        RealDuel d = new RealDuel();
        d.setCard("Dimensional Fissure", 0).setFaceUp(true);
        CardInstance call = d.hand("E - Emergency Call", 0), m = d.monster("Royal Knight", 1), hole = d.hand("Dark Hole", 0);
        d.deck("Elemental HERO Avian", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, call);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, call));
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, m));
    }

    @Test
    void banisherOfTheRadianceAndMacroCosmosBanishEverything() {
        RealDuel d = new RealDuel();
        d.monster("Banisher of the Radiance", 0);
        CardInstance call = d.hand("E - Emergency Call", 0);
        d.deck("Elemental HERO Avian", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, call);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, call));

        RealDuel d2 = new RealDuel();
        CardInstance cosmos = d2.setCard("Macro Cosmos", 0), hole = d2.hand("Dark Hole", 0), m = d2.monster("Royal Knight", 1);
        d2.advanceTo(1, Phase.MAIN1);
        d2.activate(0, cosmos);
        d2.settle();
        assertTrue(cosmos.isFaceUp());
        d2.activate(0, hole);
        d2.settle();
        assertEquals(ZoneType.BANISHED, zone(d2, hole));
        assertEquals(ZoneType.BANISHED, zone(d2, m));
    }

    @Test
    void misfortuneInflictsHalfTheOriginalAtkButStopsAttacks() {
        RealDuel d = new RealDuel();
        CardInstance mis = d.hand("Misfortune", 1), mine = d.monster("Royal Knight", 1), foe = d.monster("Cyber Prima", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, mis, foe);
        d.settle();
        assertEquals(8000 - 1150, d.lp(0));
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(mine.uid, foe.uid)).accepted());
    }

    @Test
    void heatedHeartGivesAtkAndPiercing() {
        RealDuel d = new RealDuel();
        CardInstance heart = d.hand("H - Heated Heart", 1), hero = d.monster("Elemental HERO Avian", 1);
        CardInstance wall = d.monster("Cyber Tutu", 0, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, heart, hero);
        d.settle();
        assertEquals(1500, d.atk(hero));
        d.toBattle(2);
        attack(d, 1, hero, wall);
        d.settle();
        assertEquals(8000 - 700, d.lp(0));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(1000, d.atk(hero));
    }

    @Test
    void emergencyCallSearchesAHero() {
        RealDuel d = new RealDuel();
        CardInstance call = d.hand("E - Emergency Call", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, call));
        CardInstance avian = d.deck("Elemental HERO Avian", 0);
        d.activate(0, call);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, avian));
    }

    @Test
    void righteousJusticeDestroysOneCardPerHero() {
        RealDuel d = new RealDuel();
        CardInstance rj = d.hand("R - Righteous Justice", 0), a = d.setCard("Icarus Attack", 1);
        d.monster("Elemental HERO Avian", 0);
        d.monster("Elemental HERO Sparkman", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, rj), "1 seule carte pour 2 héros");
        CardInstance b = d.setCard("Forced Back", 1);
        d.activate(0, rj);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void oversoulRevivesANormalHero() {
        RealDuel d = new RealDuel();
        CardInstance soul = d.hand("O - Oversoul", 0), avian = d.grave("Elemental HERO Avian", 0), bubble = d.grave("Elemental HERO Bubbleman", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.offer(0, soul).orElseThrow().targetCandidates().contains(bubble.uid), "monstre à effet");
        d.activate(0, soul, avian);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, avian));
    }

    @Test
    void heroFlashBanishesTheFourSpellsAndLetsNormalHeroesAttackDirectly() {
        RealDuel d = new RealDuel();
        CardInstance flash = d.hand("Hero Flash!!", 1), h = d.grave("H - Heated Heart", 1);
        d.grave("E - Emergency Call", 1);
        d.grave("R - Righteous Justice", 1);
        CardInstance avian = d.deck("Elemental HERO Avian", 1), spark = d.monster("Elemental HERO Sparkman", 1);
        d.monster("Cyber Prima", 0);
        d.advanceTo(2, Phase.MAIN1);
        assertFalse(d.canUse(1, flash));
        d.grave("O - Oversoul", 1);
        d.activate(1, flash);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, h));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, avian));
        d.toBattle(2);
        attack(d, 1, avian, null);
        d.settle();
        attack(d, 1, spark, null);
        d.settle();
        assertEquals(8000 - 1000 - 1600, d.lp(0));
    }

    @Test
    void celestialTransformationSummonsAHalvedFairy() {
        RealDuel d = new RealDuel();
        CardInstance ct = d.hand("Celestial Transformation", 0), goryu = d.hand("Majestic Mech - Goryu", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, ct);
        d.settle();
        assertEquals(1450, d.atk(goryu));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, goryu));
    }

    @Test
    void guardPenaltyDrawsWhenTheMonsterTurnsToDefense() {
        RealDuel d = new RealDuel();
        CardInstance gp = d.hand("Guard Penalty", 0), m = d.monster("Royal Knight", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, gp, m);
        d.settle();
        int hand = d.handSize(0);
        d.ok(0, new Action.ChangePosition(m.uid));
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void grandConvergenceNeedsMacroCosmos() {
        RealDuel d = new RealDuel();
        CardInstance gc = d.hand("Grand Convergence", 0), m = d.monster("Royal Knight", 1), cosmos = d.setCard("Macro Cosmos", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, gc));
        cosmos.setFaceUp(true);
        d.activate(0, gc);
        d.settle();
        assertEquals(7700, d.lp(1));
        assertEquals(ZoneType.BANISHED, zone(d, m));
    }

    @Test
    void lifeEqualizerSetsBothLifePoints() {
        RealDuel d = new RealDuel();
        CardInstance eq = d.setCard("Life Equalizer", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.e.state().setLifePoints(1, 15900);
        assertFalse(d.canUse(0, eq));
        d.e.state().setLifePoints(1, 16000);
        d.activate(0, eq);
        d.settle();
        assertEquals(3000, d.lp(0));
        assertEquals(3000, d.lp(1));
    }

    @Test
    void elementalRechargeCountsHeroes() {
        RealDuel d = new RealDuel();
        CardInstance rec = d.setCard("Elemental Recharge", 0);
        d.monster("Elemental HERO Avian", 0);
        d.monster("Elemental HERO Sparkman", 0);
        d.monster("Elemental HERO Clayman", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, rec);
        d.settle();
        assertEquals(10000, d.lp(0));
    }

    @Test
    void destructionOfDestinyHurtsForSpellsAndTraps() {
        RealDuel d = new RealDuel();
        CardInstance dod = d.setCard("Destruction of Destiny", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance s = d.deck("Dark Hole", 0), t = d.deck("Icarus Attack", 0);
        d.e.state().player(0).deck();                                     // Deck : la première carte est le dessus
        while (d.e.state().player(0).deck().size() > 3) d.e.state().moveCard(d.e.state().player(0).deck().getFirst(), ZoneType.BANISHED, 0, -1);
        d.activate(0, dod);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, s));
        assertEquals(ZoneType.GRAVEYARD, zone(d, t));
        assertEquals(6000, d.lp(0));
    }

    @Test
    void destinySignalAnswersABattleDestruction() {
        RealDuel d = new RealDuel();
        CardInstance sig = d.setCard("Destiny Signal", 0), victim = d.monster("Cyber Tutu", 0), foe = d.monster("Cyber Prima", 1);
        CardInstance dude = d.deck("Destiny HERO - Diamond Dude", 0);
        d.deck("Destiny HERO - Dreadmaster", 0);
        d.toBattle(2);
        attack(d, 1, foe, victim);
        d.untilOffered(0, sig);
        d.activate(0, sig);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dude));
    }

    @Test
    void dTimeSearchesADestinyHeroOfTheSameLevelOrLower() {
        RealDuel d = new RealDuel();
        CardInstance time = d.setCard("D - Time", 0), avian = d.monster("Elemental HERO Avian", 0), foe = d.monster("Cyber Prima", 1);
        CardInstance dude = d.deck("Destiny HERO - Diamond Dude", 0), cap = d.deck("Destiny HERO - Captain Tenacious", 0);
        d.toBattle(2);
        attack(d, 1, foe, avian);
        d.untilOffered(0, time);
        d.activate(0, time);
        settleChoosing(d, dude, cap);
        assertEquals(ZoneType.HAND, zone(d, cap));
        assertEquals(ZoneType.DECK, zone(d, dude), "Niveau 4 > 3");
    }

    @Test
    void dShieldTurnsTheAttackedDestinyHeroToDefenseAndProtectsIt() {
        RealDuel d = new RealDuel();
        CardInstance shield = d.setCard("D - Shield", 0), dude = d.monster("Destiny HERO - Diamond Dude", 0), foe = d.monster("Cyber Prima", 1);
        d.toBattle(2);
        attack(d, 1, foe, dude);
        d.untilOffered(0, shield);
        d.activate(0, shield, dude);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, dude.position());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dude));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, shield));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void icarusAttackDestroysTwoCards() {
        RealDuel d = new RealDuel();
        CardInstance ic = d.setCard("Icarus Attack", 0), joe = d.monster("Swift Birdman Joe", 0);
        CardInstance a = d.monster("Royal Knight", 1), b = d.setCard("Forced Back", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, ic);
        settleChoosing(d, joe, a, b);
        assertEquals(ZoneType.GRAVEYARD, zone(d, joe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void forcedBackReturnsTheSummonedMonster() {
        RealDuel d = new RealDuel();
        CardInstance fb = d.setCard("Forced Back", 0), knight = d.hand("Royal Knight", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.NormalSummon(knight.uid, List.of()));
        d.untilOffered(0, fb);
        d.activate(0, fb);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, knight));
        assertTrue(d.events(DuelEvent.CardDestroyed.class).stream().noneMatch(e -> e.uid() == knight.uid));
        assertFalse(d.submit(1, new Action.NormalSummon(knight.uid, List.of())).accepted(), "l'Invocation Normale est dépensée");
    }

    @Test
    void miraculousDescentIsLinkedToItsFairy() {
        RealDuel d = new RealDuel();
        CardInstance md = d.setCard("Miraculous Descent", 0), knight = d.hand("Royal Knight", 0), mst = d.hand("Mystical Space Typhoon", 0);
        d.e.state().moveCard(knight, ZoneType.BANISHED, 0, -1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, md, knight);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, knight));
        d.activate(0, mst, md);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, knight));
    }

    @Test
    void shatteredAxeDullsItsTargetEachStandbyPhase() {
        RealDuel d = new RealDuel();
        CardInstance axe = d.setCard("Shattered Axe", 0), prima = d.monster("Cyber Prima", 1), hole = d.hand("Dark Hole", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, axe, prima);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(2300, d.atk(prima));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(1800, d.atk(prima));
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, axe));
    }

    @Test
    void elementalAbsorberStopsOneAttribute() {
        RealDuel d = new RealDuel();
        CardInstance abs = d.setCard("Elemental Absorber", 0), light = d.hand("Royal Knight", 0);
        CardInstance prima = d.monster("Cyber Prima", 1), tutu = d.monster("Cyber Tutu", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, abs);
        settleChoosing(d, light);
        assertEquals(ZoneType.BANISHED, zone(d, light));
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(prima.uid, Action.DeclareAttack.DIRECT)).accepted());
        attack(d, 1, tutu, null);
    }
}
