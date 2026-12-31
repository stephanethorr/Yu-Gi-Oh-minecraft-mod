package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Dragons of Legend 2, lot C. */
class Drl2CTest {
    private static final String COINORMA = "Prediction Princess Coinorma", PETALELF = "Prediction Princess Petalelf",
            ASTRO = "Prediction Princess Astromorrigan", ARROW = "Prediction Princess Arrowsylph", CRYSTAL = "Prediction Princess Crystaldine",
            TAROT = "Prediction Princess Tarotrei", RITUAL = "Prediction Ritual", CATS = "Black Cat-astrophe",
            TETRA = "Aquaactress Tetra", GUPPY = "Aquaactress Guppy", AROWANA = "Aquaactress Arowana",
            STAGE = "Aquarium Stage", SET = "Aquarium Set", LIGHTING = "Aquarium Lighting", URASHIMA = "Aqua Story - Urashima",
            ELF = "Gemini Elf", BLUE = "Blue-Eyes White Dragon";

    private static RealDuel board() {
        RealDuel d = turn(3);
        emptyHand(d, 0); emptyHand(d, 1);
        return d;
    }

    private static CardInstance facedown(RealDuel d, String name, int p) { return d.monster(name, p, BattlePosition.FACE_DOWN_DEFENSE); }

    private static void flip(RealDuel d, CardInstance c) { d.advanceTo(3, Phase.MAIN1); d.ok(0, new Action.FlipSummon(c.uid)); }

