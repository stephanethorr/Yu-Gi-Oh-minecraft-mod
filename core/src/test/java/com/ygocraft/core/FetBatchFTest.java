package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** FET, lot F : LV5, effets durables, combat. */
class FetBatchFTest {

    private static CardInstance now(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }

    @Test
    void ultimateInsectLv5FromLv3WeakensOpponentsBy500() {
        RealDuel d = new RealDuel();
        CardInstance lv3 = d.monster("Ultimate Insect LV3", 0);
        CardInstance lv5 = d.deck("Ultimate Insect LV5", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.toTrigger(lv3);
        PgdBatchDTest.fire(d, lv3, "lv");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, lv5).zone());
        assertEquals(800 - 500, d.atk(elf));
    }

    @Test
    void silentSwordsmanLv5IgnoresOpponentSpells() {
        RealDuel d = new RealDuel();
        CardInstance sword = d.monster("Silent Swordsman LV5", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Lightning Vortex", 1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, sword).zone());
    }

    @Test
    void swordsOfConcealingLightHidesAndLocksThenExpires() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Mystical Elf", 1);
        CardInstance swords = d.hand("Swords of Concealing Light", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, swords);
        d.settle();
        assertFalse(now(d, elf).isFaceUp());
        d.advanceTo(2, Phase.MAIN1);
        assertFalse(d.submit(1, new Action.FlipSummon(elf.uid)).accepted(), "position verrouillée");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, now(d, swords).zone(), "1re Standby Phase");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, now(d, swords).zone(), "détruite à la 2e");
    }

    @Test
    void polePositionShieldsTheStrongestThenDestroysItWhenRemoved() {
        RealDuel d = new RealDuel();
        CardInstance skull = d.monster("Summoned Skull", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);
        CardInstance pole = d.setCard("Pole Position", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, pole);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Lightning Vortex", 1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, skull).zone(), "ATK la plus haute : pas affecté");
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), now(d, pole));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, skull).zone());
        assertEquals(ZoneType.MONSTER_ZONE, now(d, elf).zone());
    }

    @Test
    void deckDevastationVirusWipesSmallMonstersIncludingDraws() {
        RealDuel d = new RealDuel();
        CardInstance dm = d.monster("Dark Magician", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);
        CardInstance virus = d.setCard("Deck Devastation Virus", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, virus);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, dm).zone(), "Sacrifié");
        assertEquals(ZoneType.GRAVEYARD, now(d, elf).zone());
        assertEquals(0, d.handSize(1), "main de Beaver Warrior (1200) détruite");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(0, d.handSize(1), "la pioche aussi");
    }

    @Test
    void crossCounterDoublesReflectedDamageAndDestroysTheAttacker() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Mystical Elf", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance beaver = d.monster("Beaver Warrior", 1);
        CardInstance cc = d.setCard("Cross Counter", 0);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(beaver.uid, elf.uid));
        assertFalse(d.canUse(0, cc), "pas pendant la Battle Step");
        LodBatchBTest.priorityInDamageStep(d, 0);
        d.activate(0, cc);
        d.settle();
        assertEquals(8000 - 2 * 800, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, now(d, beaver).zone());
    }

    @Test
    void spiralSpearStrikePiercesAndGaiaDragonChampionDraws() {
        RealDuel d = new RealDuel();
        CardInstance gaia = d.monster("Gaia the Dragon Champion", 0);
        CardInstance elf = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Spiral Spear Strike", 0));
        d.settle();
        d.toBattle(3);
        int hand = d.handSize(0);
        d.ok(0, new Action.DeclareAttack(gaia.uid, elf.uid));
        d.settle();
        assertEquals(8000 - 600, d.lp(1));
        assertEquals(hand + 2 - 1, d.handSize(0));
    }
}
