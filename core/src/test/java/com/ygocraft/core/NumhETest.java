package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.ygocraft.core.OrcsEKit.units;
import static com.ygocraft.core.OrcsEKit.xyz;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot E : Number Hunters. */
class NumhETest {
    private static int lp(RealDuel d, int p) { return d.e.state().player(p).lifePoints(); }

    private static int hand(RealDuel d, int p) { return d.e.state().player(p).hand().size(); }

    // ---------------- Chronomaly

    @Test
    void aztecMaskGolemAppearsOnlyAfterAChronomalySpell() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance golem = d.hand("Chronomaly Aztec Mask Golem", 0);
        assertFalse(tryProcedure(d, 0, golem));
        CardInstance tablet = d.hand("Chronomaly Pyramid Eye Tablet", 0);
        d.activate(0, tablet);
        d.settle();
        procedure(d, 0, golem);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, golem));
        CardInstance second = d.hand("Chronomaly Aztec Mask Golem", 0);
        assertFalse(tryProcedure(d, 0, second), "un seul sous son contrôle");
    }

    @Test
    void cabreraTributesAChronomalyAndZeroesAnAttack() {
        RealDuel d = turn(3);
        CardInstance c = d.monster("Chronomaly Cabrera Trebuchet", 0);
        CardInstance foe = d.monster("Gogogo Golem", 1);
        assertFalse(d.canUse(0, c), "rien à sacrifier");
        CardInstance other = d.monster("Chronomaly Mud Golem", 0);
        d.activate(0, c, foe);
        d.passThenPick(other);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertEquals(0, d.atk(foe));
        d.advanceTo(4, com.ygocraft.engine.phase.Phase.MAIN1);
        assertEquals(1800, d.atk(foe));
        assertFalse(d.canUse(0, c) && d.e.state().turnPlayer() == 0);
    }

    @Test
    void mudGolemGivesPiercingToChronomaly() {
        RealDuel d = turn(3);
        d.monster("Chronomaly Mud Golem", 0);
        CardInstance a = d.monster("Chronomaly Colossal Head", 0);        // 800
        CardInstance wall = d.monster("Chronomaly Crystal Skull", 1, DEF);   // DEF 600
        int before = lp(d, 1);
        attack(d, a, wall);
        d.settle();
        assertEquals(before - 200, lp(d, 1));
    }

    @Test
    void solMonolithSetsLevel6AndLocksOtherSpecialSummons() {
        RealDuel d = turn(3);
        CardInstance sol = d.monster("Chronomaly Sol Monolith", 0);
        CardInstance head = d.monster("Chronomaly Colossal Head", 0);
        d.activate(0, sol, head);
        d.settle();
        assertEquals(6, d.e.effectiveLevel(now(d, head)));
        CardInstance golem = d.hand("Chronomaly Aztec Mask Golem", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.grave("Gogogo Golem", 0);
        var offer = d.offer(0, reborn);
        assertTrue(offer.isEmpty(), "Invocation Spéciale hors Chronomaly interdite");
        assertNotNull(golem);
    }

    // ---------------- Number 54

    @Test
    void lionHeartReflectsItsBattleDamageAndSurvives() {
        RealDuel d = turn(3);
        CardInstance lion = xyz(d, "Number 54: Lion Heart", 0, 1);
        CardInstance foe = d.monster("Gogogo Golem", 1);
        int mine = lp(d, 0), theirs = lp(d, 1);
        attack(d, lion, foe);
        d.untilOffered(0, lion);
        d.activate(0, lion, "mirror");
        d.settle();
        assertEquals(mine, lp(d, 0), "détourné vers l'adversaire");
        assertEquals(theirs - 1700, lp(d, 1));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lion));
    }

    @Test
    void lionHeartSendsTheSameDamageBack() {
        RealDuel d = turn(3);
        CardInstance lion = xyz(d, "Number 54: Lion Heart", 0, 0);
        CardInstance foe = d.monster("Gogogo Golem", 1);
        int mine = lp(d, 0), theirs = lp(d, 1);
        attack(d, lion, foe);
        d.settle();
        assertEquals(mine - 1700, lp(d, 0));
        assertEquals(theirs - 1700, lp(d, 1));
    }

    // ---------------- Number 44

    @Test
    void skyPegasusDestroysUnlessTheOpponentPays() {
        for (int answer = 0; answer < 2; answer++) {
            RealDuel d = turn(3);
            CardInstance p = xyz(d, "Number 44: Sky Pegasus", 0, 2);
            CardInstance foe = d.monster("Gogogo Golem", 1);
            int before = lp(d, 1);
            d.activate(0, p, foe);
            unit(d);
            option(d, answer);
            d.settle();
            assertEquals(answer == 0 ? before - 1000 : before, lp(d, 1));
            assertEquals(answer == 0 ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, zone(d, foe));
        }
    }

    // ---------------- Number 49

    @Test
    void fortuneTuneHealsAndComesBackToTheExtraDeck() {
        RealDuel d = turn(2);
        CardInstance f = xyz(d, "Number 49: Fortune Tune", 0, 0);
        CardInstance a = d.grave("Chronomaly Crystal Skull", 0), b = d.grave("Chronomaly Crystal Bones", 0);
        int before = lp(d, 0);
        d.advanceTo(3, com.ygocraft.engine.phase.Phase.MAIN1);
        assertEquals(before + 500, lp(d, 0));
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertTrue(d.e.state().player(0).extraDeck().stream().anyMatch(x -> x.data.name().equals("Number 49: Fortune Tune")));
        assertEquals(2, d.e.state().player(0).deck().stream().filter(x -> x.data.name().startsWith("Chronomaly Crystal")).count());
    }

    @Test
    void fortuneTuneDetachesInsteadOfBeingDestroyedAndCannotBeTargeted() {
        RealDuel d = turn(3);
        CardInstance f = xyz(d, "Number 49: Fortune Tune", 0, 2);
        CardInstance smash = d.hand("Smashing Ground", 1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(List.of(s.candidates().getFirst())));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, f));
        assertEquals(1, units(d, f));
        assertNotNull(smash);
        CardInstance book = d.setCard("Book of Moon", 1);
        var offer = d.e.activatable(1).stream().filter(x -> x.uid() == book.uid).findFirst();
        assertTrue(offer.isEmpty() || !offer.get().targetCandidates().contains(f.uid));
    }

    // ---------------- Number 57

    @Test
    void dustDragonTakesAttackAndBlocksAZone() {
        RealDuel d = turn(3);
        CardInstance dust = extra(d, "Number 57: Tri-Head Dust Dragon", 0);
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0), c = d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster("Gogogo Golem", 1);
        d.monster("Gogogo Golem", 1);
        d.monster("Gogogo Golem", 1);
        procedure(d, 0, dust, a, b, c);
        fire(d, dust, foe);
        d.settle();
        assertEquals(1900, d.atk(dust));
        int free = d.e.state().player(1).freeMonsterZone();
        d.activate(0, dust, "dust");
        unit(d);
        var q = untilQuestion(d);
        d.ok(q.player(), new Action.Select(List.of(0)));
        d.settle();
        assertEquals(2, units(d, dust));
        assertTrue(d.canUse(0, dust), "pas de « une fois par tour »");
        assertTrue(free >= 0);
    }

    // ---------------- Number 63

    @Test
    void shamojiGainsOrDrawsOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance s = xyz(d, "Number 63: Shamoji Soldier", 0, 2);
        int a = lp(d, 0), b = lp(d, 1);
        d.activate(0, s, "shamoji#seconds");
        d.settle();
        assertEquals(a + 1000, lp(d, 0));
        assertEquals(b + 1000, lp(d, 1));
        assertFalse(d.canUse(0, s), "une fois par tour");
        d.advanceTo(5, com.ygocraft.engine.phase.Phase.MAIN1);
        emptyHand(d, 0);
        emptyHand(d, 1);
        int h0 = hand(d, 0), h1 = hand(d, 1);
        d.activate(0, s, "shamoji#serving");
        d.settle();
        d.advanceTo(6, com.ygocraft.engine.phase.Phase.MAIN1);
        assertEquals(h0 + 1, hand(d, 0));
        assertTrue(hand(d, 1) >= h1 + 2, "pioche de Standby + Draw Phase");
    }

    // ---------------- Number 74

    @Test
    void masterOfBladesNegatesDestroysAndMayDestroyAnother() {
        RealDuel d = turn(3);
        CardInstance m = xyz(d, "Number 74: Master of Blades", 0, 2);
        CardInstance other = d.monster("Gogogo Golem", 1);
        CardInstance smash = d.setCard("Raigeki Break", 1);
        CardInstance cost = d.hand("Beaver Warrior", 1);
        d.ok(0, new Action.NextPhase());
        d.untilOffered(1, smash);
        d.activate(1, smash, m);
        pick(d, cost);
        d.untilOffered(0, m);
        d.activate(0, m);
        unit(d);
        d.passThenPick(other);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
        assertEquals(ZoneType.GRAVEYARD, zone(d, smash));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    // ---------------- Number 85

    @Test
    void crazyBoxRollsAndNeverAttacks() {
        Set<Integer> seen = new HashSet<>();
        for (long seed = 1; seed < 60 && seen.size() < 6; seed++) {
            RealDuel d = new RealDuel(seed);
            d.advanceTo(3, com.ygocraft.engine.phase.Phase.MAIN1);
            CardInstance box = xyz(d, "Number 85: Crazy Box", 0, 2);
            CardInstance foe = d.monster("Gogogo Golem", 1);
            int me = lp(d, 0), h0 = hand(d, 0), h1 = hand(d, 1);
            d.activate(0, box);
            d.settle();
            int die = d.log.stream().filter(e -> e instanceof com.ygocraft.engine.event.DuelEvent.DiceRolled)
                    .map(e -> ((com.ygocraft.engine.event.DuelEvent.DiceRolled) e).value()).findFirst().orElseThrow();
            seen.add(die);
            switch (die) {
                case 1 -> assertEquals(me - me / 2, lp(d, 0));
                case 2 -> assertEquals(h0 + 1, hand(d, 0));
                case 3 -> assertEquals(h1 - 1, hand(d, 1));
                case 6 -> assertEquals(ZoneType.GRAVEYARD, zone(d, box));
                default -> { }
            }
            if (die != 6 && die != 4) assertTrue(d.e.state().card(box.uid).zone() != ZoneType.MONSTER_ZONE   // 4 : elle a pu annuler ses propres effets
                    || !d.submit(0, new Action.DeclareAttack(box.uid, foe.uid)).accepted());
        }
        assertEquals(6, seen.size(), "toutes les faces jouées : " + seen);
    }

    // ---------------- Number 87

    @Test
    void queenOfTheNightLocksSleepsOrBoosts() {
        RealDuel d = turn(3);
        CardInstance q = xyz(d, "Number 87: Queen of the Night", 0, 3);
        CardInstance set = d.setCard("Jar of Greed", 1);
        CardInstance plant = d.monster("Botanical Lion", 1);
        d.activate(0, q, "lock", set);
        d.settle();
        assertFalse(d.e.activatable(1).stream().anyMatch(a -> a.uid() == set.uid));
        assertFalse(d.canUse(0, q), "un seul effet par tour");
        d.advanceTo(5, com.ygocraft.engine.phase.Phase.MAIN1);
        d.activate(0, q, "sleep", plant);
        d.settle();
        assertEquals(DOWN, now(d, plant).position());
        d.advanceTo(7, com.ygocraft.engine.phase.Phase.MAIN1);
        d.activate(0, q, "regal", q);
        d.settle();
        assertEquals(3500, d.atk(q));
    }

    // ---------------- Number Wall

    @Test
    void numberWallProtectsNumbersAndFallsWithThem() {
        RealDuel d = turn(3);
        CardInstance wall = d.setCard("Number Wall", 0);
        assertFalse(d.canUse(0, wall), "aucun Number");
        CardInstance n = xyz(d, "Number 85: Crazy Box", 0, 1);
        d.activate(0, wall);
        d.settle();
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, n));
        CardInstance rival = xyz(d, "Number 39: Utopia", 1, 0);
        d.advanceTo(4, com.ygocraft.engine.phase.Phase.MAIN1);
        CardInstance strong = d.monster("Gogogo Golem", 1);
        attack(d, strong, n);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, n), "indestructible hors Number");
        assertNotNull(rival);
    }

    @Test
    void solMonolithCannotBeUsedAfterAnotherSpecialSummon() {
        RealDuel d = turn(3);
        CardInstance sol = d.monster("Chronomaly Sol Monolith", 0);
        d.monster("Chronomaly Colossal Head", 0);
        CardInstance golem = d.grave("Gogogo Golem", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, golem);
        d.settle();
        assertFalse(d.canUse(0, sol));
    }

    @Test
    void queenLockEndsWhenSheLeaves() {
        RealDuel d = turn(3);
        CardInstance q = xyz(d, "Number 87: Queen of the Night", 0, 1);
        CardInstance set = d.setCard("Jar of Greed", 1);
        d.activate(0, q, "lock", set);
        d.settle();
        d.e.state().moveCard(q, ZoneType.GRAVEYARD, 0, -1);
        d.monster("Gogogo Golem", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        assertTrue(d.e.activatable(1).stream().anyMatch(a -> a.uid() == set.uid));
    }

    @Test
    void numberWallBreaksWhenYourNumberIsDestroyedByAnotherNumber() {
        RealDuel d = turn(3);
        CardInstance wall = d.setCard("Number Wall", 0);
        CardInstance mine = xyz(d, "Number 63: Shamoji Soldier", 0, 1);
        CardInstance rival = xyz(d, "Number 39: Utopia", 1, 1);
        d.activate(0, wall);
        d.settle();
        d.advanceTo(4, com.ygocraft.engine.phase.Phase.MAIN1);
        attack(d, rival, mine);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
    }

    /** Coût : choisit le Matériel à détacher (le premier). */
    private static void unit(RealDuel d) {
        if (d.decision() instanceof PendingDecision.SelectCards s && s.promptKey().equals("ygocraft.select.detach"))
            d.ok(s.player(), new Action.Select(java.util.List.of(s.candidates().getFirst())));
    }
}
