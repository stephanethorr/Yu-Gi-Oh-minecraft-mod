package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.DcrBatchCTest.handOnly;
import static org.junit.jupiter.api.Assertions.*;

/** DCR, 24g-4b-1 — Gyaku-Gire Panda, Blindly Loyal Goblin, Despair / Fear from the Dark ({@link RealDuel}). */
class DcrBatchDTest {

    @Test
    void gyakuGirePandaGains500PerOpponentMonsterAndPierces() {
        RealDuel d = new RealDuel();
        CardInstance panda = d.monster("Gyaku-Gire Panda", 0);
        CardInstance wall = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        d.monster("Petit Angel", 1);
        assertEquals(800 + 2 * 500, d.e.effectiveAtk(panda));
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(panda.uid, wall.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, wall.zone(), "1800 contre 2000 DEF : pas détruit");
        d.monster("Celtic Guardian", 1);
        CardInstance weak = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        assertEquals(800 + 4 * 500, d.e.effectiveAtk(panda));
    }

    @Test
    void gyakuGirePandaInflictsPiercingDamage() {
        RealDuel d = new RealDuel();
        CardInstance panda = d.monster("Gyaku-Gire Panda", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);   // DEF 1500
        d.monster("Petit Angel", 1);
        d.monster("Celtic Guardian", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(panda.uid, foe.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
        assertEquals(8000 - (800 + 3 * 500 - 1500), d.lp(1), "perforation : ATK − DEF");
    }

    @Test
    void blindlyLoyalGoblinCannotChangeControl() {
        RealDuel d = new RealDuel();
        CardInstance goblin = d.monster("Blindly Loyal Goblin", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance heart = d.hand("Change of Heart", 0);
        if (d.canUse(0, heart)) {
            d.activate(0, heart, goblin);
            d.settle();
        }
        assertEquals(1, goblin.controller(), "le contrôle ne change pas");
    }

    @Test
    void fearFromTheDarkComesBackWhenTheOpponentDiscardsIt() {
        RealDuel d = new RealDuel();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance fear = d.hand("Fear from the Dark", 0);
        handOnly(d, 0, fear);
        d.activate(1, d.hand("Delinquent Duo", 1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, fear.zone(), "défaussée par l'adversaire : Invoquée");
    }

    @Test
    void despairFromTheDarkComesBackWhenTheOpponentDiscardsIt() {
        RealDuel d = new RealDuel();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance despair = d.hand("Despair from the Dark", 0);
        handOnly(d, 0, despair);
        d.activate(1, d.hand("Delinquent Duo", 1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, despair.zone());
    }
}
