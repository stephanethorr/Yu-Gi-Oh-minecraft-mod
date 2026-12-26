package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** JOTL lot C : Fire Fist, Star Seraph et divers. */
class JotlCOtherTest {
    static final String F = "Brotherhood of the Fire Fist - ";

    @Test
    void boarRecruitsWhenDestroyedByBattle() {
        RealDuel d = turn(3);
        CardInstance boar = d.monster(F + "Boar", 0), big = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance wanted = d.deck(F + "Dragon", 0);
        d.deck(F + "Boar", 0);
        attack(d, boar, big);
        fire(d, boar);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wanted));
    }

    @Test
    void boarSetsASpellWhenFistLeavesExtraDeck() {
        RealDuel d = turn(3);
        CardInstance boarWatch = d.monster(F + "Boar", 0), tuner = d.monster(F + "Spirit", 0);
        CardInstance horse = extra(d, F + "Horse Prince", 0), spell = d.deck("Fire Formation - Tenki", 0);
        d.deck("Fire Formation - Tenken", 0);
        CardInstance fodder = d.monster(F + "Wolf", 0);
        d.synchro(0, horse, tuner, fodder);
        fire(d, boarWatch);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, spell), "une Magie seulement");
    }

    @Test
    void caribouRecruitsAtEndPhaseAfterEffectDestruction() {
        RealDuel d = turn(3);
        CardInstance caribou = d.monster(F + "Caribou", 0), wanted = d.deck(F + "Dragon", 0);
        d.deck(F + "Caribou", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        d.ok(0, new Action.NextPhase());
        fire(d, caribou);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wanted));
    }

    @Test
    void caribouSetsASpellWhenUsedForAFistSynchro() {
        RealDuel d = turn(3);
        CardInstance c = d.monster(F + "Caribou", 0), tuner = d.monster(F + "Boar", 0), horse = extra(d, F + "Kirin", 0);
        CardInstance spell = d.deck("Fire Formation - Tensu", 0);
        d.synchro(0, horse, tuner, c);
        fire(d, c);
        d.settle();
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, spell));
    }

    @Test
    void roosterSearchesWhenSummonedByAFist() {
        RealDuel d = turn(3);
        CardInstance dragon = d.monster(F + "Dragon", 0), rooster = d.grave(F + "Rooster", 0);
        CardInstance a = d.setCard("Fire Formation - Tensu", 0), b = d.setCard("Fire Formation - Tenki", 0);
        a.setFaceUp(true);
        b.setFaceUp(true);
        CardInstance wanted = d.deck(F + "Bear", 0);
        d.activate(0, dragon, "summon_fist", rooster);
        fire(d, rooster);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, wanted));
    }

    @Test
    void roosterNormalSummonDoesNotSearchAndSwaps() {
        RealDuel d = turn(3);
        CardInstance r = d.hand(F + "Rooster", 0);
        d.deck(F + "Dragon", 0);
        normal(d, 0, r);
        d.settle();
        assertFalse(d.canUse(0, r), "aucune Formation à envoyer");
        CardInstance up = d.monster("Sabersaurus", 0);
        CardInstance old = d.setCard("Fire Formation - Tenken", 0), next = d.deck("Fire Formation - Tensu", 0);
        old.setFaceUp(true);
        d.activate(0, r, "swap");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, old));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, next));
    }

    @Test
    void kirinNeedsFireFistMaterialsSetsAndShrinks() {
        RealDuel d = turn(3);
        CardInstance tuner = d.monster(F + "Boar", 0), non = d.monster(F + "Dragon", 0), kirin = extra(d, F + "Kirin", 0);
        CardInstance stranger = d.monster("Kaiser Sea Horse", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        assertFalse(d.submit(0, SynchroTest.summonOf(kirin, tuner, stranger)).accepted(), "non-Syntoniseur pas « Fire Fist »");
        CardInstance card = d.deck("Fire Formation - Tensu", 0);
        d.synchro(0, kirin, tuner, non);
        fire(d, kirin);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, card));
        assertEquals(3000, d.atk(foe), "Posée : pas encore face recto");
        card.setFaceUp(true);
        assertEquals(2900, d.atk(foe));
    }

    @Test
    void starSeraphSwordGainsTheSentAtk() {
        RealDuel d = turn(3);
        CardInstance s = d.monster("Star Seraph Sword", 0), other = d.hand("Star Seraph Sage", 0);
        d.activate(0, s, "edge");
        d.settle();
        assertEquals(3000, d.atk(s));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1400, d.atk(s));
    }

    @Test
    void starSeraphSageAndScoutSummonFromHand() {
        RealDuel d = turn(3);
        CardInstance sage = d.monster("Star Seraph Sage", 0), sword = d.hand("Star Seraph Sword", 0);
        assertFalse(d.canUse(0, sage), "pas de Magie");
        CardInstance spell = d.hand("Dark Hole", 0);
        d.activate(0, sage, "wisdom");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sword));
        assertEquals(ZoneType.GRAVEYARD, zone(d, spell));
        CardInstance scout = d.hand("Star Seraph Scout", 0), again = d.hand("Star Seraph Sword", 0);
        normal(d, 0, scout);
        fire(d, scout);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, again));
    }

    @Test
    void ghoulDropsItsAtkAndCallsAZeroAtkHorror() {
        RealDuel d = turn(3);
        CardInstance g = d.monster("Umbral Horror Ghoul", 0);
        CardInstance wisp = d.hand("Umbral Horror Will o' the Wisp", 0);
        d.activate(0, g, "haunt");
        d.settle();
        assertEquals(0, d.atk(g));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wisp));
        assertFalse(d.canUse(0, g), "ATK déjà 0");
    }

    @Test
    void yokoDestroysWithADiscardAndBoostsBeastWarriors() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance beast = d.monster(F + "Dragon", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance fodder = d.hand(F + "Wolf", 0), yoko = d.hand("Fire Formation - Yoko", 0);
        d.activate(0, yoko, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        assertEquals(1900, d.atk(beast));
    }

    @Test
    void yokoCanBeActivatedWithoutTarget() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance yoko = d.hand("Fire Formation - Yoko", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        assertTrue(d.offer(0, yoko).orElseThrow().targetCandidates().isEmpty(), "sans Bête-Guerrier à défausser : pas de cible");
        d.activate(0, yoko);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, yoko));
    }

    @Test
    void shapesisterBecomesATunerMonsterOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance a = d.setCard("Shapesister", 0), b = d.setCard("Shapesister", 0);
        d.activate(0, a);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertTrue(now(d, a).data.monster().isTuner(), "Syntoniseur");
        assertFalse(d.canUse(0, b), "1 par tour");
    }

    @Test
    void silversCryRevivesANormalDragonOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance dragon = d.grave("Blue-Eyes White Dragon", 0), mage = d.grave("Dark Magician", 0);
        CardInstance cry = d.hand("Silver's Cry", 0), cry2 = d.hand("Silver's Cry", 0);
        assertFalse(d.offer(0, cry).orElseThrow().targetCandidates().contains(mage.uid));
        d.activate(0, cry, dragon);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        d.grave("Blue-Eyes White Dragon", 0);
        assertFalse(d.canUse(0, cry2));
    }

    @Test
    void boarOnlyForFireSynchro() {
        RealDuel d = turn(3);
        CardInstance boar = d.monster(F + "Boar", 0), non = d.monster("Sabersaurus", 0), wind = extra(d, "Mecha Phantom Beast Concoruda", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(wind, boar, non)).accepted());
    }

    @Test
    void scoutAlsoWorksOnTributeSummonAndShapesisterIsATuner() {
        RealDuel d = turn(3);
        CardInstance s = d.setCard("Shapesister", 0), non = d.monster("Kaiser Sea Horse", 0);
        d.activate(0, s);
        d.settle();
        assertTrue(now(d, s).data.monster().isTuner());
        CardInstance synchro = extra(d, "Gaia Knight, the Force of Earth", 0);
        d.synchro(0, synchro, s, non);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, synchro));
    }
}
