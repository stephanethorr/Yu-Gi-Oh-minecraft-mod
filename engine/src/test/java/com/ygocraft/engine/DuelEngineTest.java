package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.SpellSpeed;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

class DuelEngineTest {

    private static DuelEngine newEngine(DuelDeck d0, DuelDeck d1) {
        CardScriptRegistry scripts = new CardScriptRegistry();
        LobScripts.registerAll(scripts);
        DuelEngine engine = new DuelEngine(REPO, scripts, DuelConfig.STANDARD, 42L);
        engine.start(d0, d1, 0);
        return engine;
    }

    private static int firstInHand(DuelEngine e, int player) {
        return e.state().player(player).hand().getFirst().uid;
    }

    private static void ok(SubmitResult r) {
        assertTrue(r.accepted(), () -> "rejected: " + r.errorKey());
    }

    @Test
    void startingHandsAndNoDrawOnFirstTurn() {
        DuelEngine e = newEngine(deckOf(BEAVER_WARRIOR, 40), deckOf(MYSTIC_HORSEMAN, 40));
        assertEquals(5, e.state().player(0).hand().size());
        assertEquals(5, e.state().player(1).hand().size());
        assertEquals(Phase.MAIN1, e.state().phase());
        assertInstanceOf(PendingDecision.OpenGameState.class, e.pendingDecision());
    }

    @Test
    void normalSummonOpensResponseWindowThenBattleDamage() {
        DuelEngine e = newEngine(deckOf(BEAVER_WARRIOR, 40), deckOf(MYSTIC_HORSEMAN, 40));
        ok(e.submit(0, new Action.NormalSummon(firstInHand(e, 0), List.of())));
        // l'adversaire reçoit une fenêtre de réponse explicite
        PendingDecision d = e.pendingDecision();
        assertInstanceOf(PendingDecision.RespondWindow.class, d);
        assertEquals(1, d.player());
        assertFalse(e.submit(0, new Action.NextPhase()).accepted(), "pas d'action tant que la fenêtre est ouverte");
        ok(e.submit(1, new Action.Pass()));
        // 2e Invocation Normale refusée
        assertEquals(DuelEngine.E_ALREADY_SUMMONED,
                e.submit(0, new Action.NormalSummon(firstInHand(e, 0), List.of())).errorKey());
        ok(e.submit(0, new Action.NextPhase()));               // tour 1 : pas de Battle Phase → fin du tour
        assertEquals(1, e.state().turnPlayer());
        assertEquals(6, e.state().player(1).hand().size());    // pioche du tour 2

        ok(e.submit(1, new Action.NormalSummon(firstInHand(e, 1), List.of())));
        ok(e.submit(0, new Action.Pass()));
        ok(e.submit(1, new Action.NextPhase()));               // → Battle Phase
        CardInstance horseman = e.state().player(1).monsters().getFirst();
        CardInstance beaver = e.state().player(0).monsters().getFirst();
        ok(e.submit(1, new Action.DeclareAttack(horseman.uid, beaver.uid)));
        ok(e.submit(0, new Action.Pass()));                    // pas de réponse → Damage Step
        assertEquals(8000 - 100, e.state().player(0).lifePoints());   // 1300 - 1200
        assertEquals(ZoneType.GRAVEYARD, beaver.zone());
    }

    @Test
    void chosenZoneIsHonouredWhenFree() {
        DuelDeck mixed = new DuelDeck(java.util.stream.Stream.concat(
                java.util.Collections.nCopies(20, BEAVER_WARRIOR.id()).stream(),
                java.util.Collections.nCopies(20, TRAP_HOLE.id()).stream()).toList(), List.of());
        DuelEngine e = newEngine(mixed, deckOf(MYSTIC_HORSEMAN, 40));
        int monster = e.state().player(0).hand().stream().filter(c -> c.data.isMonster()).findFirst().orElseThrow().uid;
        ok(e.submit(0, new Action.NormalSummon(monster, List.of(), 3)));
        assertEquals(3, e.state().card(monster).sequence(), "posé dans la case glissée");
        e.state().player(0).hand().stream().filter(c -> c.data.isTrap()).findFirst().ifPresent(trap -> {
            ok(e.submit(1, new Action.Pass()));
            ok(e.submit(0, new Action.SetSpellTrap(trap.uid, 4)));
            assertEquals(4, e.state().card(trap.uid).sequence());
        });
    }

    @Test
    void tributeSummonRequiresTributes() {
        DuelEngine e = newEngine(deckOf(GAIA, 40), deckOf(MYSTIC_HORSEMAN, 40));
        SubmitResult r = e.submit(0, new Action.NormalSummon(firstInHand(e, 0), List.of()));
        assertEquals(DuelEngine.E_TRIBUTES, r.errorKey());
    }

