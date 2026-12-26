package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.AbyrATest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** LTGY lot C (+ Bite Bug) : un comportement par carte, plus les cas limites. */
class LtgyCTest {
    static final String WOLF = "Brotherhood of the Fire Fist - Wolf", LEOPARD = "Brotherhood of the Fire Fist - Leopard",
            RHINO = "Brotherhood of the Fire Fist - Rhino", BUFFALO = "Brotherhood of the Fire Fist - Buffalo",
            CARDINAL = "Brotherhood of the Fire Fist - Cardinal", BEAR = "Brotherhood of the Fire Fist - Bear",
            SNAKE = "Brotherhood of the Fire Fist - Snake", TENKI = "Fire Formation - Tenki", TENSU = "Fire Formation - Tensu",
            TENSEN = "Fire Formation - Tensen", KAIYO = "Fire Formation - Kaiyo", GYOKKOU = "Fire Formation - Gyokkou";

    static long onBack(RealDuel d, int p, String name) {
        return d.e.state().player(p).spellTraps().stream().filter(c -> c.data.name().equals(name)).count();
    }

    @Test
    void wolfFlipSummonedSetsTheTrapThenOptionallyTheSpell() {
        RealDuel d = main();
        CardInstance wolf = d.monster(WOLF, 0, DOWN), trap = d.deck(TENSEN, 0), spell = d.deck(TENKI, 0);
        d.ok(0, new Action.FlipSummon(wolf.uid));
        fire(d, wolf);
        finish(d, trap, spell);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap));
        assertFalse(now(d, trap).isFaceUp(), "Posée face verso : invisible à l'adversaire");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, spell), "Invoqué par Flip : la Magie aussi (choix facultatif)");
    }

    @Test
    void wolfFlippedByAnAttackOnlySetsTheTrap() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance wolf = d.monster(WOLF, 1, DOWN), trap = d.deck(TENSEN, 1), spell = d.deck(TENKI, 1);
        CardInstance attacker = d.monster(ELF, 0);
        attack(d, attacker, wolf);
        fire(d, wolf);
        finish(d, trap, spell);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap));
        assertEquals(ZoneType.DECK, zone(d, spell), "retourné par une attaque : pas de Magie");
    }

    @Test
    void leopardTributesAFireFistOnlyOnTheTurnItArrivedAndOncePerTurn() {
        RealDuel d = main();
        CardInstance leopard = d.hand(LEOPARD, 0), spare = d.monster(BEAR, 0), one = d.deck(TENKI, 0), two = d.deck(TENSEN, 0);
        CardInstance old = d.monster(LEOPARD, 0);
        assertFalse(offered(d, 0, old, "pounce"), "pas Invoqué ce tour");
        normal(d, 0, leopard);
        d.settle();
        d.activate(0, leopard, "pounce");
        finish(d, spare, one);
        assertEquals(ZoneType.GRAVEYARD, zone(d, spare));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, one));
        assertFalse(offered(d, 0, leopard, "pounce"), "une seule fois par tour (nom)");
        assertEquals(ZoneType.DECK, zone(d, two));
    }

    @Test
    void rhinoBoostsOnlyDuringDamageCalculationAndOnce() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance rhino = d.monster(RHINO, 0), form = field(d, TENSU, 0), fodder = d.hand(BEAR, 0);
        CardInstance foe = d.monster(ELF, 1);                                   // 1900
        assertFalse(offered(d, 0, rhino, "charge"), "hors calcul des dommages");
        attack(d, rhino, foe);
        for (int i = 0; i < 20 && !d.canUse(0, rhino); i++) d.settleOneForTest();
        d.activate(0, rhino, "charge");
        finish(d, form, fodder);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, form));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "1700 + 1600 > 1900");
        assertEquals(8000 - (1700 + 1600 - 1900), d.lp(1));
        assertEquals(1700, d.atk(rhino), "seulement durant le calcul");
    }

    @Test
    void buffaloRevivesByClickOrButtonSendingTwoCardsFromHandOrField() {
        RealDuel d = main();
        CardInstance buffalo = d.grave(BUFFALO, 0), hand = d.hand(BEAR, 0), form = field(d, TENSU, 0);
        CardInstance other = d.hand(ELF, 0);
        assertTrue(offered(d, 0, buffalo, "grave_stampede"), "proposé depuis le Cimetière");
        d.activate(0, buffalo);
        finish(d, hand, form);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, buffalo));
        assertEquals(ZoneType.GRAVEYARD, zone(d, hand));
        assertEquals(ZoneType.GRAVEYARD, zone(d, form));
        assertEquals(ZoneType.HAND, zone(d, other));
        RealDuel x = main();
        CardInstance alone = x.grave(BUFFALO, 0);
        x.hand(BEAR, 0);
        assertFalse(offered(x, 0, alone, "grave_stampede"), "une seule carte : impossible");
    }

    @Test
    void buffaloWithAFullMonsterZoneMustSendAMonsterFromTheField() {
        RealDuel d = main();
        CardInstance buffalo = d.grave(BUFFALO, 0), a = d.monster(BEAR, 0);
        for (int i = 0; i < 4; i++) d.monster(ELF, 0);
        CardInstance inHand = d.hand(SNAKE, 0), other = d.hand(TENKI, 0);
        d.activate(0, buffalo, "grave_stampede");
        var q = (PendingDecision.SelectCards) d.decision();
        assertFalse(d.submit(0, new Action.Select(List.of(inHand.uid, other.uid))).accepted(), "la zone resterait pleine");
        d.activate(0, buffalo, "grave_stampede");
        d.ok(0, new Action.Select(List.of(a.uid, other.uid)));
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, buffalo));
    }

    @Test
    void cardinalShufflesTwoOfYoursAndTwoOfTheirsAfterDetaching() {
        RealDuel d = main();
        CardInstance card = xyz(d, CARDINAL, 0, BEAR, SNAKE);
        CardInstance gy = d.grave(TENKI, 0), foe1 = d.monster(ELF, 1), foe2 = d.grave("Kuriboh", 1), nonFist = d.grave(ELF, 0);
        List<CardInstance> units = card.overlayUnits();
        d.ok(0, new Action.Activate(card.uid, "recall", List.of()));
        var q = untilQuestion(d);                                              // détachement (coût)
        d.ok(0, new Action.Select(units.stream().map(u -> u.uid).toList()));
        q = untilQuestion(d);                                                  // les cibles, après le coût
        assertFalse(q.candidates().contains(nonFist.uid), "pas une carte « Fire Fist »");
        CardInstance bear = now(d, units.get(0));
        d.ok(0, new Action.Select(List.of(gy.uid, bear.uid, foe1.uid, foe2.uid)));
        d.settle();
        assertTrue(inDeck(d, 0, TENKI));
        assertTrue(inDeck(d, 1, ELF));
        assertTrue(inDeck(d, 1, "Kuriboh"));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, card));
    }

    @Test
    void cardinalIsXyzSummonedFromTwoLevelFourFireFist() {
        RealDuel d = main();
        CardInstance x = extra(d, CARDINAL, 0), a = d.monster(BEAR, 0), b = d.monster(SNAKE, 0), elf = d.monster(ELF, 0);
        assertFalse(tryXyz(d, x, a, elf), "Gemini Elf n'est pas « Fire Fist »");
        assertTrue(tryXyz(d, x, a, b));
    }

    @Test
    void coyoteComesFromHandOnlyWithAFormationAndNoMonsters() {
        RealDuel d = main();
        CardInstance coyote = d.hand("Brotherhood of the Fire Fist - Coyote", 0);
        assertFalse(tryProcedure(d, 0, coyote), "pas de Formation");
        field(d, TENSU, 0);
        procedure(d, 0, coyote);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, coyote));
        RealDuel x = main();
        field(x, TENSU, 0);
        x.monster(ELF, 0);
        assertFalse(tryProcedure(x, 0, x.hand("Brotherhood of the Fire Fist - Coyote", 0)), "un monstre présent");
    }

    @Test
    void gyokkouSealsTheTargetedSetCardWhileItStays() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance trap = d.setCard("Mirror Force", 1), gyokkou = d.hand(GYOKKOU, 0), beast = d.monster(BEAR, 0);
        d.activate(0, gyokkou, trap);
        d.windowFor(1);
        assertFalse(d.canUse(1, trap), "ne peut pas répondre à l'activation");
        d.settle();
        assertEquals(1700, d.atk(beast), "+100 aux Bêtes-Guerriers");
        CardInstance attacker = d.monster(ELF, 0);
        attack(d, attacker, null);
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(1, trap), "scellée");
            d.ok(w.player(), new Action.Pass());
        }
        d.e.state().moveCard(gyokkou, ZoneType.GRAVEYARD, 0, -1);
        d.ok(0, new Action.DeclareAttack(beast.uid, Action.DeclareAttack.DIRECT));
        d.windowFor(1);
        assertTrue(d.canUse(1, trap), "Gyokkou partie : de nouveau activable");
    }

    @Test
    void kaiyoMakesBeastWarriorsPierceThatTurnEvenIfItLeaves() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance kaiyo = d.setCard(KAIYO, 0), bear = d.monster(BEAR, 0), wall = d.monster("Kuriboh", 1, DEF);
        d.activate(0, kaiyo);
        d.settle();
        assertEquals(1900, d.atk(bear));
        d.e.state().moveCard(kaiyo, ZoneType.GRAVEYARD, 0, -1);
        attack(d, bear, wall);
        d.settle();
        assertEquals(8000 - (1600 - 200), d.lp(1));
    }

    @Test
    void garunixComesFromHandWhenAFireKingDiesByEffectAndReplacesItselfWhenTheOpponentDestroysIt() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance bar = d.monster("Fire King Avatar Barong", 0), garunix = d.hand("Fire King Avatar Garunix", 0);
        CardInstance deck = d.deck("Fire King Avatar Kirin", 0), hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.passAll();
        fire(d, garunix);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, garunix));
        CardInstance hole2 = d.hand("Dark Hole", 1);
        d.activate(1, hole2);
        d.passAll();
        fire(d, now(d, garunix));
        finish(d, deck);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, deck), "détruit par l'adversaire : depuis le Deck");
    }

    @Test
    void torrentialRebornBringsEverythingBackAndBurnsPerMonster() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance water = d.monster(FISH, 0), other = d.monster(ELF, 0), trap = d.setCard("Torrential Reborn", 0);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        finish(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, water));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other), "tous les monstres détruits en même temps");
        assertEquals(8000 - 1000, d.lp(1));
        RealDuel x = turn(2);
        emptyHand(x, 0);
        x.monster(ELF, 0);
        CardInstance t2 = x.setCard("Torrential Reborn", 0), h2 = x.hand("Dark Hole", 1);
        x.activate(1, h2);
        x.passAll();
        assertFalse(x.canUse(0, t2), "aucun monstre EAU détruit");
    }

    @Test
    void xyzRevengeRevivesAndStealsAMaterial() {
        RealDuel d = main();
        CardInstance revenge = d.hand("Xyz Revenge", 0), dead = d.grave("Gagaga Cowboy", 0);
        dead.markProperlySummoned();
        CardInstance foe = xyz(d, "Number 17: Leviathan Dragon", 1, ELF);
        d.activate(0, revenge, dead);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        assertEquals(1, now(d, dead).overlayUnits().size());
        assertEquals(0, now(d, foe).overlayUnits().size());
        RealDuel x = main();
        x.grave("Gagaga Cowboy", 0).markProperlySummoned();
        x.monster("Number 17: Leviathan Dragon", 1);
        assertFalse(x.canUse(0, x.hand("Xyz Revenge", 0)), "l'adversaire n'a pas de Matériel");
    }

    @Test
    void auroraWingReturnsInAttackOnlyFromBattle() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance wing = d.monster("Aurora Wing", 1), elf = d.monster(ELF, 0);
        attack(d, elf, wing);
        fire(d, wing);
        finish(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wing));
        assertTrue(now(d, wing).position().isAttack());
        RealDuel x = main();
        CardInstance w = x.monster("Aurora Wing", 0), hole = x.hand("Dark Hole", 0);
        x.activate(0, hole);
        x.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(x, w), "détruite par effet : rien");
    }

    @Test
    void bigWhaleTributesItselfForThreeNegatedLevelThreeWater() {
        RealDuel d = main();
        CardInstance t1 = d.monster(ELF, 0), t2 = d.monster(ELF, 0), whale = d.hand("Big Whale", 0);
        CardInstance a = d.deck("Root Water", 0), b = d.deck("Mad Lobster", 0), c = d.deck("Enchanting Mermaid", 0);
        normal(d, 0, whale, t1, t2);
        fire(d, whale);
        finish(d, a, b, c);
        assertEquals(ZoneType.GRAVEYARD, zone(d, whale), "Sacrifié (coût)");
        assertTrue(d.where(0, ZoneType.MONSTER_ZONE, x -> true).size() == 3);
        assertTrue(Dt07bCTest.negated(d, now(d, c)));
    }

    @Test
    void biteBugShrinksAMonsterOnlyWhenSummonedByItsOwnProcedure() {
        RealDuel d = main();
        CardInstance bug = d.hand("Bite Bug", 0), foe = xyz(d, "Number 17: Leviathan Dragon", 1, ELF);
        procedure(d, 0, bug);
        fire(d, bug, foe);
        d.settle();
        assertEquals(2000 - 300, d.atk(foe));
        RealDuel x = main();
        assertFalse(tryProcedure(x, 0, x.hand("Bite Bug", 0)), "pas de Xyz adverse");
    }
}
