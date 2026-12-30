package com.ygocraft.core;

import com.ygocraft.core.config.ServerConfigParser;
import com.ygocraft.core.rules.Banlist;
import com.ygocraft.core.shadow.ShadowRules;
import com.ygocraft.core.shadow.ShadowRules.Settings;
import com.ygocraft.core.shadow.ShadowRules.Step;
import org.junit.jupiter.api.Test;

import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.*;

class ShadowRulesTest {
    @Test
    void neverSendsWithoutAnExit() {
        assertTrue(Settings.DEFAULTS.sends());
        assertFalse(new Settings(false, true, true, 20, true, true, false, 5).sends());
        assertFalse(new Settings(true, false, false, 20, true, true, false, 5).sends());
        assertTrue(new Settings(true, false, true, 20, true, true, false, 5).sends());
        assertTrue(new Settings(true, false, false, 20, true, true, true, 5).sends());
    }

    @Test
    void timedExitOpensAfterTheDelay() {
        assertFalse(Settings.DEFAULTS.timedExitOpen(45 * 60 - 1));
        assertTrue(Settings.DEFAULTS.timedExitOpen(45 * 60));
        assertFalse(new Settings(true, true, false, 20, true, true, false, 5).timedExitOpen(Long.MAX_VALUE));
    }

    @Test
    void nobodyStaysStuck() {
        Settings on = Settings.DEFAULTS, off = new Settings(false, true, true, 20, true, true, false, 5);
        assertEquals(Step.SEND, ShadowRules.step(on, true, false, false, false));
        assertEquals(Step.FORGET, ShadowRules.step(off, true, false, false, false));
        assertEquals(Step.NOTHING, ShadowRules.step(on, false, true, true, false));
        assertEquals(Step.RETURN, ShadowRules.step(off, false, true, true, false));
        assertEquals(Step.FORGET, ShadowRules.step(on, false, true, false, false));
        assertEquals(Step.RESCUE, ShadowRules.step(on, false, false, true, false));
        assertEquals(Step.NOTHING, ShadowRules.step(on, false, false, true, true));
        assertEquals(Step.NOTHING, ShadowRules.step(on, false, false, false, false));
    }

    @Test
    void readFromServerJson() {
        var read = ServerConfigParser.parse(new StringReader(
                "{\"shadow_realm\": {\"guardian_exit\": false, \"timed_exit_minutes\": 5, \"monsters\": false}}"), Banlist.NONE).config().shadow();
        assertEquals(new Settings(true, false, true, 5, true, false, true, 5), read);
        assertEquals(Settings.DEFAULTS, ServerConfigParser.parse(new StringReader("{}"), Banlist.NONE).config().shadow());
    }
}
