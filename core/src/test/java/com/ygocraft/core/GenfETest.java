package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Generation Force, lot E (+ Court of Justice). */
class GenfETest {
    private static final String BIG = "The Great Emperor Penguin";

    @Test
    void emperorPenguinTributesItselfForTwoPenguinsButNeverItself() {
        RealDuel d = turn(1);
        CardInstance e = d.monster(BIG, 0);
        d.deck(BIG, 0);
        assertFalse(d.canUse(0, e), "l'autre Empereur seul ne compte pas");
        CardInstance a = d.deck("Penguin Soldier", 0), b = d.deck("Nightmare Penguin", 0);
        d.activate(0, e);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, e));
        assertNotNull(d.onField(0, "Penguin Soldier"));
        assertNotNull(d.onField(0, "Nightmare Penguin"));
    }

    @Test
    void aeroSharkBurnsPerBanishedMonster() {
        RealDuel d = turn(1);
        CardInstance x = extra(d, "Submersible Carrier Aero Shark", 0);
        procedure(d, 0, x, d.monster("Mad Lobster", 0), d.monster("Mad Lobster", 0));
        d.settle();
        assertFalse(d.canUse(0, now(d, x)), "aucun monstre banni");
        d.banished("Mad Lobster", 0);
        d.banished("Mad Lobster", 0);
        d.banished("Mad Lobster", 1);
        int lp = d.lp(1);
        d.activate(0, now(d, x));
        d.settle();
        assertEquals(lp - 200, d.lp(1));
        assertEquals(1, now(d, x).overlayUnits().size());
        assertFalse(d.canUse(0, now(d, x)), "une fois par tour");
    }

    @Test
    void leviairReturnsABanishedMonsterOfEitherPlayer() {
        RealDuel d = turn(1);
        CardInstance x = extra(d, "Leviair the Sea Dragon", 0);
        procedure(d, 0, x, d.monster("Mad Lobster", 0), d.monster("Mad Lobster", 0));
        d.settle();
        CardInstance theirs = d.banished("Mad Lobster", 1);
        d.banished("Great White", 0);
        CardInstance big = d.banished(BIG, 0);
        assertFalse(d.offer(0, now(d, x)).orElseThrow().targetCandidates().contains(big.uid), "Niveau 4 ou moins");
        d.activate(0, now(d, x), theirs);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, theirs));
        assertEquals(0, now(d, theirs).controller());
    }

    @Test
    void aquaJetAndSurface() {
        RealDuel d = turn(1);
        CardInstance fish = d.monster("Great White", 0), beast = d.monster("Beaver Warrior", 0);
        CardInstance jet = d.hand("Aqua Jet", 0);
        assertFalse(d.offer(0, jet).orElseThrow().targetCandidates().contains(beast.uid));
        d.activate(0, jet, fish);
        d.settle();
        assertEquals(1600 + 1000, d.atk(fish));
        CardInstance lob = d.grave("Mad Lobster", 0), four = d.grave("Great White", 0), surface = d.hand("Surface", 0);
        assertFalse(d.offer(0, surface).orElseThrow().targetCandidates().contains(four.uid));
        d.activate(0, surface, lob);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, lob).position());
    }

    @Test
    void fishAndKicksNeedsThreeBanishedSeaMonsters() {
        RealDuel d = turn(1);
        CardInstance target = d.monster("Beaver Warrior", 1), kicks = d.hand("Fish and Kicks", 0);
        d.banished("Mad Lobster", 0);
        d.banished("Great White", 0);
        d.banished("Beaver Warrior", 0);
        assertFalse(d.canUse(0, kicks));
        d.banished("Takriminos", 0);
        d.activate(0, kicks, target);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, target));
    }

    @Test
    void poseidonWaveNegatesAndBurns() {
        RealDuel d = turn(2);
        CardInstance wave = d.setCard("Poseidon Wave", 0);
        d.monster("Mad Lobster", 0);
        CardInstance white = d.monster("Great White", 0);
        CardInstance attacker = d.monster("Beaver Warrior", 1);
        int lp = d.lp(1);
        attack(d, attacker, white);
        d.windowFor(0);
        d.activate(0, wave, attacker);
        d.settle();
        assertEquals(lp - 1600, d.lp(1));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void ohFishShufflesACostAndNegatesAMonsterEffect() {
        RealDuel d = turn(1);
        CardInstance trap = d.setCard("Oh F!sh!", 1);
        CardInstance x = extra(d, "Submersible Carrier Aero Shark", 0);
        procedure(d, 0, x, d.monster("Mad Lobster", 0), d.monster("Mad Lobster", 0));
        d.settle();
        d.banished("Mad Lobster", 0);
        CardInstance cost = d.banished("Great White", 1);
        int lp = d.lp(1);
        d.activate(0, now(d, x));
        pick(d, now(d, x).overlayUnits().get(0));
        d.windowFor(1);
        d.activate(1, trap);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, cost);
        d.settle();
        assertEquals(lp, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, x));
        assertTrue(d.e.state().player(1).banished().isEmpty());
    }

    @Test
    void seaLancerEquipsBanishedFishGainsAtkAndSacrificesThem() {
        RealDuel d = turn(1);
        CardInstance lancer = d.monster("Sea Lancer", 0);
        assertFalse(d.canUse(0, lancer));
        CardInstance a = d.banished("Great White", 0), b = d.banished("Mad Lobster", 0);
        d.activate(0, lancer, a, b);
        d.settle();
        assertEquals(2300, d.atk(lancer));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, a));
        d.banished("Takriminos", 0);
        assertFalse(d.canUse(0, lancer), "une seule fois tant qu'il est face recto");
        d.e.state().moveCard(d.hand("Dark Hole", 0), ZoneType.HAND, 0, -1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertInstanceOf(PendingDecision.SelectCards.class, d.decision(), "« you can » : le joueur choisit");
        pick(d, a);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lancer), "un équipement part à sa place");
    }

    @Test
    void fishAndSwapsDiscardsAndReturnsTwo() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance swaps = d.hand("Fish and Swaps", 0);
        CardInstance a = d.banished("Great White", 0), b = d.banished("Mad Lobster", 0);
        assertFalse(d.canUse(0, swaps), "rien à défausser");
        CardInstance fodder = d.hand("Beaver Warrior", 0);
        d.activate(0, swaps, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
    }

    @Test
    void millaLooksAtASetCardAndNoSpellTrapCanAnswer() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance set = d.setCard("Mirror Force", 1), dust = d.setCard("Dust Tornado", 1);
        d.setCard("Dust Tornado", 0);
        CardInstance milla = d.hand("Milla the Temporal Magician", 0);
        normal(d, 0, milla);
        d.toTrigger(milla);
        fire(d, milla, set);
        assertTrue(d.offer(1, dust).isEmpty(), "l'adversaire ne peut pas répondre avec une Magie/un Piège");
        d.settle();
    }

    @Test
    void skullKrakenDestroysAFaceUpSpellAndFlipsItsPosition() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance spell = field(d, "Messenger of Peace", 1);
        CardInstance kraken = d.hand("Skull Kraken", 0);
        normal(d, 0, kraken);
        fire(d, kraken, spell);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, spell));
        d.activate(0, now(d, kraken));
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, kraken).position());
        assertFalse(d.canUse(0, now(d, kraken)));
    }

    @Test
    void resonanceDeviceCopiesALevel() {
        RealDuel d = turn(1);
        CardInstance a = d.monster("Mad Lobster", 0), b = d.monster("Water Magician", 0), c = d.monster("Great White", 0);
        CardInstance device = d.hand("Resonance Device", 0);
        assertFalse(d.submit(0, new Action.Activate(device.uid, "activate", java.util.List.of(a.uid, c.uid))).accepted(), "Types différents");
        d.activate(0, device, a, b);
        d.passAll();
        pick(d, a);
        d.settle();
        assertEquals(4, d.e.effectiveLevel(now(d, a)));
        d.endTurn();
        assertEquals(3, d.e.effectiveLevel(now(d, a)));
    }

    @Test
    void brightFutureReturnsTwoPsychicsAndDraws() {
        RealDuel d = turn(1);
        CardInstance future = d.setCard("Bright Future", 0);
        CardInstance a = d.banished("Krebons", 0), b = d.banished("Krebons", 0);
        int hand = d.handSize(0);
        d.activate(0, future, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void gravelstormBouncesOneOnEachSide() {
        RealDuel d = turn(1);
        CardInstance storm = d.setCard("Gravelstorm", 0), mine = d.setCard("Mirror Force", 0), theirs = d.setCard("Trap Hole", 1);
        d.activate(0, storm, mine, theirs);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, mine));
        assertEquals(ZoneType.HAND, zone(d, theirs));
    }

    @Test
    void courtOfJusticeNeedsALevelOneFairy() {
        RealDuel d = turn(1);
        CardInstance court = field(d, "Court of Justice", 0);
        CardInstance angel = d.hand("Shining Abyss", 0);
        assertFalse(d.canUse(0, court));
        d.monster("Dancing Elf", 0);
        d.activate(0, court);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, angel));
        d.hand("Shining Abyss", 0);
        assertFalse(d.canUse(0, court), "une fois par tour");
    }
}
