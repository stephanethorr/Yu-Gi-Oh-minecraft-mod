package com.ygocraft.core;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.core.catalog.CardJsonParser;
import com.ygocraft.core.catalog.CardSetInfo;
import com.ygocraft.core.catalog.InMemoryCardCatalog;
import com.ygocraft.core.duel.SimpleBot;
import com.ygocraft.core.duel.TestDecks;
import com.ygocraft.engine.DuelConfig;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.SubmitResult;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.effect.CardScriptRegistry;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

/** Charge les VRAIES données du set LOB et fait jouer bot contre bot. */
class LobDataAndBotTest {
    static final Path DATA = Path.of("..", "mod", "src", "main", "resources", "data", "ygocraft", "ygocraft");

    @Test
    void metalRaidersDataIsValidAndLockedUntilItsReleaseDate() throws Exception {
        InMemoryCardCatalog.Builder b = InMemoryCardCatalog.builder();
        try (Reader r = Files.newBufferedReader(DATA.resolve("sets/mrd.json"), StandardCharsets.UTF_8)) {
            b.set(CardJsonParser.parseSet(r, "sets/mrd.json"));
        }
        long fusionsWithMaterials;
        try (Reader r = Files.newBufferedReader(DATA.resolve("cards/mrd.json"), StandardCharsets.UTF_8)) {
            var parsed = CardJsonParser.parseCards(r, "cards/mrd.json");
            assertEquals(144, parsed.cards().size());
            fusionsWithMaterials = parsed.cards().stream()
                    .filter(c -> c.isExtraDeck() && c.monster().namedMaterials().size() >= 2).count();
            parsed.cards().forEach(b::card);
            parsed.printings().forEach(b::printing);
            parsed.texts().forEach(b::texts);
        }
        assertEquals(15, fusionsWithMaterials, "les 15 Fusions ont leurs matériels");
        CardSetInfo mrd = b.build().set("MRD").orElseThrow();
        assertEquals(java.time.LocalDate.of(2002, 6, 26), mrd.releaseDate());
        // date du serveur par défaut (2002-03-08) : MRD n'est pas encore sortie
        var unlock = new com.ygocraft.core.rules.UnlockPolicy(java.time.LocalDate.of(2002, 3, 8), java.util.Set.of(), java.util.Set.of());
        assertFalse(unlock.isSetUnlocked(mrd));
    }

    static InMemoryCardCatalog loadLob() throws Exception {
        InMemoryCardCatalog.Builder b = InMemoryCardCatalog.builder();
        try (Reader r = Files.newBufferedReader(DATA.resolve("sets/lob.json"), StandardCharsets.UTF_8)) {
            b.set(CardJsonParser.parseSet(r, "sets/lob.json"));
        }
        try (Reader r = Files.newBufferedReader(DATA.resolve("cards/lob.json"), StandardCharsets.UTF_8)) {
            var parsed = CardJsonParser.parseCards(r, "cards/lob.json");
            parsed.cards().forEach(b::card);
            parsed.printings().forEach(b::printing);
            parsed.names().forEach(b::names);
            parsed.texts().forEach(b::texts);
        }
        return b.build();
    }

    @Test
    void collectionSearchFindsFrenchNamesWithOrWithoutAccents() throws Exception {
        InMemoryCardCatalog catalog = loadLob();
        java.util.Map<Long, Integer> owned = java.util.Map.of(39111158L, 1, 89631139L, 2, 46986414L, 1);
        for (String q : java.util.List.of("Dragon à Trois", "dragon a trois cornes", "TROIS CORNES", "Tri-Horned"))
            assertEquals(java.util.List.of(39111158L), com.ygocraft.core.profile.CollectionQuery.query(owned, catalog,
                    com.ygocraft.core.profile.CollectionQuery.Filter.ALL.withSearch(q), 0).entries().stream()
                    .map(e -> e.cardId()).toList(), q);
        assertEquals(2, com.ygocraft.core.profile.CollectionQuery.query(owned, catalog,
                com.ygocraft.core.profile.CollectionQuery.Filter.ALL.withSearch("dragon"), 0).matching(), "nom anglais et français");
        assertEquals("oeil", com.ygocraft.core.profile.CollectionQuery.Filter.fold("Œil"));
    }

    @Test
    void lobDataLoads() throws Exception {
        InMemoryCardCatalog catalog = loadLob();
        assertEquals(126, catalog.size());
        CardSetInfo lob = catalog.set("LOB").orElseThrow();
        assertEquals(java.time.LocalDate.of(2002, 3, 8), lob.releaseDate());
        CardData bewd = catalog.get(89631139L);
        assertEquals("Blue-Eyes White Dragon", bewd.name());
        assertEquals(3000, bewd.monster().atk());
        assertEquals("ultra_rare", catalog.printings(89631139L).getFirst().rarity());
        // Fusions : matériels nommés lus depuis le JSON (Flame Swordsman = Flame Manipulator + Masaki)
        assertEquals(java.util.List.of(34460851L, 44287299L), catalog.get(45231177L).monster().namedMaterials());
        assertEquals(10, catalog.printingsInSet("LOB").stream().map(p -> catalog.get(p.cardId())).distinct()
                .filter(c -> c.isExtraDeck() && !c.monster().namedMaterials().isEmpty()).count());
    }

