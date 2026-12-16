package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** AST, lot F — effets de monstres activés et effets de combat. */
class AstBatchFTest {

    private static long heads(RealDuel d) {
        return d.events(DuelEvent.CoinTossed.class).stream().filter(DuelEvent.CoinTossed::heads).count();
    }

    @Test
    void avatarOfThePotSendsAPotOfGreedToDrawThree() {
        RealDuel d = new RealDuel();
        CardInstance avatar = d.monster("Avatar of The Pot", 0), pot = d.hand("Pot of Greed", 0);
        d.advanceTo(1, Phase.MAIN1);
        int hand = d.e.state().player(0).hand().size();
        d.activate(0, avatar);
        d.ok(0, new Action.Select(List.of(pot.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, pot.zone());
        assertEquals(hand - 1 + 3, d.e.state().player(0).hand().size());
    }

    @Test
    void avatarNeedsAPotOfGreedInHand() {
        RealDuel d = new RealDuel();
        CardInstance avatar = d.monster("Avatar of The Pot", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, avatar));
    }

    @Test
    void ladyNinjaYaeDiscardsAWindMonsterToBounceTheirBackrow() {
        RealDuel d = new RealDuel();
        CardInstance yae = d.monster("Lady Ninja Yae", 0), wind = d.hand("Harpie Lady", 0);
        CardInstance t1 = d.setCard("Mirror Force", 1), t2 = d.setCard("Dark Hole", 1);
        CardInstance mine = d.setCard("Trap Hole", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, yae);
        d.ok(0, new Action.Select(List.of(wind.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, wind.zone());
        assertEquals(ZoneType.HAND, t1.zone());
        assertEquals(ZoneType.HAND, t2.zone());
        assertEquals(ZoneType.SPELL_TRAP_ZONE, mine.zone(), "vos propres cartes ne rentrent pas");
    }

    @Test
    void manThroTroTributesANormalMonsterForEightHundredDamage() {
        RealDuel d = new RealDuel();
        CardInstance tro = d.monster("Man-Thro' Tro'", 0), normal = d.monster("Beaver Warrior", 0), eff = d.monster("Kuriboh", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, tro);
        d.ok(0, new Action.Select(List.of(normal.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, normal.zone());
        assertEquals(ZoneType.MONSTER_ZONE, eff.zone());
        assertEquals(8000 - 800, d.lp(1));
    }

    @Test
    void lacoodaNeedsThreeCopiesAndTributesTwoToDrawThree() {
        RealDuel d = new RealDuel();
        CardInstance a = d.monster("3-Hump Lacooda", 0), b = d.monster("3-Hump Lacooda", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, a), "2 exemplaires seulement");
        CardInstance c = d.monster("3-Hump Lacooda", 0);
        int hand = d.e.state().player(0).hand().size();
        d.activate(0, a);
        d.ok(0, new Action.Select(List.of(b.uid, c.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, b.zone());
        assertEquals(ZoneType.GRAVEYARD, c.zone());
        assertEquals(ZoneType.MONSTER_ZONE, a.zone());
        assertEquals(hand + 3, d.e.state().player(0).hand().size());
    }

    @Test
    void blowbackDragonDestroysTheTargetOnTwoHeadsOrMore() {
        for (long seed = 1; seed <= 6; seed++) {
            RealDuel d = new RealDuel(seed);
            CardInstance dragon = d.monster("Blowback Dragon", 0);
            CardInstance foe = d.setCard("Mirror Force", 1);
            d.advanceTo(1, Phase.MAIN1);
            d.activate(0, dragon, foe);
            d.settle();
            assertEquals(3, d.events(DuelEvent.CoinTossed.class).size(), "3 lancers");
            assertEquals(heads(d) >= 2 ? ZoneType.GRAVEYARD : ZoneType.SPELL_TRAP_ZONE, foe.zone(), "graine " + seed);
        }
    }

    @Test
    void sandGamblerWipesTheSideMatchingThreeIdenticalTosses() {
        boolean sawHeads = false, sawTails = false, sawMixed = false;
        for (long seed = 1; seed <= 40 && !(sawHeads && sawTails && sawMixed); seed++) {
            RealDuel d = new RealDuel(seed);
            CardInstance gambler = d.monster("Sand Gambler", 0), mine = d.monster("Beaver Warrior", 0), foe = d.monster("Summoned Skull", 1);
            d.advanceTo(1, Phase.MAIN1);
            d.activate(0, gambler);
            d.settle();
            long h = heads(d);
            assertEquals(h == 3 ? ZoneType.GRAVEYARD : ZoneType.MONSTER_ZONE, foe.zone(), "graine " + seed);
            assertEquals(h == 0 ? ZoneType.GRAVEYARD : ZoneType.MONSTER_ZONE, mine.zone(), "graine " + seed);
            sawHeads |= h == 3;
            sawTails |= h == 0;
            sawMixed |= h == 1 || h == 2;
        }
        assertTrue(sawHeads && sawTails && sawMixed, "les 3 cas ont été vus");
    }

    @Test
    void zaborgDestroysAMonsterWhenTributeSummoned() {
        RealDuel d = new RealDuel();
        CardInstance zaborg = d.hand("Zaborg the Thunder Monarch", 0), t1 = d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(zaborg.uid, List.of(t1.uid)));
        PgdBatchDTest.fire(d, zaborg, "zaborg", foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zaborg.zone());
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
    }

    @Test
    void twoThousandNeedlesDestroysAWeakerAttackerAtTheEndOfTheDamageStep() {
        RealDuel d = new RealDuel();
        CardInstance needles = d.monster("Two Thousand Needles", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, needles.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, foe.zone(), "ATK 1200 < DEF 1800");
        assertEquals(ZoneType.MONSTER_ZONE, needles.zone());
    }

    @Test
    void discFighterDestroysAHeavyDefenderWithoutDamageCalculation() {
        RealDuel d = new RealDuel();
        CardInstance fighter = d.monster("Disc Fighter", 0);
        CardInstance wall = d.monster("Giant Soldier of Stone", 1, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(fighter.uid, wall.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, wall.zone());
        assertEquals(ZoneType.MONSTER_ZONE, fighter.zone());
        assertEquals(8000, d.lp(0), "aucun dommage de combat (1000 ATK < 2000 DEF)");
    }

    @Test
    void discFighterIgnoresADefenderBelowTwoThousand() {
        RealDuel d = new RealDuel();
        CardInstance fighter = d.monster("Disc Fighter", 0);
        CardInstance low = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);   // DEF 2000 : seuil atteint
        CardInstance below = d.monster("Petit Angel", 1, BattlePosition.FACE_UP_DEFENSE);  // DEF 900
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(fighter.uid, below.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, below.zone(), "ATK 1000 > DEF 900 : détruit au combat normal");
        assertNotNull(low);
    }

    @Test
    void jujitsuMasterPutsItsOpponentOnTopOfTheDeckWhileInDefense() {
        RealDuel d = new RealDuel();
        CardInstance master = d.monster("Legendary Jujitsu Master", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance foe = d.monster("Petit Angel", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, master.uid));
        d.settle();
        assertEquals("Petit Angel", d.e.state().player(1).deck().getFirst().data.name());
    }
}
