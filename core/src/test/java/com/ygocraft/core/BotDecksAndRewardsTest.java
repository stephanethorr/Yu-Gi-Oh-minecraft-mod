package com.ygocraft.core;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.core.catalog.InMemoryCardCatalog;
import com.ygocraft.core.config.ServerConfig;
import com.ygocraft.core.duel.BotDecks;
import com.ygocraft.core.duel.BotDifficulty;
import com.ygocraft.core.economy.BotRewards;
import com.ygocraft.core.economy.EconomyRules;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.profile.ProfileCodec;
import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.effect.CardScriptRegistry;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Étape 23c : decks de qualité croissante selon le niveau, récompenses contre les duellistes errants. */
class BotDecksAndRewardsTest {
    static InMemoryCardCatalog catalog;
    static CardScriptRegistry scripts;

    @BeforeAll
    static void load() throws Exception {
        catalog = LobDataAndBotTest.loadSets("lob", "mrd", "mrl");
        scripts = new CardScriptRegistry();
        LobScripts.registerAll(scripts);
        com.ygocraft.cards.mrd.MrdScripts.registerAll(scripts);
        com.ygocraft.cards.mrl.MrlScripts.registerAll(scripts);
    }

    static DuelDeck deck(BotDifficulty l, long seed) {
        return BotDecks.build(catalog, scripts, new SplittableRandom(seed), s -> true, l).deck();
    }

    @Test
    void everyDeckIsLegalAndPlayable() {
        for (BotDifficulty l : BotDifficulty.values())
            for (long seed = 1; seed <= 20; seed++) {
                DuelDeck d = deck(l, seed);
                assertEquals(40, d.main().size(), l + " seed " + seed);
                Map<Long, Integer> n = new HashMap<>();
                for (long id : d.main()) {
                    CardData c = catalog.get(id);
                    assertFalse(c.isExtraDeck(), l + " : carte d'Extra Deck dans le Main " + c.name());
                    assertTrue(c.isNormalMonster() || scripts.has(id), l + " : carte sans script " + c.name());
                    assertTrue(n.merge(id, 1, Integer::sum) <= 3, l + " : plus de 3 " + c.name());
                }
            }
    }

    @Test
    void qualityGrowsWithTheLevel() {
        double[] avg = new double[BotDifficulty.values().length];
        for (BotDifficulty l : BotDifficulty.values()) {
            double sum = 0;
            for (long seed = 1; seed <= 30; seed++) sum += BotDecks.averageMonsterAtk(deck(l, seed), catalog::get);
            avg[l.ordinal()] = sum / 30;
        }
        System.out.println("ATK moyenne des monstres : " + java.util.Arrays.toString(avg));
        assertTrue(avg[0] < avg[1], "Débutant < Confirmé");
        assertTrue(avg[1] < avg[2], "Confirmé < Expert");
        assertTrue(avg[2] <= avg[3] + 50, "Expert ≲ Maître");
    }

    @Test
    void expertAndMasterDecksHaveATheme() {
        for (BotDifficulty l : new BotDifficulty[]{BotDifficulty.EXPERT, BotDifficulty.MASTER})
            for (long seed = 1; seed <= 15; seed++) {
                var built = BotDecks.build(catalog, scripts, new SplittableRandom(seed), s -> true, l);
                assertNotNull(built.theme(), l + " : pas de thème");
                String[] t = built.theme().split(":");
                if (t[0].equals("archetype")) continue;                       // vérifié par masterPlaysArchetypes
                long monsters = built.deck().main().stream().map(catalog::get).filter(CardData::isMonster).count();
                long themed = built.deck().main().stream().map(catalog::get).filter(CardData::isMonster)
                        .filter(c -> (t[0].equals("race") ? c.monster().race().name() : c.monster().attribute().name()).equals(t[1])).count();
                assertTrue(themed >= monsters * 0.6, l + " " + built.theme() + " : " + themed + "/" + monsters + " monstres du thème");
            }
    }

