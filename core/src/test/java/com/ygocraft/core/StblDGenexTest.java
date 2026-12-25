package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.StblDWattTest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** STBL, lot D : Genex Ally. */
class StblDGenexTest {
    /** Synchro Invoqué puis fenêtres réglées. */
    static CardInstance synchro(RealDuel d, String name, CardInstance... mats) {
        CardInstance s = extra(d, name, 0);
        SynchroTest.synchro(d, s, mats);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s));
        return s;
    }

    static void declare(RealDuel d, int p, CardInstance c, String key, Attribute a, CardInstance target) {
        var offer = d.offer(p, c, key).orElseThrow();
        assertTrue(offer.targetCandidates().contains(target.uid));
        d.ok(p, new Action.Activate(c.uid, key, List.of(target.uid)));
        option(d, a.ordinal());
    }

    @Test
    void duradarkDestroysSameAttributeAndCannotAttackThatTurn() {
        RealDuel d = main();
        CardInstance dura = d.monster("Genex Ally Duradark", 0), dark = d.monster("Genex Controller", 1),
                wind = d.monster("Genex Worker", 1);
        assertEquals(List.of(dark.uid), d.offer(0, dura).orElseThrow().targetCandidates());
        d.activate(0, dura, dark);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dark));
        assertFalse(d.canUse(0, dura), "une fois par tour");
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(dura.uid, wind.uid)).accepted());
    }

    @Test
    void duradarkCannotActivateAfterAttacking() {
        RealDuel d = main();
        CardInstance dura = d.monster("Genex Ally Duradark", 0), dark = d.monster("Genex Controller", 1);
        d.monster("Watthopper", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(dura.uid, dark.uid));
        d.settle();
        d.monster("Genex Controller", 1);
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.advanceTo(3, Phase.MAIN2);
        assertFalse(d.canUse(0, dura));
    }

    @Test
    void axelRevivesDoublesAndBanishesAtTheEnd() {
        RealDuel d = main();
        CardInstance axel = d.monster("Genex Ally Axel", 0), worker = d.grave("Genex Worker", 0), cost = d.hand("Fissure", 0);
        d.grave("Genex Army", 0);
        d.monster("Gemini Elf", 1);
        assertEquals(List.of(worker.uid), d.offer(0, axel).orElseThrow().targetCandidates(), "Machine de Niveau 4 ou moins");
        d.activate(0, axel, worker);
        pickIfAsked(d, cost);
        d.passAll();
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertEquals(2400, d.atk(worker));
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(axel.uid, d.onField(1, "Gemini Elf").uid));
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(worker.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, worker));
    }

    @Test
    void remoteRenamesATunerUntilTheEndPhase() {
        RealDuel d = main();
        CardInstance remote = d.monster("Genex Ally Remote", 0), fox = d.monster("Wattfox", 1);
        d.monster("Gemini Elf", 0);
        assertEquals(java.util.Set.of(remote.uid, fox.uid), java.util.Set.copyOf(d.offer(0, remote).orElseThrow().targetCandidates()));
        d.activate(0, remote, fox);
        d.settle();
        assertEquals("Genex Controller", now(d, fox).nameOverride());
        d.endTurn();
        assertNull(now(d, fox).nameOverride());
    }

    @Test
    void powercellBoostsOtherMonstersOfItsAttribute() {
        RealDuel d = main();
        CardInstance cell = d.monster("Genex Ally Powercell", 0), ctl = d.monster("Genex Controller", 0),
                worker = d.monster("Genex Worker", 0), foe = d.monster("Genex Controller", 1);
        assertEquals(1700, d.atk(cell));
        assertEquals(1900, d.atk(ctl));
        assertEquals(1200, d.atk(worker));
        assertEquals(1400, d.atk(foe));
    }

    @Test
    void changerChangesAnAttributeUntilTheEndPhase() {
        RealDuel d = main();
        CardInstance changer = d.monster("Genex Ally Changer", 0), elf = d.monster("Gemini Elf", 0);
        d.monster("Genex Ally Powercell", 0);
        assertEquals(1900, d.atk(elf));
        declare(d, 0, changer, "change", Attribute.DARK, elf);
        d.settle();
        assertEquals(2400, d.atk(elf));
        assertFalse(d.canUse(0, changer));
        d.endTurn();
        assertEquals(1900, d.atk(elf));
    }

    @Test
    void chemistrerChangesAGenexFromTheHandForGood() {
        RealDuel d = main();
        CardInstance chem = d.hand("Genex Ally Chemistrer", 0), ctl = d.monster("Genex Controller", 0), elf = d.monster("Gemini Elf", 0);
        assertEquals(List.of(ctl.uid), d.offer(0, chem).orElseThrow().targetCandidates());
        d.monster("Genex Ally Powercell", 0);
        declare(d, 0, chem, "change", Attribute.EARTH, ctl);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, chem));
        assertEquals(1400, d.atk(ctl), "n'est plus TÉNÈBRES");
        d.endTurn();
        assertEquals(1400, d.atk(ctl));
    }

    @Test
    void volcannonBurnsByTheDestroyedLevel() {
        RealDuel d = main();
        CardInstance can = d.monster("Genex Ally Volcannon", 0), furnace = d.monster("Genex Furnace", 0), elf = d.monster("Gemini Elf", 1);
        d.activate(0, can, elf);
        pickIfAsked(d, furnace);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, furnace));
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
        assertEquals(1600, damage(d, 1));
    }

    static void pickIfAsked(RealDuel d, CardInstance c) {
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, c);
    }

    @Test
    void volcannonNeedsAFireGenex() {
        RealDuel d = main();
        CardInstance can = d.monster("Genex Ally Volcannon", 0);
        d.monster("Genex Undine", 0);
        d.monster("Gemini Elf", 1);
        assertFalse(d.canUse(0, can));
    }

    @Test
    void solidDrawsTwoForAWaterGenex() {
        RealDuel d = main();
        CardInstance solid = d.monster("Genex Ally Solid", 0), undine = d.monster("Genex Undine", 0);
        d.activate(0, solid);
        pickIfAsked(d, undine);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, undine));
        assertEquals(2, d.handSize(0));
    }

    @Test
    void triarmWithAWindMaterialSendsARandomCard() {
        RealDuel d = main();
        CardInstance ctl = d.monster("Genex Controller", 0), worker = d.monster("Genex Worker", 0);
        CardInstance arm = synchro(d, "Genex Ally Triarm", ctl, worker);
        d.hand("Fissure", 0);
        CardInstance theirs = d.hand("Fissure", 1);
        assertTrue(d.offer(0, arm, "wind").isPresent());
        assertTrue(d.offer(0, arm, "water").isEmpty() && d.offer(0, arm, "dark").isEmpty());
        d.activate(0, arm, "wind");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        d.hand("Fissure", 0);
        d.hand("Fissure", 1);
        assertFalse(d.canUse(0, arm), "une fois par tour");
    }

    @Test
    void triarmWaterAndDarkEffects() {
        RealDuel d = main();
        CardInstance ctl = d.monster("Genex Controller", 0), undine = d.monster("Genex Undine", 0);
        CardInstance arm = synchro(d, "Genex Ally Triarm", ctl, undine);
        CardInstance set = d.setCard("Mirror Force", 1);
        d.hand("Fissure", 0);
        d.activate(0, arm, "water", set);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));

        RealDuel d2 = main();
        CardInstance c2 = d2.monster("Genex Controller", 0), dura = d2.monster("Genex Ally Duradark", 0);
        // Duradark est de Niveau 4 : avec Controller (3) il faut un Niveau 3
        CardInstance changer = d2.monster("Genex Ally Changer", 0);
        CardInstance arm2 = synchro(d2, "Genex Ally Triarm", c2, changer);
        CardInstance fox = d2.monster("Wattfox", 1);
        d2.hand("Fissure", 0);
        d2.activate(0, arm2, "dark", fox);
        d2.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d2, fox));
        assertEquals(1, d2.handSize(0), "pioche 1");
        assertNotNull(dura);
    }

    @Test
    void triarmUsesTheAttributeTheMaterialHadOnTheField() {
        RealDuel d = main();
        CardInstance ctl = d.monster("Genex Controller", 0), worker = d.monster("Genex Worker", 0),
                chem = d.hand("Genex Ally Chemistrer", 0);
        declare(d, 0, chem, "change", Attribute.WATER, worker);
        d.settle();
        CardInstance arm = synchro(d, "Genex Ally Triarm", ctl, worker);
        d.hand("Fissure", 0);
        d.setCard("Mirror Force", 1);
        d.hand("Fissure", 1);
        assertTrue(d.offer(0, arm, "water").isPresent());
        assertTrue(d.offer(0, arm, "wind").isEmpty());
    }

    @Test
    void birdmanReturnsAWindMonsterForABonusAndBanishesItself() {
        RealDuel d = main();
        CardInstance bird = d.hand("Genex Ally Birdman", 0), worker = d.monster("Genex Worker", 0);
        d.activate(0, bird);
        pickIfAsked(d, worker);
        d.passAll();
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, worker));
        assertEquals(1900, d.atk(bird));
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, bird));
    }

    @Test
    void birdmanNeedsAMonsterAndGetsNoBonusWithoutWind() {
        RealDuel d = main();
        CardInstance bird = d.hand("Genex Ally Birdman", 0);
        assertFalse(d.canUse(0, bird));
        CardInstance elf = d.monster("Gemini Elf", 0);
        d.activate(0, bird);
        pickIfAsked(d, elf);
        d.passAll();
        option(d, 0);
        d.settle();
        assertEquals(1400, d.atk(bird));
    }

    @Test
    void bellflameCountsAndBurnsWhenDestroyedByBattle() {
        RealDuel d = main();
        CardInstance bell = d.monster("Genex Ally Bellflame", 0), worker = d.monster("Genex Worker", 0),
                ball = d.grave("Fissure", 1);
        CardInstance smash = d.hand("Smashing Ground", 1), crow = d.hand("Soul Release", 0);
        d.e.state().moveCard(smash, ZoneType.DECK, 1, -1);
        d.activate(0, crow, ball);
        d.settle();
        assertEquals(1900, d.atk(bell), "2 compteurs pour un bannissement adverse");
        CardInstance fissure = d.hand("Creature Swap", 0);
        assertNotNull(fissure);
        CardInstance tribute = d.hand("Summoned Skull", 0);
        normal(d, 0, tribute, worker);
        d.settle();
        assertEquals(2000, d.atk(bell), "+1 pour mon monstre envoyé au Cimetière");
        CardInstance big = d.monster("Gemini Elf", 1);
        d.e.state().moveCard(big, ZoneType.MONSTER_ZONE, 1, 0);
        CardInstance wall = d.monster("Cyber Dragon", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(bell.uid, wall.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bell));
        assertEquals(900, damage(d, 1));
    }

    @Test
    void crusherDestroysWhenASameAttributeMonsterIsNormalSummoned() {
        RealDuel d = main();
        CardInstance crusher = d.monster("Genex Ally Crusher", 0), foe = d.monster("Gemini Elf", 1),
                ctl = d.hand("Genex Controller", 0);
        normal(d, 0, ctl);
        fire(d, crusher, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void crusherIgnoresOtherAttributes() {
        RealDuel d = main();
        d.monster("Genex Ally Crusher", 0);
        CardInstance foe = d.monster("Gemini Elf", 1), worker = d.hand("Genex Worker", 0);
        normal(d, 0, worker);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
    }

    @Test
    void relieverComesOutWhenYouNegateAnActivation() {
        RealDuel d = main();
        CardInstance reliever = d.hand("Genex Ally Reliever", 0), judgment = d.setCard("Solemn Judgment", 0);
        CardInstance pot = d.hand("Pot of Greed", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, pot);
        d.activate(0, judgment);
        fire(d, reliever);
        d.passAll();
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, reliever));
    }

    @Test
    void relieverIgnoresTheOpponentNegatingYou() {
        RealDuel d = main();
        CardInstance reliever = d.hand("Genex Ally Reliever", 0), judgment = d.setCard("Solemn Judgment", 1);
        CardInstance pot = d.hand("Pot of Greed", 0);
        d.activate(0, pot);
        d.passAll();
        if (d.canUse(1, judgment)) d.activate(1, judgment);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, reliever));
    }

    @Test
    void triforceEarthLocksSpellsDuringItsAttack() {
        RealDuel d = main();
        CardInstance ctl = d.monster("Genex Controller", 0), gaia = d.monster("Genex Turbine", 0);
        CardInstance force = synchro(d, "Genex Ally Triforce", ctl, gaia);
        CardInstance mirror = d.setCard("Mirror Force", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(force.uid, Action.DeclareAttack.DIRECT));
        d.assertNeverOffered(1, mirror);
        d.settle();
        assertEquals(2500, damage(d, 1));
    }

    @Test
    void triforceFireBurnsForTheVictimsAtk() {
        RealDuel d = main();
        CardInstance ctl = d.monster("Genex Controller", 0), magma = d.monster("R-Genex Magma", 0),
                changer = d.hand("Genex Ally Chemistrer", 0), neutron = d.monster("Genex Neutron", 0);
        declare(d, 0, changer, "change", Attribute.FIRE, neutron);
        d.settle();
        CardInstance force = synchro(d, "Genex Ally Triforce", ctl, neutron);
        CardInstance elf = d.monster("Gemini Elf", 1);
        hit(d, force, elf);
        assertEquals(600 + 1900, damage(d, 1));
        assertNotNull(magma);
    }

    @Test
    void triforceLightRevivesFaceDown() {
        RealDuel d = main();
        CardInstance ctl = d.monster("Genex Controller", 0), neutron = d.monster("Genex Neutron", 0);
        CardInstance planner = d.grave("Genex Power Planner", 0);
        CardInstance force = synchro(d, "Genex Ally Triforce", ctl, neutron);
        var offer = d.offer(0, force, "light").orElseThrow();
        assertTrue(offer.targetCandidates().contains(planner.uid));
        d.activate(0, force, "light", planner);
        d.settle();
        assertEquals(DOWN, now(d, planner).position());
        assertFalse(d.canUse(0, force));
    }
}
