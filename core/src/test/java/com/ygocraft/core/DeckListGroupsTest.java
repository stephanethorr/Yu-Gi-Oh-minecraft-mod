package com.ygocraft.core;

import com.ygocraft.core.deck.DeckListGroups;
import com.ygocraft.core.deck.DeckListGroups.Card;
import com.ygocraft.core.deck.DeckListGroups.Group;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Constructeur de deck : liste triée par type (Monstres, Magies, Pièges) avec le nombre de cartes de chaque groupe. */
class DeckListGroupsTest {

    private static final Map<Long, Card> CARDS = Map.of(
            1L, new Card(Group.TRAPS, 0, "Mirror Force"),
            2L, new Card(Group.MONSTERS, 4, "Sangan"),
            3L, new Card(Group.SPELLS, 0, "Pot of Greed"),
            4L, new Card(Group.MONSTERS, 7, "Dark Magician"),
            5L, new Card(Group.SPELLS, 0, "Dark Hole"),
            6L, new Card(Group.MONSTERS, 4, "Mystic Tomato"));

    @Test
    void monstersThenSpellsThenTrapsWithCounts() {
        var sections = DeckListGroups.group(List.of(1L, 2L, 3L, 2L, 4L, 5L, 6L, 1L, 2L), CARDS::get);
        assertEquals(List.of(Group.MONSTERS, Group.SPELLS, Group.TRAPS), sections.stream().map(DeckListGroups.Section::group).toList());
        assertEquals(List.of(5, 2, 2), sections.stream().map(DeckListGroups.Section::count).toList(), "exemplaires comptés");
        // monstres : Niveau décroissant, puis nom ; une ligne par carte avec ses exemplaires
        assertEquals(List.of(new DeckListGroups.Row(4L, 1), new DeckListGroups.Row(6L, 1), new DeckListGroups.Row(2L, 3)),
                sections.get(0).rows());
        assertEquals(List.of(5L, 3L), sections.get(1).rows().stream().map(DeckListGroups.Row::cardId).toList(), "Magies par nom");
        assertEquals(2, sections.get(2).rows().getFirst().copies());
    }

    @Test
    void emptyGroupsAreLeftOutAndUnknownCardsGoLast() {
        var sections = DeckListGroups.group(List.of(99L, 3L, 2L), CARDS::get);
        assertEquals(List.of(Group.MONSTERS, Group.SPELLS), sections.stream().map(DeckListGroups.Section::group).toList());
        assertEquals(99L, sections.getFirst().rows().getLast().cardId(), "carte inconnue en fin de groupe");
        assertTrue(DeckListGroups.group(List.of(), CARDS::get).isEmpty());
        assertEquals(Group.SPELLS, DeckListGroups.groupOf("spell"));
        assertEquals(Group.TRAPS, DeckListGroups.groupOf("trap"));
        assertEquals(Group.MONSTERS, DeckListGroups.groupOf("monster"));
    }
}
