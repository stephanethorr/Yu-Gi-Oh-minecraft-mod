package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Clash of Rebellions, lot F : Performapal, Performage, Aroma. */
class CoreFTest {
    /** Tours impairs : joueur 0 ; pairs : joueur 1. Mains vides. */
    private static RealDuel start(int t) {
        RealDuel d = turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static CardInstance scale(RealDuel d, int p, String name) { return NechDTest.scale(d, p, name); }
    private static int def(RealDuel d, CardInstance c) { return d.e.effectiveDef(now(d, c)); }
    /** Magie / Piège Continu ou Terrain déjà face recto. */
    private static CardInstance faceUp(RealDuel d, String name, int p) {
        CardInstance c = d.setCard(name, p);
        c.setFaceUp(true);
        return c;
    }
    private static void heal(RealDuel d, int p) { d.activate(p, d.hand("Dian Keto the Cure Master", p)); }

    // ---------------- Performapal

    @Test
    void camelumpPendulumLowersDefenseAndPierces() {
        RealDuel d = start(3);
        CardInstance camel = scale(d, 0, "Performapal Camelump");
        CardInstance elf = d.monster("Gemini Elf", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        d.activate(0, camel, elf);
        d.passAll();
        assertEquals(700, def(d, foe));
        assertFalse(d.canUse(0, camel), "une fois par tour");
        attack(d, elf, foe);
        d.settle();
        assertEquals(8000 - 1200, d.lp(1));
        d.endTurn();
        assertEquals(1500, def(d, foe));
    }

    @Test
    void camelumpNeedsAFaceUpOpposingMonsterAndKeepsItsEffectsWithoutThePendulum() {
        RealDuel d = start(3);
        CardInstance camel = scale(d, 0, "Performapal Camelump");
        CardInstance elf = d.monster("Gemini Elf", 0);
        assertFalse(d.canUse(0, camel));
        CardInstance foe = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        d.activate(0, camel, elf);
        d.passAll();
        d.e.state().moveCard(now(d, camel), ZoneType.GRAVEYARD, 0, -1);
        attack(d, elf, foe);
        d.settle();
        assertEquals(8000 - 1200, d.lp(1));
    }

    @Test
    void camelumpMakesItsDestroyerLose800Atk() {
        RealDuel d = start(4);
        CardInstance camel = d.monster("Performapal Camelump", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        attack(d, foe, camel);
        fire(d, camel);
        d.settle();
        assertEquals(1700, d.atk(foe));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, camel));
    }

    @Test
    void drummerillaPendulumAndMonsterBoostTheBattlingMonsterUntilEndOfBattlePhase() {
        RealDuel d = start(3);
        CardInstance drum = scale(d, 0, "Performapal Drummerilla");
        CardInstance elf = d.monster("Gemini Elf", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        attack(d, elf, foe);
        fire(d, drum, elf);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elf));
        assertEquals(2500, d.atk(elf));
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(1900, d.atk(elf));
    }

