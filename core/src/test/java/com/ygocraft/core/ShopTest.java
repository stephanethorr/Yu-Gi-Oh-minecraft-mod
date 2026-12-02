package com.ygocraft.core;

import com.ygocraft.core.booster.BoosterDefinition;
import com.ygocraft.core.booster.BoosterJsonParser;
import com.ygocraft.core.booster.BoosterOpener;
import com.ygocraft.core.booster.BoosterShop;
import com.ygocraft.core.booster.RarityDefinition;
import com.ygocraft.core.booster.SealedBoosters;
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
        assertEquals(2, items.size(), "le booster + le Booster aléatoire en tête");
        assertEquals(SealedBoosters.RANDOM_ID, items.getFirst().id());
        Message.ShopItem item = items.get(1);
        assertEquals(100, item.price());
        assertEquals(9, item.cardsPerPack());
        assertEquals("rare", item.odds().getFirst().rarity(), "la rareté la plus probable du slot rare d'abord");
        assertEquals(1000, item.odds().stream().mapToInt(Message.RarityOdds::permille).sum(), 2);

        assertFalse(item.locked());

        // pas débloqué (date avant la sortie du LOB) → montré grisé avec un cadenas, mais pas achetable
        BoosterOpener locked = new BoosterOpener(catalog, new UnlockPolicy(LocalDate.of(2001, 1, 1), Set.of(), Set.of()), rarities());
        List<Message.ShopItem> lockedItems = ShopListing.items(List.of(lob), locked, Set.of("classic"), Set.of());
        assertEquals(1, lockedItems.size(), "un booster verrouillé reste visible ; pas de Booster aléatoire sans rien de débloqué");
        assertTrue(lockedItems.getFirst().locked());
        assertEquals(item.coverCard(), lockedItems.getFirst().coverCard(), "même couverture que débloqué");
        assertEquals(item.price(), lockedItems.getFirst().price());
        PlayerProfile rich = new PlayerProfile(UUID.randomUUID());
        rich.setWallet(10_000);
        BoosterShop.Purchase refused = new BoosterShop(locked, Set.of("classic")).buy(rich, lob, 1, new SplittableRandom(3));
        assertFalse(refused.success(), "le serveur refuse l'achat d'un booster verrouillé");
        assertEquals(BoosterShop.E_LOCKED, refused.errorKey());
        assertEquals(10_000, rich.wallet(), "rien n'est débité");
        assertEquals(0, rich.totalCards());
        assertTrue(ShopListing.contents(lob, locked, Map.of()).isEmpty(), "aucun aperçu du contenu tant que c'est verrouillé");
        // forcé verrouillé par la config (force_lock) : pareil
        BoosterOpener forced = new BoosterOpener(catalog, new UnlockPolicy(LocalDate.MAX, Set.of(), Set.of("LOB")), rarities());
        assertTrue(ShopListing.items(List.of(lob), forced, Set.of("classic"), Set.of()).getFirst().locked());
        // les achetables passent devant, puis par nom
        BoosterDefinition other = new BoosterDefinition("ygocraft:aaa", "AAA", "classic", 100, List.of("LOB"), lob.slots(), "");
        BoosterDefinition ghost = new BoosterDefinition("ygocraft:zzz", "ZZZ", "classic", 100, List.of("NOPE"), lob.slots(), "");
        List<Message.ShopItem> mixed = ShopListing.items(List.of(lob, other, ghost),
                new BoosterOpener(catalog, new UnlockPolicy(LocalDate.MAX, Set.of(), Set.of()), rarities()), Set.of("classic"), Set.of());
        assertEquals(List.of("Random Booster", "AAA", lob.name()), mixed.stream().map(Message.ShopItem::name).toList(),
                "un booster sans aucune carte connue n'est pas montré");
        // désactivé, ou catégorie non autorisée → absent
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
    void bulkBuyingIsAllOrNothingAndMaxUsesTheWallet() throws Exception {
        InMemoryCardCatalog catalog = LobDataAndBotTest.loadLob();
        BoosterShop shop = new BoosterShop(new BoosterOpener(catalog, UnlockPolicy.everythingUnlocked(), rarities()), Set.of("classic"));
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        p.setWallet(730);                                               // 7 boosters à 100 (+ 30 de reste)
        assertEquals(7, BoosterShop.maxAffordable(p.wallet(), lob().price()));
        // x10 : pas assez pour TOUT le lot → refusé, rien n'est débité ni ajouté
        BoosterShop.Purchase ten = shop.buy(p, lob(), 10, new SplittableRandom(3));
        assertFalse(ten.success());
        assertEquals(BoosterShop.E_FUNDS, ten.errorKey());
        assertEquals(730, p.wallet());
        assertEquals(0, p.totalCards());
        // x5 : 5 paquets de 9 cartes
        BoosterShop.Purchase five = shop.buy(p, lob(), 5, new SplittableRandom(4));
        assertTrue(five.success());
        assertEquals(5, five.packs());
        assertEquals(45, five.cards().size());
        assertEquals(230, p.wallet());
        assertEquals(45, p.totalCards());
        // x Max : 2 paquets (230 / 100), le reste du solde est gardé
        BoosterShop.Purchase max = shop.buy(p, lob(), 0, new SplittableRandom(5));
        assertTrue(max.success());
        assertEquals(2, max.packs());
        assertEquals(30, p.wallet());
        assertFalse(shop.buy(p, lob(), 0, new SplittableRandom(6)).success(), "x Max sans assez pour un seul booster");
        assertEquals(BoosterShop.E_BULK, shop.buy(p, lob(), BoosterShop.MAX_BULK + 1, new SplittableRandom(7)).errorKey());
        assertEquals(BoosterShop.E_BULK, shop.buy(p, lob(), -1, new SplittableRandom(7)).errorKey());
        assertEquals(BoosterShop.MAX_BULK, BoosterShop.maxAffordable(1_000_000, 100), "plafonné");
        assertEquals(0, BoosterShop.maxAffordable(99, 100));
    }

    @Test
    void shopMessagesSurviveTheCodec() {
        var bulk = new Message.BuyBooster("ygocraft:lob_classic", 10);
        assertEquals(bulk, ProtocolCodec.decodeFromClient(ProtocolCodec.encode(bulk)));
        assertEquals(1, new Message.BuyBooster("x").count());
        var bulkOpened = new Message.BoosterOpened("ygocraft:lob_classic", 30, List.of(new Message.OpenedCard(89631139L, "ultra_rare")), 5);
        assertEquals(bulkOpened, ProtocolCodec.decode(ProtocolCodec.encode(bulkOpened)));
        var state = new Message.ShopState(true, 400, List.of(new Message.ShopItem("ygocraft:lob_classic", "LOB", 100, 89631139L, 9,
                List.of(new Message.RarityOdds("rare", 722), new Message.RarityOdds("secret_rare", 28)),
                "https://images.ygoprodeck.com/images/sets/LOB.jpg", "LOB"), new Message.ShopItem("ygocraft:lod_classic", "LOD", 100,
                12345L, 9, List.of(), "", "LOD", true)), "");
        assertEquals(state, ProtocolCodec.decode(ProtocolCodec.encode(state)));
        assertTrue(((Message.ShopState) ProtocolCodec.decode(ProtocolCodec.encode(state))).items().get(1).locked(), "cadenas transmis");
        var opened = new Message.BoosterOpened("ygocraft:lob_classic", 300, List.of(new Message.OpenedCard(89631139L, "ultra_rare")));
        assertEquals(opened, ProtocolCodec.decode(ProtocolCodec.encode(opened)));
        assertEquals(new Message.BuyBooster("x"), ProtocolCodec.decodeFromClient(ProtocolCodec.encode(new Message.BuyBooster("x"))));
        var ask = new Message.BoosterContentsRequest("ygocraft:lob_classic");
        assertEquals(ask, ProtocolCodec.decodeFromClient(ProtocolCodec.encode(ask)));
        var contents = new Message.BoosterContents("ygocraft:lob_classic", List.of(new Message.ContentCard(89631139L, "ultra_rare", 2)));
        assertEquals(contents, ProtocolCodec.decode(ProtocolCodec.encode(contents)));
        var wearers = new Message.DiskWearers(List.of(new Message.DiskWearer("0b1e4c2e-1234-4567-89ab-0123456789ab", 0x7A5CE0)));
        assertEquals(wearers, ProtocolCodec.decode(ProtocolCodec.encode(wearers)));
        var req = new Message.ChallengeRequest("0b1e4c2e-1234-4567-89ab-0123456789ab", Message.ChallengeKind.TRADE);
        assertEquals(req, ProtocolCodec.decodeFromClient(ProtocolCodec.encode(req)));
        var ans = new Message.ChallengeAnswer(Message.ChallengeKind.DUEL, true);
        assertEquals(ans, ProtocolCodec.decodeFromClient(ProtocolCodec.encode(ans)));
        var offer = new Message.ChallengeOffer("Yugo", Message.ChallengeKind.DUEL, 30);
        assertEquals(offer, ProtocolCodec.decode(ProtocolCodec.encode(offer)));
    }

    @Test
    void shopShowsThePackImageAndPreviewsItsContents() throws Exception {
        InMemoryCardCatalog catalog = LobDataAndBotTest.loadLob();
        BoosterDefinition lob = lob();
        assertEquals("https://images.ygoprodeck.com/images/sets/LOB.jpg", lob.imageUrl(), "image du paquet, pas d'une carte");
        BoosterOpener open = new BoosterOpener(catalog, UnlockPolicy.everythingUnlocked(), rarities());
        Message.ShopItem item = ShopListing.items(List.of(lob), open, Set.of("classic"), Set.of()).get(1);
        assertEquals(lob.imageUrl(), item.imageUrl());
        assertEquals("LOB", item.setCode());

        List<Message.ContentCard> contents = ShopListing.contents(lob, open, Map.of(89631139L, 2));
        assertEquals(contents.size(), contents.stream().map(Message.ContentCard::cardId).distinct().count(), "chaque carte une seule fois");
        assertTrue(contents.size() > 100, "tout le pool du LOB");
        assertNotEquals("common", contents.getFirst().rarity(), "les plus rares d'abord");
        assertEquals("common", contents.getLast().rarity());
        assertEquals(2, contents.stream().filter(c -> c.cardId() == 89631139L).findFirst().orElseThrow().owned());
        // une URL non https est ignorée (paquet dessiné par le client)
        assertEquals("", new BoosterDefinition("x", "X", "classic", 1, List.of("LOB"), List.of(), "http://evil/x.jpg").imageUrl());
    }
}
