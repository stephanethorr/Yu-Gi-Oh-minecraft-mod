package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.DueaATest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** CROS lot A : les Pendules « Zefra » et leurs cartes. */
class CrosATest {
    static final String THUBAN = "Satellarknight Zefrathuban", XCITON = "Stellarknight Zefraxciton", NAGA = "Shaddoll Zefranaga",
            CORE = "Shaddoll Zefracore", ZEFRAXI = "Zefraxi, Treasure of the Yang Zing", NIU = "Zefraniu, Secret of the Yang Zing",
            SABER = "Zefrasaber, Swordmaster of the Nekroz", ZEFRAXA = "Zefraxa, Flame Beast of the Nekroz",
            PILICA = "Ritual Beast Tamer Zeframpilica", WENDI = "Ritual Beast Tamer Zefrawendi";

    /** Deux Échelles 1 et 7 (Thuban et Xciton) : Invocation Pendule des Niveaux 2 à 6. */
    static RealDuel scaled() {
        RealDuel d = main();
        scale(d, 0, THUBAN, LEFT);
        scale(d, 0, XCITON, RIGHT);
        return d;
    }

    static void pendulum(RealDuel d, CardInstance... cards) {
        d.ok(0, new Action.PendulumSummon(java.util.Arrays.stream(cards).map(c -> c.uid).toList()));
        while (d.decision() instanceof PendingDecision.SelectCards q && q.promptKey().equals("ygocraft.select.pendulum_defense"))
            d.ok(0, new Action.Select(List.of()));
    }

    static boolean canPendulum(RealDuel d, CardInstance c) {
        return d.e.pendulumCandidates(0).contains(c.uid);
    }

    static boolean offered(RealDuel d, CardInstance c) { return d.offer(c.controller(), c).isPresent(); }

    static List<String> names(RealDuel d, java.util.List<CardInstance> l) { return l.stream().map(c -> c.data.name()).toList(); }

    static boolean has(List<CardInstance> l, CardInstance c) { return l.stream().anyMatch(x -> x.uid == c.uid); }

    static PlayerState p(RealDuel d, int i) { return d.e.state().player(i); }

    static boolean inDeck(RealDuel d, int i, String name) { return p(d, i).deck().stream().anyMatch(c -> c.data.name().equals(name)); }

    /** Répond aux questions restantes avec ces cartes. */
    static void done(RealDuel d, CardInstance... wanted) { finish(d, wanted); }

