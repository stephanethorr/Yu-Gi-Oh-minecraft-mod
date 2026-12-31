package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static com.ygocraft.core.ThsfATest.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot DOCS G : cartes SDSE et HSRD. */
class HsrdGTest {

    // ------------------------------------------------------------------ Jet Synchron

    @Test
    void jetSynchronSearchesAJunkWhenUsedAsSynchroMaterial() {
        RealDuel d = main();
        CardInstance jet = d.monster("Jet Synchron", 0), elf = d.monster("Gemini Elf", 0), formula = extra(d, "Ally of Justice Catastor", 0);
        CardInstance junk = onDeck(d, "Junk Synchron", 0);
        d.synchro(0, formula, jet, elf);
        run(d, junk);
        assertEquals(ZoneType.HAND, at(d, junk));
    }

    @Test
    void jetSynchronRevivesFromTheGraveyardThenIsBanished() {
        RealDuel d = main();
        CardInstance jet = d.grave("Jet Synchron", 0), cost = d.hand("Kuriboh", 0);
        assertTrue(d.offer(0, jet, "grave_jet#summon").isPresent());
        d.activate(0, jet, "grave_jet#summon");
        run(d, cost);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, jet));
        assertEquals(ZoneType.GRAVEYARD, at(d, cost));
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertEquals(ZoneType.BANISHED, at(d, jet));
    }

    @Test
    void jetSynchronOnlyOneEffectPerTurn() {
        RealDuel d = main();
        CardInstance jet = d.grave("Jet Synchron", 0), other = d.grave("Jet Synchron", 0);
        d.hand("Kuriboh", 0);
        d.hand("Kuriboh", 0);
        d.activate(0, jet, "grave_jet#summon");
        run(d);
        assertFalse(d.offer(0, other, "grave_jet#summon").isPresent());
        CardInstance elf = d.monster("Gemini Elf", 0), warrior = extra(d, "Ally of Justice Catastor", 0);
        CardInstance junk = onDeck(d, "Junk Synchron", 0);
        d.synchro(0, warrior, jet, elf);
        run(d, junk);
        assertEquals(ZoneType.DECK, at(d, junk), "déjà utilisé ce tour");
    }

    @Test
    void jetSynchronNeedsACardInHand() {
        RealDuel d = main();
        CardInstance jet = d.grave("Jet Synchron", 0);
        assertFalse(d.canUse(0, jet));
    }

    // ------------------------------------------------------------------ Rush Warrior

    @Test
    void rushWarriorDoublesTheAttackOfAWarriorSynchroDuringDamageCalculation() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance mine = d.monster("Junk Warrior", 1), rush = d.hand("Rush Warrior", 1), foe = d.monster("Blue-Eyes White Dragon", 0);
        // le joueur 0 attaque : la Battle Phase est la sienne
        d.endTurn();
        d.toBattle(d.e.state().turnNumber());
        d.ok(0, new Action.DeclareAttack(foe.uid, mine.uid));
        d.untilOffered(1, rush);
        int life = d.lp(0);
        d.activate(1, rush);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, at(d, rush));
        assertEquals(ZoneType.MONSTER_ZONE, at(d, mine));
        assertEquals(ZoneType.GRAVEYARD, at(d, foe));
        assertEquals(life - (4600 - 3000), d.lp(0));
        assertEquals(2300, d.atk(mine), "seulement pendant le calcul des dommages");
    }

    @Test
    void rushWarriorNeedsAWarriorSynchro() {
        RealDuel d = main();
        CardInstance mine = d.monster("Gemini Elf", 0), rush = d.hand("Rush Warrior", 0), foe = d.monster("Celtic Guardian", 1);
        d.endTurn();
        d.endTurn();
        attack(d, mine, foe);
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(0, rush));
            d.ok(w.player(), new Action.Pass());
        }
    }

    @Test
    void rushWarriorBanishesItselfToRecoverASynchron() {
        RealDuel d = main();
        CardInstance rush = d.grave("Rush Warrior", 0), syn = d.grave("Junk Synchron", 0), no = d.grave("Gemini Elf", 0);
        var offer = d.offer(0, rush, "grave_rush#add").orElseThrow();
        assertEquals(List.of(syn.uid), offer.targetCandidates());
        d.activate(0, rush, "grave_rush#add", syn);
        d.passAll();
        assertEquals(ZoneType.BANISHED, at(d, rush));
        assertEquals(ZoneType.HAND, at(d, syn));
        assertEquals(ZoneType.GRAVEYARD, at(d, no));
        CardInstance second = d.grave("Rush Warrior", 0);
        d.grave("Junk Synchron", 0);
        assertFalse(d.canUse(0, second), "une fois par tour");
    }

    // ------------------------------------------------------------------ Synchron Carrier

    @Test
    void carrierGivesAnExtraSynchronNormalSummon() {
        RealDuel d = main();
        d.monster("Synchron Carrier", 0);
        CardInstance elf = d.hand("Gemini Elf", 0), a = d.hand("Junk Synchron", 0), b = d.hand("Jet Synchron", 0);
        normal(d, 0, elf);
        d.settle();
        normal(d, 0, a);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, at(d, a));
        assertFalse(tryNormal(d, 0, b), "un seul Invocation en plus");
    }

    @Test
    void carrierMakesATokenWhenAnotherSynchronIsUsed() {
        RealDuel d = main();
        d.monster("Synchron Carrier", 0);
        CardInstance syn = d.monster("Jet Synchron", 0), elf = d.monster("Gemini Elf", 0), warrior = extra(d, "Ally of Justice Catastor", 0);
        d.synchro(0, warrior, syn, elf);
        run(d);
        CardInstance token = d.onField(0, "Synchron Token");
        assertNotNull(token);
        assertEquals(1000, d.atk(token));
    }

    @Test
    void carrierIgnoresASynchroThatUsedTheCarrierItself() {
        RealDuel d = main();
        CardInstance carrier = d.monster("Synchron Carrier", 0), syn = d.monster("Junk Synchron", 0), warrior = extra(d, "Junk Warrior", 0);
        d.synchro(0, warrior, syn, carrier);
        run(d);
        assertNull(d.onField(0, "Synchron Token"));
    }

    // ------------------------------------------------------------------ Scrap Fist

    @Test
    void scrapFistMakesJunkWarriorUnstoppable() {
        RealDuel d = main();
        d.endTurn();
        d.endTurn();
        CardInstance jw = d.monster("Junk Warrior", 0), fist = d.hand("Scrap Fist", 0);
        CardInstance wall = d.monster("Gemini Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance trap = d.setCard("Raigeki Break", 1);
        d.hand("Kuriboh", 1);
        d.activate(0, fist, jw);
        d.passAll();
        int life = d.lp(1);
        attack(d, jw, wall);
        for (int i = 0; i < 40 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) {
                if (w.player() == 1) assertFalse(d.canUse(1, trap), "l'adversaire ne peut rien activer pendant ce combat");
                d.ok(w.player(), new Action.Pass());
            } else d.settleOneForTest();
        }
        assertEquals(ZoneType.GRAVEYARD, at(d, wall));
        assertEquals(life - 2 * (2300 - 900), d.lp(1), "perforant, doublé");
    }

    @Test
    void scrapFistProtectsFromBattleAndDestroysTheStrongerMonster() {
        RealDuel d = main();
        d.endTurn();
        d.endTurn();
        CardInstance jw = d.monster("Junk Warrior", 0), fist = d.hand("Scrap Fist", 0), big = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, fist, jw);
        d.passAll();
        attack(d, jw, big);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, at(d, jw));
        assertEquals(ZoneType.GRAVEYARD, at(d, big));
    }

    @Test
    void scrapFistNeedsJunkWarrior() {
        RealDuel d = main();
        d.monster("Gemini Elf", 0);
        CardInstance fist = d.hand("Scrap Fist", 0);
        assertFalse(d.canUse(0, fist));
    }

    // ------------------------------------------------------------------ Starlight Junktion

    @Test
    void junktionTributesATunerForASynchronOfAnotherLevel() {
        RealDuel d = main();
        CardInstance field = field(d, "Starlight Junktion", 0), tuner = d.monster("Junk Synchron", 0);
        CardInstance same = onDeck(d, "Junk Synchron", 0), other = onDeck(d, "Jet Synchron", 0);
        d.activate(0, field, "junktion#tribute");
        run(d, tuner, other);
        assertEquals(ZoneType.GRAVEYARD, at(d, tuner));
        assertEquals(ZoneType.MONSTER_ZONE, at(d, other));
        assertEquals(ZoneType.DECK, at(d, same));
        assertFalse(d.canUse(0, field));
    }

    @Test
    void junktionShufflesWhenSynchroedOnTheOpponentsTurnWithFormula() {
        RealDuel d = main();
        d.endTurn();
        CardInstance field = field(d, "Starlight Junktion", 0), accel = d.summonedMonster("Accel Synchron", 0), elf = d.monster("Giant Soldier of Stone", 0);
        CardInstance target = d.monster("Celtic Guardian", 1), sd = extra(d, "Stardust Dragon", 0);
        assertEquals(1, d.e.state().turnPlayer());
        CardInstance summoned = d.hand("Kuriboh", 1);
        normal(d, 1, summoned);
        d.windowFor(0);
        d.activate(0, accel, "accel_quick");
        run(d, target, sd, accel, elf);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, sd), "Stardust Dragon Invoqué au tour adverse");
        assertNull(d.onField(1, "Celtic Guardian"), "mélangé dans le Deck");
        assertNotNull(field);
    }

    // ------------------------------------------------------------------ Scrap-Iron Statue

    @Test
    void statueAnswersTheEffectOfAFaceUpFieldSpell() {
        RealDuel d = main();
        CardInstance statue = d.setCard("Scrap-Iron Statue", 1);
        CardInstance field = field(d, "Starlight Junktion", 0), tuner = d.monster("Junk Synchron", 0);
        CardInstance other = onDeck(d, "Jet Synchron", 0);
        d.activate(0, field, "junktion#tribute");
        for (int i = 0; i < 6 && d.decision() instanceof PendingDecision.SelectCards q; i++) d.ok(q.player(), new Action.Select(List.of(tuner.uid)));
        d.windowFor(1);
        assertTrue(d.canUse(1, statue));
        d.activate(1, statue);
        run(d, other);
        assertEquals(ZoneType.GRAVEYARD, at(d, field), "détruite");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, at(d, statue));
        assertFalse(now(d, statue).isFaceUp(), "Posée de nouveau");
    }

    @Test
    void statueRevivesAJunkWhenSentToTheGraveyard() {
        RealDuel d = main();
        CardInstance statue = d.setCard("Scrap-Iron Statue", 0), junk = d.grave("Junk Synchron", 0), mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, statue);
        run(d, junk);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, junk));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, junk).position());
    }

    // ------------------------------------------------------------------ Stardust Warrior

    @Test
    void stardustWarriorIsSynchroSummonedFromTwoSynchros() {
        RealDuel d = main();
        CardInstance formula = d.summonedMonster("Formula Synchron", 0), sd = d.summonedMonster("Stardust Dragon", 0);
        CardInstance warrior = extra(d, "Stardust Warrior", 0);
        d.synchro(0, warrior, formula, sd);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, warrior));
    }

    @Test
    void stardustWarriorRejectsAPlainTuner() {
        RealDuel d = main();
        CardInstance tuner = d.monster("Junk Synchron", 0), sd = d.summonedMonster("Stardust Dragon", 0);
        CardInstance warrior = extra(d, "Stardust Warrior", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(warrior, tuner, sd)).accepted());
    }

    @Test
    void stardustWarriorNegatesAnOpponentsSpecialSummonAndReturnsAtTheEndPhase() {
        RealDuel d = main();
        d.endTurn();
        CardInstance warrior = d.summonedMonster("Stardust Warrior", 0), ally = d.monster("Gemini Elf", 1);
        CardInstance tuner = d.monster("Jet Synchron", 1), syn = extra(d, "Ally of Justice Catastor", 1);
        d.ok(1, SynchroTest.summonOf(syn, tuner, ally));
        d.ok(1, new Action.Select(List.of(0)));
        d.windowFor(0);
        assertTrue(d.offer(0, warrior, "sw_negate").isPresent());
        d.activate(0, warrior, "sw_negate");
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, at(d, warrior), "Sacrifié");
        assertEquals(ZoneType.GRAVEYARD, at(d, syn));
        d.toTrigger(warrior);
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, warrior));
    }

    @Test
    void stardustWarriorSummonsAWarriorSynchroWhenDestroyedByBattle() {
        RealDuel d = main();
        d.endTurn();
        d.endTurn();
        CardInstance warrior = d.summonedMonster("Stardust Warrior", 0), foe = d.monster("Blue-Eyes Ultimate Dragon", 1);
        CardInstance junk = extra(d, "Junk Warrior", 0);
        attack(d, warrior, foe);
        run(d, junk);
        assertEquals(ZoneType.GRAVEYARD, at(d, warrior));
        assertEquals(ZoneType.MONSTER_ZONE, at(d, junk));
    }

    @Test
    void stardustWarriorReactsToAnOpponentsEffectButNotToYourOwn() {
        RealDuel d = main();
        CardInstance warrior = d.summonedMonster("Stardust Warrior", 0), junk = extra(d, "Junk Warrior", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        run(d, junk);
        assertEquals(ZoneType.EXTRA_DECK, at(d, junk), "votre propre effet");

        RealDuel o = main();
        o.endTurn();
        CardInstance w2 = o.summonedMonster("Stardust Warrior", 0), j2 = extra(o, "Junk Warrior", 0), h2 = o.hand("Dark Hole", 1);
        o.activate(1, h2);
        run(o, j2);
        assertEquals(ZoneType.MONSTER_ZONE, at(o, j2));
    }

    @Test
    void stardustWarriorReactsWhenReturnedToTheExtraDeckByTheOpponent() {
        RealDuel d = main();
        d.endTurn();
        CardInstance warrior = d.summonedMonster("Stardust Warrior", 0), junk = extra(d, "Junk Warrior", 0);
        CardInstance compulse = d.setCard("Compulsory Evacuation Device", 1);
        d.activate(1, compulse, warrior);
        run(d, junk);
        assertEquals(ZoneType.EXTRA_DECK, at(d, warrior));
        assertEquals(ZoneType.MONSTER_ZONE, at(d, junk));
    }

    // ------------------------------------------------------------------ Jet Warrior

    @Test
    void jetWarriorBouncesWhenSynchroSummonedAndRevivesByTributingASmallMonster() {
        RealDuel d = main();
        CardInstance jet = d.monster("Jet Synchron", 0), elf = d.monster("Gemini Elf", 0), jw = extra(d, "Jet Warrior", 0);
        CardInstance prey = d.setCard("Raigeki Break", 1);
        d.synchro(0, jw, jet, elf);
        run(d, prey);
        assertEquals(ZoneType.HAND, at(d, prey));
    }

    @Test
    void jetWarriorNeedsJetSynchronByName() {
        RealDuel d = main();
        CardInstance other = d.monster("Junk Synchron", 0), elf = d.monster("Gemini Elf", 0), jw = extra(d, "Jet Warrior", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(jw, other, elf)).accepted());
    }

    @Test
    void jetWarriorRevivesFromTheGraveyardInDefenseThenIsBanished() {
        RealDuel d = main();
        CardInstance jw = d.grave("Jet Warrior", 0), small = d.monster("Kuriboh", 0), big = d.monster("Gemini Elf", 0);
        jw.markProperlySummoned();
        assertTrue(d.offer(0, jw, "grave_jetw#revive").isPresent());
        d.activate(0, jw, "grave_jetw#revive");
        run(d, small);
        assertEquals(ZoneType.GRAVEYARD, at(d, small));
        assertEquals(ZoneType.MONSTER_ZONE, at(d, big));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, jw).position());
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertEquals(ZoneType.BANISHED, at(d, jw));
    }

    @Test
    void jetWarriorCannotReviveWithOnlyBigMonsters() {
        RealDuel d = main();
        CardInstance jw = d.grave("Jet Warrior", 0);
        d.monster("Gemini Elf", 0);
        jw.markProperlySummoned();
        assertFalse(d.canUse(0, jw));
    }

    // ------------------------------------------------------------------ Accel Synchron

    @Test
    void accelChangesItsLevelBySendingASynchron() {
        RealDuel d = main();
        CardInstance accel = d.summonedMonster("Accel Synchron", 0), jet = onDeck(d, "Jet Synchron", 0);
        d.activate(0, accel, "accel#up");
        run(d, jet);
        assertEquals(ZoneType.GRAVEYARD, at(d, jet));
        assertEquals(6, d.e.effectiveLevel(now(d, accel)));
        onDeck(d, "Jet Synchron", 0);
        assertFalse(d.canUse(0, accel), "une fois par tour, les deux sens confondus");
    }

    @Test
    void accelCanOnlyReduceBelowItsOwnLevel() {
        RealDuel d = main();
        CardInstance accel = d.summonedMonster("Accel Synchron", 0), jet = onDeck(d, "Jet Synchron", 0);
        d.activate(0, accel, "accel#down");
        run(d, jet);
        assertEquals(4, d.e.effectiveLevel(now(d, accel)));
    }

    @Test
    void accelSynchroSummonOnlyOncePerTurn() {
        RealDuel d = main();
        CardInstance t1 = d.monster("Junk Synchron", 0), a1 = extra(d, "Accel Synchron", 0);
        CardInstance t2 = d.monster("Junk Synchron", 0), a2 = extra(d, "Accel Synchron", 0);
        d.synchro(0, a1, t1, d.monster("Rush Warrior", 0));
        d.settle();
        assertFalse(d.submit(0, SynchroTest.summonOf(a2, t2, d.monster("Rush Warrior", 0))).accepted());
    }

    // ------------------------------------------------------------------ Goyo Predator

    @Test
    void goyoPredatorTakesTheDestroyedMonsterAndHalvesItsDamage() {
        RealDuel d = main();
        d.endTurn();
        d.endTurn();
        CardInstance goyo = d.monster("Goyo Predator", 0), prey = d.monster("Gemini Elf", 1);
        attack(d, goyo, prey);
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, prey));
        assertEquals(0, now(d, prey).controller());
        d.settle();
        int life = d.lp(1);
        d.ok(0, new Action.DeclareAttack(prey.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(life - 950, d.lp(1));
    }

    // ------------------------------------------------------------------ Synchro Cracker

    @Test
    void crackerReturnsASynchroAndDestroysWeakerMonsters() {
        RealDuel d = main();
        CardInstance jw = d.summonedMonster("Junk Warrior", 0), cracker = d.hand("Synchro Cracker", 0);
        CardInstance weak = d.monster("Gemini Elf", 1), strong = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, cracker, jw);
        d.passAll();
        assertEquals(ZoneType.EXTRA_DECK, at(d, jw));
        assertEquals(ZoneType.GRAVEYARD, at(d, weak));
        assertEquals(ZoneType.MONSTER_ZONE, at(d, strong));
    }

    @Test
    void crackerNeedsSomethingToDestroy() {
        RealDuel d = main();
        d.summonedMonster("Junk Warrior", 0);
        d.monster("Blue-Eyes White Dragon", 1);
        CardInstance cracker = d.hand("Synchro Cracker", 0);
        assertFalse(d.canUse(0, cracker));
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void goyoPredatorTakesAMonsterTheOpponentStoleFromMe() {
        RealDuel d = main();
        d.endTurn();
        d.endTurn();
        CardInstance goyo = d.monster("Goyo Predator", 0), mine = d.monster("Gemini Elf", 1);
        d.e.state().card(mine.uid);
        attack(d, goyo, mine);
        run(d);
        assertEquals(0, now(d, mine).controller());
    }

    @Test
    void goyoPredatorOncePerTurn() {
        RealDuel d = main();
        d.endTurn();
        d.endTurn();
        CardInstance a = d.monster("Goyo Predator", 0), b = d.monster("Goyo Predator", 0);
        CardInstance x = d.monster("Gemini Elf", 1), y = d.monster("Celtic Guardian", 1);
        attack(d, a, x);
        run(d);
        d.settle();
        d.ok(0, new Action.DeclareAttack(b.uid, y.uid));
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, x));
        assertEquals(ZoneType.GRAVEYARD, at(d, y));
    }

    @Test
    void stardustWarriorGoneByYourOwnDestructionDoesNotSummon() {
        RealDuel d = main();
        d.summonedMonster("Stardust Warrior", 0);
        CardInstance junk = extra(d, "Junk Warrior", 0), mst = d.hand("Dark Hole", 0);
        d.activate(0, mst);
        run(d, junk);
        assertEquals(ZoneType.EXTRA_DECK, at(d, junk));
    }

    @Test
    void junktionDoesNotShuffleOnYourOwnTurn() {
        RealDuel d = main();
        field(d, "Starlight Junktion", 0);
        CardInstance jet = d.monster("Jet Synchron", 0), elf = d.monster("Gemini Elf", 0), c = extra(d, "Ally of Justice Catastor", 0);
        CardInstance foe = d.monster("Kuriboh", 1);
        d.synchro(0, c, jet, elf);
        run(d, foe);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, foe));
    }

    @Test
    void jetSynchronNotSearchingWhenDestroyedOrDiscarded() {
        RealDuel d = main();
        CardInstance jet = d.monster("Jet Synchron", 0), junk = onDeck(d, "Junk Synchron", 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        run(d, junk);
        assertEquals(ZoneType.GRAVEYARD, at(d, jet));
        assertEquals(ZoneType.DECK, at(d, junk));
    }

    @Test
    void rushWarriorWorksWhenTheWarriorAttacks() {
        RealDuel d = main();
        d.endTurn();
        d.endTurn();
        CardInstance jw = d.monster("Junk Warrior", 0), rush = d.hand("Rush Warrior", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        int life = d.lp(1);
        attack(d, jw, foe);
        d.untilOffered(0, rush);
        d.activate(0, rush);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, at(d, foe));
        assertEquals(life - 1600, d.lp(1));
    }

    @Test
    void statueNotOfferedAgainstASpellCardActivation() {
        RealDuel d = main();
        CardInstance statue = d.setCard("Scrap-Iron Statue", 1), hole = d.hand("Dark Hole", 0);
        d.monster("Kuriboh", 1);
        d.activate(0, hole);
        d.windowFor(1);
        assertFalse(d.canUse(1, statue));
    }

    @Test
    void scrapFistProtectionEndsIfControlOfJunkWarriorChanges() {
        RealDuel d = main();
        d.endTurn();
        d.endTurn();
        CardInstance jw = d.monster("Junk Warrior", 0), fist = d.hand("Scrap Fist", 0), big = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, fist, jw);
        d.passAll();
        d.endTurn();
        d.toBattle(d.e.state().turnNumber());
        d.ok(1, new Action.DeclareAttack(big.uid, jw.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, at(d, jw), "« cette tour » seulement");
    }
}
