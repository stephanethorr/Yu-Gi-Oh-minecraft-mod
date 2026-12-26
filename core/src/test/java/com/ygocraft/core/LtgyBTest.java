package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

class LtgyBTest {
    private static final String BB = "Battlin' Boxer Headgeared", GJ = "Battlin' Boxer Glassjaw", SW = "Battlin' Boxer Switchitter",
            CP = "Battlin' Boxer Counterpunch", LY = "Battlin' Boxer Lead Yoke", STAR = "Number 105: Battlin' Boxer Star Cestus";

    private static CardInstance xyz(RealDuel d, String name, int p, String... units) {
        CardInstance x = d.monster(name, p);
        for (String u : units) {
            CardInstance m = d.grave(u, p);
            d.e.state().moveCard(m, ZoneType.OVERLAY, p, x.uid);
        }
        return x;
    }

    @Test void headgearedSendsAndSurvivesOnce() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        onDeck(d, SW, 0);
        CardInstance h = d.hand(BB, 0);
        normal(d, 0, h);
        fire(d, h);
        d.settle();
        assertTrue(d.e.state().player(0).graveyard().stream().anyMatch(c -> c.data.name().equals(SW)));

        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, h, big);
        d.settle();
        assertNotNull(d.onField(0, BB), "1re fois : non détruit");
    }

    @Test void headgearedInDefenseIsNotProtected() {
        RealDuel d = turn(4);
        CardInstance h = d.monster(BB, 0, DEF);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(4);
        attack(d, big, h);
        d.settle();
        assertNull(d.onField(0, BB));
    }

    @Test void glassjawDestroysItselfAndRecoversABoxerButNotAnotherGlassjaw() {
        RealDuel d = turn(4);
        CardInstance g = d.monster(GJ, 0);
        CardInstance other = d.grave(SW, 0);
        d.grave(GJ, 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(4);
        attack(d, foe, g);
        PgdBatchDTest.fire(d, g, "recover", other);
        assertEquals(ZoneType.GRAVEYARD, zone(d, g));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, other));
    }

    @Test void glassjawDestroyedByBattleDoesNotRecover() {
        RealDuel d = turn(3);
        CardInstance g = d.monster(GJ, 0);
        d.grave(SW, 0);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, g, big);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, g));
        assertFalse(d.e.state().player(0).hand().stream().anyMatch(c -> c.data.name().equals(SW)));
    }

    @Test void sparrerNeedsABoxerAndForbidsBattlePhase() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance s = d.hand("Battlin' Boxer Sparrer", 0);
        assertFalse(tryProcedure(d, 0, s));
        d.monster(BB, 0);
        procedure(d, 0, s);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s));
        assertFalse(d.submit(0, new Action.NextPhase()).accepted() && d.e.state().phase() == Phase.BATTLE);
    }

    @Test void switchitterRevivesAndLocksNonBoxers() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance t = d.grave(BB, 0);
        CardInstance s = d.hand(SW, 0);
        normal(d, 0, s);
        fire(d, s, t);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t));
        CardInstance reborn = d.hand("Monster Reborn", 0);
        CardInstance bew = d.grave("Blue-Eyes White Dragon", 0);
        CardInstance boxer = d.grave(GJ, 0);
        var offer = d.offer(0, reborn, "activate").orElseThrow();
        assertFalse(offer.targetCandidates().contains(bew.uid), "non Boxeur interdit ce tour");
        assertTrue(offer.targetCandidates().contains(boxer.uid));
    }

    @Test void switchitterRefusedAfterANonBoxerSpecialSummon() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance bew = d.grave("Blue-Eyes White Dragon", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, bew);
        d.settle();
        d.grave(BB, 0);
        CardInstance s = d.hand(SW, 0);
        normal(d, 0, s);
        d.settle();
        assertNull(d.onField(0, BB));
    }

    @Test void counterpunchFromHandAndGraveOnlyOncePerTurn() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance atk = d.monster(BB, 0);
        CardInstance inHand = d.hand(CP, 0);
        CardInstance inGrave = d.grave(CP, 0);
        CardInstance foe = d.monster("Mystical Elf", 1, DEF);
        attack(d, atk, foe);
        d.untilOffered(0, inGrave);
        assertTrue(d.canUse(0, inHand));
        d.activate(0, inHand);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, inHand));
        assertFalse(d.canUse(0, inGrave), "une fois par tour, main et Cimetière confondus");
        d.settle();
        assertEquals(2000, d.atk(atk));
    }

    @Test void counterpunchNotOfferedInOpenGameOrForOtherMonsters() {
        RealDuel d = turn(3);
        CardInstance inGrave = d.grave(CP, 0);
        CardInstance atk = d.monster("Mystical Elf", 0);
        d.monster("Mystical Elf", 1);
        assertFalse(d.canUse(0, inGrave));
        d.toBattle(3);
        assertFalse(d.canUse(0, inGrave));
    }

    @Test void leadYokeSavesAnotherBoxerByDetachingAndGains800() {
        RealDuel d = turn(3);
        CardInstance y = xyz(d, LY, 0, BB, SW);
        CardInstance small = d.monster(SW, 0);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, small, big);
        pick(d, y.overlayUnits().getFirst());
        d.settle();
        assertNotNull(d.onField(0, SW));
        assertEquals(1, y.overlayUnits().size());
        assertEquals(3000, d.atk(y));
    }

    @Test void leadYokeMayBeDeclined() {
        RealDuel d = turn(3);
        CardInstance y = xyz(d, LY, 0, BB, SW);
        CardInstance small = d.monster(SW, 0);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, small, big);
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        var q = (PendingDecision.SelectCards) d.decision();
        d.ok(q.player(), new Action.Select(java.util.List.of()));
        d.settle();
        assertNull(d.onField(0, SW));
        assertEquals(2200, d.atk(y));
    }

    @Test void leadYokeSavesOnlyOneOfSimultaneousDestructions() {
        RealDuel d = turn(3);
        CardInstance y = xyz(d, LY, 0, BB, SW);
        CardInstance a = d.monster(SW, 0), b = d.monster(BB, 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        pick(d, a);                              // lequel sauver
        pick(d, y.overlayUnits().getFirst());    // quel Matériel
        d.settle();
        assertNotNull(d.onField(0, SW));
        assertNull(d.onField(0, BB));
        assertNull(d.onField(0, LY), "Lead Yoke n'était pas le monstre sauvé");
    }

    @Test void leadYokeSavesItself() {
        RealDuel d = turn(3);
        CardInstance y = xyz(d, LY, 0, BB, SW);
        CardInstance fissure = d.hand("Fissure", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, fissure);
        pick(d, y.overlayUnits().getFirst());
        d.settle();
        assertNotNull(d.onField(0, LY));
        assertEquals(3000, d.atk(y));
    }

    @Test void leadYokeXyzSummonNeedsBoxers() {
        RealDuel d = turn(3);
        CardInstance y = extra(d, LY, 0);
        CardInstance a = d.monster(BB, 0), b = d.monster(SW, 0), elf = d.monster("Gemini Elf", 0);
        assertFalse(tryProcedure(d, 0, y, a, elf));
        procedure(d, 0, y, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, y));
    }

    @Test void starCestusProtectsNegatesAndReflects() {
        RealDuel d = turn(3);
        CardInstance s = xyz(d, STAR, 0, BB, SW, GJ);
        CardInstance own = d.monster(SW, 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        int lp0 = d.lp(0), lp1 = d.lp(1);
        attack(d, own, foe);
        d.untilOffered(0, s);
        d.activate(0, s);
        pick(d, s.overlayUnits().getFirst());
        d.settle();
        assertNotNull(d.onField(0, SW));
        assertEquals(lp0, d.lp(0));
        assertEquals(lp1 - 1500, d.lp(1));
    }

    @Test void starCestusNotOfferedForNonBoxer() {
        RealDuel d = turn(3);
        CardInstance s = xyz(d, STAR, 0, BB, SW, GJ);
        CardInstance own = d.monster("Gemini Elf", 0);
        d.monster("Mystical Elf", 1);
        attack(d, own, d.onField(1, "Mystical Elf"));
        assertFalse(d.canUse(0, s));
    }

    @Test void cometBurnsHalfAndNeedsStarCestusForItsSecondEffect() {
        RealDuel d = turn(3);
        CardInstance c = xyz(d, "Number C105: Battlin' Boxer Comet Cestus", 0, BB, SW, GJ, BB);
        CardInstance foe = d.monster("Gemini Elf", 1);
        assertFalse(d.canUse(0, c), "sans Numéro 105 en Matériel");
        int lp = d.lp(1);
        attack(d, c, foe);
        d.settle();
        assertEquals(lp - (2800 - 1900) - 950, d.lp(1));

        RealDuel e = turn(3);
        CardInstance c2 = xyz(e, "Number C105: Battlin' Boxer Comet Cestus", 0, STAR, SW, GJ, BB);
        CardInstance bew = e.monster("Blue-Eyes White Dragon", 1);
        int lp1 = e.lp(1);
        e.activate(0, c2, bew);
        pick(e, c2.overlayUnits().get(1));
        e.settle();
        assertNull(e.onField(1, "Blue-Eyes White Dragon"));
        assertEquals(lp1 - 3000, e.lp(1));
    }

    @Test void sacredSwordBanishesLevel7AndDraws() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance s = d.hand("Sacred Sword of Seven Stars", 0), s2 = d.hand("Sacred Sword of Seven Stars", 0);
        assertFalse(d.canUse(0, s), "aucun Niveau 7");
        CardInstance dm = d.hand("Dark Magician", 0), rb = d.monster("Red-Eyes Black Dragon", 0);
        d.activate(0, s);
        pick(d, rb);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, rb));
        assertEquals(4, d.handSize(0));   // Épée n°2 + Dark Magician + 2 pioches
        assertFalse(d.canUse(0, s2), "une seule par tour");
    }

    @Test void xyzBlockNegatesAndDestroys() {
        RealDuel d = turn(3);
        CardInstance y = xyz(d, LY, 1, BB, SW);
        CardInstance block = d.setCard("Xyz Block", 1);
        CardInstance cannon = d.monster("Cannon Soldier", 0);
        CardInstance food = d.monster("Mystical Elf", 0);
        int lp = d.lp(1);
        d.activate(0, cannon);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, food);
        d.untilOffered(1, block);
        d.activate(1, block);
        pick(d, y.overlayUnits().getFirst());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cannon));
        assertEquals(lp, d.lp(1));
        assertEquals(1, y.overlayUnits().size());
        assertEquals(3000, d.atk(y), "détacher pour le coût donne aussi 800");
    }

    @Test void littleFairyTwicePerTurn() {
        RealDuel d = turn(3);
        CardInstance f = d.monster("Little Fairy", 0);
        for (int i = 0; i < 2; i++) {
            CardInstance card = d.hand("Beaver Warrior", 0);
            d.activate(0, f);
            pick(d, card);
            d.settle();
        }
        assertEquals(5, d.e.viewFor(0).cards().stream().filter(v -> v.uid() == f.uid).findFirst().orElseThrow().level());
        assertFalse(d.canUse(0, f));
    }
}
