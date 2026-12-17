package com.ygocraft.core;

import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** TLM, lot I : Shifting Shadows, Mid Shield Gardna, D.D. Survivor. */
class TlmBatchITest {

    @Test
    void shiftingShadowsCosts300AndNeedsTwoFaceDownMonsters() {
        RealDuel d = new RealDuel();
        d.monster("Mystical Elf", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance shadows = d.hand("Shifting Shadows", 0);
        d.activate(0, shadows);
        d.settle();
        assertFalse(d.canUse(0, shadows), "un seul monstre face verso");
        d.monster("Celtic Guardian", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.activate(0, shadows, "shift");
        d.settle();
        assertEquals(8000 - 300, d.lp(0));
        assertEquals(2, d.e.state().player(0).monsters().stream().filter(c -> c.position() == BattlePosition.FACE_DOWN_DEFENSE).count());
        assertFalse(d.canUse(0, shadows), "une fois par tour");
    }

    @Test
    void midShieldGardnaNegatesASpellThatTargetsItFaceDown() {
        RealDuel d = new RealDuel();
        CardInstance gardna = d.monster("Mid Shield Gardna", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance moon = d.hand("Change of Heart", 0);
        d.activate(0, moon, gardna);
        d.settle();
        CardInstance g = d.e.state().card(gardna.uid);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, g.position(), "retourné en Défense face recto");
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(moon.uid).zone());
        assertEquals(1, g.controller(), "Change of Heart annulé");
    }

    @Test
    void midShieldGardnaDoesNotProtectWhileFaceUp() {
        RealDuel d = new RealDuel();
        CardInstance gardna = d.monster("Mid Shield Gardna", 1, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Book of Moon", 0), gardna);
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, d.e.state().card(gardna.uid).position());
    }

    @Test
    void ddSurvivorReturnsAtTheEndPhaseAfterBeingBanishedFaceUp() {
        RealDuel d = new RealDuel();
        CardInstance survivor = d.monster("D.D. Survivor", 0);
        d.monster("Banisher of the Light", 1);                          // détruit → banni à la place
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Fissure", 1));
        d.settle();
        assertEquals(ZoneType.BANISHED, d.e.state().card(survivor.uid).zone());
        d.advanceTo(3, Phase.MAIN1);
        assertNotNull(d.onField(0, "D.D. Survivor"), "revenu pendant la End Phase");
    }

    @Test
    void ddSurvivorStaysBanishedIfItWasFaceDown() {
        RealDuel d = new RealDuel();
        CardInstance survivor = d.monster("D.D. Survivor", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.monster("Banisher of the Light", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Raigeki", 1));
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, d.e.state().card(survivor.uid).zone());
    }
}
