package com.ygocraft.core;

import com.ygocraft.core.catalog.CardCatalog;
import com.ygocraft.core.deck.Deck;
import com.ygocraft.core.deck.DeckCode;
import com.ygocraft.core.deck.DeckEditor;
import com.ygocraft.core.duel.TestDecks;
import com.ygocraft.core.rules.UnlockPolicy;
import com.ygocraft.core.deck.DeckProblem;
import com.ygocraft.core.rules.DeckRules;
import com.ygocraft.core.deck.DeckValidator;
import com.ygocraft.core.rules.Banlist;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** « This card's name is always treated as "X" » : limites de deck et banlist par nom. */
class NechCNameLimitTest {

    private static long id(String name) { return RealDuel.card(name).id(); }

    private static List<DeckProblem> limits(Banlist banlist, List<String> main, List<String> side) {
        var validator = new DeckValidator(RealDuel.catalog(), DeckEditorTest.RULES, banlist, UnlockPolicy.everythingUnlocked());
        var deck = new Deck("d", "d", main.stream().map(NechCNameLimitTest::id).toList(), List.of(),
                side.stream().map(NechCNameLimitTest::id).toList());
        return validator.validate(deck, c -> 99).stream().filter(p -> p.code() == DeckProblem.Code.TOO_MANY_COPIES
                || p.code() == DeckProblem.Code.FORBIDDEN || p.code() == DeckProblem.Code.BANLIST_LIMIT_EXCEEDED).toList();
    }

    /** {@code treated} et {@code original} : 3 au total (Side compris), et la banlist de l'un vaut pour l'autre. */
    private static void shared(String original, String treated) {
        assertEquals(original, CardCatalog.limitName(RealDuel.card(treated)), treated);
        assertTrue(limits(Banlist.NONE, List.of(original, original, treated), List.of()).isEmpty(), "3 passent");
        var four = limits(Banlist.NONE, List.of(original, original, treated), List.of(treated)).stream()
                .filter(p -> p.code() == DeckProblem.Code.TOO_MANY_COPIES).toList();
        assertEquals(1, four.size());
        assertEquals(4, four.getFirst().actual());
        assertEquals(id(original), four.getFirst().cardId(), "le problème cite " + original);
        assertTrue(limits(Banlist.NONE, List.of(treated, treated, treated, treated), List.of()).stream()
                .anyMatch(p -> p.code() == DeckProblem.Code.TOO_MANY_COPIES), "sans l'original");
        var limited = new Banlist(Set.of(), Set.of(id(original)), Set.of());
        assertEquals(1, limits(limited, List.of(treated, treated), List.of()).size(), "limitée : l'autre aussi");
        assertEquals(1, limits(limited, List.of(original, treated), List.of()).size());
        var forbidden = new Banlist(Set.of(id(treated)), Set.of(), Set.of());
        assertEquals(1, limits(forbidden, List.of(original), List.of()).size(), "interdire l'un interdit le nom");
        assertEquals(Integer.valueOf(0), RealDuel.catalog().nameLimits(forbidden).get(original));
    }

    @Test void harpieLady() { shared("Harpie Lady", "Harpie Lady 1"); shared("Harpie Lady", "Cyber Harpie Lady"); }

    @Test void umi() { shared("Umi", "A Legendary Ocean"); }

    @Test void polymerization() { shared("Polymerization", "Fusion Substitute"); }

    @Test void editorRefusesTheFourthCopy() {
        var catalog = RealDuel.catalog();
        var editor = new DeckEditor(catalog, DeckEditorTest.RULES);
        var code = new DeckCode.Parsed("x", java.util.stream.Stream.of("Polymerization", "Polymerization", "Fusion Substitute", "Fusion Substitute")
                .map(NechCNameLimitTest::id).toList(), List.of(), List.of());
        assertEquals("ygocraft.deck.error.max_copies", editor.importDeck(null, code).errorKey());
    }

    @Test void botDecksRespectTheSharedName() {
        for (int seed = 0; seed < 40; seed++) {
            var deck = TestDecks.random(RealDuel.catalog(), RealDuel.scripts(), new java.util.SplittableRandom(seed), s -> true);
            var byName = new java.util.HashMap<String, Integer>();
            for (long c : deck.main()) byName.merge(CardCatalog.limitName(RealDuel.catalog().get(c)), 1, Integer::sum);
            assertTrue(byName.values().stream().allMatch(n -> n <= 3), byName.toString());
        }
    }
}
