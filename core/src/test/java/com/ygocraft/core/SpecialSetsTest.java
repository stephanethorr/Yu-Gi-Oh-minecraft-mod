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
        CardData a = CardData.trap(1, "A", com.ygocraft.engine.card.TrapType.NORMAL, ""), b = CardData.trap(2, "B", com.ygocraft.engine.card.TrapType.NORMAL, ""),
                c = CardData.trap(3, "C", com.ygocraft.engine.card.TrapType.NORMAL, "");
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

    /** Règle 16 : un spécial sans aucune carte introuvable ailleurs n'est plus vendu (mais son objet scellé s'ouvre). */
    @Test
    void aSpecialProductWithoutAnyNewCardIsRetired() throws Exception {
        CardData a = CardData.trap(1, "A", com.ygocraft.engine.card.TrapType.NORMAL, ""), b = CardData.trap(2, "B", com.ygocraft.engine.card.TrapType.NORMAL, ""),
                c = CardData.trap(3, "C", com.ygocraft.engine.card.TrapType.NORMAL, "");
        var cat = InMemoryCardCatalog.builder().card(a).card(b).card(c)
                .set(new CardSetInfo("OLD", "Promo", LocalDate.of(2002, 1, 1), "special", 1))     // avant l'extension : retiré quand même
                .set(new CardSetInfo("EXT", "Extension", LocalDate.of(2002, 3, 8), "classic", 1))
                .set(new CardSetInfo("DUP", "Reprint", LocalDate.of(2002, 3, 8), "special", 1))   // même jour qu'elle : retiré
                .set(new CardSetInfo("NEW", "New card", LocalDate.of(2002, 4, 1), "special", 2))  // B pas encore dans une extension débloquée
                .set(new CardSetInfo("AGAIN", "Again", LocalDate.of(2002, 5, 1), "special", 1))   // B déjà dans NEW : retiré
                .set(new CardSetInfo("LATE", "Late", LocalDate.of(2002, 6, 1), "classic", 1))     // débloquée ou non : voir plus bas
                .printing(new CardPrinting(1, "OLD", "OLD-1", "common"))
                .printing(new CardPrinting(1, "EXT", "EXT-1", "common"))
                .printing(new CardPrinting(1, "DUP", "DUP-1", "common"))
                .printing(new CardPrinting(1, "NEW", "NEW-1", "common"))
                .printing(new CardPrinting(2, "NEW", "NEW-2", "common"))
                .printing(new CardPrinting(3, "NEW", "NEW-3", "common"))        // C : dans aucune extension
                .printing(new CardPrinting(2, "AGAIN", "AGA-1", "common"))
                .printing(new CardPrinting(2, "LATE", "LAT-1", "common")).build();
        BoosterOpener opener = new BoosterOpener(cat, new UnlockPolicy(LocalDate.of(2002, 5, 15), Set.of(), Set.of()), ShopTest.rarities());
        List<BoosterDefinition> specials = java.util.stream.Stream.of("OLD", "DUP", "NEW", "AGAIN")
                .map(s -> new BoosterDefinition("t:" + s, s, "special", 150, List.of(s), List.of())).toList();
        BoosterOpener later = new BoosterOpener(cat, UnlockPolicy.everythingUnlocked(), ShopTest.rarities());
        assertEquals(List.of("t:NEW"), specials.stream().filter(s -> !later.isRetired(s)).map(BoosterDefinition::id).toList(), "seul NEW apporte C");
        assertEquals(List.of("t:NEW"), ShopListing.items(specials, opener, CLASSIC, Set.of()).stream().map(Message.ShopItem::id).toList());
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        p.setWallet(1000);
        assertEquals(BoosterShop.E_NOT_FOR_SALE, new BoosterShop(opener, CLASSIC).buy(p, specials.get(1), new SplittableRandom(1)).errorKey());   // DUP
        var available = SealedBoosters.available(specials, opener, Set.of());
        assertEquals("t:DUP", SealedBoosters.resolve("t:DUP", available).orElseThrow().id(), "booster déjà possédé : s'ouvre");
    }

    /** L'exemple du propriétaire : le promo Summoned Skull (2001) est caché même avant Metal Raiders. */
    @Test
    void theSummonedSkullPromoIsHiddenAtAnyDate() throws Exception {
        InMemoryCardCatalog catalog = RealDuel.catalog();
        BoosterDefinition promo;
        try (Reader r = Files.newBufferedReader(LobDataAndBotTest.DATA.resolve("boosters/sdys_special.json"))) {
            promo = BoosterJsonParser.parseBooster("ygocraft:sdys_special", r);
        }
        LocalDate mrd = catalog.set("MRD").orElseThrow().releaseDate();
        for (LocalDate today : List.of(mrd.minusDays(1), mrd))
            assertTrue(new BoosterOpener(catalog, new UnlockPolicy(today, Set.of(), Set.of()), ShopTest.rarities()).isRetired(promo), today.toString());
    }

    /** Données réelles : aucune carte ne devient inobtenable. */
    @Test
    void retiringSpecialProductsLosesNoCard() throws Exception {
        InMemoryCardCatalog catalog = RealDuel.catalog();
        BoosterOpener opener = new BoosterOpener(catalog, UnlockPolicy.everythingUnlocked(), ShopTest.rarities());
        Set<Long> sold = new HashSet<>(), all = new HashSet<>();
        int kept = 0, retired = 0;
        for (var bundled : SealedBoosters.BUNDLED) {
            String file = bundled.id().substring("ygocraft:".length());
            try (Reader r = Files.newBufferedReader(LobDataAndBotTest.DATA.resolve("boosters/" + file + ".json"))) {
                BoosterDefinition def = BoosterJsonParser.parseBooster(bundled.id(), r);
                Set<Long> cards = new HashSet<>();
                opener.pool(def).values().forEach(l -> l.forEach(c -> cards.add(catalog.ruleId(c.cardId()))));
                all.addAll(cards);
                if (opener.isRetired(def)) { retired++; System.out.println("RETIRE " + def.id() + " | " + def.name()); }
                else {
                    sold.addAll(cards);
                    if (def.isSpecial()) kept++;
                }
            }
        }
        System.out.println("Produits spéciaux : " + kept + " vendus, " + retired + " retirés");
        all.removeAll(sold);
        assertTrue(all.isEmpty(), "cartes devenues inobtenables : " + all);
        assertTrue(retired > 0 && kept > 0);
    }

    /** Chaque produit spécial fourni : cartes identiques à celles des extensions, scripts complets, produit ouvrable. */
    @Test
    void everyShippedSpecialProductIsCompleteAndOpens() throws Exception {
        InMemoryCardCatalog catalog = RealDuel.catalog();
        Map<String, Integer> missing = SetCompleteness.missingScripts(catalog, id -> RealDuel.scripts().has(id) || Pending.IDS.contains(id));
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
