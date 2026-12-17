package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Bugs vus en jeu par le propriétaire (2026-12-17). */
class PlayerReportFixesTest {

    @Test
    void lightningVortexCannotDiscardItself() {
        RealDuel d = new RealDuel();
        d.monster("Mystical Elf", 1);
        CardInstance vortex = d.hand("Lightning Vortex", 0);
        d.advanceTo(1, Phase.MAIN1);
        for (CardInstance c : List.copyOf(d.e.state().player(0).hand()))
            if (c != vortex) d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1);   // main = Vortex seul
        assertFalse(d.canUse(0, vortex), "seule carte en main : pas de coût possible");
    }

    @Test
    void mysticSwordsmanLv4CanBeSetButNotSummoned() {
        RealDuel d = new RealDuel();
        CardInstance lv4 = d.hand("Mystic Swordsman LV4", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.NormalSummon(lv4.uid, List.of())).accepted());
        d.ok(0, new Action.SetMonster(lv4.uid, List.of()));
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, d.e.state().card(lv4.uid).position());
    }

    @Test
    void cyberTwinDragonAttacksTwice() {
        RealDuel d = new RealDuel();
        CardInstance twin = d.monster("Cyber Twin Dragon", 0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(twin.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        d.ok(0, new Action.DeclareAttack(twin.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 2 * 2800, d.lp(1));
    }

    @Test
    void cyberEndDragonPierces() {
        RealDuel d = new RealDuel();
        CardInstance end = d.monster("Cyber End Dragon", 0);
        CardInstance elf = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(end.uid, elf.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(elf.uid).zone());
        assertEquals(8000 - (4000 - 2000), d.lp(1));
    }
}
