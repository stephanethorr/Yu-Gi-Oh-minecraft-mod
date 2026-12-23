package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Juillet et août 2006 (Lord of the Storm, Ultimate Beginner's Pack, Sneak Peek POTD) : un test par carte à script. */
class SpecialBatchVTest {
    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static RealDuel main() { return SpecialBatchATest.main(); }

    @Test
    void simorghNeedsWindTributesAndBurnsTheTurnPlayer() {
        RealDuel d = main();
        CardInstance simorgh = d.hand("Simorgh, Bird of Divinity", 0);
        CardInstance girl = d.monster("Harpie Girl", 0), duck = d.monster("Sonic Duck", 0), beaver = d.monster("Beaver Warrior", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(simorgh.uid, List.of(girl.uid, beaver.uid))).accepted());
        d.ok(0, new Action.NormalSummon(simorgh.uid, List.of(girl.uid, duck.uid)));
        d.settle();
        int lp = d.lp(0), other = d.lp(1);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(lp - 1000, d.lp(0), "End Phase du joueur 0");
        assertEquals(other, d.lp(1));
        d.setCard("Waboku", 1);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(other - 500, d.lp(1), "1 Magie/Piège : 500");
    }

    @Test
    void sonicShooterAttacksDirectlyWithoutBackrow() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance shooter = d.monster("Sonic Shooter", 0);
        d.monster("Summoned Skull", 1);
        int lp = d.lp(1);
        d.ok(0, new Action.DeclareAttack(shooter.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(lp - 1300, d.lp(1));
    }

    @Test
    void sonicShooterIsBlockedByASpellTrap() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance shooter = d.monster("Sonic Shooter", 0);
        d.monster("Summoned Skull", 1);
        d.setCard("Waboku", 1);
        assertFalse(d.submit(0, new Action.DeclareAttack(shooter.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void hystericPartyRevivesEveryHarpieAndTakesThemBack() {
        RealDuel d = main();
        CardInstance party = d.setCard("Hysteric Party", 0), typhoon = d.hand("Mystical Space Typhoon", 0);
        d.hand("Kuriboh", 0);
        CardInstance one = d.hand("Harpie Lady 1", 0), two = d.hand("Harpie Lady 2", 0), sisters = d.hand("Harpie Lady Sisters", 0);
        for (CardInstance c : List.of(one, two, sisters)) d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1);
        d.activate(0, party);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, one));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, two));
        assertEquals(ZoneType.GRAVEYARD, zone(d, sisters), "pas une « Harpie Lady »");
        d.activate(0, typhoon, party);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, one));
        assertEquals(ZoneType.GRAVEYARD, zone(d, two));
    }

    @Test
    void hiddenSoldiersAnswerANormalSummon() {
        RealDuel d = main();
        CardInstance soldiers = d.setCard("Hidden Soldiers", 1), skull = d.hand("Summoned Skull", 1), kuriboh = d.hand("Kuriboh", 1);
        CardInstance girl = d.hand("Harpie Girl", 0);
        d.ok(0, new Action.NormalSummon(girl.uid, List.of()));
        d.untilOffered(1, soldiers);
        d.activate(1, soldiers);
        d.passAll();
        d.ok(1, new Action.Select(List.of(kuriboh.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kuriboh), "TÉNÈBRES Niveau 4 ou moins");
        assertEquals(ZoneType.HAND, zone(d, skull));
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Simorgh, Bird of Divinity", "Sonic Shooter", "Hysteric Party", "Hidden Soldiers", "Harpie Girl",
                "Sonic Duck", "Harpie Lady 1", "Harpie Lady 2", "Harpie Lady 3", "Mystical Space Typhoon", "Kuriboh",
                "Summoned Skull", "Monster Reborn", "Card Destruction", "Pot of Greed", "Waboku", "Heavy Storm", "Icarus Attack"};
        FocusFuzzTest.run(200, 754_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, List.of());
        });
    }
}
