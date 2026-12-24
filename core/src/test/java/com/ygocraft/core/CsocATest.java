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

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** CSOC, lot A : Morphtronic. */
class CsocATest {

    private static final String RADION = "Morphtronic Radion", MAGNEN = "Morphtronic Magnen", DATATRON = "Morphtronic Datatron";

    /** Vide le Deck du joueur (les Beaver Warrior de remplissage sont bannis). */
    private static void emptyDeck(RealDuel d, int p) {
        for (CardInstance c : List.copyOf(d.e.state().player(p).deck())) d.e.state().moveCard(c, ZoneType.BANISHED, p, -1);
    }

    private static int die(RealDuel d) { return d.events(DuelEvent.DiceRolled.class).getLast().value(); }

    private static void answer(RealDuel d, int... picks) {
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        var s = (PendingDecision.SelectCards) d.decision();
        d.ok(s.player(), new Action.Select(java.util.Arrays.stream(picks).boxed().toList()));
    }

    @Test
    void celfonAttackSummonsAMorphtronicAmongTheTopCards() {
        RealDuel d = turn(3);
        emptyDeck(d, 0);
        for (int i = 0; i < 6; i++) d.deck(MAGNEN, 0);
        CardInstance phone = d.monster("Morphtronic Celfon", 0);
        assertTrue(d.offer(0, phone, "morph_peek").isEmpty());
        d.activate(0, phone, "morph_call");
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(die(d), q.candidates().size());
        answer(d, q.candidates().getFirst());
        answer(d, 0);                                   // position d'attaque
        d.settle();
        assertNotNull(d.onField(0, MAGNEN));
        assertEquals(5, d.e.state().player(0).deck().size());
        assertTrue(d.offer(0, phone, "morph_call").isEmpty(), "une fois par tour");
    }

    @Test
    void celfonDefenseOnlyLooks() {
        RealDuel d = turn(3);
        CardInstance phone = d.monster("Morphtronic Celfon", 0, DEF);
        int deck = d.e.state().player(0).deck().size();
        List<Integer> before = d.e.state().player(0).deck().stream().map(c -> c.uid).toList();
        d.activate(0, phone, "morph_peek");
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(die(d), q.candidates().size());
        answer(d);
        d.settle();
        assertEquals(deck, d.e.state().player(0).deck().size());
        assertEquals(before, d.e.state().player(0).deck().stream().map(c -> c.uid).toList());
    }

