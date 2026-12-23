package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** IOC, 24h-5 — monstres à coût (Sacrifice / bannissement) et effets de Phase. */
class IocBatchD2Test {

    /** Va jusqu'à l'End Phase du tour courant (sans la quitter : un déclencheur peut y être proposé). */
    private static void toEnd(RealDuel d) {
        for (int i = 0; i < 100 && d.e.state().phase() != Phase.END; i++) {
            if (d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            else d.settleOneForTest();
        }
        assertEquals(Phase.END, d.e.state().phase());
    }

    @Test
    void antiAircraftFlowerBurnsByTributingAnInsect() {
        RealDuel d = new RealDuel();
        CardInstance flower = d.monster("Anti-Aircraft Flower", 0);
        CardInstance bug = d.monster("Neo Bug", 0);
        d.monster("Beaver Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, flower, "flower");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, bug.zone());
        assertEquals(ZoneType.MONSTER_ZONE, flower.zone());
        assertEquals(8000 - 800, d.lp(1));
    }

    @Test
    void antiAircraftFlowerNeedsAnInsect() {
        RealDuel d = new RealDuel();
        CardInstance flower = d.monster("Anti-Aircraft Flower", 0);
        d.monster("Beaver Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.offer(0, flower, "flower").isEmpty());
    }

    @Test
    void orcaDestroysAMonsterOrASpellTrapDependingOnTheTribute() {
        RealDuel d = new RealDuel();
        CardInstance orca = d.monster("Orca Mega-Fortress of Darkness", 0);
        CardInstance fish = d.monster("Torpedo Fish", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance trap = d.setCard("Trap Hole", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.offer(0, orca, "orca_spelltrap").isEmpty(), "pas de Cannonball Spear Shellfish à sacrifier");
        d.activate(0, orca, "orca_monster");
        d.ok(0, new Action.Select(java.util.List.of(fish.uid)));   // coût : Sacrifice
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, fish.zone());
        var q = LodBatchBTest.question(d);
        d.ok(q.player(), new Action.Select(java.util.List.of(foe.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
        assertEquals(ZoneType.SPELL_TRAP_ZONE, trap.zone(), "seul le monstre choisi est détruit");
    }

    @Test
    void lekungaSummonsATokenByBanishingTwoWaterMonsters() {
        RealDuel d = new RealDuel();
        CardInstance lekunga = d.monster("Lekunga", 0);
        CardInstance w1 = d.grave("Metal Fish", 0), w2 = d.grave("Giga Gagagigo", 0), dark = d.grave("Mad Dog of Darkness", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, lekunga, "lekunga");
        d.settle();
        assertEquals(ZoneType.BANISHED, w1.zone());
        assertEquals(ZoneType.BANISHED, w2.zone());
        assertEquals(ZoneType.GRAVEYARD, dark.zone());
        assertEquals(1, d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Lekunga Token")).size());
    }

    @Test
    void lekungaNeedsTwoWaterMonsters() {
        RealDuel d = new RealDuel();
        CardInstance lekunga = d.monster("Lekunga", 0);
        d.grave("Metal Fish", 0);
        d.grave("Mad Dog of Darkness", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.offer(0, lekunga, "lekunga").isEmpty());
    }

    @Test
    void freedDestroysAStrongerFaceUpMonster() {
        RealDuel d = new RealDuel();
        CardInstance freed = d.monster("Freed the Brave Wanderer", 0);
        CardInstance weak = d.monster("Beaver Warrior", 1);
        CardInstance strong = d.monster("Summoned Skull", 1);
        d.grave("Guardian of the Throne Room", 0);
        d.grave("Dark Witch", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.offer(0, freed, "freed").orElseThrow().targetCandidates().contains(weak.uid), "ATK plus faible : pas une cible");
        d.activate(0, freed, "freed", strong);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, strong.zone());
        assertEquals(ZoneType.MONSTER_ZONE, weak.zone());
    }

    @Test
    void gustaphGainsAttackForEachSpellBanished() {
        RealDuel d = new RealDuel();
        CardInstance gustaph = d.monster("Chaosrider Gustaph", 0);
        CardInstance s1 = d.grave("Dark Hole", 0), s2 = d.grave("Raigeki", 0);
        d.advanceTo(1, Phase.MAIN1);
        int atk = d.e.effectiveAtk(gustaph);
        d.activate(0, gustaph, "gustaph");
        var q = LodBatchBTest.question(d);
        d.ok(q.player(), new Action.Select(java.util.List.of(s1.uid, s2.uid)));
        d.settle();
        assertEquals(ZoneType.BANISHED, s1.zone());
        assertEquals(ZoneType.BANISHED, s2.zone());
        assertEquals(atk + 600, d.e.effectiveAtk(gustaph));
    }

    @Test
    void strikeNinjaDodgesUntilTheEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance ninja = d.monster("Strike Ninja", 0);
        d.grave("Mad Dog of Darkness", 0);
        d.grave("Mechanical Snail", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, ninja, "ninja");
        d.settle();
        assertEquals(ZoneType.BANISHED, ninja.zone());
        toEnd(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, ninja.zone(), "revient à l'End Phase");
        assertTrue(ninja.isFaceUp());
    }

    @Test
    void moltenZombieDrawsOnlyFromTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance zombie = d.grave("Molten Zombie", 0);
        CardInstance revive = d.hand("Monster Reborn", 0);
        d.advanceTo(1, Phase.MAIN1);
        int hand = d.e.state().player(0).hand().size();
        d.activate(0, revive, zombie);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zombie.zone());
        assertEquals(hand - 1 + 1, d.e.state().player(0).hand().size(), "Monster Reborn jouée, 1 carte piochée");
    }

    @Test
    void stealthBirdHidesThenBurnsWhenFlipSummoned() {
        RealDuel d = new RealDuel();
        CardInstance bird = d.monster("Stealth Bird", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, bird, "hide");
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, bird.position());
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(bird.uid));
        d.settle();
        assertEquals(8000 - 1000, d.lp(1));
    }

    @Test
    void manticoreComesBackAtTheEndPhaseByLosingABeast() {
        RealDuel d = new RealDuel();
        CardInstance manticore = d.monster("Manticore of Darkness", 0);
        CardInstance beast = d.hand("Big Koala", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, manticore.zone());
        toEnd(d);
        PgdBatchDTest.fire(d, manticore, "manticore");
        d.ok(0, new Action.Select(java.util.List.of(beast.uid)));   // coût : payé à l'activation
        assertEquals(ZoneType.GRAVEYARD, beast.zone());
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, manticore.zone());
        assertEquals(ZoneType.GRAVEYARD, beast.zone());
    }

