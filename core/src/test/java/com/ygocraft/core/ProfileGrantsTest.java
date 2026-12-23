package com.ygocraft.core;

import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.profile.ProfileCodec;
import com.ygocraft.core.profile.ProfileGrants;
import com.ygocraft.core.profile.ProfileGrants.Status;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfileGrantsTest {
    private static Status give(PlayerProfile p, String id, long money, Map<Long, Integer> cards, Map<String, Integer> boosters) {
        return ProfileGrants.apply(p, id, money, cards, boosters, 1000, c -> c == 1L, "b"::equals);
    }

    @Test
    void appliedOnceEvenAfterReload() {
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        assertEquals(Status.APPLIED, give(p, "g1", 300, Map.of(1L, 2), Map.of("b", 3)));
        assertEquals(Status.ALREADY_APPLIED, give(p, "g1", 300, Map.of(1L, 2), Map.of("b", 3)));
        PlayerProfile again = ProfileCodec.decode(ProfileCodec.encode(p));
        assertEquals(Status.ALREADY_APPLIED, give(again, "g1", 300, Map.of(1L, 2), Map.of("b", 3)));
        assertEquals(300, again.wallet());
        assertEquals(2, again.count(1L));
        assertEquals(3, again.boostersOwed().get("b"));
    }

    @Test
    void refusedChangesNothing() {
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        assertEquals(Status.REFUSED, give(p, "g", 100, Map.of(2L, 1), Map.of()));
        assertEquals(Status.REFUSED, give(p, "g", 100, Map.of(1L, 1), Map.of("unknown", 1)));
        assertEquals(Status.REFUSED, give(p, "g", 100, Map.of(1L, -1), Map.of()));
        assertEquals(Status.REFUSED, give(p, "g", 100, Map.of(), Map.of("b", ProfileGrants.MAX_BOOSTERS_PER_GRANT + 1)));
        assertEquals(0, p.wallet());
        assertEquals(0, p.totalCards());
        assertTrue(p.grants().isEmpty());
    }

    @Test
    void walletIsClampedBothWays() {
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        assertEquals(Status.APPLIED, give(p, "up", 5000, Map.of(), Map.of()));
        assertEquals(1000, p.wallet());
        assertEquals(Status.APPLIED, give(p, "down", Long.MIN_VALUE, null, null));
        assertEquals(0, p.wallet());
    }

    @Test
    void oldProfileStillReads() {
        PlayerProfile p = ProfileCodec.decode("""
                {"format":1,"uuid":"00000000-0000-0000-0000-000000000001","wallet":5,"collection":{"1":1},"decks":[]}""");
        assertEquals(5, p.wallet());
        assertTrue(p.grants().isEmpty() && p.boostersOwed().isEmpty());
    }
}
