package com.ygocraft.core;

import com.ygocraft.core.booster.BoosterDefinition;
import com.ygocraft.core.booster.BoosterJsonParser;
import com.ygocraft.core.booster.BoosterOpener;
import com.ygocraft.core.booster.BoosterShop;
import com.ygocraft.core.booster.SealedBoosters;
import com.ygocraft.core.booster.ShopListing;
import com.ygocraft.core.catalog.CardPrinting;
import com.ygocraft.core.catalog.CardSetInfo;
import com.ygocraft.core.catalog.InMemoryCardCatalog;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.ProtocolCodec;
import com.ygocraft.core.rules.SetCompleteness;
import com.ygocraft.core.rules.UnlockPolicy;
import com.ygocraft.engine.card.CardData;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Produits spéciaux (onglet « Spéciales ») : vente, contenu fixe, et données de chaque produit fourni. */
class SpecialSetsTest {
    private static final Set<String> CLASSIC = Set.of("classic");

    /** Deux cartes du LOB vendues ensemble, comme un petit deck de démarrage. */
    private static InMemoryCardCatalog catalog() {
        CardData a = CardData.trap(1, "A", com.ygocraft.engine.card.TrapType.NORMAL, ""), b = CardData.trap(2, "B", com.ygocraft.engine.card.TrapType.NORMAL, "");
        return InMemoryCardCatalog.builder().card(a).card(b)
                .set(new CardSetInfo("EXT", "Extension", LocalDate.of(2002, 3, 8), "classic", 1))
                .set(new CardSetInfo("DECK", "Deck", LocalDate.of(2002, 3, 29), "special", 2))
                .printing(new CardPrinting(1, "EXT", "EXT-001", "common"))
                .printing(new CardPrinting(1, "DECK", "DECK-001", "common"))
                .printing(new CardPrinting(2, "DECK", "DECK-002", "ultra_rare")).build();
    }

    private static final BoosterDefinition EXT = new BoosterDefinition("t:ext", "Extension", "classic", 100, List.of("EXT"),
            List.of(BoosterDefinition.Slot.fixed(9, "common")));
    private static final BoosterDefinition DECK = new BoosterDefinition("t:deck", "A deck", "special", 300, List.of("DECK"), List.of());

    private static BoosterOpener opener(LocalDate date) throws Exception {
        return new BoosterOpener(catalog(), new UnlockPolicy(date, Set.of(), Set.of()), ShopTest.rarities());
    }

    @Test
    void specialProductsAreSoldOnAClassicOnlyServerInTheirOwnTab() throws Exception {
        List<Message.ShopItem> items = ShopListing.items(List.of(DECK, EXT), opener(LocalDate.MAX), CLASSIC, Set.of());
        assertEquals(List.of(SealedBoosters.RANDOM_ID, "t:ext", "t:deck"), items.stream().map(Message.ShopItem::id).toList(), "spéciaux en dernier");
        assertEquals(List.of(false, false, true), items.stream().map(Message.ShopItem::special).toList());
        assertEquals(2, items.getLast().cardsPerPack(), "contenu fixe : toute la liste");
        var state = new Message.ShopState(true, 1, items, "");
        assertEquals(state, ProtocolCodec.decode(ProtocolCodec.encode(state)), "onglet transmis au client");
        assertEquals(1, ShopListing.items(List.of(DECK), opener(LocalDate.MAX), CLASSIC, Set.of()).size(), "pas de Booster aléatoire sans extension");
        assertTrue(ShopListing.items(List.of(DECK), opener(LocalDate.MAX), CLASSIC, Set.of("t:deck")).isEmpty(), "retiré par boosters.disabled");
        assertTrue(ShopListing.items(List.of(DECK), opener(LocalDate.of(2002, 3, 10)), CLASSIC, Set.of()).getFirst().locked(), "pas encore sorti");
    }

