package com.ygocraft.core;

import com.ygocraft.core.config.ServerConfigParser;
import com.ygocraft.core.duelist.DuelistPersona;
import com.ygocraft.core.duelist.DuelistRoster;
import com.ygocraft.core.duelist.DuelistSpawnRules;
import com.ygocraft.core.duelist.DuelistSpawnRules.Settings;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DuelistRulesTest {

    @Test
    void personasAreOriginalDistinctAndStablePerUuid() {
        Set<String> ids = new HashSet<>(), names = new HashSet<>();
        for (DuelistPersona p : DuelistRoster.ALL) {
            assertTrue(ids.add(p.id()), "id en double " + p.id());
            assertTrue(names.add(p.name()), "nom en double " + p.name());
            assertTrue(p.archetypeKey().startsWith("ygocraft.duelist.archetype."));
        }
        assertTrue(DuelistRoster.ALL.size() >= 6, "assez de personnages pour varier");
        UUID u = UUID.randomUUID();
        assertSame(DuelistRoster.forUuid(u), DuelistRoster.forUuid(new UUID(u.getMostSignificantBits(), u.getLeastSignificantBits())));
    }

    @Test
    void personaDistributionCoversEveryCharacter() {
        SplittableRandom rng = new SplittableRandom(42);
        Map<DuelistPersona, Integer> count = new HashMap<>();
        int n = 8000;
        for (int i = 0; i < n; i++) count.merge(DuelistRoster.forUuid(new UUID(rng.nextLong(), rng.nextLong())), 1, Integer::sum);
        double expected = (double) n / DuelistRoster.ALL.size();
        for (DuelistPersona p : DuelistRoster.ALL) {
            int c = count.getOrDefault(p, 0);
            assertTrue(c > expected * 0.7 && c < expected * 1.3, p.id() + " tiré " + c + " fois sur " + n);
        }
    }

    @Test
    void duelistDifficultyIsStableAndMostlyAccessible() {
        SplittableRandom rng = new SplittableRandom(5);
        Map<com.ygocraft.core.duel.BotDifficulty, Integer> count = new HashMap<>();
        int n = 10_000;
        for (int i = 0; i < n; i++) {
            UUID u = new UUID(rng.nextLong(), rng.nextLong());
            assertSame(DuelistRoster.difficultyFor(u), DuelistRoster.difficultyFor(u));
            count.merge(DuelistRoster.difficultyFor(u), 1, Integer::sum);
        }
        int[] expected = {35, 30, 25, 10, 0};
        for (var d : com.ygocraft.core.duel.BotDifficulty.values()) {
            double pct = 100.0 * count.getOrDefault(d, 0) / n;
            assertEquals(expected[d.ordinal()], pct, 2.5, d + " : " + pct + " %");
        }
    }

    @Test
    void uuidForGivesTheRequestedPersona() {
        SplittableRandom rng = new SplittableRandom(1);
        for (DuelistPersona p : DuelistRoster.ALL) assertSame(p, DuelistRoster.forUuid(DuelistRoster.uuidFor(p, rng)));
        assertSame(DuelistRoster.ALL.get(2), DuelistRoster.byId(DuelistRoster.ALL.get(2).id()));
        assertNull(DuelistRoster.byId("inconnu"));
    }

    @Test
    void everyVillageGetsBetweenTwoAndFourDuelistsAndAlwaysTheSameNumber() {
        Settings s = Settings.DEFAULTS;
        Set<Integer> seen = new HashSet<>();
        SplittableRandom rng = new SplittableRandom(3);
        for (int i = 0; i < 2000; i++) {
            long key = DuelistSpawnRules.villageKey(rng.nextInt(-30_000_000, 30_000_000), rng.nextInt(-30_000_000, 30_000_000));
            int t = DuelistSpawnRules.villageTarget(key, s);
            assertTrue(t >= 2 && t <= 4, "village : " + t);
            assertEquals(t, DuelistSpawnRules.villageTarget(key, s), "même village → même nombre");
            seen.add(t);
            // on remplit le village un duelliste à la fois, jusqu'au nombre visé, jamais au-delà
            int present = 0;
            for (int check = 0; check < 10; check++) present += DuelistSpawnRules.villageToSpawn(present, key, s);
            assertEquals(t, present);
        }
        assertEquals(Set.of(2, 3, 4), seen, "les trois tailles apparaissent");
    }

    @Test
    void villageNeverExceedsFourEvenIfMisconfigured() {
        Settings s = new Settings(true, 9, 12, 2, 64, 30, 0.25, 96);
        assertEquals(4, s.villageMin());
        assertEquals(4, s.villageMax());
        assertEquals(4, DuelistSpawnRules.villageTarget(123, s));
        Settings inverted = new Settings(true, 3, 1, 2, 64, 30, 0.25, 96);
        assertEquals(3, inverted.villageMax(), "max ramené au min");
        Settings off = new Settings(false, 2, 4, 2, 64, 30, 1, 96);
        assertEquals(0, DuelistSpawnRules.villageToSpawn(0, 5, off));
        assertFalse(DuelistSpawnRules.wildShouldSpawn(0, 0, off));
    }

    @Test
    void wildDuelistsRespectTheCapPerZoneAndTheChance() {
        Settings s = Settings.DEFAULTS;                                 // plafond 2, chance 25 %
        assertTrue(DuelistSpawnRules.wildShouldSpawn(0, 0.1, s));
        assertTrue(DuelistSpawnRules.wildShouldSpawn(1, 0.1, s));
        assertFalse(DuelistSpawnRules.wildShouldSpawn(2, 0.1, s), "plafond de la zone atteint");
        assertFalse(DuelistSpawnRules.wildShouldSpawn(0, 0.3, s), "tirage raté");
        // simulation : beaucoup de tentatives dans une même zone → jamais plus que le plafond
        SplittableRandom rng = new SplittableRandom(9);
        int inZone = 0;
        for (int i = 0; i < 1000; i++) if (DuelistSpawnRules.wildShouldSpawn(inZone, rng.nextDouble(), s)) inZone++;
        assertEquals(2, inZone);
    }

    @Test
    void despawnOnlyFarFromPlayersAndNeverDuringADuel() {
        Settings s = Settings.DEFAULTS;
        assertFalse(DuelistSpawnRules.shouldDespawn(20, false, s));
        assertTrue(DuelistSpawnRules.shouldDespawn(200, false, s));
        assertFalse(DuelistSpawnRules.shouldDespawn(200, true, s), "jamais en plein duel");
    }

    @Test
    void serverJsonSectionIsParsedWithDefaultsAndWarnings() {
        var def = ServerConfigParser.parse(new StringReader("{}"));
        assertEquals(Settings.DEFAULTS, def.config().duelists());
        var r = ServerConfigParser.parse(new StringReader("""
                { "duelists": { "enabled": false, "village_min": 1, "village_max": 7, "wild_cap_per_zone": 5,
                                "zone_radius": 100, "wild_interval_seconds": 10, "wild_chance": 3, "despawn_distance": 128 } }
                """));
        Settings s = r.config().duelists();
        assertFalse(s.enabled());
        assertEquals(1, s.villageMin());
        assertEquals(4, s.villageMax());
        assertEquals(5, s.wildCapPerZone());
        assertEquals(100, s.zoneRadius());
        assertEquals(10, s.wildIntervalSeconds());
        assertEquals(1.0, s.wildChance());
        assertEquals(128, s.despawnDistance());
        assertTrue(r.warnings().stream().anyMatch(w -> w.contains("4 duellistes")), r.warnings().toString());
        assertTrue(r.warnings().stream().anyMatch(w -> w.contains("wild_chance")), r.warnings().toString());
    }
}
