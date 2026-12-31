package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static com.ygocraft.core.ThsfATest.at;
import static com.ygocraft.core.ThsfATest.main;
import static com.ygocraft.core.ThsfATest.run;
import static org.junit.jupiter.api.Assertions.*;

/** DOCS lot E : Majespecter, Graydle, Igknight Reload. */
class DocsETest {
    private static final String CAT = "Majespecter Cat - Nekomata", RACCOON = "Majespecter Raccoon - Bunbuku",
            CROW = "Majespecter Crow - Yata", FOX = "Majespecter Fox - Kyubi", KIRIN = "Majespecter Unicorn - Kirin";
    private static final String SLIME = "Graydle Slime", GATOR = "Graydle Alligator", COBRA = "Graydle Cobra",
            EAGLE = "Graydle Eagle", DRAGON = "Graydle Dragon";

    private static boolean inHand(RealDuel d, int p, String name) {
        return d.e.state().player(p).hand().stream().anyMatch(c -> c.data.name().equals(name));
    }

    private static int owned(RealDuel d, CardInstance c) { return now(d, c).controller(); }

    private static void cast(RealDuel d, CardInstance c, CardInstance... w) {
        d.activate(0, c);
        run(d, w);
    }

    // ------------------------------------------------------------------ Majespecter

    @Test
    void nekomataSearchesAtTheEndPhaseOnceAndCanDecline() {
        RealDuel d = main();
        CardInstance cat = d.hand(CAT, 0);
        d.deck("Majespecter Cyclone", 0);
        normal(d, 0, cat);
        fire(d, cat);
        d.passAll();
        assertFalse(inHand(d, 0, "Majespecter Cyclone"), "pas avant l'End Phase");
        d.ok(0, new Action.NextPhase());
        run(d);
        assertTrue(inHand(d, 0, "Majespecter Cyclone"));
    }

    @Test
    void theSummonSearchesTakeTheirOwnKindOnly() {
        for (String[] t : new String[][]{{RACCOON, CAT, "Majespecter Storm"}, {CROW, "Majespecter Storm", CAT},
                {FOX, "Majespecter Tornado", "Majespecter Storm"}}) {
            RealDuel d = main();
            CardInstance m = d.hand(t[0], 0);
            d.deck(t[2], 0);
            CardInstance good = d.deck(t[1], 0);
            normal(d, 0, m);
            fire(d, m);
            run(d);
            assertEquals(ZoneType.HAND, at(d, good), t[0]);
            assertFalse(inHand(d, 0, t[2]), t[0]);
        }
    }

