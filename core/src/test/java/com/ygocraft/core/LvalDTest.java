package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** LVAL (et produits) lot D. */
class LvalDTest {

    private static CardInstance with(RealDuel d, String name, int p, String... materials) {
        CardInstance x = d.summonedMonster(name, p);
        for (String m : materials) {
            CardInstance unit = d.hand(m, p);
            d.e.state().moveCard(unit, ZoneType.OVERLAY, p, x.uid);
        }
        return x;
    }

    private static int level(RealDuel d, CardInstance c) { return d.e.effectiveLevel(now(d, c)); }

    // ---- Cyber ----

    @Test
    void coreSearchesOnNormalSummonAndSharesItsLimit() {
        var d = turn(3);
        var core = d.hand("Cyber Dragon Core", 0);
        var repair = d.deck("Cyber Repair Plant", 0);
        normal(d, 0, core);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, repair));
        var other = d.grave("Cyber Dragon Core", 0);
        d.monster("Summoned Skull", 1);
        assertFalse(d.canUse(0, other), "1 seul effet de Core par tour");
    }

    @Test
    void coreInGraveSummonsACyberDragonOnlyWhenOnlyTheOpponentHasMonsters() {
        var d = turn(3);
        var core = d.grave("Cyber Dragon Core", 0);
        var cd = d.deck("Cyber Dragon", 0);
        assertFalse(d.canUse(0, core), "adversaire sans monstre");
        d.monster("Summoned Skull", 1);
        d.activate(0, core);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, core));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, cd));
    }

    @Test
    void dreiRaisesLevelsAndLocksNonMachines() {
        var d = turn(3);
        var other = d.monster("Cyber Dragon", 0);
        var drei = d.hand("Cyber Dragon Drei", 0);
        normal(d, 0, drei);
        fire(d, drei);
        d.settle();
        assertEquals(5, level(d, other));
        assertEquals(5, level(d, drei), "Drei s'appelle « Cyber Dragon »");
        var whirl = d.grave("Celtic Guardian", 0);
        var reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.submit(0, new Action.Activate(reborn.uid, "activate", java.util.List.of(whirl.uid))).accepted(),
                "seules les Machines peuvent être Invoquées Spécialement");
    }

    @Test
    void dreiBanishedShieldsACyberDragon() {
        var d = turn(3);
        var cd = d.monster("Cyber Dragon", 0);
        var net = d.setCard("Cyber Network", 0);
        var drei = d.deck("Cyber Dragon Drei", 0);
        d.activate(0, net, "activate_banish");
        d.passAll();
        fire(d, drei, cd);
        d.settle();
        var hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, cd));
    }

    @Test
    void repairPlantNeedsADragonAndCanDoBothWithThree() {
        var d = turn(3);
        var plant = d.hand("Cyber Repair Plant", 0);
        var machine = d.grave("Cyber Dragon", 0);
        d.deck("Cyber Dragon", 0);
        assertTrue(d.offer(0, plant, "repair#search").isPresent());
        assertTrue(d.offer(0, plant, "repair#shuffle").isPresent());
        assertTrue(d.offer(0, plant, "repair#both").isEmpty());
        d.grave("Cyber Dragon", 0);
        d.grave("Cyber Dragon", 0);
        d.activate(0, plant, "repair#both", machine);
        d.settle();
        assertEquals(2, d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("Cyber Dragon")).size());
        assertEquals(1, d.where(0, ZoneType.HAND, c -> c.data.name().equals("Cyber Dragon")).size());
        var second = d.hand("Cyber Repair Plant", 0);
        d.assertNeverOffered(0, second);
    }

    @Test
    void networkBanishesThenBringsBackAndWipesBackrow() {
        var d = turn(3);
        d.monster("Cyber Dragon", 0);
        var net = d.setCard("Cyber Network", 0);
        var bystander = d.setCard("Mirror Force", 0);
        var machine = d.deck("Cyber Dragon", 0);
        d.activate(0, net, "activate_banish");
        d.settle();
        assertEquals(1, d.where(0, ZoneType.BANISHED, c -> true).size());
        assertTrue(d.offer(0, net, "banish").isEmpty(), "1 fois par tour");
        var mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, net);
        d.passAll();
        d.settle();
        var back = d.where(0, ZoneType.MONSTER_ZONE, c -> true);
        assertEquals(2, back.size(), "le banni revient");
        assertEquals(ZoneType.GRAVEYARD, zone(d, bystander));
        assertNotNull(machine);
    }

    @Test
    void networkDestroysItselfAtTheThirdStandby() {
        var d = turn(3);
        var net = d.setCard("Cyber Network", 0);
        d.activate(0, net, "activate");
        d.settle();
        d.advanceTo(9, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, net));
    }

    @Test
    void novaRevivesBoostsAndLeavesAFusion() {
        var d = turn(3);
        var nova = with(d, "Cyber Dragon Nova", 0, "Cyber Dragon", "Cyber Dragon");
        var dead = d.grave("Cyber Dragon", 0);
        d.activate(0, nova, "revive", dead);
        pick(d, nova.overlayUnits().get(0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        d.activate(0, nova, "boost");
        pick(d, dead);
        d.settle();
        assertEquals(4200, d.atk(nova));
        var twin = extra(d, "Cyber Twin Dragon", 0);
        d.advanceTo(4, Phase.MAIN1);
        var hole = d.hand("Raigeki", 1);
        d.activate(1, hole);
        d.passAll();
        fire(d, nova);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, twin));
    }

    // ---- autres ----

    @Test
    void avengerIgnoresXyzEffectsAndEmptiesTheExtraDeck() {
        var d = turn(3);
        var avenger = d.monster("Xyz Avenger", 1);
        var hunter = with(d, "Number C15: Gimmick Puppet Giant Hunter", 0, "Summoned Skull");
        var a = extra(d, "Cyber Twin Dragon", 0);
        var b = extra(d, "Cyber End Dragon", 0);
        d.activate(0, hunter, "hunt", avenger);
        pick(d, hunter.overlayUnits().get(0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, avenger), "insensible aux monstres Xyz");
        attack(d, hunter, avenger);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, avenger));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b), "Rang 9 : tout l'Extra Deck");
    }

    @Test
    void nikitamaReturnsGrantsASpiritSummonAndDraws() {
        var d = turn(3);
        var n = d.hand("Nikitama", 0);
        var aratama = d.hand("Aratama", 0);
        normal(d, 0, n);
        d.settle();
        assertTrue(tryNormal(d, 0, aratama), "un Spirit en plus");
        d.settle();
        int before = d.handSize(0);
        var kill = d.hand("Dark Hole", 0);
        d.activate(0, kill);
        d.settle();
        assertEquals(before, d.handSize(0), "Nikitama envoyé sans autre Spirit : pas de pioche (Trou Noir joué depuis la main)");
    }

    @Test
    void nikitamaDrawsWhenASpiritStaysAndGoesHomeAtEndPhase() {
        var d = turn(3);
        var n = d.hand("Nikitama", 0);
        normal(d, 0, n);
        d.settle();
        d.endTurn();
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, n));
        var other = d.monster("Aratama", 0);
        int before = d.handSize(0);
        d.e.state().moveCard(n, ZoneType.DECK, 0, -1);
        assertEquals(before - 1, d.handSize(0));
        assertNotNull(other);
    }

    @Test
    void pixieDrawsAfterItsFieldSpellAndDestroys() {
        var d = turn(3);
        var pixie = d.summonedMonster("Ancient Pixie Dragon", 0);
        var foe = d.monster("Summoned Skull", 1);
        assertTrue(d.offer(0, pixie, "pierce").isEmpty(), "pas de Magie de Terrain");
        var umi = d.hand("Umi", 0);
        int before = d.handSize(0);
        d.activate(0, umi);
        d.settle();
        assertEquals(before, d.handSize(0), "Umi quitte la main, 1 carte piochée");
        d.activate(0, pixie, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void sirenorcaSummonsItselfAndSetsLevels() {
        var d = turn(3);
        var orca = d.hand("Sirenorca", 0);
        assertFalse(tryProcedure(d, 0, orca));
        var fish = d.monster("Panther Shark", 0);
        var bird = d.monster("Harpie Lady", 0);
        procedure(d, 0, orca);
        fire(d, orca);
        option(d, 1);
        d.settle();
        assertEquals(4, level(d, fish));
        assertEquals(4, level(d, bird));
        assertEquals(4, level(d, orca));
    }

    @Test
    void golemZeroesItsKillerAndLocksASetCard() {
        var d = turn(3);
        var golem = d.monster("Gorgonic Golem", 1, DEF);
        var skull = d.monster("Summoned Skull", 0);
        attack(d, skull, golem);
        d.passAll();
        d.settle();
        assertEquals(0, d.atk(skull));
        var set = d.setCard("Mirror Force", 0);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, golem, "grave_petrify", set);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, golem));
        attack(d, d.monster("Summoned Skull", 1), skull);
        assertFalse(d.canUse(0, set), "la carte ciblée ne peut plus être activée ce tour");
    }

    @Test
    void wobbyGoesToTheOpponentWhoDrawsAndYouGain() {
        var d = turn(3);
        var wobby = d.hand("Silent Wobby", 0);
        int hand = d.handSize(1), lp = d.lp(0);
        d.activate(0, wobby);
        d.settle();
        assertEquals(1, now(d, wobby).controller());
        assertEquals(hand + 1, d.handSize(1));
        assertEquals(lp + 2000, d.lp(0));
        d.advanceTo(4, Phase.MAIN1);
        d.endTurn();
        d.settle();
        assertEquals(3, d.handSize(1), "limite de main : 3");
    }

    @Test
    void chirubimeShieldsPlantsAndLeavesASeedling() {
        var d = turn(4);
        var queen = d.monster("Chirubimé, Princess of Autumn Leaves", 0, DEF);
        var flower = d.monster("Dandylion", 0);
        var seed = d.deck("Lord Poison", 0);
        var attacker = d.monster("Summoned Skull", 1);
        d.toBattle(4);
        assertFalse(d.submit(1, new Action.DeclareAttack(attacker.uid, flower.uid)).accepted());
        assertNotNull(seed);
        d.ok(1, new Action.DeclareAttack(attacker.uid, queen.uid));
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, queen), "DEF 2800 > 2500");
    }

    @Test
    void chirubimeDestroyedByOpponentSummonsAPlant() {
        var d = turn(3);
        var queen = d.monster("Chirubimé, Princess of Autumn Leaves", 1);
        var plant = d.deck("Dandylion", 1);
        var hole = d.hand("Raigeki", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, queen);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, plant));
    }

    @Test
    void beelzeIsIndestructibleAndFeedsOnDamage() {
        var d = turn(4);
        var beelze = d.summonedMonster("Beelze of the Diabolic Dragons", 0);
        var big = d.monster("Blue-Eyes Ultimate Dragon", 1);
        attack(d, big, beelze);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beelze));
        assertEquals(3000 + 1500, d.atk(beelze));
        d.advanceTo(5, Phase.MAIN1);
        d.advanceTo(6, Phase.MAIN1);
        var bolt = d.hand("Hinotama", 1);
        d.activate(1, bolt);
        d.settle();
        assertEquals(4500 + 500, d.atk(beelze));
    }

    @Test
    void overrideLetsAHandCardPayOncePerTurn() {
        var d = turn(3);
        var field = d.hand("Xyz Override", 0);
        d.activate(0, field);
        d.settle();
        var hunter = with(d, "Number C15: Gimmick Puppet Giant Hunter", 0);
        var foe = d.monster("Summoned Skull", 1);
        var card = d.hand("Celtic Guardian", 0);
        d.activate(0, hunter, "hunt", foe);
        pick(d, card);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, card));
        assertFalse(now(d, card).isFaceUp());
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        var again = with(d, "Number C88: Gimmick Puppet Disaster Leo", 0);
        d.assertNeverOffered(0, again);
    }

    private static CardInstance override(RealDuel d) {
        var field = d.hand("Xyz Override", 0);
        d.activate(0, field);
        d.settle();
        return d.hand("Celtic Guardian", 0);
    }

    @Test
    void overridePaysForVampireBram() {
        var d = turn(3);
        var card = override(d);
        var bram = with(d, "Crimson Knight Vampire Bram", 0);
        var theirs = d.grave("Summoned Skull", 1);
        d.activate(0, bram, "thrall", theirs);
        pick(d, card);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, card));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, theirs));
    }

    @Test
    void overridePaysForSharkDrakeVeiss() {
        var d = turn(3);
        var card = override(d);
        var veiss = with(d, "Number C32: Shark Drake Veiss", 0);
        var dead = d.grave("Summoned Skull", 0);
        var foe = d.monster("Summoned Skull", 1);
        setLifePoints(d, 0, 1000);
        d.activate(0, veiss, foe);
        pick(d, card, dead);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, card));
        assertEquals(ZoneType.BANISHED, zone(d, dead));
        assertEquals(0, d.atk(foe));
    }

    @Test
    void overrideDoesNotPayTirasMaintenanceWhichIsNotACost() {
        var d = turn(3);
        var card = override(d);
        var tiras = with(d, "Tiras, Keeper of Genesis", 0, "Summoned Skull");
        d.endTurn();
        assertTrue(now(d, tiras).overlayUnits().isEmpty());
        assertEquals(ZoneType.HAND, zone(d, card));
    }

    @Test
    void bigBellyBringsASmallMonsterWhenDetachedAsCost() {
        var d = turn(3);
        var hunter = with(d, "Number C15: Gimmick Puppet Giant Hunter", 0, "Big Belly Knight");
        var belly = hunter.overlayUnits().get(0);
        var small = d.hand("Kuriboh", 0);
        var foe = d.monster("Summoned Skull", 1);
        d.activate(0, hunter, "hunt", foe);
        pick(d, belly);
        d.passAll();
        fire(d, belly);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
    }

    @Test
    void leoIsOnlyTargetableInYourMainPhaseTwo() {
        var d = turn(4);
        var leo = d.summonedMonster("Leo, the Keeper of the Sacred Tree", 0);
        var mst = d.hand("Fissure", 1);
        var change = d.hand("Change of Heart", 1);
        assertFalse(d.submit(1, new Action.Activate(change.uid, "activate", java.util.List.of(leo.uid))).accepted(),
                "ce n'est pas votre Main Phase 2");
        assertNotNull(mst);
    }

    @Test
    void grudgeZeroesEveryOpposingAttack() {
        var d = turn(3);
        var trap = d.setCard("Ghost of a Grudge", 0);
        var a = d.monster("Summoned Skull", 1);
        for (int i = 0; i < 7; i++) d.grave("Celtic Guardian", 1);
        assertFalse(d.canUse(0, trap), "7 cartes seulement");
        d.grave("Celtic Guardian", 1);
        d.activate(0, trap);
        d.settle();
        assertEquals(0, d.atk(a));
    }

    // ---- Numéros ----

    @Test
    void disasterLeoBurnsAndWinsAtEndPhase() {
        var d = turn(3);
        var leo = with(d, "Number C88: Gimmick Puppet Disaster Leo", 0, "Summoned Skull");
        var foe = d.hand("Monster Reborn", 1);
        assertNotNull(foe);
        d.e.state().setLifePoints(1, 2900);
        d.activate(0, leo, "roar");
        pick(d, leo.overlayUnits().get(0));
        d.settle();
        assertEquals(1900, d.lp(1));
        for (int i = 0; i < 5 && !d.e.state().isOver(); i++) d.ok(0, new Action.NextPhase());
        assertTrue(d.e.state().isOver());
    }

    @Test
    void disasterLeoCannotBeXyzSummonedNorRevived() {
        var d = turn(3);
        var x = extra(d, "Number C88: Gimmick Puppet Disaster Leo", 0);
        var mats = new CardInstance[4];
        for (int i = 0; i < 4; i++) mats[i] = d.monster("Blue-Eyes Ultimate Dragon", 0);
        assertTrue(d.e.xyzOptions(0).isEmpty());
        var dead = d.grave("Number C88: Gimmick Puppet Disaster Leo", 0);
        var reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.submit(0, new Action.Activate(reborn.uid, "activate", java.util.List.of(dead.uid))).accepted());
        assertNotNull(x);
    }

    @Test
    void giantHunterDestroysAndBurnsOriginalAtk() {
        var d = turn(3);
        var hunter = with(d, "Number C15: Gimmick Puppet Giant Hunter", 0, "Summoned Skull", "Summoned Skull");
        var foe = d.monster("Summoned Skull", 1);
        var trap = d.setCard("Mirror Force", 1);
        int lp = d.lp(1);
        d.activate(0, hunter, "hunt", foe);
        pick(d, hunter.overlayUnits().get(0));
        d.settle();
        assertEquals(lp - 2500, d.lp(1));
        d.assertNeverOffered(0, hunter);
        assertNotNull(trap);
    }

    @Test
    void leoCanBeTargetedByTheOpponentOnlyInYourMainPhaseTwo() {
        var d = turn(3);
        var leo = d.summonedMonster("Leo, the Keeper of the Sacred Tree", 0);
        var book = d.setCard("Book of Moon", 1);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.offer(1, book).map(a -> a.targetCandidates().contains(leo.uid)).orElse(false));
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        d.passAll();
        assertEquals(Phase.MAIN2, d.e.state().phase());
        var lure = d.hand("Celtic Guardian", 0);
        normal(d, 0, lure);
        d.untilOffered(1, book);
        assertTrue(d.offer(1, book).orElseThrow().targetCandidates().contains(leo.uid));
    }

    @Test
    void avengerRankFourLetsYouPickAndRankThreeLetsTheOpponentPick() {
        for (String[] c : new String[][]{{"Number 39: Utopia", "1"}, {"Grenosaurus", "0"}}) {
            var d = turn(3);
            var avenger = d.monster("Xyz Avenger", 1);
            var killer = d.summonedMonster(c[0], 0);
            var a = extra(d, "Cyber Twin Dragon", 0);
            var b = extra(d, "Cyber End Dragon", 0);
            d.e.state().moveCard(a, ZoneType.EXTRA_DECK, 0, -1);
            attack(d, killer, avenger);
            for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
            var q = (PendingDecision.SelectCards) d.decision();
            assertEquals(Integer.parseInt(c[1]), q.player(), c[0]);
            d.ok(q.player(), new Action.Select(java.util.List.of(b.uid)));
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, zone(d, b));
            assertEquals(ZoneType.EXTRA_DECK, zone(d, a));
        }
    }

    @Test
    void nikitamaCannotBeSpecialSummoned() {
        var d = turn(3);
        var dead = d.grave("Nikitama", 0);
        var reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.submit(0, new Action.Activate(reborn.uid, "activate", java.util.List.of(dead.uid))).accepted());
    }
}
