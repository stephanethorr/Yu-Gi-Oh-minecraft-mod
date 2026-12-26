package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** LTGY lot A : les « Mecha Phantom Beast » et leurs Magies / Pièges. */
class LtgyABeastTest {
    static final String B = "Mecha Phantom Beast ";

    static CardInstance token(RealDuel d, int p) {
        var data = CardData.monster(31533705L, "Mecha Phantom Beast Token", new MonsterData(MonsterFrame.NORMAL, Set.of(),
                Attribute.WIND, MonsterRace.MACHINE, 3, 0, 0), "");
        CardInstance t = d.e.state().createToken(data, p, d.e.state().player(p).freeMonsterZone());
        t.setPosition(DEF);
        return t;
    }

    static long tokens(RealDuel d, int p) { return d.e.state().player(p).monsters().stream().filter(CardInstance::isToken).count(); }

    static int level(RealDuel d, CardInstance c) { return d.e.effectiveLevel(now(d, c)); }

    static void main1Ignite(RealDuel d, CardInstance c, String key, CardInstance... targets) {
        d.activate(0, c, key, targets);
        d.settle();
    }

    @Test
    void turtletracerLevelProtectionAndTokenShield() {
        RealDuel d = turn(3);
        CardInstance t = d.monster(B + "Turtletracer", 1, DEF);
        assertEquals(3, level(d, t), "sans Jeton");
        CardInstance a = token(d, 1), b = token(d, 1);
        assertEquals(9, level(d, t), "3 + 3 + 3");
        CardInstance wolf = d.monster("Blue-Eyes White Dragon", 0);
        attack(d, wolf, a);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a), "le premier Jeton du tour survit");
        CardInstance wolf2 = d.monster("Dark Magician", 0);
        attack(d, wolf2, a);
        d.settle();
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, a), "le deuxième combat le détruit");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
    }

    @Test
    void protectionEndsWithoutTokenAndCoversEffects() {
        RealDuel d = turn(3);
        CardInstance m = d.monster(B + "Megaraptor", 0);
        token(d, 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m), "protégé tant qu'il y a un Jeton");
    }

    @Test
    void megaraptorSpawnsOncePerTurnAndSearches() {
        RealDuel d = turn(3);
        CardInstance wolf = d.hand(B + "Tetherwolf", 0), m = d.monster(B + "Megaraptor", 0);
        normal(d, 0, wolf);
        d.settle();
        assertEquals(2, tokens(d, 0), "Tetherwolf : 1 Jeton ; Megaraptor : 1 de plus, une seule fois");
        assertEquals(10, level(d, m), "4 + 6");
        CardInstance wanted = d.deck(B + "Hamstrat", 0);
        d.deck("Dark Magician", 0);
        d.activate(0, m, "recruit");
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, wanted));
        assertEquals(1, tokens(d, 0), "un Jeton sacrifié");
        assertFalse(d.canUse(0, m), "une fois par tour");
    }

    @Test
    void megaraptorIgnoresOpponentTokens() {
        RealDuel d = turn(3);
        d.monster(B + "Megaraptor", 1);
        CardInstance wolf = d.hand(B + "Tetherwolf", 0);
        normal(d, 0, wolf);
        d.settle();
        assertEquals(1, tokens(d, 0));
        assertEquals(0, tokens(d, 1));
    }

    @Test
    void tetherwolfBoostsOncePerBattle() {
        RealDuel d = turn(3);
        CardInstance w = d.monster(B + "Tetherwolf", 0), enemy = d.monster("Summoned Skull", 1);
        token(d, 0);
        token(d, 0);
        assertFalse(d.canUse(0, w), "pas en Main Phase");
        attack(d, w, enemy);
        d.untilOffered(0, w);
        d.activate(0, w);
        d.choose(d.e.state().player(0).monsters().stream().filter(CardInstance::isToken).findFirst().orElseThrow());
        d.passAll();
        assertEquals(1700 + 800, d.atk(w));
        assertFalse(d.canUse(0, w), "une fois par combat");
        d.settle();
        assertEquals(1, tokens(d, 0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, w), "protégé par le Jeton restant (perd le combat)");
    }

    @Test
    void blackfalconSpawnsOnAttackAndTurnsToDefense() {
        RealDuel d = turn(3);
        CardInstance f = d.monster(B + "Blackfalcon", 0), enemy = d.monster("Summoned Skull", 1), down = d.monster("Kuriboh", 1, DOWN);
        CardInstance set = d.monster("Celtic Guardian", 1, DEF);
        assertFalse(d.canUse(0, f), "aucun Jeton à sacrifier");
        attack(d, f, set);
        d.settle();
        assertEquals(1, tokens(d, 0));
        var offer = d.offer(0, f).orElseThrow();
        assertFalse(offer.targetCandidates().contains(set.uid), "déjà en Défense face recto");
        assertTrue(offer.targetCandidates().contains(down.uid));
        d.activate(0, f, enemy);
        d.settle();
        assertEquals(DEF, now(d, enemy).position());
        assertEquals(0, tokens(d, 0));
    }

    @Test
    void stealthraySpawnsOnDamageAndDestroysBackrow() {
        RealDuel d = turn(3);
        CardInstance s = d.monster(B + "Stealthray", 0);
        attack(d, s, null);
        d.settle();
        assertEquals(1, tokens(d, 0));
        d.e.state().setLifePoints(1, 8000);
        d.advanceTo(3, Phase.MAIN2);
        CardInstance trap = d.setCard("Mirror Force", 1);
        d.activate(0, s, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(0, tokens(d, 0));
    }

    @Test
    void hamstratFlipsTwoTokensAndRevivesBeast() {
        RealDuel d = turn(3);
        CardInstance h = d.monster(B + "Hamstrat", 0, DOWN);
        d.ok(0, new Action.FlipSummon(h.uid));
        d.settle();
        assertEquals(2, tokens(d, 0));
        assertEquals(9, level(d, h));
        CardInstance g = d.grave(B + "Tetherwolf", 0);
        d.grave("Dark Magician", 0);
        var o = d.offer(0, h).orElseThrow();
        assertEquals(java.util.List.of(g.uid), o.targetCandidates());
        d.activate(0, h, g);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        assertFalse(d.canUse(0, h));
    }

    @Test
    void hamstratWithOneFreeZoneGetsNothing() {
        RealDuel d = turn(3);
        CardInstance h = d.monster(B + "Hamstrat", 0, DOWN);
        for (int i = 0; i < 3; i++) d.monster("Kuriboh", 0);
        d.ok(0, new Action.FlipSummon(h.uid));
        d.settle();
        assertEquals(0, tokens(d, 0));
    }

    @Test
    void dracossackHatchesBombsAndCannotAttack() {
        RealDuel d = turn(3);
        CardInstance a = d.monster("Dark Magician", 0), b = d.monster("Dark Magician", 0), x = extra(d, B + "Dracossack", 0);
        procedure(d, 0, x, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
        d.activate(0, x, "hatch");
        d.settle();
        assertEquals(2, tokens(d, 0));
        CardInstance enemy = d.monster("Summoned Skull", 1);
        d.activate(0, x, "bomb");
        d.choose(d.e.state().player(0).monsters().stream().filter(CardInstance::isToken).findFirst().orElseThrow());
        d.choose(enemy);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, enemy));
        assertEquals(1, tokens(d, 0));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(x.uid, Action.DeclareAttack.DIRECT)).accepted(), "ne peut pas attaquer ce tour");
    }

    @Test
    void dracossackCannotBombAfterAttacking() {
        RealDuel d = turn(3);
        CardInstance a = d.monster("Dark Magician", 0), b = d.monster("Dark Magician", 0), x = extra(d, B + "Dracossack", 0);
        procedure(d, 0, x, a, b);
        d.settle();
        token(d, 0);
        attack(d, x, null);
        d.settle();
        d.advanceTo(3, Phase.MAIN2);
        assertTrue(d.offer(0, x, "bomb").isEmpty());
    }

    @Test
    void scrambleSummonsFromDeckAndShufflesAtEndPhase() {
        RealDuel d = turn(3);
        d.monster("Kuriboh", 1);
        d.monster("Kuriboh", 1);
        token(d, 0);
        token(d, 0);
        CardInstance s = d.hand("Scramble!! Scramble!!", 0);
        assertFalse(d.canUse(0, s), "aucun Mecha Phantom Beast dans le Deck");
        CardInstance w = d.deck(B + "Tetherwolf", 0), h = d.deck(B + "Hamstrat", 0);
        d.activate(0, s);
        d.choose(d.e.state().player(0).monsters().toArray(CardInstance[]::new));
        d.settle();
        assertEquals(0, tokens(d, 0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, w));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, h));
        d.advanceTo(4, Phase.MAIN1);
        for (String n : new String[]{"Tetherwolf", "Hamstrat"})
            assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals(B + n)), n + " de retour dans le Deck");
        assertTrue(d.e.state().player(0).monsters().isEmpty());
    }

    @Test
    void scrambleNeedsToBeOutnumbered() {
        RealDuel d = turn(3);
        token(d, 0);
        d.monster("Kuriboh", 1);
        d.monster("Kuriboh", 0);
        d.deck(B + "Tetherwolf", 0);
        assertFalse(d.canUse(0, d.hand("Scramble!! Scramble!!", 0)), "1 contre 1 non-Jeton");
    }

    @Test
    void aerialRechargeSummonsAndMustBeFed() {
        RealDuel d = turn(3);
        CardInstance r = field(d, "Aerial Recharge", 0);
        d.activate(0, r, "refuel");
        d.settle();
        assertEquals(1, tokens(d, 0));
        d.advanceTo(3, Phase.END);
        for (int i = 0; i < 5 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        d.choose(d.e.state().player(0).monsters().getFirst());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(0, tokens(d, 0));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, r));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, r), "plus rien à sacrifier : au Cimetière à l'End Phase adverse");
    }

    @Test
    void levelRaisedByTokensMakesXyzMaterials() {
        RealDuel d = turn(3);
        CardInstance a = d.monster(B + "Tetherwolf", 0), b = d.monster(B + "Megaraptor", 0), x = extra(d, B + "Dracossack", 0);
        token(d, 0);
        procedure(d, 0, x, a, b);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x), "deux Niveau 4 + Jeton de Niveau 3 = Niveau 7");
    }

    @Test
    void barrelRollNegatesAndCostsAllTokens() {
        RealDuel d = turn(3);
        CardInstance roll = d.setCard("Do a Barrel Roll", 1);
        CardInstance raigeki = d.hand("Dark Hole", 0);
        CardInstance keep = d.monster("Kuriboh", 1);
        token(d, 1);
        token(d, 1);
        d.activate(0, raigeki);
        d.windowFor(1);
        d.activate(1, roll);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, keep), "Dark Hole annulée");
        assertEquals(ZoneType.GRAVEYARD, zone(d, raigeki));
        assertEquals(0, tokens(d, 1));
    }

    @Test
    void barrelRollNeedsAToken() {
        RealDuel d = turn(3);
        CardInstance roll = d.setCard("Do a Barrel Roll", 1);
        d.monster("Kuriboh", 1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.windowFor(1);
        assertFalse(d.canUse(1, roll));
    }
}
