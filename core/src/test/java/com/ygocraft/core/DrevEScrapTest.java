package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Duelist Revolution, lot E : Scrap. */
class DrevEScrapTest {
    @Test
    void archfiendNeedsOnlyATunerAndNonTuners() {
        RealDuel d = turn(3);
        CardInstance beast = d.monster("Scrap Beast", 0), hunter = d.monster("Scrap Hunter", 0), s = extra(d, "Scrap Archfiend", 0);
        SynchroTest.synchro(d, s, beast, hunter);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s));
    }

    @Test
    void chimeraIsMaterialOnlyForScrapWithScrapPartners() {
        RealDuel d = turn(3);
        CardInstance chimera = d.monster("Scrap Chimera", 0), goblin = d.monster("Scrap Goblin", 0), junk = d.monster("Junk Synchron", 0),
                s = extra(d, "Scrap Archfiend", 0), junkW = extra(d, "Goyo Guardian", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(junkW, junk, chimera)).accepted(), "pas un Synchro Scrap");
        assertFalse(d.submit(0, SynchroTest.summonOf(s, junk, chimera)).accepted(), "partenaire non Scrap");
        SynchroTest.synchro(d, s, goblin, chimera);
    }

    @Test
    void chimeraRevivesAScrapTunerOnNormalSummonOnly() {
        RealDuel d = turn(3);
        CardInstance chimera = d.hand("Scrap Chimera", 0), goblin = d.grave("Scrap Goblin", 0);
        d.grave("Scrap Hunter", 0);
        normal(d, 0, chimera);
        fire(d, chimera, goblin);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, goblin));
    }

    @Test
    void goblinSurvivesBattleThenDiesAndIsRecovered() {
        RealDuel d = new RealDuel();
        CardInstance goblin = d.monster("Scrap Goblin", 0, DEF), skull = d.monster("Summoned Skull", 1);
        CardInstance beast = d.grave("Scrap Beast", 0), twin = d.grave("Scrap Goblin", 0);
        d.toBattle(2);
        attack(d, skull, goblin);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, goblin), "détruit seulement à la fin de la Battle Phase");
        d.ok(1, new Action.NextPhase());
        fire(d, goblin, beast);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, goblin));
        assertEquals(ZoneType.HAND, zone(d, beast));
        assertEquals(ZoneType.GRAVEYARD, zone(d, twin));
    }

    @Test
    void beastAttackedInDefenseDiesAtEndOfBattlePhaseButNotInAttack() {
        RealDuel d = new RealDuel();
        CardInstance beast = d.monster("Scrap Beast", 0, DEF), elf = d.monster("Baby Dragon", 1);
        CardInstance goblin = d.grave("Scrap Goblin", 0);
        d.toBattle(2);
        attack(d, elf, beast);
        d.passAll();
        d.ok(1, new Action.NextPhase());
        fire(d, beast, goblin);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, goblin));
        d = new RealDuel();
        beast = d.monster("Scrap Beast", 0);
        elf = d.monster("Baby Dragon", 1);
        d.toBattle(2);
        attack(d, elf, beast);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beast));
    }

    @Test
    void beastDestroyedByAnotherCardIsNotRecovered() {
        RealDuel d = turn(3);
        CardInstance beast = d.monster("Scrap Beast", 0);
        d.grave("Scrap Goblin", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, beast));
    }

    @Test
    void hunterDestroysAScrapAndSendsATuner() {
        RealDuel d = turn(3);
        CardInstance hunter = d.monster("Scrap Hunter", 0);
        CardInstance tuner = d.deck("Junk Synchron", 0);
        assertFalse(d.canUse(0, hunter), "aucun autre Scrap");
        CardInstance beast = d.monster("Scrap Beast", 0), goblin = d.grave("Scrap Goblin", 0);
        d.activate(0, hunter, beast);
        d.passAll();
        pick(d, tuner);
        fire(d, beast, goblin);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, beast));
        assertEquals(ZoneType.GRAVEYARD, zone(d, tuner));
        assertEquals(ZoneType.HAND, zone(d, goblin), "détruit par une carte Scrap");
        assertFalse(d.canUse(0, hunter));
    }

    @Test
    void golemSummonsToEitherSide() {
        RealDuel d = turn(3);
        CardInstance golem = d.monster("Scrap Golem", 0), beast = d.grave("Scrap Beast", 0);
        d.grave("Scrap Golem", 0);
        d.activate(0, golem, beast);
        d.passAll();
        option(d, 1);
        option(d, 0);
        d.settle();
        assertEquals(1, now(d, beast).controller());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beast));
    }

    @Test
    void dragonDestroysOneOfEachAndRisesAScrap() {
        RealDuel d = turn(3);
        CardInstance dragon = d.monster("Scrap Dragon", 0), mine = d.setCard("Trap Hole", 0), theirs = d.monster("Gemini Elf", 1);
        d.activate(0, dragon, mine, theirs);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertFalse(d.canUse(0, dragon), "une fois par tour");
    }

    @Test
    void dragonDestroyedByTheOpponentRevivesANonSynchroScrap() {
        RealDuel d = new RealDuel();
        CardInstance dragon = d.monster("Scrap Dragon", 0, DEF), big = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance beast = d.grave("Scrap Beast", 0);
        d.grave("Scrap Archfiend", 0);
        d.toBattle(2);
        attack(d, big, dragon);
        d.toTrigger(dragon);
        var t = (com.ygocraft.engine.decision.PendingDecision.PlaceTrigger) d.decision();
        assertEquals(java.util.List.of(beast.uid), t.trigger().targetCandidates());
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beast));
    }

    @Test
    void scrapyardSearchesAScrapTuner() {
        RealDuel d = turn(3);
        CardInstance yard = d.hand("Scrapyard", 0);
        assertFalse(d.canUse(0, yard));
        d.deck("Scrap Hunter", 0);
        CardInstance goblin = d.deck("Scrap Goblin", 0);
        d.activate(0, yard);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, goblin));
    }

    @Test
    void stormMillsDrawsAndDestroys() {
        RealDuel d = turn(3);
        CardInstance beast = d.monster("Scrap Beast", 0);
        CardInstance inDeck = d.deck("Scrap Hunter", 0), goblin = d.grave("Scrap Goblin", 0);
        CardInstance storm = d.hand("Scrapstorm", 0);
        int hand = d.handSize(0);
        d.activate(0, storm, beast);
        d.passAll();
        pick(d, inDeck);
        fire(d, beast, goblin);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, inDeck));
        assertEquals(ZoneType.GRAVEYARD, zone(d, beast));
        assertEquals(hand + 1, d.handSize(0));   // -Scrapstorm +pioche +Goblin
    }

    @Test
    void sheenDestroysThenBoostsTheOthers() {
        RealDuel d = turn(3);
        CardInstance beast = d.monster("Scrap Beast", 0), golem = d.monster("Scrap Golem", 0), elf = d.monster("Gemini Elf", 0);
        d.activate(0, d.hand("Scrap Sheen", 0), beast);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, beast));
        assertEquals(3300, d.atk(golem));
        assertEquals(1900, d.atk(elf));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2300, d.atk(golem));
    }

    @Test
    void rageBoostsDefThenDestroys() {
        RealDuel d = new RealDuel();
        CardInstance beast = d.monster("Scrap Beast", 0, DEF), skull = d.monster("Summoned Skull", 1), rage = d.setCard("Scrap Rage", 0);
        d.toBattle(2);
        assertFalse(d.canUse(0, rage), "pas au calcul des dommages");
        attack(d, skull, beast);
        d.untilOffered(0, rage);
        d.activate(0, rage);
        d.passAll();
        assertEquals(3300, d.e.effectiveDef(now(d, beast)));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beast));
        d.ok(1, new Action.NextPhase());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, beast));
    }

    @Test
    void gutsOpponentPicksOneTheRestIsBanished() {
        RealDuel d = turn(3);
        CardInstance guts = d.hand("Guts of Steel", 0), a = d.grave("Scrap Beast", 0), b = d.grave("Scrap Goblin", 0);
        assertFalse(d.canUse(0, guts), "il en faut 3");
        CardInstance c = d.grave("Scrap Golem", 0);
        d.activate(0, guts, a, b, c);
        d.passAll();
        var q = (com.ygocraft.engine.decision.PendingDecision.SelectCards) d.decision();
        assertEquals(1, q.player(), "l'adversaire choisit");
        pick(d, b);
        option(d, 0);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(0, now(d, b).controller());
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, c));
    }
}