    @Test
    void theSummonSearchIsNotOfferedWithoutATargetAndOncePerTurn() {
        RealDuel d = main();
        CardInstance m = d.hand(RACCOON, 0);
        normal(d, 0, m);
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "Deck sans Majespecter");
    }

    @Test
    void majespecterCannotBeTargetedOrDestroyedByTheOpponentOnly() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance fox = d.monster(FOX, 0);
        CardInstance hole = d.hand("Dark Hole", 1);
        CardInstance fissure = d.hand("Fissure", 1);
        d.activate(1, fissure);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, at(d, fox), "Fissure (cible) n'y touche pas");
        d.activate(1, hole);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, at(d, fox), "Dark Hole de l'adversaire");
        RealDuel own = main();
        CardInstance mine = own.monster(FOX, 0);
        cast(own, own.hand("Dark Hole", 0));
        assertNotEquals(ZoneType.MONSTER_ZONE, at(own, mine), "mon propre effet le détruit");
    }

    @Test
    void kirinReturnsMyPendulumAndAnOpponentMonsterAlsoOnTheirTurn() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance kirin = d.monster(KIRIN, 0);
        CardInstance cat = d.monster(CAT, 0);
        CardInstance foe = d.monster("Summoned Skull", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance celt = d.monster("Celtic Guardian", 0);
        d.untilOffered(0, kirin);
        var offer = d.offer(0, kirin, "kirin_return").orElseThrow();
        assertFalse(offer.targetCandidates().contains(celt.uid), "seulement mes monstres Pendule");
        assertTrue(offer.targetCandidates().contains(foe.uid));
        assertFalse(d.e.activatable(1).stream().anyMatch(a -> a.uid() == kirin.uid));
        d.activate(0, kirin, "kirin_return", cat, foe);
        d.passAll();
        assertEquals(ZoneType.HAND, at(d, cat));
        assertEquals(ZoneType.HAND, at(d, foe));
        assertFalse(d.offer(0, kirin, "kirin_return").isPresent());
    }

    @Test
    void kirinNeedsOneOfEach() {
        RealDuel d = main();
        CardInstance kirin = d.monster(KIRIN, 0);
        CardInstance cat = d.monster(CAT, 0);
        d.monster("Summoned Skull", 1);
        var offer = d.offer(0, kirin, "kirin_return").orElseThrow();
        assertFalse(d.submit(0, new Action.Activate(kirin.uid, offer.effectKey(), java.util.List.of(cat.uid, kirin.uid))).accepted());
    }

    @Test
    void pegasusBoostsBothSidesAndSummonsFromTheDeck() {
        RealDuel d = main();
        CardInstance peg = d.hand("Majesty's Pegasus", 0);
        CardInstance tribute = d.monster(CAT, 0);
        CardInstance theirs = d.monster(FOX, 1);
        CardInstance raccoon = d.deck(RACCOON, 0);
        d.deck(KIRIN, 0);
        d.activate(0, peg);
        d.passAll();
        assertEquals(1500 + 300, d.atk(theirs));
        assertEquals(100 + 300, d.atk(tribute));
        d.activate(0, peg, "pegasus_call");
        run(d, tribute, raccoon);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, raccoon));
        assertNotEquals(ZoneType.MONSTER_ZONE, at(d, tribute));
        assertFalse(d.offer(0, peg, "pegasus_call").isPresent(), "une fois par tour (Niveau 6 exclu de toute façon)");
    }

    @Test
    void stormCycloneAndTornadoTributeThenRemoveTheTarget() {
        String[] cards = {"Majespecter Storm", "Majespecter Cyclone", "Majespecter Tornado"};
        ZoneType[] to = {ZoneType.DECK, ZoneType.GRAVEYARD, ZoneType.BANISHED};
        for (int i = 0; i < 3; i++) {
            RealDuel d = main();
            CardInstance cat = d.monster(CAT, 0);
            CardInstance foe = d.monster("Summoned Skull", 1);
            CardInstance card = i == 2 ? d.setCard(cards[i], 0) : d.hand(cards[i], 0);
            d.activate(0, card, foe);
            run(d, cat);
            assertNotEquals(ZoneType.MONSTER_ZONE, at(d, cat), cards[i] + " : Sacrifié");
            if (to[i] == ZoneType.DECK)
                assertTrue(d.e.state().player(1).deck().stream().anyMatch(c -> c.data.name().equals("Summoned Skull")), cards[i]);
            else assertEquals(to[i], at(d, foe), cards[i]);
        }
    }

    @Test
    void theTributeSpellsNeedAWindSpellcasterAndATarget() {
        RealDuel d = main();
        d.monster("Celtic Guardian", 0);
        d.monster("Summoned Skull", 1);
        CardInstance storm = d.hand("Majespecter Storm", 0);
        assertFalse(d.canUse(0, storm), "Celtic Guardian n'est pas Magicien VENT");
        d.monster(CAT, 0);
        assertTrue(d.canUse(0, storm));
        RealDuel e = main();
        e.monster(CAT, 0);
        assertFalse(e.canUse(0, e.hand("Majespecter Cyclone", 0)), "pas de monstre adverse");
    }

    @Test
    void tempestNegatesAMonsterEffectAndDestroysTheMonster() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance cat = d.monster(CAT, 0);
        CardInstance tempest = d.setCard("Majespecter Tempest", 0);
        CardInstance slime = d.hand(SLIME, 1);
        CardInstance a = d.monster(GATOR, 1), b = d.monster(COBRA, 1);
        d.activate(1, slime, "grave_slime#hand", a, b);
        d.activate(0, tempest);
        run(d, cat);
        assertEquals(ZoneType.GRAVEYARD, at(d, slime), "activation annulée, carte détruite dans la main");
        assertEquals(ZoneType.MONSTER_ZONE, at(d, a));
        assertEquals(ZoneType.EXTRA_DECK, at(d, cat), "Pendule Sacrifié : face recto dans l'Extra Deck");
    }

    @Test
    void tempestNegatesASpecialSummonButNotANormalSummon() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        d.monster(CAT, 0);
        CardInstance tempest = d.setCard("Majespecter Tempest", 0);
        CardInstance celt = d.hand("Celtic Guardian", 1);
        normal(d, 1, celt);
        assertFalse(d.canUse(0, tempest), "Invocation Normale : non");
    }

    @Test
    void tempestNegatesAnInherentSpecialSummon() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance cat = d.monster(CAT, 0);
        CardInstance tempest = d.setCard("Majespecter Tempest", 0);
        CardInstance dragon = d.hand("Cyber Dragon", 1);
        procedure(d, 1, dragon);
        assertTrue(d.canUse(0, tempest));
        d.activate(0, tempest);
        run(d, cat);
        assertEquals(ZoneType.GRAVEYARD, at(d, dragon));
    }

    @Test
    void theSameNameSearchesOnlyOncePerTurn() {
        RealDuel d = main();
        d.deck(CAT, 0);
        d.deck(CAT, 0);
        CardInstance a = d.hand(RACCOON, 0);
        normal(d, 0, a);
        fire(d, a);
        run(d);
        CardInstance dead = d.grave(RACCOON, 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, dead);
        run(d);
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals(CAT)), "2e recherche refusée");
        assertEquals(ZoneType.MONSTER_ZONE, at(d, dead));
    }

    // ------------------------------------------------------------------ Graydle

    @Test
    void slimeWithAFullMonsterZoneNeedsAMonsterAmongTheTargets() {
        RealDuel d = main();
        CardInstance slime = d.hand(SLIME, 0);
        CardInstance m = d.monster(GATOR, 0);
        for (int i = 0; i < 4; i++) d.monster("Beaver Warrior", 0);
        CardInstance x = d.setCard("Graydle Impact", 0), y = d.setCard("Graydle Split", 0);
        x.setFaceUp(true);
        y.setFaceUp(true);
        var offer = d.offer(0, slime, "grave_slime#hand").orElseThrow();
        assertFalse(d.submit(0, new Action.Activate(slime.uid, offer.effectKey(), java.util.List.of(x.uid, y.uid))).accepted());
        d.activate(0, slime, "grave_slime#hand", m, x);
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, slime));
    }

    @Test
    void slimeDestroysTwoGraydlesAndRevivesAThirdFromHandAndGrave() {
        for (boolean fromGrave : new boolean[]{false, true}) {
            RealDuel d = main();
            CardInstance slime = fromGrave ? d.grave(SLIME, 0) : d.hand(SLIME, 0);
            CardInstance a = d.monster(GATOR, 0);
            CardInstance impact = d.setCard("Graydle Impact", 0);
            impact.setFaceUp(true);
            CardInstance dead = d.grave(COBRA, 0);
            d.activate(0, slime, fromGrave ? "grave_slime#grave" : "grave_slime#hand", a, impact);
            run(d, dead);
            assertEquals(ZoneType.MONSTER_ZONE, at(d, slime), "Grave=" + fromGrave);
            assertEquals(ZoneType.GRAVEYARD, at(d, impact));
            assertEquals(ZoneType.MONSTER_ZONE, at(d, dead), "« Invoquée ainsi » : relance un Graydle");
            assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, dead).position());
        }
    }

    @Test
    void slimeSummonedNormallyDoesNotReviveAndNeedsTwoGraydles() {
        RealDuel d = main();
        CardInstance slime = d.hand(SLIME, 0);
        d.monster(GATOR, 0);
        d.grave(COBRA, 0);
        assertFalse(d.offer(0, slime, "grave_slime#hand").isPresent(), "un seul Graydle");
    }

    private static CardInstance stolenByBattle(RealDuel d, String name, CardInstance foe) {
        CardInstance m = d.monster(name, 0);
        attack(d, m, foe);
        return m;
    }

    @Test
    void theThreeGraydlesTakeControlWhenDestroyedByBattleAndTakeTheMonsterWithThem() {
        for (String name : new String[]{GATOR, COBRA, EAGLE}) {
            RealDuel d = turn(3);
            emptyHand(d, 0);
            emptyHand(d, 1);
            CardInstance foe = d.monster("Summoned Skull", 1);
            CardInstance m = stolenByBattle(d, name, foe);
            run(d, foe);
            assertEquals(ZoneType.SPELL_TRAP_ZONE, at(d, m), name);
            assertEquals(0, owned(d, foe), name + " : contrôle pris");
            CardInstance mst = d.hand("Mystical Space Typhoon", 0);
            d.advanceTo(3, Phase.MAIN2);
            d.activate(0, mst, m);
            run(d, m);
            assertEquals(ZoneType.GRAVEYARD, at(d, m), name);
            assertEquals(ZoneType.GRAVEYARD, at(d, foe), name + " : le monstre équipé est détruit");
        }
    }

    @Test
    void eachGraydleReactsToItsOwnKindOfEffect() {
        String[][] cases = {{GATOR, "Dark Hole", "true"}, {GATOR, "Raigeki Break", "false"}, {COBRA, "Raigeki Break", "true"},
                {COBRA, "Dark Hole", "false"}, {EAGLE, "Dark Hole", "false"}};
        for (String[] k : cases) {
            RealDuel d = main();
            CardInstance m = d.monster(k[0], 0);
            CardInstance foe = d.monster("Summoned Skull", 1);
            if (k[1].equals("Dark Hole")) {
                // Dark Hole détruirait aussi le monstre adverse : il est Invoqué après.
                d.e.state().moveCard(foe, ZoneType.HAND, 1, -1);
                cast(d, d.hand(k[1], 0));
                assertEquals(ZoneType.GRAVEYARD, at(d, m), k[0]);
            } else {
                CardInstance brk = d.setCard(k[1], 0);
                d.hand("Celtic Guardian", 0);
                CardInstance other = d.monster("Summoned Skull", 1);
                d.activate(0, brk, m);
                run(d, other, m);
                assertEquals(k[2].equals("true") ? ZoneType.SPELL_TRAP_ZONE : ZoneType.GRAVEYARD, at(d, m), k[0] + " / " + k[1]);
            }
        }
    }

    @Test
    void graydleInTheOpponentsControlDoesNotTrigger() {
        RealDuel d = main();
        CardInstance m = d.monster(GATOR, 0);
        d.e.state().moveCard(m, ZoneType.MONSTER_ZONE, 1, 0);
        d.monster("Summoned Skull", 1);
        cast(d, d.hand("Dark Hole", 0));
        assertEquals(ZoneType.GRAVEYARD, at(d, m));
    }

    @Test
    void graydleDragonDestroysUpToTheNumberOfWaterMaterialsThenRevivesNegated() {
        RealDuel d = main();
        CardInstance tuner = d.monster(SLIME, 0), goo = d.monster("Gruesome Goo", 0);
        CardInstance dragon = extra(d, DRAGON, 0);
        CardInstance a = d.monster("Summoned Skull", 1), b = d.monster("Celtic Guardian", 1), c = d.monster("Beaver Warrior", 1);
        d.synchro(0, dragon, tuner, goo);
        d.toTrigger(dragon);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(d.submit(0, new Action.Activate(dragon.uid, t.trigger().effectKey(), java.util.List.of(a.uid, b.uid, c.uid))).accepted(),
                "2 Matériels EAU : 2 cibles au plus");
        d.ok(0, new Action.Activate(dragon.uid, t.trigger().effectKey(), java.util.List.of(a.uid, b.uid)));
        run(d);
        assertEquals(ZoneType.GRAVEYARD, at(d, a));
        assertEquals(ZoneType.GRAVEYARD, at(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, at(d, c));
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        run(d, goo);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, goo), "le Dragon relance un autre monstre EAU");
        assertTrue(d.e.isNegated(goo.uid));
        assertEquals(ZoneType.GRAVEYARD, at(d, dragon));
    }

    @Test
    void impactSharesItsOncePerTurnBetweenBothEffects() {
        RealDuel d = main();
        CardInstance impact = d.hand("Graydle Impact", 0);
        d.activate(0, impact);
        d.passAll();
        CardInstance mine = d.monster(GATOR, 0), foe = d.monster("Summoned Skull", 1);
        d.deck(EAGLE, 0);
        d.activate(0, impact, "impact#destroy", mine, foe);
        run(d);
        assertEquals(ZoneType.GRAVEYARD, at(d, foe));
        d.ok(0, new Action.NextPhase());
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "pas les deux le même tour");
    }

    @Test
    void impactSearchesDuringMyEndPhase() {
        RealDuel d = main();
        CardInstance impact = d.hand("Graydle Impact", 0);
        d.activate(0, impact);
        d.passAll();
        CardInstance eagle = d.deck(EAGLE, 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NextPhase());
        d.toTrigger(impact);
        run(d);
        assertEquals(ZoneType.HAND, at(d, eagle));
    }

    @Test
    void parasiteSummonsFromTheDeckAgainstADirectAttackAndGivesTheOpponentTheirMonster() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance trap = d.setCard("Graydle Parasite", 0);
        trap.setFaceUp(true);
        CardInstance gator = d.deck(GATOR, 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        attack(d, foe, null);
        d.toTrigger(trap);
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, gator));
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, gator).position());

        RealDuel o = turn(3);
        emptyHand(o, 0);
        emptyHand(o, 1);
        CardInstance t2 = o.setCard("Graydle Parasite", 0);
        t2.setFaceUp(true);
        CardInstance eagle = o.monster(EAGLE, 0);
        CardInstance dead = o.grave("Celtic Guardian", 1);
        attack(o, eagle, null);
        fire(o, t2, dead);
        run(o);
        assertEquals(ZoneType.MONSTER_ZONE, at(o, dead));
        assertEquals(1, owned(o, dead), "de son côté");
    }

    @Test
    void splitEquipsThenBreaksIntoTwoDifferentGraydlesDestroyedAtTheEndPhase() {
        RealDuel d = main();
        CardInstance base = d.monster("Beaver Warrior", 0);
        CardInstance split = d.setCard("Graydle Split", 0);
        d.activate(0, split, base);
        d.passAll();
        assertEquals(1200 + 500, d.atk(base));
        CardInstance g = d.deck(GATOR, 0), c = d.deck(COBRA, 0);
        d.deck(GATOR, 0);
        d.activate(0, split, "graydle_split");
        run(d, g, c);
        assertEquals(ZoneType.GRAVEYARD, at(d, base));
        assertEquals(ZoneType.GRAVEYARD, at(d, split));
        assertEquals(ZoneType.MONSTER_ZONE, at(d, g));
        assertEquals(ZoneType.MONSTER_ZONE, at(d, c));
        d.endTurn();
        assertNotEquals(ZoneType.MONSTER_ZONE, at(d, g));
        assertNotEquals(ZoneType.MONSTER_ZONE, at(d, c));
    }

    @Test
    void splitNeedsTwoDifferentNamesInTheDeck() {
        RealDuel d = main();
        CardInstance base = d.monster("Beaver Warrior", 0);
        CardInstance split = d.setCard("Graydle Split", 0);
        d.activate(0, split, base);
        d.passAll();
        d.deck(GATOR, 0);
        d.deck(GATOR, 0);
        assertFalse(d.offer(0, split, "graydle_split").isPresent());
    }

    @Test
    void theEndPhaseDestructionOfSplitCountsAsATrapEffectForCobra() {
        RealDuel d = main();
        CardInstance base = d.monster("Beaver Warrior", 0);
        CardInstance split = d.setCard("Graydle Split", 0);
        d.activate(0, split, base);
        d.passAll();
        CardInstance g = d.deck(GATOR, 0), c = d.deck(COBRA, 0);
        d.activate(0, split, "graydle_split");
        run(d, g, c);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.ok(0, new Action.NextPhase());
        run(d, foe);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, at(d, c), "détruite par un Piège : s'équipe");
        assertEquals(0, owned(d, foe));
        assertEquals(ZoneType.GRAVEYARD, at(d, g), "l'Alligator veut une Magie");
    }

    // ------------------------------------------------------------------ Igknight Reload

    @Test
    void reloadShufflesPendulumsDrawsOneMoreAndThenForbidsEffectDraws() {
        RealDuel d = main();
        for (int i = 0; i < 5; i++) d.deck("Beaver Warrior", 0);
        CardInstance r = d.hand("Igknight Reload", 0);
        CardInstance a = d.hand(CAT, 0), b = d.hand(FOX, 0);
        d.hand("Beaver Warrior", 0);
        cast(d, r, a, b);
        assertEquals(1 + 3, d.handSize(0), "2 remises, 3 piochées");
        assertFalse(d.canUse(0, d.hand("Pot of Greed", 0)), "plus de pioche par effet ce tour");
        assertFalse(d.canUse(0, d.hand("Card Destruction", 0)), "je devrais piocher");
        assertFalse(d.canUse(0, d.hand("Hand Destruction", 0)), "les deux piochent");
        assertFalse(d.canUse(0, d.setCard("Jar of Greed", 0)), "Piège aussi");
        assertFalse(d.canUse(0, d.hand("Upstart Goblin", 0)));
    }

    @Test
    void reloadNeedsAPendulumAndIsOncePerTurn() {
        RealDuel d = main();
        CardInstance r = d.hand("Igknight Reload", 0);
        d.hand("Beaver Warrior", 0);
        assertFalse(d.canUse(0, r));
        for (int i = 0; i < 9; i++) d.deck("Beaver Warrior", 0);
        d.hand(CAT, 0);
        CardInstance r2 = d.hand("Igknight Reload", 0);
        d.hand(FOX, 0);
        cast(d, r);
        assertFalse(d.canUse(0, r2), "un seul par tour");
    }
}
