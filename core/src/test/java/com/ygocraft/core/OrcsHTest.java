package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Order of Chaos, lot H, et les produits spéciaux du lot. */
class OrcsHTest {
    private static CardInstance x(RealDuel d, String name, int p) { return extra(d, name, p); }

    private static int level(RealDuel d, CardInstance c) { return d.e.effectiveLevel(now(d, c)); }

    private static Attribute attr(RealDuel d, CardInstance c) {
        return d.e.viewFor(0).cards().stream().filter(v -> v.uid() == c.uid).findFirst().orElseThrow().attribute();
    }

    /** Attaque puis règle tout le combat. */
    private static void fight(RealDuel d, CardInstance a, CardInstance t) {
        attack(d, a, t);
        d.settle();
    }

    private static CardInstance xyzWith(RealDuel d, String name, String material) {
        CardInstance u = x(d, name, 0);
        d.ok(0, new Action.ProcedureSummon(u.uid, List.of(d.monster(material, 0).uid, d.monster(material, 0).uid), Action.ANY_ZONE));
        d.ok(0, new Action.Select(List.of(0)));
        return u;
    }

    @Test
    void vampiricKoalaGainsTheBattleDamageItDealtToAMonsterFightOnly() {
        RealDuel d = turn(3);
        CardInstance koala = d.monster("Vampiric Koala", 0), foe = d.monster("Beaver Warrior", 1);
        fight(d, koala, foe);
        assertEquals(8000 - 600, d.lp(1));
        assertEquals(8000 + 600, d.lp(0));
        RealDuel direct = turn(3);
        CardInstance k = direct.monster("Vampiric Koala", 0);
        fight(direct, k, null);
        assertEquals(8000, direct.lp(0), "attaque directe : rien");
    }

