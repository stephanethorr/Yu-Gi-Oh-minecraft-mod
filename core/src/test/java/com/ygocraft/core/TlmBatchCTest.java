package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** TLM, lot C : Legendary Black Belt, Kaminote Blow, Lone Wolf (soutiens de Chu-Ske / Monk Fighter / Master Monk). */
class TlmBatchCTest {

    @Test
    void legendaryBlackBeltBurnsForTheVictimsDef() {
        RealDuel d = new RealDuel();
        CardInstance monk = d.monster("Monk Fighter", 0), beaver = d.monster("Beaver Warrior", 1);
        CardInstance elf = d.monster("Mystical Elf", 0);
        CardInstance belt = d.hand("Legendary Black Belt", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.offer(0, belt).orElseThrow().targetCandidates().contains(elf.uid), "Equip only to Chu-Ske / Monk");
        d.activate(0, belt, monk);
        d.settle();
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(monk.uid, beaver.uid));
        d.settle();
        assertEquals(8000 - 100 - 1500, d.lp(1), "100 de combat + DEF de Beaver Warrior (1500)");
    }

    @Test
    void kaminoteBlowDestroysWhatBattledTheFighterAtTheEndOfTheDamageStep() {
        RealDuel d = new RealDuel();
        CardInstance blow = d.hand("Kaminote Blow", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.canUse(0, blow), "sans Chu-Ske / Monk face recto");

        RealDuel d2 = new RealDuel();
        CardInstance monk = d2.monster("Monk Fighter", 0), elf = d2.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance blow2 = d2.hand("Kaminote Blow", 0);
        d2.advanceTo(3, Phase.MAIN1);
        d2.activate(0, blow2);
        d2.settle();
        d2.toBattle(3);
        d2.ok(0, new Action.DeclareAttack(monk.uid, elf.uid));
        d2.settle();
        assertNull(d2.onField(1, "Mystical Elf"), "DEF 2000 > 1300 mais détruit à la fin du Damage Step");
        assertNotNull(d2.onField(0, "Monk Fighter"));
        assertEquals(8000, d2.lp(0), "Monk Fighter : pas de dommages de combat");
    }

    @Test
    void loneWolfProtectsTheOnlyFighterFromBattleAndOpponentMonsterEffects() {
        RealDuel d = new RealDuel();
        CardInstance monk = d.monster("Monk Fighter", 0), skull = d.monster("Summoned Skull", 1);
        CardInstance exiled = d.monster("Exiled Force", 1);
        CardInstance wolf = d.setCard("Lone Wolf", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, wolf, monk);
        d.settle();
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(monk.uid, skull.uid));
        d.settle();
        assertNotNull(d.onField(0, "Monk Fighter"), "indestructible au combat");
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, exiled, monk);
        d.settle();
        assertNotNull(d.onField(0, "Monk Fighter"), "insensible à l'effet de monstre adverse (Exiled Force)");
    }

    @Test
    void loneWolfNeedsTheFighterToBeTheOnlyMonster() {
        RealDuel d = new RealDuel();
        CardInstance monk = d.monster("Monk Fighter", 0);
        d.monster("Mystical Elf", 0);
        CardInstance wolf = d.setCard("Lone Wolf", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.canUse(0, wolf));
        assertNotNull(monk);
    }
}