    @Test
    void magnenAttackPositionOnlyAttacksTheHighestAtk() {
        RealDuel d = turn(3);
        CardInstance mag = d.monster(MAGNEN, 0);
        CardInstance weak = d.monster("Morphtronic Celfon", 1), strong = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(mag.uid, weak.uid)).accepted());
        assertFalse(d.submit(0, new Action.DeclareAttack(mag.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.ok(0, new Action.DeclareAttack(mag.uid, strong.uid));
    }

    @Test
    void magnenDefensePositionMustBeAttacked() {
        RealDuel d = turn(3);
        CardInstance attacker = d.monster("Beaver Warrior", 0);
        CardInstance mag = d.monster(MAGNEN, 1, DEF), other = d.monster("Morphtronic Celfon", 1);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(attacker.uid, other.uid)).accepted());
        d.ok(0, new Action.DeclareAttack(attacker.uid, mag.uid));
    }

    @Test
    void datatronDamageDependsOnThePosition() {
        RealDuel d = turn(3);
        CardInstance atk = d.monster(DATATRON, 0), def = d.monster(DATATRON, 0, DEF), food = d.monster("Beaver Warrior", 0);
        assertTrue(d.offer(0, atk, "morph_shot").isEmpty());
        d.activate(0, def, "morph_shot");
        d.settle();
        assertEquals(7700, d.lp(1));
        d.activate(0, atk, "morph_tribute");
        pick(d, food);
        d.settle();
        assertEquals(7100, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, food));
    }

    @Test
    void boomboxenAttacksTwice() {
        RealDuel d = turn(3);
        CardInstance box = d.monster("Morphtronic Boomboxen", 0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(box.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        d.ok(0, new Action.DeclareAttack(box.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 2400, d.lp(1));
    }

    @Test
    void boomboxenDefenseNegatesAnAttackOnAMorphtronic() {
        RealDuel d = turn(3);
        CardInstance attacker = d.monster("Beaver Warrior", 0);
        CardInstance box = d.monster("Morphtronic Boomboxen", 1, DEF), mag = d.monster(MAGNEN, 1);
        attack(d, attacker, mag);
        fire(d, box);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mag));
        assertEquals(8000, d.lp(1));
    }

    @Test
    void cameranRecruitsWhenDestroyedInAttackPosition() {
        RealDuel d = turn(3);
        CardInstance attacker = d.monster("Beaver Warrior", 0);
        CardInstance cam = d.monster("Morphtronic Cameran", 1);
        CardInstance next = d.hand(RADION, 1);
        d.grave("Morphtronic Cameran", 1);              // exclu
        attack(d, attacker, cam);
        fire(d, cam);
        d.passAll();
        answer(d, next.uid);
        answer(d, 0);
        d.settle();
        assertNotNull(d.onField(1, RADION));
    }

    @Test
    void cameranInDefenseProtectsMorphtronicFromTargeting() {
        RealDuel d = turn(3);
        d.monster("Morphtronic Cameran", 0, DEF);
        CardInstance mag = d.monster(MAGNEN, 0), plain = d.monster("Beaver Warrior", 0);
        CardInstance striker = d.hand("Gadget Driver", 0);
        assertTrue(d.offer(0, striker).isEmpty(), "plus aucune cible Morphtronic");
        CardInstance trap = d.setCard("Book of Moon", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(plain.uid, Action.DeclareAttack.DIRECT));
        for (int i = 0; i < 3 && !d.canUse(1, trap); i++) d.settleOneForTest();
        var targets = d.offer(1, trap).orElseThrow().targetCandidates();
        assertFalse(targets.contains(mag.uid));
        assertTrue(targets.contains(plain.uid));
    }

    @Test
    void radionBoostsByPosition() {
        RealDuel d = turn(3);
        CardInstance radion = d.monster(RADION, 0), mag = d.monster(MAGNEN, 0), plain = d.monster("Beaver Warrior", 0),
                foe = d.monster(MAGNEN, 1);
        assertEquals(1600, d.atk(mag));
        assertEquals(1800, d.atk(radion));
        assertEquals(1200, d.atk(plain));
        assertEquals(800, d.atk(foe));
        d.e.state().card(radion.uid).setPosition(DEF);
        assertEquals(800, d.atk(mag));
        assertEquals(1800, d.e.effectiveDef(now(d, mag)));
    }

    @Test
    void clockenCountsThenBursts() {
        RealDuel d = turn(3);
        CardInstance clock = d.monster("Morphtronic Clocken", 0, DEF);
        assertTrue(d.offer(0, clock, "morph_burst").isEmpty(), "aucun compteur");
        d.activate(0, clock, "morph_count");
        d.settle();
        assertTrue(d.offer(0, clock, "morph_count").isEmpty());
        d.e.state().card(clock.uid).setPosition(ATK);
        assertEquals(1100, d.atk(clock));
        d.e.state().card(clock.uid).setPosition(DEF);
        d.activate(0, clock, "morph_burst");
        d.settle();
        assertEquals(7000, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, clock));
    }

    @Test
    void gadgetHaulerGainsPerDiscardedMorphtronic() {
        RealDuel d = turn(3);
        CardInstance hauler = d.monster("Gadget Hauler", 0), a = d.hand(MAGNEN, 0), b = d.hand(RADION, 0);
        d.activate(0, hauler);
        pick(d, a, b);
        d.settle();
        assertEquals(2900, d.atk(hauler));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertTrue(d.offer(0, hauler).isEmpty());
    }

    @Test
    void gadgetDriverFlipsPositionsFromTheHand() {
        RealDuel d = turn(3);
        CardInstance driver = d.hand("Gadget Driver", 0), a = d.monster(MAGNEN, 0), b = d.monster(RADION, 0, DEF);
        d.activate(0, driver, a, b);
        d.settle();
        assertEquals(DEF, now(d, a).position());
        assertEquals(ATK, now(d, b).position());
        assertEquals(ZoneType.GRAVEYARD, zone(d, driver));
    }

    @Test
    void searchStrikerCutsAFaceDownMonsterThenRests() {
        RealDuel d = turn(3);
        CardInstance striker = d.monster("Search Striker", 0), hidden = d.monster("Beaver Warrior", 1, DOWN);
        attack(d, striker, hidden);
        fire(d, striker);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, hidden));
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(DEF, now(d, striker).position());
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.ChangePosition(striker.uid)).accepted(), "position figée jusqu'à la fin de votre prochain tour");
    }

    @Test
    void pursuitChaserDamagesWhenADefenderDies() {
        RealDuel d = turn(3);
        CardInstance attacker = d.monster("Beaver Warrior", 0);
        d.monster("Pursuit Chaser", 0);
        CardInstance wall = d.monster("Morphtronic Celfon", 1, DOWN);
        attack(d, attacker, wall);
        d.settle();
        assertEquals(7500, d.lp(1));
    }

    @Test
    void acceleratorReturnsDestroysAndDraws() {
        RealDuel d = turn(3);
        CardInstance spell = d.hand("Morphtronic Accelerator", 0);
        assertTrue(d.offer(0, spell).isEmpty(), "aucun Morphtronic en main");
        d.hand(MAGNEN, 0);
        CardInstance victim = d.monster("Beaver Warrior", 1);
        int hand = d.handSize(0), deck = d.e.state().player(0).deck().size();
        d.activate(0, spell, victim);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, victim));
        assertEquals(hand - 1, d.handSize(0));          // Accélérateur et monstre partent, 1 carte piochée
        assertEquals(deck, d.e.state().player(0).deck().size());
    }

    @Test
    void cordDestroysASpellTrapWhenTheMonsterChangesPosition() {
        RealDuel d = turn(3);
        CardInstance mag = d.monster(MAGNEN, 0), cord = d.hand("Morphtronic Cord", 0), trap = d.setCard("Morphtransition", 1);
        d.activate(0, cord, mag);
        d.settle();
        d.ok(0, new Action.ChangePosition(mag.uid));
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        answer(d, trap.uid);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, cord));
    }

    @Test
    void engineDoublesAtkAndBlowsUpAtTheSecondStandby() {
        RealDuel d = turn(3);
        CardInstance mag = d.monster(MAGNEN, 0), engine = d.hand("Morphtronic Engine", 0), small = d.monster("Morphtronic Celfon", 0);
        assertFalse(d.offer(0, engine).orElseThrow().targetCandidates().contains(small.uid), "Niveau 3 seulement");
        d.activate(0, engine, mag);
        d.settle();
        assertEquals(1600, d.atk(mag));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, engine));
        d.advanceTo(7, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, engine));
        assertEquals(7200, d.lp(0));
        assertEquals(800, d.atk(mag));
    }

    @Test
    void morphtransitionNegatesAndFlips() {
        RealDuel d = turn(3);
        CardInstance attacker = d.monster("Beaver Warrior", 0), mag = d.monster(MAGNEN, 1), trap = d.setCard("Morphtransition", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(attacker.uid, mag.uid));
        d.untilOffered(1, trap);
        d.activate(1, trap);
        d.settle();
        assertEquals(DEF, now(d, mag).position());
        assertEquals(8000, d.lp(1));
    }

    @Test
    void monitronTurnsASummonedMorphtronicToDefense() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Morphtronic Monitron", 0);
        d.activate(0, trap);
        d.settle();
        CardInstance mag = d.hand(MAGNEN, 0);
        normal(d, 0, mag);
        fire(d, trap);
        d.settle();
        assertEquals(DEF, now(d, mag).position());
    }

    @Test
    void randomPlayersUseMorphtronicCards() {
        List<Long> ids = java.util.stream.Stream.of("Morphtronic Celfon", MAGNEN, DATATRON, "Morphtronic Boomboxen", "Morphtronic Cameran", RADION,
                        "Morphtronic Clocken", "Gadget Hauler", "Gadget Driver", "Search Striker", "Pursuit Chaser", "Morphtronic Accelerator",
                        "Morphtronic Cord", "Morphtronic Engine", "Morphtronic Monitron", "Morphtransition", "Book of Moon")
                .map(n -> RealDuel.card(n).id()).toList();
        FocusFuzzTest.run(Integer.getInteger("ygocraft.fuzz.csoca", 150), 910_001, rng -> {
            List<Long> main = new java.util.ArrayList<>();
            while (main.size() < 40) main.add(ids.get(rng.nextInt(ids.size())));
            return new com.ygocraft.engine.DuelDeck(main, List.of());
        });
    }
}