    @Test
    void koaloKoalaIsFusedAndSendsABeastToDestroy() {
        RealDuel d = turn(3);
        CardInstance koalo = d.summonedMonster("Koalo-Koala", 0), foe = d.monster("Beaver Warrior", 1), own = d.monster("Beaver Warrior", 0);
        emptyHand(d, 0);
        assertFalse(d.canUse(0, koalo), "aucune Bête en main");
        CardInstance beast = d.hand("Sea Koala", 0);
        d.activate(0, koalo, foe);
        d.passThenPick(beast);
        assertEquals(ZoneType.GRAVEYARD, zone(d, beast));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, own));
    }

    @Test
    void koaloKoalaMaterialsAreUnderstood() {
        assertTrue(com.ygocraft.engine.summon.MaterialRules.fusion(RealDuel.card("Koalo-Koala"),
                List.of(RealDuel.card("Sea Koala"), RealDuel.card("Tree Otter"))));
        assertTrue(com.ygocraft.engine.summon.MaterialRules.fusion(RealDuel.card("Meteor Black Dragon"),
                List.of(RealDuel.card("Red-Eyes Black Dragon"), RealDuel.card("Meteor Dragon"))));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.fusion(RealDuel.card("Meteor Black Dragon"),
                List.of(RealDuel.card("Red-Eyes Black Dragon"), RealDuel.card("Beaver Warrior"))));
    }

    @Test
    void darkFlattopRevivesAReactorOnceAndLaunchesAMachineWhenDestroyed() {
        RealDuel d = turn(3);
        CardInstance top = d.summonedMonster("Dark Flattop", 0);
        CardInstance reactor = d.grave("Summon Reactor SK", 0), other = d.grave("Beaver Warrior", 0);
        emptyHand(d, 0);
        CardInstance machine = d.hand("Gradius", 0);
        assertFalse(d.offer(0, top).orElseThrow().targetCandidates().contains(other.uid));
        d.activate(0, top, reactor);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, reactor));
        d.grave("Trap Reactor Y FI", 0);
        assertFalse(d.canUse(0, top), "une fois par tour");
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, top);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, machine));
    }

    @Test
    void invokerDetachesToCallAnEarthWarriorThatDiesAtTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance inv = xyzWith(d, "M-X-Saber Invoker", "Genex Controller");
        d.settle();
        CardInstance saber = d.deck("Celtic Guardian", 0);
        d.activate(0, inv);
        pick(d, now(d, inv).overlayUnits().getFirst());
        pick(d, saber);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, saber));
        assertFalse(now(d, saber).position().isAttack());
        assertEquals(1, now(d, inv).overlayUnits().size());
        assertFalse(d.canUse(0, inv), "une fois par tour");
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, saber));
    }

    @Test
    void catapultWarriorThrowsAJunkMonsterForItsOriginalAttack() {
        RealDuel d = turn(3);
        CardInstance cat = d.summonedMonster("Catapult Warrior", 0);
        assertFalse(d.canUse(0, cat), "pas de Junk");
        CardInstance junk = d.summonedMonster("Junk Warrior", 0);
        d.e.state().card(junk.uid);
        d.activate(0, cat);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, junk));
        assertEquals(8000 - 2300, d.lp(1));
        assertFalse(d.canUse(0, cat));
    }

    @Test
    void souzaGainsOneOfTwoEffectsByTributingAnotherXSaber() {
        RealDuel d = turn(3);
        CardInstance souza = d.summonedMonster("X-Saber Souza", 0);
        assertFalse(d.canUse(0, souza), "aucun autre X-Saber");
        CardInstance food = d.monster("X-Saber Anu Piranha", 0), big = d.monster("Gene-Warped Warwolf", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance giant = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, souza);
        pick(d, food);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, food));
        fight(d, souza, giant);
        assertEquals(ZoneType.GRAVEYARD, zone(d, giant), "détruit au début de la Damage Step, même plus fort");
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
    }

    @Test
    void souzaTrapShield() {
        RealDuel d = turn(3);
        CardInstance souza = d.summonedMonster("X-Saber Souza", 0), food = d.monster("X-Saber Anu Piranha", 0);
        CardInstance force = d.setCard("Mirror Force", 1);
        d.activate(0, souza);
        pick(d, food);
        option(d, 1);
        d.settle();
        attack(d, souza, null);
        d.windowFor(1);
        d.activate(1, force);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, souza));
    }

    @Test
    void junkForwardComesFromTheHandOnlyWithoutMonsters() {
        RealDuel d = turn(3);
        CardInstance junk = d.hand("Junk Forward", 0);
        d.monster("Beaver Warrior", 1);
        procedure(d, 0, junk);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, junk));
        CardInstance second = d.hand("Junk Forward", 0);
        assertFalse(tryProcedure(d, 0, second));
    }

    @Test
    void quasarNeedsSynchroMaterialsAndAttacksTwiceThenLeavesShootingStar() {
        RealDuel d = turn(3);
        CardInstance tuner = d.summonedMonster("Formula Synchron", 0), a = d.summonedMonster("Junk Warrior", 0), b = d.summonedMonster("Junk Warrior", 0);
        CardInstance quasar = x(d, "Shooting Quasar Dragon", 0), star = x(d, "Shooting Star Dragon", 0);
        d.synchro(0, quasar, tuner, a, b);
        d.settle();
        CardInstance first = d.monster("Beaver Warrior", 1), second = d.monster("Beaver Warrior", 1), third = d.monster("Beaver Warrior", 1);
        fight(d, quasar, first);
        fight(d, quasar, second);
        assertEquals(ZoneType.GRAVEYARD, zone(d, second));
        assertFalse(d.submit(0, new Action.DeclareAttack(quasar.uid, third.uid)).accepted(), "2 non-Syntoniseurs : 2 attaques");
        d.endTurn();
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.windowFor(0);
        d.activate(0, quasar);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, quasar), "l'activation est annulée");
        assertEquals(ZoneType.GRAVEYARD, zone(d, hole));
        CardInstance again = d.hand("Fissure", 1);
        d.activate(1, again);
        d.passAll();
        fire(d, quasar);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, star));
    }

    @Test
    void quasarCannotBeSummonedByAnotherWay() {
        RealDuel d = turn(3);
        CardInstance quasar = d.grave("Shooting Quasar Dragon", 0), reborn = d.hand("Monster Reborn", 0);
        d.grave("Beaver Warrior", 0);
        assertFalse(d.offer(0, reborn).orElseThrow().targetCandidates().contains(quasar.uid));
    }

    @Test
    void darkDivinerShrinksAStrongerTargetSurvivesAndMills() {
        RealDuel d = turn(3);
        CardInstance div = d.summonedMonster("Dark Diviner", 0), big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, div, big);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, div), "indestructible au combat");
        assertEquals(ZoneType.GRAVEYARD, zone(d, big), "ramené à 2000 : détruit, sans dommages");
        assertEquals(8000, d.lp(0));
        RealDuel keep = turn(3);
        CardInstance small = keep.summonedMonster("Dark Diviner", 0), wall = keep.monster("Blue-Eyes White Dragon", 1);
        attack(keep, small, wall);
        keep.settle();
        RealDuel m = turn(3);
        CardInstance div2 = m.summonedMonster("Dark Diviner", 0), weak = m.monster("Beaver Warrior", 1);
        int deck = m.e.state().player(1).deck().size();
        fight(m, div2, weak);
        assertEquals(deck - 3, m.e.state().player(1).deck().size());
    }

    @Test
    void dharcComesFromHandOrDeckSearchesAndPierces() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance dharc = d.hand("Familiar-Possessed - Dharc", 0), charmer = d.monster("Dharc the Dark Charmer", 0),
                dark = d.monster("Mad Dog of Darkness", 0), elf = d.deck("Mystical Elf", 0);
        d.ok(0, new Action.ProcedureSummon(dharc.uid, List.of(charmer.uid, dark.uid), Action.ANY_ZONE));
        fire(d, dharc);
        d.passThenPick(elf);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dharc));
        assertEquals(ZoneType.HAND, zone(d, elf));
        assertEquals(ZoneType.GRAVEYARD, zone(d, charmer));
        CardInstance wall = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        fight(d, dharc, wall);
        assertEquals(8000 - 350, d.lp(1), "perçant");
        RealDuel no = turn(3);
        CardInstance dh = no.hand("Familiar-Possessed - Dharc", 0);
        assertFalse(tryProcedure(no, 0, dh, no.monster("Mad Dog of Darkness", 0), no.monster("Beaver Warrior", 0)));
    }

    @Test
    void lightpulsarFromHandFromGraveyardAndItsLegacy() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance pulsar = d.hand("Lightpulsar Dragon", 0), l = d.grave("Mystical Elf", 0), k = d.grave("Mad Dog of Darkness", 0),
                heavy = d.grave("Tri-Horned Dragon", 0);
        procedure(d, 0, pulsar, l, k);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pulsar));
        assertEquals(ZoneType.BANISHED, zone(d, l));
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, pulsar, heavy);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, heavy));
        CardInstance light = d.hand("Mystical Elf", 0), darkness = d.hand("Mad Dog of Darkness", 0);
        CardInstance buried = d.e.state().card(pulsar.uid);
        d.activate(0, buried);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, buried));
        assertEquals(ZoneType.GRAVEYARD, zone(d, light));
    }

    @Test
    void drivenDaredevilBeatsAStrongerAttacker() {
        RealDuel d = turn(4);
        CardInstance devil = d.summonedMonster("Driven Daredevil", 0), big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, big, devil);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, devil), "indestructible face à plus fort");
        assertEquals(ZoneType.GRAVEYARD, zone(d, big));
        assertEquals(8000 - 600, d.lp(0));
    }

    @Test
    void greatPoseidonBeetleAttacksTheSameMonsterTwiceMoreAtMost() {
        RealDuel d = turn(3);
        CardInstance beetle = d.monster("Great Poseidon Beetle", 0), tough = d.summonedMonster("Dark Diviner", 1),
                other = d.monster("Beaver Warrior", 1);
        attack(d, beetle, tough);
        fire(d, beetle);
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(beetle.uid, other.uid)).accepted(), "la même cible seulement");
        d.ok(0, new Action.DeclareAttack(beetle.uid, tough.uid));
        fire(d, beetle);
        d.settle();
        d.ok(0, new Action.DeclareAttack(beetle.uid, tough.uid));
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(beetle.uid, tough.uid)).accepted(), "2 fois par tour");
        assertEquals(8000 - 3 * 500, d.lp(1));
    }

    @Test
    void fullForceStrikeProtectsAndDestroys() {
        RealDuel d = turn(3);
        CardInstance small = d.monster("Beaver Warrior", 0), big = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance strike = d.hand("Full-Force Strike", 0);
        d.activate(0, strike, small);
        d.settle();
        fight(d, small, big);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
        assertEquals(ZoneType.GRAVEYARD, zone(d, big));
        assertEquals(8000, d.lp(0));
        assertEquals(8000, d.lp(1));
    }

    @Test
    void xyzReflectNegatesTargetingAnXyzAndBurns() {
        RealDuel d = turn(3);
        CardInstance utopia = xyzWith(d, "Number 39: Utopia", "Gene-Warped Warwolf");
        d.settle();
        CardInstance reflect = d.setCard("Xyz Reflect", 0), typhoon = d.hand("Book of Moon", 1);
        d.endTurn();
        d.activate(1, typhoon, utopia);
        d.windowFor(0);
        d.activate(0, reflect);
        d.settle();
        assertTrue(now(d, utopia).isFaceUp());
        assertEquals(ZoneType.GRAVEYARD, zone(d, typhoon));
        assertEquals(8000 - 800, d.lp(1));
    }

    @Test
    void xyzReflectIsNotOfferedForAnotherTarget() {
        RealDuel d = turn(3);
        CardInstance plain = d.monster("Beaver Warrior", 0), reflect = d.setCard("Xyz Reflect", 0), moon = d.hand("Book of Moon", 1);
        d.endTurn();
        d.activate(1, moon, plain);
        d.windowFor(0);
        assertFalse(d.canUse(0, reflect));
    }

    @Test
    void darklonRaisesLevelsAndTurnsEveryoneDarkUntilTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance elf = d.monster("Mystical Elf", 0), darklon = d.hand("Darklon", 0);
        normal(d, 0, darklon);
        fire(d, darklon);
        d.settle();
        assertEquals(5, level(d, elf));
        assertEquals(2, level(d, darklon));
        assertEquals(Attribute.DARK, attr(d, elf));
        d.endTurn();
        assertEquals(4, level(d, elf));
        assertEquals(Attribute.LIGHT, attr(d, elf));
    }

    @Test
    void sweetCornPopsAMaizeTokenOnlyInMainPhase2() {
        RealDuel d = turn(3);
        CardInstance corn = d.monster("Sweet Corn", 0);
        assertFalse(d.canUse(0, corn), "pas en Main Phase 1");
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, corn);
        d.settle();
        assertNotNull(d.onField(0, "Maize Token"));
        assertEquals(7500, d.lp(0));
        assertFalse(d.canUse(0, corn));
    }

    @Test
    void splashCaptureTakesAFreshXyz() {
        RealDuel d = turn(3);
        CardInstance capture = d.setCard("Splash Capture", 1);
        CardInstance f1 = d.grave("Great White", 1), f2 = d.grave("Amphibian Beast", 1);
        CardInstance utopia = x(d, "Number 39: Utopia", 0);
        d.ok(0, new Action.ProcedureSummon(utopia.uid,
                List.of(d.monster("Gene-Warped Warwolf", 0).uid, d.monster("Gene-Warped Warwolf", 0).uid), Action.ANY_ZONE));
        d.ok(0, new Action.Select(List.of(0)));
        d.windowFor(1);
        d.activate(1, capture, utopia);
        d.passThenPick(f1, f2);
        d.settle();
        assertEquals(1, now(d, utopia).controller());
        assertEquals(ZoneType.BANISHED, zone(d, f1));
    }

    @Test
    void splashCaptureNeedsAnXyzSummonAndTwoFish() {
        RealDuel d = turn(3);
        CardInstance capture = d.setCard("Splash Capture", 1);
        d.grave("Great White", 1);
        CardInstance utopia = x(d, "Number 39: Utopia", 0);
        d.ok(0, new Action.ProcedureSummon(utopia.uid,
                List.of(d.monster("Gene-Warped Warwolf", 0).uid, d.monster("Gene-Warped Warwolf", 0).uid), Action.ANY_ZONE));
        d.ok(0, new Action.Select(List.of(0)));
        d.assertNeverOffered(1, capture);
    }

    @Test
    void junkForwardStillWorksWithOnlyOpponentMonsters() {
        RealDuel d = turn(3);
        CardInstance junk = d.hand("Junk Forward", 0);
        d.monster("Beaver Warrior", 0);
        assertFalse(tryProcedure(d, 0, junk));
    }

    @Test
    void darkFlattopReturnedToTheGraveyardWithoutDestructionDoesNotLaunch() {
        RealDuel d = turn(3);
        CardInstance top = d.summonedMonster("Dark Flattop", 0);
        d.hand("Gradius", 0);
        CardInstance moon = d.hand("Book of Moon", 0);
        d.activate(0, moon, top);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, top));
    }

    @Test
    void dharcIsChosenFromTheDeckThroughTheCharmersButton() {
        RealDuel d = turn(3);
        CardInstance dharc = d.deck("Familiar-Possessed - Dharc", 0), charmer = d.monster("Dharc the Dark Charmer", 0),
                dark = d.monster("Mad Dog of Darkness", 0);
        d.ok(0, new Action.ProcedureSummon(Action.ProcedureSummon.FROM_DECK, List.of(), Action.ANY_ZONE));
        pick(d, dharc);
        pick(d, charmer, dark);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dharc));
    }
}
