package com.ygocraft.core;

import com.ygocraft.core.deck.Deck;
import com.ygocraft.core.deck.DeckCode;
import com.ygocraft.core.deck.DeckEditor;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.ProtocolCodec;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.ygocraft.core.DeckEditorTest.CATALOG;
import static com.ygocraft.core.DeckEditorTest.FUSION;
import static com.ygocraft.core.DeckEditorTest.RULES;
import static org.junit.jupiter.api.Assertions.*;

/** Partage de decks : code à copier / coller (ou .ydk), import seulement avec les cartes possédées. */
class DeckShareTest {
    final DeckEditor editor = new DeckEditor(CATALOG, RULES);

    static List<Long> forty() {
        List<Long> main = new ArrayList<>();
        for (long id = 1; id <= 13; id++) for (int i = 0; i < 3; i++) main.add(id);
        main.add(14L);
        return main;
    }

    @Test
    void codeRoundTripsNameSectionsAndCopiesAndStaysShort() {
        List<Long> main = forty();
        main.add(89631139L);                                       // gros numéros : écarts sur plusieurs octets
        String code = DeckCode.encode("Dragons « Blancs » 🐉", main, List.of(FUSION), List.of(15L, 15L, 16L));
        assertTrue(code.startsWith(DeckCode.PREFIX));
        assertTrue(code.length() < 120, "court à coller : " + code.length());
        assertFalse(code.contains(" ") || code.contains("\n"));
        DeckCode.Parsed p = DeckCode.decode("  " + code + "\n").orElseThrow();
        assertEquals("Dragons « Blancs » 🐉", p.name());
        assertEquals(main.stream().sorted().toList(), p.main().stream().sorted().toList());
        assertEquals(List.of(FUSION), p.extra());
        assertEquals(List.of(15L, 15L, 16L), p.side());
        assertEquals(DeckCode.encode(new Deck("d1", "Dragons « Blancs » 🐉", main, List.of(FUSION), List.of(15L, 15L, 16L))), code);
    }

    @Test
    void ydkFilesAndGarbageAreHandled() {
        String ydk = "#created by someone\n#main\n1\n1\n2\r\n\n#extra\n999\n!side\n3\n";
        DeckCode.Parsed p = DeckCode.decode(ydk).orElseThrow();
        assertEquals(List.of(1L, 1L, 2L), p.main());
        assertEquals(List.of(999L), p.extra());
        assertEquals(List.of(3L), p.side());
        assertEquals("", p.name());
        for (String bad : new String[]{"", "hello", "YGOC1:", "YGOC1:abc", "YGOC1:@@:@@", "YGOC1::AQ", "#main\nabc",
                "#main\n-5", "#main\n", DeckCode.PREFIX + "AA:" + "A".repeat(DeckCode.MAX_TEXT)})
            assertTrue(DeckCode.decode(bad).isEmpty(), "refusé : " + bad.substring(0, Math.min(30, bad.length())));
        // code trafiqué : 500 exemplaires d'une carte
        String huge = DeckCode.encode("x", java.util.Collections.nCopies(500, 1L), List.of(), List.of());
        assertTrue(DeckCode.decode(huge).isEmpty(), "plus de " + DeckCode.MAX_CARDS + " cartes");
        assertTrue(DeckCode.decode(null).isEmpty());
    }

