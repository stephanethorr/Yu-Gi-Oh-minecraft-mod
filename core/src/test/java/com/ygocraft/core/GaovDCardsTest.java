package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** GAOV et produits spéciaux, lot D. */
class GaovDCardsTest {
    @Test
    void miniGutsZeroesAtkAndBurnsWhenTheMonsterDiesInBattle() {
        RealDuel d = turn(1);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance guts = d.hand("Mini-Guts", 0), fodder = d.monster("Kuriboh", 0), attacker = d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        int lp = d.lp(1);
        d.activate(0, guts);
        OrcsDEvolTest.done(d, fodder, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        assertEquals(0, d.atk(foe));
        attack(d, attacker, now(d, foe));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(lp - 1200 - 2500, d.lp(1), "dommages de combat + ATK d'origine");
    }

    @Test
    void miniGutsDoesNotBurnForADestructionByEffect() {
        RealDuel d = turn(1);
        CardInstance guts = d.hand("Mini-Guts", 0), fodder = d.monster("Kuriboh", 0), foe = d.monster("Summoned Skull", 1);
        d.activate(0, guts);
        OrcsDEvolTest.done(d, fodder, foe);
        d.settle();
        int lp = d.lp(1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(lp, d.lp(1));
        d.endTurn();
    }

    @Test
    void butenTurnsALowLightFairyIntoATuner() {
        RealDuel d = turn(1);
        CardInstance buten = d.grave("Buten", 0), elf = d.monster("Mystical Elf", 0);
        CardInstance fairy = d.monster("Dunames Dark Witch", 0), beaver = d.monster("Beaver Warrior", 0);
        var offer = d.offer(0, buten).orElseThrow();
        assertFalse(offer.targetCandidates().contains(beaver.uid));
        CardInstance target = d.monster("Shining Angel", 0);
        assertTrue(d.offer(0, buten).orElseThrow().targetCandidates().contains(target.uid));
        d.activate(0, buten, target);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, buten));
        CardInstance scarred = extra(d, "Scarred Warrior", 0), kuriboh = d.monster("Kuriboh", 0);
        d.synchro(0, scarred, target, kuriboh);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, scarred), "le Elfe sert de Syntoniseur");
    }

    @Test
    void xyzWrathNegatesAndDestroysAHighLevelMonsterEffect() {
        RealDuel d = turn(2);
        CardInstance wrath, cost, xyz, dragon, h, k, mine;
        wrath = field(d, "Xyz Wrath", 0);
        cost = d.hand("Kuriboh", 0);
        xyz = extra(d, "Evolzar Solda", 0);
        d.e.state().moveCard(xyz, ZoneType.MONSTER_ZONE, 0, 1);
        xyz.setPosition(BattlePosition.FACE_UP_ATTACK);
        dragon = d.monster("Darkflare Dragon", 1);
        h = d.hand("Red-Eyes Black Dragon", 1);
        k = d.deck("Blue-Eyes White Dragon", 1);
        mine = d.grave("Summoned Skull", 0);
        d.activate(1, dragon, "flare");
        for (int i = 0; i < 4 && d.decision() instanceof PendingDecision.SelectCards q; i++)
            d.ok(q.player(), new Action.Select(q.promptKey().endsWith("send_cost") ? List.of(h.uid, k.uid) : List.of(mine.uid)));
        d.windowFor(0);
        d.activate(0, wrath, "wrath");
        OrcsDEvolTest.done(d, cost);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine), "l'effet est annulé : toujours au Cimetière");
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragon));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
    }

    @Test
    void xyzWrathIgnoresLowLevelEffectsAndNeedsAnXyz() {
        RealDuel d = turn(1);
        CardInstance wrath = field(d, "Xyz Wrath", 0);
        d.hand("Kuriboh", 0);
        assertFalse(d.canUse(0, wrath));
    }

    @Test
    void brightStarRaisesAnotherMonsterByTwoUntilTheEndOfTurn() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance star = d.hand("Bright Star Dragon", 0), beaver = d.monster("Beaver Warrior", 1);
        normal(d, 0, star);
        fire(d, star, beaver);
        d.settle();
        assertEquals(6, d.e.effectiveLevel(now(d, beaver)));
        d.endTurn();
        assertEquals(4, d.e.effectiveLevel(now(d, beaver)));
    }

    @Test
    void draconnectionSwapsADragonOfTheSameLevel() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance card = d.hand("Draconnection", 0), mine = d.hand("Red-Eyes Black Dragon", 0);
        d.deck("Blue-Eyes White Dragon", 0);                                    // Niveau 8 : ne va pas avec 7
        assertFalse(d.canUse(0, card));
        CardInstance same = d.deck("Red-Eyes Black Dragon", 0);
        d.activate(0, card);
        OrcsDEvolTest.done(d, mine, same);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, same));
        assertEquals(1, d.where(0, ZoneType.DECK, c -> c.data.name().equals("Red-Eyes Black Dragon")).size());
    }

    @Test
    void ancientDragonGrowsAfterADirectAttackOnly() {
        RealDuel d = turn(3);
        CardInstance dragon = d.monster("Ancient Dragon", 0);
        attack(d, dragon, null);
        fire(d, dragon);
        d.settle();
        assertEquals(1900, d.atk(dragon));
        assertEquals(5, d.e.effectiveLevel(now(d, dragon)));

        d = turn(3);
        dragon = d.monster("Ancient Dragon", 0);
        attack(d, dragon, d.monster("Kuriboh", 1));
        d.settle();
        assertEquals(1400, d.atk(dragon));
    }

    @Test
    void rosariaNeedsPlantsFromHandAndGraveyardThenNegatesTheBoard() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance rosaria = d.hand("Rosaria, the Stately Fallen Angel", 0), h = d.hand("Tytannial, Princess of Camellias", 0);
        assertFalse(d.canUse(0, rosaria));
        CardInstance g = d.grave("Tytannial, Princess of Camellias", 0);
        procedure(d, 0, rosaria, h, g);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rosaria));
        assertEquals(ZoneType.BANISHED, zone(d, h));
        assertEquals(ZoneType.BANISHED, zone(d, g));
        CardInstance field = field(d, "Gaia Power", 1), earth = d.monster("Beaver Warrior", 1);
        assertTrue(d.atk(earth) > 1200);
        d.activate(0, rosaria, "eclipse");
        d.settle();
        assertEquals(1200, d.atk(earth));
        d.endTurn();
        assertTrue(d.atk(earth) > 1200, "jusqu'à la fin du tour seulement");
    }

    @Test
    void sephylonNeedsTenMonstersAndSummonsNegatedFairies() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance seph = d.hand("Sephylon, the Ultimate Timelord", 0);
        for (int i = 0; i < 9; i++) d.grave("Kuriboh", 0);
        assertFalse(d.canUse(0, seph));
        d.grave("Kuriboh", 0);
        d.monster("Beaver Warrior", 0);                             // l'écran ne doit pas demander de matériel
        assertTrue(d.e.viewFor(0).markersOf(seph.uid).stream()
                .anyMatch(m -> m.key().equals(com.ygocraft.engine.state.DuelView.Marker.NO_MATERIAL)));
        procedure(d, 0, seph);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, seph));
        CardInstance fairy = d.grave("Archlord Kristya", 0);
        d.activate(0, seph, "host");
        OrcsDEvolTest.done(d, fairy);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fairy));
        assertEquals(4000, d.atk(fairy));
        CardInstance other = d.grave("Summoned Skull", 0), reborn = d.hand("Monster Reborn", 0);
        assertTrue(d.offer(0, reborn).orElseThrow().targetCandidates().contains(other.uid), "effet de Kristya annulé");
    }

    @Test
    void sephylonCannotBeRevivedByAnotherCard() {
        RealDuel d = turn(1);
        CardInstance seph = d.grave("Sephylon, the Ultimate Timelord", 0);
        seph.markProperlySummoned();
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertTrue(d.offer(0, reborn).map(o -> !o.targetCandidates().contains(seph.uid)).orElse(true));
    }

    @Test
    void blazeFenixNeedsAMachineAndAPyroAndBurnsPerCard() {
        assertTrue(MaterialRules.fusion(RealDuel.card("Blaze Fenix, the Burning Bombardment Bird"),
                List.of(RealDuel.card("Cyber Dragon"), RealDuel.card("Volcanic Shell"))));
        assertFalse(MaterialRules.fusion(RealDuel.card("Blaze Fenix, the Burning Bombardment Bird"),
                List.of(RealDuel.card("Cyber Dragon"), RealDuel.card("Cyber Dragon"))));
        RealDuel d = turn(3);
        CardInstance fenix = d.monster("Blaze Fenix, the Burning Bombardment Bird", 0);
        d.setCard("Mirror Force", 0);
        d.monster("Kuriboh", 1);
        int lp = d.lp(1);
        d.activate(0, fenix);
        d.settle();
        assertEquals(lp - 900, d.lp(1));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(fenix.uid, d.where(1, ZoneType.MONSTER_ZONE, c -> true).get(0).uid)).accepted());
    }

    @Test
    void machinaCannonGainsAtkPerMachineSent() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance cannon = d.hand("Machina Cannon", 0);
        assertFalse(d.canUse(0, cannon), "1 autre Machine au minimum");
        CardInstance a = d.hand("Cyber Dragon", 0), b = d.hand("Cyber Dragon", 0);
        procedure(d, 0, cannon, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, cannon));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(1600, d.atk(cannon));
    }

    @Test
    void scarredWarriorShieldsOtherWarriorsAndSurvivesOneBattle() {
        RealDuel d = turn(2);
        CardInstance scarred = d.monster("Scarred Warrior", 0), friend = d.monster("Junk Warrior", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, friend.uid)).accepted());
        d.ok(1, new Action.DeclareAttack(foe.uid, scarred.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, scarred));
    }

    @Test
    void kagemuchaJumpsInAfterALevel3NormalSummon() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance kage = d.hand("Kagemucha Knight", 0), sangan = d.hand("Sangan", 0);
        normal(d, 0, sangan);
        fire(d, kage);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kage));

        d = turn(1);
        emptyHand(d, 0);
        kage = d.hand("Kagemucha Knight", 0);
        normal(d, 0, d.hand("Beaver Warrior", 0));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, kage));
    }
}
