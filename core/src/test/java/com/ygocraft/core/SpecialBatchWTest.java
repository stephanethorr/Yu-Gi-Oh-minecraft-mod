package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Automne 2006 (Tins, Pharaoh Tour, Jump 4-11, Sneak Peek CDIP) : un test par carte à script. */
class SpecialBatchWTest {
    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static RealDuel main() { return SpecialBatchATest.main(); }

    @Test
    void valkyriaProtectsTheOtherSpellcasters() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance skull = d.monster("Summoned Skull", 0);
        CardInstance valkyria = d.monster("Magician's Valkyria", 1), magician = d.monster("Dark Magician", 1);
        assertFalse(d.submit(0, new Action.DeclareAttack(skull.uid, magician.uid)).accepted());
        assertFalse(d.submit(0, new Action.DeclareAttack(skull.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.ok(0, new Action.DeclareAttack(skull.uid, valkyria.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, valkyria));
    }

    @Test
    void twoValkyriasProtectEachOther() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance skull = d.monster("Summoned Skull", 0);
        CardInstance one = d.monster("Magician's Valkyria", 1), two = d.monster("Magician's Valkyria", 1);
        for (int target : new int[]{one.uid, two.uid, Action.DeclareAttack.DIRECT})
            assertFalse(d.submit(0, new Action.DeclareAttack(skull.uid, target)).accepted());
    }

    @Test
    void justiBreakKeepsOnlyAttackPositionNormalMonsters() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance trap = d.setCard("Justi-Break", 1);
        CardInstance skull = d.monster("Summoned Skull", 0), valkyria = d.monster("Magician's Valkyria", 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1), beaver = d.monster("Beaver Warrior", 0);
        CardInstance guard = d.monster("Kuriboh", 1), wall = d.monster("Dark Magician", 1, BattlePosition.FACE_UP_DEFENSE);
        d.ok(0, new Action.DeclareAttack(skull.uid, dragon.uid));
        d.untilOffered(1, trap);
        d.activate(1, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, valkyria), "monstre à effet détruit");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beaver));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertEquals(ZoneType.GRAVEYARD, zone(d, guard), "monstre à effet détruit");
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall), "Normal en Défense détruit");
    }

    @Test
    void justiBreakNeedsAnAttackOnANormalMonster() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance trap = d.setCard("Justi-Break", 1);
        CardInstance skull = d.monster("Summoned Skull", 0), valkyria = d.monster("Magician's Valkyria", 1);
        d.ok(0, new Action.DeclareAttack(skull.uid, valkyria.uid));
        assertTrue(d.offer(1, trap).isEmpty());
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Magician's Valkyria", "Justi-Break", "Dark Magician", "Summoned Skull", "Beaver Warrior", "Kuriboh",
                "Elemental HERO Neos", "Cyber Dragon", "Shrink", "Toon World", "Toon Dark Magician Girl", "Mystical Space Typhoon",
                "Monster Reborn", "Pot of Greed", "Waboku", "Book of Moon", "Heavy Storm"};
        FocusFuzzTest.run(200, 754_101, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.List.of());
        });
    }
}
