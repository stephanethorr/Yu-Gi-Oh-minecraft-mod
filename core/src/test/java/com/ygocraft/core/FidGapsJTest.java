package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import java.util.List;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.SoiBatchATest.attack;
import static com.ygocraft.core.SoiBatchATest.zone;
import static com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK;
import static com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE;
import static org.junit.jupiter.api.Assertions.*;

/** Écarts de fidélité, lot J : monstres insensibles aux Magies, SOI et Dark Sage (référence EDOPro). */
class FidGapsJTest {

    private static CardInstance faceUp(RealDuel d, String name, int p) {
        CardInstance c = d.setCard(name, p);
        c.setFaceUp(true);
        return c;
    }

    private static boolean canAttackDirectly(RealDuel d, int p, CardInstance c) {
        return d.submit(p, new Action.DeclareAttack(c.uid, Action.DeclareAttack.DIRECT)).accepted();
    }

    // ================================================================== insensibles aux Magies

    /** Messenger of Peace (1500 ATK ou plus) contre {@code name}, contrôlé par le joueur 0. */
    private static boolean attacksThroughMessenger(String name, String field) {
        RealDuel d = new RealDuel();
        CardInstance m = d.monster(name, 0);
        CardInstance rule = field == null ? null : faceUp(d, field, 1);
        if (rule != null && field.equals("Umi")) d.e.state().moveCard(rule, ZoneType.FIELD_ZONE, 1, 0);
        d.toBattle(3);
        faceUp(d, "Messenger of Peace", 1);
        return canAttackDirectly(d, 0, m);
    }

    @Test
    void horusIgnoresMessengerOfPeace() {
        assertTrue(attacksThroughMessenger("Horus the Black Flame Dragon LV6", null));
        assertFalse(attacksThroughMessenger("Summoned Skull", null), "les autres monstres restent bloqués");
    }

    @Test
    void theLegendaryFishermanIgnoresMessengerOfPeaceOnlyWithUmi() {
        assertTrue(attacksThroughMessenger("The Legendary Fisherman", "Umi"));
        assertFalse(attacksThroughMessenger("The Legendary Fisherman", null));
    }

    @Test
    void deepseaWarriorIgnoresMessengerOfPeaceOnlyWithUmi() {
        assertTrue(attacksThroughMessenger("Deepsea Warrior", "Umi"));
        assertFalse(attacksThroughMessenger("Deepsea Warrior", null));
    }

    @Test
    void nonSpellcastingAreaFreesNormalMonsters() {
        assertTrue(attacksThroughMessenger("Summoned Skull", "Non-Spellcasting Area"));
        assertFalse(attacksThroughMessenger("Jinzo", "Non-Spellcasting Area"), "monstre à Effet");
    }

    @Test
    void polePositionFreesTheStrongestMonster() {
        assertTrue(attacksThroughMessenger("Summoned Skull", "Pole Position"));
    }

    @Test
    void swordsOfRevealingLightDoNotStopHorus() {
        RealDuel d = new RealDuel();
        CardInstance horus = d.monster("Horus the Black Flame Dragon LV6", 1), skull = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Swords of Revealing Light", 0));
        d.settle();
        d.toBattle(2);
        assertFalse(canAttackDirectly(d, 1, skull));
        assertTrue(canAttackDirectly(d, 1, horus));
    }

