package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Anciens « écarts restants » ABYR / CBLZ. */
class AbyrCblzGapsTest {

    @Test void masterCibleLaMagieDuCimetiere() {
        RealDuel d = turn(3);
        d.monster("Stoic of Prophecy", 0);
        CardInstance master = d.hand("Spellbook of the Master", 0), wisdom = d.hand("Spellbook of Wisdom", 0);
        CardInstance eternity = d.grave("Spellbook of Eternity", 0), banished = d.banished("Spellbook of Power", 0);
        d.setCard("Mystical Space Typhoon", 1);                    // une réponse garde la chaîne ouverte
        d.activate(0, master);
        d.choose(wisdom, eternity);
        d.choose(banished);
        assertEquals(List.of(banished.uid, eternity.uid), d.e.state().chain().links().getFirst().targetUids());
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, banished));
    }

    @Test void ticketVoitUnRenvoiAuDeckParUneRegle() {
        RealDuel d = turn(3);
        d.e.state().moveCard(d.hand("Madolche Ticket", 0), ZoneType.SPELL_TRAP_ZONE, 0, 0);
        d.e.state().player(0).spellTraps().getFirst().setFaceUp(true);
        CardInstance mew = d.monster("Madolche Mewfeuille", 0), wanted = d.deck("Madolche Baaple", 0);
        CardInstance trainee = d.monster("Amazoness Trainee", 1);
        d.toBattle(3);
        attack(d, mew, trainee);
        d.settle();
        assertEquals(1, d.where(0, ZoneType.DECK, c -> c.data.name().equals("Madolche Mewfeuille")).size());
        assertEquals(ZoneType.HAND, zone(d, wanted), "Ticket : le renvoi au Deck déclenche");
    }

    @Test void coppeliaSacrifieeParSoulExchange() {
        RealDuel d = turn(3);
        CardInstance cop = d.monster("Evilswarm Coppelia", 1), mine = d.monster("Celtic Guardian", 0);
        d.activate(0, d.hand("Soul Exchange", 0), cop);
        d.settle();
        CardInstance summoned = d.hand("Summoned Skull", 0);
        d.ok(0, new Action.NormalSummon(summoned.uid, List.of(cop.uid)));
        for (int i = 0; i < 6 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        assertTrue(d.decision() instanceof PendingDecision.PlaceTrigger q && q.player() == 1, "déclencheur : " + d.decision());
        assertNotNull(mine);
    }

    @Test void heroicAdvanceVaDroitAuCalcul() {
        RealDuel d = turn(2);
        CardInstance watch = d.monster("Heroic Challenger - Night Watchman", 0), sword = d.monster("Heroic Challenger - Extra Sword", 0);
        CardInstance advance = d.setCard("Heroic Advance", 0), foe = d.monster("Gogogo Giant", 1);
        d.setCard("Shrink", 1);                                     // utilisable en Damage Step : ne doit plus être proposé après
        attack(d, foe, watch);
        d.windowFor(0);
        d.activate(0, advance, sword);
        d.windowFor(1);
        d.ok(1, new Action.Pass());
        while (d.e.state().chain().size() > 0 && d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
        assertNotEquals(BattleStep.DAMAGE, d.e.state().battleStep(), "calcul fait sans autre fenêtre : " + d.decision());
        assertEquals(8000, d.lp(0));
    }

    @Test void dododoBotIgnoreUneAuraPendantSonAttaque() {
        RealDuel d = turn(3);
        CardInstance bot = d.monster("Dododo Bot", 0);
        CardInstance burden = d.hand("Burden of the Mighty", 1);
        d.e.state().moveCard(burden, ZoneType.SPELL_TRAP_ZONE, 1, 0);
        burden.setFaceUp(true);
        int printed = bot.data.monster().atk();
        assertTrue(d.atk(bot) < printed);
        d.toBattle(3);
        attack(d, bot, null);
        d.settle();
        assertEquals(8000 - printed, d.lp(1));
        assertTrue(d.atk(bot) < printed, "après la Damage Step l'aura revient");
    }

    @Test void starDrawingLePiocheurEstLeXyz() {
        RealDuel d = turn(1);
        CardInstance star = d.monster("Star Drawing", 0), five = d.monster("Cyber Dragon", 0);
        CardInstance xyz = extra(d, "Tiras, Keeper of Genesis", 0);
        d.setCard("Mystical Space Typhoon", 1);
        procedure(d, 0, xyz, star, five);
        assertTrue(d.decision() instanceof PendingDecision.PlaceTrigger, d.decision() + " chaîne " + d.e.state().chain().size() + " main " + d.handSize(0));
    }

    @Test void memoryDemandeLaPositionAuRetour() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Memory of an Adversary", 0), foe = d.monster("Judge Man", 1);
        attack(d, foe, null);
        d.windowFor(0);
        d.activate(0, trap);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        for (int i = 0; i < 60 && !(d.decision() instanceof PendingDecision.SelectCards q && q.promptKey().equals("ygocraft.select.position")); i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else if (d.decision() instanceof PendingDecision.SelectCards q) d.ok(q.player(), new Action.Select(q.candidates().subList(0, q.min())));
            else d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
        }
        assertEquals(Phase.END, d.e.state().phase());
        assertEquals(4, d.e.state().turnNumber());
        option(d, 1);
        d.settle();
        assertFalse(d.e.state().card(foe.uid).position().isAttack());
        assertEquals(0, d.e.state().card(foe.uid).controller());
    }

    @Test void tribalrivalsSActiveMemeSiLAdversaireEstDejaDetruit() {
        RealDuel d = turn(3);
        CardInstance rivals = d.setCard("Xyz Tribalrivals", 0);
        d.activate(0, rivals);
        d.settle();
        CardInstance mine = d.monster("Snowdust Giant", 0), foe = d.monster("Celtic Guardian", 1);
        for (String unit : new String[]{"Aqua Madoor", "Tongyo"})
            d.e.state().moveCard(d.hand(unit, 0), ZoneType.OVERLAY, mine.controller(), mine.uid);
        d.toBattle(3);
        attack(d, mine, foe);
        d.toTrigger(rivals);
        fire(d, rivals);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "déjà détruit au combat : activé quand même");
    }
}