    @Test
    void botsPlayFullDuelsWithRealCards() throws Exception {
        InMemoryCardCatalog catalog = loadLob();
        CardScriptRegistry scripts = new CardScriptRegistry();
        LobScripts.registerAll(scripts);
        for (long seed = 1; seed <= 20; seed++) {
            SplittableRandom rng = new SplittableRandom(seed);
            DuelEngine engine = new DuelEngine(catalog, scripts, DuelConfig.STANDARD, seed);
            engine.start(TestDecks.random(catalog, scripts, rng), TestDecks.random(catalog, scripts, rng), 0);
            int actions = 0;
            while (!engine.state().isOver() && actions < 5000) {
                int p = engine.pendingDecision().player();
                SubmitResult r = engine.submit(p, SimpleBot.choose(engine, p));
                if (!r.accepted()) r = engine.submit(p, new Action.NextPhase());
                if (!r.accepted()) r = engine.submit(p, new Action.Pass());
                assertTrue(r.accepted(), "le bot ne doit jamais rester bloqué (seed " + seed + ")");
                actions++;
            }
            assertTrue(engine.state().isOver(), "duel terminé (seed " + seed + ", " + actions + " actions)");
        }
    }

    /** LOB + MRD : catalogue complet des deux extensions (étape 22d-3). */
    static InMemoryCardCatalog loadLobAndMrd() throws Exception { return loadSets("lob", "mrd"); }

    /** Ces extensions + tous les produits spéciaux fournis ({@code "category": "special"} dans {@code sets/}). */
    static String[] withSpecials(String... sets) throws Exception {
        java.util.List<String> all = new java.util.ArrayList<>(java.util.List.of(sets));
        try (var files = Files.list(DATA.resolve("sets"))) {
            for (var f : files.sorted().toList())
                if (Files.readString(f).contains("\"category\": \"special\"")) all.add(f.getFileName().toString().replace(".json", ""));
        }
        return all.toArray(String[]::new);
    }

    static InMemoryCardCatalog loadSets(String... sets) throws Exception {
        InMemoryCardCatalog.Builder b = InMemoryCardCatalog.builder();
        for (String set : sets) {
            try (Reader r = Files.newBufferedReader(DATA.resolve("sets/" + set + ".json"), StandardCharsets.UTF_8)) {
                b.set(CardJsonParser.parseSet(r, "sets/" + set + ".json"));
            }
            try (Reader r = Files.newBufferedReader(DATA.resolve("cards/" + set + ".json"), StandardCharsets.UTF_8)) {
                var parsed = CardJsonParser.parseCards(r, "cards/" + set + ".json");
                parsed.cards().forEach(b::card);
                parsed.printings().forEach(b::printing);
                parsed.texts().forEach(b::texts);
            }
        }
        return b.build();
    }

    @Test
    void fiftyBotDuelsWithLobAndMrdRunWithoutEngineErrors() throws Exception {
        InMemoryCardCatalog catalog = loadLobAndMrd();
        CardScriptRegistry scripts = new CardScriptRegistry();
        LobScripts.registerAll(scripts);
        com.ygocraft.cards.mrd.MrdScripts.registerAll(scripts);
        int finished = 0;
        for (long seed = 101; seed <= 150; seed++) {
            SplittableRandom rng = new SplittableRandom(seed);
            DuelEngine engine = new DuelEngine(catalog, scripts, DuelConfig.STANDARD, seed);
            engine.start(TestDecks.random(catalog, scripts, rng), TestDecks.random(catalog, scripts, rng), (int) (seed % 2));
            int actions = 0;
            try {
                while (!engine.state().isOver() && actions < 6000) {
                    int p = engine.pendingDecision().player();
                    SubmitResult r = engine.submit(p, SimpleBot.choose(engine, p));
                    if (!r.accepted()) r = engine.submit(p, new Action.NextPhase());
                    if (!r.accepted()) r = engine.submit(p, new Action.Pass());
                    assertTrue(r.accepted(), "le bot ne doit jamais rester bloqué (seed " + seed + ", " + engine.pendingDecision() + ")");
                    actions++;
                }
            } catch (RuntimeException ex) {
                throw new AssertionError("erreur moteur (seed " + seed + ", action " + actions + ") : " + ex + " @ "
                        + java.util.Arrays.stream(ex.getStackTrace()).limit(6).map(Object::toString).toList(), ex);
            }
            if (engine.state().isOver()) finished++;
        }
        assertTrue(finished >= 48, "au moins 48 duels sur 50 vont jusqu'au bout : " + finished);
    }

