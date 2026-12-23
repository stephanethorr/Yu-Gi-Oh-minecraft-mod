package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** DP4, WC07, Jump Vol. 5 (4 et 6), CP03 : un test par carte à script. */
class SpecialBatchADTest {
    private static RealDuel main() { return SpecialBatchATest.main(); }

    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static void attack(RealDuel d, int p, CardInstance a, CardInstance t) {
        d.ok(p, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid));
    }

    private static void pickFirst(RealDuel d) {
        PendingDecision.SelectCards q = (PendingDecision.SelectCards) d.decision();
        d.ok(q.player(), new Action.Select(List.of(q.candidates().getFirst())));
    }

    @Test
    void infernalDragonBurnsOutThenReturnsForATribute() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance dragon = d.monster("Infernal Dragon", 0), fodder = d.monster("Beaver Warrior", 0);
        attack(d, 0, dragon, null);
        d.toTrigger(dragon);
        PgdBatchDTest.fire(d, dragon, "rebirth");
        pickFirst(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
    }

    @Test
    void ruthlessDenialSendsOneOfEach() {
        RealDuel d = main();
        CardInstance denial = d.hand("Ruthless Denial", 0), mine = d.monster("Beaver Warrior", 0);
        int theirs = d.handSize(1);
        d.activate(0, denial);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(theirs - 1, d.handSize(1));
    }

    @Test
    void returnSoulShufflesDestroyedMonstersBackInTheEndPhase() {
        RealDuel d = main();
        CardInstance soul = d.setCard("Return Soul", 0), beaver = d.monster("Beaver Warrior", 0);
        CardInstance old = d.grave("Summoned Skull", 0);
        assertFalse(d.canUse(0, soul), "seulement en End Phase");
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        d.untilOffered(0, soul);
        assertEquals(Phase.END, d.e.state().phase());
        d.activate(0, soul);
        d.settle();
        assertFalse(d.e.state().player(0).graveyard().stream().anyMatch(c -> c.data.equals(beaver.data)));
        assertEquals(ZoneType.GRAVEYARD, zone(d, old), "pas détruit ce tour");
    }

    private static void negatesOokazi(String trapName, boolean needsFusion) {
        RealDuel d = main();
        if (needsFusion) d.e.state().createCard(RealDuel.card("Cyber Twin Dragon"), 1, ZoneType.EXTRA_DECK);
        CardInstance trap = d.setCard(trapName, 1), ookazi = d.hand("Ookazi", 0);
        int lp = d.lp(1), mine = d.handSize(0), theirs = d.handSize(1);
        d.activate(0, ookazi);
        d.untilOffered(1, trap);
        d.activate(1, trap);
        d.settle();
        assertEquals(lp, d.lp(1));
        if (needsFusion) assertTrue(d.e.state().player(1).extraDeck().isEmpty());
        else {
            assertEquals(mine, d.handSize(0));          // Ookazi quittée, 1 piochée
            assertEquals(theirs + 1, d.handSize(1));
        }
    }

    @Test
    void damagePolarizerNegatesAndBothDraw() { negatesOokazi("Damage Polarizer", false); }

    @Test
    void fusionGuardPaysWithAFusion() { negatesOokazi("Fusion Guard", true); }

    @Test
    void spellStrikerAttacksDirectlyWithoutHurtingItsOwner() {
        RealDuel d = main();
        CardInstance striker = d.hand("Spell Striker", 0), spell = d.grave("Pot of Greed", 0);
        d.ok(0, new Action.ProcedureSummon(striker.uid, List.of(), Action.ANY_ZONE));
        pickFirst(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, striker));
        assertEquals(ZoneType.BANISHED, zone(d, spell));
        d.toBattle(3);
        CardInstance wall = d.monster("Summoned Skull", 1);
        int mine = d.lp(0), theirs = d.lp(1);
        attack(d, 0, striker, null);
        d.settle();
        assertEquals(theirs - 600, d.lp(1));
        d.advanceTo(4, Phase.MAIN1);
        d.toBattle(4);
        attack(d, 1, wall, striker);
        d.settle();
        assertEquals(mine, d.lp(0));
    }

    @Test
    void exploderDragonTakesItsKillerAndCancelsDamageWhenItAttacks() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance exploder = d.monster("Exploder Dragon", 0), skull = d.monster("Summoned Skull", 1);
        int mine = d.lp(0);
        attack(d, 0, exploder, skull);
        d.settle();
        assertEquals(mine, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, exploder));
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
    }

    @Test
    void diskCommanderDrawsOnceWhenRevived() {
        RealDuel d = main();
        CardInstance disk = d.grave("Destiny HERO - Disk Commander", 0), reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, disk);
        int before = d.handSize(0);
        d.toTrigger(disk);
        PgdBatchDTest.fire(d, disk, "disk");
        d.settle();
        assertEquals(before + 2, d.handSize(0));
    }

    @Test
    void diskCommanderCannotComeBackTheTurnItIsSent() {
        RealDuel d = main();
        CardInstance disk = d.monster("Destiny HERO - Disk Commander", 0);
        d.grave("Beaver Warrior", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).orElseThrow().targetCandidates().contains(disk.uid));
    }

    @Test
    void stratosSearchesOrDestroys() {
        RealDuel d = main();
        CardInstance stratos = d.hand("Elemental HERO Stratos", 0), ocean = d.deck("Elemental HERO Ocean", 0);
        d.ok(0, new Action.NormalSummon(stratos.uid, List.of()));
        PgdBatchDTest.fire(d, stratos, "stratos#search");
        d.passAll();
        pickFirst(d);
        assertEquals(ZoneType.HAND, zone(d, ocean));

        d = main();
        d.monster("Elemental HERO Ocean", 0);
        CardInstance trap = d.setCard("Trap Hole", 1);
        stratos = d.hand("Elemental HERO Stratos", 0);
        d.ok(0, new Action.NormalSummon(stratos.uid, List.of()));
        PgdBatchDTest.fire(d, stratos, "stratos#destroy");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test
    void oceanBringsBackAHeroAtStandby() {
        RealDuel d = main();
        CardInstance ocean = d.monster("Elemental HERO Ocean", 0), gone = d.grave("Elemental HERO Stratos", 0);
        d.toTrigger(ocean);
        assertEquals(Phase.STANDBY, d.e.state().phase());
        PgdBatchDTest.fire(d, ocean, "tide", gone);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, gone));
    }

    @Test
    void magiciansUniteBoostsOneAndHoldsBackTheOther() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance a = d.monster("Dark Magician", 0), b = d.monster("Dark Magician", 0);
        CardInstance unite = d.hand("Magicians Unite", 0);
        d.advanceTo(3, Phase.MAIN2);
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, unite, a);
        d.settle();
        assertEquals(3000, d.atk(a));
        d.toBattle(5);
        assertFalse(d.submit(0, new Action.DeclareAttack(b.uid, Action.DeclareAttack.DIRECT)).accepted());
        attack(d, 0, a, null);
    }
}