    @Test
    void specialProductsAreListedByReleaseDateEvenWhenLocked() throws Exception {
        BoosterDefinition older = new BoosterDefinition("t:z", "Z promo", "special", 150, List.of("EXT"), List.of(BoosterDefinition.Slot.fixed(1, "common")));
        for (LocalDate today : List.of(LocalDate.MAX, LocalDate.of(2002, 3, 10)))
            assertEquals(List.of("t:z", "t:deck"), ShopListing.items(List.of(DECK, older), opener(today), CLASSIC, Set.of()).stream().map(Message.ShopItem::id).toList());
    }

    @Test
    void aFixedDeckGivesItsWholeListOnce() throws Exception {
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        p.setWallet(700);
        BoosterShop shop = new BoosterShop(opener(LocalDate.MAX), CLASSIC);
        assertEquals(List.of(1L, 2L), shop.buy(p, DECK, new SplittableRandom(1)).cards().stream().map(CardPrinting::cardId).toList());
        assertEquals(400, p.wallet());
        assertEquals(2, p.totalCards());
        BoosterShop.Purchase early = new BoosterShop(opener(LocalDate.of(2002, 3, 10)), CLASSIC).buy(p, DECK, new SplittableRandom(1));
        assertEquals(BoosterShop.E_LOCKED, early.errorKey(), "avant sa sortie");
        assertEquals(400, p.wallet());
    }

    @Test
    void chestsAndTheRandomBoosterNeverHoldSpecialProducts() throws Exception {
        List<BoosterDefinition> available = SealedBoosters.available(List.of(DECK, EXT), opener(LocalDate.MAX), Set.of());
        assertEquals(List.of("EXT"), SealedBoosters.randomBooster(available).orElseThrow().sets());
        SplittableRandom rng = new SplittableRandom(5);
        for (int i = 0; i < 200; i++) assertNotEquals("t:deck", SealedBoosters.pickForChest(available, 1, rng).orElseThrow());
        assertTrue(SealedBoosters.pickForChest(List.of(DECK), 1, rng).isEmpty());
        assertEquals(DECK, SealedBoosters.resolve("t:deck", available).orElseThrow(), "l'objet scellé (onglet créatif) s'ouvre");
    }

    /** Chaque produit spécial fourni : cartes identiques à celles des extensions, scripts complets, produit ouvrable. */
    @Test
    void everyShippedSpecialProductIsCompleteAndOpens() throws Exception {
        InMemoryCardCatalog catalog = RealDuel.catalog();
        Map<String, Integer> missing = SetCompleteness.missingScripts(catalog, RealDuel.scripts()::has);
        assertTrue(missing.isEmpty(), "cartes sans script : " + missing);
        BoosterOpener opener = new BoosterOpener(catalog, UnlockPolicy.everythingUnlocked(), ShopTest.rarities());
        List<String> problems = new ArrayList<>();
        for (CardSetInfo set : catalog.sets()) {
            if (!set.category().equals("special")) continue;
            String id = set.code().toLowerCase(java.util.Locale.ROOT) + "_special";
            try (Reader r = Files.newBufferedReader(LobDataAndBotTest.DATA.resolve("boosters/" + id + ".json"))) {
                BoosterDefinition def = BoosterJsonParser.parseBooster("ygocraft:" + id, r);
                List<CardPrinting> cards = opener.open(def, new SplittableRandom(1));
                if (!def.isSpecial() || !def.sets().equals(List.of(set.code()))) problems.add(id + " : catégorie ou extension");
                long price = def.isFixed() ? 1000 : cards.size() == 1 ? 150 : cards.size() == 9 ? 100 : 80;      // CLAUDE.md, règle 16
                if (def.price() != price) problems.add(id + " : prix " + def.price() + " au lieu de " + price);
                if (def.isFixed() && new HashSet<>(cards).size() != set.cardCount()) problems.add(id + " : " + cards.size() + " cartes");
            }
        }
        assertTrue(problems.isEmpty(), problems::toString);
    }
}
