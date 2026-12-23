package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Lot 10 : CP06, LODT Special Edition, Retro Pack, Premium Pack 2 : un test par carte à script. */
class SpecialBatchLot10Test {
    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static void pick(RealDuel d, CardInstance... c) {
        var x = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        d.ok(x.player(), new Action.Select(Arrays.stream(c).map(m -> m.uid).toList()));
    }

    private static RealDuel main() { return SpecialBatchATest.main(); }

    private static void attack(RealDuel d, int p, CardInstance attacker, CardInstance target) {
        d.ok(p, new Action.DeclareAttack(attacker.uid, target == null ? Action.DeclareAttack.DIRECT : target.uid));
    }

    private static void next(RealDuel d) {
        d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
    }

    // ------------------------------------------------------------------ CP06

    @Test
    void rigorousReaverFlipsForADiscardEachAndShrinksItsKiller() {
        RealDuel d = main();
        CardInstance reaver = d.monster("Rigorous Reaver", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance rex = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        int h0 = d.handSize(0), h1 = d.handSize(1);
        attack(d, 1, rex, reaver);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, reaver));
        assertEquals(h0 - 1, d.handSize(0));
        assertEquals(h1 - 1, d.handSize(1));
        assertEquals(2500, d.atk(rex));
    }

    @Test
    void callOfDarknessSendsRebornMonstersAndBlocksReborn() {
        RealDuel d = main();
        CardInstance dead = d.grave("Blue-Eyes White Dragon", 0), reborn = d.hand("Monster Reborn", 0);
        CardInstance call = d.setCard("Call of Darkness", 1), kept = d.monster("Beaver Warrior", 1);
        d.activate(0, reborn, dead);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead), "reborn " + d.decision() + d.e.state().turnNumber());
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, call);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dead));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kept));
        d.advanceTo(3, Phase.MAIN1);
        CardInstance again = d.hand("Monster Reborn", 0);
        assertFalse(d.canUse(0, again), "Monster Reborn interdite");
    }

    // ------------------------------------------------------------------ LODT Special Edition

    @Test
    void kurazDestroysTwoCardsTheirControllersDrawAndItCannotAttackThatTurn() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance kuraz = d.hand("Kuraz the Light Monarch", 0), food = d.monster("Beaver Warrior", 0);
        CardInstance mine = d.setCard("Trap Hole", 0), theirs = d.monster("Blue-Eyes White Dragon", 1);
        int h0 = d.handSize(0), h1 = d.handSize(1);
        d.ok(0, new Action.NormalSummon(kuraz.uid, List.of(food.uid)));
        PgdBatchDTest.fire(d, kuraz, "judge", mine, theirs);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(h0 - 1 + 1, d.handSize(0));
        assertEquals(h1 + 1, d.handSize(1));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(kuraz.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.advanceTo(5, Phase.MAIN1);
        d.toBattle(5);
        attack(d, 0, kuraz, null);
    }

    @Test
    void soulRopeReplacesAMonsterDestroyedByAnEffect() {
        RealDuel d = main();
        CardInstance mine = d.monster("Blue-Eyes White Dragon", 0), rope = d.setCard("Soul Rope", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        int lp = d.lp(0);
        d.activate(0, hole);
        d.untilOffered(0, rope);
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        d.activate(0, rope);
        d.settle();
        assertEquals(lp - 1000, d.lp(0));
        assertNotNull(d.onField(0, "Beaver Warrior"));
    }

    // ------------------------------------------------------------------ Retro Pack

    @Test
    void blastSphereClingsThenBurnsAtTheOpponentsNextStandby() {
        RealDuel d = main();
        CardInstance sphere = d.monster("Blast Sphere", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance rex = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        attack(d, 1, rex, sphere);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, sphere));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rex));
        int lp = d.lp(1);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, rex));
        assertEquals(lp - 3000, d.lp(1));
    }

    @Test
    void copycatTakesTheOriginalStats() {
        RealDuel d = main();
        CardInstance cat = d.hand("Copycat", 0), rex = d.monster("Blue-Eyes White Dragon", 1);
        d.ok(0, new Action.NormalSummon(cat.uid, List.of()));
        d.settle();
        assertEquals(3000, d.atk(cat));
    }

    @Test
    void relieveMonsterSwapsTheAttackedMonster() {
        RealDuel d = main();
        CardInstance mine = d.monster("Blue-Eyes White Dragon", 0), trap = d.setCard("Relieve Monster", 0);
        CardInstance other = d.hand("Beaver Warrior", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        attack(d, 1, foe, mine);
        d.activate(0, trap, mine);
        d.passAll();
        pick(d, other);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, mine));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
    }

    @Test
    void cloningCopiesTheSummonedMonsterAndDiesWithIt() {
        RealDuel d = main();
        CardInstance clone = d.setCard("Cloning", 1), rex = d.hand("Sabersaurus", 0);
        d.ok(0, new Action.NormalSummon(rex.uid, List.of()));
        d.untilOffered(1, clone);
        d.activate(1, clone, rex);
        d.settle();
        CardInstance token = d.e.state().player(1).monsters().getFirst();
        assertTrue(token.isToken());
        assertEquals(d.atk(rex), d.atk(token));
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Smashing Ground", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, rex));
        assertTrue(d.e.state().player(1).monsters().isEmpty());
    }

    // ------------------------------------------------------------------ Premium Pack 2

    @Test
    void warLionRitualSummonsSuperWarLion() {
        RealDuel d = main();
        CardInstance rite = d.hand("War-Lion Ritual", 0), lion = d.hand("Super War-Lion", 0), food = d.monster("Blue-Eyes White Dragon", 0);
        d.activate(0, rite);
        d.passAll();
        pick(d, lion);
        pick(d, food);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lion));
    }

    @Test
    void woodsmanFetchesPolymerizationInYourStandby() {
        RealDuel d = main();
        CardInstance wood = d.monster("Elemental HERO Woodsman", 0), poly = d.grave("Polymerization", 0);
        d.toTrigger(wood);
        PgdBatchDTest.fire(d, wood, "gather");
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, poly));
    }

    @Test
    void knospeGrowsAndHidesBehindAnotherHero() {
        RealDuel d = main();
        CardInstance knospe = d.monster("Elemental HERO Knospe", 0);
        d.monster("Elemental HERO Heat", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        int atk = d.atk(knospe);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, knospe.uid)).accepted());
        d.toBattle(3);
        attack(d, 0, knospe, null);
        d.settle();
        assertEquals(atk + 100, d.atk(knospe));
    }

    @Test
    void roseBudSummonsPoisonRoseWhichDrawsAllAttacks() {
        RealDuel d = main();
        CardInstance knospe = d.monster("Elemental HERO Knospe", 0), bud = d.hand("Rose Bud", 0);
        CardInstance rose = d.hand("Elemental HERO Poison Rose", 0), other = d.monster("Beaver Warrior", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(rose.uid, List.of(other.uid))).accepted());
        d.activate(0, bud);
        pick(d, knospe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rose));
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, other.uid)).accepted());
        attack(d, 1, foe, d.e.state().card(rose.uid));
    }

    @Test
    void heatAndLadyHeatCountHeroes() {
        RealDuel d = main();
        CardInstance heat = d.monster("Elemental HERO Heat", 0);
        d.monster("Elemental HERO Lady Heat", 0);
        assertEquals(1600 + 400, d.atk(heat));
        int lp = d.lp(1);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(lp - 400, d.lp(1));
    }

    @Test
    void terraFirmaAbsorbsAHeroUntilTheEndPhase() {
        RealDuel d = main();
        CardInstance terra = d.monster("Elemental HERO Terra Firma", 0), heat = d.monster("Elemental HERO Heat", 0);
        int atk = d.atk(terra), eaten = d.atk(heat);
        d.activate(0, terra);
        pick(d, heat);
        d.settle();
        assertEquals(atk + eaten, d.atk(terra));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(atk, d.atk(terra));
    }

    @Test
    void infernoGetsAThousandAgainstWaterDuringTheDamageStep() {
        RealDuel d = main();
        CardInstance inferno = d.monster("Elemental HERO Inferno", 0), sea = d.monster("Sentinel of the Seas", 1);
        int lp = d.lp(1), atk = d.atk(inferno), foe = d.atk(sea);
        d.toBattle(3);
        attack(d, 0, inferno, sea);
        d.settle();
        assertEquals(lp - (atk + 1000 - foe), d.lp(1));
        assertEquals(atk, d.atk(inferno));
    }

    @Test
    void herosBondSummonsTwoSmallHeroes() {
        RealDuel d = main();
        CardInstance bond = d.hand("HERO's Bond", 0), a = d.hand("Elemental HERO Heat", 0), b = d.hand("Elemental HERO Knospe", 0);
        assertFalse(d.canUse(0, bond), "aucun HERO sur le Terrain");
        d.monster("Elemental HERO Lady Heat", 1);
        d.activate(0, bond);
        d.passAll();
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
    }

    @Test
    void terraFirmaGravityForcesSmallMonstersIntoTerraFirma() {
        RealDuel d = main();
        CardInstance terra = d.monster("Elemental HERO Terra Firma", 0), other = d.monster("Sentinel of the Seas", 0);
        CardInstance trap = d.setCard("Terra Firma Gravity", 0);
        CardInstance small = d.monster("Beaver Warrior", 1), big = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        attack(d, 1, big, other);
        d.activate(0, trap);
        d.settle();
        assertFalse(d.submit(1, new Action.DeclareAttack(small.uid, Action.DeclareAttack.DIRECT)).accepted());
        attack(d, 1, small, terra);
    }

    @Test
    void volticBringsBackABanishedHero() {
        RealDuel d = main();
        CardInstance voltic = d.monster("Elemental HERO Voltic", 0), lost = d.grave("Elemental HERO Heat", 0);
        d.e.state().moveCard(lost, ZoneType.BANISHED, 0, -1);
        lost.setFaceUp(true);
        d.toBattle(3);
        attack(d, 0, voltic, null);
        PgdBatchDTest.fire(d, voltic, "recall", lost);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lost));
    }

    @Test
    void carrierroidStopsAnMysticalSpaceTyphoon() {
        RealDuel d = main();
        CardInstance roid = d.monster("Carrierroid", 1), back = d.setCard("Trap Hole", 1);
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, back);
        d.activate(1, roid);
        pick(d, d.e.state().player(1).hand().getFirst());
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, back));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mst));
    }

    @Test
    void mezukiRaisesAZombieFromTheGraveyard() {
        RealDuel d = main();
        CardInstance mezuki = d.grave("Mezuki", 0), zombie = d.grave("Ryu Kokki", 0);
        d.activate(0, mezuki, zombie);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, mezuki));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, zombie));
    }

    @Test
    void anantaBanishesEveryReptileAndDestroysACardEachEndPhase() {
        RealDuel d = main();
        CardInstance ananta = d.hand("Evil Dragon Ananta", 0), field = d.monster("Armored Lizard", 0);
        CardInstance grave = d.grave("Armored Lizard", 0), victim = d.monster("Blue-Eyes White Dragon", 1);
        d.ok(0, new Action.ProcedureSummon(ananta.uid, List.of(), Action.ANY_ZONE));
        pick(d, field, grave);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, field));
        assertEquals(ZoneType.BANISHED, zone(d, grave));
        assertEquals(1200, d.atk(ananta));
        for (int i = 0; i < 40 && !(d.decision() instanceof PendingDecision.SelectCards); i++)
            if (d.decision() instanceof PendingDecision.OpenGameState) next(d);
            else d.settleOneForTest();
        pick(d, d.e.state().card(victim.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, victim));
    }

    @Test
    void athenaBurnsForFairiesAndRecyclesOne() {
        RealDuel d = main();
        CardInstance athena = d.monster("Athena", 0), angel = d.monster("Shining Angel", 0);
        CardInstance dead = d.grave("Shining Angel", 0), hand = d.hand("Shining Angel", 0);
        int lp = d.lp(1);
        d.ok(0, new Action.NormalSummon(hand.uid, List.of()));
        d.settle();
        assertEquals(lp - 600, d.lp(1));
        d.activate(0, athena);
        pick(d, angel);
        var x = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        d.ok(0, new Action.Select(List.of(dead.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        assertEquals(lp - 1200, d.lp(1));
    }

    @Test
    void hecatriceSearchesValhallaWhichSummonsFairiesOnAnEmptyField() {
        RealDuel d = main();
        CardInstance heca = d.hand("Hecatrice", 0), hall = d.deck("Valhalla, Hall of the Fallen", 0);
        d.activate(0, heca);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, hall));
        assertEquals(ZoneType.GRAVEYARD, zone(d, heca));
        CardInstance valhalla = d.e.state().card(hall.uid), angel = d.hand("Athena", 0);
        d.activate(0, valhalla);
        d.settle();
        d.activate(0, d.e.state().card(hall.uid), "hall");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, angel));
    }

    @Test
    void focusFuzzSurvivesEveryNewCard() {
        String[] cards = {"Rigorous Reaver", "Call of Darkness", "Kuraz the Light Monarch", "Soul Rope", "Blast Sphere", "Copycat",
                "Relieve Monster", "Cloning", "War-Lion Ritual", "Super War-Lion", "Elemental HERO Woodsman", "Elemental HERO Knospe",
                "Elemental HERO Poison Rose", "Rose Bud", "Elemental HERO Heat", "Elemental HERO Lady Heat", "HERO's Bond",
                "Terra Firma Gravity", "Elemental HERO Voltic", "Carrierroid", "Mezuki", "Evil Dragon Ananta", "Athena", "Hecatrice",
                "Valhalla, Hall of the Fallen", "Shining Angel", "Monster Reborn", "Dark Hole", "Mystical Space Typhoon", "Armored Lizard",
                "Ryu Kokki", "Polymerization"};
        java.util.List<Long> extra = java.util.List.of(RealDuel.card("Elemental HERO Terra Firma").id(), RealDuel.card("Elemental HERO Inferno").id());
        FocusFuzzTest.run(120, 1_010_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, extra);
        });
    }
}
