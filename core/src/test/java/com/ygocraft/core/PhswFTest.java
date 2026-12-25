package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** PHSW (et produits liés), lot F. */
class PhswFTest {
    private static final String BIG = "Gemini Elf", WALL = "Beaver Warrior";

    static CardInstance xyz(RealDuel d, String name, int p, String... units) {
        CardInstance x = d.monster(name, p);
        for (String u : units) {
            CardInstance m = d.hand(u, p);
            d.e.state().moveCard(m, ZoneType.OVERLAY, p, x.uid);
        }
        return x;
    }

    private static CardInstance three(RealDuel d, String name) { return xyz(d, name, 0, WALL, WALL, WALL); }

    private static int units(RealDuel d, CardInstance x) { return d.e.state().card(x.uid).overlayUnits().size(); }

    /** Attaque de {@code a} (joueur du tour) puis tout est passé. */
    private static void battle(RealDuel d, CardInstance a, CardInstance t) { attack(d, a, t); d.settle(); }

    @Test
    void galaxyEyesNeedsTwoStrongTributesFromHand() {
        RealDuel d = turn(1);
        CardInstance g = d.hand("Galaxy-Eyes Photon Dragon", 0);
        CardInstance a = d.monster("Gemini Elf", 0), b = d.monster(WALL, 0), c = d.monster("Gene-Warped Warwolf", 0);
        assertFalse(tryProcedure(d, 0, g, a, b));
        procedure(d, 0, g, c, monsterWith2000(d));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        assertEquals(ZoneType.GRAVEYARD, zone(d, c));
    }

    private static CardInstance monsterWith2000(RealDuel d) { return d.monster("Gene-Warped Warwolf", 0); }

