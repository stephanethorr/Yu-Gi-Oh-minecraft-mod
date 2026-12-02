package com.ygocraft.core;

import com.ygocraft.core.booster.BoosterDefinition;
import com.ygocraft.core.booster.BoosterJsonParser;
import com.ygocraft.core.booster.BoosterOpener;
import com.ygocraft.core.booster.BoosterShop;
import com.ygocraft.core.booster.SealedBoosters;
import com.ygocraft.core.booster.ShopListing;
import com.ygocraft.core.catalog.CardPrinting;
import com.ygocraft.core.catalog.InMemoryCardCatalog;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.rules.UnlockPolicy;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Booster aléatoire de la boutique (moitié prix) et des coffres : ne mélange que ce qui est débloqué sur le serveur,
 * et suit automatiquement un changement de date de déblocage — aucune carte encore verrouillée ne peut sortir.
 */
class RandomBoosterShopTest {
    static final Path BOOSTERS = LobDataAndBotTest.DATA.resolve("boosters");
    static final Set<String> CLASSIC = Set.of("classic");

    static List<BoosterDefinition> boosters(String... files) throws Exception {
        List<BoosterDefinition> out = new ArrayList<>();
        for (String f : files)
            try (Reader r = Files.newBufferedReader(BOOSTERS.resolve(f + "_classic.json"), StandardCharsets.UTF_8)) {
                out.add(BoosterJsonParser.parseBooster("ygocraft:" + f + "_classic", r));
            }
        return out;
    }

    static BoosterOpener opener(InMemoryCardCatalog catalog, LocalDate date, Set<String> forceLock) throws Exception {
        return new BoosterOpener(catalog, new UnlockPolicy(date, Set.of(), forceLock), ShopTest.rarities());
    }

    /** Toutes les cartes sorties de {@code packs} Boosters aléatoires. */
    static Set<String> setsDrawn(BoosterDefinition random, BoosterOpener opener, InMemoryCardCatalog catalog, int packs) {
        Set<String> sets = new HashSet<>();
        SplittableRandom rng = new SplittableRandom(42);
        for (int i = 0; i < packs; i++)
            for (CardPrinting p : opener.open(random, rng)) sets.add(p.setCode());
        return sets;
    }

    @Test
    void randomBoosterOnlyMixesUnlockedSetsAndFollowsTheServerDate() throws Exception {
        InMemoryCardCatalog catalog = LobDataAndBotTest.loadSets("lob", "mrd", "lon");
        List<BoosterDefinition> defs = boosters("lob", "mrd", "lon");

        // après LOB, avant MRD : seul LOB
        BoosterOpener early = opener(catalog, LocalDate.of(2002, 4, 1), Set.of());
        BoosterDefinition r1 = ShopListing.randomBooster(defs, early, CLASSIC, Set.of()).orElseThrow();
        assertEquals(50, r1.price(), "moitié prix d'un booster à 100");
        assertEquals(Set.of("LOB"), setsDrawn(r1, early, catalog, 300));

        // le serveur avance sa date : MRD entre tout seul, LON pas encore
        BoosterOpener later = opener(catalog, LocalDate.of(2002, 7, 1), Set.of());
        BoosterDefinition r2 = ShopListing.randomBooster(defs, later, CLASSIC, Set.of()).orElseThrow();
        assertEquals(Set.of("LOB", "MRD"), setsDrawn(r2, later, catalog, 300));

        // un vieux Booster aléatoire (pool calculé avant) ouvert après un recul de date : le tirage refiltre
        assertEquals(Set.of("LOB"), setsDrawn(r2, early, catalog, 300), "jamais de carte encore verrouillée");

        // verrou forcé par la config : exclu même si la date est passée
        BoosterOpener forced = opener(catalog, LocalDate.of(2004, 1, 1), Set.of("MRD"));
        BoosterDefinition r3 = ShopListing.randomBooster(defs, forced, CLASSIC, Set.of()).orElseThrow();
        assertEquals(Set.of("LOB", "LON"), setsDrawn(r3, forced, catalog, 400));

        // un booster désactivé ou d'une catégorie non vendue n'y entre pas
        BoosterDefinition r4 = ShopListing.randomBooster(defs, forced, CLASSIC, Set.of("ygocraft:lon_classic")).orElseThrow();
        assertEquals(Set.of("LOB"), setsDrawn(r4, forced, catalog, 200));
        assertTrue(ShopListing.randomBooster(defs, forced, Set.of("event"), Set.of()).isEmpty());
        // rien de débloqué : pas de Booster aléatoire
        assertTrue(ShopListing.randomBooster(defs, opener(catalog, LocalDate.of(2001, 1, 1), Set.of()), CLASSIC, Set.of()).isEmpty());
        // désactivable par la config comme les autres
        assertTrue(ShopListing.randomBooster(defs, later, CLASSIC, Set.of(SealedBoosters.RANDOM_ID)).isEmpty());
    }

