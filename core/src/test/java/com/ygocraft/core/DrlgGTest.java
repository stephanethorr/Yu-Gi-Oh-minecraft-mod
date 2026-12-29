package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.OrcsATest.main;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** DRLG lot G. */
class DrlgGTest {
    private static RealDuel duel() {
        RealDuel d = main();
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static ZoneType zone_(RealDuel d, CardInstance c) { return zone(d, c); }

    private static int atk(RealDuel d, CardInstance c) { return d.e.effectiveAtk(now(d, c)); }

    // ------------------------------------------------------------ Legend of Heart / Timaeus

    @Test
    void timaeusOnlyComesWithLegendOfHeartAndBanishesASpell() {
        RealDuel d = duel();
        CardInstance t = d.hand("Legendary Knight Timaeus", 0);
        assertFalse(tryNormal(d, 0, t));
        CardInstance reborn = d.hand("Monster Reborn", 0);
        CardInstance dead = d.grave("Legendary Knight Timaeus", 0);
        assertTrue(d.offer(0, reborn).map(a -> !a.targetCandidates().contains(dead.uid)).orElse(true), "jamais ressuscité par Monster Reborn");
        CardInstance warrior = d.monster("Celtic Guardian", 0);
        CardInstance victim = d.setCard("Mystical Space Typhoon", 1);
        CardInstance heart = d.hand("Legend of Heart", 0);
        assertFalse(d.canUse(0, heart), "pas de Dragon Légendaire à bannir");
        CardInstance eye = d.grave("The Eye of Timaeus", 0);
        CardInstance field = d.setCard("Dark Hole", 1);
        now(d, field).setFaceUp(true);
        d.activate(0, heart);
        pick(d, warrior);
        assertEquals(6000, d.e.state().player(0).lifePoints());
        assertEquals(ZoneType.GRAVEYARD, zone_(d, warrior));
        d.passAll();
        pick(d, eye);
        assertEquals(ZoneType.BANISHED, zone_(d, eye));
        pick(d, t);
        option(d, 0);
        assertEquals(ZoneType.MONSTER_ZONE, zone_(d, t));
        fire(d, t, field);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone_(d, field), "Invoqué Spécialement : bannit la Magie face recto");
    }

