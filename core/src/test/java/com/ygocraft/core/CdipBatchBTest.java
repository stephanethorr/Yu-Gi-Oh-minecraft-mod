package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.SoiBatchATest.attack;
import static com.ygocraft.core.SoiBatchATest.zone;
import static org.junit.jupiter.api.Assertions.*;

/** CDIP, lot B : démons, « Vanity », Statues-Barrières. */
class CdipBatchBTest {
    private static void battleDeath(String name, int lp0, int lp1) {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster(name, 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        attack(d, 0, mine, foe);
        d.settle();
        int battle = 3000 - RealDuel.card(name).monster().atk();
        assertEquals(8000 - battle + lp0, d.lp(0));
        assertEquals(8000 + lp1, d.lp(1));
    }

    @Test
    void strayAsmodianHealsBoth() { battleDeath("Stray Asmodian", 800, 800); }

    @Test
    void abakiHurtsBoth() { battleDeath("Abaki", -500, -500); }

    @Test
    void flameOgreDrawsWhenNormalSummonedAndCannotBeSpecialSummoned() {
        RealDuel d = new RealDuel();
        CardInstance ogre = d.hand("Flame Ogre", 0), a = d.monster("Kuriboh", 0), b = d.monster("Kuriboh", 0);
        d.advanceTo(1, Phase.MAIN1);
        int before = d.handSize(0);
        d.ok(0, new Action.NormalSummon(ogre.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(before, d.handSize(0), "l'Ogre quitte la main, 1 carte piochée");
        CardInstance revive = d.hand("Monster Reborn", 0), dead = d.grave("Flame Ogre", 0);
        assertFalse(d.offer(0, revive).map(x -> x.targetCandidates().contains(dead.uid)).orElse(false));
    }

    @Test
    void snipeHunterRollsToDestroy() {
        for (long seed = 1; seed < 8; seed++) {
            RealDuel d = new RealDuel(seed);
            CardInstance hunter = d.monster("Snipe Hunter", 0), foe = d.monster("Kuriboh", 1);
            d.hand("Kuriboh", 0);
            d.advanceTo(1, Phase.MAIN1);
            d.activate(0, hunter, foe);
            d.settle();
            int die = d.events(com.ygocraft.engine.event.DuelEvent.DiceRolled.class).getFirst().value();
            assertEquals(die == 1 || die == 6 ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, zone(d, foe), "dé " + die);
        }
    }

    @Test
    void blastAsmodianBurnsForEachChainedSpellOrTrap() {
        RealDuel d = new RealDuel();
        d.monster("Blast Asmodian", 0);
        CardInstance a = d.setCard("Chain Healing", 0), b = d.setCard("Chain Healing", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, a);
        d.activate(1, b);
        d.settle();
        assertEquals(8000 + 500 - 500, d.lp(1), "+500 (Chain Healing) - 500 (Blast Asmodian)");
    }

    private static boolean rebornOffered(RealDuel d, int p, String target) {
        CardInstance reborn = d.hand("Monster Reborn", p), t = d.grave(target, p);
        d.advanceTo(p + 1, Phase.MAIN1);
        return d.offer(p, reborn).map(x -> x.targetCandidates().contains(t.uid)).orElse(false);
    }

    @Test
    void vanitysFiendStopsBothPlayers() {
        for (int p = 0; p < 2; p++) {
            RealDuel d = new RealDuel();
            d.monster("Vanity's Fiend", 0);
            assertFalse(rebornOffered(d, p, "Kuriboh"));
        }
    }

    @Test
    void vanitysRulerStopsOnlyTheOpponent() {
        for (int p = 0; p < 2; p++) {
            RealDuel d = new RealDuel();
            d.monster("Vanity's Ruler", 0);
            assertEquals(p == 0, rebornOffered(d, p, "Kuriboh"));
        }
    }

    private static void statue(String statue, String allowed, String refused) {
        for (int p = 0; p < 2; p++) {
            RealDuel d = new RealDuel();
            d.monster(statue, 0);
            assertTrue(rebornOffered(d, p, allowed), statue + " laisse passer " + allowed);
            RealDuel e = new RealDuel();
            e.monster(statue, 0);
            assertFalse(rebornOffered(e, p, refused), statue + " bloque " + refused);
        }
    }

    @Test
    void statueOfTheAbyss() { statue("Barrier Statue of the Abyss", "Kuriboh", "Beaver Warrior"); }

    @Test
    void statueOfTheTorrent() { statue("Barrier Statue of the Torrent", "7 Colored Fish", "Kuriboh"); }

    @Test
    void statueOfTheInferno() { statue("Barrier Statue of the Inferno", "Flame Manipulator", "Kuriboh"); }

    @Test
    void statueOfTheStormwinds() { statue("Barrier Statue of the Stormwinds", "Harpie Lady", "Kuriboh"); }

    @Test
    void statueOfTheDrought() { statue("Barrier Statue of the Drought", "Beaver Warrior", "Kuriboh"); }

    @Test
    void statueOfTheHeavens() { statue("Barrier Statue of the Heavens", "Mystical Elf", "Kuriboh"); }
}