    /** Spell Ruler (MRL) ajoutée : 50 duels entre bots avec LOB + MRD + MRL, sans erreur moteur (étape 22h4). */
    @Test
    void fiftyBotDuelsWithLobMrdAndMrlRunWithoutEngineErrors() throws Exception {
        InMemoryCardCatalog catalog = loadSets("lob", "mrd", "mrl");
        CardScriptRegistry scripts = new CardScriptRegistry();
        LobScripts.registerAll(scripts);
        com.ygocraft.cards.mrd.MrdScripts.registerAll(scripts);
        com.ygocraft.cards.mrl.MrlScripts.registerAll(scripts);
        int finished = 0;
        for (long seed = 201; seed <= 250; seed++) {
            SplittableRandom rng = new SplittableRandom(seed);
            DuelEngine engine = new DuelEngine(catalog, scripts, DuelConfig.STANDARD, seed);
            engine.start(TestDecks.random(catalog, scripts, rng), TestDecks.random(catalog, scripts, rng), (int) (seed % 2));
            int actions = 0;
            try {
                while (!engine.state().isOver() && actions < 6000) {
                    int p = engine.pendingDecision().player();
                    SubmitResult r = engine.submit(p, SimpleBot.choose(engine, p));
                    if (!r.accepted()) r = engine.submit(p, new Action.NextPhase());
                    if (!r.accepted()) r = engine.submit(p, new Action.Pass());
                    assertTrue(r.accepted(), "le bot ne doit jamais rester bloqué (seed " + seed + ", " + engine.pendingDecision() + ")");
                    actions++;
                }
            } catch (RuntimeException ex) {
                throw new AssertionError("erreur moteur (seed " + seed + ", action " + actions + ") : " + ex + " @ "
                        + java.util.Arrays.stream(ex.getStackTrace()).limit(6).map(Object::toString).toList(), ex);
            }
            if (engine.state().isOver()) finished++;
        }
        assertTrue(finished >= 48, "au moins 48 duels sur 50 vont jusqu'au bout : " + finished);
    }

    /** 50 par défaut ; -Dygocraft.duels=500 pour un essai plus long. */
    private static final int DUELS = Integer.getInteger("ygocraft.duels", 50);

    /** Pharaoh's Servant (PSV) ajoutée : 50 duels entre bots avec LOB + MRD + MRL + PSV, sans erreur moteur (étape 24b). */
    @Test
    void fiftyBotDuelsWithPsvRunWithoutEngineErrors() throws Exception {
        InMemoryCardCatalog catalog = loadSets("lob", "mrd", "mrl", "psv");
        CardScriptRegistry scripts = new CardScriptRegistry();
        LobScripts.registerAll(scripts);
        com.ygocraft.cards.mrd.MrdScripts.registerAll(scripts);
        com.ygocraft.cards.mrl.MrlScripts.registerAll(scripts);
        com.ygocraft.cards.psv.PsvScripts.registerAll(scripts);
        int finished = 0;
        for (long seed = 301; seed <= 300 + DUELS; seed++) {
            SplittableRandom rng = new SplittableRandom(seed);
            DuelEngine engine = new DuelEngine(catalog, scripts, DuelConfig.STANDARD, seed);
            engine.start(TestDecks.random(catalog, scripts, rng), TestDecks.random(catalog, scripts, rng), (int) (seed % 2));
            int actions = 0;
            try {
                while (!engine.state().isOver() && actions < 6000) {
                    int p = engine.pendingDecision().player();
                    SubmitResult r = engine.submit(p, SimpleBot.choose(engine, p));
                    if (!r.accepted()) r = engine.submit(p, new Action.NextPhase());
                    if (!r.accepted()) r = engine.submit(p, new Action.Pass());
                    assertTrue(r.accepted(), "le bot ne doit jamais rester bloqué (seed " + seed + ", " + engine.pendingDecision() + ")");
                    actions++;
                }
            } catch (RuntimeException ex) {
                throw new AssertionError("erreur moteur (seed " + seed + ", action " + actions + ") : " + ex + " @ "
                        + java.util.Arrays.stream(ex.getStackTrace()).limit(6).map(Object::toString).toList(), ex);
            }
            if (engine.state().isOver()) finished++;
        }
        assertTrue(finished >= DUELS - 2, "presque tous les duels vont jusqu'au bout : " + finished);
    }

