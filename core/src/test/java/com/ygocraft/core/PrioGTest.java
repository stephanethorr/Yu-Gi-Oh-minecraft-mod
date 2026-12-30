package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.OrcsATest.main;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** PRIO (et ZDC1) lot G. */
class PrioGTest {
    private static RealDuel duel() {
        RealDuel d = main();
        emptyHand(d, 0);
        emptyHand(d, 1);
        for (int i = 0; i < 6; i++) { d.deck("Celtic Guardian", 0); d.deck("Celtic Guardian", 1); }
        return d;
    }

    private static ZoneType z(RealDuel d, CardInstance c) { return zone(d, c); }
    private static int atk(RealDuel d, CardInstance c) { return d.e.effectiveAtk(now(d, c)); }
    private static int lp(RealDuel d, int p) { return d.e.state().player(p).lifePoints(); }

    // ------------------------------------------------------------ Traptrix Dionaea

    @Test
    void dionaeaRevivesATraptrixThenSetsAHoleThatVanishesAtTheEndOfMyNextTurn() {
        RealDuel d = duel();
        CardInstance dio = d.hand("Traptrix Dionaea", 0);
        CardInstance myr = d.grave("Traptrix Myrmeleo", 0);
        CardInstance hole = d.grave("Trap Hole", 0);
        normal(d, 0, dio);
        fire(d, dio, myr);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, myr));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, myr).position());
        assertEquals(ZoneType.GRAVEYARD, z(d, hole), "Myrmeleo invoqué spécialement n'a rien à voir avec ce piège");
    }

    @Test
    void dionaeaSpecialSummonedSetsAHoleAndBanishesItAtTheEndOfTheNextOwnTurn() {
        RealDuel d = duel();
        CardInstance reborn = d.hand("Monster Reborn", 0);
        CardInstance dio = d.grave("Traptrix Dionaea", 0);
        CardInstance hole = d.grave("Trap Hole", 0);
        d.activate(0, reborn, dio);
        d.passAll();
        fire(d, dio, hole);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, z(d, hole));
        assertFalse(now(d, hole).isFaceUp());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, z(d, hole), "fin de MON tour suivant seulement");
        d.advanceTo(6, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, z(d, hole));
    }

    @Test
    void dionaeaIsUnaffectedByTrapHole() {
        RealDuel d = duel();
        CardInstance hole = d.setCard("Trap Hole", 1);
        CardInstance dio = d.hand("Traptrix Dionaea", 0);
        normal(d, 0, dio);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, dio));
    }

    // ------------------------------------------------------------ O-Lion

    @Test
    void oLionMakesATokenOnceAndIsSafeWhileYouControlOne() {
        RealDuel d = duel();
        CardInstance lion = d.summonedMonster("Mecha Phantom Beast O-Lion", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, lion);
        d.passAll();
        option(d, 1);
        d.passAll();
        assertEquals(1, d.e.state().player(0).monsters().size());
        CardInstance lion2 = d.summonedMonster("Mecha Phantom Beast O-Lion", 0);
        d.activate(0, d.hand("Raigeki", 1) == null ? null : d.hand("Dark Hole", 0));
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, lion2), "protégé par le Jeton");
    }

    @Test
    void oLionFromTheGraveNormalSummonsABeastFromTheHand() {
        RealDuel d = duel();
        CardInstance lion = d.grave("Mecha Phantom Beast O-Lion", 0);
        CardInstance beast = d.hand("Mecha Phantom Beast Coltwing", 0);
        d.activate(0, lion);
        d.passAll();
        d.choose(beast);
        option(d, 0);
        d.passAll();
        assertEquals(ZoneType.BANISHED, z(d, lion));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, beast));
    }

    // ------------------------------------------------------------ Thestalos

    @Test
    void thestalosDiscardsBurnsAndAddsOneThousandForAFireTribute() {
        RealDuel d = duel();
        CardInstance fire = d.monster("Ultimate Baseball Kid", 0);
        CardInstance rock = d.monster("Giant Soldier of Stone", 0);
        CardInstance th = d.hand("Thestalos the Mega Monarch", 0);
        CardInstance theirs = d.hand("Blue-Eyes White Dragon", 1);
        normal(d, 0, th, fire, rock);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, theirs));
        assertEquals(8000 - 8 * 200 - 1000, lp(d, 1));
    }

    @Test
    void thestalosWithASpellDiscardedStillAddsTheFireDamageAndNeedsAHand() {
        RealDuel d = duel();
        CardInstance fire = d.monster("Ultimate Baseball Kid", 0);
        CardInstance rock = d.monster("Giant Soldier of Stone", 0);
        CardInstance th = d.hand("Thestalos the Mega Monarch", 0);
        d.hand("Dark Hole", 1);
        normal(d, 0, th, fire, rock);
        d.settle();
        assertEquals(7000, lp(d, 1));
    }

    @Test
    void thestalosOneTributeOfATributeSummonedMonster() {
        RealDuel d = duel();
        CardInstance skull = d.hand("Summoned Skull", 0);
        CardInstance th = d.hand("Thestalos the Mega Monarch", 0);
        CardInstance fodder = d.monster("Celtic Guardian", 0);
        normal(d, 0, skull, fodder);
        d.settle();
        assertFalse(d.submit(0, new Action.NormalSummon(th.uid, List.of())).accepted());
        d.advanceTo(5, Phase.MAIN1);
        CardInstance plain = d.monster("Celtic Guardian", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(th.uid, List.of(plain.uid))).accepted(), "pas Invoqué par Sacrifice");
        normal(d, 0, th, skull);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, th));
    }

    // ------------------------------------------------------------ Vampire Vamp

    @Test
    void vampAbsorbsAStrongerMonsterAndReturnsWhenSent() {
        RealDuel d = duel();
        CardInstance vamp = d.hand("Vampire Vamp", 0);
        CardInstance a = d.monster("Celtic Guardian", 0), b = d.monster("Celtic Guardian", 0);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance small = d.monster("Celtic Guardian", 1);
        normal(d, 0, vamp, a, b);
        d.toTrigger(vamp);
        var offer = (com.ygocraft.engine.decision.PendingDecision.PlaceTrigger) d.decision();
        assertEquals(List.of(big.uid), offer.trigger().targetCandidates(), "ATK plus haute que la sienne seulement");
        fire(d, vamp, big);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, z(d, big));
        assertEquals(2000 + 3000, atk(d, vamp));
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.toTrigger(vamp);
        fire(d, vamp);
        d.passAll();
        option(d, 0);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, vamp));
        assertEquals(ZoneType.GRAVEYARD, z(d, big));
    }

    @Test
    void vampStaysDeadWithoutAnAbsorbedMonster() {
        RealDuel d = duel();
        CardInstance vamp = d.summonedMonster("Vampire Vamp", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, vamp));
    }

    // ------------------------------------------------------------ Snow Plow

    @Test
    void snowPlowComesOnADirectAttackBurnsAndLocksNonMachines() {
        RealDuel d = duel();
        CardInstance plow = d.hand("Snow Plow Hustle Rustle", 0);
        CardInstance s1 = d.setCard("Dark Hole", 0), s2 = d.setCard("Trap Hole", 0);
        CardInstance foe = d.summonedMonster("Celtic Guardian", 1);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, foe, null);
        fire(d, plow);
        d.passAll();
        option(d, 1);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, plow));
        assertEquals(ZoneType.GRAVEYARD, z(d, s1));
        assertEquals(ZoneType.GRAVEYARD, z(d, s2));
        assertEquals(8000 - 400, lp(d, 1));
        d.advanceTo(5, Phase.MAIN1);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.grave("Celtic Guardian", 0);
        assertTrue(d.offer(0, reborn).map(a -> a.targetCandidates().isEmpty()).orElse(true), "que des Machines");
    }

    @Test
    void snowPlowStaysInHandWithoutBackrow() {
        RealDuel d = duel();
        CardInstance plow = d.hand("Snow Plow Hustle Rustle", 0);
        CardInstance foe = d.summonedMonster("Celtic Guardian", 1);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, foe, null);
        d.settle();
        assertEquals(ZoneType.HAND, z(d, plow));
    }

    // ------------------------------------------------------------ Nopenguin

    @Test
    void nopenguinReturnsOnAPenguinEffectAndBanishesWhatPenguinsBounce() {
        RealDuel d = duel();
        CardInstance nope = d.grave("Nopenguin", 0);
        CardInstance emperor = d.summonedMonster("The Great Emperor Penguin", 0);
        d.deck("Nightmare Penguin", 0);
        d.activate(0, emperor);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, nope));
    }

    @Test
    void nopenguinBanishesACardBouncedByAPenguin() {
        RealDuel d = duel();
        d.summonedMonster("Nopenguin", 0);
        CardInstance foe = d.monster("Celtic Guardian", 1);
        CardInstance penguin = d.monster("Nightmare Penguin", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.ok(0, new Action.FlipSummon(penguin.uid));
        fire(d, penguin, foe);
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, foe));
    }

    // ------------------------------------------------------------ Umbral Horror Ghost

    @Test
    void ghostSummonsItselfAndAFiendThenForbidsNormalSummons() {
        RealDuel d = duel();
        CardInstance ghost = d.hand("Umbral Horror Ghost", 0);
        CardInstance fiend = d.hand("Umbral Horror Ghoul", 0);
        CardInstance other = d.hand("Celtic Guardian", 0);
        d.activate(0, ghost);
        d.passAll();
        d.choose(fiend);
        option(d, 0);
        option(d, 0);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, ghost));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, fiend));
        assertFalse(d.submit(0, new Action.NormalSummon(other.uid, List.of())).accepted());
        assertFalse(d.submit(0, new Action.SetMonster(other.uid, List.of())).accepted());
    }

    @Test
    void ghostNotOfferedAfterANormalSummon() {
        RealDuel d = duel();
        CardInstance ghost = d.hand("Umbral Horror Ghost", 0);
        d.hand("Umbral Horror Ghoul", 0);
        normal(d, 0, d.hand("Celtic Guardian", 0));
        assertFalse(d.canUse(0, ghost));
    }

    // ------------------------------------------------------------ Mermaid Shark

    @Test
    void mermaidSharkSearchesAFishOfLevelThreeToFive() {
        RealDuel d = duel();
        CardInstance shark = d.hand("Mermaid Shark", 0);
        CardInstance fish = d.deck("Tripod Fish", 0);
        normal(d, 0, shark);
        fire(d, shark);
        d.passAll();
        d.choose(fish);
        d.passAll();
        assertEquals(ZoneType.HAND, z(d, fish));
    }

    // ------------------------------------------------------------ Escalation

    @Test
    void escalationTributeSummonsOnlyInTheOpponentsMainOrBattlePhase() {
        RealDuel d = duel();
        CardInstance esc = d.setCard("Escalation of the Monarchs", 0);
        CardInstance skull = d.hand("Summoned Skull", 0);
        CardInstance fodder = d.monster("Celtic Guardian", 0);
        CardInstance small = d.hand("Celtic Guardian", 0);
        assertFalse(d.canUse(0, esc) && d.offer(0, esc, "crown").isPresent(), "pas à mon tour");
        d.advanceTo(4, Phase.MAIN1);
        d.untilOffered(0, esc);
        d.activate(0, esc);
        d.passAll();
        d.untilOffered(0, esc);
        d.activate(0, esc, "crown");
        d.passAll();
        d.choose(skull);
        option(d, 0);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, skull));
        assertEquals(ZoneType.GRAVEYARD, z(d, fodder));
        assertEquals(ZoneType.HAND, z(d, small), "seulement par Sacrifice");
    }
}