    /** Le Maître joue de vrais archétypes, seulement avec les extensions débloquées et dans les limites de la banlist. */
    @Test
    void masterPlaysArchetypesWithinUnlockedSetsAndBanlist() {
        InMemoryCardCatalog all = RealDuel.catalog();
        var full = java.util.Set.of("LOB", "MRD", "MRL", "PSV", "LON", "LOD", "PGD", "MFC", "DCR", "IOC", "AST", "SOD");
        var themes = new java.util.HashSet<String>();
        var banlist = new com.ygocraft.core.rules.Banlist(java.util.Set.of(12580477L), java.util.Set.of(83764718L), java.util.Set.of());
        var unlocked = new java.util.HashSet<Long>();
        for (String s : full) all.printingsInSet(s).forEach(p -> unlocked.add(all.get(p.cardId()).id()));
        for (long seed = 1; seed <= 40; seed++) {
            var built = BotDecks.build(all, RealDuel.scripts(), new SplittableRandom(seed), s -> full.contains(s.code()),
                    BotDifficulty.MASTER, banlist);
            themes.add(built.theme());
            assertEquals(40, built.deck().main().size());
            assertTrue(unlocked.containsAll(built.deck().main()), built.theme() + " : carte non débloquée");
            assertFalse(built.deck().main().contains(12580477L), "interdite");
            assertTrue(built.deck().main().stream().filter(id -> id == 83764718L).count() <= 1, "limitée");
            if (built.theme().startsWith("archetype:")) {
                String name = built.theme().substring(10);
                long members = built.deck().main().stream().map(all::get).filter(c -> c.name().contains(name)).count();
                assertTrue(members >= 10, name + " : " + members + " cartes de l'archétype");
            }
        }
        System.out.println("archétypes du Maître : " + themes);
        assertTrue(themes.stream().filter(t -> t.startsWith("archetype:")).count() >= 2, themes.toString());
    }

    @Test
    void biomeThemeShapesTheDeckAtEveryLevelAndTheReward() {
        var none = com.ygocraft.core.rules.Banlist.NONE;
        for (BotDifficulty l : BotDifficulty.values()) {
            var built = BotDecks.build(catalog, scripts, new SplittableRandom(3), s -> true, l, none, "attribute:WATER");
            assertEquals("attribute:WATER", built.theme());
            assertEquals(40, built.deck().main().size());
            assertTrue(built.deck().main().stream().map(catalog::get).filter(c -> c.isMonster())
                    .allMatch(c -> BotDecks.matches(c, "attribute:WATER")), l.name());
        }
        var rule = new com.ygocraft.core.biome.BiomeRules.Rule("water", 0, java.util.List.of(), null, null,
                java.util.List.of("attribute:WATER"), java.util.List.of());
        var pick = new com.ygocraft.core.biome.BiomeRules.Pick(rule, "attribute:WATER");
        var unlock = new com.ygocraft.core.rules.UnlockPolicy(java.time.LocalDate.MAX, java.util.Set.of(), java.util.Set.of());
        var rng = new SplittableRandom(5);
        long first = com.ygocraft.core.biome.BiomeRules.reward(pick, catalog, scripts, unlock, none, rng);
        assertTrue(BotDecks.matches(catalog.get(first), "attribute:WATER"));
        var all = catalog.all().stream().map(c -> c.id()).collect(java.util.stream.Collectors.toSet());
        var forbidAll = new com.ygocraft.core.rules.Banlist(all, java.util.Set.of(), java.util.Set.of());
        assertNull(com.ygocraft.core.biome.BiomeRules.reward(pick, catalog, scripts, unlock, forbidAll, rng), "interdites");
        var nothing = new com.ygocraft.core.rules.UnlockPolicy(java.time.LocalDate.MIN, java.util.Set.of(), java.util.Set.of());
        assertNull(com.ygocraft.core.biome.BiomeRules.reward(pick, catalog, scripts, nothing, none, rng), "pas débloquées");
    }