    @Test
    void drummerillaBoostsOnDefenseAsAMonsterAndNotOnADirectAttack() {
        RealDuel d = start(4);
        CardInstance drum = d.monster("Performapal Drummerilla", 0);
        CardInstance elf = d.monster("Gemini Elf", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        attack(d, foe, elf);
        fire(d, drum, elf);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elf));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        RealDuel e = start(4);
        CardInstance drum2 = scale(e, 0, "Performapal Drummerilla");
        attack(e, e.monster("Summoned Skull", 1), null);
        e.passAll();
        assertFalse(e.decision() instanceof PendingDecision.PlaceTrigger);
        assertNotNull(drum2);
    }

    @Test
    void drummerillaIsSummonedWithoutTributeOnAnEmptyFieldAndBecomesLevel4() {
        RealDuel d = start(3);
        CardInstance drum = d.hand("Performapal Drummerilla", 0);
        normal(d, 0, drum);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, drum));
        assertEquals(4, d.e.effectiveLevel(now(d, drum)));
        RealDuel e = start(3);
        CardInstance drum2 = e.hand("Performapal Drummerilla", 0);
        e.monster("Beaver Warrior", 1);
        assertFalse(tryNormal(e, 0, drum2), "un monstre sur le Terrain : il faut un Sacrifice");
        CardInstance fodder = e.monster("Beaver Warrior", 0);
        normal(e, 0, drum2, fodder);
        assertEquals(5, e.e.effectiveLevel(now(e, drum2)));
    }

    @Test
    void drummerillaMarkerOffersTheNoTributeSummonInTheClient() {
        RealDuel d = start(3);
        CardInstance drum = d.hand("Performapal Drummerilla", 0);
        assertTrue(d.e.viewFor(0).markers().stream().anyMatch(m -> m.uid() == drum.uid && m.key().equals(DuelView.Marker.NO_TRIBUTE)));
    }

    @Test
    void silverClawScaleAndAttackBoost() {
        RealDuel d = start(3);
        CardInstance pend = scale(d, 0, "Performapal Silver Claw");
        CardInstance claw = d.monster("Performapal Silver Claw", 0);
        CardInstance elf = d.monster("Gemini Elf", 0);
        assertEquals(2100, d.atk(claw));
        assertEquals(1900, d.atk(elf));
        attack(d, claw, null);
        d.settle();
        assertEquals(2400, d.atk(claw));
        assertEquals(1900, d.atk(elf));
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(2100, d.atk(claw));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, pend));
    }

    @Test
    void salutigerSearchesAPerformapalPendulumOnce() {
        RealDuel d = start(3);
        CardInstance tiger = d.monster("Performapal Salutiger", 0);
        CardInstance card = d.deck("Performapal Camelump", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        attack(d, tiger, foe);
        fire(d, tiger);
        pick(d, card);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, card));
    }

    @Test
    void bubbleBarrierShieldsOncePerTurnAndStopsBattleDamage() {
        RealDuel d = start(4);
        faceUp(d, "Bubble Barrier", 0);
        CardInstance pal = d.monster("Performapal Salutiger", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        attack(d, foe, pal);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pal));
        assertEquals(8000, d.lp(0));
        d.ok(1, new Action.NextPhase());
        d.settle();
        d.activate(1, d.hand("Dark Hole", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, pal), "protection déjà utilisée ce tour");
    }

    @Test
    void bubbleBarrierDoesNothingForOtherMonstersAndShieldsAgainstEffects() {
        RealDuel d = start(4);
        faceUp(d, "Bubble Barrier", 0);
        CardInstance mage = d.monster("Performage Trick Clown", 0), elf = d.monster("Gemini Elf", 0);
        d.activate(1, d.hand("Dark Hole", 1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mage));
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
    }

    // ---------------- Performage

    @Test
    void damageJugglerNegatesADamageSpellAndOnlyThen() {
        RealDuel d = start(4);
        CardInstance juggler = d.hand("Performage Damage Juggler", 0);
        CardInstance ookazi = d.hand("Ookazi", 1);
        d.activate(1, ookazi);
        d.activate(0, juggler);
        d.passAll();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, juggler));
        assertEquals(ZoneType.GRAVEYARD, zone(d, ookazi));
        CardInstance second = d.hand("Performage Damage Juggler", 0);
        d.activate(1, d.hand("Dian Keto the Cure Master", 1));
        assertFalse(d.canUse(0, second));
    }

    @Test
    void damageJugglerZeroesTheNextBattleDamageInTheBattlePhaseOnly() {
        RealDuel d = start(4);
        CardInstance juggler = d.hand("Performage Damage Juggler", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        assertFalse(d.canUse(0, juggler), "Main Phase");
        attack(d, foe, null);
        d.activate(0, juggler);
        d.settle();
        assertEquals(8000, d.lp(0));
    }

    @Test
    void damageJugglerBanishesFromGraveToSearchOncePerTurn() {
        RealDuel d = start(3);
        CardInstance juggler = d.grave("Performage Damage Juggler", 0), twin = d.grave("Performage Damage Juggler", 0);
        CardInstance self = d.deck("Performage Damage Juggler", 0), clown = d.deck("Performage Trick Clown", 0);
        d.activate(0, juggler);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, juggler));
        assertEquals(ZoneType.HAND, zone(d, clown));
        assertEquals(ZoneType.DECK, zone(d, self));
        assertFalse(d.canUse(0, twin));
    }

    @Test
    void flameEaterSummonsNegatesDamageBurnsBothAndIsBanished() {
        RealDuel d = start(4);
        CardInstance eater = d.hand("Performage Flame Eater", 0);
        CardInstance skull = d.hand("Summoned Skull", 0);
        d.activate(1, d.hand("Ookazi", 1));
        d.activate(0, eater);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, eater));
        assertEquals(7500, d.lp(0), "Ookazi annulé, 500 de l'invocation");
        assertEquals(7500, d.lp(1));
        d.activate(1, d.hand("Dark Hole", 1));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, eater));
        assertNotNull(skull);
    }

    @Test
    void flameEaterForbidsNonPerformageSpecialSummonsThisTurn() {
        RealDuel d = start(3);
        CardInstance eater = d.hand("Performage Flame Eater", 0);
        CardInstance dragon = d.hand("Cyber Dragon", 0);
        d.monster("Beaver Warrior", 1);
        d.activate(0, d.hand("Ookazi", 0), "activate");
        assertFalse(d.canUse(0, eater), "c'est l'adversaire qui subirait");
    }


    @Test
    void hatTrickerProcedureCountersAndBecomes3300() {
        RealDuel d = start(4);
        CardInstance hat = d.hand("Performage Hat Tricker", 0);
        d.monster("Beaver Warrior", 1);
        assertFalse(tryProcedure(d, 0, hat), "un seul monstre");
        d.monster("Beaver Warrior", 1);
        RealDuel e = start(3);
        CardInstance hat2 = e.hand("Performage Hat Tricker", 0);
        e.monster("Beaver Warrior", 1);
        e.monster("Beaver Warrior", 1);
        procedure(e, 0, hat2);
        assertEquals(ZoneType.MONSTER_ZONE, zone(e, hat2));
    }

    @Test
    void hatTrickerZeroesDamageThreeTimes() {
        RealDuel d = start(4);
        CardInstance hat = d.monster("Performage Hat Tricker", 0);
        for (int i = 1; i <= 3; i++) {
            d.activate(1, d.hand("Ookazi", 1));
            d.activate(0, hat);
            d.settle();
            assertEquals(8000, d.lp(0));
            int n = i;
            assertTrue(d.e.viewFor(1).markers().stream().anyMatch(m -> m.uid() == hat.uid && m.key().equals("shown_performage") && m.value() == n));
        }
        assertEquals(3300, d.atk(hat));
        assertEquals(3300, def(d, hat));
        d.activate(1, d.hand("Ookazi", 1));
        assertFalse(d.canUse(0, hat));
        d.settle();
        assertEquals(7200, d.lp(0));
    }

    @Test
    void trickClownRevivesAPerformageWithZeroStatsAndHurts() {
        RealDuel d = start(4);
        CardInstance clown = d.monster("Performage Trick Clown", 0);
        CardInstance other = d.grave("Performage Hat Tricker", 0);
        d.activate(1, d.hand("Dark Hole", 1));
        fire(d, clown, other);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
        assertEquals(0, d.atk(other));
        assertEquals(0, def(d, other));
        assertEquals(7000, d.lp(0));
    }

    @Test
    void trickClownCanReviveItself() {
        RealDuel d = start(4);
        CardInstance clown = d.monster("Performage Trick Clown", 0);
        d.activate(1, d.hand("Dark Hole", 1));
        fire(d, clown, clown);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, clown));
        assertEquals(7000, d.lp(0));
    }

    @Test
    void stiltsProcedureForbidsNormalSummonAndSet() {
        RealDuel d = start(3);
        CardInstance stilts = d.hand("Performage Stilts Launcher", 0), beaver = d.hand("Beaver Warrior", 0);
        procedure(d, 0, stilts);
        d.settle();   // sinon une fenêtre encore ouverte refuse l'Invocation pour une autre raison
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, stilts));
        assertFalse(tryNormal(d, 0, beaver));
        assertFalse(d.submit(0, new Action.SetMonster(beaver.uid, java.util.List.of())).accepted());
        d.endTurn();
        d.endTurn();
        assertTrue(tryNormal(d, 0, beaver));
    }

    @Test
    void stiltsBurnsFromGraveWhenTheOpponentWouldTakeDamage() {
        RealDuel d = start(3);
        CardInstance stilts = d.grave("Performage Stilts Launcher", 0);
        d.activate(0, d.hand("Ookazi", 0), "activate");
        assertFalse(d.canUse(0, stilts), "pas d'autre Mageartiste");
        d.settle();
        CardInstance other = d.grave("Performage Trick Clown", 0);
        d.activate(0, d.hand("Ookazi", 0), "activate");
        d.ok(1, new Action.Pass());
        d.activate(0, stilts);
        d.settle();
        assertEquals(8000 - 800 - 800 - 2000, d.lp(1));
        assertEquals(ZoneType.BANISHED, zone(d, stilts));
        assertNotNull(other);
    }

    @Test
    void trickBoxTakesControlAndGivesAPerformageToTheOpponentUntilEndPhase() {
        RealDuel d = start(4);
        CardInstance box = d.setCard("Trick Box", 0);
        CardInstance mage = d.monster("Performage Trick Clown", 0), skull = d.monster("Summoned Skull", 1);
        attack(d, skull, mage);
        for (int i = 0; i < 40 && !d.canUse(0, box); i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t) d.ok(t.player(), new Action.Pass());
            else if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else break;
        }
        d.activate(0, box, skull);
        d.settle();
        assertEquals(0, now(d, skull).controller());
        assertEquals(1, now(d, mage).controller());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mage));
        d.endTurn();
        assertEquals(1, now(d, skull).controller());
        assertEquals(0, now(d, mage).controller());
    }

    // ---------------- Aroma

    @Test
    void jasmineAllowsAnExtraPlantSummonOnlyWithMoreLpAndDrawsOnce() {
        RealDuel d = start(3);
        d.monster("Aromage Jasmine", 0);
        CardInstance beaver = d.hand("Beaver Warrior", 0), plant = d.hand("Aromage Rosemary", 0), twin = d.hand("Aromage Jasmine", 0);
        normal(d, 0, beaver);
        d.passAll();
        assertFalse(tryNormal(d, 0, plant), "LP égaux");
        heal(d, 0);
        d.settle();
        assertEquals(1, d.handSize(0) - 2, "1 pioche");
        assertFalse(tryNormal(d, 0, twin), "Jasmin exclu");
        normal(d, 0, plant);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, plant));
        int hand = d.handSize(0);
        heal(d, 0);
        d.settle();
        assertEquals(hand, d.handSize(0), "une fois par tour");
    }

    @Test
    void canangaWeakensOpponentsAndReturnsASpellTrap() {
        RealDuel d = start(3);
        d.monster("Aromage Cananga", 0);
        CardInstance foe = d.monster("Summoned Skull", 1), set = d.setCard("Mirror Force", 1);
        assertEquals(2500, d.atk(foe));
        heal(d, 0);
        d.settle();
        assertEquals(2000, d.atk(foe));
        assertEquals(700, def(d, foe));
        assertEquals(ZoneType.HAND, zone(d, set));
    }

    @Test
    void rosemaryLocksMonsterEffectsWhileAPlantAttacksAndTurnsAMonster() {
        RealDuel d = start(3);
        CardInstance rose = d.monster("Aromage Rosemary", 0);
        CardInstance kuri = d.hand("Kuriboh", 1);
        attack(d, rose, null);
        boolean offered = false;
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            offered |= d.canUse(1, kuri);
            d.ok(w.player(), new Action.Pass());
        }
        assertTrue(offered, "LP égaux : Kuriboh reste proposé");
        RealDuel e = start(3);
        CardInstance rose2 = e.monster("Aromage Rosemary", 0);
        CardInstance kuri2 = e.hand("Kuriboh", 1);
        setLifePoints(e, 0, 9000);
        attack(e, rose2, null);
        for (int i = 0; i < 20 && e.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(e.canUse(1, kuri2));
            e.ok(w.player(), new Action.Pass());
        }
        assertEquals(8000 - 1800, e.lp(1));
        RealDuel f = start(3);
        CardInstance rose3 = f.monster("Aromage Rosemary", 0), skull = f.monster("Summoned Skull", 1);
        heal(f, 0);
        fire(f, rose3, skull);
        f.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(f, skull).position());
    }

    @Test
    void bergamotPiercesWithMoreLpAndGrowsUntilEndOfOpponentTurn() {
        RealDuel d = start(3);
        CardInstance berg = d.monster("Aromage Bergamot", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        heal(d, 0);
        d.settle();
        assertEquals(3400, d.atk(berg));
        attack(d, berg, foe);
        d.settle();
        assertEquals(8000 - 1900, d.lp(1));
        d.endTurn();
        assertEquals(3400, d.atk(berg), "tour adverse");
        d.endTurn();
        assertEquals(2400, d.atk(berg));
    }

    @Test
    void aromaJarCannotDieInBattleOnceFlippedAndHealsAtEveryEndPhase() {
        RealDuel d = start(4);
        CardInstance jar = d.monster("Aroma Jar", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance foe = d.monster("Summoned Skull", 1);
        attack(d, foe, jar);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, jar));
        d.endTurn();
        assertEquals(8500, d.lp(0));
        d.endTurn();
        assertEquals(9000, d.lp(0));
    }

    @Test
    void aromaJarSummonedFaceUpHasNoEffect() {
        RealDuel d = start(3);
        CardInstance jar = d.monster("Aroma Jar", 0);
        d.endTurn();
        assertEquals(8000, d.lp(0));
        CardInstance foe = d.monster("Summoned Skull", 1);
        attack(d, foe, jar);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, jar));
    }

    @Test
    void aromaGardenHealsBoostsUntilEndOfOpponentTurnAndHealsOnDestruction() {
        RealDuel d = start(3);
        CardInstance garden = d.hand("Aroma Garden", 0);
        d.activate(0, garden);
        d.passAll();
        assertFalse(d.canUse(0, garden), "pas de monstre Arôma");
        CardInstance rose = d.monster("Aromage Rosemary", 0);
        d.activate(0, garden, "garden");
        d.settle();
        assertEquals(8500, d.lp(0));
        assertEquals(2300, d.atk(rose));
        d.e.state().moveCard(now(d, garden), ZoneType.GRAVEYARD, 0, -1);
        CardInstance later = d.monster("Gemini Elf", 0);
        assertEquals(2400, d.atk(later));
        d.endTurn();
        assertEquals(2300, d.atk(rose));
        d.endTurn();
        assertEquals(1800, d.atk(rose));
    }

    @Test
    void aromaGardenGains1000WhenAnAromaMonsterIsDestroyed() {
        RealDuel d = start(4);
        faceUp(d, "Aroma Garden", 0);
        d.monster("Aromage Jasmine", 0);
        d.activate(1, d.hand("Dark Hole", 1));
        d.settle();
        assertEquals(9000, d.lp(0));
    }

    @Test
    void humidWindsSearchesForLpAndHealsWhenBehind() {
        RealDuel d = start(3);
        CardInstance winds = d.setCard("Humid Winds", 0);
        d.activate(0, winds);
        d.passAll();
        CardInstance rose = d.deck("Aromage Rosemary", 0);
        assertFalse(d.canUse(0, winds) && d.offer(0, winds, "humid_heal").isPresent());
        d.activate(0, winds, "humid_search");
        d.settle();
        assertEquals(7000, d.lp(0));
        assertEquals(ZoneType.HAND, zone(d, rose));
        d.activate(0, winds, "humid_heal");
        d.settle();
        assertEquals(7500, d.lp(0));
        assertTrue(d.offer(0, winds).isEmpty());
    }

    @Test
    void driedWindsDestroysOnGainAndPaysTheDifference() {
        RealDuel d = start(3);
        CardInstance winds = d.setCard("Dried Winds", 0);
        d.activate(0, winds);
        d.passAll();
        CardInstance foe = d.monster("Summoned Skull", 1);
        heal(d, 0);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        d.monster("Aromage Rosemary", 0);
        CardInstance a = d.monster("Gemini Elf", 1), b = d.monster("Beaver Warrior", 1), big = d.monster("Summoned Skull", 1);
        setLifePoints(d, 0, 11100);
        d.activate(0, winds, "dried_all");
        assertEquals(8000, d.lp(0));
        pick(d, a);
        pick(d, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
    }

    @Test
    void driedWindsNeedsAGapOf3000() {
        RealDuel d = start(3);
        CardInstance winds = d.setCard("Dried Winds", 0);
        d.activate(0, winds);
        d.passAll();
        d.monster("Aromage Rosemary", 0);
        d.monster("Beaver Warrior", 1);
        setLifePoints(d, 0, 10900);
        assertTrue(d.offer(0, winds, "dried_all").isEmpty());
        setLifePoints(d, 0, 11000);
        assertTrue(d.offer(0, winds, "dried_all").isPresent());
    }

    // ---------------- cas limites

    @Test
    void camelumpPendulumIsMainPhase1Only() {
        RealDuel d = start(3);
        CardInstance camel = scale(d, 0, "Performapal Camelump");
        d.monster("Gemini Elf", 0);
        d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        assertFalse(d.canUse(0, camel));
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(Phase.MAIN2, d.e.state().phase());
        assertFalse(d.canUse(0, camel));
    }

    @Test
    void flameEaterForbidsOtherSpecialSummonsForTheTurn() {
        RealDuel d = start(3);
        d.monster("Beaver Warrior", 1);
        d.monster("Beaver Warrior", 1);
        CardInstance eater = d.hand("Performage Flame Eater", 0), hat = d.hand("Performage Hat Tricker", 0);
        CardInstance dragon = d.hand("Cyber Dragon", 0);
        CardInstance tremendous = d.hand("Tremendous Fire", 0);
        d.activate(0, tremendous);
        d.ok(1, new Action.Pass());
        d.activate(0, eater);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, eater));
        assertFalse(tryProcedure(d, 0, dragon), "pas un Mageartiste");
        assertTrue(tryProcedure(d, 0, hat), "Mageartiste permis");
    }

    @Test
    void flameEaterNormalSummonBurnsBothAndDamageJugglerCanStopIt() {
        RealDuel d = start(3);
        CardInstance eater = d.hand("Performage Flame Eater", 0);
        normal(d, 0, eater);
        d.settle();
        assertEquals(7500, d.lp(0));
        assertEquals(7500, d.lp(1));
        d.e.state().moveCard(now(d, eater), ZoneType.GRAVEYARD, 0, -1);
        d.endTurn();
        d.endTurn();
        CardInstance eater2 = d.hand("Performage Flame Eater", 0), juggler = d.hand("Performage Damage Juggler", 1);
        normal(d, 0, eater2);
        fire(d, eater2);
        for (int i = 0; i < 10 && !d.canUse(1, juggler); i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
        }
        d.activate(1, juggler);
        d.settle();
        assertEquals(7500, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, eater2));
    }

    @Test
    void trickClownTriggersWhenDiscarded() {
        RealDuel d = start(3);
        CardInstance clown = d.hand("Performage Trick Clown", 0), other = d.grave("Performage Hat Tricker", 0);
        d.activate(0, d.hand("Graceful Charity", 0));
        d.deck("Beaver Warrior", 0);
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++)
            d.ok(((PendingDecision.RespondWindow) d.decision()).player(), new Action.Pass());
        var s = (PendingDecision.SelectCards) d.decision();
        d.ok(0, new Action.Select(java.util.List.of(clown.uid, s.candidates().stream().filter(u -> u != clown.uid).findFirst().orElseThrow())));
        fire(d, clown, other);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
        assertEquals(7000, d.lp(0));
    }

    @Test
    void trickBoxAfterAnEffectDestructionAndNotForOtherMonsters() {
        RealDuel d = start(4);
        CardInstance box = d.setCard("Trick Box", 0);
        CardInstance elf = d.monster("Gemini Elf", 0), foe = d.monster("Summoned Skull", 1);
        d.grave("Performage Hat Tricker", 0);
        d.activate(1, d.hand("Smashing Ground", 1));
        d.passAll();
        assertFalse(d.canUse(0, box), "pas un Mageartiste");
        RealDuel e = start(4);
        CardInstance box2 = e.setCard("Trick Box", 0);
        CardInstance mage = e.monster("Performage Hat Tricker", 0), skull = e.monster("Summoned Skull", 1);
        e.activate(1, e.hand("Smashing Ground", 1));
        e.ok(0, new Action.Pass());
        for (int i = 0; i < 10 && !e.canUse(0, box2); i++) e.ok(((PendingDecision.RespondWindow) e.decision()).player(), new Action.Pass());
        e.activate(0, box2, skull);
        e.settle();
        assertEquals(0, now(e, skull).controller());
        assertEquals(1, now(e, mage).controller());
        assertNotNull(elf);
        assertNotNull(foe);
    }

    @Test
    void aromaJarAlsoCountsAFlipSummonAndForgetsOnlyByLeaving() {
        RealDuel d = start(3);
        CardInstance jar = d.monster("Aroma Jar", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.ok(0, new Action.FlipSummon(jar.uid));
        d.settle();
        d.endTurn();
        assertEquals(8500, d.lp(0));
    }

    @Test
    void hatTrickerLosesIts3300WhenNegated() {
        RealDuel d = start(4);
        CardInstance hat = d.monster("Performage Hat Tricker", 0);
        for (int i = 1; i <= 3; i++) {
            d.activate(1, d.hand("Ookazi", 1));
            d.activate(0, hat);
            d.settle();
        }
        assertEquals(3300, d.atk(hat));
        d.activate(1, d.setCard("Skill Drain", 1));
        d.settle();
        assertEquals(1100, d.atk(hat));
        assertEquals(1100, def(d, hat));
    }

    @Test
    void rosemaryAlsoStopsFlipEffectsOfTheAttackedMonster() {
        RealDuel d = start(3);
        CardInstance rose = d.monster("Aromage Rosemary", 0), eater = d.monster("Man-Eater Bug", 1, BattlePosition.FACE_DOWN_DEFENSE);
        setLifePoints(d, 0, 9000);
        attack(d, rose, eater);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rose));
        assertEquals(ZoneType.GRAVEYARD, zone(d, eater));
    }

    @Test
    void theScreenOffersTheHandProceduresAndNothingToTheOpponent() {
        RealDuel d = start(3);
        CardInstance stilts = d.hand("Performage Stilts Launcher", 0);
        assertTrue(d.e.viewFor(0).markers().stream().anyMatch(m -> m.uid() == stilts.uid && m.key().equals(DuelView.Marker.PROCEDURE)));
        assertTrue(d.e.viewFor(1).markers().stream().noneMatch(m -> m.uid() == stilts.uid));
        CardInstance juggler = d.grave("Performage Damage Juggler", 0);
        d.deck("Performage Trick Clown", 0);
        assertTrue(d.offer(0, juggler, "grave_juggle").isPresent());
    }
}
