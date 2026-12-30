package com.ygocraft.core;

import com.ygocraft.core.tutorial.Tutorial;
import com.ygocraft.core.tutorial.Tutorial.Lesson;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Chaque leçon jouée jusqu'au bout : un élève suit les consignes, l'adversaire scripté répond, l'élève gagne. */
class TutorialTest {
    private DuelEngine e;
    private Lesson lesson;
    private int step;

    private void start(Lesson l) {
        lesson = l;
        step = 0;
        e = l.engine(RealDuel.catalog(), RealDuel.scripts(), 1);
        e.start(l.playerDeck(), l.opponentDeck(), 0);
    }

    private CardInstance mine(String name) {
        return e.state().allCards().stream().filter(c -> c.owner == 0 && c.data.name().equals(name)).findFirst().orElseThrow();
    }

    private void play(Action a) {
        var r = e.submit(0, a);
        assertTrue(r.accepted(), () -> a + " refusée : " + r.errorKey());
        opponent();
    }

    /** L'adversaire joue jusqu'à ce que l'élève ait quelque chose à faire. */
    private void opponent() {
        for (int i = 0; i < 50 && e.pendingDecision().player() == 1; i++) {
            Action a = Tutorial.opponent(lesson, e, 1);
            var r = e.submit(1, a);
            assertTrue(r.accepted(), () -> a + " refusée à l'adversaire : " + r.errorKey());
            step = lesson.step(e.viewFor(0), step);
        }
        step = lesson.step(e.viewFor(0), step);
    }

    private void activate(String name, List<Integer> targets) {
        CardInstance c = mine(name);
        List<ActivatableEffect> offered = e.activatable(0);
        ActivatableEffect a = offered.stream().filter(x -> x.uid() == c.uid).findFirst()
                .orElseThrow(() -> new AssertionError(name + " n'est pas proposée à l'activation"));
        play(new Action.Activate(c.uid, a.effectKey(), targets));
        while (e.pendingDecision() instanceof PendingDecision.RespondWindow w && w.player() == 0) play(new Action.Pass());
    }

    /** Termine le tour et revient au début du suivant (l'adversaire a joué). */
    private void endTurn() {
        int turn = e.state().turnNumber();
        for (int i = 0; i < 30 && (e.state().turnNumber() < turn + 2 || !(e.pendingDecision() instanceof PendingDecision.OpenGameState)); i++)
            play(e.pendingDecision() instanceof PendingDecision.OpenGameState ? new Action.NextPhase() : new Action.Pass());
    }

    private void attack(String name, int target) {
        while (e.state().phase() != Phase.BATTLE) play(new Action.NextPhase());
        play(new Action.DeclareAttack(mine(name).uid, target));
        while (!e.state().isOver() && e.pendingDecision() instanceof PendingDecision.RespondWindow) play(new Action.Pass());
    }

    private int theirMonster() {
        return e.state().allCards().stream().filter(c -> c.owner == 1 && c.zone() == ZoneType.MONSTER_ZONE)
                .findFirst().map(c -> c.uid).orElse(Action.DeclareAttack.DIRECT);
    }

    private void finished() {
        assertEquals(0, e.state().winner());
        assertEquals(lesson.steps().size(), step);
    }

    @Test
    void recompenseUneSeuleFoisParLecon() {
        var p = new com.ygocraft.core.profile.PlayerProfile(java.util.UUID.randomUUID());
        long max = 1_000_000;
        assertEquals(Tutorial.REWARD, Tutorial.reward(p, Lesson.SUMMON, max));
        assertEquals(0, Tutorial.reward(p, Lesson.SUMMON, max));
        assertEquals(Tutorial.REWARD, Tutorial.reward(p, Lesson.CHAIN, max));
        assertEquals(2 * Tutorial.REWARD, p.wallet());
        assertEquals(Lesson.SPELLS, Tutorial.next(p));                            // le bouton propose la suivante
        Tutorial.reward(p, Lesson.SPELLS, max);
        assertEquals(Lesson.PENDULUM, Tutorial.next(p));
        Tutorial.reward(p, Lesson.PENDULUM, max);
        assertNull(Tutorial.next(p));                                             // tout réussi : le bouton disparaît
    }

