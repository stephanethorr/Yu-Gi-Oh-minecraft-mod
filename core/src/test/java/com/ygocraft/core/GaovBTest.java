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

/** GAOV lot B. */
class GaovBTest {

    private static final String[] LIGHTS = {"Mystical Elf", "Blue-Eyes White Dragon", "Mystical Elf", "Blue-Eyes White Dragon"};

    @Test
    void daedalusNeedsFourLightsAndIsNotRevivable() {
        RealDuel d = turn(1);
        CardInstance dae = d.hand("Lightray Daedalus", 0);
        for (int i = 0; i < 3; i++) d.grave(LIGHTS[i], 0);
        assertFalse(tryProcedure(d, 0, dae), "3 LUMIÈRE");
        assertFalse(tryNormal(d, 0, dae), "pas d'Invocation Normale");
        d.grave(LIGHTS[3], 0);
        procedure(d, 0, dae);
        d.settle();
        assertNotNull(d.onField(0, "Lightray Daedalus"));
        CardInstance dead = d.grave("Lightray Daedalus", 0);
        dead.markProperlySummoned();
        CardInstance reborn = d.hand("Monster Reborn", 0);
        var offer = d.offer(0, reborn);
        assertTrue(offer.isEmpty() || !offer.get().targetCandidates().contains(dead.uid), "aucune autre façon");
    }

    @Test
    void daedalusDestroysAFieldSpellAndTwoCards() {
        RealDuel d = turn(1);
        CardInstance dae = d.monster("Lightray Daedalus", 0);
        CardInstance umi = field(d, "Umi", 1), trap = d.setCard("Trap Hole", 1), foe = d.monster("Sangan", 1);
        d.activate(0, dae, umi, trap, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, umi));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void daedalusNeedsAFieldSpell() {
        RealDuel d = turn(1);
        CardInstance dae = d.monster("Lightray Daedalus", 0);
        d.setCard("Trap Hole", 1);
        d.monster("Sangan", 1);
        d.monster("Mystical Elf", 1);
        assertFalse(d.canUse(0, dae));
    }

