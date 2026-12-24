package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Raging Battle, lot G. */
class RgbtGTest {

    private static boolean tryProc(RealDuel d, int p, CardInstance c, CardInstance... mats) {
        return d.submit(p, new Action.ProcedureSummon(c.uid, Arrays.stream(mats).map(x -> x.uid).toList(), Action.ANY_ZONE)).accepted();
    }

    private static void select(RealDuel d, int... uids) {
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        var s = (PendingDecision.SelectCards) d.decision();
        d.ok(s.player(), new Action.Select(Arrays.stream(uids).boxed().toList()));
    }

    private static int level(RealDuel d, CardInstance c) { return d.e.effectiveLevel(now(d, c)); }

    private static void emptyDeck(RealDuel d, int p) {
        for (CardInstance c : List.copyOf(d.e.state().player(p).deck())) d.e.state().moveCard(c, ZoneType.BANISHED, p, -1);
    }

    @Test
    void levelRetunerLowersByOneOrTwo() {
        for (int choice : new int[]{0, 1}) {
            RealDuel d = turn(3);
            CardInstance m = d.monster("Summoned Skull", 0), trap = d.setCard("Level Retuner", 0);
            d.activate(0, trap, m);
            d.passAll();
            PgdBatchATest.option(d, choice == 0 ? "ygocraft.option.level_one" : "ygocraft.option.level_two");
            d.settle();
            assertEquals(6 - 1 - choice, level(d, m));
            d.advanceTo(5, Phase.MAIN1);
            assertEquals(6 - 1 - choice, level(d, m), "permanent");
        }
    }

    @Test
    void levelRetunerNeedsALevelToLower() {
        RealDuel d = turn(3);
        d.monster("Kuriboh", 0);
        CardInstance trap = d.setCard("Level Retuner", 0);
        assertFalse(d.canUse(0, trap));
        d.monster("Summoned Skull", 1);
        assertFalse(d.canUse(0, trap), "seulement les vôtres");
    }

