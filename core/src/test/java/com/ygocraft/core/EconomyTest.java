package com.ygocraft.core;

import com.ygocraft.core.config.ServerConfig;
import com.ygocraft.core.economy.EconomyRules;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.profile.ProfileCodec;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EconomyTest {
    static final ServerConfig.Economy CFG = new ServerConfig.Economy("Points de Duel", "Duel Points", 500, 3, 100, 30, 50, 1000);

    @Test
    void creditIsCappedAndDebitIsAllOrNothing() {
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        p.lock().lock(); try { p.setWallet(950); } finally { p.lock().unlock(); }
        assertEquals(50, EconomyRules.credit(p, 100, CFG.maxBalance()), "plafond de 1000");
        assertEquals(1000, p.wallet());
        assertEquals(0, EconomyRules.credit(p, 10, CFG.maxBalance()));
        assertFalse(EconomyRules.debit(p, 1001));
        assertEquals(1000, p.wallet());
        assertTrue(EconomyRules.debit(p, 400));
        assertEquals(600, p.wallet());
    }

    @Test
    void duelRewardsResistFarming() {
        assertEquals(100, EconomyRules.duelReward(CFG, true, false, false, 6, false));
        assertEquals(30, EconomyRules.duelReward(CFG, false, false, false, 6, false));
        assertEquals(0, EconomyRules.duelReward(CFG, false, false, false, 6, true), "le perdant qui abandonne : rien");
        assertEquals(100, EconomyRules.duelReward(CFG, true, false, false, 6, false), "le gagnant garde sa récompense");
        assertEquals(0, EconomyRules.duelReward(CFG, true, false, false, 2, false), "duel trop court");
        assertEquals(0, EconomyRules.duelReward(CFG, true, false, true, 10, false), "contre le bot : entraînement");
        assertEquals(30, EconomyRules.duelReward(CFG, false, true, false, 8, false), "match nul");
    }

    @Test
    void dailyRewardOncePerDayAndPersisted() {
        PlayerProfile p = new PlayerProfile(UUID.randomUUID());
        LocalDate d = LocalDate.of(2026, 11, 25);
        assertEquals(50, EconomyRules.daily(p, CFG, d));
        assertEquals(0, EconomyRules.daily(p, CFG, d), "une seule fois par jour");
        PlayerProfile reloaded = ProfileCodec.decode(ProfileCodec.encode(p));
        assertEquals(0, EconomyRules.daily(reloaded, CFG, d), "mémorisé dans le profil");
        assertEquals(50, EconomyRules.daily(reloaded, CFG, d.plusDays(1)));
        assertEquals(100, reloaded.wallet());
    }
}
