package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.AbyrATest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** DRLG, lot F : un comportement par carte, plus les cas limites. */
class DrlgFTest {
    static final String OROSHI = "Blackwing - Oroshi the Squall", STEAM = "Blackwing - Steam the Cloak",
            TORNADO = "Blackwing - Hurricane the Tornado", SONIC = "Black Sonic", REVENGE = "Black Wing Revenge",
            GALE = "Blackwing - Gale the Whirlwind", BLIZZARD = "Blackwing - Blizzard the Far North", BORA = "Blackwing - Bora the Spear",
            ARMED = "Blackwing Armed Wing", ELF = "Gemini Elf", BEAVER = "Beaver Warrior", AMULET = "Amulet Dragon",
            DM = "Dark Magician", DRAGON = "Blue-Eyes White Dragon", POLY = "Polymerization", POT = "Pot of Greed",
            SIGNAL = "Construction Train Signal Red", BANDIT = "Kuribandit", BLOCKER = "Gate Blocker", RELAY = "Relay Soul";

    static long count(RealDuel d, int p, String name) {
        return d.e.state().player(p).monsters().stream().filter(c -> c.data.name().equals(name)).count();
    }

    @Test
    void oroshiSummonsFromHandOnlyWithAnotherBlackwingAndOncePerTurn() {
        RealDuel d = main();
        CardInstance a = d.hand(OROSHI, 0), b = d.hand(OROSHI, 0);
        assertFalse(d.submit(0, new Action.ProcedureSummon(a.uid, java.util.List.of(), Action.ANY_ZONE)).accepted(), "sans Aile Noire");
        d.monster(BORA, 0);
        procedure(d, 0, a);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertFalse(d.submit(0, new Action.ProcedureSummon(b.uid, java.util.List.of(), Action.ANY_ZONE)).accepted(), "une fois par tour");
    }

    @Test
    void oroshiAsSynchroMaterialChangesAnyMonsterPosition() {
        RealDuel d = main();
        CardInstance oroshi = d.monster(OROSHI, 0), bora = d.monster(BORA, 0), foe = d.monster(ELF, 1);
        CardInstance arm = extra(d, "Ally of Justice Catastor", 0);                  // niveau 5 = 1 + 4
        d.synchro(0, arm, oroshi, bora);
        fire(d, oroshi, foe);
        finish(d);
        assertEquals(DEF, now(d, foe).position());
    }