    @Test
    void timaeusSetsASpellWhenTargetedForAnAttackAndTheOpponentSeesNothing() {
        RealDuel d = duel();
        CardInstance t = d.summonedMonster("Legendary Knight Timaeus", 0);
        CardInstance spell = d.grave("Dark Hole", 0);
        CardInstance foe = d.summonedMonster("Blue-Eyes White Dragon", 1);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, foe, t);
        fire(d, t, spell);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone_(d, spell));
        assertFalse(now(d, spell).isFaceUp());
    }

    // ------------------------------------------------------------ Eye of Timaeus / Dragon Knight

    @Test
    void theEyeFusesDarkMagicianGirlWhichCanThenDestroy() {
        RealDuel d = duel();
        CardInstance girl = d.monster("Dark Magician Girl", 0);
        CardInstance knight = extra(d, "Dark Magician Girl the Dragon Knight", 0);
        CardInstance eye = d.hand("The Eye of Timaeus", 0);
        CardInstance other = d.hand("The Eye of Timaeus", 0);
        d.activate(0, eye, girl);
        d.passAll();
        d.choose(knight);
        option(d, 0);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone_(d, girl));
        assertEquals(ZoneType.MONSTER_ZONE, zone_(d, knight));
        assertFalse(d.canUse(0, other), "1 Œil de Timée par tour");
        CardInstance fodder = d.hand("Celtic Guardian", 0);
        CardInstance victim = d.setCard("Dark Hole", 1);
        now(d, victim).setFaceUp(true);
        d.activate(0, knight, victim);
        pick(d, fodder);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone_(d, fodder));
        assertEquals(ZoneType.GRAVEYARD, zone_(d, victim));
        assertFalse(d.canUse(0, knight), "1 fois par tour");
    }

    @Test
    void theEyeNeedsAListedMaterialAndTheDragonKnightIsNeverRevived() {
        RealDuel d = duel();
        d.monster("Dark Magician", 0);
        extra(d, "Dark Magician Girl the Dragon Knight", 0);
        assertFalse(d.canUse(0, d.hand("The Eye of Timaeus", 0)), "Dark Magician n'est pas listé");
        CardInstance dead = d.grave("Dark Magician Girl the Dragon Knight", 0);
        now(d, dead).markProperlySummoned();
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertTrue(d.offer(0, reborn).map(a -> !a.targetCandidates().contains(dead.uid)).orElse(true));
    }

    @Test
    void polymerizationMakesTheDragonKnightWithAGirlAndADragon() {
        RealDuel d = duel();
        CardInstance girl = d.hand("Dark Magician Girl", 0), dragon = d.hand("Luster Dragon", 0);
        CardInstance knight = extra(d, "Dark Magician Girl the Dragon Knight", 0);
        CardInstance poly = d.hand("Polymerization", 0);
        d.activate(0, poly);
        d.passAll();
        d.choose(knight);
        d.choose(girl, dragon);
        option(d, 0);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone_(d, knight));
    }

    // ------------------------------------------------------------ Eatos

    @Test
    void dreadscytheAnswersTheDeathOfEatosEquipsItsScytheAndLocksSummons() {
        RealDuel d = duel();
        CardInstance eatos = d.summonedMonster("Guardian Eatos", 0);
        CardInstance scythe = d.deck("Reaper Scythe - Dreadscythe", 0);
        CardInstance dread = d.hand("Guardian Dreadscythe", 0);
        CardInstance other = d.hand("Celtic Guardian", 0);
        assertFalse(tryNormal(d, 0, dread));
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, dread);
        option(d, 0);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone_(d, dread));
        fire(d, dread);
        d.choose(scythe);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone_(d, scythe));
        assertEquals(2500 + 500, atk(d, dread), "Eatos au Cimetière compte");
        assertFalse(tryNormal(d, 0, other), "pas d'Invocation Normale");
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertTrue(d.offer(0, reborn).map(a -> a.targetCandidates().isEmpty()).orElse(true), "pas d'Invocation Spéciale");
        d.ok(0, new Action.SetMonster(other.uid, List.of()));
        assertEquals(ZoneType.MONSTER_ZONE, zone_(d, other), "la Pose reste permise");
    }

    @Test
    void dreadscytheReturnsByDiscardingOnlyIfProperlySummoned() {
        RealDuel d = duel();
        CardInstance dread = d.summonedMonster("Guardian Dreadscythe", 0);
        CardInstance card = d.hand("Celtic Guardian", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.toTrigger(dread);
        fire(d, dread);
        d.passAll();
        d.choose(card);
        option(d, 1);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone_(d, card));
        assertEquals(ZoneType.MONSTER_ZONE, zone_(d, dread));
    }

    @Test
    void celestialSwordBoostsAndGivesEatosBanishedMonsters() {
        RealDuel d = duel();
        CardInstance eatos = d.summonedMonster("Guardian Eatos", 0);
        CardInstance sword = d.hand("Celestial Sword - Eatos", 0);
        d.activate(0, sword, eatos);
        d.passAll();
        assertEquals(3000, atk(d, eatos));
        d.banished("Celtic Guardian", 0);
        d.banished("Luster Dragon", 1);
        CardInstance st = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, st, sword);
        d.passAll();
        fire(d, sword, eatos);
        d.passAll();
        assertEquals(2500 + 1000, atk(d, eatos), "ATK du sabre perdue, +500 par monstre banni (les deux joueurs)");
    }

    // ------------------------------------------------------------ Autres

    @Test
    void finalFusionNegatesAndBurnsBoth() {
        RealDuel d = duel();
        CardInstance mine = d.summonedMonster("Dark Magician Girl the Dragon Knight", 0);
        CardInstance theirs = d.summonedMonster("Dark Magician Girl the Dragon Knight", 1);
        CardInstance trap = d.setCard("Final Fusion", 0);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, theirs, mine);
        d.windowFor(0);
        d.activate(0, trap, theirs, mine);
        d.passAll();
        assertEquals(8000 - 5200, d.e.state().player(0).lifePoints());
        assertEquals(8000 - 5200, d.e.state().player(1).lifePoints());
        assertEquals(ZoneType.MONSTER_ZONE, zone_(d, mine));
    }

    @Test
    void finalFusionKillingBothIsADraw() {
        RealDuel d = duel();
        CardInstance mine = d.summonedMonster("Dark Magician Girl the Dragon Knight", 0);
        CardInstance theirs = d.summonedMonster("Dark Magician Girl the Dragon Knight", 1);
        CardInstance trap = d.setCard("Final Fusion", 0);
        setLifePoints(d, 0, 1000);
        setLifePoints(d, 1, 1000);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, theirs, mine);
        d.windowFor(0);
        d.activate(0, trap, theirs, mine);
        d.passAll();
        var over = (PendingDecision.DuelOver) d.decision();
        assertEquals(2, over.winner(), "égalité : 2");
    }

    @Test
    void finalFusionNotOfferedWithoutTwoFusions() {
        RealDuel d = duel();
        CardInstance mine = d.summonedMonster("Dark Magician Girl the Dragon Knight", 0);
        CardInstance theirs = d.summonedMonster("Blue-Eyes White Dragon", 1);
        CardInstance trap = d.setCard("Final Fusion", 0);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, theirs, mine);
        d.windowFor(0);
        assertFalse(d.canUse(0, trap));
    }

    @Test
    void carboneddonGrowsAgainstFireOnlyAndCallsADragonFromTheGrave() {
        RealDuel d = duel();
        CardInstance c = d.summonedMonster("Carboneddon", 0);
        CardInstance fire = d.summonedMonster("Ultimate Baseball Kid", 1);
        int foeAtk = atk(d, fire);
        attack(d, c, fire);
        d.settle();
        assertEquals(800, atk(d, c), "retour à la normale après le calcul");
        assertEquals(8000 - Math.max(0, foeAtk - 1800), d.e.state().player(0).lifePoints());
    }

    @Test
    void carboneddonSpecialsADragonNormalMonsterInDefenseOncePerTurn() {
        RealDuel d = duel();
        CardInstance c = d.grave("Carboneddon", 0);
        CardInstance c2 = d.grave("Carboneddon", 0);
        CardInstance dragon = d.deck("Luster Dragon", 0);
        d.deck("Blue-Eyes White Dragon", 0);
        d.activate(0, c);
        d.passAll();
        d.choose(dragon);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone_(d, c));
        assertEquals(ZoneType.MONSTER_ZONE, zone_(d, dragon));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, dragon).position());
        assertFalse(d.canUse(0, c2));
    }

    @Test
    void rasDiscipleCallsTwoMoreAndOnlyThoseAndCanOnlyBeTributedForTheGods() {
        RealDuel d = duel();
        CardInstance a = d.hand("Ra's Disciple", 0), b = d.hand("Ra's Disciple", 0), c = d.deck("Ra's Disciple", 0);
        normal(d, 0, a);
        fire(d, a);
        d.passAll();
        d.choose(b, c);
        option(d, 0);
        option(d, 0);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone_(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, zone_(d, c));
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.grave("Celtic Guardian", 0);
        assertTrue(d.offer(0, reborn).map(x -> x.targetCandidates().isEmpty()).orElse(true), "aucune autre Invocation Spéciale");
        CardInstance big = d.hand("Summoned Skull", 0);
        for (int i = 0; i < 4; i++) { d.deck("Celtic Guardian", 0); d.deck("Celtic Guardian", 1); }
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.NormalSummon(big.uid, List.of(a.uid))).accepted(), "pas pour un autre monstre");
        CardInstance slifer = d.hand("Obelisk the Tormentor", 0);
        normal(d, 0, slifer, a, b, c);
        assertEquals(ZoneType.MONSTER_ZONE, zone_(d, slifer));
    }

    @Test
    void mathematicianSendsOnNormalSummonAndDrawsWhenDestroyedByBattle() {
        RealDuel d = duel();
        CardInstance m = d.hand("Mathematician", 0);
        CardInstance low = d.deck("Celtic Guardian", 0);
        d.deck("Blue-Eyes White Dragon", 0);
        normal(d, 0, m);
        fire(d, m);
        d.passAll();
        d.choose(low);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone_(d, low));
        CardInstance foe = d.summonedMonster("Blue-Eyes White Dragon", 1);
        d.advanceTo(4, Phase.MAIN1);
        int before = d.e.state().player(0).hand().size();
        attack(d, foe, m);
        d.toTrigger(m);
        fire(d, m);
        d.passAll();
        assertEquals(before + 1, d.e.state().player(0).hand().size());
    }
}