    @Test
    void levelLimitAreaBDoesNotTurnHorus() {
        RealDuel d = new RealDuel();
        CardInstance horus = d.monster("Horus the Black Flame Dragon LV6", 0), skull = d.monster("Summoned Skull", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Level Limit - Area B", 0));
        d.settle();
        assertEquals(FACE_UP_ATTACK, d.e.state().card(horus.uid).position());
        assertEquals(FACE_UP_DEFENSE, d.e.state().card(skull.uid).position());
    }

    @Test
    void trapsStillStopAMonsterUnaffectedBySpells() {
        RealDuel d = new RealDuel();
        CardInstance horus = d.monster("Horus the Black Flame Dragon LV6", 0);
        d.toBattle(3);
        faceUp(d, "Gravity Bind", 1);
        assertFalse(canAttackDirectly(d, 0, horus));
    }

    // ================================================================== SOI

    @Test
    void cyberBarrierDragonStillLeavesAWindowAfterTheDeclaration() {
        RealDuel d = new RealDuel();
        d.monster("Cyber Barrier Dragon", 0);
        CardInstance force = d.setCard("Mirror Force", 0), a = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(a.uid, d.onField(0, "Cyber Barrier Dragon").uid));
        d.activate(0, force);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(8000, d.lp(1), "attaque annulée");
        assertEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void superJuniorBattleIsCalculatedAtOnce() {
        RealDuel d = new RealDuel();
        CardInstance junior = d.setCard("Super Junior Confrontation", 0), wall = d.monster("Ancient Gear Beast", 0, FACE_UP_DEFENSE);
        CardInstance strong = d.monster("Summoned Skull", 1);
        d.monster("Beaver Warrior", 1);
        CardInstance rush = d.setCard("Rush Recklessly", 1);
        d.toBattle(2);
        attack(d, 1, strong, wall);
        d.ok(1, new Action.Pass());                                               // le joueur du tour a la priorité
        d.activate(0, junior);
        while (d.decision() instanceof PendingDecision.RespondWindow w && d.lp(1) == 8000) {
            assertFalse(d.e.state().chain().isEmpty() && d.canUse(1, rush), "aucune réponse pendant ce combat");
            d.ok(w.player(), new Action.Pass());
        }
        d.settle();
        assertEquals(8000 - 800, d.lp(1), "1200 contre 2000 de DEF");
        assertEquals(Phase.MAIN2, d.e.state().phase());
    }

    @Test
    void ddGuideTargetsWhenItsEffectIsActivated() {
        RealDuel d = new RealDuel();
        CardInstance guide = d.monster("D.D. Guide", 0), kept = d.grave("Jinzo", 0), lost = d.grave("Summoned Skull", 0), foes = d.grave("Jinzo", 1);
        d.toTrigger(guide);
        PendingDecision.PlaceTrigger t = assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision());
        assertEquals(1, t.player(), "l'adversaire du contrôleur choisit");
        assertEquals(guide.uid, t.trigger().uid());
        assertTrue(t.trigger().targetCandidates().containsAll(List.of(kept.uid, lost.uid)));
        assertFalse(t.trigger().targetCandidates().contains(foes.uid));
        d.ok(1, new Action.Activate(guide.uid, "dd", List.of(lost.uid)));
        assertEquals(List.of(lost.uid), d.e.state().chain().links().getFirst().targetUids(), "ciblée avant la résolution");
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, lost));
        assertEquals(ZoneType.GRAVEYARD, zone(d, kept));
    }

    // ================================================================== Dark Sage

    /** Time Wizard activé et pièce annoncée ; vrai si l'annonce est juste. */
    private static boolean wizard(RealDuel d, CardInstance wizard, CardInstance foe) {
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, wizard);
        d.passAll();
        PendingDecision.SelectCards call = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        d.ok(0, new Action.Select(List.of(call.candidates().getFirst())));
        return zone(d, foe) == ZoneType.GRAVEYARD;
    }

    @Test
    void darkSageComesRightAfterTimeWizardOrNever() {
        int right = 0, wrong = 0;
        for (long seed = 1; seed <= 40 && (right < 2 || wrong < 1); seed++) {
            RealDuel d = new RealDuel(seed);
            CardInstance w = d.monster("Time Wizard", 0), magician = d.monster("Dark Magician", 0), foe = d.monster("Beaver Warrior", 1);
            CardInstance sage = d.deck("Dark Sage", 0), pot = d.deck("Pot of Greed", 0);
            if (!wizard(d, w, foe)) {
                wrong++;
                PgdBatchDTest.neverOffered(d, w, "sage");
                continue;
            }
            if (right++ == 0) {
                PgdBatchDTest.fire(d, w, "sage");
                d.settle();
                assertNotNull(d.onField(0, "Dark Sage"));
                assertEquals(ZoneType.GRAVEYARD, zone(d, magician));
                assertTrue(d.e.state().player(0).hand().stream().anyMatch(c -> c.data.name().equals("Pot of Greed")));
            } else {
                d.settle();                                                   // refusé : l'occasion est passée
                assertFalse(d.offer(0, w, "sage").isPresent());
                assertNull(d.onField(0, "Dark Sage"));
            }
        }
        assertTrue(right >= 2 && wrong >= 1);
    }
}
