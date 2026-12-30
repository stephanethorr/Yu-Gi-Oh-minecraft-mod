package com.ygocraft.core.hologram;

import com.ygocraft.core.deck.Deck;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.CardRepository;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CompanionTest {
    private static CardData monster(long id, int level, int atk) {
        return CardData.monster(id, "m" + id, new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.LIGHT, MonsterRace.DRAGON,
                level, atk, 0), "");
    }

    private static final Map<Long, CardData> CARDS = Map.of(1L, monster(1, 4, 1400), 2L, monster(2, 4, 3000),
            3L, monster(3, 8, 3000), 4L, CardData.spell(4, "s", SpellType.NORMAL, ""));
    private static final CardRepository REPO = id -> Optional.ofNullable(CARDS.get(id));

    private static long of(long cover, Long... main) {
        return Companion.of(new Deck("d", "d", List.of(main), List.of(), List.of(), cover), REPO);
    }

    @Test
    void chosenMonsterCoverWins() { assertEquals(1, of(1, 1L, 2L, 3L)); }

    @Test
    void spellOrMissingCoverGivesTheStrongestMonsterByAtkThenLevel() {
        assertEquals(3, of(4, 1L, 2L, 3L, 4L));
        assertEquals(3, of(0, 1L, 2L, 3L));
        assertEquals(2, of(99, 1L, 2L));                     // couverture retirée du deck
    }

    @Test
    void noMonsterMeansNoCompanion() {
        assertEquals(0, of(4, 4L));
        assertEquals(0, of(0));
        assertEquals(0, Companion.of(null, REPO));
    }
}