    /** Labyrinth of Nightmare (LON) ajoutée : 50 duels entre bots avec les 6 extensions, sans erreur moteur (étape 24c). */
    @Test
    void fiftyBotDuelsWithLonRunWithoutEngineErrors() throws Exception {
        InMemoryCardCatalog catalog = loadSets("lob", "mrd", "mrl", "psv", "lon");
        CardScriptRegistry scripts = new CardScriptRegistry();
        LobScripts.registerAll(scripts);
        com.ygocraft.cards.mrd.MrdScripts.registerAll(scripts);
        com.ygocraft.cards.mrl.MrlScripts.registerAll(scripts);
        com.ygocraft.cards.psv.PsvScripts.registerAll(scripts);
        com.ygocraft.cards.lon.LonScripts.registerAll(scripts);
        int finished = 0;
        for (long seed = 2001; seed <= 2000 + DUELS; seed++) {
            SplittableRandom rng = new SplittableRandom(seed);
            DuelEngine engine = new DuelEngine(catalog, scripts, DuelConfig.STANDARD, seed);
            engine.start(TestDecks.random(catalog, scripts, rng), TestDecks.random(catalog, scripts, rng), (int) (seed % 2));
            int actions = 0;
            try {
                while (!engine.state().isOver() && actions < 6000) {
                    int p = engine.pendingDecision().player();
                    SubmitResult r = engine.submit(p, SimpleBot.choose(engine, p));
                    if (!r.accepted()) r = engine.submit(p, new Action.NextPhase());
                    if (!r.accepted()) r = engine.submit(p, new Action.Pass());
                    assertTrue(r.accepted(), "le bot ne doit jamais rester bloqué (seed " + seed + ", " + engine.pendingDecision() + ")");
                    actions++;
                }
            } catch (RuntimeException ex) {
                throw new AssertionError("erreur moteur (seed " + seed + ", action " + actions + ") : " + ex + " @ "
                        + java.util.Arrays.stream(ex.getStackTrace()).limit(6).map(Object::toString).toList(), ex);
            }
            if (engine.state().isOver()) finished++;
        }
        assertTrue(finished >= DUELS - 2, "presque tous les duels vont jusqu'au bout : " + finished);
    }

    /** Legacy of Darkness (LOD) ajoutée : 50 duels entre bots avec les 7 extensions, sans erreur moteur (étape 24d). */
    @Test
    void fiftyBotDuelsWithLodRunWithoutEngineErrors() throws Exception {
        InMemoryCardCatalog catalog = loadSets("lob", "mrd", "mrl", "psv", "lon", "lod");
        CardScriptRegistry scripts = new CardScriptRegistry();
        LobScripts.registerAll(scripts);
        com.ygocraft.cards.mrd.MrdScripts.registerAll(scripts);
        com.ygocraft.cards.mrl.MrlScripts.registerAll(scripts);
        com.ygocraft.cards.psv.PsvScripts.registerAll(scripts);
        com.ygocraft.cards.lon.LonScripts.registerAll(scripts);
        com.ygocraft.cards.lod.LodScripts.registerAll(scripts);
        int finished = 0;
        for (long seed = 3001; seed <= 3000 + DUELS; seed++) {
            SplittableRandom rng = new SplittableRandom(seed);
            DuelEngine engine = new DuelEngine(catalog, scripts, DuelConfig.STANDARD, seed);
            engine.start(TestDecks.random(catalog, scripts, rng), TestDecks.random(catalog, scripts, rng), (int) (seed % 2));
            int actions = 0;
            try {
                while (!engine.state().isOver() && actions < 6000) {
                    int p = engine.pendingDecision().player();
                    SubmitResult r = engine.submit(p, SimpleBot.choose(engine, p));
                    if (!r.accepted()) r = engine.submit(p, new Action.NextPhase());
                    if (!r.accepted()) r = engine.submit(p, new Action.Pass());
                    assertTrue(r.accepted(), "le bot ne doit jamais rester bloqué (seed " + seed + ", " + engine.pendingDecision() + ")");
                    actions++;
                }
            } catch (RuntimeException ex) {
                throw new AssertionError("erreur moteur (seed " + seed + ", action " + actions + ") : " + ex + " @ "
                        + java.util.Arrays.stream(ex.getStackTrace()).limit(6).map(Object::toString).toList(), ex);
            }
            if (engine.state().isOver()) finished++;
        }
        assertTrue(finished >= DUELS - 2, "presque tous les duels vont jusqu'au bout : " + finished);
    }