    @Test
    void trapHoleChainsOnSummonAndResolvesLifo() {
        DuelEngine e = newEngine(deckOf(TRAP_HOLE, 40), deckOf(MYSTIC_HORSEMAN, 40));
        int trap = firstInHand(e, 0);
        ok(e.submit(0, new Action.SetSpellTrap(trap)));
        // un Piège ne peut pas être activé le tour où il est posé
        assertTrue(e.activatable(0).isEmpty());
        ok(e.submit(0, new Action.NextPhase()));

        ok(e.submit(1, new Action.NormalSummon(firstInHand(e, 1), List.of())));
        PendingDecision d = e.pendingDecision();
        PendingDecision.RespondWindow w = assertInstanceOf(PendingDecision.RespondWindow.class, d);
        assertEquals(0, w.player());
        assertEquals(1, w.activatable().size(), "Trap Hole doit être proposé (surbrillance)");
        PendingDecision.ActivatableEffect th = w.activatable().getFirst();
        ok(e.submit(0, new Action.Activate(th.uid(), th.effectKey(), th.targetCandidates())));
        assertEquals(1, e.state().chain().size());
        assertEquals(1, e.state().priorityPlayer(), "l'adversaire peut répondre au maillon 1");
        ok(e.submit(1, new Action.Pass()));
        ok(e.submit(0, new Action.Pass()));                    // deux passes consécutives → résolution
        assertTrue(e.state().chain().isEmpty());
        assertTrue(e.state().player(1).monsters().isEmpty(), "monstre détruit par Trap Hole");
        assertEquals(ZoneType.GRAVEYARD, e.state().card(trap).zone(), "Piège Normal → cimetière");
    }

    @Test
    void spellSpeeds() {
        assertFalse(SpellSpeed.ONE.canBeChainedTo(SpellSpeed.ONE));
        assertTrue(SpellSpeed.TWO.canBeChainedTo(SpellSpeed.ONE));
        assertTrue(SpellSpeed.TWO.canBeChainedTo(SpellSpeed.TWO));
        assertFalse(SpellSpeed.TWO.canBeChainedTo(SpellSpeed.THREE));
        assertTrue(SpellSpeed.THREE.canBeChainedTo(SpellSpeed.THREE));
        assertTrue(SpellSpeed.ONE.canBeChainedTo(null));
    }

    @Test
    void burnSpellResolvesAndGoesToGraveyard() {
        DuelEngine e = newEngine(deckOf(HINOTAMA, 40), deckOf(BEAVER_WARRIOR, 40));
        int spell = firstInHand(e, 0);
        ok(e.submit(0, new Action.Activate(spell, "activate", List.of())));
        ok(e.submit(1, new Action.Pass()));
        ok(e.submit(0, new Action.Pass()));
        assertEquals(7500, e.state().player(1).lifePoints());
        assertEquals(ZoneType.GRAVEYARD, e.state().card(spell).zone());
    }

    @Test
    void fieldSpellAuraBoostsMatchingRace() {
        DuelEngine e = newEngine(deckOf(SOGEN, 40), deckOf(BEAVER_WARRIOR, 40));
        ok(e.submit(0, new Action.Activate(firstInHand(e, 0), "activate", List.of())));
        ok(e.submit(1, new Action.Pass()));
        ok(e.submit(0, new Action.Pass()));
        ok(e.submit(0, new Action.NextPhase()));
        ok(e.submit(1, new Action.NormalSummon(firstInHand(e, 1), List.of())));
        CardInstance beaver = e.state().player(1).monsters().getFirst();
        assertEquals(1400, e.effectiveAtk(beaver), "Sogen : +200 aux Bêtes-Guerriers des deux camps");
    }

    @Test
    void spectatorNeverSeesHands() {
        DuelEngine e = newEngine(deckOf(BEAVER_WARRIOR, 40), deckOf(TRAP_HOLE, 40));
        DuelView spectator = e.viewFor(DuelView.SPECTATOR);
        assertTrue(spectator.cards().stream().filter(c -> c.zone() == ZoneType.HAND).allMatch(CardView::hidden));
        DuelView p0 = e.viewFor(0);
        assertTrue(p0.cards().stream().filter(c -> c.zone() == ZoneType.HAND && c.controller() == 0).noneMatch(CardView::hidden));
        assertTrue(p0.cards().stream().filter(c -> c.zone() == ZoneType.HAND && c.controller() == 1).allMatch(CardView::hidden));
    }
}
