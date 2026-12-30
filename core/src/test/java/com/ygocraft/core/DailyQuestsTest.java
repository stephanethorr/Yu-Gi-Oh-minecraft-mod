package com.ygocraft.core;

import com.ygocraft.core.daily.DailyQuests;
import com.ygocraft.core.daily.DailyQuests.DuelSummary;
import com.ygocraft.core.daily.DuelStats;
import com.ygocraft.engine.event.DuelEvent;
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
    private static final LocalDate FORMAT = LocalDate.of(2012, 1, 1);
    private static final LocalDate DAY = LocalDate.of(2026, 12, 30);
    /** Assez de défis pour avoir « play » et « win » quel que soit le tirage. */
    private static final DailyQuests.Settings ALL = new DailyQuests.Settings(true, 100, 100, 5);

    private static DuelSummary duel(boolean won, boolean surrendered, int turns, List<CardData> deck, DuelStats stats) {
        return new DuelSummary(won, surrendered, false, turns, deck, stats, 0, 8000);
    }

    private static DuelSummary win(int turns) { return duel(true, false, turns, List.of(), new DuelStats()); }

    private static List<String> record(PlayerProfile p, LocalDate day, DuelSummary d) {
        return DailyQuests.record(p, ALL, day, FORMAT, d).stream().map(DailyQuests.Quest::id).toList();
    }

    @Test
    void rewardedOnceADayAndResetTheNextDay() {
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        assertTrue(record(p, DAY, win(9)).contains("win"));
        assertTrue(record(p, DAY, win(9)).contains("play"));                       // « play » : au 2e duel
        assertFalse(record(p, DAY, win(9)).contains("win"));
        PlayerProfile reloaded = ProfileCodec.decode(ProfileCodec.encode(p));
        assertFalse(record(reloaded, DAY, win(9)).contains("win"));
        assertTrue(record(reloaded, DAY.plusDays(1), win(9)).contains("win"));
    }

    @Test
    void shortDuelsSurrenderAndDisabledCountForNothing() {
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        assertEquals(List.of(), record(p, DAY, win(4)));
        assertEquals(List.of(), record(p, DAY, duel(false, true, 20, List.of(), new DuelStats())));
        assertEquals(List.of(), DailyQuests.record(p, new DailyQuests.Settings(false, 100, 100, 5), DAY, FORMAT, win(20)));
        assertEquals(0, DailyQuests.progress(p, DAY, "play"));
    }

    @Test
    void damageAddsUpAcrossDuelsAndBestTurnResetsEachTurn() {
        DuelStats stats = new DuelStats();
        var state = new com.ygocraft.engine.state.DuelState(8000);
        stats.accept(List.of(new DuelEvent.BattleDamage(1, 2500), new DuelEvent.EffectDamage(1, 500, -1),
                new DuelEvent.TurnStarted(2, 1), new DuelEvent.TurnStarted(3, 0), new DuelEvent.BattleDamage(1, 1000)), state);
        assertEquals(2500, stats.get(0, DuelStats.Stat.BEST_HIT));
        assertEquals(3000, stats.get(0, DuelStats.Stat.BEST_TURN));
        assertEquals(4000, stats.get(1, DuelStats.Stat.DAMAGE_TAKEN));
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        List<String> first = record(p, DAY, duel(true, false, 9, List.of(), stats));
        assertTrue(first.containsAll(List.of("hit_2000", "no_damage")));
        assertFalse(first.contains("damage_5000"));
        assertTrue(record(p, DAY, duel(false, false, 9, List.of(), stats)).contains("damage_5000"));
    }

    @Test
    void oneQuestOfEachTierSameForEveryone() {
        var today = DailyQuests.of(DAY, FORMAT, 3);
        assertEquals(today, DailyQuests.of(DAY, FORMAT, 3));
        assertEquals(List.of(0, 1, 2), today.stream().map(DailyQuests.Quest::tier).toList());
        assertTrue(DailyQuests.all().size() >= 40);
        assertEquals(List.of(50L, 100L, 200L), today.stream().map(q -> q.reward(100)).toList());
        assertTrue(DailyQuests.of(DAY, LocalDate.of(2002, 6, 1), 100).stream()
                .noneMatch(q -> q.id().equals("synchro") || q.id().equals("xyz")));
    }

    @Test
    void raceDeckNeedsEnoughDragons() {
        List<CardData> deck = new ArrayList<>(Collections.nCopies(8, monster(MonsterRace.DRAGON)));
        deck.addAll(Collections.nCopies(8, monster(MonsterRace.WARRIOR)));
        assertTrue(record(new PlayerProfile(UUID.randomUUID()), DAY, duel(true, false, 9, deck, new DuelStats())).contains("win_dragon"));
        deck.add(monster(MonsterRace.WARRIOR));                                    // plus assez : moins de la moitié
        assertFalse(record(new PlayerProfile(UUID.randomUUID()), DAY, duel(true, false, 9, deck, new DuelStats())).contains("win_dragon"));
    }

    private static CardData monster(MonsterRace race) {
        return new CardData(1, "Test", CardKind.MONSTER,
                new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.LIGHT, race, 4, 1000, 1000), null, null, "text");
    }
}
