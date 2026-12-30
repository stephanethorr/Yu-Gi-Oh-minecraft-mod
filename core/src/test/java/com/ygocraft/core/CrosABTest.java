package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.CrosATest.*;
import static com.ygocraft.core.DueaATest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** CROS lot A (suite) : Abyss Stungray, Jar of Avarice, et les quatre cartes WSUP. */
class CrosABTest {
    // ------------------------------------------------------------------ Abyss Stungray

    @Test
    void stungrayIsAThunderTrapMonsterThatBattleCannotDestroy() {
        RealDuel d = main();
        CardInstance trap = d.setCard("Abyss Stungray", 0), big = d.monster("Summoned Skull", 1);
        d.activate(0, trap);
        d.passAll();
        done(d);
        CardInstance mon = now(d, trap);
        assertEquals(ZoneType.MONSTER_ZONE, mon.zone());
        assertEquals(1900, mon.data.monster().atk());
        assertEquals(5, mon.data.monster().level());
        d.toBattle(2);
        attack(d, big, mon);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, trap));
        assertEquals(8000 - 600, lp(d, 0));
    }

    @Test
    void stungrayNeedsAFreeZoneAndCanStillBeDestroyedByEffects() {
        RealDuel d = main();
        CardInstance trap = d.setCard("Abyss Stungray", 0);
        for (int i = 0; i < 5; i++) d.monster("Beaver Warrior", 0);
        assertFalse(offered(d, trap));
        RealDuel d2 = main();
        CardInstance t2 = d2.setCard("Abyss Stungray", 0);
        d2.activate(0, t2);
        d2.passAll();
        done(d2);
        CardInstance hole = d2.hand("Dark Hole", 0);
        d2.activate(0, hole);
        d2.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d2, t2));
    }

    // ------------------------------------------------------------------ Jar of Avarice

    @Test
    void jarShufflesFiveAndDrawsOne() {
        RealDuel d = main();
        CardInstance jar = d.setCard("Jar of Avarice", 0);
        List<CardInstance> five = new java.util.ArrayList<>();
        for (int i = 0; i < 4; i++) five.add(d.grave("Beaver Warrior", 0));
        assertFalse(offered(d, jar), "4 seulement");
        five.add(d.grave("Dark Hole", 0));
        d.grave("Jar of Avarice", 0);
        assertFalse(d.submit(0, new Action.Activate(jar.uid, "activate", List.of(five.get(0).uid, five.get(1).uid, five.get(2).uid,
                five.get(3).uid, p(d, 0).graveyard().getLast().uid))).accepted(), "pas une autre Jar of Avarice");
        int deck = p(d, 0).deck().size(), hand = p(d, 0).hand().size();
        d.activate(0, jar, five.toArray(CardInstance[]::new));
        d.passAll();
        assertEquals(deck + 4, p(d, 0).deck().size());
        assertEquals(hand + 1, p(d, 0).hand().size());
    }

    @Test
    void jarDoesNothingIfATargetLeftAndIsOncePerTurn() {
        RealDuel d = main();
        CardInstance jar = d.setCard("Jar of Avarice", 0), second = d.setCard("Jar of Avarice", 0);
        List<CardInstance> five = new java.util.ArrayList<>();
        for (int i = 0; i < 6; i++) five.add(d.grave("Beaver Warrior", 0));
        d.activate(0, jar, five.subList(0, 5).toArray(CardInstance[]::new));
        d.e.state().moveCard(five.get(0), ZoneType.BANISHED, 0, -1);
        int hand = p(d, 0).hand().size();
        d.passAll();
        assertEquals(hand, p(d, 0).hand().size());
        assertFalse(offered(d, second), "1 par tour");
    }

    // ------------------------------------------------------------------ Ghostrick Break

    static RealDuel ghostrickSetup(CardInstance[] out, boolean faceUp) {
        RealDuel d = main();
        out[0] = d.setCard("Ghostrick Break", 0);
        out[1] = faceUp ? d.monster("Ghostrick Specter", 0) : d.monster("Ghostrick Specter", 0, BattlePosition.FACE_DOWN_DEFENSE);
        out[2] = d.grave("Ghostrick Jiangshi", 0);
        out[3] = d.grave("Ghostrick Skeleton", 0);
        d.grave("Ghostrick Specter", 0);
        return d;
    }

    static boolean breakOffered(RealDuel d, CardInstance c) {
        for (int i = 0; i < 20; i++) {
            if (d.offer(0, c).isPresent()) return true;
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else if (d.decision() instanceof PendingDecision.PlaceTrigger t) d.ok(t.player(), new Action.Pass());
            else return false;
        }
        return false;
    }

    @Test
    void ghostrickBreakRevivesTwoOthersFaceDownAfterOpponentEffect() {
        CardInstance[] c = new CardInstance[4];
        RealDuel d = ghostrickSetup(c, true);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.ok(0, new Action.NextPhase());
        d.advanceTo(2, com.ygocraft.engine.phase.Phase.MAIN1);
        d.activate(1, hole);
        d.untilOffered(0, c[0]);
        d.activate(0, c[0], c[2], c[3]);
        d.passAll();
        for (int i = 2; i < 4; i++) {
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, c[i]));
            assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, c[i]).position());
        }
    }

    @Test
    void ghostrickBreakNotOfferedForOwnEffectOrFaceDownOrTwoCards() {
        CardInstance[] c = new CardInstance[4];
        RealDuel d = ghostrickSetup(c, true);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertFalse(breakOffered(d, c[0]), "votre propre effet");
        CardInstance[] c2 = new CardInstance[4];
        RealDuel d2 = ghostrickSetup(c2, true);
        d2.monster("Beaver Warrior", 1);
        d2.ok(0, new Action.NextPhase());
        d2.advanceTo(2, com.ygocraft.engine.phase.Phase.MAIN1);
        CardInstance h2 = d2.hand("Dark Hole", 1);
        d2.activate(1, h2);
        d2.passAll();
        assertFalse(breakOffered(d2, c2[0]), "d'autres cartes sont détruites avec");
    }

    @Test
    void ghostrickBreakOfferedAfterBattle() {
        CardInstance[] c = new CardInstance[4];
        RealDuel d = ghostrickSetup(c, true);
        CardInstance big = d.monster("Summoned Skull", 1);
        d.ok(0, new Action.NextPhase());
        d.advanceTo(2, com.ygocraft.engine.phase.Phase.MAIN1);
        d.toBattle(2);
        attack(d, big, c[1]);
        for (int i = 0; i < 6 && !breakOffered(d, c[0]); i++) d.settleOneForTest();
        assertTrue(d.offer(0, c[0]).isPresent());
    }

    // ------------------------------------------------------------------ Hi-Five the Sky

    @Test
    void hiFiveGivesAnXyzASecondAttackThatCannotBeAnswered() {
        RealDuel d = main();
        d.advanceTo(3, com.ygocraft.engine.phase.Phase.MAIN1);
        CardInstance xyz = d.monster("Number 39: Utopia", 0), five = d.setCard("Hi-Five the Sky", 0);
        CardInstance mirror = d.setCard("Mirror Force", 1);
        d.toBattle(3);
        assertFalse(offered(d, five), "rien n'a encore attaqué");
        attack(d, xyz, null);
        d.passAll();
        assertTrue(offered(d, five));
        d.activate(0, five, xyz);
        d.passAll();
        d.ok(0, new Action.DeclareAttack(xyz.uid, Action.DeclareAttack.DIRECT));
        assertFalse(d.offer(1, mirror).isPresent(), "l'adversaire ne peut rien activer pendant la 2e attaque");
        d.passAll();
        assertEquals(8000 - 5000, lp(d, 1));
    }

    @Test
    void hiFiveNotOutsideYourBattlePhaseNorForNonXyz() {
        RealDuel d = main();
        d.advanceTo(3, com.ygocraft.engine.phase.Phase.MAIN1);
        CardInstance beaver = d.monster("Beaver Warrior", 0), five = d.setCard("Hi-Five the Sky", 0);
        assertFalse(offered(d, five));
        d.toBattle(3);
        attack(d, beaver, null);
        d.passAll();
        assertFalse(offered(d, five));
    }

    // ------------------------------------------------------------------ Spiritual Whisper

    @Test
    void whisperSearchesARitualMonsterOrSpellWhenPendulumSummoned() {
        for (String found : List.of("Nekroz of Brionac", "Nekroz Mirror")) {
            RealDuel d = main();
            scale(d, 0, "Dragoons of Draconia", LEFT);
            scale(d, 0, "Flash Knight", RIGHT);
            CardInstance sw = d.hand("Spiritual Whisper", 0), wanted = onDeck(d, found, 0);
            pendulum(d, sw);
            fire(d, sw);
            d.passAll();
            done(d, wanted);
            assertEquals(ZoneType.HAND, zone(d, wanted), found);
        }
        RealDuel d = main();
        onDeck(d, "Nekroz Mirror", 0);
        CardInstance sw = d.hand("Spiritual Whisper", 0);
        normal(d, 0, sw);
        assertFalse(triggerFor(d, sw), "pas à l'Invocation Normale");
    }

    @Test
    void whisperNotDestroyedByBattleOncePerTurn() {
        RealDuel d = main();
        CardInstance sw = d.monster("Spiritual Whisper", 0), a = d.monster("Summoned Skull", 1), b = d.monster("Summoned Skull", 1);
        d.advanceTo(2, com.ygocraft.engine.phase.Phase.MAIN1);
        attack(d, a, sw);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sw));
        attack(d, b, sw);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sw));
    }

    // ------------------------------------------------------------------ Pendulum Impenetrable

    @Test
    void impenetrableProtectsPendulumZonesFromOpponentEffects() {
        RealDuel d = main();
        CardInstance mine = scale(d, 0, THUBAN, LEFT), guard = d.setCard("Pendulum Impenetrable", 0);
        CardInstance mst = d.hand("Mystical Space Typhoon", 1);
        d.ok(0, new Action.NextPhase());
        d.advanceTo(2, com.ygocraft.engine.phase.Phase.MAIN1);
        d.activate(1, mst, mine);
        d.activate(0, guard);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine), "effet qui ciblait : annulé");
        CardInstance mst2 = d.hand("Mystical Space Typhoon", 1);
        d.activate(1, mst2, mine);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine), "protégé jusqu'à la fin du tour");
    }

    @Test
    void impenetrableDoesNotProtectAgainstOwnEffects() {
        RealDuel d = main();
        CardInstance mine = scale(d, 0, THUBAN, LEFT), guard = d.setCard("Pendulum Impenetrable", 0);
        d.activate(0, guard);
        d.passAll();
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, mine);
        d.passAll();
        assertNotEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine));
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void oracleFusionModeSummonsFromHandAfterAZefraMaterial() {
        RealDuel d = main();
        CrosATest.oracleUp(d);
        CardInstance fz = p(d, 0).fieldZone();
        CardInstance naga = d.monster(NAGA, 0), core = d.hand(THUBAN, 0), winda = extra(d, "El Shaddoll Construct", 0);
        CardInstance spare = d.hand("Beaver Warrior", 0), poly = d.hand("Polymerization", 0);
        d.activate(0, poly);
        while (!(d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == fz.uid)) {
            if (d.decision() instanceof PendingDecision.SelectCards q) {
                var picked = java.util.stream.Stream.of(winda, naga, core).map(c -> c.uid).filter(q.candidates()::contains).limit(q.max()).toList();
                d.ok(q.player(), new Action.Select(picked.isEmpty() ? q.candidates().subList(0, q.min()) : picked));
            } else d.settleOneForTest();
        }
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, winda));
        fire(d, fz);
        d.passAll();
        done(d, spare);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, spare));
    }

    @Test
    void zefraxaReturnsWhenAZefraIsDestroyedByBattle() {
        RealDuel d = main();
        CardInstance xa = d.grave(ZEFRAXA, 0), victim = d.monster(WENDI, 0), big = d.monster("Summoned Skull", 1);
        d.advanceTo(2, com.ygocraft.engine.phase.Phase.MAIN1);
        d.toBattle(2);
        attack(d, big, victim);
        for (int i = 0; i < 6 && !triggerFor(d, xa); i++) d.settleOneForTest();
        fire(d, xa);
        d.passAll();
        done(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, xa));
    }

    @Test
    void zefraPathStopsOpponentSummonsFromTheGraveyardToo() {
        RealDuel d = scaled();
        CardInstance path = d.setCard("Zefra Path", 0);
        d.activate(0, path);
        d.passAll();
        d.grave("Summoned Skull", 1);
        CardInstance reborn = d.hand("Monster Reborn", 1);
        d.advanceTo(2, com.ygocraft.engine.phase.Phase.MAIN1);
        assertFalse(offered(d, reborn));
    }

    @Test
    void chosenProtectsMonstersFromOpponentEffects() {
        for (int names : new int[]{4, 5, 8}) {
            RealDuel d = main();
            CardInstance trap = d.setCard("Chosen of Zefra", 0), m = d.monster("Beaver Warrior", 0);
            List<String> all = List.of(THUBAN, XCITON, NAGA, CORE, ZEFRAXI, NIU, SABER, ZEFRAXA);
            for (int i = 0; i < names; i++) inExtra(d, all.get(i), 0);
            d.activate(0, trap);
            d.passAll();
            CardInstance snipe = d.hand("Smashing Ground", 1);
            d.advanceTo(2, com.ygocraft.engine.phase.Phase.MAIN1);
            d.activate(1, snipe);
            d.passAll();
            assertEquals(names >= 5 ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, zone(d, m), "" + names);
            CardInstance typhoon = d.hand("Raigeki Break", 1);
            assertNotNull(typhoon);
            if (names >= 8) {
                CardInstance brain = d.hand("Change of Heart", 1);
                assertFalse(d.offer(1, brain).map(a -> a.targetCandidates().contains(m.uid)).orElse(false), "non ciblable");
            }
        }
    }

    @Test
    void ghostrickBreakNeedsAFaceUpGhostrick() {
        CardInstance[] c = new CardInstance[4];
        RealDuel d = ghostrickSetup(c, false);
        d.ok(0, new Action.NextPhase());
        d.advanceTo(2, com.ygocraft.engine.phase.Phase.MAIN1);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.passAll();
        assertFalse(breakOffered(d, c[0]));
    }

    @Test
    void hiFiveBlocksMonsterEffectsOnlyDuringTheSecondAttack() {
        RealDuel d = main();
        d.advanceTo(3, com.ygocraft.engine.phase.Phase.MAIN1);
        CardInstance xyz = d.monster("Number 39: Utopia", 0), five = d.setCard("Hi-Five the Sky", 0), kuri = d.hand("Kuriboh", 1);
        d.toBattle(3);
        attack(d, xyz, null);
        boolean offeredOnFirst = false;
        for (int i = 0; i < 12 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            offeredOnFirst |= d.offer(1, kuri).isPresent();
            d.settleOneForTest();
        }
        assertTrue(offeredOnFirst, "Kuriboh pendant la 1re attaque");
        d.activate(0, five, xyz);
        d.passAll();
        d.ok(0, new Action.DeclareAttack(xyz.uid, Action.DeclareAttack.DIRECT));
        for (int i = 0; i < 12 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            assertFalse(d.offer(1, kuri).isPresent(), "rien pendant la 2e attaque");
            d.settleOneForTest();
        }
        assertEquals(8000 - 5000, lp(d, 1));
    }
}
