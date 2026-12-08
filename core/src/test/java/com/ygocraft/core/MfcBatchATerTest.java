package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.MfcBatchATest.untilTrigger;
import static org.junit.jupiter.api.Assertions.*;

/**
 * MFC 24f-2-ter — My Body as a Shield et la catégorie « effet qui détruirait un monstre du Terrain »
 * ({@code threatensMonsters}), avec les vraies données ({@link RealDuel}).
 */
class MfcBatchATerTest {

    /** {@code p} reçoit la fenêtre de réponse (les autres fenêtres sont passées). */
    static void windowFor(RealDuel d, int p) {
        for (int i = 0; i < 20; i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) {
                if (w.player() == p) return;
                d.ok(w.player(), new Action.Pass());
            } else fail("pas de fenêtre de réponse : " + d.decision());
        }
        fail("fenêtre jamais donnée au joueur " + p);
    }

    @Test
    void myBodyAsAShieldNegatesAndDestroysDarkHole() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Celtic Guardian", 0);
        CardInstance theirs = d.monster("Gemini Elf", 1);
        CardInstance shield = d.setCard("My Body as a Shield", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        windowFor(d, 1);
        d.activate(1, shield);
        d.settle();
        assertEquals(8000 - 1500, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, hole.zone(), "Dark Hole annulée et détruite");
        assertEquals(ZoneType.MONSTER_ZONE, mine.zone());
        assertEquals(ZoneType.MONSTER_ZONE, theirs.zone());
    }

    @Test
    void myBodyAsAShieldIgnoresEffectsThatOnlyDestroySpellsAndTraps() {
        RealDuel d = new RealDuel();
        d.monster("Gemini Elf", 1);
        CardInstance shield = d.setCard("My Body as a Shield", 1);
        CardInstance hole = d.setCard("Trap Hole", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), hole);
        windowFor(d, 1);
        assertTrue(d.offer(1, shield).isEmpty(), "Mystical Space Typhoon ne détruit pas de monstre");
    }

    /** Raigeki Break (coût : défausser 1 carte) Posé par le joueur 0, activé au tour 3 contre {@code target}. */
    static void raigekiBreak(RealDuel d, CardInstance target) {
        CardInstance fodder = d.hand("Celtic Guardian", 0);
        CardInstance brk = d.setCard("Raigeki Break", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, brk, target);
        MfcBatchATest.pick(d, fodder);
    }

    @Test
    void myBodyAsAShieldIgnoresRaigekiBreakOnASpellOrTrap() {
        RealDuel d = new RealDuel();
        d.monster("Gemini Elf", 1);
        CardInstance shield = d.setCard("My Body as a Shield", 1);
        CardInstance trap = d.setCard("Trap Hole", 1);
        raigekiBreak(d, trap);
        windowFor(d, 1);
        assertTrue(d.offer(1, shield).isEmpty(), "une Magie / un Piège visé : rien à protéger");
    }

    @Test
    void myBodyAsAShieldNegatesRaigekiBreakOnAMonster() {
        RealDuel d = new RealDuel();
        CardInstance foe = d.monster("Gemini Elf", 1);
        CardInstance shield = d.setCard("My Body as a Shield", 1);
        raigekiBreak(d, foe);
        windowFor(d, 1);
        d.activate(1, shield);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, foe.zone(), "Raigeki Break annulée");
        assertEquals(8000 - 1500, d.lp(1));
    }

    @Test
    void myBodyAsAShieldDestroysAMonsterWhoseEffectItNegates() {
        RealDuel d = new RealDuel();
        CardInstance bug = d.monster("Man-Eater Bug", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance foe = d.monster("Gemini Elf", 1);
        CardInstance shield = d.setCard("My Body as a Shield", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(bug.uid));
        untilTrigger(d, bug);
        d.ok(0, new Action.Activate(bug.uid, "flip", List.of(foe.uid)));
        windowFor(d, 1);
        d.activate(1, shield);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, foe.zone(), "effet FLIP annulé");
        assertEquals(ZoneType.GRAVEYARD, bug.zone(), "et Man-Eater Bug détruit");
    }

    @Test
    void myBodyAsAShieldDoesNotAnswerItsOwnControllersCards() {
        RealDuel d = new RealDuel();
        d.monster("Gemini Elf", 1);
        CardInstance shield = d.setCard("My Body as a Shield", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Dark Hole", 0));
        windowFor(d, 1);
        d.ok(1, new Action.Pass());
        windowFor(d, 0);
        assertTrue(d.offer(0, shield).isEmpty(), "seulement contre une activation de l'adversaire");
    }
}
