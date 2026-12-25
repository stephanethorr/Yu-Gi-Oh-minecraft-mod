package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.DrevBTest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Duelist Revolution, lot B : Dragunity, Flamvell, Wild Tornado. */
class DrevB2Test {
    @Test
    void duxGainsPerDragunityAndEquipsFromTheGrave() {
        RealDuel d = main();
        CardInstance dux = d.hand("Dragunity Dux", 0), phalanx = d.grave("Dragunity Phalanx", 0);
        CardInstance tooBig = d.grave("Dragunity Knight - Gae Bulg", 0), beast = d.grave("Dragunity Tribus", 0);
        normal(d, 0, dux);
        d.toTrigger(dux);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(tooBig.uid));
        assertFalse(t.trigger().targetCandidates().contains(beast.uid), "pas un Dragon");
        fire(d, dux, phalanx);
        d.settle();
        assertTrue(isZone(d, phalanx, ZoneType.SPELL_TRAP_ZONE));
        assertEquals(1500 + 400, d.atk(dux), "Dux + Phalanx");
        d.monster("Dragunity Tribus", 1);
        assertEquals(1900, d.atk(dux), "l'adversaire ne compte pas");
    }

    @Test
    void phalanxEquippedSummonsItselfOncePerTurn() {
        RealDuel d = main();
        CardInstance legion = d.hand("Dragunity Legionnaire", 0), phalanx = d.grave("Dragunity Phalanx", 0);
        normal(d, 0, legion);
        fire(d, legion, phalanx);
        d.settle();
        assertTrue(isZone(d, phalanx, ZoneType.SPELL_TRAP_ZONE));
        d.activate(0, phalanx);
        d.settle();
        assertTrue(isZone(d, phalanx, ZoneType.MONSTER_ZONE));
        assertEquals(1200, d.atk(legion));
        assertFalse(d.canUse(0, phalanx), "plus équipée");
    }

    @Test
    void phalanxInGraveOrUnequippedCannot() {
        RealDuel d = main();
        CardInstance inGrave = d.grave("Dragunity Phalanx", 0), onField = d.monster("Dragunity Phalanx", 0);
        assertFalse(d.canUse(0, inGrave));
        assertFalse(d.canUse(0, onField));
    }

    @Test
    void legionnaireSendsAnEquipToDestroyAFaceUpMonster() {
        RealDuel d = main();
        CardInstance legion = d.hand("Dragunity Legionnaire", 0), phalanx = d.grave("Dragunity Phalanx", 0);
        CardInstance foe = d.monster("Dark Magician", 1), down = d.monster("Sangan", 1, DOWN);
        normal(d, 0, legion);
        fire(d, legion, phalanx);
        d.settle();
        var offer = d.offer(0, legion).orElseThrow();
        assertFalse(offer.targetCandidates().contains(down.uid));
        d.activate(0, legion, foe);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, phalanx);
        d.settle();
        assertTrue(isZone(d, phalanx, ZoneType.GRAVEYARD));
        assertTrue(isZone(d, foe, ZoneType.GRAVEYARD));
        assertFalse(d.canUse(0, legion), "plus rien à envoyer");
    }

    @Test
    void tribusSendsALowDragonOnNormalAndSpecial() {
        RealDuel d = main();
        CardInstance tribus = d.hand("Dragunity Tribus", 0), phalanx = onDeck(d, "Dragunity Phalanx", 0);
        CardInstance big = onDeck(d, "Blue-Eyes White Dragon", 0);
        normal(d, 0, tribus);
        fire(d, tribus);
        d.settle();
        assertTrue(isZone(d, phalanx, ZoneType.GRAVEYARD));
        assertTrue(isZone(d, big, ZoneType.DECK));
        CardInstance again = d.grave("Dragunity Tribus", 0), reborn = d.hand("Monster Reborn", 0), spear = onDeck(d, "Dragunity Darkspear", 0);
        d.activate(0, reborn, again);
        d.passAll();
        fire(d, again);
        d.settle();
        assertTrue(isZone(d, spear, ZoneType.GRAVEYARD));
    }

    @Test
    void darkspearTributesADragonToReviveABeast() {
        RealDuel d = main();
        CardInstance spear = d.monster("Dragunity Darkspear", 0), legion = d.grave("Dragunity Legionnaire", 0);
        CardInstance mage = d.grave("Dark Magician", 0), theirs = d.grave("Dragunity Dux", 1);
        var offer = d.offer(0, spear).orElseThrow();
        assertEquals(List.of(legion.uid), offer.targetCandidates());
        assertNotNull(mage);
        assertNotNull(theirs);
        d.activate(0, spear, legion);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, spear);
        d.settle();
        assertTrue(isZone(d, spear, ZoneType.GRAVEYARD), "elle peut se Sacrifier elle-même");
        assertTrue(isZone(d, legion, ZoneType.MONSTER_ZONE));
    }

    @Test
    void gaeBulgBanishesABeastToGainItsAtkUntilTheEndPhase() {
        RealDuel d = main();
        CardInstance tuner = d.monster("Dragunity Darkspear", 0), beast = d.monster("Dragunity Legionnaire", 0);
        CardInstance knight = extra(d, "Dragunity Knight - Gae Bulg", 0), food = d.grave("Dragunity Dux", 0);
        synchro(d, knight, tuner, beast);
        d.settle();
        CardInstance foe = d.monster("Dark Magician", 1);
        attack(d, knight, foe);
        fire(d, knight);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, food);
        d.settle();
        assertTrue(isZone(d, food, ZoneType.BANISHED));
        assertEquals(2000 + 1500, d.atk(knight));
        assertTrue(isZone(d, foe, ZoneType.GRAVEYARD));
        d.endTurn();
        assertEquals(2000, d.atk(knight));
    }

    @Test
    void gaeBulgWithoutABeastDoesNotTriggerAndNeedsDragonAndBeast() {
        RealDuel d = main();
        CardInstance knight = extra(d, "Dragunity Knight - Gae Bulg", 0);
        CardInstance mage = d.monster("Frequency Magician", 0), beaver = d.monster("Beaver Warrior", 0), extraMon = d.monster("Sangan", 0);
        assertTrue(synchroRefused(d, knight, mage, beaver), "ni Dragon ni Bête Ailée");
        CardInstance spear = d.monster("Dragunity Darkspear", 0);
        assertTrue(synchroRefused(d, knight, spear, extraMon), "Sangan n'est pas une Bête Ailée");
        CardInstance placed = d.monster("Dragunity Knight - Gae Bulg", 0), foe = d.monster("Beaver Warrior", 1);
        attack(d, placed, foe);
        d.settle();
        assertEquals(2000, d.atk(placed));
    }

    // ------------------------------------------------------------------ Flamvell

    @Test
    void grunikaBurnsLevelTimes200() {
        RealDuel d = main();
        CardInstance grunika = d.monster("Flamvell Grunika", 0), foe = d.monster("Sangan", 1);
        attack(d, grunika, foe);
        d.settle();
        assertEquals((1700 - 1000) + 3 * 200, damage(d, 1));
    }

    @Test
    void grunikaLosingTheBattleDoesNothing() {
        RealDuel d = main();
        CardInstance grunika = d.monster("Flamvell Grunika", 0), foe = d.monster("Dark Magician", 1);
        attack(d, grunika, foe);
        d.settle();
        assertEquals(0, damage(d, 1));
    }

    @Test
    void babyFromHandGives400AtkToAFireMonster() {
        RealDuel d = main();
        CardInstance baby = d.hand("Flamvell Baby", 0), dog = d.monster("Flamvell Firedog", 0), beaver = d.monster("Beaver Warrior", 0);
        CardInstance theirs = d.monster("Flamvell Firedog", 1);
        var offer = d.offer(0, baby).orElseThrow();
        assertEquals(List.of(dog.uid), offer.targetCandidates());
        d.activate(0, baby, dog);
        d.settle();
        assertTrue(isZone(d, baby, ZoneType.GRAVEYARD));
        assertEquals(2300, d.atk(dog));
        assertNotNull(beaver);
        assertNotNull(theirs);
        d.endTurn();
        assertEquals(2300, d.atk(dog), "sans durée");
    }

    @Test
    void babyWithoutFireMonsterCannotActivate() {
        RealDuel d = main();
        CardInstance baby = d.hand("Flamvell Baby", 0);
        d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, baby));
    }

    // ------------------------------------------------------------------ Wild Tornado

    @Test
    void tornadoDestroysAFaceUpCardThenItsControllerSets() {
        RealDuel d = main();
        CardInstance tornado = d.setCard("Wild Tornado", 0), target = d.setCard("Jar of Greed", 1), down = d.setCard("Trap Hole", 1);
        target.setFaceUp(true);
        CardInstance replacement = d.hand("Solemn Judgment", 1), monster = d.hand("Sangan", 1);
        var offer = d.offer(0, tornado).orElseThrow();
        assertFalse(offer.targetCandidates().contains(down.uid));
        d.activate(0, tornado, target);
        d.passAll();
        var s = (PendingDecision.SelectCards) d.decision();
        assertEquals(1, s.player(), "c'est le contrôleur de la carte détruite qui Pose");
        assertFalse(s.candidates().contains(monster.uid));
        d.ok(1, new Action.Select(List.of(replacement.uid)));
        d.settle();
        assertTrue(isZone(d, target, ZoneType.GRAVEYARD));
        assertTrue(isZone(d, replacement, ZoneType.SPELL_TRAP_ZONE));
        assertFalse(now(d, replacement).isFaceUp());
        assertTrue(isZone(d, tornado, ZoneType.GRAVEYARD), "activée : pas de second effet");
    }

    @Test
    void tornadoSettingIsOptional() {
        RealDuel d = main();
        CardInstance tornado = d.setCard("Wild Tornado", 0), target = d.setCard("Jar of Greed", 1);
        target.setFaceUp(true);
        CardInstance replacement = d.hand("Solemn Judgment", 1);
        d.activate(0, tornado, target);
        d.passAll();
        d.ok(1, new Action.Select(List.of()));
        d.settle();
        assertTrue(isZone(d, replacement, ZoneType.HAND));
    }

    @Test
    void setTornadoDestroyedDestroysAFaceUpCard() {
        RealDuel d = main();
        CardInstance tornado = d.setCard("Wild Tornado", 0), foe = d.monster("Dark Magician", 1), duster = d.hand("Harpie's Feather Duster", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, duster);
        d.passAll();
        fire(d, tornado, foe);
        d.settle();
        assertTrue(isZone(d, tornado, ZoneType.GRAVEYARD));
        assertTrue(isZone(d, foe, ZoneType.GRAVEYARD));
    }

    @Test
    void tornadoSentFromTheHandDoesNothing() {
        RealDuel d = main();
        CardInstance tornado = d.hand("Wild Tornado", 0), foe = d.monster("Dark Magician", 1);
        d.e.state().moveCard(tornado, ZoneType.GRAVEYARD, 0, -1);
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(isZone(d, foe, ZoneType.MONSTER_ZONE));
    }
}
