package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** IOC, 24h-1 — les 7 monstres Invoqués Spécialement en bannissant des monstres du Cimetière. */
class IocBatchATest {

    /** Lance la procédure puis répond à la question de bannissement avec les cartes données (par uid). */
    private static boolean procedure(RealDuel d, CardInstance m, CardInstance... banish) {
        if (!d.submit(0, new Action.ProcedureSummon(m.uid, List.of(), Action.ANY_ZONE)).accepted()) return false;
        var r = d.submit(0, new Action.Select(java.util.Arrays.stream(banish).map(c -> c.uid).toList()));
        if (!r.accepted()) return false;
        while (d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.SelectCards p && p.player() == 0)
            d.ok(0, new Action.Select(p.candidates().subList(0, p.min())));             // position
        return true;
    }

    // ================================================================== procédure « 1 LIGHT et 1 DARK »

    @Test
    void chaosMonstersNeedOneLightAndOneDarkMonster() {
        RealDuel d = new RealDuel();
        CardInstance dark1 = d.grave("Summoned Skull", 0), dark2 = d.grave("Dark Magician", 0);
        CardInstance ced = d.hand("Chaos Emperor Dragon - Envoy of the End", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.ProcedureSummon(ced.uid, List.of(), Action.ANY_ZONE)).accepted(), "aucun LIGHT");
        CardInstance light = d.grave("Mystical Elf", 0);
        assertFalse(procedure(d, ced, dark1, dark2), "2 DARK ne suffisent pas");
        assertEquals(ZoneType.HAND, ced.zone());
        d.ok(0, new Action.Select(List.of(dark1.uid, light.uid)));                      // même question toujours ouverte
        assertEquals(ZoneType.MONSTER_ZONE, ced.zone());
        assertEquals(ZoneType.BANISHED, dark1.zone());
        assertEquals(ZoneType.BANISHED, light.zone());
        assertEquals(ZoneType.GRAVEYARD, dark2.zone());
    }

    @Test
    void chaosEmperorDragonSendsEverythingAndBurnsTheOpponent() {
        RealDuel d = new RealDuel();
        CardInstance ced = d.monster("Chaos Emperor Dragon - Envoy of the End", 0);
        CardInstance mine = d.hand("Beaver Warrior", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance foeHand = d.hand("Gemini Elf", 1);
        CardInstance foeTrap = d.setCard("Trap Hole", 1);
        CardInstance myTrap = d.setCard("Mirror Force", 0);
        d.advanceTo(1, Phase.MAIN1);
        int foeCards = d.e.state().player(1).hand().size() + 2;     // main + Monstre + Piège
        d.activate(0, ced, "chaos");
        d.settle();
        for (CardInstance c : List.of(ced, mine, myTrap)) assertEquals(ZoneType.GRAVEYARD, c.zone(), c.data.name());
        for (CardInstance c : List.of(foe, foeHand, foeTrap)) assertEquals(ZoneType.GRAVEYARD, c.zone(), c.data.name());
        assertEquals(8000 - 1000, d.lp(0));
        assertEquals(8000 - 300 * foeCards, d.lp(1), "300 par carte adverse envoyée");
    }

    @Test
    void chaosEmperorDragonLocksYourOtherActivationsThisTurn() {
        RealDuel d = new RealDuel();
        CardInstance ced = d.monster("Chaos Emperor Dragon - Envoy of the End", 0);
        d.hand("Dark Hole", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, ced, "chaos");
        d.settle();
        CardInstance late = d.hand("Dark Hole", 0);
        assertFalse(d.canUse(0, late), "plus d'autre activation ce tour-ci");
    }

    // ================================================================== Black Luster Soldier / Chaos Sorcerer

    @Test
    void chaosSorcererBanishesATargetThenCannotAttack() {
        RealDuel d = new RealDuel();
        CardInstance sorc = d.monster("Chaos Sorcerer", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, sorc, "sorcerer", foe);
        d.settle();
        assertEquals(ZoneType.BANISHED, foe.zone());
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(sorc.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void blackLusterSoldierBanishesOrAttacksTwiceButNotBoth() {
        RealDuel d = new RealDuel();
        CardInstance bls = d.monster("Black Luster Soldier - Envoy of the Beginning", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(bls.uid, foe.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
        d.settle();
        var second = d.submit(0, new Action.DeclareAttack(bls.uid, d.e.state().player(1).monsters().getFirst().uid));
        assertTrue(second.accepted(), "seconde attaque après destruction");
    }

    // ================================================================== les autres

    @Test
    void infernoBurnsFifteenHundredWhenItDestroysAMonster() {
        RealDuel d = new RealDuel();
        CardInstance inf = d.monster("Inferno", 0);
        CardInstance foe = d.monster("Mystical Elf", 1);                // 800 d'ATK
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(inf.uid, foe.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
        assertEquals(8000 - 300 - 1500, d.lp(1), "dommages de combat puis 1500");
    }

    @Test
    void fenrirMakesTheOpponentSkipTheNextDrawPhase() {
        RealDuel d = new RealDuel();
        CardInstance fen = d.monster("Fenrir", 0);
        CardInstance foe = d.monster("Hayabusa Knight", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(fen.uid, foe.uid));
        d.settle();
        int hand = d.e.state().player(1).hand().size();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(hand, d.e.state().player(1).hand().size(), "pas de pioche");
    }

    @Test
    void gigantesDestroysAllSpellsAndTrapsWhenDestroyedInBattle() {
        RealDuel d = new RealDuel();
        CardInstance gig = d.monster("Gigantes", 0);
        CardInstance mine = d.setCard("Trap Hole", 0), theirs = d.setCard("Mirror Force", 1);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, gig.uid));
        while (d.decision() != null && d.e.pendingDecision().player() == 0 && !d.e.state().isOver() && gig.zone() == ZoneType.MONSTER_ZONE) d.settle();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, gig.zone());
        assertEquals(ZoneType.GRAVEYARD, mine.zone());
        assertEquals(ZoneType.GRAVEYARD, theirs.zone());
    }

    @Test
    void silpheedMakesTheOpponentDiscardWhenDestroyedInBattle() {
        RealDuel d = new RealDuel();
        CardInstance sil = d.monster("Silpheed", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.advanceTo(2, Phase.MAIN1);
        int hand = d.e.state().player(1).hand().size();
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, sil.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, sil.zone());
        assertEquals(hand - 1, d.e.state().player(1).hand().size());
    }
}