    @Test void coinormaSummonsALevelThreeFlipFaceDownAndOnlyPrincessMonstersMayThenActivate() {
        RealDuel d = board();
        CardInstance coin = facedown(d, COINORMA, 0);
        CardInstance pick = d.deck(PETALELF, 0);
        CardInstance tetra = d.monster(TETRA, 0);
        d.deck(SET, 0);
        d.monster(ELF, 1);
        assertTrue(d.canUse(0, tetra));
        flip(d, coin);
        fire(d, coin);
        pick(d, pick);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pick));
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, pick).position());
        assertFalse(d.canUse(0, tetra), "plus d'effet de monstre ce tour, sauf Prediction Princess");
        d.endTurn(); d.endTurn();
        assertTrue(d.canUse(0, tetra));
    }

    @Test void coinormaIsNotOfferedWithoutAFlipMonsterOfLevelThreeOrHigher() {
        RealDuel d = board();
        CardInstance coin = facedown(d, COINORMA, 0);
        d.hand("Man-Eater Bug", 0);   // Flip de Niveau 2
        flip(d, coin);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, coin));
        assertEquals(0, d.where(0, ZoneType.MONSTER_ZONE, c -> c != coin).size());
    }

    @Test void petalelfTurnsAttackersToDefenseAndTheyStayThere() {
        RealDuel d = board();
        CardInstance p = facedown(d, PETALELF, 0);
        CardInstance a = d.monster(ELF, 1), def = d.monster(BLUE, 1, BattlePosition.FACE_UP_DEFENSE);
        flip(d, p);
        fire(d, p);
        d.settle();
        assertTrue(now(d, a).position().isDefense());
        d.endTurn();
        assertFalse(d.submit(1, new Action.ChangePosition(a.uid)).accepted(), "position verrouillée");
        assertTrue(d.submit(1, new Action.ChangePosition(def.uid)).accepted(), "celui déjà en Défense n'est pas verrouillé");
    }

    @Test void astromorriganDestroysDefenseMonstersAtTheEndPhaseAndDealsFiveHundredEach() {
        RealDuel d = board();
        CardInstance astro = facedown(d, ASTRO, 0);
        CardInstance a = d.monster(ELF, 1, BattlePosition.FACE_UP_DEFENSE), b = facedown(d, BLUE, 1), atk = d.monster(ELF, 1);
        flip(d, astro);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        int before = d.lp(1);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, atk));
        assertEquals(before - 1000, d.lp(1));
    }

    @Test void arrowsylphAndCrystaldineRecoverFromDeckOrGraveyard() {
        for (boolean spell : new boolean[]{true, false}) {
            RealDuel d = board();
            CardInstance s = facedown(d, spell ? ARROW : CRYSTAL, 0);
            CardInstance inGrave = d.grave(spell ? RITUAL : TAROT, 0), inDeck = d.deck(spell ? RITUAL : TAROT, 0);
            flip(d, s);
            fire(d, s);
            pick(d, spell ? inGrave : inDeck);
            d.settle();
            assertEquals(ZoneType.HAND, zone(d, spell ? inGrave : inDeck));
            assertEquals(ZoneType.HAND == zone(d, spell ? inDeck : inGrave), false);
        }
    }

    @Test void ritualSummonsTarotreiAndLaterSearchesAPrincessFromTheGraveyard() {
        RealDuel d = board();
        CardInstance ritual = d.hand(RITUAL, 0), tarot = d.hand(TAROT, 0);
        CardInstance a = d.monster(BLUE, 0), b = d.monster(ELF, 0);
        d.activate(0, ritual, "activate");
        pick(d, tarot);
        ritualWith(d, a, b);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tarot));
        CardInstance r = now(d, ritual);
        assertEquals(ZoneType.GRAVEYARD, r.zone());
        CardInstance wanted = d.deck(COINORMA, 0);
        assertFalse(d.canUse(0, r), "pas le tour où elle est allée au Cimetière");
        d.endTurn(); d.settle(); d.endTurn();
        assertTrue(d.canUse(0, now(d, ritual)));
        d.activate(0, now(d, ritual), "grave_ritual_search");
        pick(d, wanted);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, ritual));
        assertEquals(ZoneType.HAND, zone(d, wanted));
    }

    @Test void tarotreiFlipsUpOrDownOnlyOncePerTurnAndCallsAFlipMonsterAtHerEndPhase() {
        RealDuel d = board();
        CardInstance t = d.monster(TAROT, 0);
        CardInstance hidden = facedown(d, ELF, 1), shown = d.monster(BLUE, 1);
        CardInstance flipper = d.grave("Man-Eater Bug", 0);
        d.activate(0, t, "tarot#down", shown);
        d.passAll();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, shown).position());
        assertTrue(d.offer(0, t, "tarot#up").isEmpty(), "un seul des deux par tour");
        assertTrue(d.offer(0, t, "tarot#down").isEmpty());
        d.ok(0, new Action.NextPhase());
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else d.ok(0, new Action.NextPhase());
        }
        fire(d, t);
        pick(d, flipper);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, flipper));
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, flipper).position());
    }

    @Test void tarotreiCanFlipAFaceDownUpDuringTheOpponentsTurn() {
        RealDuel d = board();
        CardInstance t = d.monster(TAROT, 0);
        CardInstance hidden = facedown(d, ELF, 1);
        d.endTurn();
        d.ok(1, new Action.NextPhase());
        d.windowFor(0);
        d.activate(0, t, "tarot#up", hidden);
        d.passAll();
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, hidden).position());
    }

    @Test void catastropheEndsTheOpponentsBattlePhaseWithTwoFaceDownsAndTurnsTwoMonstersFromTheGraveyard() {
        RealDuel d = board();
        CardInstance one = facedown(d, ELF, 0);
        CardInstance trap = d.setCard(CATS, 0);
        CardInstance foe = d.monster(BLUE, 1);
        d.endTurn();
        d.toBattle(4);
        attack(d, foe, one);
        d.windowFor(0);
        assertTrue(d.offer(0, trap).isEmpty(), "un seul face verso");
        d.settle();
        CardInstance two = facedown(d, ELF, 0), three = facedown(d, ELF, 0);
        d.advanceTo(6, Phase.MAIN1);
        d.toBattle(6);
        attack(d, foe, two);
        d.windowFor(0);
        d.activate(0, trap, "activate");
        d.passAll();
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, two));
        d.advanceTo(7, Phase.MAIN1);
        CardInstance princess = d.monster(COINORMA, 0);
        CardInstance g = now(d, trap);
        d.activate(0, g, "grave_cats", princess, foe);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, trap));
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, princess).position());
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, foe).position());
    }

    @Test void catastropheGraveEffectNeedsAPrincessAmongTheTwoTargets() {
        RealDuel d = board();
        CardInstance g = d.grave(CATS, 0);
        CardInstance a = d.monster(ELF, 0), b = d.monster(BLUE, 1);
        assertTrue(d.offer(0, g, "grave_cats").isEmpty(), "aucune Princesse");
        CardInstance p = d.monster(COINORMA, 0);
        assertFalse(d.submit(0, new Action.Activate(g.uid, "grave_cats", java.util.List.of(a.uid, b.uid))).accepted());
    }

    @Test void tetraSearchesAnAquariumCardOncePerTurn() {
        RealDuel d = board();
        CardInstance t = d.monster(TETRA, 0);
        CardInstance card = d.deck(LIGHTING, 0);
        d.deck(SET, 0);
        d.activate(0, t, "aquarium");
        pick(d, card);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, card));
        assertTrue(d.offer(0, t, "aquarium").isEmpty());
    }

    @Test void guppySummonsFromHandAndArowanaSearches() {
        RealDuel d = board();
        CardInstance g = d.monster(GUPPY, 0);
        CardInstance a = d.hand(AROWANA, 0);
        d.activate(0, g, "guppy");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        CardInstance t = d.deck(TETRA, 0);
        d.activate(0, now(d, a), "actress");
        pick(d, t);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, t));
    }

    @Test void stageShieldsAgainstNonWaterBattleAndOpponentMonsterEffects() {
        RealDuel d = board();
        field(d, STAGE, 0);
        CardInstance t = d.monster(TETRA, 0);
        CardInstance foe = d.monster(ELF, 1);
        d.endTurn();
        d.toBattle(4);
        attack(d, foe, t);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t), "non-EAU : pas détruit");
        assertTrue(d.lp(0) < 8000);
    }

    @Test void stageSentToTheGraveyardRevivesAnAquaAndLocksOtherRaces() {
        RealDuel d = board();
        CardInstance stage = field(d, STAGE, 0);
        CardInstance a = d.grave(AROWANA, 0);
        CardInstance typhoon = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, typhoon, "activate", stage);
        d.passAll();
        fire(d, now(d, stage), a);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        CardInstance elf = d.hand("Vorse Raider", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.grave(ELF, 0);
        assertTrue(d.offer(0, reborn).isEmpty() || d.offer(0, reborn).get().targetCandidates().stream()
                .allMatch(u -> d.e.state().card(u).data.monster().race() == com.ygocraft.engine.card.MonsterRace.AQUA));
    }

    @Test void setBoostsWaterAndActressesAndLightingDoublesDuringDamageCalculationOnly() {
        RealDuel d = board();
        field(d, SET, 0);
        CardInstance t = d.monster(TETRA, 0);
        assertEquals(900, d.atk(t), "300 + 300 EAU + 300 Aquaactress");
        field(d, LIGHTING, 0);
        CardInstance foe = d.monster(ELF, 1);
        CardInstance small = d.monster("Battle Ox", 1);   // 1700 : au-dessus de 900, sous 1800
        d.toBattle(3);
        attack(d, t, small);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, small), "1800 contre 1700");
        assertEquals(900, d.atk(now(d, t)), "doublement fini après le calcul");
    }

    @Test void onlyOneLightingCanBeControlled() {
        RealDuel d = board();
        field(d, LIGHTING, 0);
        CardInstance second = d.hand(LIGHTING, 0);
        assertTrue(d.offer(0, second).isEmpty());
    }

    @Test void urashimaNeedsAnActressInTheGraveyardThenShrinksAndNegates() {
        RealDuel d = board();
        CardInstance trap = d.setCard(URASHIMA, 0);
        CardInstance foe = d.monster(BLUE, 1);
        assertTrue(d.offer(0, trap).isEmpty());
        d.grave(TETRA, 0);
        d.activate(0, trap, "activate", foe);
        d.passAll();
        assertEquals(100, d.atk(now(d, foe)));
        CardInstance mine = d.hand("Raigeki", 0);
        d.activate(0, mine, "activate");
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "mes cartes (contrôleur d'Urashima) l'affectent toujours");
    }

    @Test void urashimaProtectsAgainstTheOpponentUntilTheEndOfTheTurn() {
        RealDuel d = board();
        CardInstance trap = d.setCard(URASHIMA, 0);
        CardInstance mine = d.monster(BLUE, 0);
        d.grave(TETRA, 0);
        d.endTurn();
        CardInstance raigeki = d.hand("Raigeki", 1);
        d.activate(1, raigeki, "activate");
        d.windowFor(0);
        d.activate(0, trap, "activate", mine);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(100, d.atk(now(d, mine)));
        d.endTurn();
        assertEquals(3000, d.atk(now(d, mine)));
    }

    @Test void petalelfLockIsLiftedOnceTheMonsterIsTurnedFaceDown() {
        RealDuel d = board();
        CardInstance p = facedown(d, PETALELF, 0);
        CardInstance t = d.monster(TAROT, 0);
        CardInstance a = d.monster(ELF, 1);
        flip(d, p);
        fire(d, p);
        d.settle();
        d.activate(0, t, "tarot#down", a);
        d.passAll();
        d.endTurn();
        assertTrue(d.submit(1, new Action.FlipSummon(a.uid)).accepted());
    }

    @Test void lightingDoublesAFaceDownDefendingActressAfterItIsFlipped() {
        RealDuel d = board();
        field(d, LIGHTING, 0);
        CardInstance g = facedown(d, GUPPY, 0);      // DEF 600 → 1200
        CardInstance foe = d.monster("Kuriboh", 1), big = d.monster("Mystical Elf", 1);   // 800 ATK
        d.endTurn();
        d.toBattle(4);
        attack(d, big, g);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        assertEquals(8000 - 400, d.lp(1), "800 contre 1200");
    }

    @Test void urashimaShieldIgnoresTheOpponentsFieldAurasButNotMine() {
        RealDuel d = board();
        CardInstance trap = d.setCard(URASHIMA, 0);
        CardInstance mine = d.monster(BLUE, 0);
        d.grave(TETRA, 0);
        d.activate(0, trap, "activate", mine);
        d.passAll();
        field(d, "Mountain", 1);
        assertEquals(100, d.atk(mine), "la Montagne adverse est ignorée");
        field(d, "Mountain", 0);
        assertEquals(300, d.atk(mine), "la mienne s'applique");
    }

    @Test void urashimaCanBeActivatedInTheDamageStepBeforeCalculation() {
        RealDuel d = board();
        CardInstance trap = d.setCard(URASHIMA, 0);
        d.grave(TETRA, 0);
        CardInstance mine = d.monster(ELF, 0), foe = d.monster(BLUE, 1);
        d.endTurn();
        d.toBattle(4);
        attack(d, foe, mine);
        d.windowFor(0);
        d.activate(0, trap, "activate", foe);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine), "l'attaquant tombé à 100 ATK est détruit, pas mon Elfe");
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }
}
