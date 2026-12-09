package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.MfcBatchATest.pick;
import static com.ygocraft.core.MfcUnionTest.equip;
import static com.ygocraft.core.PgdBatchBTest.until;
import static com.ygocraft.core.PgdBatchCTest.attack;
import static org.junit.jupiter.api.Assertions.*;

/**
 * MFC, cartes autour des Unions (24f-4-bis) : Union Rider, Frontline Base, Formation Union, Combination Attack, avec les
 * vraies données ({@link RealDuel}).
 */
class MfcUnionBisTest {

    // ================================================================== Union Rider

    @Test
    void unionRiderTakesAFaceUpOpponentUnionWithoutItsUnionEffects() {
        RealDuel d = new RealDuel();
        CardInstance rider = d.monster("Union Rider", 0);
        CardInstance y = d.monster("Y-Dragon Head", 1);
        CardInstance hidden = d.monster("Z-Metal Tank", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.monster("X-Head Cannon", 1);
        d.advanceTo(1, Phase.MAIN1);
        ActivatableEffect a = d.offer(0, rider, "rider").orElseThrow();
        assertEquals(List.of(y.uid), a.targetCandidates(), "seulement une Union face recto adverse (pas X-Head Cannon, pas face verso)");
        assertFalse(a.targetCandidates().contains(hidden.uid));
        d.activate(0, rider, "rider", y);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, y.zone());
        assertEquals(0, y.controller(), "contrôle pris");
        assertEquals(rider.uid, y.equippedToUid());
        assertEquals(1000, d.e.effectiveAtk(rider), "pas équipée « par son effet » : pas de bonus");
        assertTrue(d.offer(0, y, "union_unequip").isEmpty(), "ne redevient pas un monstre par son propre effet");

        d.monster("Burning Beast", 1);
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(d.offer(0, rider, "rider").isEmpty(), "« up to 1 » : déjà une Union équipée");
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, y.zone(), "Union Rider parti : l'Union va au Cimetière");
        assertEquals(1, y.owner);
        assertTrue(d.e.state().player(1).graveyard().contains(y), "Cimetière de son propriétaire");
    }

    @Test
    void unionRiderCannotTakeControlUnderRemoveBrainwashing() {
        RealDuel d = new RealDuel();
        CardInstance rider = d.monster("Union Rider", 0);
        d.monster("Y-Dragon Head", 1);
        CardInstance rb = d.setCard("Remove Brainwashing", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.offer(0, rider, "rider").isPresent());
        d.activate(0, rb);
        d.settle();
        assertTrue(d.offer(0, rider, "rider").isEmpty(), "le contrôle ne peut pas changer");
    }

    // ================================================================== Frontline Base

    @Test
    void frontlineBaseSummonsALevel4OrLowerUnionFromTheHandOncePerTurn() {
        RealDuel d = new RealDuel();
        CardInstance base = d.setCard("Frontline Base", 0);
        CardInstance kiryu = d.hand("Kiryu", 0);                     // Niveau 5
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, base);
        d.settle();
        assertTrue(base.isFaceUp());
        assertTrue(d.offer(0, base, "frontline").isEmpty(), "Kiryu est Niveau 5 : rien à Invoquer");
        CardInstance y = d.hand("Y-Dragon Head", 0);
        CardInstance z = d.hand("Z-Metal Tank", 0);
        d.activate(0, base, "frontline");
        PendingDecision.SelectCards q = until(d, "ygocraft.select.special_summon");
        assertFalse(q.candidates().contains(kiryu.uid));
        pick(d, y);
        PendingDecision.SelectCards pos = until(d, "ygocraft.select.position");
        d.ok(pos.player(), new Action.Select(List.of(1)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, y.zone());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, y.position(), "face recto, position au choix");
        assertTrue(d.events(DuelEvent.Summoned.class).stream().anyMatch(s -> s.uid() == y.uid && s.type().isSpecial()));
        assertTrue(d.offer(0, base, "frontline").isEmpty(), "une fois par tour");
        assertEquals(ZoneType.HAND, z.zone());
    }

    // ================================================================== Formation Union

    @Test
    void formationUnionEquipsAUnionToAnAppropriateMonsterWithoutUsingItsOwnEffect() {
        RealDuel d = new RealDuel();
        CardInstance x = d.monster("X-Head Cannon", 0);
        CardInstance y = d.monster("Y-Dragon Head", 0);
        CardInstance other = d.monster("Celtic Guardian", 0);
        CardInstance fu = d.setCard("Formation Union", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.offer(0, fu, "formation_unequip").isEmpty(), "aucune Union équipée");
        ActivatableEffect a = d.offer(0, fu, "formation_equip").orElseThrow();
        assertTrue(a.targetCandidates().containsAll(List.of(x.uid, y.uid)));
        assertFalse(a.targetCandidates().contains(other.uid), "Celtic Guardian n'est pas un monstre approprié");
        d.activate(0, fu, "formation_equip", y, x);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, y.zone());
        assertEquals(x.uid, y.equippedToUid());
        assertEquals(1800 + 400, d.e.effectiveAtk(x), "équipée comme par son effet : bonus");
    }

    @Test
    void formationUnionEquipOrderDoesNotMatterAndTheUnionKeepsItsOwnOncePerTurn() {
        RealDuel d = new RealDuel();
        CardInstance x = d.monster("X-Head Cannon", 0);
        CardInstance y = d.monster("Y-Dragon Head", 0);
        CardInstance fu = d.setCard("Formation Union", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, fu, "formation_equip", x, y);       // l'ordre des cibles n'a pas d'importance
        d.settle();
        assertEquals(x.uid, y.equippedToUid());
        d.activate(0, y, "union_unequip");                // son « once per turn » n'a pas été utilisé
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, y.zone());
    }

    @Test
    void formationUnionSendsTheUnionToTheGraveyardWhenTheMonsterIsGoneOrFaceDown() {
        RealDuel d = new RealDuel();
        CardInstance x = d.monster("X-Head Cannon", 0);
        CardInstance y = d.monster("Y-Dragon Head", 0);
        CardInstance fu = d.setCard("Formation Union", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, fu, "formation_equip", x, y);
        d.e.state().moveCard(x, ZoneType.HAND, 0, -1);           // le monstre quitte le Terrain avant la résolution
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, y.zone(), "monstre parti : l'Union va au Cimetière (EDOPro)");

        CardInstance x2 = d.monster("X-Head Cannon", 0);
        CardInstance y2 = d.monster("Y-Dragon Head", 0);
        CardInstance fu2 = d.setCard("Formation Union", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, fu2, "formation_equip", y2, x2);
        x2.setPosition(BattlePosition.FACE_DOWN_DEFENSE);         // retourné face verso avant la résolution
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, y2.zone(), "monstre face verso : l'Union va au Cimetière");
        assertEquals(ZoneType.MONSTER_ZONE, x2.zone());
    }

    @Test
    void formationUnionAsksWhichBeastToEquipWhenBothWork() {
        RealDuel d = new RealDuel();
        CardInstance burning = d.monster("Burning Beast", 0);
        CardInstance freezing = d.monster("Freezing Beast", 0);
        CardInstance fu = d.setCard("Formation Union", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, fu, "formation_equip", burning, freezing);
        until(d, "ygocraft.select.union_to_equip");
        pick(d, freezing);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, freezing.zone());
        assertEquals(burning.uid, freezing.equippedToUid());
        assertEquals(ZoneType.MONSTER_ZONE, burning.zone());
    }

    @Test
    void formationUnionUnequipsAUnionInAttackPosition() {
        RealDuel d = new RealDuel();
        CardInstance x = d.monster("X-Head Cannon", 0);
        CardInstance y = d.monster("Y-Dragon Head", 0);
        CardInstance fu = d.setCard("Formation Union", 0);
        d.advanceTo(1, Phase.MAIN1);
        equip(d, 0, y, x);
        assertTrue(d.offer(0, fu, "formation_equip").isEmpty(), "plus d'Union à équiper");
        d.activate(0, fu, "formation_unequip", y);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, y.zone());
        assertEquals(BattlePosition.FACE_UP_ATTACK, y.position());
        assertNull(y.equippedToUid());
        assertEquals(1800, d.e.effectiveAtk(x));
    }

    // ================================================================== Combination Attack

    @Test
    void combinationAttackFreesTheUnionAndLetsTheMonsterAttackAgain() {
        RealDuel d = new RealDuel();
        CardInstance x = d.monster("X-Head Cannon", 0);
        CardInstance y = d.monster("Y-Dragon Head", 0);
        d.advanceTo(3, Phase.MAIN1);
        equip(d, 0, y, x);
        CardInstance combo = d.hand("Combination Attack", 0);
        assertFalse(d.canUse(0, combo), "seulement pendant une Battle Phase");
        d.toBattle(3);
        assertFalse(d.canUse(0, combo), "X-Head Cannon n'a pas encore attaqué");
        attack(d, 0, x, null);
        assertEquals(8000 - 2200, d.lp(1));
        d.activate(0, combo, x);
        PendingDecision.SelectCards pos = until(d, "ygocraft.select.position");
        d.ok(pos.player(), new Action.Select(List.of(1)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, y.zone());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, y.position(), "Attaque ou Défense au choix");
        assertTrue(d.events(DuelEvent.Summoned.class).stream().anyMatch(s -> s.uid() == y.uid && s.type().isSpecial()));
        assertEquals(1800, d.e.effectiveAtk(x), "bonus perdu");
        attack(d, 0, x, null);
        assertEquals(8000 - 2200 - 1800, d.lp(1), "X-Head Cannon attaque encore");
        assertFalse(d.submit(0, new Action.DeclareAttack(x.uid, Action.DeclareAttack.DIRECT)).accepted(), "une seule attaque en plus");
    }

    @Test
    void combinationAttackNeedsAUnionEquippedByItsEffect() {
        RealDuel d = new RealDuel();
        CardInstance rider = d.monster("Union Rider", 0);
        d.monster("Y-Dragon Head", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, rider, "rider", d.e.state().player(1).monsters().getFirst());
        d.settle();
        CardInstance combo = d.hand("Combination Attack", 0);
        d.toBattle(3);
        attack(d, 0, rider, null);
        assertFalse(d.canUse(0, combo), "l'Union de Union Rider n'est pas équipée « par son effet »");
    }
}