    /** Pharaonic Guardian (PGD) ajoutée : 50 duels entre bots avec les 8 extensions, sans erreur moteur (étape 24e). */
    @Test
    void fiftyBotDuelsWithPgdRunWithoutEngineErrors() throws Exception {
        InMemoryCardCatalog catalog = loadSets("lob", "mrd", "mrl", "psv", "lon", "lod", "pgd");
        CardScriptRegistry scripts = new CardScriptRegistry();
        LobScripts.registerAll(scripts);
        com.ygocraft.cards.mrd.MrdScripts.registerAll(scripts);
        com.ygocraft.cards.mrl.MrlScripts.registerAll(scripts);
        com.ygocraft.cards.psv.PsvScripts.registerAll(scripts);
        com.ygocraft.cards.lon.LonScripts.registerAll(scripts);
        com.ygocraft.cards.lod.LodScripts.registerAll(scripts);
        com.ygocraft.cards.pgd.PgdScripts.registerAll(scripts);
        int finished = 0;
        for (long seed = 4001; seed <= 4000 + DUELS; seed++) {
            SplittableRandom rng = new SplittableRandom(seed);
            DuelEngine engine = new DuelEngine(catalog, scripts, DuelConfig.STANDARD, seed);
            engine.start(TestDecks.random(catalog, scripts, rng), TestDecks.random(catalog, scripts, rng), (int) (seed % 2));
            int actions = 0;
            try {
                while (!engine.state().isOver() && actions < 6000) {
                    int p = engine.pendingDecision().player();
                    SubmitResult r = engine.submit(p, SimpleBot.choose(engine, p));
                    if (!r.accepted()) r = engine.submit(p, new Action.NextPhase());
                    if (!r.accepted()) r = engine.submit(p, new Action.Pass());
                    assertTrue(r.accepted(), "le bot ne doit jamais rester bloqué (seed " + seed + ", " + engine.pendingDecision() + ")");
                    actions++;
                }
            } catch (RuntimeException ex) {
                throw new AssertionError("erreur moteur (seed " + seed + ", action " + actions + ") : " + ex + " @ "
                        + java.util.Arrays.stream(ex.getStackTrace()).limit(6).map(Object::toString).toList(), ex);
            }
            if (engine.state().isOver()) finished++;
        }
        assertTrue(finished >= DUELS - 2, "presque tous les duels vont jusqu'au bout : " + finished);
    }

    /** Magician's Force (MFC) ajoutée : 50 duels entre bots avec les 9 extensions, sans erreur moteur (étape 24f). */
    @Test
    void fiftyBotDuelsWithMfcRunWithoutEngineErrors() throws Exception {
        InMemoryCardCatalog catalog = loadSets("lob", "mrd", "mrl", "psv", "lon", "lod", "pgd", "mfc");
        CardScriptRegistry scripts = new CardScriptRegistry();
        LobScripts.registerAll(scripts);
        com.ygocraft.cards.mrd.MrdScripts.registerAll(scripts);
        com.ygocraft.cards.mrl.MrlScripts.registerAll(scripts);
        com.ygocraft.cards.psv.PsvScripts.registerAll(scripts);
        com.ygocraft.cards.lon.LonScripts.registerAll(scripts);
        com.ygocraft.cards.lod.LodScripts.registerAll(scripts);
        com.ygocraft.cards.pgd.PgdScripts.registerAll(scripts);
        com.ygocraft.cards.mfc.MfcScripts.registerAll(scripts);
        int finished = 0;
        for (long seed = 5001; seed <= 5000 + DUELS; seed++) {
            SplittableRandom rng = new SplittableRandom(seed);
            DuelEngine engine = new DuelEngine(catalog, scripts, DuelConfig.STANDARD, seed);
            engine.start(TestDecks.random(catalog, scripts, rng), TestDecks.random(catalog, scripts, rng), (int) (seed % 2));
            int actions = 0;
            try {
                while (!engine.state().isOver() && actions < 6000) {
                    int p = engine.pendingDecision().player();
                    SubmitResult r = engine.submit(p, SimpleBot.choose(engine, p));
                    if (!r.accepted()) r = engine.submit(p, new Action.NextPhase());
                    if (!r.accepted()) r = engine.submit(p, new Action.Pass());
                    assertTrue(r.accepted(), "le bot ne doit jamais rester bloqué (seed " + seed + ", " + engine.pendingDecision() + ")");
                    actions++;
                }
            } catch (RuntimeException ex) {
                throw new AssertionError("erreur moteur (seed " + seed + ", action " + actions + ") : " + ex + " @ "
                        + java.util.Arrays.stream(ex.getStackTrace()).limit(6).map(Object::toString).toList(), ex);
            }
            if (engine.state().isOver()) finished++;
        }
        assertTrue(finished >= DUELS - 2, "presque tous les duels vont jusqu'au bout : " + finished);
    }