    @Test
    void theShopSellsTheRandomBoosterAtHalfPriceFirst() throws Exception {
        InMemoryCardCatalog catalog = LobDataAndBotTest.loadSets("lob", "mrd", "lon");
        List<BoosterDefinition> defs = boosters("lob", "mrd", "lon");
        BoosterOpener open = opener(catalog, LocalDate.of(2002, 7, 1), Set.of());
        List<Message.ShopItem> items = ShopListing.items(defs, open, CLASSIC, Set.of());
        Message.ShopItem random = items.getFirst();
        assertEquals(SealedBoosters.RANDOM_ID, random.id());
        assertEquals(50, random.price());
        assertFalse(random.locked());
        assertEquals(9, random.cardsPerPack());
        assertEquals(List.of(false, false, true), items.stream().skip(1).map(Message.ShopItem::locked).toList(),
                "LOB et MRD achetables, LON verrouillé");
        // aperçu du contenu : seulement des cartes débloquées
        var contents = ShopListing.contents(ShopListing.randomBooster(defs, open, CLASSIC, Set.of()).orElseThrow(), open, java.util.Map.of());
        assertFalse(contents.isEmpty());
        Set<Long> unlocked = new HashSet<>();
        Stream.of("LOB", "MRD").forEach(s -> catalog.printingsInSet(s).forEach(p -> unlocked.add(p.cardId())));
        for (var c : contents) assertTrue(unlocked.contains(c.cardId()), "aperçu : carte verrouillée " + c.cardId());
    }

    @Test
    void buyingRandomBoostersChargesHalfPriceAndGrantsOnlyUnlockedCards() throws Exception {
        InMemoryCardCatalog catalog = LobDataAndBotTest.loadSets("lob", "mrd", "lon");
        List<BoosterDefinition> defs = boosters("lob", "mrd", "lon");
        BoosterOpener open = opener(catalog, LocalDate.of(2002, 7, 1), Set.of());
        BoosterDefinition random = ShopListing.randomBooster(defs, open, CLASSIC, Set.of()).orElseThrow();
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        p.setWallet(1_000);
        BoosterShop.Purchase buy = new BoosterShop(open, CLASSIC).buy(p, random, 10, new SplittableRandom(7));
        assertTrue(buy.success(), "catégorie « random » toujours vendable : " + buy.errorKey());
        assertEquals(500, p.wallet(), "10 × 50");
        assertEquals(90, buy.cards().size());
        for (CardPrinting c : buy.cards()) assertNotEquals("LON", c.setCode(), "LON n'est pas encore sorti");
        // rien de débloqué : refusé, rien débité
        BoosterOpener none = opener(catalog, LocalDate.of(2001, 1, 1), Set.of());
        BoosterShop.Purchase refused = new BoosterShop(none, CLASSIC).buy(p, random, 1, new SplittableRandom(7));
        assertFalse(refused.success());
        assertEquals(BoosterShop.E_LOCKED, refused.errorKey());
        assertEquals(500, p.wallet());
    }

    @Test
    void everyBoosterShippedWithTheModIsInTheCreativeTab() throws Exception {
        Set<String> files = new HashSet<>();
        try (var s = Files.list(BOOSTERS)) {
            s.forEach(f -> files.add("ygocraft:" + f.getFileName().toString().replace(".json", "")));
        }
        assertEquals(files, new HashSet<>(SealedBoosters.BUNDLED.stream().map(SealedBoosters.Bundled::id).toList()),
                "ajouter la nouvelle extension à SealedBoosters.BUNDLED (onglet créatif)");
        for (SealedBoosters.Bundled b : SealedBoosters.BUNDLED)
            try (Reader r = Files.newBufferedReader(BOOSTERS.resolve(b.id().substring("ygocraft:".length()) + ".json"))) {
                assertTrue(BoosterJsonParser.parseBooster(b.id(), r).name().startsWith(b.setName()), b.id());
            }
    }
}
