package com.ygocraft.core;

import com.ygocraft.core.catalog.CardPrinting;
import com.ygocraft.core.catalog.CardSetInfo;
import com.ygocraft.core.catalog.InMemoryCardCatalog;
import com.ygocraft.core.deck.Deck;
import com.ygocraft.core.deck.DeckEditor;
import com.ygocraft.core.deck.DeckEditor.Section;
import com.ygocraft.core.deck.DeckProblem;
import com.ygocraft.core.deck.DeckValidator;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.profile.ProfileCodec;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.ProtocolCodec;
import com.ygocraft.core.rules.Banlist;
import com.ygocraft.core.rules.DeckRules;
import com.ygocraft.core.rules.UnlockPolicy;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DeckEditorTest {
    static final long FUSION = 999L;

    static CardData monster(long id, MonsterFrame frame) {
        return CardData.monster(id, "Card " + id, new MonsterData(frame, Set.of(), Attribute.DARK, MonsterRace.WARRIOR, 4, 1000, 1000), "");
    }

    static final InMemoryCardCatalog CATALOG;
    static {
        var b = InMemoryCardCatalog.builder()
                .set(new CardSetInfo("LOB", "Legend of Blue Eyes White Dragon", LocalDate.of(2002, 3, 8), "classic", 3));
        for (long id = 1; id <= 20; id++) b.card(monster(id, MonsterFrame.NORMAL)).printing(new CardPrinting(id, "LOB", "LOB-" + id, "common"));
        b.card(monster(FUSION, MonsterFrame.FUSION)).printing(new CardPrinting(FUSION, "LOB", "LOB-999", "rare"));
        CATALOG = b.build();
    }

    static final DeckRules RULES = new DeckRules(40, 60, 15, 15, 3, true);
    final DeckEditor editor = new DeckEditor(CATALOG, RULES);

    static PlayerProfile profileWith(int copiesEach) {
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        for (long id = 1; id <= 20; id++) p.addCards(id, copiesEach);
        p.addCards(FUSION, 1);
        return p;
    }

    @Test
    void createRenameDuplicateDeleteAndActiveDeck() {
        PlayerProfile p = profileWith(3);
        String a = editor.create(p, "  Dragons \n ").deckId();
        assertEquals("Dragons", p.decks().get(a).name());
        assertNull(p.activeDeckId(), "un nouveau deck ne devient pas actif tout seul");
        String b = editor.create(p, "dragons").deckId();
        assertEquals("dragons (2)", p.decks().get(b).name(), "noms uniques, sans tenir compte de la casse");
        assertEquals("Deck 3", p.decks().get(editor.create(p, "   ").deckId()).name(), "nom vide → nom par défaut");

        assertEquals("ygocraft.deck.error.name_empty", editor.rename(p, a, " "));
        assertNull(editor.rename(p, a, "x".repeat(80)));
        assertEquals(DeckEditor.MAX_NAME, p.decks().get(a).name().length());

        assertNull(editor.addCard(p, a, 1, Section.MAIN));
        String copy = editor.duplicate(p, a).deckId();
        assertEquals(List.of(1L), p.decks().get(copy).main());
        assertNotEquals(p.decks().get(a).name(), p.decks().get(copy).name());

        assertNull(editor.setActive(p, a));
        assertEquals(a, p.activeDeckId());
        assertNull(editor.delete(p, a));
        assertFalse(p.decks().containsKey(a));
        assertNotNull(p.activeDeckId(), "le deck actif supprimé est remplacé par un deck restant");
        assertNull(editor.setActive(p, ""));
        assertNull(p.activeDeckId(), "id vide = plus de deck actif (deck de prêt)");
        assertEquals("ygocraft.deck.error.unknown", editor.setActive(p, "nope"));
        assertEquals("ygocraft.deck.error.unknown", editor.delete(p, "nope"));
    }

    @Test
    void addAndRemoveRespectOwnershipCopiesAndSections() {
        PlayerProfile p = profileWith(2);
        p.addCards(5, 3);                               // 5 exemplaires de la carte 5
        String d = editor.create(p, "Test").deckId();
        assertNull(editor.addCard(p, d, 1, Section.MAIN));
        assertNull(editor.addCard(p, d, 1, Section.SIDE));
        assertEquals("ygocraft.deck.error.not_owned", editor.addCard(p, d, 1, Section.MAIN), "2 possédés, 2 dans le deck");
        for (int i = 0; i < 3; i++) assertNull(editor.addCard(p, d, 5, Section.MAIN));
        assertEquals("ygocraft.deck.error.max_copies", editor.addCard(p, d, 5, Section.MAIN));
        assertEquals("ygocraft.deck.error.unknown_card", editor.addCard(p, d, 12345, Section.MAIN));

        assertNull(editor.addCard(p, d, FUSION, Section.MAIN));
        Deck deck = p.decks().get(d);
        assertEquals(List.of(FUSION), deck.extra(), "une Fusion ajoutée « au Main » va dans l'Extra Deck");
        assertEquals(List.of(1L), deck.side());

        assertEquals("ygocraft.deck.error.not_in_deck", editor.removeCard(p, d, 1, Section.EXTRA));
        assertNull(editor.removeCard(p, d, 1, Section.SIDE));
        assertEquals(List.of(), p.decks().get(d).side());
        assertEquals("ygocraft.deck.error.unknown", editor.addCard(p, "nope", 1, Section.MAIN));
    }

    @Test
    void sectionLimitsAreHard() {
        PlayerProfile p = profileWith(3);
        DeckEditor small = new DeckEditor(CATALOG, new DeckRules(4, 5, 15, 1, 3, true));
        String d = small.create(p, "Small").deckId();
        for (long id = 1; id <= 5; id++) assertNull(small.addCard(p, d, id, Section.MAIN));
        assertEquals("ygocraft.deck.error.section_full", small.addCard(p, d, 6, Section.MAIN));
        assertNull(small.addCard(p, d, 6, Section.SIDE));
        assertEquals("ygocraft.deck.error.section_full", small.addCard(p, d, 7, Section.SIDE));
    }


    @Test
    void duelReadinessCoversEveryCase() {
        PlayerProfile p = profileWith(3);
        DeckValidator validator = new DeckValidator(CATALOG, RULES, Banlist.NONE, UnlockPolicy.everythingUnlocked());
        assertEquals(com.ygocraft.core.duel.DuelReadiness.Status.LOANER,
                com.ygocraft.core.duel.DuelReadiness.check(p, validator, true).status(), "sans deck actif : deck de prêt");
        var refused = com.ygocraft.core.duel.DuelReadiness.check(p, validator, false);
        assertEquals(com.ygocraft.core.duel.DuelReadiness.Status.NO_ACTIVE_DECK, refused.status());
        assertFalse(refused.canDuel(), "decks de prêt interdits par le serveur");

        String d = editor.create(p, "Main").deckId();
        editor.setActive(p, d);
        for (long id = 1; id <= 13; id++) for (int i = 0; i < 3; i++) assertNull(editor.addCard(p, d, id, Section.MAIN));
        var invalid = com.ygocraft.core.duel.DuelReadiness.check(p, validator, true);
        assertEquals(com.ygocraft.core.duel.DuelReadiness.Status.INVALID, invalid.status(), "deck actif invalide : jamais de deck de prêt à la place");
        assertFalse(invalid.problems().isEmpty());
        assertNull(editor.addCard(p, d, 14, Section.MAIN));
        var ready = com.ygocraft.core.duel.DuelReadiness.check(p, validator, false);
        assertEquals(com.ygocraft.core.duel.DuelReadiness.Status.READY, ready.status());
        assertEquals(40, ready.deck().main().size());
        assertTrue(com.ygocraft.core.duel.DuelReadiness.banlistProblems(ready).isEmpty());
        assertTrue(com.ygocraft.core.duel.DuelReadiness.banlistProblems(invalid).isEmpty(), "deck trop petit : pas un problème de liste");

        // le serveur change sa liste APRÈS la construction du deck : signalé, et plus de duel (même pas de deck de prêt)
        DeckValidator newList = new DeckValidator(CATALOG, RULES, new Banlist(Set.of(14L), Set.of(1L), Set.of(2L)),
                UnlockPolicy.everythingUnlocked());
        var banned = com.ygocraft.core.duel.DuelReadiness.check(p, newList, true);
        assertEquals(com.ygocraft.core.duel.DuelReadiness.Status.INVALID, banned.status());
        assertFalse(banned.canDuel());
        var listed = com.ygocraft.core.duel.DuelReadiness.banlistProblems(banned);
        assertEquals(3, listed.size(), "interdite (14), limitée en 3 (1), semi-limitée en 3 (2) : " + listed);
        assertEquals(Set.of(1L, 2L, 14L), listed.stream().map(DeckProblem::cardId).collect(java.util.stream.Collectors.toSet()));
        assertEquals(1, listed.stream().filter(x -> x.cardId() == 1L).findFirst().orElseThrow().expected(), "limitée : 1 exemplaire");
        assertEquals(2, listed.stream().filter(x -> x.cardId() == 2L).findFirst().orElseThrow().expected(), "semi-limitée : 2");
        // retour à l'ancienne liste : de nouveau prêt, plus rien à signaler
        assertTrue(com.ygocraft.core.duel.DuelReadiness.check(p, validator, true).canDuel());
    }
    @Test
    void activeDeckForDuelIsRevalidated() {
        PlayerProfile p = profileWith(3);
        DeckValidator validator = new DeckValidator(CATALOG, RULES, Banlist.NONE, UnlockPolicy.everythingUnlocked());
        assertFalse(DeckEditor.activeDeckForDuel(p, validator).hasActiveDeck(), "pas de deck actif → deck de prêt");

        String d = editor.create(p, "Main").deckId();
        editor.setActive(p, d);
        for (long id = 1; id <= 13; id++) for (int i = 0; i < 3; i++) assertNull(editor.addCard(p, d, id, Section.MAIN));
        var tooSmall = DeckEditor.activeDeckForDuel(p, validator);
        assertFalse(tooSmall.valid());
        assertEquals(DeckProblem.Code.MAIN_TOO_SMALL, tooSmall.problems().getFirst().code());
        assertEquals(39, tooSmall.problems().getFirst().actual());

        assertNull(editor.addCard(p, d, 14, Section.MAIN));
        assertTrue(DeckEditor.activeDeckForDuel(p, validator).valid());

        // la banlist change après la construction du deck : le duel doit être refusé
        DeckValidator banned = new DeckValidator(CATALOG, RULES, new Banlist(Set.of(14L), Set.of(1L), Set.of()),
                UnlockPolicy.everythingUnlocked());
        var choice = DeckEditor.activeDeckForDuel(p, banned);
        assertFalse(choice.valid());
        assertEquals(Set.of(DeckProblem.Code.FORBIDDEN, DeckProblem.Code.BANLIST_LIMIT_EXCEEDED),
                Set.copyOf(choice.problems().stream().map(DeckProblem::code).toList()));
    }

    @Test
    void decksSurviveSaveAndLoad() {
        PlayerProfile p = profileWith(3);
        String d = editor.create(p, "Sauvegardé").deckId();
        editor.addCard(p, d, 3, Section.MAIN);
        editor.addCard(p, d, FUSION, Section.MAIN);
        editor.setActive(p, d);
        PlayerProfile back = ProfileCodec.decode(ProfileCodec.encode(p));
        assertEquals(p.decks(), back.decks());
        assertEquals(d, back.activeDeckId());
    }

    @Test
    void deckMessagesRoundTrip() {
        var edit = new Message.DeckEdit(Message.DeckOp.ADD_CARD, "d1", "", 89631139L, Section.SIDE);
        assertEquals(edit, ProtocolCodec.decodeFromClient(ProtocolCodec.encode(edit)));
        var create = new Message.DeckEdit(Message.DeckOp.CREATE, null, "Dragons", 0, null);
        assertEquals(create, ProtocolCodec.decodeFromClient(ProtocolCodec.encode(create)));
        var state = new Message.DeckState(List.of(new Message.DeckSummary("d1", "Dragons", 38, 1, 0, false),
                new Message.DeckSummary("d2", "Vide", 0, 0, 0, false)), "d1", "d1", List.of(1L, 2L, 2L), List.of(FUSION), List.of(),
                List.of(DeckProblem.deck(DeckProblem.Code.MAIN_TOO_SMALL, 40, 38),
                        DeckProblem.card(DeckProblem.Code.NOT_ENOUGH_OWNED, 2L, 1, 2)), "ygocraft.deck.error.not_owned");
        assertEquals(state, ProtocolCodec.decode(ProtocolCodec.encode(state)));
        var empty = new Message.DeckState(List.of(), null, null, List.of(), List.of(), List.of(), List.of(), null);
        assertEquals(empty, ProtocolCodec.decode(ProtocolCodec.encode(empty)));
        assertTrue(empty.selected().isEmpty());
    }

    @Test
    void coverCardIsChosenFromTheDeckOrPickedAutomaticallyAndSaved() {
        PlayerProfile p = profileWith(3);
        String id = editor.create(p, "Cover").deckId();
        assertEquals(0, p.decks().get(id).displayedCover(), "deck vide : pas de couverture");
        assertNull(editor.addCard(p, id, 1, Section.MAIN));
        assertNull(editor.addCard(p, id, 2, Section.MAIN));
        long auto = p.decks().get(id).displayedCover();
        assertTrue(auto == 1 || auto == 2, "automatique : une carte du deck");
        assertEquals(auto, p.decks().get(id).displayedCover(), "stable d'un affichage à l'autre");
        assertEquals("ygocraft.deck.error.cover_not_in_deck", editor.setCover(p, id, 3));
        assertNull(editor.setCover(p, id, 2));
        assertEquals(2, p.decks().get(id).displayedCover());
        PlayerProfile back = ProfileCodec.decode(ProfileCodec.encode(p));
        assertEquals(2, back.decks().get(id).coverCardId(), "la couverture est sauvegardée");
        assertNull(editor.removeCard(p, id, 2, Section.MAIN));
        assertEquals(1, p.decks().get(id).displayedCover(), "couverture retirée du deck : retour à l'automatique");
    }
}