    @Test
    void masterUsesAvailableStaplesButOnlyUnlockedSets() {
        var d = deck(BotDifficulty.MASTER, 7);
        assertTrue(d.main().contains(12580477L) && d.main().contains(83764718L), "Raigeki et Monster Reborn");
        // seulement LOB débloquée : aucune carte de MRD / MRL (Mirror Force est de MRD)
        var lobOnly = BotDecks.build(catalog, scripts, new SplittableRandom(7), s -> s.code().equals("LOB"), BotDifficulty.MASTER).deck();
        var lobIds = catalog.printingsInSet("LOB").stream().map(p -> p.cardId()).collect(java.util.stream.Collectors.toSet());
        assertTrue(lobIds.containsAll(lobOnly.main()));
        assertFalse(lobOnly.main().contains(44095762L));
    }

    @Test
    void rewardsDependOnTheLevelAndAntiFarm() {
        ServerConfig.Economy eco = new ServerConfig.Economy("PD", "DP", 500, 3, 100, 30, 50, 1_000_000);
        assertEquals(25, BotRewards.forDuel(eco, BotDifficulty.BEGINNER, true, 5, false, 0.99).points());
        assertEquals(50, BotRewards.forDuel(eco, BotDifficulty.CONFIRMED, true, 5, false, 0.99).points());
        assertEquals(100, BotRewards.forDuel(eco, BotDifficulty.EXPERT, true, 5, false, 0.99).points());
        assertEquals(150, BotRewards.forDuel(eco, BotDifficulty.MASTER, true, 5, false, 0.99).points());
        assertFalse(BotRewards.forDuel(eco, BotDifficulty.BEGINNER, true, 5, false, 0.0).booster(), "jamais de booster contre un Débutant");
        assertTrue(BotRewards.forDuel(eco, BotDifficulty.MASTER, true, 5, false, 0.2).booster());
        assertFalse(BotRewards.forDuel(eco, BotDifficulty.EXPERT, true, 5, false, 0.2).booster());
        assertTrue(BotRewards.forDuel(eco, BotDifficulty.MASTER, false, 9, false, 0).isNone(), "défaite : rien");
        assertEquals(150, BotRewards.forDuel(eco, BotDifficulty.MASTER, true, 1, false, 0.99).points(),
                "victoire très courte (avant le tour " + EconomyRules.MIN_TURNS_FOR_REWARD + ") : récompensée quand même");
        assertTrue(BotRewards.forDuel(eco, BotDifficulty.MASTER, true, 9, true, 0).isNone(), "abandon");
        assertTrue(BotRewards.boosterChance(BotDifficulty.MASTER) > BotRewards.boosterChance(BotDifficulty.EXPERT));
        assertEquals(200, BotRewards.forDuel(eco, BotDifficulty.LEGEND, true, 5, false, 0.99).points());
        assertTrue(BotRewards.boosterChance(BotDifficulty.LEGEND) > BotRewards.boosterChance(BotDifficulty.MASTER));
    }

    @Test
    void dailyCapIsPerDayAndSurvivesASave() {
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        LocalDate day = LocalDate.of(2026, 11, 26);
        for (int i = 0; i < 3; i++) assertTrue(BotRewards.claim(p, day, 3));
        assertFalse(BotRewards.claim(p, day, 3), "plafond atteint");
        PlayerProfile reloaded = ProfileCodec.decode(ProfileCodec.encode(p));
        assertFalse(BotRewards.claim(reloaded, day, 3), "le plafond survit à la sauvegarde");
        assertTrue(BotRewards.claim(reloaded, day.plusDays(1), 3), "nouveau jour : remis à zéro");
        assertEquals(1, reloaded.botRewardsToday());
    }
}
