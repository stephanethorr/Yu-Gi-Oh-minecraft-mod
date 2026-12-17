package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchBTest.until;
import static org.junit.jupiter.api.Assertions.*;

/** SOD, lot E : dommages annulés (Barrières), Invocations (Two-Man Cell Battle, Big Wave, doubles Sacrifices). */
class SodBatchETest {

    /** Passe les fenêtres du joueur 1 jusqu'à ce que le joueur 0 puisse répondre. */
    static void untilWindowOf0(RealDuel d) {
        for (int i = 0; i < 20; i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) {
                if (w.player() == 0) return;
                d.ok(1, new Action.Pass());
            } else fail("pas de fenêtre pour le joueur 0 : " + d.decision());
        }
    }

    @Test
    void spiritBarrierBlocksBattleDamageWhileYouControlAMonster() {
        RealDuel d = new RealDuel();
        CardInstance barrier = d.setCard("Spirit Barrier", 0);
        CardInstance elf = d.monster("Mystical Elf", 0);                // 800 ATK
        CardInstance guardian = d.monster("Celtic Guardian", 1);        // 1400 ATK
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, barrier);
        d.settle();
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(guardian.uid, elf.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, elf.zone());
        assertEquals(8000, d.lp(0));
    }

    @Test
    void spiritBarrierDoesNothingWithoutAMonster() {
        RealDuel d = new RealDuel();
        CardInstance barrier = d.setCard("Spirit Barrier", 0);
        CardInstance guardian = d.monster("Celtic Guardian", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, barrier);
        d.settle();
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(guardian.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 1400, d.lp(0));
    }

    @Test
    void hallowedLifeBarrierZeroesBattleAndEffectDamageFromTheOpponentThisTurn() {
        RealDuel d = new RealDuel();
        CardInstance barrier = d.setCard("Hallowed Life Barrier", 0);
        CardInstance guardian = d.monster("Celtic Guardian", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(guardian.uid, Action.DeclareAttack.DIRECT));
        untilWindowOf0(d);
        int hand = d.where(0, ZoneType.HAND, c -> true).size();
        d.activate(0, barrier);
        PendingDecision.SelectCards cost = (PendingDecision.SelectCards) d.decision();
        d.ok(0, new Action.Select(List.of(cost.candidates().getFirst())));
        d.settle();
        assertEquals(hand - 1, d.where(0, ZoneType.HAND, c -> true).size(), "1 carte défaussée");
        assertEquals(8000, d.lp(0), "dommages de combat annulés");
        d.advanceTo(2, Phase.MAIN2);
        CardInstance hinotama = d.hand("Hinotama", 1);
        d.activate(1, hinotama);
        d.settle();
        assertEquals(8000, d.lp(0), "dommages d'effet annulés");
        d.advanceTo(4, Phase.MAIN1);
        CardInstance again = d.hand("Hinotama", 1);
        d.activate(1, again);
        d.settle();
        assertEquals(8000 - 500, d.lp(0), "seulement pendant ce tour");
    }

    @Test
    void twoManCellBattleLetsTheTurnPlayerSummonALevel4NormalAtTheEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance cell = d.setCard("Two-Man Cell Battle", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, cell);
        d.settle();
        CardInstance beaver = d.hand("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN2);
        d.ok(1, new Action.NextPhase());
        d.toTrigger(cell);
        assertEquals(1, ((PendingDecision.PlaceTrigger) d.decision()).player(), "déclencheur du joueur du tour (EDOPro : des deux côtés)");
        PgdBatchDTest.fire(d, cell, "cell");
        PendingDecision.SelectCards pick = until(d, "ygocraft.select.special_summon_any");
        assertEquals(1, pick.player(), "c'est le joueur du tour qui choisit");
        d.ok(1, new Action.Select(List.of(beaver.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(beaver.uid).zone());
        assertEquals(1, d.e.state().card(beaver.uid).controller());
    }

    @Test
    void bigWaveSmallWaveReplacesDestroyedWaterMonstersFromTheHand() {
        RealDuel d = new RealDuel();
        CardInstance wave = d.hand("Big Wave Small Wave", 0);
        CardInstance angler = d.monster("Unshaven Angler", 0);
        CardInstance gogiga = d.hand("Gogiga Gagagigo", 0), other = d.hand("Unshaven Angler", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, wave);
        PendingDecision.SelectCards pick = until(d, "ygocraft.select.special_summon_any");
        assertEquals(1, pick.max(), "autant que de monstres WATER détruits");
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(angler.uid).zone(), "détruit avant le choix (EDOPro)");
        d.ok(0, new Action.Select(List.of(gogiga.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(angler.uid).zone());
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(gogiga.uid).zone());
        assertEquals(ZoneType.HAND, other.zone());
    }

    @Test
    void anglerAndTrojanHorseCountAsTwoTributesForTheirAttribute() {
        RealDuel d = new RealDuel();
        CardInstance angler = d.monster("Unshaven Angler", 0);
        CardInstance gogiga = d.hand("Gogiga Gagagigo", 0), dark = d.hand("Dark Magician", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.NormalSummon(dark.uid, List.of(angler.uid))).accepted(), "DARK : 1 Sacrifice ne suffit pas");
        d.ok(0, new Action.NormalSummon(gogiga.uid, List.of(angler.uid)));
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(gogiga.uid).zone());

        RealDuel t = new RealDuel();
        CardInstance horse = t.monster("The Trojan Horse", 0);
        CardInstance bug = t.hand("Metal Armored Bug", 0);
        t.advanceTo(1, Phase.MAIN1);
        t.ok(0, new Action.NormalSummon(bug.uid, List.of(horse.uid)));
        assertEquals(ZoneType.MONSTER_ZONE, t.e.state().card(bug.uid).zone());
    }
}
