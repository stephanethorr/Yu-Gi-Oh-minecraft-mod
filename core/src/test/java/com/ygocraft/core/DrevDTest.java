package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Duelist Revolution, lot D. */
class DrevDTest {
    private static void flip(RealDuel d, CardInstance c) { d.ok(d.e.state().turnPlayer(), new Action.FlipSummon(c.uid)); }

    private static boolean tryAttack(RealDuel d, CardInstance a, CardInstance t) {
        return d.submit(d.e.state().turnPlayer(), new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid)).accepted();
    }

    private static int def(RealDuel d, CardInstance c) { return d.e.effectiveDef(now(d, c)); }

    // ------------------------------------------------------------------ Worm

    @Test
    void linxDrawsDuringEachEndPhaseOnlyWhileFaceUp() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance linx = d.monster("Worm Linx", 0, DOWN);
        flip(d, linx);
        d.settle();
        int hand = d.handSize(0);
        d.advanceTo(4, Phase.MAIN1);                                    // End Phase du tour 3
        assertEquals(hand + 1, d.handSize(0));
        d.advanceTo(5, Phase.MAIN1);                                    // End Phase adverse (+1) puis pioche du tour 5 (+1)
        assertEquals(hand + 3, d.handSize(0));
    }

    @Test
    void millidithEquipsAnOpponentMonsterAndBurnsItsControllerEachStandby() {
        RealDuel d = turn(3);
        CardInstance m = d.monster("Worm Millidith", 0, DOWN), foe = d.monster("Gemini Elf", 1);
        flip(d, m);
        fire(d, m, foe);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, m));
        assertEquals(0, now(d, m).controller(), "reste de mon côté");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(7600, d.lp(1));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(7200, d.lp(1), "à chaque Standby Phase, la mienne aussi");
        assertEquals(8000, d.lp(0));
    }

    @Test
    void nobleBurnsHalfTheAttackersAtk() {
        RealDuel d = turn(2);
        CardInstance noble = d.monster("Worm Noble", 0, DOWN), foe = d.monster("Gemini Elf", 1);
        attack(d, foe, noble);
        d.settle();
        assertEquals(8000 - 500 - 950, d.lp(1), "recul du combat + 1900 / 2");
    }

    @Test
    void nobleFlipSummonedDoesNotBurn() {
        RealDuel d = turn(3);
        CardInstance noble = d.monster("Worm Noble", 0, DOWN);
        flip(d, noble);
        d.settle();
        assertEquals(8000, d.lp(1));
    }

    @Test
    void operaWeakensEveryoneButReptileWorms() {
        RealDuel d = turn(3);
        CardInstance opera = d.monster("Worm Opera", 0, DOWN), mine = d.monster("Gemini Elf", 0), foe = d.monster("Gemini Elf", 1),
                worm = d.monster("Worm Linx", 1);
        flip(d, opera);
        d.settle();
        assertEquals(1400, d.atk(mine));
        assertEquals(1400, d.atk(foe));
        assertEquals(300, d.atk(worm));
        assertEquals(400, d.atk(opera));
    }

    @Test
    void princeSearchesAfterABattleKillAndDiesAloneAtTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance prince = d.monster("Worm Prince", 0), friend = d.monster("Worm Linx", 0), foe = d.monster("Kuriboh", 1),
                found = d.deck("Worm Solid", 0);
        attack(d, prince, foe);
        d.toTrigger(prince);
        fire(d, prince);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, found));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, prince), "un autre Worm présent");
        d.e.state().moveCard(now(d, friend), ZoneType.GRAVEYARD, 0, -1);
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, prince));
    }

    @Test
    void queenIsTributeSummonedWithOneWormAndCallsASmallerOne() {
        RealDuel d = turn(3);
        CardInstance fodder = d.monster("Worm Victory", 0), queen = d.hand("Worm Queen", 0);
        CardInstance low = d.deck("Worm Linx", 0), high = d.deck("Worm Zero", 0);
        assertFalse(d.submit(0, new Action.SetMonster(queen.uid, List.of(fodder.uid), Action.ANY_ZONE)).accepted(), "pas de Pose à 1 Sacrifice");
        normal(d, 0, queen, fodder);
        d.settle();
        assertEquals(ATK, now(d, queen).position());
        d.activate(0, now(d, queen), "call");
        pick(d, queen);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, low), "Niveau 2 <= 8");
        assertEquals(ZoneType.GRAVEYARD, zone(d, queen));
        assertEquals(ZoneType.DECK, zone(d, high));
    }

    @Test
    void queenCannotCallWithoutASmallEnoughWorm() {
        RealDuel d = turn(3);
        CardInstance queen = d.monster("Worm Queen", 0);
        assertFalse(d.canUse(0, queen));
        d.deck("Worm Linx", 0);
        assertTrue(d.canUse(0, queen));
    }

    @Test
    void rakuyehOnlyAttacksTheTurnItIsFlippedAndHidesAgain() {
        RealDuel d = turn(3);
        CardInstance r = d.monster("Worm Rakuyeh", 0);
        d.toBattle(3);
        assertFalse(tryAttack(d, r, null), "pas retourné ce tour");
        RealDuel e = turn(3);
        CardInstance hidden = e.monster("Worm Rakuyeh", 0, DOWN);
        flip(e, hidden);
        e.settle();
        attack(e, now(e, hidden), null);
        e.settle();
        assertEquals(8000 - 2100, e.lp(1));
        e.advanceTo(3, Phase.MAIN2);
        assertEquals(DOWN, now(e, hidden).position());
    }

    @Test
    void solidGrowsAndBreaksASpellWhenItsAttackerTakesDamage() {
        RealDuel d = turn(2);
        CardInstance solid = d.monster("Worm Solid", 0, DEF), foe = d.monster("Kuriboh", 1), trap = d.setCard("Trap Hole", 1);
        d.grave("Worm Linx", 0);
        d.grave("Worm Opera", 0);
        assertEquals(1800, def(d, solid));
        attack(d, foe, solid);
        d.settle();
        assertEquals(8000 - 1500, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test
    void tentaclesBanishAWormToAttackTwice() {
        RealDuel d = turn(3);
        CardInstance t = d.monster("Worm Tentacles", 0);
        assertFalse(d.canUse(0, t), "aucun Worm au Cimetière");
        CardInstance fuel = d.grave("Worm Linx", 0);
        d.activate(0, t);
        pick(d, fuel);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, fuel));
        attack(d, t, null);
        d.settle();
        attack(d, t, null);
        d.settle();
        assertEquals(8000 - 3400, d.lp(1));
        assertFalse(tryAttack(d, t, null));
    }

    @Test
    void uglyComesBackOnTheOpponentsFieldWhenTributedForAWorm() {
        RealDuel d = turn(3);
        CardInstance ugly = d.monster("Worm Ugly", 0), big = d.hand("Worm Prince", 0);
        normal(d, 0, big, ugly);
        fire(d, now(d, ugly));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ugly));
        assertEquals(1, now(d, ugly).controller());
        assertEquals(ATK, now(d, ugly).position());
    }

    @Test
    void victoryDestroysEveryNonWormAndGrows() {
        RealDuel d = turn(3);
        CardInstance v = d.monster("Worm Victory", 0, DOWN), mine = d.monster("Gemini Elf", 0), foe = d.monster("Gemini Elf", 1),
                worm = d.monster("Worm Linx", 1);
        d.grave("Worm Solid", 0);
        flip(d, v);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, worm));
        assertEquals(500, d.atk(v));
    }

    @Test
    void warlordCannotBeRevivedNegatesAndAttacksOnceMore() {
        RealDuel d = turn(3);
        CardInstance w = d.monster("Worm Warlord", 0), a = d.monster("Sangan", 1), b = d.monster("Kuriboh", 1);
        d.deck("Kuriboh", 1);
        attack(d, w, a);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(0, d.where(1, ZoneType.HAND, c -> c.data.name().equals("Kuriboh")).size(), "Sangan annulé");
        attack(d, w, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertFalse(tryAttack(d, w, null), "une seule attaque en plus");
        CardInstance dead = d.grave("Worm Warlord", 0);
        assertFalse(d.canUse(0, d.hand("Monster Reborn", 0)) && d.offer(0, d.where(0, ZoneType.HAND, c -> c.data.name().equals("Monster Reborn"))
                .getFirst()).orElseThrow().targetCandidates().contains(dead.uid));
    }

    @Test
    void xexSendsAWormAndSurvivesBattlesWithYagan() {
        RealDuel d = turn(3);
        CardInstance xex = d.hand("Worm Xex", 0), sent = d.deck("Worm Linx", 0);
        normal(d, 0, xex);
        fire(d, now(d, xex));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sent));
        d.monster("Worm Yagan", 0);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, foe, now(d, xex));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, xex));
        assertEquals(8000 - 1200, d.lp(0));
    }

    @Test
    void yaganReturnsFaceDownNextToXexBouncesAndIsBanished() {
        RealDuel d = turn(3);
        CardInstance yagan = d.grave("Worm Yagan", 0), foe = d.monster("Gemini Elf", 1);
        assertFalse(d.canUse(0, yagan));
        d.monster("Worm Xex", 0);
        d.activate(0, yagan);
        d.settle();
        assertEquals(DOWN, now(d, yagan).position());
        d.advanceTo(5, Phase.MAIN1);
        flip(d, now(d, yagan));
        fire(d, now(d, yagan), foe);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, foe));
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, yagan));
    }

    private static CardInstance zero(RealDuel d, String... materials) {
        for (String m : materials) d.monster(m, 0);
        CardInstance zero = extra(d, "Worm Zero", 0);
        d.activate(0, d.hand("Polymerization", 0));
        d.passAll();
        for (int i = 0; i < 12 && d.decision() instanceof PendingDecision.SelectCards s; i++) {
            int n = s.candidates().contains(zero.uid) ? 1 : Math.min(s.max(), s.candidates().size());
            d.ok(s.player(), new Action.Select(s.candidates().subList(0, n)));
            d.passAll();
        }
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, zero));
        return now(d, zero);
    }

    @Test
    void zeroWithTwoNamesRevivesAReptile() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance z = zero(d, "Worm Linx", "Worm Opera");
        assertEquals(1000, d.atk(z));
        CardInstance linx = d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("Worm Linx")).getFirst();
        assertTrue(d.offer(0, z, "send").isEmpty());
        assertTrue(d.offer(0, z, "draw").isEmpty());
        d.activate(0, z, "revive", linx);
        d.settle();
        assertEquals(DOWN, now(d, linx).position());
        assertTrue(d.offer(0, z, "revive").isEmpty(), "une fois par tour");
    }

    @Test
    void zeroWithFiveNamesSendsAMonsterButCannotDraw() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        CardInstance z = zero(d, "Worm Linx", "Worm Opera", "Worm Solid", "Worm Xex", "Worm Yagan");
        assertEquals(2500, d.atk(z));
        assertTrue(d.offer(0, z, "draw").isEmpty(), "5 noms seulement");
        CardInstance fuel = d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("Worm Linx")).getFirst();
        d.activate(0, z, "send");
        pick(d, fuel);
        d.passAll();
        pick(d, foe);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, fuel));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void zeroDrawsOncePerTurnWithSixNames() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        d.hand("Worm Noble", 0);
        for (String m : new String[]{"Worm Linx", "Worm Opera", "Worm Solid", "Worm Xex", "Worm Yagan"}) d.monster(m, 0);
        CardInstance z = zero(d);
        assertEquals(3000, d.atk(z));
        int hand = d.handSize(0);
        d.activate(0, z, "draw");
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
        assertTrue(d.offer(0, z, "draw").isEmpty());
    }

    // ------------------------------------------------------------------ Ice Barrier

    @Test
    void daiSojoSitsDownAndProtectsIceBarriersFromSpells() {
        RealDuel d = turn(3);
        CardInstance tribute = d.monster("Kuriboh", 0), sojo = d.hand("Dai-sojo of the Ice Barrier", 0),
                pilgrim = d.monster("Pilgrim of the Ice Barrier", 0), other = d.monster("Gemini Elf", 0);
        normal(d, 0, sojo, tribute);
        d.settle();
        assertEquals(DEF, now(d, sojo).position());
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sojo));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pilgrim));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test
    void mediumSummonsItselfAndLimitsTheOpponentToOneSpellTrapPerTurn() {
        RealDuel d = turn(3);
        CardInstance medium = d.hand("Medium of the Ice Barrier", 0);
        for (int i = 0; i < 3; i++) d.monster("Kuriboh", 1);
        assertFalse(tryProcedure(d, 0, medium));
        d.setCard("Trap Hole", 1);
        procedure(d, 0, medium);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, medium));
        d.advanceTo(4, Phase.MAIN1);
        CardInstance first = d.hand("Pot of Greed", 1), second = d.hand("Pot of Greed", 1);
        d.activate(1, first);
        d.settle();
        assertFalse(d.canUse(1, second), "une seule Magie/Piège par tour");
        CardInstance mine = d.hand("Pot of Greed", 0);
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, mine);
        d.settle();
        assertTrue(d.canUse(0, d.hand("Pot of Greed", 0)), "moi je ne suis pas limité");
        d.advanceTo(6, Phase.MAIN1);
        assertTrue(d.canUse(1, now(d, second)), "nouveau tour");
    }

    @Test
    void dewlorenReturnsCardsForAtk() {
        RealDuel d = turn(3);
        CardInstance tiger = d.monster("Dewloren, Tiger King of the Ice Barrier", 0), elf = d.monster("Gemini Elf", 0),
                hidden = d.setCard("Trap Hole", 0), foe = d.monster("Gemini Elf", 1);
        d.activate(0, tiger);
        pick(d, elf);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, elf));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, hidden), "face verso : jamais proposée");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
        assertEquals(2500, d.atk(tiger));
        assertFalse(d.canUse(0, tiger));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2000, d.atk(tiger));
    }

    @Test
    void pilgrimSurvivesStrongAttackersOnly() {
        RealDuel d = turn(2);
        CardInstance p = d.monster("Pilgrim of the Ice Barrier", 0), strong = d.monster("Gemini Elf", 1);
        attack(d, strong, p);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, p));
        assertEquals(7600, d.lp(0));
        RealDuel e = turn(2);
        CardInstance q = e.monster("Pilgrim of the Ice Barrier", 0), weak = e.monster("7 Colored Fish", 1);
        attack(e, weak, q);
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(e, q));
    }

    @Test
    void geomancerCannotBeAttackedByTheDeclaredAttribute() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance geo = d.monster("Geomancer of the Ice Barrier", 0);
        CardInstance cost = d.hand("Kuriboh", 0);
        d.activate(0, geo);
        for (int i = 0; i < 3 && d.decision() instanceof PendingDecision.SelectCards s; i++) {
            int earth = java.util.Arrays.asList(com.ygocraft.engine.card.Attribute.values()).indexOf(com.ygocraft.engine.card.Attribute.EARTH);
            d.ok(s.player(), new Action.Select(s.candidates().contains(cost.uid) ? List.of(cost.uid) : List.of(earth)));
        }
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost), () -> "" + d.decision());
        d.hand("Kuriboh", 0);
        assertFalse(d.canUse(0, geo), "une seule fois tant qu'il est face recto");
        d.advanceTo(4, Phase.MAIN1);
        CardInstance earth = d.monster("Gemini Elf", 1), light = d.monster("Worm Prince", 1);
        d.toBattle(4);
        assertFalse(tryAttack(d, earth, geo), "TERRE interdit");
        assertFalse(tryAttack(d, earth, null), "pas d'attaque directe pour autant");
        assertTrue(tryAttack(d, light, geo));
    }

    @Test
    void shockTroopsDestroyAWaterMonsterAndSearch() {
        RealDuel d = turn(3);
        CardInstance troops = d.monster("Shock Troops of the Ice Barrier", 0), fish = d.monster("7 Colored Fish", 1),
                found = d.deck("Pilgrim of the Ice Barrier", 0);
        d.activate(0, troops, fish);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, troops));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fish));
        assertEquals(ZoneType.HAND, zone(d, found));
    }

    @Test
    void samuraiForcedIntoDefenseDiesAndDraws() {
        RealDuel d = turn(3);
        CardInstance s = d.monster("Samurai of the Ice Barrier", 0);
        int hand = d.handSize(0);
        d.ok(0, new Action.ChangePosition(s.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, s));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void dewdarkAttacksDirectlyOnlyAmongLowLevels() {
        RealDuel d = turn(3);
        CardInstance dew = d.monster("Dewdark of the Ice Barrier", 0), foe = d.monster("Gemini Elf", 1);
        d.monster("Worm Linx", 0);
        attack(d, dew, null);
        d.settle();
        assertEquals(6800, d.lp(1));
        RealDuel e = turn(3);
        CardInstance other = e.monster("Dewdark of the Ice Barrier", 0);
        e.monster("Gemini Elf", 0);
        e.monster("Gemini Elf", 1);
        e.toBattle(3);
        assertFalse(tryAttack(e, other, null));
    }

    @Test
    void caravanRecyclesTwoAndBothDraw() {
        RealDuel d = turn(3);
        CardInstance c = d.monster("Caravan of the Ice Barrier", 0), a = d.grave("Pilgrim of the Ice Barrier", 0);
        assertFalse(d.canUse(0, c), "une seule cible possible");
        CardInstance b = d.grave("Samurai of the Ice Barrier", 0);
        int mine = d.handSize(0), theirs = d.handSize(1);
        d.activate(0, c, a, b);
        d.settle();
        assertEquals(mine + 1, d.handSize(0));
        assertEquals(theirs + 1, d.handSize(1));
        assertEquals(0, d.graveSize(0));
    }

    @Test
    void gungnirDiscardsTwoToDestroyTwo() {
        RealDuel d = turn(3);
        CardInstance g = d.monster("Gungnir, Dragon of the Ice Barrier", 0), m = d.monster("Gemini Elf", 1), t = d.setCard("Trap Hole", 1);
        emptyHand(d, 0);
        assertFalse(d.canUse(0, g), "main vide");
        CardInstance a = d.hand("Kuriboh", 0), b = d.hand("Sangan", 0);
        d.activate(0, g);
        pick(d, a, b);
        var s = (PendingDecision.SelectCards) d.decision();
        assertEquals(2, s.max());
        pick(d, m, t);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, m));
        assertEquals(ZoneType.GRAVEYARD, zone(d, t));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertFalse(d.canUse(0, g));
    }

    @Test
    void spellbreakerSealsSpellsUntilTheEndOfYourNextTurn() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance sb = d.monster("Spellbreaker of the Ice Barrier", 0), ice = d.hand("Pilgrim of the Ice Barrier", 0),
                mine = d.hand("Pot of Greed", 0);
        d.activate(0, sb);
        pick(d, ice);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ice));
        assertFalse(d.canUse(0, mine));
        d.advanceTo(4, Phase.MAIN1);
        CardInstance theirs = d.hand("Pot of Greed", 1);
        assertFalse(d.canUse(1, theirs));
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.canUse(0, mine));
        d.advanceTo(6, Phase.MAIN1);
        assertTrue(d.canUse(1, theirs));
    }

    @Test
    void grunardAllowsOneMoreIceBarrierNormalSummon() {
        RealDuel d = turn(3);
        d.monster("General Grunard of the Ice Barrier", 0);
        CardInstance first = d.hand("Kuriboh", 0), elf = d.hand("7 Colored Fish", 0),
                ice = d.hand("Pilgrim of the Ice Barrier", 0), more = d.hand("Samurai of the Ice Barrier", 0);
        normal(d, 0, first);
        d.settle();
        assertFalse(tryNormal(d, 0, elf));
        assertTrue(tryNormal(d, 0, ice));
        d.settle();
        assertFalse(tryNormal(d, 0, more), "une fois par tour");
    }

    // ------------------------------------------------------------------ Psychic

    @Test
    void ogrePaysToRecallAPsychicAfterABattleKill() {
        RealDuel d = turn(3);
        CardInstance ogre = d.monster("Final Psychic Ogre", 0), foe = d.monster("Kuriboh", 1), psy = d.grave("Krebons", 0);
        attack(d, ogre, foe);
        fire(d, ogre, psy);
        d.settle();
        assertEquals(7200, d.lp(0));
        assertEquals(ZoneType.HAND, zone(d, psy));
    }

    @Test
    void nightmareGainsAtkOnARightCallUntilTheOpponentsEndPhase() {
        RealDuel d = turn(3);
        emptyHand(d, 1);
        CardInstance n = d.monster("Psychic Nightmare", 0);
        d.hand("Kuriboh", 1);
        d.activate(0, n);
        option(d, 0);
        d.settle();
        assertEquals(3400, d.atk(n));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(3400, d.atk(n));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(2400, d.atk(n));
        d.activate(0, n);
        option(d, 1);
        d.settle();
        assertEquals(2400, d.atk(n), "mauvaise annonce");
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void daiSojoAlsoSitsWhenFlipSummoned() {
        RealDuel d = turn(3);
        CardInstance sojo = d.monster("Dai-sojo of the Ice Barrier", 0, DOWN);
        flip(d, sojo);
        d.settle();
        assertEquals(DEF, now(d, sojo).position());
    }

    @Test
    void shockTroopsStillPayWhenTheTargetLeavesFirst() {
        RealDuel d = turn(3);
        CardInstance troops = d.monster("Shock Troops of the Ice Barrier", 0), fish = d.monster("7 Colored Fish", 1),
                found = d.deck("Pilgrim of the Ice Barrier", 0), away = d.setCard("Compulsory Evacuation Device", 1);
        d.activate(0, troops, fish);
        d.activate(1, away, fish);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, troops));
        assertEquals(ZoneType.HAND, zone(d, fish));
        assertEquals(ZoneType.DECK, zone(d, found), "sans cible, pas de recherche");
    }

    @Test
    void dewlorenReturningASynchroAndATokenCountsOnlyCardsThatReachTheHandOrExtraDeck() {
        RealDuel d = turn(3);
        CardInstance tiger = d.monster("Dewloren, Tiger King of the Ice Barrier", 0), synchro = d.monster("Psychic Nightmare", 0);
        d.activate(0, tiger);
        pick(d, synchro);
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, synchro));
        assertEquals(2500, d.atk(tiger));
    }

    @Test
    void aStolenGrunardGivesTheExtraSummonToItsNewController() {
        RealDuel d = turn(3);
        CardInstance general = d.monster("General Grunard of the Ice Barrier", 1);
        d.activate(0, d.hand("Change of Heart", 0), general);
        d.settle();
        normal(d, 0, d.hand("Kuriboh", 0));
        d.settle();
        assertTrue(tryNormal(d, 0, d.hand("Pilgrim of the Ice Barrier", 0)));
    }

    // ------------------------------------------------------------------ fuzz

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Worm Linx", "Worm Millidith", "Worm Noble", "Worm Opera", "Worm Prince", "Worm Queen", "Worm Rakuyeh", "Worm Solid",
                "Worm Tentacles", "Worm Ugly", "Worm Victory", "Worm Warlord", "Worm Xex", "Worm Yagan", "Dai-sojo of the Ice Barrier",
                "Medium of the Ice Barrier", "Pilgrim of the Ice Barrier", "Geomancer of the Ice Barrier", "Shock Troops of the Ice Barrier",
                "Samurai of the Ice Barrier", "Dewdark of the Ice Barrier", "Caravan of the Ice Barrier", "Spellbreaker of the Ice Barrier",
                "General Grunard of the Ice Barrier", "Final Psychic Ogre", "Krebons", "Trap Hole", "Dark Hole", "Polymerization", "Monster Reborn"};
        List<Long> extras = new ArrayList<>();
        for (String n : new String[]{"Worm Zero", "Dewloren, Tiger King of the Ice Barrier", "Gungnir, Dragon of the Ice Barrier", "Psychic Nightmare"})
            extras.add(RealDuel.card(n).id());
        java.util.function.Function<java.util.SplittableRandom, DuelDeck> decks = rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new DuelDeck(ids, extras);
        };
        FocusFuzzTest.run(80, 812_004, decks);
        FocusFuzzTest.run(20, 812_900, decks, true);                    // Duel en Équipe
    }
}
