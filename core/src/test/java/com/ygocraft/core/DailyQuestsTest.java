package com.ygocraft.core;

import com.ygocraft.core.daily.DailyQuests;
import com.ygocraft.core.daily.DailyQuests.DuelSummary;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.profile.ProfileCodec;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.CardKind;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DailyQuestsTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 30);
    /** Assez de défis pour avoir « play » et « win » quel que soit le tirage. */
    private static final DailyQuests.Settings ALL = new DailyQuests.Settings(true, 100, 100, 5);

    private static DuelSummary win(int turns) { return new DuelSummary(true, false, false, turns, List.of()); }

    private static List<String> ids(List<DailyQuests.Quest> q) { return q.stream().map(DailyQuests.Quest::id).sorted().toList(); }

    @Test
    void rewardedOnceADayAndResetTheNextDay() {
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        assertEquals(List.of("win"), ids(DailyQuests.record(p, ALL, DAY, win(5))));
        assertEquals(List.of("play"), ids(DailyQuests.record(p, ALL, DAY, win(5))));      // « play » : au 2e duel
        assertEquals(List.of(), DailyQuests.record(p, ALL, DAY, win(5)));
        PlayerProfile reloaded = ProfileCodec.decode(ProfileCodec.encode(p));
        assertEquals(List.of(), DailyQuests.record(reloaded, ALL, DAY, win(5)));
        assertEquals(List.of("win"), ids(DailyQuests.record(reloaded, ALL, DAY.plusDays(1), win(5))));
    }

    @Test
    void shortDuelsSurrenderAndDisabledCountForNothing() {
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        assertEquals(List.of(), DailyQuests.record(p, ALL, DAY, win(4)));
        assertEquals(List.of(), DailyQuests.record(p, ALL, DAY, new DuelSummary(false, true, false, 20, List.of())));
        assertEquals(List.of(), DailyQuests.record(p, new DailyQuests.Settings(false, 100, 100, 5), DAY, win(20)));
        assertEquals(0, DailyQuests.progress(p, DAY, "play"));
    }

    @Test
    void sameQuestsForEveryoneForTheDay() {
        assertEquals(DailyQuests.of(DAY, 3), DailyQuests.of(DAY, 3));
        assertEquals(3, DailyQuests.of(DAY, 3).size());
        assertTrue(java.util.stream.IntStream.range(0, 10).mapToObj(i -> DailyQuests.of(DAY.plusDays(i), 3)).distinct().count() > 5);
    }

    @Test
    void raceDeckNeedsEnoughDragons() {
        List<CardData> deck = new ArrayList<>(Collections.nCopies(8, monster(MonsterRace.DRAGON)));
        deck.addAll(Collections.nCopies(8, monster(MonsterRace.WARRIOR)));
        DailyQuests.Quest dragon = DailyQuests.of(DAY, 100).stream().filter(q -> q.id().equals("win_dragon")).findFirst().orElseThrow();
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        assertTrue(DailyQuests.record(p, ALL, DAY, new DuelSummary(true, false, false, 9, deck)).contains(dragon));
        deck.add(monster(MonsterRace.WARRIOR));                                    // plus assez : moins de la moitié
        assertFalse(DailyQuests.record(new PlayerProfile(UUID.randomUUID()), ALL, DAY,
                new DuelSummary(true, false, false, 9, deck)).contains(dragon));
    }

    private static CardData monster(MonsterRace race) {
        return new CardData(1, "Test", CardKind.MONSTER,
                new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.LIGHT, race, 4, 1000, 1000), null, null, "text");
    }
}
