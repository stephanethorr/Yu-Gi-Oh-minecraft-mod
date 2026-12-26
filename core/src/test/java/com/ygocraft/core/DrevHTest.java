package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Duelist Revolution, lot H : un test par carte. */
class DrevHTest {
    private static RealDuel main() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static CardInstance banished(RealDuel d, String name, int p) {
        CardInstance c = d.grave(name, p);
        d.e.state().moveCard(c, ZoneType.BANISHED, p, -1);
        c.setFaceUp(true);
        return c;
    }

    private static int level(RealDuel d, CardInstance c) { return d.e.effectiveLevel(now(d, c)); }

    private static void synchro(RealDuel d, CardInstance s, CardInstance... mats) { SynchroTest.synchro(d, s, mats); }

    // ---------------------------------------------------------------- monstres

    @Test
    void effectVeilerNegatesAnEffectMonsterDuringTheOpponentsMainPhaseOnly() {
        RealDuel d = main();
        CardInstance veiler = d.hand("Effect Veiler", 1), eye = d.monster("Monster Eye", 0), vanilla = d.monster("Beaver Warrior", 0);
        d.grave("Polymerization", 0);
        assertFalse(d.canUse(0, d.hand("Effect Veiler", 0)), "pas pendant mon tour");
        d.activate(0, eye);
        assertFalse(d.offer(1, veiler).map(a -> a.targetCandidates().contains(vanilla.uid)).orElse(false), "Monstre Normal");
        d.activate(1, veiler, eye);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, veiler));
        assertEquals(7000, d.lp(0), "coût payé");
        assertEquals(0, d.where(0, ZoneType.HAND, c -> c.data.name().equals("Polymerization")).size(), "annulé");
        d.endTurn();
        d.endTurn();
        d.activate(0, now(d, eye));
        d.settle();
        assertEquals(1, d.where(0, ZoneType.HAND, c -> c.data.name().equals("Polymerization")).size(), "l'annulation finit avec le tour");
    }

    @Test
    void damageEaterTurnsEffectDamageIntoGainFromTheGraveyard() {
        RealDuel d = main();
        CardInstance eater = d.grave("Damage Eater", 1), ookazi = d.hand("Ookazi", 0);
        d.activate(0, ookazi);
        d.activate(1, eater);
        d.settle();
        assertEquals(8800, d.lp(1));
        assertEquals(ZoneType.BANISHED, zone(d, eater));
    }

    @Test
    void damageEaterDoesNothingDuringYourOwnTurn() {
        RealDuel d = main();
        d.grave("Damage Eater", 0);
        CardInstance eater = d.where(0, ZoneType.GRAVEYARD, c -> true).getFirst(), ookazi = d.hand("Ookazi", 0);
        d.activate(0, ookazi);
        assertFalse(d.canUse(0, eater));
    }

    @Test
    void strongholdGuardianBoostsTheAttackedDefenseMonsterInTheDamageStep() {
        RealDuel d = main();
        CardInstance attacker = d.monster("Beaver Warrior", 0), wall = d.monster("Beaver Warrior", 1, DEF);
        CardInstance guard = d.hand("Stronghold Guardian", 1);
        d.toBattle(3);
        attack(d, attacker, wall);
        assertFalse(d.canUse(1, guard), "pas avant la Damage Step");
        d.untilOffered(1, guard);
        d.activate(1, guard);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, guard));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wall));
        assertEquals(3000, d.e.effectiveDef(now(d, wall)));
        assertTrue(d.lp(0) < 8000, "l'attaquant perd des LP");
        d.endTurn();
        assertEquals(1500, d.e.effectiveDef(now(d, wall)));
    }

    @Test
    void egotisticalApeIsSummonedBySendingABeastAndShiftsItsLevel() {
        for (String key : java.util.List.of("level#up", "level#down")) {
            RealDuel d = main();
            CardInstance ape = d.hand("Egotistical Ape", 0), mole = d.hand("Mine Mole", 0), other = d.hand("Beaver Warrior", 0);
            assertFalse(tryNormal(d, 0, ape), "pas d'Invocation Normale");
            procedure(d, 0, ape, mole);
            assertEquals(ZoneType.GRAVEYARD, zone(d, mole));
            assertEquals(ZoneType.HAND, zone(d, other));
            PgdBatchDTest.fire(d, ape, key);
            d.settle();
            assertEquals(key.endsWith("up") ? 8 : 2, level(d, ape));
        }
    }

    @Test
    void egotisticalApeNeedsABeastInTheHand() {
        RealDuel d = main();
        CardInstance ape = d.hand("Egotistical Ape", 0);
        d.monster("Mine Mole", 0);
        d.hand("Beaver Warrior", 0);
        assertFalse(tryProcedure(d, 0, ape));
    }

    @Test
    void monocerosComesByBanishingASpellAndRecallsABeastTunerAfterSynchro() {
        RealDuel d = main();
        CardInstance mono = d.hand("Monoceros", 0), spell = d.hand("Ookazi", 0), trap = d.hand("Battle Instinct", 0);
        assertFalse(tryNormal(d, 0, mono));
        procedure(d, 0, mono, spell);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, spell));
        assertEquals(ZoneType.HAND, zone(d, trap));
        CardInstance tuner = d.monster("Elephun", 0), unicorn = extra(d, "Thunder Unicorn", 0);
        synchro(d, unicorn, mono, tuner);
        fire(d, now(d, mono), now(d, tuner));
        option0(d);
        d.settle();
        assertNotNull(d.onField(0, "Elephun"));
    }

    private static void option0(RealDuel d) {
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(s.candidates().subList(0, s.min())));
    }

    @Test
    void unibirdBanishesItselfAndAMonsterForASynchroWithinTheirLevels() {
        RealDuel d = main();
        CardInstance bird = d.monster("Unibird", 0), mole = d.monster("Mine Mole", 0);
        CardInstance unicorn = d.grave("Thunder Unicorn", 0), big = d.grave("Lightning Tricorn", 0);
        d.e.state().card(unicorn.uid).markProperlySummoned();
        d.e.state().card(big.uid).markProperlySummoned();
        d.activate(0, bird);
        pick(d, mole);
        pick(d, unicorn);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, bird));
        assertEquals(ZoneType.BANISHED, zone(d, mole));
        assertNotNull(d.onField(0, "Thunder Unicorn"));
        assertEquals(ZoneType.GRAVEYARD, zone(d, big), "Niveau 8 > 5");
    }

    @Test
    void unibirdNeedsASynchroSmallEnough() {
        RealDuel d = main();
        CardInstance bird = d.monster("Unibird", 0);
        d.monster("Mine Mole", 0);
        CardInstance big = d.grave("Lightning Tricorn", 0);
        big.markProperlySummoned();
        assertFalse(d.canUse(0, bird));
    }

    @Test
    void mineMoleSurvivesOneBattlePerTurnAndDrawsAsBeastSynchroMaterial() {
        RealDuel d = main();
        CardInstance mole = d.monster("Mine Mole", 0), tuner = d.monster("Elephun", 0), unicorn = extra(d, "Thunder Unicorn", 0);
        synchro(d, unicorn, mole, tuner);
        d.settle();
        assertEquals(1, d.handSize(0));
        d = main();
        CardInstance attacker = d.monster("Blue-Eyes White Dragon", 0), held = d.monster("Mine Mole", 1);
        d.toBattle(3);
        attack(d, attacker, held);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, held));
    }

    @Test
    void mineMoleIsBanishedWhenTheOpponentsEffectRemovesIt() {
        RealDuel d = main();
        CardInstance mole = d.monster("Mine Mole", 1), hole = d.hand("Dark Hole", 0), mine = d.monster("Mine Mole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, mole), "adverse");
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine), "par son propre effet");
    }

    @Test
    void deltaFlyerRaisesAnotherMonstersLevelOncePerTurn() {
        RealDuel d = main();
        CardInstance flyer = d.monster("Delta Flyer", 0), mole = d.monster("Mine Mole", 0);
        assertFalse(d.offer(0, flyer).orElseThrow().targetCandidates().contains(flyer.uid));
        d.activate(0, flyer, mole);
        d.settle();
        assertEquals(4, level(d, mole));
        assertFalse(d.canUse(0, flyer));
        d.endTurn();
        d.endTurn();
        d.activate(0, now(d, flyer), now(d, mole));
        d.settle();
        assertEquals(5, level(d, mole));
    }

    @Test
    void hypnocornDestroysASetCardWhenAloneAgainstMonsters() {
        RealDuel d = main();
        d.monster("Beaver Warrior", 1);
        CardInstance set = d.setCard("Battle Instinct", 1), horn = d.hand("Hypnocorn", 0);
        normal(d, 0, horn);
        fire(d, horn, set);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
    }

    @Test
    void hypnocornNeedsAnOpposingMonsterAndNoOtherMonster() {
        RealDuel d = main();
        d.monster("Beaver Warrior", 1);
        d.monster("Beaver Warrior", 0);
        d.setCard("Battle Instinct", 1);
        CardInstance horn = d.hand("Hypnocorn", 0);
        normal(d, 0, horn);
        d.settle();
        assertTrue(d.where(1, ZoneType.GRAVEYARD, c -> true).isEmpty());
    }

    @Test
    void elephunRecoversASmallBanishedBeastAfterBattle() {
        RealDuel d = main();
        CardInstance elephun = d.monster("Elephun", 1), attacker = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance small = banished(d, "Unibird", 1), bigger = banished(d, "Egotistical Ape", 1);
        d.toBattle(3);
        attack(d, attacker, elephun);
        d.toTrigger(elephun);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(bigger.uid), "Niveau 5");
        fire(d, elephun, small);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, small));
    }

    @Test
    void ambitiousGoferDestroysUnlessAMonsterIsRevealed() {
        for (boolean reveal : new boolean[]{true, false}) {
            RealDuel d = main();
            CardInstance gofer = d.monster("Ambitious Gofer", 0), a = d.monster("Beaver Warrior", 1), b = d.monster("Mine Mole", 1);
            CardInstance held = d.hand("Beaver Warrior", 1);
            d.activate(0, gofer, a, b);
            d.passAll();
            var q = (PendingDecision.SelectCards) d.decision();
            assertEquals(1, q.player());
            d.ok(1, new Action.Select(reveal ? java.util.List.of(held.uid) : java.util.List.of()));
            d.settle();
            assertEquals(reveal ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, zone(d, a));
            assertFalse(d.canUse(0, gofer), "une fois par tour");
        }
    }

    @Test
    void thunderUnicornWeakensAFoeAndKeepsTheOthersFromAttacking() {
        RealDuel d = main();
        CardInstance unicorn = d.monster("Thunder Unicorn", 0), other = d.monster("Beaver Warrior", 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, unicorn, dragon);
        d.settle();
        assertEquals(2000, d.atk(dragon));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(other.uid, dragon.uid)).accepted());
        attack(d, unicorn, dragon);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragon));
        d.endTurn();
        assertEquals(2200, d.atk(unicorn));
    }

    @Test
    void lightningTricornRevivesThunderUnicornWhenTheOpponentDestroysIt() {
        RealDuel d = main();
        CardInstance tricorn = d.monster("Lightning Tricorn", 1), unicorn = d.grave("Thunder Unicorn", 1);
        unicorn.markProperlySummoned();
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, tricorn, unicorn);
        d.passAll();
        option0(d);
        d.settle();
        assertNotNull(d.onField(1, "Thunder Unicorn"));
    }

    @Test
    void lightningTricornNeedsNonTunerBeasts() {
        RealDuel d = main();
        CardInstance tuner = d.monster("Effect Veiler", 0), beast = d.monster("Mine Mole", 0), warrior = d.monster("Beaver Warrior", 0);
        CardInstance tricorn = extra(d, "Lightning Tricorn", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(tricorn, tuner, beast, warrior)).accepted(), "Guerrier");
        CardInstance beast2 = d.monster("Mine Mole", 0), ape = d.monster("Monoceros", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(tricorn, tuner, beast, beast2, ape)).accepted(), "Niveaux 10");
        d.e.state().moveCard(ape, ZoneType.GRAVEYARD, 0, -1);
        synchro(d, tricorn, d.monster("Elephun", 0), beast, beast2);
        d.settle();
        assertNotNull(d.onField(0, "Lightning Tricorn"));
    }

    @Test
    void darkDesertapirRevivesASmallBeastWhenBanished() {
        RealDuel d = main();
        CardInstance tapir = d.monster("Dark Desertapir", 0), bird = d.monster("Unibird", 0), mole = d.grave("Mine Mole", 0);
        CardInstance arm = d.grave("Armory Arm", 0);
        arm.markProperlySummoned();
        d.activate(0, bird);          // Unibird bannit Desertapir
        pick(d, tapir);
        pick(d, arm);
        d.passAll();
        fire(d, now(d, tapir), mole);
        d.passAll();
        option0(d);
        d.settle();
        assertNotNull(d.onField(0, "Mine Mole"));
    }

    @Test
    void rapidWarriorAttacksDirectlyAndAloneInMainPhase1() {
        RealDuel d = main();
        CardInstance rapid = d.monster("Rapid Warrior", 0), other = d.monster("Beaver Warrior", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, rapid);
        d.settle();
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(other.uid, foe.uid)).accepted());
        attack(d, rapid, null);
        d.settle();
        assertEquals(6800, d.lp(1));
        d.advanceTo(3, Phase.MAIN2);
        assertFalse(d.canUse(0, now(d, rapid)), "Main Phase 1 seulement");
    }

    @Test
    void monsterEyePaysLifeForPolymerization() {
        RealDuel d = main();
        CardInstance eye = d.monster("Monster Eye", 0);
        assertFalse(d.canUse(0, eye), "pas de Polymérisation");
        d.grave("Polymerization", 0);
        d.activate(0, eye);
        d.settle();
        assertEquals(7000, d.lp(0));
        assertEquals(1, d.where(0, ZoneType.HAND, c -> c.data.name().equals("Polymerization")).size());
    }

    // ---------------------------------------------------------------- Magies

    @Test
    void doubleCycloneDestroysOneSpellTrapOnEachSide() {
        RealDuel d = main();
        CardInstance mine = d.setCard("Battle Instinct", 0), theirs = d.setCard("Battle Instinct", 1), cyclone = d.hand("Double Cyclone", 0);
        d.activate(0, cyclone, mine, theirs);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        RealDuel e = main();
        e.setCard("Battle Instinct", 1);
        assertFalse(e.canUse(0, e.hand("Double Cyclone", 0)), "rien à moi");
    }

    @Test
    void beastRageBoostsByBanishedBeasts() {
        RealDuel d = main();
        CardInstance beaver = d.monster("Beaver Warrior", 0), rage = d.hand("Beast Rage", 0);
        assertFalse(d.canUse(0, rage));
        banished(d, "Mine Mole", 0);
        banished(d, "Unibird", 0);
        banished(d, "Beaver Warrior", 0);
        d.activate(0, rage);
        d.settle();
        assertEquals(1600, d.atk(beaver));
    }

    @Test
    void pestilenceZeroesAWarriorAndBurnsItsControllerAtYourStandby() {
        RealDuel d = main();
        CardInstance warrior = d.monster("Beaver Warrior", 1), beast = d.monster("Mine Mole", 1);
        CardInstance pest = d.hand("Pestilence", 0);
        assertFalse(d.offer(0, pest).orElseThrow().targetCandidates().contains(beast.uid));
        d.activate(0, pest, warrior);
        d.settle();
        assertEquals(0, d.atk(warrior));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(8000, d.lp(1), "pas à la Standby adverse");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(7500, d.lp(1));
    }

    @Test
    void wisemansChaliceRevivesAFoeThenHandsItBack() {
        RealDuel d = main();
        CardInstance dragon = d.grave("Blue-Eyes White Dragon", 1), chalice = d.hand("Wiseman's Chalice", 0);
        d.activate(0, chalice, dragon);
        d.settle();
        assertEquals(0, now(d, dragon).controller());
        assertFalse(d.e.state().card(dragon.uid) == null);
        CardInstance tributer = d.hand("Summoned Skull", 0);
        assertFalse(tryNormal(d, 0, tributer), "ni Sacrifié");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1, now(d, dragon).controller());
        CardInstance again = d.grave("Blue-Eyes White Dragon", 0);
        CardInstance second = d.hand("Wiseman's Chalice", 1);
        assertFalse(d.canUse(1, second), "monstre contrôlé");
    }

    @Test
    void potOfDualityAddsOneOfThreeAndForbidsSpecialSummons() {
        RealDuel d = main();
        CardInstance a = d.hand("Monoceros", 0), pot = d.hand("Pot of Duality", 0), pot2 = d.hand("Pot of Duality", 0), spell = d.hand("Ookazi", 0);
        int size = d.e.state().player(0).deck().size();
        CardInstance top = d.e.state().player(0).deck().getFirst();
        d.activateAndPick(0, pot, top);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, top));
        assertEquals(size - 1, d.e.state().player(0).deck().size());
        assertFalse(d.canUse(0, pot2), "1 par tour");
        assertFalse(tryProcedure(d, 0, a, spell), "pas d'Invocation Spéciale");
    }

    @Test
    void potOfDualityIsLockedAfterASpecialSummon() {
        RealDuel d = main();
        CardInstance mono = d.hand("Monoceros", 0), spell = d.hand("Ookazi", 0), pot = d.hand("Pot of Duality", 0);
        procedure(d, 0, mono, spell);
        assertFalse(d.canUse(0, pot));
    }

    @Test
    void mooyanCurryHealsTheChosenPlayer() {
        for (int who = 0; who < 2; who++) {
            RealDuel d = main();
            d.activate(0, d.hand("Mooyan Curry", 0));
            option(d, who);
            d.settle();
            assertEquals(8200, d.lp(who));
            assertEquals(8000, d.lp(1 - who));
        }
    }

    // ---------------------------------------------------------------- Pièges

    @Test
    void battleInstinctSummonsABeastAgainstADirectAttack() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance attacker = d.monster("Beaver Warrior", 1), trap = d.setCard("Battle Instinct", 0);
        CardInstance mole = d.hand("Mine Mole", 0), big = d.hand("Egotistical Ape", 0);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT));
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mole));
        assertEquals(ATK, now(d, mole).position());
        assertEquals(ZoneType.HAND, zone(d, big));
    }

    @Test
    void parallelSelectionRecoversABanishedSpellWhenYourSynchroDies() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        CardInstance attacker = d.monster("Blue-Eyes White Dragon", 1), unicorn = d.monster("Thunder Unicorn", 0);
        CardInstance trap = d.setCard("Parallel Selection", 0), spell = banished(d, "Ookazi", 0);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(attacker.uid, unicorn.uid));
        d.untilOffered(0, trap);
        assertEquals(ZoneType.GRAVEYARD, zone(d, unicorn));
        d.activate(0, trap, spell);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, spell));
    }

    @Test
    void barrierWaveTurnsAttackersToDefenseAndDealsTheAttackersDef() {
        RealDuel d = turn(2);
        CardInstance attacker = d.monster("Blue-Eyes White Dragon", 1), other = d.monster("Beaver Warrior", 1);
        CardInstance unicorn = d.monster("Thunder Unicorn", 0), trap = d.setCard("Barrier Wave", 0);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(attacker.uid, unicorn.uid));
        d.untilOffered(0, trap);
        d.activateAndPick(0, trap, unicorn);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, unicorn));
        assertFalse(now(d, attacker).position().isAttack());
        assertFalse(now(d, other).position().isAttack());
        assertEquals(8000 - 2500, d.lp(1));
    }

    @Test
    void beastRisingGivesTheBanishedOriginalAtk() {
        RealDuel d = main();
        CardInstance rising = d.setCard("Beast Rising", 0);
        rising.setFaceUp(true);
        CardInstance fodder = d.monster("Mine Mole", 0), boosted = d.monster("Dark Desertapir", 0);
        d.activateAndPick(0, rising, fodder, boosted);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, fodder));
        assertEquals(2100, d.atk(boosted));
        assertFalse(d.canUse(0, rising), "une fois par tour");
    }

    @Test
    void paradoxFusionNegatesAndReturnsTheFusionAtYourSecondEndPhase() {
        RealDuel d = turn(2);
        CardInstance fusion = d.monster("Flame Swordsman", 0), trap = d.setCard("Paradox Fusion", 0), hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.activate(0, trap);
        option0(d);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, hole));
        assertEquals(ZoneType.BANISHED, zone(d, fusion));
        d.advanceTo(3, Phase.MAIN1);
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, fusion), "une seule End Phase à moi pour l'instant");
        d.advanceTo(6, Phase.MAIN1);
        assertNotNull(d.onField(0, "Flame Swordsman"));
    }

    @Test
    void paradoxFusionNeedsAFusionMonster() {
        RealDuel d = turn(2);
        d.monster("Beaver Warrior", 0);
        CardInstance trap = d.setCard("Paradox Fusion", 0);
        d.activate(1, d.hand("Dark Hole", 1));
        assertFalse(d.canUse(0, trap));
    }

    @Test
    void chivalryNegatesAnEffectMonsterDuringTheBattlePhaseOnly() {
        RealDuel d = turn(2);
        CardInstance attacker = d.monster("Beaver Warrior", 1), trap = d.setCard("Chivalry", 0);
        CardInstance kuriboh = d.hand("Stronghold Guardian", 1), wall = d.monster("Beaver Warrior", 0, DEF);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(attacker.uid, wall.uid));
        assertFalse(d.canUse(0, trap));
        CardInstance mine = d.hand("Stronghold Guardian", 0);
        d.untilOffered(0, mine);
        d.activate(0, mine);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wall));
    }

    @Test
    void chivalryDestroysTheActivatingMonsterInTheBattlePhase() {
        RealDuel d = turn(2);
        CardInstance attacker = d.monster("Beaver Warrior", 1), trap = d.setCard("Chivalry", 1), wall = d.monster("Beaver Warrior", 0, DEF);
        CardInstance guard = d.hand("Stronghold Guardian", 0);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(attacker.uid, wall.uid));
        d.untilOffered(0, guard);
        d.activate(0, guard);
        d.activate(1, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, guard));
        assertEquals(1500, d.e.effectiveDef(now(d, wall)));
    }

    @Test
    void mysticalRefpanelSendsASpellToTheOtherPlayer() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance trap = d.setCard("Mystical Refpanel", 0), ookazi = d.hand("Ookazi", 1);
        d.activate(1, ookazi);
        d.activate(0, trap);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(7200, d.lp(1));
    }

    @Test
    void mysticalRefpanelMovesDrawsAndHeals() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance trap = d.setCard("Mystical Refpanel", 0), pot = d.hand("Pot of Greed", 1);
        d.activate(1, pot);
        d.activate(0, trap);
        d.settle();
        assertEquals(2, d.handSize(0));
        assertEquals(0, d.handSize(1));
        d = turn(2);
        trap = d.setCard("Mystical Refpanel", 0);
        CardInstance curry = d.hand("Mooyan Curry", 1);
        d.activate(1, curry);
        option(d, 0);                                    // « vous » : le joueur 1
        d.activate(0, trap);
        d.settle();
        assertEquals(8200, d.lp(0));
    }

    @Test
    void mysticalRefpanelIgnoresSpellsThatHitNoSinglePlayer() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Mystical Refpanel", 0);
        d.monster("Beaver Warrior", 0);
        d.activate(1, d.hand("Dark Hole", 1));
        assertFalse(d.canUse(0, trap));
    }

    // ---------------------------------------------------------------- cas limites

    @Test
    void unibirdWorksWithAFullMonsterZone() {
        RealDuel d = main();
        CardInstance bird = d.monster("Unibird", 0), mole = d.monster("Mine Mole", 0), unicorn = d.grave("Thunder Unicorn", 0);
        for (int i = 0; i < 3; i++) d.monster("Beaver Warrior", 0);
        unicorn.markProperlySummoned();
        d.activate(0, bird);
        pick(d, mole);
        pick(d, unicorn);
        d.settle();
        assertNotNull(d.onField(0, "Thunder Unicorn"));
    }

    @Test
    void lightningTricornAlsoRevivesAfterBattleButNotAfterYourOwnCard() {
        RealDuel d = main();
        CardInstance tricorn = d.monster("Lightning Tricorn", 1), unicorn = d.grave("Thunder Unicorn", 1);
        CardInstance attacker = d.monster("Blue-Eyes White Dragon", 0);
        unicorn.markProperlySummoned();
        d.toBattle(3);
        attack(d, attacker, tricorn);
        fire(d, tricorn, unicorn);
        d.passAll();
        option0(d);
        d.settle();
        assertNotNull(d.onField(1, "Thunder Unicorn"));
        d = main();
        d.monster("Lightning Tricorn", 0);
        d.grave("Thunder Unicorn", 0).markProperlySummoned();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertTrue(d.where(0, ZoneType.MONSTER_ZONE, c -> true).isEmpty());
    }

    @Test
    void parallelSelectionIgnoresYourOwnDestruction() {
        RealDuel d = main();
        d.monster("Thunder Unicorn", 0);
        CardInstance trap = d.setCard("Parallel Selection", 0);
        banished(d, "Ookazi", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.assertNeverOffered(0, trap);
    }

    @Test
    void battleInstinctNeedsAnEmptyMonsterZone() {
        RealDuel d = turn(2);
        CardInstance attacker = d.monster("Beaver Warrior", 1), trap = d.setCard("Battle Instinct", 0);
        d.monster("Mine Mole", 0);
        d.hand("Mine Mole", 0);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(attacker.uid, d.onField(0, "Mine Mole").uid));
        d.assertNeverOffered(0, trap);
    }

    @Test
    void pestilenceStopsWhenItLeaves() {
        RealDuel d = main();
        CardInstance warrior = d.monster("Beaver Warrior", 1), pest = d.hand("Pestilence", 0);
        d.activate(0, pest, warrior);
        d.settle();
        CardInstance own = d.setCard("Battle Instinct", 0), cyclone = d.hand("Double Cyclone", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, cyclone, d.setCard("Battle Instinct", 1), now(d, pest));
        d.settle();
        assertEquals(1200, d.atk(warrior));
        assertNotNull(own);
    }

    @Test
    void wisemansChaliceMonsterIsNotSynchroMaterial() {
        RealDuel d = main();
        CardInstance veiler = d.grave("Effect Veiler", 1), chalice = d.hand("Wiseman's Chalice", 0);
        d.activate(0, chalice, veiler);
        d.passAll();
        option0(d);
        d.settle();
        CardInstance beast = d.monster("Mine Mole", 0), catastor = extra(d, "Armory Arm", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(catastor, now(d, veiler), beast)).accepted());
    }

    @Test
    void paradoxFusionNegatesASpecialSummonButNotANormalOne() {
        RealDuel d = turn(2);
        emptyHand(d, 1);
        CardInstance fusion = d.monster("Flame Swordsman", 0), trap = d.setCard("Paradox Fusion", 0);
        CardInstance beaver = d.hand("Beaver Warrior", 1), mono = d.hand("Monoceros", 1), spell = d.hand("Ookazi", 1);
        normal(d, 1, beaver);
        assertFalse(d.canUse(0, trap));
        d.settle();
        procedure(d, 1, mono, spell);
        d.activate(0, trap);
        option0(d);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mono));
        assertEquals(ZoneType.BANISHED, zone(d, fusion));
    }
    @Test
    void mineMoleIsBanishedByAnOpposingEffectThatDoesNotStartAChain() {
        RealDuel d = turn(1);
        d.monster("Mine Mole", 0);
        CardInstance second = d.hand("Mine Mole", 0);
        d.monster("Kotodama", 1);
        d.ok(0, new Action.NormalSummon(second.uid, java.util.List.of(), 1));
        d.settle();
        assertEquals(ZoneType.BANISHED, second.zone());
    }

}