    @Test
    void pendules() {
        start(Lesson.PENDULUM);
        play(new Action.ActivatePendulumScale(mine("Stargazer Magician").uid, com.ygocraft.engine.state.PlayerState.PENDULUM_LEFT));
        while (!e.state().chain().isEmpty()) play(new Action.Pass());
        play(new Action.ActivatePendulumScale(mine("Timegazer Magician").uid, com.ygocraft.engine.state.PlayerState.PENDULUM_RIGHT));
        while (!e.state().chain().isEmpty()) play(new Action.Pass());
        assertEquals(2, step);
        play(new Action.PendulumSummon(List.of(mine("Celtic Guardian").uid, mine("Summoned Skull").uid)));
        play(new Action.Select(List.of()));                                       // aucun en Défense
        assertEquals(3, step);
        endTurn();
        attack("Summoned Skull", Action.DeclareAttack.DIRECT);
        finished();
    }

    @Test
    void invoquer() {
        start(Lesson.SUMMON);
        play(new Action.NormalSummon(mine("Celtic Guardian").uid, List.of()));
        assertEquals(1, step);
        endTurn();
        assertEquals(2, step);
        play(new Action.NormalSummon(mine("Summoned Skull").uid, List.of(mine("Celtic Guardian").uid)));
        assertEquals(3, step);
        attack("Summoned Skull", theirMonster());
        finished();
    }

    @Test
    void magiesEtPieges() {
        start(Lesson.SPELLS);
        activate("Pot of Greed", List.of());
        assertEquals(1, step);
        play(new Action.NormalSummon(mine("Celtic Guardian").uid, List.of()));
        activate("Legendary Sword", List.of(mine("Celtic Guardian").uid));
        assertEquals(3, step);
        play(new Action.SetSpellTrap(mine("Trap Hole").uid));
        assertEquals(4, step);
        for (int i = 0; i < 30 && e.state().card(mine("Trap Hole").uid).zone() != ZoneType.GRAVEYARD; i++) {
            if (e.pendingDecision() instanceof PendingDecision.OpenGameState) play(new Action.NextPhase());
            else if (e.activatable(0).stream().anyMatch(a -> a.uid() == mine("Trap Hole").uid)) activate("Trap Hole", targetsOfTrapHole());
            else play(new Action.Pass());
        }
        assertEquals(5, step);
        endOfOpponentTurn();
        attack("Celtic Guardian", Action.DeclareAttack.DIRECT);
        finished();
    }

    private List<Integer> targetsOfTrapHole() {
        ActivatableEffect a = e.activatable(0).stream().filter(x -> x.uid() == mine("Trap Hole").uid).findFirst().orElseThrow();
        return a.targetCandidates().subList(0, a.minTargets());
    }

    private void endOfOpponentTurn() {
        for (int i = 0; i < 20 && e.state().turnPlayer() == 1; i++) play(new Action.Pass());
    }

    @Test
    void chaine() {
        start(Lesson.CHAIN);
        play(new Action.SetSpellTrap(mine("Waboku").uid));
        play(new Action.NormalSummon(mine("Celtic Guardian").uid, List.of()));
        assertEquals(2, step);
        boolean chained = false;
        for (int i = 0; i < 30 && !(e.state().turnNumber() >= 3 && e.pendingDecision() instanceof PendingDecision.OpenGameState); i++) {
            if (e.pendingDecision() instanceof PendingDecision.OpenGameState) play(new Action.NextPhase());
            else if (!chained && e.state().turnPlayer() == 1 && !e.state().chain().isEmpty()) {
                chained = true;
                activate("Waboku", List.of());
            } else play(new Action.Pass());
        }
        assertTrue(chained, "Typhon d'Espace Mystique n'a pas été activé");
        assertEquals(3, step);
        assertEquals(ZoneType.MONSTER_ZONE, mine("Celtic Guardian").zone());        // Waboku a protégé le monstre
        play(new Action.NormalSummon(mine("Summoned Skull").uid, List.of(mine("Celtic Guardian").uid)));
        attack("Summoned Skull", theirMonster());
        finished();
    }
}