    @Test
    void butterflyokeStopsTheAttackAndSteersTheMonster() {
        RealDuel d = turn(2);
        CardInstance attacker = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance yoke = d.setCard("Butterflyoke", 0);
        attack(d, attacker, null);
        d.windowFor(0);
        d.activate(0, yoke, attacker);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, attacker).position());
        assertEquals(Integer.valueOf(attacker.uid), now(d, yoke).equippedToUid());
        assertEquals(8000, d.lp(0));
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, now(d, yoke));
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, attacker).position());
    }

    @Test
    void ladyProtectsDragonsAndSendsOneInstead() {
        RealDuel d = turn(2);
        CardInstance lady = d.monster("Lady of D.", 0);
        CardInstance dragon = d.monster("Luster Dragon", 0);
        CardInstance attacker = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(attacker.uid, dragon.uid)).accepted(), "Dragon intouchable");
        emptyHand(d, 0);
        CardInstance spare = d.hand("Blue-Eyes White Dragon", 0);
        d.ok(1, new Action.DeclareAttack(attacker.uid, lady.uid));
        d.passAll();
        pick(d, spare);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lady));
        assertEquals(ZoneType.GRAVEYARD, zone(d, spare));
    }

    @Test
    void ladyCanDeclineAndNeedsADragonInHand() {
        RealDuel d = turn(1);
        CardInstance lady = d.monster("Lady of D.", 0);
        d.hand("Sangan", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, lady));
    }

    @Test
    void commanderDiscardsTheDrawnSpellOrDestroys() {
        for (int choice = 0; choice < 2; choice++) {
            RealDuel d = turn(1);
            CardInstance top = d.deck("Dark Hole", 1);
            d.e.state().moveCard(top, ZoneType.DECK, 1, 0);
            top = d.e.state().player(1).deck().getFirst();
            assertEquals("Dark Hole", top.data.name(), "dessus du Deck");
            CardInstance theirs = d.setCard("Trap Hole", 1);
            CardInstance commander = d.setCard("Commander of Swords", 0);
            d.untilOffered(0, commander);
            d.activate(0, commander);
            option(d, choice);
            d.settle();
            assertEquals(choice == 0 ? ZoneType.GRAVEYARD : ZoneType.HAND, zone(d, top));
            assertEquals(choice == 0 ? ZoneType.SPELL_TRAP_ZONE : ZoneType.GRAVEYARD, zone(d, theirs));
        }
    }

    @Test
    void commanderDoesNothingAgainstADrawnMonsterAndOnlyInTheDrawPhase() {
        RealDuel d = turn(1);
        CardInstance commander = d.setCard("Commander of Swords", 0);
        d.untilOffered(0, commander);
        d.activate(0, commander);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, commander));
        assertFalse(d.canUse(0, d.setCard("Commander of Swords", 0)), "hors Draw Phase");
    }

    @Test
    void berserkScalesBoostsThenDropsAtEndPhase() {
        RealDuel d = turn(3);
        CardInstance mine = d.monster("Celtic Guardian", 0);
        CardInstance card = d.hand("Berserk Scales", 0);
        d.activate(0, card, mine);
        d.settle();
        assertEquals(2400, d.atk(mine));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(mine.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.endTurn();
        assertEquals(400, d.atk(mine));
    }

    @Test
    void berserkScalesCannotTargetADirectAttacker() {
        RealDuel d = turn(3);
        CardInstance mine = d.monster("Celtic Guardian", 0);
        CardInstance other = d.monster("Mystical Elf", 0);
        CardInstance card = d.setCard("Berserk Scales", 0);
        attack(d, mine, null);
        var offer = d.offer(0, card).orElseThrow();
        assertFalse(offer.targetCandidates().contains(mine.uid), "attaque directe en cours");
        assertTrue(offer.targetCandidates().contains(other.uid));
    }

    @Test
    void grepherSummonsByDiscardingAndBanishesFromDeck() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance grepher = d.hand("Lightray Grepher", 0);
        CardInstance small = d.hand("Mystical Elf", 0);
        assertFalse(tryProcedure(d, 0, grepher, small), "Niveau 4");
        CardInstance big = d.hand("Blue-Eyes White Dragon", 0);
        CardInstance inDeck = d.deck("Mystical Elf", 0);
        procedure(d, 0, grepher, big);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, big));
        d.activate(0, now(d, grepher));
        pick(d, small);
        d.passAll();
        pick(d, inDeck);
        assertEquals(ZoneType.GRAVEYARD, zone(d, small));
        assertEquals(ZoneType.BANISHED, zone(d, inDeck));
        assertFalse(d.canUse(0, now(d, grepher)));
    }

    @Test
    void xyzUnitAddsRankTimes200AndCanBeDetached() {
        RealDuel d = turn(1);
        CardInstance blade = extra(d, "Blade Armor Ninja", 0);
        CardInstance a = d.monster("Strike Ninja", 0), b = d.monster("Celtic Guardian", 0);
        procedure(d, 0, blade, a, b);
        d.settle();
        CardInstance unit = d.equip("Xyz Unit", 0, now(d, blade));
        assertEquals(2200 + 800, d.atk(blade));
        d.activate(0, now(d, blade), now(d, blade));
        pick(d, unit);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, unit));
        assertEquals(2, now(d, blade).overlayUnits().size(), "les Matériels restent");
        assertEquals(2200, d.atk(blade));
    }

    @Test
    void xyzUnitOnlyEquipsXyz() {
        RealDuel d = turn(1);
        d.monster("Sangan", 0);
        assertFalse(d.canUse(0, d.hand("Xyz Unit", 0)));
    }

    @Test
    void nimbleMantaCallsItsSchoolWhenSentByAnEffect() {
        RealDuel d = turn(1);
        CardInstance manta = d.monster("Nimble Manta", 0);
        CardInstance two = d.deck("Nimble Manta", 0), three = d.deck("Nimble Manta", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, manta);
        d.passAll();
        pick(d, two, three);
        option(d, 0);
        option(d, 1);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, two).position());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, three).position());
    }

    @Test
    void nimbleMantaIgnoresBattle() {
        RealDuel d = turn(2);
        CardInstance attacker = d.monster("Celtic Guardian", 1);
        CardInstance manta = d.monster("Nimble Manta", 0);
        d.deck("Nimble Manta", 0);
        attack(d, attacker, manta);
        d.settle();
        assertNull(d.onField(0, "Nimble Manta"));
    }

    @Test
    void tardyOrcWaitsOnlyAfterANormalSummon() {
        RealDuel d = turn(3);
        CardInstance orc = d.hand("Tardy Orc", 0);
        normal(d, 0, orc);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(orc.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.advanceTo(5, Phase.MAIN1);
        attack(d, orc, null);
        d.settle();
        assertEquals(8000 - 2200, d.lp(1));
        RealDuel d2 = turn(3);
        CardInstance flipped = d2.monster("Tardy Orc", 0, DOWN);
        d2.ok(0, new Action.FlipSummon(flipped.uid));
        d2.settle();
        attack(d2, flipped, null);
    }

    /** L'écran envoie une procédure SANS matériel : le serveur demande lui-même la carte à défausser. */
    @Test
    void grepherAndDaedalusAsTheScreenSendsThem() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance grepher = d.hand("Lightray Grepher", 0);
        CardInstance big = d.hand("Blue-Eyes White Dragon", 0);
        d.monster("Sangan", 0);
        d.ok(0, new Action.ProcedureSummon(grepher.uid, java.util.List.of(), Action.ANY_ZONE));
        for (int i = 0; i < 4 && d.decision() instanceof PendingDecision.SelectCards q; i++)
            d.ok(q.player(), new Action.Select(q.candidates().contains(big.uid) ? java.util.List.of(big.uid) : java.util.List.of(0)));
        d.settle();
        assertNotNull(d.onField(0, "Lightray Grepher"));
        assertEquals(ZoneType.GRAVEYARD, zone(d, big));
        CardInstance dae = d.hand("Lightray Daedalus", 0);
        for (String n : LIGHTS) d.grave(n, 0);
        d.ok(0, new Action.ProcedureSummon(dae.uid, java.util.List.of(), Action.ANY_ZONE));
        d.settle();
        assertNotNull(d.onField(0, "Lightray Daedalus"));
    }
}
