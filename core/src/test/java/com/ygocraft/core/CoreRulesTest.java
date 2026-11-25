package com.ygocraft.core;

import com.ygocraft.core.booster.BoosterDefinition;
import com.ygocraft.core.booster.BoosterOpener;
import com.ygocraft.core.booster.RarityDefinition;
import com.ygocraft.core.catalog.CardPrinting;
import com.ygocraft.core.catalog.CardSetInfo;
import com.ygocraft.core.catalog.InMemoryCardCatalog;
import com.ygocraft.core.deck.Deck;
import com.ygocraft.core.deck.DeckProblem;
import com.ygocraft.core.deck.DeckValidator;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.rules.Banlist;
import com.ygocraft.core.rules.DeckRules;
import com.ygocraft.core.rules.UnlockPolicy;
import com.ygocraft.core.trade.TradeOffer;
import com.ygocraft.core.trade.TradeService;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CoreRulesTest {
    static final long BEWD = 89631139L, DM = 46986414L, BASIC = 1L;

    static CardData normal(long id, String name) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.LIGHT,
                MonsterRace.DRAGON, 4, 1000, 1000), "");
    }

    static final InMemoryCardCatalog CATALOG = InMemoryCardCatalog.builder()
            .set(new CardSetInfo("LOB", "Legend of Blue Eyes White Dragon", LocalDate.of(2002, 3, 8), "classic", 3))
            .set(new CardSetInfo("FUT", "Future set", LocalDate.of(2030, 1, 1), "classic", 1))
            .card(normal(BEWD, "Blue-Eyes White Dragon")).card(normal(DM, "Dark Magician")).card(normal(BASIC, "Basic"))
            .printing(new CardPrinting(BEWD, "LOB", "LOB-001", "ultra_rare"))
            .printing(new CardPrinting(DM, "LOB", "LOB-005", "ultra_rare"))
            .printing(new CardPrinting(BASIC, "LOB", "LOB-010", "common"))
            .build();

    static final UnlockPolicy UNLOCK_2002 = new UnlockPolicy(LocalDate.of(2002, 6, 1), Set.of(), Set.of());

    @Test
    void unlockByDateWithExceptions() {
        CardSetInfo lob = CATALOG.set("LOB").orElseThrow(), fut = CATALOG.set("FUT").orElseThrow();
        assertTrue(UNLOCK_2002.isSetUnlocked(lob));
        assertFalse(UNLOCK_2002.isSetUnlocked(fut));
        UnlockPolicy p = new UnlockPolicy(LocalDate.of(2002, 6, 1), Set.of("FUT"), Set.of(Long.toString(DM)));
        assertTrue(p.isSetUnlocked(fut));
        assertFalse(p.isCardUnlocked(DM, CATALOG), "force_lock prime");
        assertTrue(p.isCardUnlocked(BEWD, CATALOG));
    }

    @Test
    void deckValidationExplainsEveryProblem() {
        DeckValidator v = new DeckValidator(CATALOG, DeckRules.STANDARD,
                new Banlist(Set.of(DM), Set.of(), Set.of()), UNLOCK_2002);
        List<Long> main = new java.util.ArrayList<>(Collections.nCopies(4, BEWD));
        main.add(DM);
        Deck deck = new Deck("d1", "Dragons", main, List.of(), List.of());
        Map<Long, Integer> owned = Map.of(BEWD, 2, DM, 1);
        List<DeckProblem> problems = v.validate(deck, id -> owned.getOrDefault(id, 0));
        Set<DeckProblem.Code> codes = problems.stream().map(DeckProblem::code).collect(java.util.stream.Collectors.toSet());
        assertTrue(codes.containsAll(Set.of(DeckProblem.Code.MAIN_TOO_SMALL, DeckProblem.Code.TOO_MANY_COPIES,
                DeckProblem.Code.NOT_ENOUGH_OWNED, DeckProblem.Code.FORBIDDEN)), codes::toString);
        // règles ajoutées par un autre mod (événement DECK_VALIDATE) : elles s'ajoutent aux problèmes
        DeckValidator custom = new DeckValidator(CATALOG, DeckRules.STANDARD, Banlist.NONE, UNLOCK_2002,
                (d, list) -> list.add(DeckProblem.deck(DeckProblem.Code.MAIN_TOO_LARGE, 1, d.main().size())));
        assertTrue(custom.validate(deck, id -> 9).stream().anyMatch(p -> p.code() == DeckProblem.Code.MAIN_TOO_LARGE));
    }

    @Test
    void tradeIsAtomicAndTrimsDecks() {
        PlayerProfile a = new PlayerProfile(UUID.randomUUID()), b = new PlayerProfile(UUID.randomUUID());
        a.addCards(BEWD, 3);
        a.setWallet(100);
        a.putDeck(new Deck("d", "Dragons", Collections.nCopies(3, BEWD), List.of(), List.of()));
        TradeService ts = new TradeService();

        // échec : A n'a pas 4 exemplaires → rien ne bouge
        TradeService.Result fail = ts.execute(a, new TradeOffer(Map.of(BEWD, 4), 0), b, TradeOffer.NOTHING);
        assertFalse(fail.success());
        assertEquals(3, a.count(BEWD));
        assertEquals(0, b.count(BEWD));

        TradeService.Result ok = ts.execute(a, new TradeOffer(Map.of(BEWD, 2), 0), b, new TradeOffer(Map.of(), 0));
        assertTrue(ok.success());
        assertEquals(1, a.count(BEWD));
        assertEquals(2, b.count(BEWD));
        assertEquals(1, a.decks().get("d").main().size(), "le deck ne garde que l'exemplaire encore possédé");
        assertEquals(2, ok.adjustmentsA().getFirst().removed());
    }

    @Test
    void boosterOnlyContainsUnlockedCardsAndFallsBack() {
        Map<String, RarityDefinition> rarities = Map.of(
                "common", new RarityDefinition("common", null, 1.0, 0, "#ffffff"),
                "rare", new RarityDefinition("rare", null, 1.0, 1, "#c0c0c0"),
                "ultra_rare", new RarityDefinition("ultra_rare", null, 1.0, 3, "#ffd700"));
        UnlockPolicy noUltras = new UnlockPolicy(LocalDate.of(2002, 6, 1), Set.of(), Set.of(Long.toString(BEWD), Long.toString(DM)));
        BoosterOpener opener = new BoosterOpener(CATALOG, noUltras, rarities);
        BoosterDefinition def = new BoosterDefinition("lob", "LOB", "classic", 100, List.of("LOB"),
                List.of(new BoosterDefinition.Slot(9, Map.of("ultra_rare", 1, "rare", 1, "common", 1))));
        List<CardPrinting> pack = opener.open(def, new SplittableRandom(1));
        assertEquals(9, pack.size());
        assertTrue(pack.stream().allMatch(p -> p.cardId() == BASIC), "les ultras verrouillées sont remplacées par repli");
    }
}