    @Test
    void importNeedsEveryCopyOwnedAndListsWhatIsMissing() {
        PlayerProfile owner = DeckEditorTest.profileWith(3);
        String code = DeckCode.encode("Shared", forty(), List.of(FUSION), List.of());

        PlayerProfile poor = new PlayerProfile(UUID.randomUUID());
        for (long id = 1; id <= 12; id++) poor.addCards(id, 3);
        poor.addCards(13L, 1);                                      // 13 : 1 sur 3 ; 14 et la Fusion : aucune
        DeckEditor.ImportResult refused = editor.importDeck(poor, DeckCode.decode(code).orElseThrow());
        assertFalse(refused.ok());
        assertEquals("ygocraft.deck.error.import_missing", refused.errorKey());
        assertEquals(List.of(new DeckEditor.Missing(13L, 3, 1), new DeckEditor.Missing(14L, 1, 0), new DeckEditor.Missing(FUSION, 1, 0)),
                refused.missing());
        assertTrue(poor.decks().isEmpty(), "rien n'est créé");

        DeckEditor.ImportResult ok = editor.importDeck(owner, DeckCode.decode(code).orElseThrow());
        assertTrue(ok.ok(), ok.errorKey());
        Deck d = owner.decks().get(ok.deckId());
        assertEquals("Shared", d.name());
        assertEquals(40, d.main().size());
        assertEquals(List.of(FUSION), d.extra());
        assertNull(owner.activeDeckId(), "jamais actif d'office");
        // deuxième import : nouveau deck, nom dédoublé
        assertEquals("Shared (2)", owner.decks().get(editor.importDeck(owner, DeckCode.decode(code).orElseThrow()).deckId()).name());
        // exporté puis réimporté : identique
        assertEquals(DeckCode.encode(d), DeckCode.encode(owner.decks().get(
                editor.importDeck(owner, DeckCode.decode(DeckCode.encode(d)).orElseThrow()).deckId()).withName("Shared")));
    }

    @Test
    void importRejectsUnknownCardsTooManyCopiesAndOversizedSectionsAndFixesSections() {
        PlayerProfile p = DeckEditorTest.profileWith(3);
        p.addCards(1L, 10);
        assertEquals("ygocraft.deck.error.import_unknown_card",
                editor.importDeck(p, new DeckCode.Parsed("x", List.of(1L, 424242L), List.of(), List.of())).errorKey());
        assertEquals("ygocraft.deck.error.import_unknown_card",
                editor.importDeck(p, new DeckCode.Parsed("x", List.of(1L), List.of(), List.of(424242L))).errorKey());
        assertEquals("ygocraft.deck.error.max_copies",
                editor.importDeck(p, new DeckCode.Parsed("x", List.of(1L, 1L, 1L), List.of(), List.of(1L))).errorKey(),
                "4 exemplaires au total (Main + Side) : refusé même si possédés");
        List<Long> sixtyOne = new ArrayList<>();
        for (long id = 1; id <= 20; id++) for (int i = 0; i < 3; i++) sixtyOne.add(id);
        sixtyOne.add(FUSION);                                       // la Fusion repart en Extra : 60 en Main, OK
        assertTrue(editor.importDeck(p, new DeckCode.Parsed("big", sixtyOne, List.of(), List.of())).ok());
        assertEquals("ygocraft.deck.error.import_empty", editor.importDeck(p, new DeckCode.Parsed("x", List.of(), List.of(), List.of())).errorKey());
        DeckEditor.ImportResult moved = editor.importDeck(p, new DeckCode.Parsed("", List.of(FUSION, 2L), List.of(3L), List.of()));
        Deck d = p.decks().get(moved.deckId());
        assertEquals(List.of(FUSION), d.extra(), "carte d'Extra Deck remise en Extra");
        assertEquals(List.of(2L, 3L), d.main(), "et inversement");
        assertEquals("Imported deck", d.name(), "un .ydk n'a pas de nom");
        while (p.decks().size() < PlayerProfile.MAX_DECKS) editor.create(p, "x");
        assertEquals("ygocraft.deck.error.too_many", editor.importDeck(p, new DeckCode.Parsed("y", List.of(1L), List.of(), List.of())).errorKey());
    }

    @Test
    void importTravelsInTheDeckEditMessage() {
        String code = DeckCode.encode("A", forty(), List.of(), List.of());
        var msg = new Message.DeckEdit(Message.DeckOp.IMPORT, "", code, 0, null);
        assertEquals(msg, ProtocolCodec.decode(ProtocolCodec.encode(msg)));
    }
}
