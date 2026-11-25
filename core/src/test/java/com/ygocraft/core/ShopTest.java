package com.ygocraft.core;

import com.ygocraft.core.booster.BoosterDefinition;
import com.ygocraft.core.booster.BoosterJsonParser;
import com.ygocraft.core.booster.BoosterOpener;
import com.ygocraft.core.booster.BoosterShop;
import com.ygocraft.core.booster.RarityDefinition;
import com.ygocraft.core.booster.ShopListing;
import com.ygocraft.core.catalog.InMemoryCardCatalog;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.ProtocolCodec;
import com.ygocraft.core.rules.UnlockPolicy;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ShopTest {

    static Map<String, RarityDefinition> rarities() throws Exception {
        try (Reader r = Files.newBufferedReader(LobDataAndBotTest.DATA.resolve("rarities/tcg_standard.json"), StandardCharsets.UTF_8)) {
            return BoosterJsonParser.parseRarities(r);
        }
    }

    static BoosterDefinition lob() throws Exception {
        try (Reader r = Files.newBufferedReader(LobDataAndBotTest.DATA.resolve("boosters/lob_classic.json"), StandardCharsets.UTF_8)) {
            return BoosterJsonParser.parseBooster("ygocraft:lob_classic", r);
        }
    }

    @Test
    void listingShowsOnlyUnlockedClassicBoostersWithOdds() throws Exception {
        InMemoryCardCatalog catalog = LobDataAndBotTest.loadLob();
        BoosterDefinition lob = lob();
        BoosterOpener open = new BoosterOpener(catalog, UnlockPolicy.everythingUnlocked(), rarities());
        List<Message.ShopItem> items = ShopListing.items(List.of(lob), open, Set.of("classic"), Set.of());
        assertEquals(1, items.size());
        Message.ShopItem item = items.getFirst();
        assertEquals(100, item.price());
        assertEquals(9, item.cardsPerPack());
        assertEquals("rare", item.odds().getFirst().rarity(), "la rareté la plus probable du slot rare d'abord");
        assertEquals(1000, item.odds().stream().mapToInt(Message.RarityOdds::permille).sum(), 2);

        // pas débloqué (date avant la sortie du LOB), désactivé, ou catégorie non autorisée → absent
        BoosterOpener locked = new BoosterOpener(catalog, new UnlockPolicy(LocalDate.of(2001, 1, 1), Set.of(), Set.of()), rarities());
        assertTrue(ShopListing.items(List.of(lob), locked, Set.of("classic"), Set.of()).isEmpty());
        assertTrue(ShopListing.items(List.of(lob), open, Set.of("classic"), Set.of("ygocraft:lob_classic")).isEmpty());
        assertTrue(ShopListing.items(List.of(lob), open, Set.of("event"), Set.of()).isEmpty());
    }

    @Test
    void buyingDebitsAndAddsNineCardsAtomically() throws Exception {
        InMemoryCardCatalog catalog = LobDataAndBotTest.loadLob();
        BoosterShop shop = new BoosterShop(new BoosterOpener(catalog, UnlockPolicy.everythingUnlocked(), rarities()), Set.of("classic"));
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        p.setWallet(150);
        BoosterShop.Purchase ok = shop.buy(p, lob(), new SplittableRandom(1));
        assertTrue(ok.success());
        assertEquals(9, ok.cards().size());
        assertEquals(50, p.wallet());
        assertEquals(9, p.totalCards());
        BoosterShop.Purchase broke = shop.buy(p, lob(), new SplittableRandom(2));
        assertFalse(broke.success(), "solde insuffisant");
        assertEquals(BoosterShop.E_FUNDS, broke.errorKey());
        assertEquals(50, p.wallet());
        assertEquals(9, p.totalCards(), "rien n'a changé");
    }

    @Test
    void shopMessagesSurviveTheCodec() {
        var state = new Message.ShopState(true, 400, List.of(new Message.ShopItem("ygocraft:lob_classic", "LOB", 100, 89631139L, 9,
                List.of(new Message.RarityOdds("rare", 722), new Message.RarityOdds("secret_rare", 28)))), "");
        assertEquals(state, ProtocolCodec.decode(ProtocolCodec.encode(state)));
        var opened = new Message.BoosterOpened("ygocraft:lob_classic", 300, List.of(new Message.OpenedCard(89631139L, "ultra_rare")));
        assertEquals(opened, ProtocolCodec.decode(ProtocolCodec.encode(opened)));
        assertEquals(new Message.BuyBooster("x"), ProtocolCodec.decodeFromClient(ProtocolCodec.encode(new Message.BuyBooster("x"))));
    }
}