    /** Dark Crisis (DCR) ajoutée : 50 duels entre bots avec les 10 extensions, sans erreur moteur (étape 24g-6). */
    @Test
    void fiftyBotDuelsWithDcrRunWithoutEngineErrors() throws Exception {
        InMemoryCardCatalog catalog = loadSets("lob", "mrd", "mrl", "psv", "lon", "lod", "pgd", "mfc", "dcr");
        CardScriptRegistry scripts = new CardScriptRegistry();
        LobScripts.registerAll(scripts);
        com.ygocraft.cards.mrd.MrdScripts.registerAll(scripts);
        com.ygocraft.cards.mrl.MrlScripts.registerAll(scripts);
        com.ygocraft.cards.psv.PsvScripts.registerAll(scripts);
        com.ygocraft.cards.lon.LonScripts.registerAll(scripts);
        com.ygocraft.cards.lod.LodScripts.registerAll(scripts);
        com.ygocraft.cards.pgd.PgdScripts.registerAll(scripts);
        com.ygocraft.cards.mfc.MfcScripts.registerAll(scripts);
        com.ygocraft.cards.dcr.DcrScripts.registerAll(scripts);
        int finished = 0;
        for (long seed = 6001; seed <= 6000 + DUELS; seed++) {
            SplittableRandom rng = new SplittableRandom(seed);
            DuelEngine engine = new DuelEngine(catalog, scripts, DuelConfig.STANDARD, seed);
            engine.start(TestDecks.random(catalog, scripts, rng), TestDecks.random(catalog, scripts, rng), (int) (seed % 2));
            int actions = 0;
            try {
                while (!engine.state().isOver() && actions < 6000) {
                    int p = engine.pendingDecision().player();
                    SubmitResult r = engine.submit(p, SimpleBot.choose(engine, p));
                    if (!r.accepted()) r = engine.submit(p, new Action.NextPhase());
                    if (!r.accepted()) r = engine.submit(p, new Action.Pass());
                    assertTrue(r.accepted(), "le bot ne doit jamais rester bloqué (seed " + seed + ", " + engine.pendingDecision() + ")");
                    actions++;
                }
            } catch (RuntimeException ex) {
                throw new AssertionError("erreur moteur (seed " + seed + ", action " + actions + ") : " + ex + " @ "
                        + java.util.Arrays.stream(ex.getStackTrace()).limit(6).map(Object::toString).toList(), ex);
            }
            if (engine.state().isOver()) finished++;
        }
        assertTrue(finished >= DUELS - 2, "presque tous les duels vont jusqu'au bout : " + finished);
    }

    /** Invasion of Chaos (IOC) ajoutée : 50 duels entre bots avec les 11 extensions, sans erreur moteur (étape 24h-6). */
    @Test
    void fiftyBotDuelsWithIocRunWithoutEngineErrors() throws Exception {
        InMemoryCardCatalog catalog = loadSets("lob", "mrd", "mrl", "psv", "lon", "lod", "pgd", "mfc", "dcr", "ioc");
        CardScriptRegistry scripts = new CardScriptRegistry();
        LobScripts.registerAll(scripts);
        com.ygocraft.cards.mrd.MrdScripts.registerAll(scripts);
        com.ygocraft.cards.mrl.MrlScripts.registerAll(scripts);
        com.ygocraft.cards.psv.PsvScripts.registerAll(scripts);
        com.ygocraft.cards.lon.LonScripts.registerAll(scripts);
        com.ygocraft.cards.lod.LodScripts.registerAll(scripts);
        com.ygocraft.cards.pgd.PgdScripts.registerAll(scripts);
        com.ygocraft.cards.mfc.MfcScripts.registerAll(scripts);
        com.ygocraft.cards.dcr.DcrScripts.registerAll(scripts);
        com.ygocraft.cards.ioc.IocScripts.registerAll(scripts);
        int finished = 0;
        for (long seed = 7001; seed <= 7000 + DUELS; seed++) {
            SplittableRandom rng = new SplittableRandom(seed);
            DuelEngine engine = new DuelEngine(catalog, scripts, DuelConfig.STANDARD, seed);
            engine.start(TestDecks.random(catalog, scripts, rng), TestDecks.random(catalog, scripts, rng), (int) (seed % 2));
            int actions = 0;
            try {
                while (!engine.state().isOver() && actions < 6000) {
                    int p = engine.pendingDecision().player();
                    SubmitResult r = engine.submit(p, SimpleBot.choose(engine, p));
                    if (!r.accepted()) r = engine.submit(p, new Action.NextPhase());
                    if (!r.accepted()) r = engine.submit(p, new Action.Pass());
                    assertTrue(r.accepted(), "le bot ne doit jamais rester bloqué (seed " + seed + ", " + engine.pendingDecision() + ")");
                    actions++;
                }
            } catch (RuntimeException ex) {
                throw new AssertionError("erreur moteur (seed " + seed + ", action " + actions + ") : " + ex + " @ "
                        + java.util.Arrays.stream(ex.getStackTrace()).limit(6).map(Object::toString).toList(), ex);
            }
            if (engine.state().isOver()) finished++;
        }
        assertTrue(finished >= DUELS - 2, "presque tous les duels vont jusqu'au bout : " + finished);
    }

