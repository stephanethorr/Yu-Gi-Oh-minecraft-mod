package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.DrlgHTest.clean;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Primal Origin, lot H. */
class PrioHTest {

    private static final BattlePosition DEF = BattlePosition.FACE_UP_DEFENSE;

    private static boolean inDeck(RealDuel d, String name) {
        return d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals(name));
    }

    @Test
    void bigBandageCopiesTheLevelFromGraveOrBanished() {
        RealDuel d = clean(1);
        CardInstance bandage = d.monster("Battlin' Boxer Big Bandage", 0), glass = d.monster("Battlin' Boxer Glassjaw", 0);
        CardInstance small = d.banished("Battlin' Boxer Counterpunch", 0);
        d.grave("Mystical Elf", 0);
        d.activate(0, bandage, small);
        d.passAll();
        d.settle();
        assertEquals(3, d.e.effectiveLevel(now(d, bandage)));
        assertEquals(3, d.e.effectiveLevel(now(d, glass)));
        assertFalse(d.canUse(0, bandage), "une fois par tour");
    }

    @Test
    void bigBandageSurvivesOneBattlePerTurn() {
        RealDuel d = clean(2);
        CardInstance bandage = d.monster("Battlin' Boxer Big Bandage", 0);
        CardInstance a = d.monster("Summoned Skull", 1), b = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, a, bandage);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bandage));
        attack(d, b, bandage);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bandage));
    }

    @Test
    void veilComesOutOnBattleDamageAndRefundsIt() {
        RealDuel d = clean(2);
        CardInstance veil = d.hand("Battlin' Boxer Veil", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        attack(d, foe, null);
        fire(d, veil);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, veil));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void lastCounterWhenTheyAttack() {
        RealDuel d = clean(2);
        CardInstance glass = d.monster("Battlin' Boxer Switchitter", 0);
        CardInstance other = d.monster("Battlin' Boxer Big Bandage", 0);
        CardInstance counter = d.setCard("Last Counter", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        attack(d, skull, glass);
        d.activate(0, counter);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, glass));
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull), "1500+2500 bat 2500");
        assertEquals(8000 - 2500, d.lp(0));
    }

    @Test
    void lastCounterWhenIAttackNeedsAnAttackPositionPartner() {
        RealDuel d = clean(3);
        CardInstance glass = d.monster("Battlin' Boxer Switchitter", 0);
        CardInstance other = d.monster("Battlin' Boxer Big Bandage", 0, DEF);
        CardInstance counter = d.setCard("Last Counter", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        attack(d, glass, foe);
        assertFalse(d.canUse(0, counter), "l'autre Boxer est en Défense");
    }

    @Test
    void lastCounterWhenIAttack() {
        RealDuel d = clean(3);
        CardInstance glass = d.monster("Battlin' Boxer Switchitter", 0);
        CardInstance other = d.monster("Battlin' Boxer Big Bandage", 0);
        CardInstance counter = d.setCard("Last Counter", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        attack(d, glass, foe);
        d.activate(0, counter);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, glass));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(1100 + 2500, d.atk(other));
        assertEquals(8000 - 1100, d.lp(1), "3600 - 2500");
        assertEquals(8000 - 2500, d.lp(0), "dommages égaux à l'ATK gagnée");
    }

    @Test
    void stardustonSendsDustonsAndLocksTheOpponent() {
        RealDuel d = clean(1);
        CardInstance star = d.hand("Starduston", 0);
        assertFalse(tryProcedure(d, 0, star));
        CardInstance a = d.monster("White Duston", 0), b = d.monster("Red Duston", 0);
        d.monster("Mystical Elf", 1);
        d.monster("Mystical Elf", 1);
        procedure(d, 0, star, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, star));
        assertEquals(2000, d.atk(star));
        assertEquals(2000, d.e.effectiveDef(now(d, star)));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        CardInstance trap = d.setCard("Mirror Force", 1);
        CardInstance summoner = d.hand("Gagagawind", 1);
        d.advanceTo(2, Phase.MAIN1);
        assertFalse(d.canUse(1, trap));
        attack(d, d.e.state().player(1).monsters().getFirst(), star);
        assertFalse(d.canUse(1, trap), "les cartes Posées adverses sont bloquées");
    }

    @Test
    void stardustonDestroysItselfWhenIHaveMoreMonsters() {
        RealDuel d = clean(1);
        CardInstance star = d.hand("Starduston", 0);
        CardInstance a = d.monster("White Duston", 0);
        procedure(d, 0, star, a);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, star), "1 monstre contre 0 en face");
    }

    @Test
    void stardustonCannotBeRevivedByOtherMeans() {
        RealDuel d = clean(1);
        CardInstance star = d.grave("Starduston", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.canUse(0, reborn));
    }

    @Test
    void anjellyTributesForAMadolcheThatReturnsNextTurnAndSurvivesBattle() {
        RealDuel d = clean(1);
        CardInstance angel = d.monster("Madolche Anjelly", 0);
        CardInstance mew = onDeck(d, "Madolche Mewfeuille", 0);
        d.activate(0, angel);
        d.passAll();
        pick(d, mew);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mew));
        assertEquals(ZoneType.GRAVEYARD, zone(d, angel));
        d.advanceTo(2, Phase.MAIN1);
        CardInstance skull = d.monster("Summoned Skull", 1);
        attack(d, skull, now(d, mew));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mew), "indestructible au combat");
        d.advanceTo(3, Phase.MAIN1);
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(inDeck(d, "Madolche Mewfeuille"));
    }

    @Test
    void anjellyShufflesItselfWhenDestroyedByTheOpponent() {
        RealDuel d = clean(2);
        CardInstance angel = d.monster("Madolche Anjelly", 0);
        d.activate(1, d.hand("Dark Hole", 1));
        d.passAll();
        d.settle();
        assertTrue(inDeck(d, "Madolche Anjelly"));
    }

    @Test
    void pilicaRevivesANegatedWindTunerAndLocksOtherSummons() {
        RealDuel d = clean(1);
        CardInstance pilica = d.hand("Pilica, Descendant of Gusto", 0);
        CardInstance egul = d.grave("Gusto Egul", 0);
        CardInstance red = d.hand("Red Duston", 0), pro = d.hand("Prominence Hand", 0);
        d.monster("Fire Hand", 0);
        normal(d, 0, pilica);
        fire(d, pilica, egul);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, egul));
        assertTrue(now(d, egul).position().isDefense());
        assertTrue(Dt07bCTest.negated(d, now(d, egul)));
        assertFalse(tryProcedure(d, 0, pro), "FEU bloqué ce tour");
    }

    @Test
    void doubleDragonDescentBlocksADirectXyzAttack() {
        RealDuel d = clean(2);
        CardInstance attacker = d.summonedMonster("Gem-Knight Pearl", 1);
        CardInstance trap = d.setCard("Double Dragon Descent", 0);
        CardInstance dragon = extra(d, "Number 107: Galaxy-Eyes Tachyon Dragon", 0);
        attack(d, attacker, null);
        d.activate(0, trap);
        d.passAll();
        pick(d, dragon);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, attacker), "égalité");
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragon));
    }

    @Test
    void dawnKnightSendsFromDeckAfterLeavingTheFieldAndTopsFromDeck() {
        RealDuel d = clean(1);
        CardInstance knight = d.monster("Dawn Knight", 0);
        CardInstance light = onDeck(d, "Mystical Elf", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, knight);
        d.passAll();
        pick(d, light);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, light));
    }

    @Test
    void dawnKnightSentFromDeckPutsALightMonsterOnTop() {
        RealDuel d = clean(1);
        CardInstance knight = d.monster("Dawn Knight", 0);
        CardInstance inDeck = onDeck(d, "Dawn Knight", 0);
        CardInstance elf = d.grave("Mystical Elf", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, knight);
        d.passAll();
        pick(d, inDeck);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, inDeck));
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf), "un seul effet « Dawn Knight » par tour");
        RealDuel o = clean(1);
        CardInstance second = onDeck(o, "Dawn Knight", 0);
        CardInstance target = o.grave("Mystical Elf", 0);
        o.activate(0, o.hand("Foolish Burial", 0));
        o.passAll();
        pick(o, second);
        fire(o, second, target);
        o.passAll();
        o.settle();
        assertTrue(o.e.state().player(0).deck().getFirst().data.name().equals("Mystical Elf"));
    }

    @Test
    void diamondCoreSearchesAndProtectsFromTheGrave() {
        RealDuel d = clean(1);
        CardInstance core = d.hand("Diamond Core of Koa'ki Meiru", 0);
        CardInstance beetle = onDeck(d, "Koa'ki Meiru Beetle", 0);
        onDeck(d, "Diamond Core of Koa'ki Meiru", 0);
        d.activate(0, core);
        d.passAll();
        pick(d, beetle);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, beetle));
        CardInstance field = d.monster("Koa'ki Meiru Sandman", 0);
        d.activate(0, core);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, core));
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, field));
    }

    @Test
    void anjellyShufflesItselfWhenDestroyedByBattle() {
        RealDuel d = clean(2);
        CardInstance angel = d.monster("Madolche Anjelly", 0);
        attack(d, d.monster("Summoned Skull", 1), angel);
        d.settle();
        assertTrue(inDeck(d, "Madolche Anjelly"));
    }

    @Test
    void veilIsNotOfferedOnEffectDamage() {
        RealDuel d = clean(2);
        CardInstance veil = d.hand("Battlin' Boxer Veil", 0);
        d.activate(1, d.hand("Ookazi", 1));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, veil));
        assertEquals(7200, d.lp(0));
    }

    @Test
    void pilicaNeedsAWindTunerInTheGraveyard() {
        RealDuel d = clean(1);
        CardInstance pilica = d.hand("Pilica, Descendant of Gusto", 0);
        d.grave("Gusto Thunbolt", 0);
        normal(d, 0, pilica);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }
}
