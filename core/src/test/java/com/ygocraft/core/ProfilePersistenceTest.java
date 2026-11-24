package com.ygocraft.core;

import com.ygocraft.core.booster.BoosterDefinition;
import com.ygocraft.core.booster.BoosterJsonParser;
import com.ygocraft.core.booster.BoosterOpener;
import com.ygocraft.core.booster.RarityDefinition;
import com.ygocraft.core.catalog.InMemoryCardCatalog;
import com.ygocraft.core.deck.Deck;
import com.ygocraft.core.profile.FileProfileStore;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.profile.ProfileCodec;
import com.ygocraft.core.profile.StarterKit;
import com.ygocraft.core.rules.UnlockPolicy;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ProfilePersistenceTest {

    @Test
    void codecRoundTrip() {
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        p.addCards(89631139L, 3);
        p.addCards(46986414L, 1);
        p.setWallet(1234);
        p.putDeck(new Deck("d1", "Dragons", List.of(89631139L, 89631139L), List.of(), List.of(46986414L)));
        p.setActiveDeck("d1");
        p.markStarterGranted();

        PlayerProfile back = ProfileCodec.decode(ProfileCodec.encode(p));
        assertEquals(p.uuid(), back.uuid());
        assertEquals(3, back.count(89631139L));
        assertEquals(1234, back.wallet());
        assertEquals(p.decks().get("d1"), back.decks().get("d1"));
        assertEquals("d1", back.activeDeckId());
        assertTrue(back.starterGranted());
        assertFalse(back.isDirty(), "un profil fraîchement chargé n'a rien à sauvegarder");
    }

    @Test
    void fileStoreSavesAtomicallyAndReloads() throws Exception {
        Path dir = Files.createTempDirectory("ygocraft-profiles");
        UUID id = UUID.randomUUID();
        try (FileProfileStore store = new FileProfileStore(dir)) {
            PlayerProfile fresh = store.load(id).get();
            assertEquals(0, fresh.totalCards(), "joueur inconnu → profil vide");
            fresh.addCards(1L, 2);
            fresh.setWallet(50);
            store.save(fresh).get();
            assertTrue(Files.exists(dir.resolve(id + ".json")));
            assertFalse(Files.exists(dir.resolve(id + ".json.tmp")), "pas de fichier temporaire résiduel");
            PlayerProfile again = store.load(id).get();
            assertEquals(2, again.count(1L));
            assertEquals(50, again.wallet());
        }
    }

    @Test
    void corruptProfileIsSetAsideNotOverwritten() throws Exception {
        Path dir = Files.createTempDirectory("ygocraft-profiles");
        UUID id = UUID.randomUUID();
        Files.writeString(dir.resolve(id + ".json"), "{ pas du json");
        try (FileProfileStore store = new FileProfileStore(dir)) {
            try {
                store.load(id).get();
                fail("un profil corrompu doit lever une erreur");
            } catch (java.util.concurrent.ExecutionException expected) {
                // ok
            }
        }
        try (var files = Files.list(dir)) {
            assertTrue(files.anyMatch(f -> f.getFileName().toString().contains(".corrupt-")));
        }
    }

    @Test
    void starterKitIsGrantedOnlyOnce() throws Exception {
        InMemoryCardCatalog catalog = LobDataAndBotTest.loadLob();
        Map<String, RarityDefinition> rarities;
        BoosterDefinition lob;
        try (Reader r = Files.newBufferedReader(LobDataAndBotTest.DATA.resolve("rarities/tcg_standard.json"), StandardCharsets.UTF_8)) {
            rarities = BoosterJsonParser.parseRarities(r);
        }
        try (Reader r = Files.newBufferedReader(LobDataAndBotTest.DATA.resolve("boosters/lob_classic.json"), StandardCharsets.UTF_8)) {
            lob = BoosterJsonParser.parseBooster("ygocraft:lob_classic", r);
        }
        assertEquals(9, lob.slots().stream().mapToInt(BoosterDefinition.Slot::count).sum());
        BoosterOpener opener = new BoosterOpener(catalog, UnlockPolicy.everythingUnlocked(), rarities);

        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        var cards = StarterKit.grantIfNeeded(p, StarterKit.Settings.DEFAULT, opener, lob, new SplittableRandom(3));
        assertEquals(27, cards.size(), "3 boosters de 9 cartes");
        assertEquals(27, p.totalCards());
        assertEquals(500, p.wallet());
        assertTrue(StarterKit.grantIfNeeded(p, StarterKit.Settings.DEFAULT, opener, lob, new SplittableRandom(3)).isEmpty());
        assertEquals(500, p.wallet(), "jamais donné deux fois");
    }
}