    @Test
    void brainGolemNegatesLightMonstersAndAttacksAgain() {
        RealDuel d = turn(3);
        CardInstance golem = d.monster("Brain Golem", 0);
        CardInstance light = d.monster("Mystical Elf", 1), other = d.monster("Kuriboh", 1), third = d.monster("Sangan", 1);
        attack(d, golem, light);
        d.settle();
        d.ok(0, new Action.DeclareAttack(golem.uid, other.uid));
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(golem.uid, third.uid)).accepted());
    }

    @Test
    void brainGolemDoesNotAttackAgainAfterANonLight() {
        RealDuel d = turn(3);
        CardInstance golem = d.monster("Brain Golem", 0), a = d.monster("Sangan", 1), b = d.monster("Sangan", 1);
        attack(d, golem, a);
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(golem.uid, b.uid)).accepted());
    }

    @Test
    void brainGolemNegatesAFaceUpLightEffect() {
        RealDuel d = turn(3);
        CardInstance breaker = d.monster("Marshmallon", 1);          // LUMIÈRE, indestructible au combat
        CardInstance golem = d.monster("Brain Golem", 0);
        attack(d, golem, breaker);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, breaker));
    }

    @Test
    void minoanSplitsIntoTwoBeastWarriors() {
        RealDuel d = turn(3);
        CardInstance minoan = d.monster("Minoan Centaur", 0);
        d.activate(0, minoan);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        d.ok(0, new Action.Select(q.candidates().subList(0, 2)));
        select(d, 0);
        select(d, 0);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, minoan));
        assertEquals(2, d.e.state().player(0).monsters().size());
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(a -> a.targetCandidates().contains(minoan.uid)).orElse(false), "jamais Invoqué Spécialement");
    }

    @Test
    void gigastoneNeedsTwoEarthBanishedAndBlowsUpSpellTraps() {
        RealDuel d = turn(3);
        CardInstance giga = d.hand("Gigastone Omega", 0);
        CardInstance a = d.grave("Beaver Warrior", 0), b = d.grave("Celtic Guardian", 0);
        assertFalse(tryNormal(d, 0, giga));
        assertTrue(tryProc(d, 0, giga));
        select(d, a.uid, b.uid);
        select(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, giga));
        assertEquals(ZoneType.BANISHED, zone(d, a));
        CardInstance t1 = d.setCard("Trap Hole", 1), mine = d.setCard("Trap Hole", 0);
        CardInstance fissure = d.hand("Fissure", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, fissure);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, giga));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine), "les vôtres restent");
        assertEquals(ZoneType.GRAVEYARD, zone(d, t1), "celles de l'adversaire");
    }

    @Test
    void gigastoneDestroyedByTheOpponentEffectDestroysTheirSpellTraps() {
        RealDuel d = turn(3);
        CardInstance giga = d.monster("Gigastone Omega", 0), mine = d.setCard("Trap Hole", 0);
        CardInstance t1 = d.setCard("Trap Hole", 1), t2 = d.setCard("Mirror Force", 1);
        CardInstance tribute = d.hand("Tribute to the Doomed", 1);
        d.hand("Kuriboh", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, tribute, giga);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, giga));
        assertEquals(ZoneType.GRAVEYARD, zone(d, t1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, t2));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine));
    }

    @Test
    void gigastoneDestroyedByBattleDoesNothing() {
        RealDuel d = turn(3);
        CardInstance giga = d.monster("Gigastone Omega", 0), foe = d.monster("Summoned Skull", 1), t1 = d.setCard("Trap Hole", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(foe.uid, giga.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, giga));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, t1));
    }

    @Test
    void lavaDragonSummonsFromHandAndGraveOnlyInDefense() {
        RealDuel d = turn(3);
        CardInstance lava = d.monster("Lava Dragon", 0);
        CardInstance fromHand = d.hand("Petit Dragon", 0), fromGrave = d.grave("Baby Dragon", 0);
        assertFalse(d.canUse(0, lava), "en Attaque");
        lava.setPosition(DEF);
        d.activate(0, lava);
        d.passAll();
        select(d, fromHand.uid);
        select(d, fromGrave.uid);
        select(d, 0);
        select(d, 0);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, lava));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fromHand));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fromGrave));
    }

    @Test
    void vanguardFeedsOnDragons() {
        RealDuel d = turn(3);
        CardInstance v = d.monster("Vanguard of the Dragon", 0), dragon = d.hand("Baby Dragon", 0);
        d.hand("Kuriboh", 0);
        d.activate(0, v);
        select(d, dragon.uid);
        d.settle();
        assertEquals(2000, d.atk(v));
        assertFalse(d.canUse(0, v), "plus de Dragon en main");
    }

    @Test
    void vanguardSentByTheOpponentRevivesANormalDragon() {
        RealDuel d = turn(3);
        CardInstance v = d.monster("Vanguard of the Dragon", 0), mine = d.grave("Baby Dragon", 0), theirs = d.grave("Petit Dragon", 1);
        CardInstance effect = d.grave("Lord of D.", 0);
        CardInstance fissure = d.hand("Fissure", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, fissure);
        d.toTrigger(v);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertTrue(t.trigger().targetCandidates().containsAll(List.of(mine.uid, theirs.uid)));
        assertFalse(t.trigger().targetCandidates().contains(effect.uid));
        d.ok(0, new Action.Activate(v.uid, t.trigger().effectKey(), List.of(theirs.uid)));
        d.passAll();
        select(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, theirs));
        assertEquals(0, now(d, theirs).controller());
    }

    @Test
    void vanguardDestroyedByYourOwnEffectDoesNothing() {
        RealDuel d = turn(3);
        CardInstance v = d.monster("Vanguard of the Dragon", 0);
        d.grave("Baby Dragon", 0);
        CardInstance tribute = d.hand("Tribute to the Doomed", 0);
        d.hand("Kuriboh", 0);
        d.activate(0, tribute, v);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, v));
        assertEquals(1, d.e.state().player(0).monsters().size() + 1);
    }

    @Test
    void gbHunterKeepsFieldCardsOutOfTheDeck() {
        for (boolean hunter : new boolean[]{true, false}) {
            RealDuel d = turn(3);
            if (hunter) d.monster("G.B. Hunter", 0);
            CardInstance foe = d.monster("Celtic Guardian", 1);
            CardInstance spell = d.hand("Phoenix Wing Wind Blast", 0);
            CardInstance blast = d.setCard("Phoenix Wing Wind Blast", 0);
            d.activate(0, blast, foe);
            d.settle();
            assertEquals(hunter, d.onField(1, "Celtic Guardian") != null);
            assertEquals(!hunter, d.e.state().player(1).deck().stream().anyMatch(c -> c.data.name().equals("Celtic Guardian")));
        }
    }

    @Test
    void immortalRulerFetchesZombieWorld() {
        RealDuel d = turn(3);
        CardInstance ruler = d.monster("Immortal Ruler", 0);
        assertFalse(d.canUse(0, ruler), "pas de Zombie World");
        CardInstance world = d.grave("Zombie World", 0);
        d.activate(0, ruler, world);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, world));
        assertEquals(ZoneType.GRAVEYARD, zone(d, ruler));
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(a -> a.targetCandidates().contains(ruler.uid)).orElse(false));
    }

    @Test
    void hardenedArmedDragonSummonsAndProtectsItsTributeSummon() {
        RealDuel d = turn(3);
        CardInstance hard = d.hand("Hardened Armed Dragon", 0), small = d.hand("Summoned Skull", 0);
        assertFalse(tryProc(d, 0, hard), "Niveau 6 : insuffisant");
        CardInstance big = d.hand("Blue-Eyes White Dragon", 0);
        assertTrue(tryProc(d, 0, hard));
        select(d, big.uid);
        select(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hard));
        assertEquals(ZoneType.GRAVEYARD, zone(d, big));
        CardInstance second = d.monster("Kuriboh", 0), boss = d.hand("Blue-Eyes White Dragon", 0);
        normal(d, 0, boss, hard, second);
        d.settle();
        CardInstance tribute = d.hand("Tribute to the Doomed", 1);
        d.hand("Kuriboh", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, tribute, boss);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, boss));
    }

    @Test
    void hardenedArmedDragonDoesNotProtectLevel6() {
        RealDuel d = turn(3);
        CardInstance hard = d.monster("Hardened Armed Dragon", 0), skull = d.hand("Summoned Skull", 0);
        normal(d, 0, skull, hard);
        d.settle();
        CardInstance fissure = d.hand("Fissure", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, fissure);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
    }

    @Test
    void beastStrikerCallsMojaOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance striker = d.monster("Beast Striker", 0);
        d.deck("Moja", 0);
        d.deck("Moja", 0);
        CardInstance cost = d.hand("Kuriboh", 0);
        d.hand("Kuriboh", 0);
        d.activate(0, striker);
        select(d, cost.uid);
        d.passAll();
        select(d, ((PendingDecision.SelectCards) d.decision()).candidates().getFirst());
        select(d, 0);
        d.settle();
        assertNotNull(d.onField(0, "Moja"));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertFalse(d.canUse(0, striker));
    }

    @Test
    void kingOfTheBeastsNeedsAMojaAndIsAlone() {
        for (boolean fromGrave : new boolean[]{false, true}) {
            RealDuel d = turn(3);
            CardInstance king = fromGrave ? d.grave("King of the Beasts", 0) : d.hand("King of the Beasts", 0);
            assertFalse(d.canUse(0, king));
            CardInstance moja = d.monster("Moja", 0);
            d.activate(0, king);
            select(d, moja.uid);
            d.passAll();
            select(d, 0);
            d.settle();
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, king));
            d.monster("Moja", 0);
            CardInstance second = d.hand("King of the Beasts", 0);
            assertFalse(d.canUse(0, second), "un seul face recto sur le Terrain");
        }
    }

    @Test
    void mindTrustReturnsASmallEnoughTuner() {
        RealDuel d = turn(3);
        CardInstance trust = d.hand("Mind Trust", 0), big = d.monster("Summoned Skull", 0);
        d.monster("Kuriboh", 0);
        assertFalse(d.canUse(0, trust), "aucun Syntoniseur au Cimetière");
        CardInstance tuner3 = d.grave("Junk Synchron", 0), tuner4 = d.grave("Debris Dragon", 0);
        d.activate(0, trust);
        d.passAll();
        for (int i = 0; i < 3 && d.decision() instanceof PendingDecision.SelectCards s; i++)
            d.ok(s.player(), new Action.Select(List.of(s.candidates().contains(big.uid) ? big.uid : s.candidates().getFirst())));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, big));
        assertEquals(ZoneType.HAND, zone(d, tuner3));
        assertEquals(ZoneType.GRAVEYARD, zone(d, tuner4), "Niveau 4 > 6 / 2");
    }

    @Test
    void urgentSynthesisReturnsTheCoreAndSummons() {
        RealDuel d = turn(3);
        CardInstance syn = d.hand("Urgent Synthesis", 0);
        CardInstance ice = d.hand("Koa'ki Meiru Ice", 0);
        assertFalse(d.canUse(0, syn), "pas d'Iron Core au Cimetière");
        d.grave("Iron Core of Koa'ki Meiru", 0);
        d.activate(0, syn);
        d.passAll();
        select(d, ice.uid);
        select(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ice));
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals("Iron Core of Koa'ki Meiru")));
    }

    @Test
    void naturalTuneMakesANormalMonsterATuner() {
        RealDuel d = turn(3);
        CardInstance m = d.monster("Celtic Guardian", 0), partner = d.monster("Kuriboh", 0), fx = d.monster("Sangan", 0);
        CardInstance tune = d.hand("Natural Tune", 0), synchro = extra(d, "Magical Android", 0);
        assertEquals(List.of(m.uid), d.offer(0, tune).orElseThrow().targetCandidates(), "seulement les Monstres Normaux de Niveau 4 ou moins");
        d.activate(0, tune, m);
        d.settle();
        assertTrue(d.e.synchroOptions(0).stream().anyMatch(o -> o.materialUids().contains(m.uid) && o.materialUids().contains(partner.uid)));
    }

    @Test
    void gigastoneCannotBeRevived() {
        RealDuel d = turn(3);
        CardInstance giga = d.grave("Gigastone Omega", 0), other = d.grave("Celtic Guardian", 0), reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).orElseThrow().targetCandidates().contains(giga.uid));
    }
}