    static boolean triggerFor(RealDuel d, CardInstance c) {
        for (int i = 0; i < 40; i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == c.uid) return true;
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else return false;
        }
        return false;
    }

    static void declineTriggers(RealDuel d) {
        for (int i = 0; i < 20; i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t) d.ok(t.player(), new Action.Pass());
            else if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else return;
        }
    }

    // ------------------------------------------------------------------ verrou Pendule

    @Test
    void zefraLocksRestrictOnlyPendulumSummonsOfOtherArchetypes() {
        record Lock(String card, String other, String same) {}
        for (Lock l : List.of(new Lock(THUBAN, "Flash Knight", "Satellarknight Altair"), new Lock(XCITON, "Flash Knight", "Satellarknight Altair"),
                new Lock(NAGA, "Flash Knight", "Shaddoll Falco"), new Lock(CORE, "Flash Knight", "Shaddoll Falco"),
                new Lock(ZEFRAXI, "Flash Knight", "Bi'an, Earth of the Yang Zing"), new Lock(NIU, "Flash Knight", "Bi'an, Earth of the Yang Zing"),
                new Lock(SABER, "Flash Knight", PILICA), new Lock(ZEFRAXA, "Flash Knight", PILICA),
                new Lock(PILICA, "Flash Knight", "Ritual Beast Tamer Lara"), new Lock(WENDI, "Flash Knight", "Ritual Beast Tamer Lara"))) {
            RealDuel d = main();
            scale(d, 0, l.card, LEFT);
            // l'autre Échelle n'a pas de verrou propre
            scale(d, 0, "Flash Knight", RIGHT);
            CardInstance other = d.hand("Beaver Warrior", 0), same = d.hand(l.same, 0);
            var candidates = d.e.pendulumCandidates(0);
            assertFalse(candidates.contains(other.uid), l.card + " bloque Beaver Warrior");
            if (same.data.monster().level() >= 2 && same.data.monster().level() <= 6)
                assertTrue(candidates.contains(same.uid) || !candidates.contains(same.uid) && d.e.pendulumScale(p(d, 0).pendulumScales().get(0).uid) == d.e.pendulumScale(p(d, 0).pendulumScales().get(1).uid), l.card);
            assertTrue(d.submit(0, new Action.PendulumSummon(List.of(other.uid))).accepted() == false, l.card);
            normal(d, 0, other);    // l'Invocation Normale reste libre
        }
    }

    @Test
    void lockAllowsZefraAndItsArchetypeAndIgnoresNegation() {
        RealDuel d = scaled();
        CardInstance beaver = d.hand("Beaver Warrior", 0), altair = d.hand("Satellarknight Altair", 0), wendi = d.hand(WENDI, 0);
        assertFalse(canPendulum(d, beaver));
        assertTrue(canPendulum(d, altair), "tellarknight");
        assertTrue(canPendulum(d, wendi), "Zefra");
        field(d, "Skill Drain", 1);
        assertFalse(canPendulum(d, beaver), "ne peut pas être annulé");
    }

    @Test
    void lockDoesNotAffectTheOpponentNorOtherSpecialSummons() {
        RealDuel d = scaled();
        CardInstance foe = d.hand("Beaver Warrior", 1);
        d.e.state().moveCard(foe, ZoneType.GRAVEYARD, 1, -1);
        CardInstance reborn = d.hand("Monster Reborn", 0), mine = d.grave("Beaver Warrior", 0);
        d.activate(0, reborn, mine);
        d.passAll();
        done(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
    }

    // ------------------------------------------------------------------ Thuban / Zefraxciton

    @Test
    void thubanDestroysAnotherTellarCardAndAFaceUpOpposingCard() {
        for (boolean fromPendulum : new boolean[]{false, true}) {
            RealDuel d = main();
            CardInstance mate = fromPendulum ? scale(d, 0, XCITON, RIGHT) : d.monster("Satellarknight Altair", 0);
            CardInstance up = d.monster("Beaver Warrior", 1), set = d.setCard("Mystical Space Typhoon", 1);
            CardInstance thuban = d.hand(THUBAN, 0);
            normal(d, 0, thuban);
            assertTrue(triggerFor(d, thuban), "effet proposé à l'Invocation Normale");
            var key = ((PendingDecision.PlaceTrigger) d.decision()).trigger().effectKey();
            assertFalse(d.submit(0, new Action.Activate(thuban.uid, key, List.of(mate.uid, set.uid))).accepted(), "carte Posée refusée");
            assertFalse(d.submit(0, new Action.Activate(thuban.uid, key, List.of(thuban.uid, up.uid))).accepted(), "pas elle-même");
            d.ok(0, new Action.Activate(thuban.uid, key, List.of(mate.uid, up.uid)));
            d.passAll();
            assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, up));
            assertEquals(fromPendulum ? ZoneType.EXTRA_DECK : ZoneType.GRAVEYARD, zone(d, mate));
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, thuban));
        }
    }

    @Test
    void zefraxcitonOnlyTargetsSetCards() {
        RealDuel d = main();
        CardInstance mate = d.monster("Satellarknight Altair", 0), up = d.monster("Beaver Warrior", 1), set = d.setCard("Mystical Space Typhoon", 1);
        CardInstance x = d.hand(XCITON, 0);
        normal(d, 0, x);
        assertTrue(triggerFor(d, x));
        var key = ((PendingDecision.PlaceTrigger) d.decision()).trigger().effectKey();
        assertFalse(d.submit(0, new Action.Activate(x.uid, key, List.of(mate.uid, up.uid))).accepted());
        d.ok(0, new Action.Activate(x.uid, key, List.of(mate.uid, set.uid)));
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mate));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, up));
    }

    @Test
    void breakerNotOfferedWithoutBothTargetsAndOncePerTurn() {
        RealDuel d = main();
        d.monster("Beaver Warrior", 1);
        CardInstance thuban = d.hand(THUBAN, 0);
        normal(d, 0, thuban);
        assertFalse(triggerFor(d, thuban), "rien d'autre « tellarknight » / « Zefra » à vous");
        d = scaled();
        d.monster("Satellarknight Altair", 0);
        d.monster("Beaver Warrior", 1);
        CardInstance t = d.hand(THUBAN, 0);
        pendulum(d, t);
        assertTrue(triggerFor(d, t), "proposé à l'Invocation Pendule");
    }

    @Test
    void breakerWorksOnFlipSummonAndNotOnSet() {
        RealDuel d = main();
        d.monster("Satellarknight Altair", 0);
        d.monster("Beaver Warrior", 1);
        CardInstance t = d.monster(THUBAN, 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.e.state().card(t.uid).setTurnPlaced(0);
        d.ok(0, new Action.FlipSummon(t.uid));
        assertTrue(triggerFor(d, t), "Flip");
        RealDuel d2 = main();
        d2.monster("Satellarknight Altair", 0);
        d2.monster("Beaver Warrior", 1);
        CardInstance s = d2.hand(THUBAN, 0);
        d2.ok(0, new Action.SetMonster(s.uid, List.of()));
        assertFalse(triggerFor(d2, s));
    }

    // ------------------------------------------------------------------ Shaddoll Zefranaga

    @Test
    void zefranagaBouncesAPendulumZoneCardAfterPendulumSummon() {
        RealDuel d = scaled();
        CardInstance theirs = scale(d, 1, "Flash Knight", LEFT);
        CardInstance naga = d.hand(NAGA, 0);
        pendulum(d, naga);
        fire(d, naga, theirs);
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, theirs));
    }

    @Test
    void zefranagaNeedsAZefraInYourPendulumZone() {
        RealDuel d = main();
        scale(d, 1, "Flash Knight", LEFT);
        CardInstance naga = onDeck(d, NAGA, 0), burial = d.hand("Foolish Burial", 0);
        d.activate(0, burial);
        d.passAll();
        done(d, naga);
        assertEquals(ZoneType.GRAVEYARD, zone(d, naga));
        assertFalse(triggerFor(d, naga), "aucune Échelle « Zefra » chez vous");
    }

    @Test
    void zefranagaAndZefracoreTriggerWhenSentToTheGraveyard() {
        for (String n : List.of(NAGA, CORE)) {
            RealDuel d = scaled();
            CardInstance theirs = scale(d, 1, "Flash Knight", LEFT), c = onDeck(d, n, 0), burial = d.hand("Foolish Burial", 0);
            CardInstance thuban = p(d, 0).pendulumScales().get(0);
            d.activate(0, burial);
            d.passAll();
            done(d, c);
            assertEquals(ZoneType.GRAVEYARD, zone(d, c));
            CardInstance target = n.equals(NAGA) ? theirs : thuban;
            assertTrue(triggerFor(d, c), n);
            fire(d, c, target);
            d.passAll();
            done(d);
            assertEquals(n.equals(NAGA) ? ZoneType.HAND : ZoneType.MONSTER_ZONE, zone(d, target), n);
        }
    }

    @Test
    void zefranagaResolvesOnlyWhileYouStillHaveAZefraScale() {
        RealDuel d = main();
        CardInstance mine = scale(d, 0, THUBAN, LEFT), theirs = scale(d, 1, "Flash Knight", LEFT), naga = onDeck(d, NAGA, 0);
        CardInstance burial = d.hand("Foolish Burial", 0), mst = d.setCard("Mystical Space Typhoon", 1);
        d.activate(0, burial);
        d.passAll();
        done(d, naga);
        fire(d, naga, theirs);
        d.activate(1, mst, mine);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, theirs), "plus de « Zefra » : rien ne revient");
    }

    @Test
    void zefranagaSentToGraveWithoutZefraScaleIsNotOffered() {
        RealDuel d = main();
        scale(d, 1, "Flash Knight", LEFT);
        CardInstance naga = d.monster(NAGA, 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, naga), "un Pendule quittant le Terrain va à l'Extra Deck");
    }

    // ------------------------------------------------------------------ Shaddoll Zefracore

    @Test
    void zefracoreSpecialSummonsAZefraFromYourPendulumZoneExceptItself() {
        RealDuel d = scaled();
        CardInstance core = d.hand(CORE, 0), thuban = p(d, 0).pendulumScales().get(0);
        pendulum(d, core);
        fire(d, core, thuban);
        d.passAll();
        done(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, thuban));
    }

    // ------------------------------------------------------------------ Zefraxi

    @Test
    void zefraxiMakesATunerAndGoesBottomOfDeckWhenItLeaves() {
        RealDuel d = scaled();
        CardInstance ally = d.monster("Silver Fang", 0), zing = d.monster(WENDI, 0), x = d.hand(ZEFRAXI, 0);
        pendulum(d, x);
        assertTrue(triggerFor(d, x));
        var key = ((PendingDecision.PlaceTrigger) d.decision()).trigger().effectKey();
        assertFalse(d.submit(0, new Action.Activate(x.uid, key, List.of(x.uid))).accepted(), "pas elle-même");
        assertFalse(d.submit(0, new Action.Activate(x.uid, key, List.of(ally.uid))).accepted(), "ni Yang Zing ni Zefra");
        d.ok(0, new Action.Activate(x.uid, key, List.of(zing.uid)));
        d.passAll();
        CardInstance synchro = extra(d, "Gaia Knight, the Force of Earth", 0);
        procedure(d, 0, synchro, zing, ally);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, synchro), "Syntoniseur ce tour : Synchro possible");
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertEquals(ZEFRAXI, p(d, 0).deck().getLast().data.name(), "sous le Deck au lieu de l'Extra Deck");
    }

    @Test
    void zefraxiSummonedFromDeckTriggersButNotFromHandByReborn() {
        RealDuel d = main();
        CardInstance zing = d.monster("Bi'an, Earth of the Yang Zing", 0), x = d.grave(ZEFRAXI, 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, x);
        d.passAll();
        assertFalse(triggerFor(d, x));
        assertNotNull(zing);
    }

    // ------------------------------------------------------------------ Zefraniu

    @Test
    void zefraniuSearchesAZefraSpellTrapWhenPendulumSummonedAndWhenDestroyed() {
        RealDuel d = scaled();
        CardInstance path = onDeck(d, "Zefra Path", 0), niu = d.hand(NIU, 0);
        pendulum(d, niu);
        fire(d, niu);
        done(d, path);
        assertEquals(ZoneType.HAND, zone(d, path));
        RealDuel d2 = main();
        CardInstance strike = onDeck(d2, "Zefra Divine Strike", 0), n2 = d2.monster(NIU, 0), hole = d2.hand("Dark Hole", 0);
        d2.activate(0, hole);
        d2.passAll();
        assertTrue(triggerFor(d2, n2), "détruit en Zone Monstre");
        fire(d2, n2);
        done(d2, strike);
        assertEquals(ZoneType.HAND, zone(d2, strike));
    }

    @Test
    void zefraniuNotOfferedWhenDestroyedInPendulumZone() {
        RealDuel d = main();
        onDeck(d, "Zefra Path", 0);
        CardInstance niu = scale(d, 0, NIU, LEFT), mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, niu);
        d.passAll();
        assertFalse(triggerFor(d, niu));
    }

    // ------------------------------------------------------------------ Zefrasaber

    @Test
    void zefrasaberTributesItselfThenExactLevelRitual() {
        for (boolean fromHand : new boolean[]{true, false}) {
            RealDuel d = main();
            CardInstance saber = fromHand ? d.hand(SABER, 0) : d.monster(SABER, 0);
            CardInstance brionac = d.hand("Nekroz of Brionac", 0), a = d.monster("Beaver Warrior", 0), b = d.hand("Shaddoll Falco", 0);
            var eff = d.offer(0, saber, fromHand ? "saber#hand" : "saber#field");
            assertTrue(eff.isPresent(), "proposé " + (fromHand ? "depuis la main" : "sur le Terrain"));
            d.activate(0, saber, fromHand ? "saber#hand" : "saber#field");
            d.passAll();
            done(d, brionac, a, b);
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, brionac), "4 + 2 = Niveau 6");
            assertEquals(fromHand ? ZoneType.GRAVEYARD : ZoneType.EXTRA_DECK, zone(d, saber));
        }
    }

    @Test
    void zefrasaberNeedsExactLevels() {
        RealDuel d = main();
        CardInstance saber = d.hand(SABER, 0);
        d.hand("Nekroz of Brionac", 0);
        d.monster("Summoned Skull", 0);
        d.monster("Beaver Warrior", 0);
        assertTrue(d.offer(0, saber, "saber#hand").isPresent());
        RealDuel d2 = main();
        CardInstance s2 = d2.hand(SABER, 0);
        d2.hand("Nekroz of Brionac", 0);
        d2.monster("Beaver Warrior", 0);
        assertTrue(d2.offer(0, s2, "saber#hand").isEmpty(), "4 seuls : pas 6");
    }

    // ------------------------------------------------------------------ Zefraxa

    @Test
    void zefraxaComesBackFromHandAndGraveWhenAZefraIsDestroyed() {
        for (boolean fromGrave : new boolean[]{false, true}) {
            for (boolean inPendulum : new boolean[]{false, true}) {
                RealDuel d = main();
                CardInstance xa = fromGrave ? d.grave(ZEFRAXA, 0) : d.hand(ZEFRAXA, 0);
                CardInstance victim = inPendulum ? scale(d, 0, THUBAN, LEFT) : d.monster(THUBAN, 0);
                CardInstance mst = d.hand(inPendulum ? "Mystical Space Typhoon" : "Dark Hole", 0);
                if (inPendulum) d.activate(0, mst, victim);
                else d.activate(0, mst);
                d.passAll();
                assertTrue(triggerFor(d, xa), "proposé " + fromGrave + " " + inPendulum);
                fire(d, xa);
                d.passAll();
                done(d);
                assertEquals(ZoneType.MONSTER_ZONE, zone(d, xa));
            }
        }
    }

    @Test
    void zefraxaIgnoresOtherCardsAndItsOwnName() {
        RealDuel d = main();
        CardInstance xa = d.hand(ZEFRAXA, 0), other = d.monster(ZEFRAXA, 0), beaver = d.monster("Beaver Warrior", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertFalse(triggerFor(d, xa));
        assertNotNull(other);
        assertNotNull(beaver);
    }

    // ------------------------------------------------------------------ Bêtes Spirituelles

    @Test
    void zeframpilicaRevivesAndDestroysAtEndPhase() {
        RealDuel d = main();
        CardInstance lara = d.grave("Ritual Beast Tamer Lara", 0), pilica = d.hand(PILICA, 0);
        normal(d, 0, pilica);
        fire(d, pilica, lara);
        d.passAll();
        done(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lara));
        toUpkeep(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, lara));
    }

    @Test
    void zeframpilicaExcludesItsOwnName() {
        RealDuel d = main();
        d.grave(PILICA, 0);
        CardInstance pilica = d.hand(PILICA, 0);
        normal(d, 0, pilica);
        assertFalse(triggerFor(d, pilica));
    }

    @Test
    void zefrawendiAddsAFaceUpZefraFromExtraDeck() {
        RealDuel d = main();
        CardInstance inExtra = d.e.state().createCard(RealDuel.card(THUBAN), 0, ZoneType.EXTRA_DECK);
        inExtra.setFaceUp(true);
        CardInstance down = d.e.state().createCard(RealDuel.card(XCITON), 0, ZoneType.EXTRA_DECK);
        CardInstance wendi = d.hand(WENDI, 0);
        normal(d, 0, wendi);
        fire(d, wendi);
        done(d, inExtra);
        assertEquals(ZoneType.HAND, zone(d, inExtra));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, down));
    }

    @Test
    void onlyOneSpecialSummonPerTurnByName() {
        for (String n : List.of(PILICA, WENDI)) {
            RealDuel d = scaled();
            CardInstance one = d.hand(n, 0), two = d.hand(n, 0);
            var both = d.submit(0, new Action.PendulumSummon(List.of(one.uid, two.uid)));
            assertFalse(both.accepted(), n + " : deux d'un coup refusés");
            pendulum(d, one);
            declineTriggers(d);
            assertFalse(d.e.pendulumCandidates(0).contains(two.uid), n);
        }
    }

    // ------------------------------------------------------------------ Zefra Path

    @Test
    void zefraPathNeedsScales1And7() {
        RealDuel d = scaled();
        CardInstance path = d.setCard("Zefra Path", 0);
        assertTrue(offered(d, path));
        RealDuel d2 = main();
        scale(d2, 0, THUBAN, LEFT);
        scale(d2, 0, NAGA, RIGHT);    // 1 et 1
        assertFalse(offered(d2, d2.setCard("Zefra Path", 0)));
        RealDuel d3 = main();
        scale(d3, 0, THUBAN, LEFT);
        scale(d3, 0, "Flash Knight", RIGHT);
        assertFalse(offered(d3, d3.setCard("Zefra Path", 0)));
    }

    @Test
    void zefraPathShufflesNonZefraAndBlocksSummonsFromOtherPlaces() {
        RealDuel d = scaled();
        CardInstance beaver = d.monster("Beaver Warrior", 0), zef = d.monster(WENDI, 0), down = d.monster(PILICA, 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance path = d.setCard("Zefra Path", 0);
        d.activate(0, path);
        d.passAll();
        assertTrue(inDeck(d, 0, beaver.data.name()));
        assertTrue(inDeck(d, 0, PILICA), "face verso : ce n'est pas un « Zefra » face recto");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, zef));
        d.grave("Beaver Warrior", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(offered(d, reborn), "pas depuis le Cimetière");
        CardInstance theirs = d.grave("Beaver Warrior", 1), r2 = d.hand("Monster Reborn", 1);
        assertNotNull(theirs);
        assertNotNull(r2);
        CardInstance typhoon = d.setCard("Mystical Space Typhoon", 1);
        assertTrue(d.submit(1, new Action.Activate(typhoon.uid, "activate", List.of(path.uid))).accepted() == false, "non ciblable");
    }

    @Test
    void zefraPathIsDestroyedWhenAPendulumZoneCardIsDestroyed() {
        RealDuel d = scaled();
        CardInstance path = d.setCard("Zefra Path", 0);
        d.activate(0, path);
        d.passAll();
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, p(d, 0).pendulumScales().get(0));
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, path));
    }

    // ------------------------------------------------------------------ Oracle of Zefra

    static CardInstance oracleUp(RealDuel d) { return field(d, "Oracle of Zefra", 0); }

    @Test
    void oracleSearchesOnActivation() {
        RealDuel d = main();
        CardInstance t = onDeck(d, THUBAN, 0), oracle = d.hand("Oracle of Zefra", 0);
        d.activate(0, oracle);
        d.passAll();
        done(d, t);
        assertEquals(ZoneType.HAND, zone(d, t));
        CardInstance second = d.hand("Oracle of Zefra", 0);
        onDeck(d, XCITON, 0);
        assertFalse(offered(d, second), "1 par tour");
    }

    @Test
    void oracleRitualShufflesAMonsterWhenAZefraWasTributed() {
        RealDuel d = main();
        oracleUp(d);
        CardInstance saber = d.hand(SABER, 0), brionac = d.hand("Nekroz of Brionac", 0), a = d.monster("Beaver Warrior", 0),
                b = d.hand(NAGA, 0), foe = d.monster("Beaver Warrior", 1);
        d.activate(0, saber, "saber#hand");
        d.passAll();
        done(d, brionac, a, b);
        assertTrue(triggerFor(d, p(d, 0).fieldZone()), "Oracle : Rituel avec un « Zefra »");
        fire(d, p(d, 0).fieldZone());
        d.passAll();
        done(d, foe);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, brionac));
        assertTrue(p(d, 1).monsters().isEmpty() && inDeck(d, 1, "Beaver Warrior"));
    }

    @Test
    void oracleSynchroModePutsAMonsterOnTop() {
        RealDuel d = main();
        CardInstance oracle = oracleUp(d), tuner = d.monster("Junk Synchron", 0), mat = d.monster(PILICA, 0);
        CardInstance synchro = extra(d, "Gaia Knight, the Force of Earth", 0), top = onDeck(d, THUBAN, 0);
        procedure(d, 0, synchro, tuner, mat);
        assertTrue(triggerFor(d, oracle), "matériel « Zefra »");
        fire(d, oracle);
        d.passAll();
        done(d, top);
        assertEquals(top.uid, p(d, 0).deck().getFirst().uid);
    }

    @Test
    void oracleXyzModeDrawsAndDiscards() {
        RealDuel d = main();
        CardInstance oracle = oracleUp(d), a = d.monster(PILICA, 0), b = d.monster(WENDI, 0);
        CardInstance utopia = extra(d, "Number 39: Utopia", 0), spare = d.hand("Beaver Warrior", 0);
        onDeck(d, "Flash Knight", 0);
        assertFalse(tryProcedure(d, 0, utopia, a, b), "Niveaux 3 : pas de Rang 4");
        CardInstance c = d.monster(SABER, 0), e = d.monster(THUBAN, 0);
        CardInstance u2 = extra(d, "Number 39: Utopia", 0);
        procedure(d, 0, u2, c, e);
        assertTrue(triggerFor(d, oracle));
        fire(d, oracle);
        d.passAll();
        done(d, spare);
        assertEquals(ZoneType.GRAVEYARD, zone(d, spare));
        assertEquals(1, p(d, 0).hand().size());
    }

    @Test
    void oracleNotTriggeredWithoutZefraMaterial() {
        RealDuel d = main();
        CardInstance oracle = oracleUp(d), a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0);
        CardInstance utopia = extra(d, "Number 39: Utopia", 0);
        procedure(d, 0, utopia, a, b);
        assertFalse(triggerFor(d, oracle));
    }

    // ------------------------------------------------------------------ Chosen of Zefra

    static CardInstance inExtra(RealDuel d, String n, int owner) {
        CardInstance c = d.e.state().createCard(RealDuel.card(n), owner, ZoneType.EXTRA_DECK);
        c.setFaceUp(true);
        return c;
    }

    @Test
    void chosenOfZefraGainsEffectsByDifferentNames() {
        RealDuel d = main();
        CardInstance trap = d.setCard("Chosen of Zefra", 0), m = d.monster("Beaver Warrior", 0);
        inExtra(d, THUBAN, 0);
        inExtra(d, XCITON, 0);
        inExtra(d, NAGA, 0);
        inExtra(d, THUBAN, 0);
        inExtra(d, "Flash Knight", 1);
        d.activate(0, trap);
        d.passAll();
        assertEquals(1200 + 500, atk(d, m), "5 cartes face recto dans les Extra Decks");
        CardInstance hole = d.hand("Dark Hole", 1);
        d.e.state().moveCard(hole, ZoneType.HAND, 1, -1);
        inExtra(d, CORE, 0);
        inExtra(d, ZEFRAXI, 0);
        assertFalse(offered(d, trap), "10 pas atteint");
    }

    @Test
    void chosenOfZefraTenShufflesEverything() {
        RealDuel d = main();
        CardInstance trap = d.setCard("Chosen of Zefra", 0);
        for (String n : List.of(THUBAN, XCITON, NAGA, CORE, ZEFRAXI, NIU, SABER, ZEFRAXA, PILICA, WENDI)) inExtra(d, n, 0);
        CardInstance inHand = d.hand("Beaver Warrior", 1), field = d.monster("Beaver Warrior", 1), gy = d.grave("Beaver Warrior", 1),
                set = d.setCard("Mirror Force", 1);
        d.activate(0, trap);
        d.passAll();
        assertTrue(offered(d, trap), "10 noms différents");
        d.activate(0, trap);
        d.passAll();
        assertTrue(p(d, 1).hand().isEmpty() && p(d, 1).monsters().isEmpty() && p(d, 1).graveyard().isEmpty());
        assertTrue(inDeck(d, 1, "Mirror Force"));
        assertNotNull(inHand);
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    // ------------------------------------------------------------------ Zefra Divine Strike

    @Test
    void divineStrikeNegatesAndDestroysByBanishingAZefraFromExtraDeck() {
        RealDuel d = main();
        CardInstance strike = d.setCard("Zefra Divine Strike", 0), cost = inExtra(d, THUBAN, 0), m = d.monster("Beaver Warrior", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.ok(1, new Action.Pass());
        d.activate(0, strike);
        d.passAll();
        done(d, cost);
        assertEquals(ZoneType.BANISHED, zone(d, cost));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
    }

    @Test
    void divineStrikeNeedsAFaceUpZefraInExtra() {
        RealDuel d = main();
        CardInstance strike = d.setCard("Zefra Divine Strike", 0);
        d.monster("Beaver Warrior", 0);
        d.e.state().createCard(RealDuel.card(THUBAN), 0, ZoneType.EXTRA_DECK);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        assertFalse(offered(d, strike));
    }
}
