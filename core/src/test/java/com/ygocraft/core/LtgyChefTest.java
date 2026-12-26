package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.state.CardInstance;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Cartes gardées par le chef : Summon Breaker, Geargiagear, Insect Armor with Laser Cannon. */
class LtgyChefTest {
    @Test
    void summonBreakerEndsTheTurnOnTheThirdSummon() {
        var d = turn(3);
        emptyHand(d, 0);
        var breaker = field(d, "Summon Breaker", 1);
        var a = d.hand("Celtic Guardian", 0);
        var trap = d.setCard("Geargiagear", 0);
        onDeck(d, "Geargiano", 0);
        onDeck(d, "Geargiano Mk-II", 0);
        var hidden = d.monster("Aqua Madoor", 0, com.ygocraft.engine.state.BattlePosition.FACE_DOWN_DEFENSE);
        normal(d, 0, a);
        d.passAll();
        d.ok(0, new Action.Activate(trap.uid, "activate", java.util.List.of()));
        d.settle();
        assertEquals(Phase.MAIN1, d.e.state().phase(), "2 monstres Invoqués ensemble = 1 Invocation (la 2e)");
        d.ok(0, new Action.FlipSummon(hidden.uid));
        fire(d, breaker);
        assertEquals(4, d.e.state().turnNumber(), "3e Invocation : End Phase, le tour est fini");
        d.passAll();
        d.settle();
    }

    @Test
    void geargiagearSummonsTwoWithOneMoreLevelOncePerTurn() {
        var d = turn(3);
        var trap = d.setCard("Geargiagear", 0);
        var other = d.setCard("Geargiagear", 0);
        onDeck(d, "Geargiano", 0);
        onDeck(d, "Geargiano Mk-II", 0);
        d.ok(0, new Action.Activate(trap.uid, "activate", java.util.List.of()));
        d.settle();
        var out = d.e.state().player(0).monsters();
        assertEquals(2, out.size());
        for (CardInstance c : out) assertEquals(c.data.monster().level() + 1, d.e.effectiveLevel(c));
        assertFalse(d.submit(0, new Action.Activate(other.uid, "activate", java.util.List.of())).accepted(), "1 par tour");
    }

    @Test
    void insectArmorGivesSevenHundredAtkToInsectsOnly() {
        var d = turn(3);
        var armor = d.hand("Insect Armor with Laser Cannon", 0);
        var insect = d.monster("Basic Insect", 0);
        var other = d.monster("Celtic Guardian", 0);
        assertFalse(d.submit(0, new Action.Activate(armor.uid, "activate", java.util.List.of(other.uid))).accepted());
        d.ok(0, new Action.Activate(armor.uid, "activate", java.util.List.of(insect.uid)));
        d.settle();
        assertEquals(1200, d.e.effectiveAtk(now(d, insect)));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, armor));
    }
}