    @Test
    void galaxyEyesBanishesBothUntilTheEndOfBattleAndFeedsOnXyz() {
        RealDuel d = turn(3);
        CardInstance g = d.monster("Galaxy-Eyes Photon Dragon", 0);
        CardInstance x = xyz(d, "Number 17: Leviathan Dragon", 1, WALL, WALL);
        attack(d, g, x);
        d.windowFor(0);
        d.activate(0, g, x);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, g));
        assertEquals(ZoneType.BANISHED, zone(d, x));
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
        assertEquals(4000, d.atk(g));
        assertEquals(0, units(d, x));
    }

    @Test
    void galaxyEyesGainsNothingFromANonXyz() {
        RealDuel d = turn(3);
        CardInstance g = d.monster("Galaxy-Eyes Photon Dragon", 0), t = d.monster(BIG, 1);
        attack(d, g, t);
        d.windowFor(0);
        d.activate(0, g, t);
        d.passAll();
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(3000, d.atk(g));
        assertEquals(1, now(d, t).controller());
    }

    @Test
    void photonCerberusLocksTrapsOnlyTheTurnItIsNormalSummoned() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Jar of Greed", 1), mine = d.setCard("Jar of Greed", 0);
        CardInstance c = d.hand("Photon Cerberus", 0);
        normal(d, 0, c);
        assertFalse(d.canUse(0, mine));
        d.assertNeverOffered(1, trap);
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.canUse(1, trap));
    }

    @Test
    void photonCerberusSetOrSpecialDoesNotLock() {
        RealDuel d = turn(3);
        d.monster("Photon Cerberus", 0);
        assertTrue(d.canUse(0, d.setCard("Jar of Greed", 0)));
    }

    @Test
    void photonSabreTigerSearchesAndLosesAtkAlone() {
        RealDuel d = turn(3);
        CardInstance t = d.hand("Photon Sabre Tiger", 0);
        CardInstance other = d.deck("Photon Sabre Tiger", 0);
        normal(d, 0, t);
        fire(d, t);
        d.passAll();
        d.settle();
        assertEquals(1200, d.atk(t));
        assertTrue(d.e.state().player(0).hand().stream().anyMatch(c -> c.data.name().equals("Photon Sabre Tiger")));
        d.monster("Photon Sabre Tiger", 0);
        assertEquals(2000, d.atk(t));
    }

    @Test
    void seniorSilverNinjaSummonsNinjasFaceDownWhenFlipped() {
        RealDuel d = turn(3);
        CardInstance s = d.monster("Senior Silver Ninja", 0, DOWN);
        CardInstance ninja = d.grave("Armed Ninja", 0), other = d.grave(WALL, 0), senior = d.grave("Senior Silver Ninja", 0);
        d.ok(0, new Action.FlipSummon(s.uid));
        fire(d, s);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(List.of(ninja.uid), q.candidates());
        d.ok(0, new Action.Select(List.of(ninja.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ninja));
        assertFalse(now(d, ninja).isFaceUp());
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertEquals(ZoneType.GRAVEYARD, zone(d, senior));
    }

    @Test
    void fenghuangBurnsSetCardsAndReturnsAtTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance set = d.setCard("Mirror Force", 1), mine = d.setCard("Mirror Force", 0);
        CardInstance up = field(d, "Messenger of Peace", 1);
        CardInstance f = d.hand("Fenghuang", 0);
        normal(d, 0, f, d.monster(WALL, 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, up));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, f));
    }

    @Test
    void galaxyQueenProtectsAndPierces() {
        RealDuel d = turn(3);
        CardInstance q = three(d, "Number 83: Galaxy Queen"), mate = d.monster(BIG, 0);
        CardInstance wall = d.monster(WALL, 1, DEF);
        d.activate(0, q);
        d.ok(0, new Action.Select(List.of(d.e.state().card(q.uid).overlayUnits().getFirst().uid)));
        d.settle();
        assertEquals(2, units(d, q));
        attack(d, mate, wall);
        d.settle();
        assertEquals(8000 - (1900 - 1500), d.lp(1));
        d.advanceTo(4, Phase.MAIN1);
        CardInstance strong = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, strong, mate);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mate));
        d.advanceTo(5, Phase.MAIN1);
        d.advanceTo(6, Phase.MAIN1);
        attack(d, strong, mate);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mate));
    }

    private static void detachThenSettle(RealDuel d, CardInstance x, CardInstance... targets) {
        d.activate(0, x, targets);
        d.ok(0, new Action.Select(List.of(d.e.state().card(x.uid).overlayUnits().getFirst().uid)));
        d.settle();
    }

    @Test
    void gigaBrilliantRaisesAllYourMonsters() {
        RealDuel d = turn(3);
        CardInstance g = xyz(d, "Number 20: Giga-Brilliant", 0, WALL, WALL), m = d.monster(BIG, 0), foe = d.monster(BIG, 1);
        detachThenSettle(d, g);
        assertEquals(2100, d.atk(g));
        assertEquals(2200, d.atk(m));
        assertEquals(1900, d.atk(foe));
        d.assertNeverOffered(0, g);
    }

    @Test
    void illumiknightTradesOneCard() {
        RealDuel d = turn(3);
        CardInstance x = three(d, "Number 10: Illumiknight");
        emptyHand(d, 0);
        d.assertNeverOffered(0, x);
        CardInstance card = d.hand(BIG, 0);
        detachThenSettle(d, x);
        assertEquals(ZoneType.GRAVEYARD, zone(d, card));
        assertEquals(1, d.handSize(0));
    }

    @Test
    void blackRayLancerNegatesUntilTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance x = xyz(d, "Black Ray Lancer", 0, WALL, WALL), jinzo = d.monster("Jinzo", 1);
        CardInstance trap = d.setCard("Jar of Greed", 0);
        d.assertNeverOffered(0, trap);
        detachThenSettle(d, x, jinzo);
        assertTrue(d.canUse(0, trap));
        d.advanceTo(4, Phase.MAIN1);
        d.assertNeverOffered(0, trap);
    }

    @Test
    void xyzGiftNeedsTwoXyzAndDrawsTwo() {
        RealDuel d = turn(3);
        CardInstance gift = d.hand("Xyz Gift", 0);
        CardInstance a = xyz(d, "Number 39: Utopia", 0, WALL, WALL);
        d.assertNeverOffered(0, gift);
        CardInstance b = xyz(d, "Number 39: Utopia", 0);
        int before = d.handSize(0);
        d.activate(0, gift);
        d.settle();
        assertEquals(0, units(d, a));
        assertEquals(before + 1, d.handSize(0));
    }

    @Test
    void photonVeilShufflesThreeLightsAndSearchesSameName() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance veil = d.hand("Photon Veil", 0);
        d.hand("Photon Sabre Tiger", 0);
        d.hand("Photon Cerberus", 0);
        d.assertNeverOffered(0, veil);
        d.hand("Galaxy-Eyes Photon Dragon", 0);
        CardInstance t = d.deck("Photon Sabre Tiger", 0);
        d.activate(0, veil);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        d.ok(0, new Action.Select(q.candidates()));
        var first = (PendingDecision.SelectCards) d.decision();
        assertTrue(first.candidates().contains(t.uid));
        d.ok(0, new Action.Select(List.of(t.uid)));
        var more = (PendingDecision.SelectCards) d.decision();
        d.ok(0, new Action.Select(more.candidates()));
        d.settle();
        assertEquals(2, d.e.state().player(0).hand().stream().filter(c -> c.data.name().equals("Photon Sabre Tiger")).count());
        assertEquals(2, d.handSize(0));
    }

    @Test
    void photonLeadSummonsASmallLightInAttack() {
        RealDuel d = turn(3);
        CardInstance lead = d.hand("Photon Lead", 0);
        d.hand("Galaxy-Eyes Photon Dragon", 0);
        d.assertNeverOffered(0, lead);
        CardInstance t = d.hand("Photon Cerberus", 0);
        d.activate(0, lead);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t));
        assertTrue(now(d, t).position().isAttack());
    }

    @Test
    void photonBoosterSetsEveryNamesakeTo2000() {
        RealDuel d = turn(3);
        CardInstance a = d.monster("Photon Cerberus", 0), b = d.monster("Photon Cerberus", 1), other = d.monster(BIG, 0);
        CardInstance spell = d.hand("Photon Booster", 0);
        d.activate(0, spell, a);
        d.settle();
        assertEquals(2000, d.atk(a));
        assertEquals(2000, d.atk(b));
        assertEquals(1900, d.atk(other));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1300, d.atk(a));
    }

    @Test
    void xyzTerritoryBoostsDuringBattleAndAbsorbsDestruction() {
        RealDuel d = turn(3);
        CardInstance field = field(d, "Xyz Territory", 0);
        CardInstance u = xyz(d, "Number 39: Utopia", 0, WALL, WALL);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        battle(d, u, dragon);                                       // 2500 + 800 = 3300 > 3000
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragon));
        assertEquals(8000 - 300, d.lp(1));
        assertEquals(2500, d.atk(u));
        d.advanceTo(5, Phase.MAIN1);
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, field);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        d.ok(q.player(), new Action.Select(List.of(q.candidates().getFirst())));
        d.settle();
        assertEquals(ZoneType.FIELD_ZONE, zone(d, field));
        assertEquals(1, units(d, u));
    }

    @Test
    void extraGateBanishesFromTheOpponentsExtraDeckOrCostsACard() {
        RealDuel d = turn(3);
        CardInstance gate = d.hand("Extra Gate", 0);
        CardInstance theirs = extra(d, "Elemental HERO Flame Wingman", 1);
        d.ok(0, new Action.Activate(gate.uid, "activate", List.of()));
        option(d, 5);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, theirs));
        CardInstance gate2 = d.hand("Extra Gate", 0);
        int hand = d.handSize(0);
        d.ok(0, new Action.Activate(gate2.uid, "activate", List.of()));
        option(d, 11);
        d.settle();
        assertEquals(hand - 2, d.handSize(0));
    }

    @Test
    void sergeantElectroJamsOneSetCard() {
        RealDuel d = turn(3);
        CardInstance s = d.monster("Sergeant Electro", 0), trap = d.setCard("Jar of Greed", 1), other = d.setCard("Jar of Greed", 1);
        d.activate(0, s, trap);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(d.canUse(1, trap));
        assertTrue(d.canUse(1, other));
        d.e.state().moveCard(now(d, s), ZoneType.GRAVEYARD, 0, -1);
        assertTrue(d.canUse(1, trap));
    }

    @Test
    void heartfeltAppealTakesTheBestDefenseUntilYourNextEndPhase() {
        RealDuel d = turn(4);                                        // tour du joueur 1
        CardInstance appeal = d.setCard("Heartfelt Appeal", 0);
        CardInstance striker = d.monster(BIG, 1), wall = d.monster("Gene-Warped Warwolf", 1), big = d.monster("Giant Soldier of Stone", 1);
        attack(d, striker, null);
        d.untilOffered(0, appeal);
        d.activate(0, appeal);
        d.settle();
        assertEquals(0, now(d, big).controller());
        d.advanceTo(5, Phase.MAIN1);
        d.ok(0, new Action.NextPhase());
        d.passAll();
        assertFalse(d.submit(0, new Action.DeclareAttack(big.uid, striker.uid)).accepted());
        d.advanceTo(6, Phase.MAIN1);
        assertEquals(1, now(d, big).controller());
    }

    @Test
    void monsterSlotsBanishesDrawsAndSummonsSameLevel() {
        RealDuel d = turn(3);
        CardInstance m = d.monster(BIG, 0), g = d.grave("Gene-Warped Warwolf", 0), wrong = d.grave("Kuriboh", 0);
        d.e.state().player(0).deck().stream().toList().forEach(c -> d.e.state().moveCard(c, ZoneType.BANISHED, 0, -1));
        CardInstance top = d.deck(BIG, 0);
        CardInstance slots = d.hand("Monster Slots", 0);
        assertFalse(d.offer(0, slots).orElseThrow().targetCandidates().isEmpty());
        d.activate(0, slots, m, g);
        d.passAll();
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, g));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, top));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wrong));
    }

    @Test
    void championsVigilanceNeedsABigNormalMonster() {
        RealDuel d = turn(4);
        CardInstance vigil = d.setCard("Champion's Vigilance", 0);
        CardInstance greed = d.hand("Pot of Greed", 1);
        d.activate(1, greed);
        d.assertNeverOffered(0, vigil);
        d.settle();
        d.monster("Blue-Eyes White Dragon", 0);
        CardInstance again = d.hand("Pot of Greed", 1);
        d.activate(1, again);
        d.windowFor(0);
        int hand = d.handSize(1);
        d.activate(0, vigil);
        d.settle();
        assertEquals(hand, d.handSize(1));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void championsVigilanceNegatesASummon() {
        RealDuel d = turn(4);
        CardInstance vigil = d.setCard("Champion's Vigilance", 0);
        d.monster("Blue-Eyes White Dragon", 0);
        CardInstance m = d.hand(BIG, 1);
        normal(d, 1, m);
        d.windowFor(0);
        d.activate(0, vigil);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, m));
    }

    @Test
    void tyrantsThroesStopsEffectMonstersButNotSetNorNormals() {
        RealDuel d = turn(3);
        CardInstance throes = d.setCard("Tyrant's Throes", 0);
        CardInstance a = d.monster(WALL, 0), b = d.monster(WALL, 0);
        d.activate(0, throes);
        pick(d, a, b);
        d.settle();
        CardInstance effect = d.hand("Jinzo", 0), small = d.hand("Kuriboh", 0), normal = d.hand(BIG, 0);
        assertFalse(tryNormal(d, 0, small));
        assertTrue(d.submit(0, new Action.SetMonster(small.uid, List.of())).accepted());
        d.advanceTo(5, Phase.MAIN1);
        assertTrue(tryNormal(d, 0, d.hand(BIG, 0)));
    }

    @Test
    void soundTheRetreatReturnsAllYourMonsters() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Sound the Retreat!", 0);
        d.assertNeverOffered(0, trap);
        CardInstance a = d.monster(WALL, 0), foe = d.monster(WALL, 1);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
    }

    @Test
    void triWightRevivesThreeSmallNormals() {
        RealDuel d = turn(3);
        CardInstance spell = d.hand("Tri-Wight", 0);
        CardInstance a = d.grave("Skull Servant", 0), b = d.grave("Skull Servant", 0);
        d.assertNeverOffered(0, spell);
        CardInstance c = d.grave("Skull Servant", 0);
        d.activate(0, spell, a, b, c);
        d.settle();
        for (CardInstance m : List.of(a, b, c)) assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
    }

    @Test
    void raiRiderStopsTheMonsterItFought() {
        RealDuel d = turn(3);
        CardInstance r = d.monster("Rai Rider", 0), foe = d.monster("Giant Soldier of Stone", 1, DEF);
        battle(d, r, foe);
        d.advanceTo(4, Phase.MAIN1);
        d.ok(1, new Action.ChangePosition(foe.uid));
        d.toBattle(4);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, r.uid)).accepted());
    }
}