    /** Dernière extension ajoutée (SHVI) : 50 duels entre bots avec les 80 extensions, sans erreur moteur. */
    @Test
    void fiftyBotDuelsWithLatestSetsRunWithoutEngineErrors() throws Exception {
        InMemoryCardCatalog catalog = loadSets(withSpecials("lob", "mrd", "mrl", "psv", "lon", "lod", "pgd", "mfc", "dcr", "ioc", "ast", "sod", "rds", "fet", "tlm", "crv", "een", "soi", "eoj", "potd", "cdip", "ston", "fotb", "taev", "glas", "ptdn", "lodt", "tdgs", "csoc", "crms", "rgbt", "anpr", "sovr", "abpf", "tshd", "drev", "stbl", "dp10", "stor", "ha04", "exvc", "dp11", "dt05", "genf", "dt05b", "phsw", "ha05", "orcs", "dt06", "gaov", "dt06c", "ha06", "redu", "dt07", "abyr", "cblz", "dt07b", "ha07", "ltgy", "numh", "jotl", "shsp", "lval", "drlg", "prio", "duea", "nech", "sece", "thsf", "wsup", "cros", "dpbc", "drl2", "core", "hsrd", "docs", "bosh", "wira", "mil1", "shvi"));
        CardScriptRegistry scripts = new CardScriptRegistry();
        LobScripts.registerAll(scripts);
        com.ygocraft.cards.mrd.MrdScripts.registerAll(scripts);
        com.ygocraft.cards.mrl.MrlScripts.registerAll(scripts);
        com.ygocraft.cards.psv.PsvScripts.registerAll(scripts);
        com.ygocraft.cards.lon.LonScripts.registerAll(scripts);
        com.ygocraft.cards.lod.LodScripts.registerAll(scripts);
        com.ygocraft.cards.pgd.PgdScripts.registerAll(scripts);
        com.ygocraft.cards.mfc.MfcScripts.registerAll(scripts);
        com.ygocraft.cards.dcr.DcrScripts.registerAll(scripts);
        com.ygocraft.cards.ioc.IocScripts.registerAll(scripts);
        com.ygocraft.cards.ast.AstScripts.registerAll(scripts);
        com.ygocraft.cards.sod.SodScripts.registerAll(scripts);
        com.ygocraft.cards.rds.RdsScripts.registerAll(scripts);
        com.ygocraft.cards.fet.FetScripts.registerAll(scripts);
        com.ygocraft.cards.tlm.TlmScripts.registerAll(scripts);
        com.ygocraft.cards.crv.CrvScripts.registerAll(scripts);
        com.ygocraft.cards.een.EenScripts.registerAll(scripts);
        com.ygocraft.cards.soi.SoiScripts.registerAll(scripts);
        com.ygocraft.cards.eoj.EojScripts.registerAll(scripts);
        com.ygocraft.cards.potd.PotdScripts.registerAll(scripts);
        com.ygocraft.cards.cdip.CdipScripts.registerAll(scripts);
        com.ygocraft.cards.ston.StonScripts.registerAll(scripts);
        com.ygocraft.cards.fotb.FotbScripts.registerAll(scripts);
        com.ygocraft.cards.taev.TaevScripts.registerAll(scripts);
        com.ygocraft.cards.glas.GlasScripts.registerAll(scripts);
        com.ygocraft.cards.lodt.LodtScripts.registerAll(scripts);
        com.ygocraft.cards.tdgs.TdgsScripts.registerAll(scripts);
        com.ygocraft.cards.csoc.CsocScripts.registerAll(scripts);
        com.ygocraft.cards.fusion.FusionScripts.register(scripts);
        com.ygocraft.cards.special.SpecialScripts.registerAll(scripts);
        com.ygocraft.cards.crms.CrmsScripts.registerAll(scripts);
        com.ygocraft.cards.rgbt.RgbtScripts.registerAll(scripts);
        com.ygocraft.cards.anpr.AnprScripts.registerAll(scripts);
        com.ygocraft.cards.sovr.SovrScripts.registerAll(scripts);
        com.ygocraft.cards.abpf.AbpfScripts.registerAll(scripts);
        com.ygocraft.cards.tshd.TshdScripts.registerAll(scripts);
        com.ygocraft.cards.drev.DrevScripts.registerAll(scripts);
        com.ygocraft.cards.stbl.StblScripts.registerAll(scripts);
        com.ygocraft.cards.dp10.Dp10Scripts.registerAll(scripts);
        com.ygocraft.cards.stor.StorScripts.registerAll(scripts);
        com.ygocraft.cards.ha04.Ha04Scripts.registerAll(scripts);
        com.ygocraft.cards.exvc.ExvcScripts.registerAll(scripts);
        com.ygocraft.cards.dp11.Dp11Scripts.registerAll(scripts);
        com.ygocraft.cards.dt05.Dt05Scripts.registerAll(scripts);
        com.ygocraft.cards.genf.GenfScripts.registerAll(scripts);
        com.ygocraft.cards.dt05b.Dt05bScripts.registerAll(scripts);
        com.ygocraft.cards.phsw.PhswScripts.registerAll(scripts);
        com.ygocraft.cards.ha05.Ha05Scripts.registerAll(scripts);
        com.ygocraft.cards.orcs.OrcsScripts.registerAll(scripts);
        com.ygocraft.cards.dt06.Dt06Scripts.registerAll(scripts);
        com.ygocraft.cards.gaov.GaovScripts.registerAll(scripts);
        com.ygocraft.cards.dt06c.Dt06cScripts.registerAll(scripts);
        com.ygocraft.cards.ha06.Ha06Scripts.registerAll(scripts);
        com.ygocraft.cards.redu.ReduScripts.registerAll(scripts);
        com.ygocraft.cards.dt07.Dt07Scripts.registerAll(scripts);
        com.ygocraft.cards.abyr.AbyrScripts.registerAll(scripts);
        com.ygocraft.cards.cblz.CblzScripts.registerAll(scripts);
        com.ygocraft.cards.dt07b.Dt07bScripts.registerAll(scripts);
        com.ygocraft.cards.ha07.Ha07Scripts.registerAll(scripts);
        com.ygocraft.cards.ltgy.LtgyScripts.registerAll(scripts);
        com.ygocraft.cards.numh.NumhScripts.registerAll(scripts);
        com.ygocraft.cards.jotl.JotlScripts.registerAll(scripts);
        com.ygocraft.cards.shsp.ShspScripts.registerAll(scripts);
        com.ygocraft.cards.lval.LvalScripts.registerAll(scripts);
        com.ygocraft.cards.drlg.DrlgScripts.registerAll(scripts);
        com.ygocraft.cards.prio.PrioScripts.registerAll(scripts);
        com.ygocraft.cards.duea.DueaScripts.registerAll(scripts);
        com.ygocraft.cards.nech.NechScripts.registerAll(scripts);
        com.ygocraft.cards.sece.SeceScripts.registerAll(scripts);
        com.ygocraft.cards.thsf.ThsfScripts.registerAll(scripts);
        com.ygocraft.cards.wsup.WsupScripts.registerAll(scripts);
        com.ygocraft.cards.cros.CrosScripts.registerAll(scripts);
        com.ygocraft.cards.dpbc.DpbcScripts.registerAll(scripts);
        com.ygocraft.cards.drl2.Drl2Scripts.registerAll(scripts);
        com.ygocraft.cards.core.CoreScripts.registerAll(scripts);
        com.ygocraft.cards.hsrd.HsrdScripts.registerAll(scripts);
        com.ygocraft.cards.docs.DocsScripts.registerAll(scripts);
        com.ygocraft.cards.bosh.BoshScripts.registerAll(scripts);
        com.ygocraft.cards.wira.WiraScripts.registerAll(scripts);
        com.ygocraft.cards.mil1.Mil1Scripts.registerAll(scripts);
        com.ygocraft.cards.shvi.ShviScripts.registerAll(scripts);
        int finished = 0;
        for (long seed = 8001; seed <= 8000 + DUELS; seed++) {
            SplittableRandom rng = new SplittableRandom(seed);
            DuelEngine engine = new DuelEngine(catalog, scripts, DuelConfig.STANDARD, seed);
            engine.start(TestDecks.random(catalog, scripts, rng), TestDecks.random(catalog, scripts, rng), (int) (seed % 2));
            int actions = 0;
            try {
                while (!engine.state().isOver() && actions < 6000) {
                    int p = engine.pendingDecision().player();
                    SubmitResult r = engine.submit(p, SimpleBot.choose(engine, p));
                    if (!r.accepted()) r = engine.submit(p, new Action.NextPhase());
                    if (!r.accepted()) r = engine.submit(p, new Action.Pass());
                    assertTrue(r.accepted(), "le bot ne doit jamais rester bloqué (seed " + seed + ", " + engine.pendingDecision() + ")");
                    actions++;
                }
            } catch (RuntimeException ex) {
                throw new AssertionError("erreur moteur (seed " + seed + ", action " + actions + ") : " + ex + " @ "
                        + java.util.Arrays.stream(ex.getStackTrace()).limit(6).map(Object::toString).toList(), ex);
            }
            if (engine.state().isOver()) finished++;
        }
        assertTrue(finished >= DUELS - 2, "presque tous les duels vont jusqu'au bout : " + finished);
    }
}