    @Test
    void coachGoblinTradesANormalMonsterForACard() {
        RealDuel d = new RealDuel();
        CardInstance coach = d.monster("Coach Goblin", 0);
        CardInstance normal = d.hand("Beaver Warrior", 0);
        toEnd(d);
        int hand = d.e.state().player(0).hand().size();
        PgdBatchDTest.fire(d, coach, "coach");
        d.passAll();
        d.ok(0, new Action.Select(java.util.List.of(normal.uid)));
        d.settle();
        assertEquals(ZoneType.DECK, normal.zone());
        assertEquals(hand, d.e.state().player(0).hand().size(), "1 renvoyée, 1 piochée");
    }

    @Test
    void chopmanEquipsAnEquipSpellFromTheGraveyardWhenFlipped() {
        RealDuel d = new RealDuel();
        CardInstance chopman = d.monster("Chopman the Desperate Outlaw", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance equip = d.grave("Violet Crystal", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(chopman.uid));
        PgdBatchDTest.fire(d, chopman, "chopman", equip);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, equip.zone());
    }

    @Test
    void scoutPlaneReturnsAtTheEndPhaseOfTheTurnItWasBanished() {
        RealDuel d = new RealDuel();
        CardInstance sorc = d.monster("Chaos Sorcerer", 0);
        CardInstance plane = d.monster("D.D. Scout Plane", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, sorc, "sorcerer", plane);
        d.settle();
        assertEquals(ZoneType.BANISHED, plane.zone());
        toEnd(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, plane.zone());
        assertEquals(BattlePosition.FACE_UP_ATTACK, plane.position());
    }

    @Test
    void goraTurtleIgnoresSpellsThatTargetIt() {
        RealDuel d = new RealDuel();
        CardInstance gora = d.monster("Gora Turtle of Illusion", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Block Attack", 1), gora);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, gora.position(), "l'effet de la Magie est annulé");
    }

    @Test
    void insectPrincessForcesOpposingInsectsToAttackPosition() {
        RealDuel d = new RealDuel();
        d.monster("Insect Princess", 0);
        CardInstance bug = d.monster("Neo Bug", 1, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(1, Phase.MAIN1);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(BattlePosition.FACE_UP_ATTACK, bug.position());
    }

    @Test
    void balloonLizardBurstsOnItsOwnControllerWhenHeDestroysIt() {
        RealDuel d = new RealDuel();
        d.monster("Balloon Lizard", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        int lost = 8000 - d.lp(0);
        assertTrue(lost >= 400 && lost % 400 == 0, "400 par compteur : " + lost);
        assertEquals(8000, d.lp(1));
    }

    @Test
    void spiritOfThePotOfGreedDrawsOneMoreCardForAnyPotOfGreed() {
        RealDuel d = new RealDuel();
        CardInstance spirit = d.monster("Spirit of the Pot of Greed", 0);
        CardInstance pot = d.hand("Pot of Greed", 0);
        d.advanceTo(1, Phase.MAIN1);
        int hand = d.e.state().player(0).hand().size();
        d.activate(0, pot);
        PgdBatchDTest.fire(d, spirit, "spirit");
        d.settle();
        assertEquals(hand - 1 + 3, d.e.state().player(0).hand().size(), "Pot of Greed : 2 + 1");
    }

    @Test
    void darkMagicianOfChaosBanishesWhatItKillsAndItselfWhenDestroyed() {
        RealDuel d = new RealDuel();
        CardInstance dm = d.monster("Dark Magician of Chaos", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(dm.uid, foe.uid));
        d.settle();
        assertEquals(ZoneType.BANISHED, foe.zone());
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.BANISHED, dm.zone());
    }

    @Test
    void darkMagicianOfChaosRecoversASpellAtTheEndPhaseOfItsSummon() {
        RealDuel d = new RealDuel();
        CardInstance dark = d.monster("Dark Magician", 0);
        CardInstance chaos = d.deck("Dark Magician of Chaos", 0);
        CardInstance spell = d.grave("Raigeki", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Dedication through Light and Darkness", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, chaos.zone());
        for (int i = 0; i < 100 && d.e.state().phase() != Phase.END; i++) {
            if (d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.OpenGameState) d.ok(0, new Action.NextPhase());
            else d.settleOneForTest();
        }
        CardInstance now = d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Dark Magician of Chaos")).getFirst();
        PgdBatchDTest.fire(d, now, "recover", d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("Raigeki")).getFirst());
        d.passAll();
        d.settle();
        assertEquals(1, d.where(0, ZoneType.HAND, c -> c.data.name().equals("Raigeki")).size());
    }
}