    @Test
    void steamLeavesATokenWhenItLeavesTheFieldFaceUp() {
        RealDuel d = main();
        CardInstance steam = d.monster(STEAM, 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, steam));
        assertEquals(1, count(d, 0, "Steam Token"));
    }

    @Test
    void steamRevivesByTributeOncePerDuelAndThenNeedsBlackwingPartners() {
        RealDuel d = main();
        CardInstance steam = d.grave(STEAM, 0), fodder = d.monster(ELF, 0);
        assertTrue(offered(d, 0, steam, "grave_steam"), "depuis le Cimetière");
        d.activate(0, steam, "grave_steam");
        d.choose(fodder);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, steam));
        CardInstance non = d.monster("Sangan", 0), wing = d.monster(BORA, 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(extra(d, ARMED, 0), steam, non)).accepted(), "partenaire non Aile Noire");
        d.synchro(0, extra(d, "Blackwing Armor Master", 0), steam, wing);
        assertEquals(ZoneType.GRAVEYARD, zone(d, steam));
    }

    @Test
    void hurricaneCopiesASynchroAtkUntilEndOfTurn() {
        RealDuel d = main();
        CardInstance t = d.monster(TORNADO, 0), syn = d.monster("Stardust Dragon", 1);
        syn.markProperlySummoned();
        d.activate(0, t, "storm", syn);
        finish(d);
        assertEquals(2500, d.atk(now(d, t)));
        assertFalse(offered(d, 0, t, "storm"));
        d.endTurn();
        assertEquals(0, d.atk(now(d, t)));
    }

    @Test
    void blackSonicFromHandWithExactlyThreeBlackwings() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance sonic = d.hand(SONIC, 0), a = d.monster(BORA, 0), b = d.monster(GALE, 0), c = d.monster(BLIZZARD, 0);
        CardInstance foe = d.monster(ELF, 1), shy = d.monster(BEAVER, 1, DEF);
        attack(d, foe, a);
        d.activate(0, sonic);
        finish(d);
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, shy), "défense : épargnée");
        assertEquals(ZoneType.GRAVEYARD, zone(d, sonic));
    }

    @Test
    void blackSonicNotFromHandWithAnExtraMonster() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance sonic = d.hand(SONIC, 0), a = d.monster(BORA, 0);
        d.monster(GALE, 0);
        d.monster(BLIZZARD, 0);
        d.monster(ELF, 0);
        attack(d, d.monster(ELF, 1), a);
        assertFalse(d.canUse(0, sonic));
    }

    @Test
    void revengeSummonsTwoTokensWhenAWingedBeastDiesInBattle() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance trap = d.setCard(REVENGE, 0), a = d.monster(BORA, 0), foe = d.monster(DRAGON, 1);
        attack(d, foe, a);
        for (int i = 0; i < 20 && !d.canUse(0, trap); i++) d.settleOneForTest();
        d.activate(0, trap);
        finish(d);
        assertEquals(2, count(d, 0, "Blackwing - Black Crest Token"));
    }

    @Test
    void amuletIsFusedBanishesSpellsAndGainsAtkThenRevivesASpellcaster() {
        RealDuel d = main();
        CardInstance poly = d.hand(POLY, 0), magician = d.hand(DM, 0), dragon = d.hand(DRAGON, 0), fusion = extra(d, AMULET, 0);
        CardInstance mine = d.grave(POT, 0), theirs = d.grave(POT, 1);
        d.activate(0, poly);
        for (int i = 0; i < 40; i++) {
            d.passAll();
            if (d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == fusion.uid) break;
            if (!(d.decision() instanceof PendingDecision.SelectCards q)) break;
            var want = java.util.stream.Stream.of(fusion, magician, dragon).map(x -> x.uid).filter(q.candidates()::contains).limit(q.max()).toList();
            d.ok(q.player(), new Action.Select(want.size() < q.min() ? q.candidates().subList(0, q.min()) : want));
        }
        fire(d, fusion, mine, theirs);
        finish(d);
        assertEquals(ZoneType.BANISHED, zone(d, theirs));
        assertEquals(3100, d.atk(now(d, fusion)), "+100 par Magie bannie (le Polymérisation reste)");
    }

    @Test
    void amuletDestroyedBringsBackASpellcaster() {
        RealDuel d = main();
        CardInstance amulet = d.monster(AMULET, 0), magician = d.grave(DM, 0), hole = d.hand("Dark Hole", 0);
        amulet.markProperlySummoned();
        d.activate(0, hole);
        fire(d, amulet, magician);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, magician));
    }

    @Test
    void signalRedBlocksTheAttackAndSurvives() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance red = d.hand(SIGNAL, 0), foe = d.monster(DRAGON, 1);
        attack(d, foe, null);
        fire(d, red);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, red), "indestructible par ce combat");
        assertEquals(8000 - (3000 - 1000), d.lp(0), "en Attaque : dommages");
    }

    @Test
    void kuribanditExcavatesAtTheEndPhaseOfItsNormalSummonTurn() {
        RealDuel d = main();
        CardInstance bandit = d.hand(BANDIT, 0);
        CardInstance pot = d.e.state().moveCard(d.hand(POT, 0), ZoneType.DECK, 0, 0);
        normal(d, 0, bandit);
        d.settle();
        fire(d, bandit);
        finish(d, pot);
        assertEquals(ZoneType.GRAVEYARD, zone(d, bandit));
        assertEquals(ZoneType.HAND, zone(d, pot));
        assertEquals(4, d.e.state().player(0).graveyard().stream().filter(c -> c != bandit && c.uid != bandit.uid).count());
    }

    @Test
    void kuribanditSpecialSummonedDoesNothing() {
        RealDuel d = main();
        CardInstance bandit = d.monster(BANDIT, 0);
        d.endTurn();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bandit));
    }

    @Test
    void gateBlockerProtectsOtherMonstersFromOpponentTargetsOnly() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance blocker = d.monster(BLOCKER, 0), other = d.monster(ELF, 0), mst = d.hand("Book of Moon", 1);
        var offer = d.offer(1, mst).orElseThrow();
        assertFalse(offer.targetCandidates().contains(other.uid));
        assertTrue(offer.targetCandidates().contains(blocker.uid));
    }

    @Test
    void gateBlockerNegatesOpposingFieldSpell() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance umi = field(d, "Umi", 1), fish = d.monster("7 Colored Fish", 1);
        assertEquals(2000, d.atk(fish));
        d.monster(BLOCKER, 0);
        assertEquals(1800, d.atk(fish));
    }

    @Test
    void gateBlockerStopsOpposingCounters() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance citadel = field(d, "Magical Citadel of Endymion", 1), pot = d.hand(POT, 1);
        d.monster(BLOCKER, 0);
        d.activate(1, pot);
        d.settle();
        assertTrue(d.e.viewFor(1).markers().stream().noneMatch(m -> m.uid() == citadel.uid));
    }

    @Test
    void relaySoulShieldsDamageThenLosesTheDuelWhenTheMonsterLeaves() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance relay = d.setCard(RELAY, 0), big = d.hand(ELF, 0), foe = d.monster(DRAGON, 1);
        attack(d, foe, null);
        d.activate(0, relay);
        finish(d, big);
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
        d.endTurn();
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertTrue(d.e.state().isOver());
        assertEquals(1, d.e.state().winner());
    }

    @Test
    void steamUsedAsSynchroMaterialLeavesATokenBehind() {
        RealDuel d = main();
        CardInstance steam = d.monster(STEAM, 0), wing = d.monster(BORA, 0);
        d.synchro(0, extra(d, "Blackwing Armor Master", 0), steam, wing);
        d.settle();
        assertEquals(1, count(d, 0, "Steam Token"), "envoyée pour une Synchro : elle quitte le Terrain face recto");
    }

    @Test
    void revengeIsNotOfferedForAnEffectDestruction() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance trap = d.setCard(REVENGE, 0), hole = d.hand("Dark Hole", 1);
        d.monster(BORA, 0);
        d.activate(1, hole);
        d.settle();
        assertFalse(d.canUse(0, trap));
    }

    @Test
    void gateBlockerLeavesYourOwnFieldSpellAndCountersAlone() {
        RealDuel d = main();
        CardInstance citadel = field(d, "Magical Citadel of Endymion", 0), umi = d.monster("7 Colored Fish", 0), pot = d.hand(POT, 0);
        d.monster(BLOCKER, 0);
        d.activate(0, pot);
        d.settle();
        assertTrue(d.e.viewFor(0).markers().stream().anyMatch(m -> m.uid() == citadel.uid), "le contrôleur de Gate Blocker place ses Compteurs");
    }

    @Test
    void relaySoulFacedDownLosesItsProtectionAndNeverEndsTheDuel() {
        RealDuel d = main();
        CardInstance relay = d.setCard(RELAY, 0), big = d.hand(ELF, 0), book = d.hand("Book of Moon", 0);
        d.activate(0, relay);
        finish(d, big);
        d.activate(0, book, big);
        finish(d);
        d.endTurn();
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.settle();
        assertFalse(d.e.state().isOver());
    }

    @Test
    void relaySoulBouncedToTheHandAlsoLosesTheDuel() {
        RealDuel d = main();
        CardInstance relay = d.setCard(RELAY, 0), big = d.hand(ELF, 0);
        d.activate(0, relay);
        finish(d, big);
        CardInstance bounce = d.hand("Giant Trunade", 0), back = d.setCard("Compulsory Evacuation Device", 0);
        d.endTurn();
        d.endTurn();
        d.activate(0, back, big);
        d.passAll();
        assertTrue(d.e.state().isOver());
        assertEquals(1, d.e.state().winner());
    }

    @Test
    void oroshiGraveEffectOnlyForSynchroMaterial() {
        RealDuel d = main();
        CardInstance oroshi = d.monster(OROSHI, 0), hole = d.hand("Dark Hole", 0);
        d.monster(ELF, 1);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, oroshi));
        assertFalse(offered(d, 0, oroshi, "grave_squall"));
    }

    @Test
    void amuletDestroyedWithoutSpellcasterOffersNothing() {
        RealDuel d = main();
        CardInstance amulet = d.monster(AMULET, 0), hole = d.hand("Dark Hole", 0);
        amulet.markProperlySummoned();
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, amulet));
    }
}
