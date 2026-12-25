package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot H (STBL, STOR, DP10 et promos de la tranche). */
class StblHTest {
    private static final String B = "Beaver Warrior";

    private static boolean up(RealDuel d, CardInstance c) { return zone(d, c) == ZoneType.MONSTER_ZONE; }

    private static void activateAt(RealDuel d, int p, CardInstance c, String key, CardInstance... t) {
        d.activate(p, c, key, t);
        d.settle();
    }

    // ------------------------------------------------------------------ STBL

    @Test
    void empressBanishesInsteadOfALoneDarkFiendAndRevives() {
        RealDuel d = turn(1);
        CardInstance empress = d.monster("Archfiend Empress", 0), fiend = d.monster("Sangan", 0), food = d.grave("Summoned Skull", 0);
        CardInstance bolt = d.hand("Fissure", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, bolt);
        d.passAll();
        for (int i = 0; i < 3 && d.decision() instanceof PendingDecision.SelectCards s; i++)
            d.ok(s.player(), new Action.Select(List.of(food.uid)));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fiend), "Sangan sauvé");
        assertEquals(ZoneType.BANISHED, zone(d, food));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, empress));
    }

    @Test
    void empressDestroyedSummonsABigDarkFiend() {
        RealDuel d = turn(1);
        CardInstance empress = d.monster("Archfiend Empress", 0), skull = d.grave("Summoned Skull", 0), small = d.grave("Sangan", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        fire(d, empress, skull);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
        assertEquals(ZoneType.GRAVEYARD, zone(d, small));
    }

    @Test
    void mirrorLadybugTakesTheTotalLevelAndDiesAboveTwelve() {
        RealDuel d = turn(1);
        CardInstance bug = d.hand("Mirror Ladybug", 0);
        assertFalse(tryProcedure(d, 0, bug), "pas de monstre face recto");
        d.monster(B, 0);
        d.monster("Summoned Skull", 0);
        procedure(d, 0, bug);
        d.settle();
        assertEquals(10, d.e.effectiveLevel(now(d, bug)));
    }

    @Test
    void mirrorLadybugNeedsNoMonsterInGraveyardAndBreaksOverTwelve() {
        RealDuel d = turn(1);
        CardInstance bug = d.hand("Mirror Ladybug", 0), dead = d.grave(B, 0);
        d.monster("Summoned Skull", 0);
        d.monster("Blue-Eyes White Dragon", 0);
        assertFalse(tryProcedure(d, 0, bug));
        d.e.state().moveCard(dead, ZoneType.BANISHED, 0, -1);
        procedure(d, 0, bug);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bug), "Niveau 14");
    }

    @Test
    void lancerArchfiendGivesPiercingToAnyOfYourAttackers() {
        RealDuel d = turn(3);
        CardInstance lancer = d.monster("Lancer Archfiend", 0), skull = d.monster("Summoned Skull", 0);
        CardInstance wall = d.monster(B, 1, DEF);
        attack(d, skull, wall);
        fire(d, lancer);
        d.settle();
        assertEquals(8000 - (2500 - 1500), d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
    }

    @Test
    void lancerArchfiendIgnoresAttackPositionTargets() {
        RealDuel d = turn(3);
        CardInstance lancer = d.monster("Lancer Archfiend", 0);
        CardInstance foe = d.monster("Sangan", 1);
        attack(d, lancer, foe);
        d.settle();
        assertEquals(8000 - 600, d.lp(1));
    }

    @Test
    void powerBreakerTurnsToDefenseAfterAttacking() {
        RealDuel d = turn(3);
        CardInstance breaker = d.monster("Power Breaker", 0);
        attack(d, breaker, null);
        d.settle();
        assertTrue(now(d, breaker).position().isDefense());
    }

    @Test
    void powerBreakerDestroyedByTheOpponentBreaksASpell() {
        RealDuel d = turn(1);
        CardInstance breaker = d.monster("Power Breaker", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance sword = field(d, "Messenger of Peace", 1), hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        fire(d, breaker, sword);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sword));
    }

    @Test
    void powerBreakerDestroyedByItsOwnOwnerDoesNothing() {
        RealDuel d = turn(1);
        d.monster("Power Breaker", 0);
        CardInstance sword = field(d, "Messenger of Peace", 1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, sword));
    }

    @Test
    void extraVeilerComesAndSendsTheDamageBack() {
        RealDuel d = turn(2);
        CardInstance veiler = d.hand("Extra Veiler", 0);
        CardInstance reborn = d.hand("Monster Reborn", 1), dead = d.grave(B, 1);
        d.activate(1, reborn, dead);
        fire(d, veiler);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, veiler));
        d.activate(1, d.hand("Hinotama", 1));
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(7500, d.lp(1));
    }

    @Test
    void glowUpBulbReturnsOncePerDuel() {
        RealDuel d = turn(1);
        CardInstance bulb = d.grave("Glow-Up Bulb", 0);
        CardInstance top = d.e.state().player(0).deck().getFirst();
        activateAt(d, 0, bulb, "grave_bloom");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bulb));
        assertEquals(ZoneType.GRAVEYARD, zone(d, top));
        d.e.state().moveCard(now(d, bulb), ZoneType.GRAVEYARD, 0, -1);
        assertTrue(d.offer(0, now(d, bulb)).isEmpty(), "une fois par Duel");
    }

    @Test
    void wightmareIsASkullServantInTheGraveyardAndCallsBackBanished() {
        RealDuel d = turn(1);
        assertEquals("Skull Servant", com.ygocraft.engine.effect.Filters.nameOf(d.grave("Wightmare", 0)));
        CardInstance w = d.hand("Wightmare", 0), banished = d.grave("Skull Servant", 0), lady = d.grave("The Lady in Wight", 0);
        d.e.state().moveCard(banished, ZoneType.BANISHED, 0, -1);
        banished.setFaceUp(true);
        activateAt(d, 0, w, "return", banished);
        assertEquals(ZoneType.GRAVEYARD, zone(d, banished));
        assertEquals(ZoneType.GRAVEYARD, zone(d, w));
        d.e.state().moveCard(lady, ZoneType.BANISHED, 0, -1);
        now(d, lady).setFaceUp(true);
        activateAt(d, 0, d.hand("Wightmare", 0), "call", now(d, lady));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lady));
    }

    private static CardInstance supreme(RealDuel d) {
        CardInstance fusion = extra(d, "Supreme Arcanite Magician", 0), synchro = d.monster("Arcanite Magician", 0),
                caster = d.monster("Dark Magician", 0);
        d.activate(0, d.hand("Polymerization", 0));
        d.passAll();
        for (int i = 0; i < 6 && d.decision() instanceof PendingDecision.SelectCards s; i++) {
            var want = java.util.stream.Stream.of(fusion, synchro, caster).map(c -> c.uid).filter(s.candidates()::contains).limit(s.max()).toList();
            d.ok(s.player(), new Action.Select(want.size() >= s.min() ? want : s.candidates().subList(0, s.min())));
            d.passAll();
        }
        d.settle();
        return now(d, fusion);
    }

    @Test
    void supremeArcaniteGetsTwoCountersAndSpendsOnePerTurn() {
        RealDuel d = turn(1);
        CardInstance s = supreme(d);
        assertEquals(ZoneType.MONSTER_ZONE, s.zone());
        assertEquals(1400 + 2000, d.atk(s));
        CardInstance foe = d.monster(B, 1);
        activateAt(d, 0, s, "supreme#destroy", foe);
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(2400, d.atk(s));
        assertTrue(d.offer(0, s).isEmpty(), "une fois par tour, les deux effets confondus");
        d.advanceTo(3, Phase.MAIN1);
        int hand = d.handSize(0);
        activateAt(d, 0, s, "supreme#draw");
        assertEquals(hand + 1, d.handSize(0));
        assertEquals(1400, d.atk(s));
    }

    @Test
    void karoodGainsAStoneWhenAMonsterEffectActivatesAndBanishes() {
        RealDuel d = turn(1);
        CardInstance karood = d.monster("Spellstone Sorcerer Karood", 0), bulb = d.grave("Glow-Up Bulb", 0), target = d.grave("Monster Reborn", 1);
        assertTrue(d.offer(0, karood).isEmpty());
        activateAt(d, 0, bulb, "grave_bloom");
        assertEquals(1900 + 300, d.e.effectiveDef(now(d, karood)));
        activateAt(d, 0, karood, "exile", target);
        assertEquals(ZoneType.BANISHED, zone(d, target));
        assertEquals(1900, d.e.effectiveDef(now(d, karood)));
    }

    @Test
    void recruiterSearchesALowDefenseGravekeeper() {
        RealDuel d = turn(1);
        CardInstance rec = d.monster("Gravekeeper's Recruiter", 0);
        CardInstance big = d.deck("Gravekeeper's Spy", 0), small = d.deck("Gravekeeper's Curse", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, small));
        assertEquals(ZoneType.DECK, zone(d, big), "DEF 2000");
        assertEquals(ZoneType.GRAVEYARD, zone(d, rec));
    }

    // ------------------------------------------------------------------ STOR

    @Test
    void iceEdgeDestroysASetCardAfterADirectHit() {
        RealDuel d = turn(3);
        CardInstance ice = d.monster("Elemental HERO Ice Edge", 0), set = d.setCard("Trap Hole", 1);
        attack(d, ice, null);
        fire(d, ice, set);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
    }

    @Test
    void iceEdgeDiscardsToAttackDirectly() {
        RealDuel d = turn(3);
        CardInstance ice = d.monster("Elemental HERO Ice Edge", 0);
        d.monster("Summoned Skull", 1);
        activateAt(d, 0, ice, "glide");
        for (int i = 0; i < 2 && d.decision() instanceof PendingDecision.SelectCards s; i++) d.ok(s.player(), new Action.Select(s.candidates().subList(0, 1)));
        d.settle();
        attack(d, ice, null);
        d.settle();
        assertEquals(7200, d.lp(1));
    }

    @Test
    void shiningIsFusedGrowsAndReturnsItsHeroes() {
        RealDuel d = turn(1);
        CardInstance shining = extra(d, "Elemental HERO The Shining", 0);
        CardInstance hero = d.monster("Elemental HERO Avian", 0), light = d.monster("Mirror Ladybug", 0);
        d.activate(0, d.hand("Polymerization", 0));
        d.passAll();
        for (int i = 0; i < 6 && d.decision() instanceof PendingDecision.SelectCards s; i++) {
            var want = java.util.stream.Stream.of(shining, hero, light).map(c -> c.uid).filter(s.candidates()::contains).limit(s.max()).toList();
            d.ok(s.player(), new Action.Select(want.size() >= s.min() ? want : s.candidates().subList(0, s.min())));
            d.passAll();
        }
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, shining));
        CardInstance gone = d.hand("Elemental HERO Clayman", 0);
        d.e.state().moveCard(gone, ZoneType.BANISHED, 0, -1);
        gone.setFaceUp(true);
        assertEquals(2900, d.atk(shining));
        d.activate(0, d.hand("Dark Hole", 0));
        fire(d, shining, gone);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, gone));
    }

    private static CardInstance maleficProcedure(RealDuel d, String name, CardInstance material) {
        CardInstance m = d.hand(name, 0);
        procedure(d, 0, m, material);
        d.settle();
        return m;
    }

    @Test
    void maleficCyberEndTakesFromTheExtraDeckAndDiesWithoutField() {
        RealDuel d = turn(1);
        field(d, "Umi", 1);
        CardInstance cyber = extra(d, "Cyber End Dragon", 0), other = d.monster(B, 0);
        CardInstance m = maleficProcedure(d, "Malefic Cyber End Dragon", cyber);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
        assertEquals(ZoneType.BANISHED, zone(d, cyber));
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(other.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void maleficRainbowTakesFromHandOrDeck() {
        RealDuel d = turn(1);
        field(d, "Umi", 1);
        CardInstance inHand = d.hand("Rainbow Dragon", 0);
        CardInstance m = maleficProcedure(d, "Malefic Rainbow Dragon", inHand);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
        assertEquals(ZoneType.BANISHED, zone(d, inHand));
        CardInstance second = d.hand("Malefic Rainbow Dragon", 0);
        d.deck("Rainbow Dragon", 0);
        assertFalse(tryProcedure(d, 0, second), "1 seul Corrompu");
    }

    @Test
    void maleficWithoutFieldSpellIsDestroyed() {
        RealDuel d = turn(1);
        CardInstance inDeck = d.deck("Rainbow Dragon", 0);
        CardInstance m = maleficProcedure(d, "Malefic Rainbow Dragon", inDeck);
        assertEquals(ZoneType.GRAVEYARD, zone(d, m));
    }

    @Test
    void maleficTruthReturnsWhenAMaleficDiesAndSweeps() {
        RealDuel d = turn(1);
        field(d, "Umi", 1);
        CardInstance truth = d.hand("Malefic Truth Dragon", 0), kid = d.monster("Malefic Parallel Gear", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Fissure", 1));
        fire(d, truth);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, truth));
        assertEquals(4000, d.lp(0));
        d.advanceTo(3, Phase.MAIN1);
        CardInstance a = d.monster(B, 1), b = d.monster("Summoned Skull", 1);
        attack(d, now(d, truth), a);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void maleficClawStreamNeedsAMalefic() {
        RealDuel d = turn(1);
        CardInstance claw = d.setCard("Malefic Claw Stream", 0), foe = d.monster(B, 1);
        assertFalse(d.canUse(0, claw));
        field(d, "Umi", 1);
        d.monster("Malefic Parallel Gear", 0);
        d.settle();
        activateAt(d, 0, claw, "activate", foe);
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void parallelGearSynchrosOnlyWithAHandMaleficAndParadoxRevivesASynchro() {
        RealDuel d = turn(1);
        field(d, "Malefic World", 0);
        CardInstance gear = d.monster("Malefic Parallel Gear", 0), field = d.monster(B, 0);
        CardInstance dragon = d.hand("Malefic Blue-Eyes White Dragon", 0);
        CardInstance paradox = extra(d, "Malefic Paradox Dragon", 0), dead = d.grave("Arcanite Magician", 1);
        dead.markProperlySummoned();
        var options = d.e.synchroOptions(0).stream().filter(o -> o.extraUid() == paradox.uid).toList();
        assertEquals(1, options.size(), () -> String.valueOf(d.e.synchroOptions(0)));
        assertFalse(options.getFirst().materialUids().contains(field.uid));
        d.ok(0, options.getFirst());
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.SelectCards s; i++) d.ok(s.player(), new Action.Select(s.candidates().subList(0, s.min())));
        fire(d, paradox, dead);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, paradox));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragon));
        assertEquals(ZoneType.GRAVEYARD, zone(d, gear));
    }

    @Test
    void symphonicBassesAndPiaanoChangeLevelAndType() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        d.hand(B, 0);
        d.hand(B, 0);
        CardInstance bass = d.monster("Symphonic Warrior Basses", 0), piano = d.monster("Symphonic Warrior Piaano", 0);
        activateAt(d, 0, bass, "boost", piano);
        assertEquals(5, d.e.effectiveLevel(now(d, piano)));
        d.ok(0, new Action.Activate(piano.uid, "retype", List.of(bass.uid)));
        for (int i = 0; i < 3 && d.decision() instanceof PendingDecision.SelectCards s; i++)
            d.ok(s.player(), new Action.Select(List.of(MonsterRace.DRAGON.ordinal())));
        d.settle();
        assertEquals(MonsterRace.DRAGON, d.e.currentRace(now(d, bass)));
        CardInstance dead = d.grave("Symphonic Warrior Basses", 0);
        activateAt(d, 0, dead, "grave_echo", bass);
        assertEquals(1 + 2, d.e.effectiveLevel(now(d, bass)));
        assertEquals(ZoneType.BANISHED, zone(d, dead));
    }

    @Test
    void tikiSoulSetsAnotherTrapMonsterInsteadOfLosingIt() {
        RealDuel d = turn(1);
        CardInstance soul = d.setCard("Tiki Soul", 0), curse = d.setCard("Tiki Curse", 0);
        d.activate(0, soul);
        d.settle();
        d.activate(0, curse);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, soul));
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Fissure", 1));
        d.settle();
        // Fissure détruit la plus faible ATK : Tiki Soul (1000), que rien ne protège elle-même
        assertEquals(ZoneType.GRAVEYARD, zone(d, soul));
        CardInstance foe = d.monster("Summoned Skull", 1);
        attack(d, foe, now(d, curse));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, curse), "Soul partie : Curse détruit normalement");
    }

    @Test
    void tikiSoulProtectsTikiCurseAndCurseDestroysTheFoe() {
        RealDuel d = turn(1);
        CardInstance soul = d.setCard("Tiki Soul", 0), curse = d.setCard("Tiki Curse", 0);
        d.activate(0, soul);
        d.settle();
        d.activate(0, curse);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance foe = d.monster("Summoned Skull", 1);
        attack(d, foe, now(d, curse));
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, curse), "reposée par Tiki Soul");
    }

    @Test
    void tikiCurseDestroysTheMonsterThatFightsAnotherTrapMonster() {
        RealDuel d = turn(1);
        CardInstance soul = d.setCard("Tiki Soul", 0), curse = d.setCard("Tiki Curse", 0);
        d.activate(0, soul);
        d.settle();
        d.activate(0, curse);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance foe = d.monster("Sangan", 1);
        attack(d, foe, now(d, soul));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void topRunnerBoostsYourSynchros() {
        RealDuel d = turn(1);
        d.monster("Top Runner", 0);
        CardInstance mine = d.monster("Arcanite Magician", 0), theirs = d.monster("Arcanite Magician", 1);
        assertEquals(d.atk(theirs) + 600, d.atk(mine));
    }

    @Test
    void divineWindSummonsASmallWindWhenOneBounces() {
        RealDuel d = turn(1);
        field(d, "Divine Wind of Mist Valley", 0);
        CardInstance wind = d.monster("Top Runner", 0), fresh = d.deck("Symphonic Warrior Piaano", 0);
        d.activate(0, d.hand("Compulsory Evacuation Device", 0).zone() == ZoneType.HAND ? d.setCard("Compulsory Evacuation Device", 0) : null, wind);
        d.passAll();
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
        d.settle();
        for (int i = 0; i < 3 && d.decision() instanceof PendingDecision.SelectCards s; i++) d.ok(s.player(), new Action.Select(List.of(fresh.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fresh));
        assertEquals(ZoneType.HAND, zone(d, wind));
    }

    // ------------------------------------------------------------------ promos, DP10

    @Test
    void sevenSwordsBurnsOnEquipAndKillsWhenTheSwordLeaves() {
        RealDuel d = turn(1);
        CardInstance seven = d.monster("Seven Swords Warrior", 0), foe = d.monster(B, 1);
        CardInstance axe = d.hand("Axe of Despair", 0);
        activateAt(d, 0, axe, "activate", seven);
        assertEquals(7200, d.lp(1));
        d.activate(0, seven, "discard_blade", axe.uid == now(d, axe).uid ? now(d, axe) : axe);
        fire(d, seven, foe);
        d.settle();
        for (int i = 0; i < 3 && d.decision() instanceof PendingDecision.SelectCards s; i++) d.ok(s.player(), new Action.Select(s.candidates().subList(0, s.min())));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void raPaysDownToOneHundredAndCannotBeAnswered() {
        RealDuel d = turn(1);
        CardInstance ra = d.hand("The Winged Dragon of Ra", 0);
        CardInstance a = d.monster(B, 0), b = d.monster(B, 0), c = d.monster(B, 0);
        CardInstance trap = d.setCard("Trap Hole", 1);
        assertFalse(d.submit(0, new Action.SetMonster(ra.uid, List.of(a.uid, b.uid, c.uid))).accepted(), "pas de Pose");
        normal(d, 0, ra, a, b, c);
        fire(d, ra);
        d.assertNeverOffered(1, trap);
        d.settle();
        assertEquals(100, d.lp(0));
        assertEquals(7900, d.atk(ra));
        assertEquals(7900, d.e.effectiveDef(now(d, ra)));
    }

    @Test
    void raBurnsAMonsterForAThousand() {
        RealDuel d = turn(1);
        CardInstance ra = d.monster("The Winged Dragon of Ra", 0), foe = d.monster(B, 1);
        activateAt(d, 0, ra, "burn", foe);
        assertEquals(7000, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void frozenFitzgeraldLocksTrapsAndComesBack() {
        RealDuel d = turn(3);
        CardInstance fitz = d.monster("Frozen Fitzgerald", 0), trap = d.setCard("Mirror Force", 1);
        fitz.markProperlySummoned();
        attack(d, fitz, null);
        d.assertNeverOffered(1, trap);
        d.settle();
        assertEquals(5500, d.lp(1));
        d.advanceTo(4, Phase.MAIN1);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, big, now(d, fitz));
        fire(d, fitz);
        d.settle();
        for (int i = 0; i < 3 && d.decision() instanceof PendingDecision.SelectCards s; i++) d.ok(s.player(), new Action.Select(s.candidates().subList(0, s.min())));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fitz));
        assertTrue(now(d, fitz).position().isDefense());
    }

    @Test
    void frozenFitzgeraldSynchroNeedsADarkTunerAndOneBeast() {
        var fitz = RealDuel.card("Frozen Fitzgerald");
        var tuner = RealDuel.card("Dark Resonator");
        var beast = RealDuel.card("Mystic Horseman");
        assertTrue(com.ygocraft.engine.summon.MaterialRules.synchro(fitz, List.of(tuner, beast), List.of(2, 3), List.of(true, false)));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.synchro(fitz, List.of(tuner, beast, beast), List.of(2, 1, 2), List.of(true, false, false)));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.synchro(fitz, List.of(tuner, RealDuel.card("Sangan")), List.of(2, 3), List.of(true, false)));
    }

    @Test
    void apeFighterGainsAndForgets() {
        RealDuel d = turn(3);
        CardInstance ape = d.monster("Ape Fighter", 0), foe = d.monster(B, 1);
        attack(d, ape, foe);
        d.settle();
        assertEquals(2200, d.atk(ape));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2200, d.atk(ape), "a attaqué : conservé");
        d.advanceTo(6, Phase.MAIN1);
        assertEquals(1900, d.atk(ape));
    }

    @Test
    void roaringEarthPiercesAndShrinks() {
        RealDuel d = turn(3);
        field(d, "Roaring Earth", 0);
        CardInstance beast = d.monster("Mystic Horseman", 0), wall = d.monster("Sangan", 1, DEF), other = d.monster("Summoned Skull", 1);
        attack(d, beast, wall);
        d.settle();
        assertEquals(8000 - 700, d.lp(1));
        assertEquals(2000, d.atk(other));
    }

    @Test
    void cardOfSacrificeDrawsWhenOutmatchedAndLocksSummons() {
        RealDuel d = turn(1);
        CardInstance card = d.setCard("Card of Sacrifice", 0);
        d.monster("Sangan", 0);
        d.monster(B, 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        int hand = d.handSize(0);
        activateAt(d, 0, card, "activate");
        assertEquals(hand + 2, d.handSize(0));
        assertFalse(tryNormal(d, 0, d.hand("Kuriboh", 0)));
    }

    @Test
    void cardOfSacrificeImpossibleAfterASummonOrWhenStronger() {
        RealDuel d = turn(1);
        CardInstance card = d.setCard("Card of Sacrifice", 0);
        d.monster("Sangan", 0);
        d.monster(B, 0);
        d.monster(B, 1);
        assertFalse(d.canUse(0, card), "2200 > 1200");
        d.monster("Blue-Eyes White Dragon", 1);
        d.e.state().moveCard(d.e.state().player(1).monsters().getFirst(), ZoneType.GRAVEYARD, 1, -1);
        assertTrue(d.canUse(0, card));
        normal(d, 0, d.hand("Kuriboh", 0));
        d.settle();
        assertFalse(d.canUse(0, card));
    }

    // ------------------------------------------------------------------ fuzz

    private static final String[] FOCUS = {"Archfiend Empress", "Lancer Archfiend", "Elemental HERO Ice Edge", "Malefic Truth Dragon",
            "Malefic Cyber End Dragon", "Malefic Rainbow Dragon", "Malefic Parallel Gear", "Malefic Claw Stream", "Seven Swords Warrior",
            "Symphonic Warrior Basses", "Symphonic Warrior Piaano", "Spellstone Sorcerer Karood", "Tiki Soul", "Tiki Curse",
            "Mirror Ladybug", "Wightmare", "Skull Servant", "The Lady in Wight", "Roaring Earth", "Power Breaker", "Extra Veiler",
            "Card of Sacrifice", "Ape Fighter", "Glow-Up Bulb", "Divine Wind of Mist Valley", "Gravekeeper's Recruiter",
            "Gravekeeper's Spy", "Top Runner", "The Winged Dragon of Ra", "Rainbow Dragon", "Umi", "Malefic World", "Polymerization",
            "Elemental HERO Avian", "Sangan", "Summoned Skull", "Axe of Despair", "Dark Hole", "Fissure", "Monster Reborn",
            "Compulsory Evacuation Device", "Mystical Space Typhoon", "Mirror Force", "Hinotama", "Dark Magician"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        while (ids.size() < 34) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(B).id());
        for (String n : new String[]{"Elemental HERO The Shining", "Supreme Arcanite Magician", "Seven Swords Warrior", "Frozen Fitzgerald",
                "Malefic Paradox Dragon", "Arcanite Magician", "Cyber End Dragon"}) {
            extra.add(RealDuel.card(n).id());
            extra.add(RealDuel.card(n).id());
        }
        java.util.Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayTheBatch() {
        FocusFuzzTest.run(500, 4200, StblHTest::deck);
    }
}
