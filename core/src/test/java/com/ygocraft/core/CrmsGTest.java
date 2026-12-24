package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Crimson Crisis, lot G. */
class CrmsGTest {

    private static boolean tryProc(RealDuel d, int p, CardInstance c, CardInstance... mats) {
        return d.submit(p, new Action.ProcedureSummon(c.uid, Arrays.stream(mats).map(x -> x.uid).toList(), Action.ANY_ZONE)).accepted();
    }

    /** Invocation par procédure : matériels demandés puis position Attaque. */
    private static void proc(RealDuel d, CardInstance c, CardInstance... mats) {
        assertTrue(tryProc(d, 0, c, mats), "procédure refusée");
        answerPosition(d);
    }

    private static void answerPosition(RealDuel d) {
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(List.of(0)));
        d.settle();
    }

    private static void select(RealDuel d, int... uids) {
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        var s = (PendingDecision.SelectCards) d.decision();
        d.ok(s.player(), new Action.Select(Arrays.stream(uids).boxed().toList()));
    }

    private static int level(RealDuel d, CardInstance c) { return d.e.effectiveLevel(now(d, c)); }

    // ---------------------------------------------------------------- Turret Warrior

    @Test
    void turretGainsTheOriginalAtkOfTheTributedWarrior() {
        RealDuel d = turn(3);
        CardInstance turret = d.hand("Turret Warrior", 0), knight = d.monster("Celtic Guardian", 0);
        CardInstance beast = d.monster("Beaver Warrior", 0);
        assertFalse(tryProc(d, 0, turret, beast), "Bête-Guerrier n'est pas Guerrier");
        proc(d, turret, knight);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, turret));
        assertEquals(ZoneType.GRAVEYARD, zone(d, knight));
        assertEquals(1200 + 1400, d.atk(turret));
    }

    @Test
    void turretCanStillBeNormalSummonedWithoutBonus() {
        RealDuel d = turn(3);
        CardInstance turret = d.hand("Turret Warrior", 0), a = d.monster("Celtic Guardian", 0);
        normal(d, 0, turret, a);
        d.settle();
        assertEquals(1200, d.atk(turret));
    }

    // ---------------------------------------------------------------- Debris Dragon

    @Test
    void debrisRevivesAWeakMonsterWithNegatedEffects() {
        RealDuel d = turn(3);
        CardInstance debris = d.hand("Debris Dragon", 0), weak = d.grave("Sangan", 0), strong = d.grave("Celtic Guardian", 0);
        CardInstance tinker = d.grave("Kuriboh", 0);
        normal(d, 0, debris);
        d.toTrigger(debris);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertTrue(t.trigger().targetCandidates().contains(tinker.uid));
        assertFalse(t.trigger().targetCandidates().contains(strong.uid), "1400 ATK");
        assertFalse(t.trigger().targetCandidates().contains(weak.uid), "Sangan a 1000 ATK");
        d.ok(0, new Action.Activate(debris.uid, t.trigger().effectKey(), List.of(tinker.uid)));
        d.settle();
        CardInstance revived = now(d, tinker);
        assertEquals(ZoneType.MONSTER_ZONE, revived.zone());
        assertTrue(revived.position().isAttack());
    }

    @Test
    void debrisNegatesTheRevivedMonsterEffects() {
        RealDuel d = turn(3);
        CardInstance debris = d.hand("Debris Dragon", 0), bee = d.grave("Bee List Soldier", 0);
        d.monster("Basic Insect", 0);
        normal(d, 0, debris);
        fire(d, debris, bee);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bee));
        assertFalse(d.canUse(0, now(d, bee)), "effets annulés");
    }

    @Test
    void debrisIsOnlyMaterialForDragonsAndRefusesLevel4Partners() {
        RealDuel d = turn(3);
        CardInstance debris = d.monster("Debris Dragon", 0), two = d.monster("Kuriboh", 0), three = d.monster("Sangan", 0);
        CardInstance four = d.monster("Celtic Guardian", 0);
        CardInstance warrior = extra(d, "Junk Warrior", 0), dragon = extra(d, "Stardust Dragon", 0);
        var options = d.e.synchroOptions(0);
        assertTrue(options.stream().noneMatch(o -> o.extraUid() == warrior.uid), "Junk Warrior n'est pas un Dragon");
        assertTrue(options.stream().anyMatch(o -> o.extraUid() == dragon.uid && o.materialUids().contains(three.uid)
                && o.materialUids().contains(two.uid)), "4 + 3 + 1");
        assertTrue(options.stream().noneMatch(o -> o.extraUid() == dragon.uid && o.materialUids().contains(four.uid)
                && o.materialUids().contains(debris.uid)), "autre matériel de Niveau 4 interdit");
    }

    // ---------------------------------------------------------------- Trap Eater

    @Test
    void trapEaterEatsAFaceUpOpponentTrap() {
        RealDuel d = turn(3);
        CardInstance eater = d.hand("Trap Eater", 0), down = d.setCard("Trap Hole", 1), mine = d.setCard("Spellbinding Circle", 0);
        CardInstance up = d.setCard("Ultimate Offering", 1);
        assertFalse(tryNormal(d, 0, eater), "jamais Invoqué Normalement");
        assertFalse(tryProc(d, 0, eater), "aucun Piège adverse face recto");
        up.setFaceUp(true);
        mine.setFaceUp(true);
        assertTrue(tryProc(d, 0, eater));
        var s = (PendingDecision.SelectCards) d.decision();
        assertEquals(List.of(up.uid), s.candidates(), "ni le Piège Posé, ni le vôtre");
        d.ok(0, new Action.Select(List.of(up.uid)));
        answerPosition(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, eater));
        assertEquals(ZoneType.GRAVEYARD, zone(d, up));
        assertFalse(down.isFaceUp());
    }

    @Test
    void trapEaterCannotBeRevived() {
        RealDuel d = turn(3);
        CardInstance eater = d.grave("Trap Eater", 0), reborn = d.hand("Monster Reborn", 0), other = d.grave("Celtic Guardian", 0);
        assertFalse(d.offer(0, reborn).orElseThrow().targetCandidates().contains(eater.uid));
        assertTrue(d.offer(0, reborn).orElseThrow().targetCandidates().contains(other.uid));
    }

    // ---------------------------------------------------------------- Twin-Sword Marauder

    @Test
    void marauderPiercesAndAttacksAgainAfterADefenseMonsterOnlyOnce() {
        RealDuel d = turn(3);
        CardInstance twin = d.monster("Twin-Sword Marauder", 0);
        CardInstance a = d.monster("Kuriboh", 1, DEF), b = d.monster("Kuriboh", 1, DEF), c = d.monster("Kuriboh", 1, DEF);
        attack(d, twin, a);
        d.settle();
        assertEquals(8000 - (1600 - 200), d.lp(1), "perce-défense");
        d.ok(0, new Action.DeclareAttack(twin.uid, b.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertFalse(d.submit(0, new Action.DeclareAttack(twin.uid, c.uid)).accepted(), "une seule fois");
    }

    @Test
    void marauderGetsNoSecondAttackOnAttackPositionMonsters() {
        RealDuel d = turn(3);
        CardInstance twin = d.monster("Twin-Sword Marauder", 0);
        CardInstance a = d.monster("Kuriboh", 1), b = d.monster("Kuriboh", 1);
        attack(d, twin, a);
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(twin.uid, b.uid)).accepted());
    }

    // ---------------------------------------------------------------- Dark Tinker

    @Test
    void tinkerMayPutTheTopCardAtTheBottom() {
        for (int choice : new int[]{0, 1}) {
            RealDuel d = turn(3);
            CardInstance tinker = d.monster("Dark Tinker", 0), killer = d.monster("Celtic Guardian", 1);
            CardInstance top = d.e.state().player(0).deck().getFirst();
            d.toBattle(3);
            d.ok(0, new Action.DeclareAttack(tinker.uid, killer.uid));
            d.toTrigger(tinker);
            var t = (PendingDecision.PlaceTrigger) d.decision();
            d.ok(0, new Action.Activate(tinker.uid, t.trigger().effectKey(), List.of()));
            select(d, top.uid);
            PgdBatchATest.option(d, choice == 0 ? "ygocraft.option.deck_top" : "ygocraft.option.deck_bottom");
            d.settle();
            var deck = d.e.state().player(0).deck();
            assertEquals(choice == 0 ? top.uid : deck.getLast().uid, choice == 0 ? deck.getFirst().uid : deck.getLast().uid);
            assertEquals(choice == 0, deck.getFirst().uid == top.uid);
        }
    }

    @Test
    void tinkerDiscardedFromTheHandDoesNothing() {
        RealDuel d = turn(3);
        CardInstance tinker = d.hand("Dark Tinker", 0), reborn = d.hand("Graceful Charity", 0);
        d.activate(0, reborn);
        d.passAll();
        select(d, tinker.uid, d.e.state().player(0).hand().stream().filter(c -> c != tinker && c != reborn).findFirst().orElseThrow().uid);
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    // ---------------------------------------------------------------- Desert Protector

    @Test
    void protectorGains300DefPerSpellTrap() {
        RealDuel d = turn(3);
        CardInstance p = d.monster("Desert Protector", 0, DEF);
        assertEquals(1000, d.e.effectiveDef(p));
        d.setCard("Trap Hole", 0);
        d.setCard("Trap Hole", 1);
        assertEquals(1600, d.e.effectiveDef(p));
    }

    @Test
    void protectorMayDieInsteadOfAnotherInsect() {
        for (boolean use : new boolean[]{true, false}) {
            RealDuel d = turn(3);
            CardInstance protector = d.monster("Desert Protector", 0), insect = d.monster("Basic Insect", 0);
            CardInstance fissure = d.hand("Tribute to the Doomed", 1);
            CardInstance attacker = d.monster("Summoned Skull", 1);
            d.advanceTo(4, Phase.MAIN1);
            d.toBattle(4);
            d.ok(1, new Action.DeclareAttack(attacker.uid, insect.uid));
            for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
            var s = (PendingDecision.SelectCards) d.decision();
            assertEquals(0, s.min());
            d.ok(s.player(), new Action.Select(use ? List.of(protector.uid) : List.of()));
            d.settle();
            assertEquals(use ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, zone(d, insect));
            assertEquals(use ? ZoneType.GRAVEYARD : ZoneType.MONSTER_ZONE, zone(d, protector));
        }
    }

    @Test
    void protectorAlsoSavesFromDestructionByAnEffect() {
        RealDuel d = turn(3);
        CardInstance protector = d.monster("Desert Protector", 0), insect = d.monster("Basic Insect", 0);
        CardInstance fissure = d.hand("Fissure", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, fissure);
        d.passAll();
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.SelectCards s; i++) d.ok(s.player(), new Action.Select(List.of(protector.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, insect));
        assertEquals(ZoneType.GRAVEYARD, zone(d, protector));
    }

    // ---------------------------------------------------------------- Cross-Sword Beetle

    @Test
    void beetlePiercesOnlyWithAnotherInsect() {
        for (boolean other : new boolean[]{true, false}) {
            RealDuel d = turn(3);
            CardInstance beetle = d.monster("Cross-Sword Beetle", 0);
            if (other) d.monster("Basic Insect", 0);
            CardInstance def = d.monster("Kuriboh", 1, DEF);
            attack(d, beetle, def);
            d.settle();
            assertEquals(8000 - (other ? 1600 : 0), d.lp(1));
        }
    }

    // ---------------------------------------------------------------- Bee List Soldier

    @Test
    void beeListTradesItselfAndAnotherInsectForTwoCards() {
        RealDuel d = turn(3);
        CardInstance bee = d.monster("Bee List Soldier", 0), bee2 = d.monster("Bee List Soldier", 0);
        assertFalse(d.canUse(0, bee), "pas d'autre Insecte que des Bee List Soldier");
        CardInstance insect = d.monster("Basic Insect", 0);
        int hand = d.handSize(0);
        d.activate(0, bee);
        select(d, insect.uid);
        d.settle();
        assertEquals(hand + 2, d.handSize(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, bee));
        assertEquals(ZoneType.GRAVEYARD, zone(d, insect));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bee2));
    }

    // ---------------------------------------------------------------- Dark Voltanis

    @Test
    void voltanisRisesAfterYourCounterTrapAndDestroysACard() {
        RealDuel d = turn(3);
        CardInstance voltanis = d.hand("Dark Voltanis", 0), dark = d.monster("Summoned Skull", 0);
        CardInstance seven = d.setCard("Seven Tools of the Bandit", 0), hole = d.setCard("Trap Hole", 1);
        CardInstance summoned = d.hand("Celtic Guardian", 0);
        CardInstance enemy = d.monster("Summoned Skull", 1);
        normal(d, 0, summoned);
        d.untilOffered(1, hole);
        d.activate(1, hole, summoned);
        d.activate(0, seven);
        d.toTrigger(voltanis);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(voltanis.uid, t.trigger().effectKey(), List.of()));
        select(d, dark.uid);
        d.passAll();
        select(d, 0);                                        // position
        d.toTrigger(voltanis);
        t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(voltanis.uid, t.trigger().effectKey(), List.of()));
        select(d, enemy.uid);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, voltanis));
        assertEquals(ZoneType.GRAVEYARD, zone(d, enemy));
        assertEquals(ZoneType.GRAVEYARD, zone(d, dark));
    }

    // ---------------------------------------------------------------- Prime Material Falcon

    @Test
    void falconNegatesAMonsterEffectThatWouldDestroyASpellTrap() {
        RealDuel d = turn(3);
        CardInstance falcon = d.monster("Prime Material Falcon", 1), set = d.setCard("Trap Hole", 1), pay = d.hand("Kuriboh", 1);
        CardInstance breaker = d.hand("Breaker the Magical Warrior", 0);
        normal(d, 0, breaker);
        d.settle();
        d.activate(0, breaker, set);
        d.activate(1, falcon);
        select(d, pay.uid);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, set));
        assertEquals(ZoneType.GRAVEYARD, zone(d, breaker));
        assertEquals(ZoneType.GRAVEYARD, zone(d, pay));
    }

    @Test
    void falconIgnoresSpells() {
        RealDuel d = turn(3);
        CardInstance falcon = d.monster("Prime Material Falcon", 1), set = d.setCard("Trap Hole", 1);
        d.hand("Kuriboh", 1);
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, set);
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.RespondWindow w && w.player() != 1; i++) d.ok(w.player(), new Action.Pass());
        assertFalse(d.canUse(1, falcon));
    }

    // ---------------------------------------------------------------- Greed Quasar

    @Test
    void quasarGrowsWithTheLevelsItDestroys() {
        RealDuel d = turn(3);
        CardInstance q = d.monster("Greed Quasar", 0), victim = d.monster("Celtic Guardian", 1);
        assertEquals(2100, d.atk(q));
        assertEquals(2100, d.e.effectiveDef(q));
        attack(d, q, victim);
        d.settle();
        assertEquals(11, level(d, q));
        assertEquals(3300, d.atk(q));
        assertEquals(3300, d.e.effectiveDef(now(d, q)));
    }

    // ---------------------------------------------------------------- Vengeful Servant

    @Test
    void vengefulServantBurnsTheNewController() {
        RealDuel d = turn(3);
        CardInstance m = d.monster("Celtic Guardian", 0), servant = d.hand("Vengeful Servant", 0);
        d.activate(0, servant, m);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        CardInstance steal = d.hand("Change of Heart", 1);
        d.activate(1, steal, m);
        d.settle();
        assertEquals(1, now(d, m).controller());
        assertEquals(8000 - 1400, d.lp(1));
        // pas de défausse de fin de tour (sinon le moteur perd le déclencheur : limite signalée dans retour-G.md)
        List.copyOf(d.e.state().player(1).hand()).forEach(c -> d.e.state().moveCard(c, ZoneType.BANISHED, 1, -1));
        d.advanceTo(5, Phase.MAIN1);                       // retour à la End Phase : le propriétaire le subit
        assertEquals(0, now(d, m).controller());
        assertEquals(8000 - 1400, d.lp(0));
    }

    // ---------------------------------------------------------------- Prevention Star

    @Test
    void preventionStarFreezesThenBanishes() {
        RealDuel d = turn(3);
        CardInstance mine = d.monster("Kuriboh", 0), foe = d.monster("Celtic Guardian", 1);
        CardInstance star = d.hand("Prevention Star", 0);
        assertFalse(d.canUse(0, star), "pas encore passé en Défense");
        d.ok(0, new Action.ChangePosition(mine.uid));
        d.settle();
        d.activate(0, star, mine, foe);
        d.settle();
        assertEquals(mine.uid, (int) now(d, star).equippedToUid());
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(d.submit(1, new Action.ChangePosition(foe.uid)).accepted());
        d.toBattle(4);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, mine.uid)).accepted());
        CardInstance other = d.monster("Summoned Skull", 1);
        d.ok(1, new Action.DeclareAttack(other.uid, mine.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.BANISHED, zone(d, foe));
    }

    @Test
    void preventionStarLeavingWithoutDestroyedHostBanishesNothing() {
        RealDuel d = turn(3);
        CardInstance mine = d.monster("Kuriboh", 0), foe = d.monster("Celtic Guardian", 1);
        CardInstance star = d.hand("Prevention Star", 0);
        d.ok(0, new Action.ChangePosition(mine.uid));
        d.settle();
        d.activate(0, star, mine, foe);
        d.settle();
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, star);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
        assertFalse(d.submit(0, new Action.DeclareAttack(foe.uid, mine.uid)).accepted());
    }

    // ---------------------------------------------------------------- Six Scrolls of the Samurai

    @Test
    void sixScrollsTributesTwoSamuraiForShien() {
        RealDuel d = turn(3);
        CardInstance scroll = d.hand("Six Scrolls of the Samurai", 0), shien = d.deck("Great Shogun Shien", 0);
        CardInstance a = d.monster("The Six Samurai - Zanji", 0);
        assertFalse(d.canUse(0, scroll), "il en faut 2");
        CardInstance b = d.monster("The Six Samurai - Kamon", 0);
        d.activate(0, scroll);
        select(d, a.uid, b.uid);
        d.settle();
        assertNotNull(d.onField(0, "Great Shogun Shien"));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    // ---------------------------------------------------------------- bots

    @Test
    void randomDuelsWithTheLotNeverBreakTheEngine() {
        String[] cards = {"Turret Warrior", "Debris Dragon", "Trap Eater", "Twin-Sword Marauder", "Dark Tinker", "Desert Protector", "Cross-Sword Beetle", "Bee List Soldier", "Prevention Star", "Vengeful Servant", "Six Scrolls of the Samurai", "Dark Voltanis", "Prime Material Falcon", "Greed Quasar", "Level Retuner", "Brain Golem", "Minoan Centaur", "Gigastone Omega", "Lava Dragon", "Vanguard of the Dragon", "G.B. Hunter", "Mind Trust", "Urgent Synthesis", "Natural Tune", "Immortal Ruler", "Hardened Armed Dragon", "Beast Striker", "King of the Beasts",
                "Seven Tools of the Bandit", "Trap Hole", "Mirror Force", "Change of Heart", "Basic Insect", "Moja", "Junk Synchron",
                "Celtic Guardian", "Sangan", "Fissure", "Monster Reborn", "Mystical Space Typhoon", "Zombie World", "Koa'ki Meiru Ice"};
        FocusFuzzTest.run(Integer.getInteger("ygocraft.fuzz", 250), 930_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.List.of(RealDuel.card("Magical Android").id(),
                    RealDuel.card("Stardust Dragon").id(), RealDuel.card("Junk Warrior").id()));
        });
    }
}
