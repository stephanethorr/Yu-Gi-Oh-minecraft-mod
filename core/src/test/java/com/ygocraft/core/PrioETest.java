package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.OrcsEKit.units;
import static com.ygocraft.core.OrcsEKit.xyz;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot E : Primal Origin (+ Number 72 de YZ05). */
class PrioETest {
    private static int lp(RealDuel d, int p) { return d.e.state().player(p).lifePoints(); }

    private static long tokens(RealDuel d, int p) { return d.e.state().player(p).monsters().stream().filter(CardInstance::isToken).count(); }

    // ---------------- Number 103 / C103

    @Test
    void ragnazeroDestroysAnAlteredAttackPositionMonsterAndDraws() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance z = xyz(d, "Number 103: Ragnazero", 0, 2);
        CardInstance plain = d.monster("Beaver Warrior", 1);
        assertTrue(d.offer(0, z, null).isEmpty(), "rien d'altéré : pas proposé");
        CardInstance buffed = d.monster("Gogogo Golem", 1);
        d.equip("Axe of Despair", 0, buffed);
        d.activate(0, z, buffed);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, buffed));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, plain));
        assertEquals(1, d.e.state().player(0).hand().size(), "piochée");
    }

    @Test
    void ragnafinityDamagesTheDifferenceThenBanishes() {
        RealDuel d = turn(3);
        CardInstance f = xyz(d, "Number C103: Ragnafinity", 0, 3);
        CardInstance buffed = d.monster("Gogogo Golem", 1);
        d.equip("Axe of Despair", 0, buffed);
        d.activate(0, f, buffed);
        d.settle();
        assertEquals(7000, lp(d, 1), "Axe of Despair : +1000");
        assertEquals(ZoneType.BANISHED, zone(d, buffed));
    }

    @Test
    void ragnafinityRevivesOnlyWithRagnazeroAndMaterials() {
        RealDuel d = turn(3);
        CardInstance f = xyz(d, "Number C103: Ragnafinity", 1, 1);
        d.grave("Number 103: Ragnazero", 1);
        d.activate(0, d.hand("Raigeki", 0));
        d.toTrigger(f);
        fire(d, f);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, f));
    }

    @Test
    void ragnafinityStaysDeadWithoutRagnazero() {
        RealDuel d = turn(3);
        CardInstance f = xyz(d, "Number C103: Ragnafinity", 1, 1);
        d.activate(0, d.hand("Raigeki", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, f));
    }

    // ---------------- Number C102

    @Test
    void seraphDetachesTwoInsteadAndBurnsWhenTheLastLeaves() {
        RealDuel d = turn(3);
        CardInstance s = xyz(d, "Number C102: Archfiend Seraph", 1, 2);
        d.activate(0, d.hand("Raigeki", 0));
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(1, q.player(), "question à son contrôleur");
        d.ok(1, new Action.Select(java.util.List.of(q.candidates().getFirst())));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s));
        assertEquals(0, units(d, s));
        assertEquals(6500, lp(d, 0), "1500 à son adversaire");
    }

    @Test
    void seraphMayDeclineAndCannotWithOneMaterial() {
        RealDuel d = turn(3);
        CardInstance s = xyz(d, "Number C102: Archfiend Seraph", 1, 1);
        d.activate(0, d.hand("Raigeki", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, s), "un seul Matériel : détruit");
        assertEquals(8000, lp(d, 0));
    }

    @Test
    void seraphAsksForBothMaterialsInBattle() {
        RealDuel d = turn(3);
        emptyHand(d, 1);
        CardInstance s = xyz(d, "Number C102: Archfiend Seraph", 1, 4);
        CardInstance big = d.monster("Gogogo Golem", 0);
        d.equip("Axe of Despair", 0, big);
        d.equip("Axe of Despair", 0, big);
        attack(d, big, s);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(1, q.player());
        d.ok(1, new Action.Select(java.util.List.of(q.candidates().get(0))));
        d.passAll();
        var q2 = (PendingDecision.SelectCards) d.decision();
        assertEquals(1, q2.min());
        assertEquals(3, q2.candidates().size());
        d.ok(1, new Action.Select(java.util.List.of(q2.candidates().get(2))));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s));
        assertEquals(2, units(d, s));
    }

    @Test
    void seraphZeroesAndNegatesOnlyWithStarSeraphSentry() {
        RealDuel d = turn(3);
        CardInstance s = xyz(d, "Number C102: Archfiend Seraph", 0, 2, "Beaver Warrior", "Number 102: Star Seraph Sentry");
        CardInstance foe = d.monster("Gogogo Golem", 1);
        d.activate(0, s, foe);
        d.settle();
        assertEquals(0, d.atk(foe));
        RealDuel d2 = turn(3);
        CardInstance s2 = xyz(d2, "Number C102: Archfiend Seraph", 0, 2);
        d2.monster("Gogogo Golem", 1);
        assertTrue(d2.offer(0, s2, null).isEmpty());
    }

    // ---------------- Number 80 / C80

    @Test
    void rhapsodyEquipsItselfAndBanishesTwiceAPerTurn() {
        RealDuel d = turn(3);
        CardInstance r = xyz(d, "Number 80: Rhapsody in Berserk", 0, 2);
        CardInstance a = d.grave("Raigeki", 1), b = d.grave("Beaver Warrior", 1), c = d.grave("Pot of Greed", 1);
        d.activate(0, r, a);
        d.settle();
        d.activate(0, r, b);
        d.settle();
        assertTrue(d.offer(0, r, null).stream().allMatch(o -> !o.effectKey().startsWith("eat")), "2 fois par tour");
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, c));
        CardInstance host = xyz(d, "Number 39: Utopia", 0, 0);
        d.activate(0, r, "equip", host);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, r));
        assertEquals(3700, d.atk(host), "2500 + 1200");
    }

    @Test
    void requiemEquipsDiesInPlaceAndBanishes() {
        RealDuel d = turn(3);
        CardInstance r = xyz(d, "Number C80: Requiem in Berserk", 0, 2, "Beaver Warrior", "Number 80: Rhapsody in Berserk");
        CardInstance host = xyz(d, "Number 39: Utopia", 0, 1);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.activate(0, r, "requiem", foe);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        d.activate(0, r, "equip", host);
        d.settle();
        assertEquals(4500, d.atk(host));
    }

    @Test
    void requiemTakesTheDestructionForItsHost() {
        RealDuel d = turn(3);
        CardInstance r = xyz(d, "Number C80: Requiem in Berserk", 1, 0);
        CardInstance host = xyz(d, "Number 39: Utopia", 1, 0);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, r, "equip", host);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, r));
        d.activate(1, d.hand("Dark Hole", 1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, host));
        assertEquals(ZoneType.GRAVEYARD, zone(d, r));
    }

    // ---------------- Number 43 / C43

    @Test
    void manipulatorEquipsANumberAndGainsAtkWhenHealed() {
        RealDuel d = turn(3);
        emptyHand(d, 1);
        CardInstance m = xyz(d, "Number 43: Manipulator of Souls", 0, 3);
        CardInstance n = d.grave("Number 39: Utopia", 0);
        d.activate(0, m, n);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, n));
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m), "indestructible équipé d'un Number");
        CardInstance heal = d.hand("Dian Keto the Cure Master", 0);
        d.activate(0, heal);
        d.toTrigger(m);
        fire(d, m);
        d.settle();
        assertEquals(1000, d.atk(m));
        assertEquals(7000, lp(d, 1));
    }

    @Test
    void highManipulatorSummonsATokenAndTokensAttackTwice() {
        RealDuel d = turn(3);
        emptyHand(d, 1);
        CardInstance m = xyz(d, "Number C43: High Manipulator of Chaos", 0, 2, "Beaver Warrior", "Number 43: Manipulator of Souls");
        d.activate(0, m);
        d.settle();
        CardInstance t = d.e.state().player(0).monsters().stream().filter(CardInstance::isToken).findFirst().orElseThrow();
        assertEquals(4000, d.atk(t));
        attack(d, t, null);
        d.settle();
        d.ok(0, new Action.DeclareAttack(t.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertTrue(lp(d, 1) <= 0);
    }

    // ---------------- Rank-Up-Magic The Seventh One

    @Test
    void seventhOneMustBeDrawnRevealedAndUsedAtTheStartOfMainPhase1() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        CardInstance x = extra(d, "Number 101: Silent Honor ARK", 0), c = extra(d, "Number C101: Silent Honor DARK", 0);
        CardInstance magic = d.hand("Rank-Up-Magic - The Seventh One", 0);
        d.e.state().moveCard(magic, ZoneType.DECK, 0, 0);
        magic = d.e.state().player(0).deck().getFirst();
        final CardInstance drawn = magic;
        d.toTrigger(drawn);
        fire(d, drawn);
        d.passAll();
        assertNotEquals(0L, d.e.viewFor(1).cards().stream().filter(v -> v.uid() == drawn.uid).findFirst().orElseThrow().cardId(), "révélée à l'adversaire");
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, drawn);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
        assertEquals(ZoneType.OVERLAY, zone(d, x));
    }

    @Test
    void seventhOneInHandOtherwiseIsDead() {
        RealDuel d = turn(3);
        extra(d, "Number 101: Silent Honor ARK", 0);
        extra(d, "Number C101: Silent Honor DARK", 0);
        CardInstance magic = d.hand("Rank-Up-Magic - The Seventh One", 0);
        assertTrue(d.offer(0, magic, null).isEmpty());
    }

    // ---------------- Don Thousand's Throne

    @Test
    void throneNegatesAnAttackOnANumberAndRanksItUp() {
        RealDuel d = turn(4);
        CardInstance base = xyz(d, "Number 101: Silent Honor ARK", 0, 2);
        CardInstance up = extra(d, "Number C101: Silent Honor DARK", 0);
        CardInstance throne = d.setCard("Don Thousand's Throne", 0);
        throne.setFaceUp(true);
        CardInstance big = d.monster("Gogogo Golem", 1);
        attack(d, big, base);
        d.untilOffered(0, throne);
        d.activate(0, throne, "rank_up_c");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, throne));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, up));
        assertEquals(3, units(d, up));
        assertEquals(8000, lp(d, 0));
    }

    @Test
    void throneHealsForEachBattleDamageAtTheOpponentsEndPhase() {
        RealDuel d = turn(4);
        emptyHand(d, 0);
        CardInstance throne = d.setCard("Don Thousand's Throne", 0);
        throne.setFaceUp(true);
        CardInstance a = d.monster("Beaver Warrior", 1), b = d.monster("Gogogo Golem", 1);
        attack(d, a, null);
        d.settle();
        d.ok(1, new Action.DeclareAttack(b.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(8000 - 1200 - 1800 + 1000, lp(d, 0));
    }

    // ---------------- Xyz Universe

    @Test
    void universeSendsTwoXyzAndAttachesItself() {
        RealDuel d = turn(3);
        CardInstance a = xyz(d, "Number 17: Leviathan Dragon", 0, 0), b = xyz(d, "Number 17: Leviathan Dragon", 1, 0);
        CardInstance x = extra(d, "Constellar Pleiades", 0);             // Rang 5 = 3 + 3 - 1
        CardInstance trap = d.setCard("Xyz Universe", 0);
        d.activate(0, trap, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
        assertEquals(ZoneType.OVERLAY, zone(d, trap));
        d.ok(0, new Action.NextPhase());
    }

    // ---------------- Number 48

    @Test
    void shadowLichCreatesAPhantomAndHidesBehindIt() {
        RealDuel d = turn(4);
        emptyHand(d, 0);
        CardInstance l = xyz(d, "Number 48: Shadow Lich", 0, 2);
        d.ok(1, new Action.NextPhase());
        d.windowFor(0);
        d.activate(0, l);
        d.settle();
        assertEquals(1, tokens(d, 0));
        assertEquals(2300, d.atk(l));
        CardInstance atk = d.monster("Gogogo Golem", 1);
        for (int i = 0; i < 6 && d.e.state().phase() != Phase.BATTLE; i++) d.ok(1, new Action.NextPhase());
        assertFalse(d.submit(1, new Action.DeclareAttack(atk.uid, l.uid)).accepted(), "protégé par son Jeton");
    }

    @Test
    void shadowLichIsSilentOnItsOwnTurn() {
        RealDuel d = turn(3);
        CardInstance l = xyz(d, "Number 48: Shadow Lich", 0, 2);
        assertTrue(d.offer(0, l, null).isEmpty());
    }

    // ---------------- Number 72

    @Test
    void shogiRookDestroysAMonsterAndASetCardThenHalvesBattleDamage() {
        RealDuel d = turn(3);
        emptyHand(d, 1);
        CardInstance r = xyz(d, "Number 72: Shogi Rook", 0, 2);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        CardInstance set = d.setCard("Jar of Greed", 1);
        d.activate(0, r, foe, set);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertEquals(0, units(d, r));
        attack(d, r, null);
        d.settle();
        assertEquals(8000 - 1250, lp(d, 1));
    }

    @Test
    void shogiRookNeedsBothKindsOfTarget() {
        RealDuel d = turn(3);
        CardInstance r = xyz(d, "Number 72: Shogi Rook", 0, 2);
        d.monster("Beaver Warrior", 1);
        assertTrue(d.offer(0, r, null).isEmpty());
    }

    // ---------------- cas limites

    @Test
    void rhapsodyGoesToTheGraveyardIfItsHostIsFlippedDownInResponse() {
        RealDuel d = turn(3);
        CardInstance r = xyz(d, "Number 80: Rhapsody in Berserk", 0, 2);
        CardInstance host = xyz(d, "Number 39: Utopia", 0, 0);
        CardInstance book = d.setCard("Book of Moon", 1);
        d.activate(0, r, "equip", host);
        d.windowFor(1);
        d.activate(1, book, host);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, r));
    }

    @Test
    void shogiRookStillDestroysTheMonsterWhenTheSetCardLeavesFirst() {
        RealDuel d = turn(3);
        CardInstance r = xyz(d, "Number 72: Shogi Rook", 0, 2);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        CardInstance jar = d.setCard("Jar of Greed", 1);
        d.activate(0, r, foe, jar);
        var detach = (PendingDecision.SelectCards) d.decision();
        d.ok(0, new Action.Select(detach.candidates()));
        d.windowFor(1);
        d.activate(1, jar);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        attack(d, r, null);
        d.settle();
        assertEquals(8000 - 1250, lp(d, 1));
    }

    @Test
    void manipulatorWithoutAnEquippedNumberIsDestroyable() {
        RealDuel d = turn(3);
        CardInstance m = xyz(d, "Number 43: Manipulator of Souls", 0, 3);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, m));
    }

    @Test
    void conditionalEffectsStayClosedWithoutTheirMaterial() {
        RealDuel d = turn(3);
        CardInstance high = xyz(d, "Number C43: High Manipulator of Chaos", 0, 2);
        CardInstance requiem = xyz(d, "Number C80: Requiem in Berserk", 0, 2);
        d.monster("Beaver Warrior", 1);
        assertTrue(d.offer(0, high, null).isEmpty());
        assertTrue(d.offer(0, requiem, "requiem").isEmpty());
    }

    @Test
    void universeStopsAllDamageToTheOpponent() {
        RealDuel d = turn(3);
        CardInstance a = xyz(d, "Number 17: Leviathan Dragon", 0, 0), b = xyz(d, "Number 17: Leviathan Dragon", 1, 0);
        extra(d, "Constellar Pleiades", 0);
        CardInstance attacker = d.monster("Summoned Skull", 0);
        CardInstance trap = d.setCard("Xyz Universe", 0);
        d.activate(0, trap, a, b);
        d.settle();
        attack(d, attacker, null);
        d.settle();
        assertEquals(8000, lp(d, 1));
    }

    @Test
    void onlyOneThroneMayBeControlled() {
        RealDuel d = turn(3);
        CardInstance first = d.hand("Don Thousand's Throne", 0), second = d.hand("Don Thousand's Throne", 0);
        d.activate(0, first);
        d.settle();
        assertTrue(d.offer(0, second, null).isEmpty());
    }

    @Test
    void decliningToRevealTheSeventhOneLeavesItDead() {
        RealDuel d = turn(2);
        extra(d, "Number 101: Silent Honor ARK", 0);
        extra(d, "Number C101: Silent Honor DARK", 0);
        CardInstance magic = d.hand("Rank-Up-Magic - The Seventh One", 0);
        d.e.state().moveCard(magic, ZoneType.DECK, 0, 0);
        CardInstance drawn = d.e.state().player(0).deck().getFirst();
        d.advanceTo(3, Phase.MAIN1);                      // déclencheur optionnel refusé
        assertTrue(d.offer(0, drawn, null).isEmpty());
    }
}
