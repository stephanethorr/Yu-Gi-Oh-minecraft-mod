package com.ygocraft.core;

import com.ygocraft.core.deck.Deck;
import com.ygocraft.core.deck.DeckProblem;
import com.ygocraft.core.deck.DeckValidator;
import com.ygocraft.core.deck.ManualTestDecks;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.rules.Banlist;
import com.ygocraft.core.rules.DeckRules;
import com.ygocraft.core.rules.UnlockPolicy;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ManualTestDecksTest {
    private static List<ManualTestDecks.Entry> entries() throws IOException {
        try (var r = Files.newBufferedReader(Path.of("..", "mod", "src", "main", "resources", "ygocraft", "test_decks.json"))) {
            return ManualTestDecks.parse(r);
        }
    }

    /** Tout verrouillé et tout interdit, comme sur un serveur où les extensions à tester ne sont pas sorties. */
    private static List<DeckProblem> problems(Deck d, PlayerProfile p) throws IOException {
        var cat = RealDuel.catalog();
        var entries = entries();
        return new DeckValidator(cat, DeckRules.STANDARD, new Banlist(Set.copyOf(d.main()), Set.of(), Set.of()),
                new UnlockPolicy(LocalDate.MIN, Set.of(), Set.of()),
                (deck, pr) -> ManualTestDecks.relax(deck, pr, cat, entries)).validate(d, p::count);
    }

    @Test
    void shippedDecksArePlayableEvenWhenLockedOrBanned() throws IOException {
        var cat = RealDuel.catalog();
        var decks = ManualTestDecks.build(cat, entries());
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        assertNull(ManualTestDecks.give(p, decks));
        assertEquals(decks.size(), p.decks().size());
        for (Deck d : decks) {
            assertEquals(List.of(), problems(d, p), d.name());
            for (long id : d.copiesById().keySet())
                assertTrue(!cat.get(id).needsScript() || RealDuel.scripts().has(id), "sans script : " + cat.get(id).name());
        }
        for (var e : entries()) assertFalse(e.tries().isEmpty(), e.name() + " : dire quoi essayer");
    }

    @Test
    void givingAgainReplacesTheOldTestDecksOnly() {
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        Deck mine = new Deck("d1", "Le mien", List.of(1L), List.of(), List.of());
        p.putDeck(mine);
        Deck a = new Deck("test-1", "A", List.of(5L, 5L), List.of(), List.of()), b = new Deck("test-2", "B", List.of(6L), List.of(), List.of());
        ManualTestDecks.give(p, List.of(a, b));
        p.setActiveDeck("test-2");
        ManualTestDecks.give(p, List.of(a));
        assertEquals(Set.of("d1", "test-1"), Set.copyOf(p.decks().keySet()));
        assertEquals(2, p.count(5L), "complétée, pas donnée deux fois");
        assertEquals("d1", p.activeDeckId());
        ManualTestDecks.give(p, List.of());
        assertEquals(Set.of("d1"), Set.copyOf(p.decks().keySet()));
    }

    @Test
    void anEditedOrCopiedTestDeckFollowsTheNormalRules() throws IOException {
        Deck d = ManualTestDecks.build(RealDuel.catalog(), entries()).stream().findFirst().orElse(null);
        if (d == null) return;                                            // plus rien à tester
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        ManualTestDecks.give(p, List.of(d));
        List<Long> main = new ArrayList<>(d.main());
        main.set(0, main.getLast());
        assertFalse(problems(d.withSections(main, d.extra(), d.side()), p).isEmpty(), "modifié");
        assertFalse(problems(new Deck("d1", d.name(), d.main(), d.extra(), d.side()), p).isEmpty(), "copié");
    }
}
