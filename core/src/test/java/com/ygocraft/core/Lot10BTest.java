package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot 10B : Worms, Gravekeepers, Reptilianne, Koa'ki Meiru. */
class Lot10BTest {
    private static final String CORE = "Iron Core of Koa'ki Meiru";

    private static void flip(RealDuel d, CardInstance c) { d.ok(c.controller(), new Action.FlipSummon(c.uid)); }

    private static ZoneType where(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static boolean upAtk(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).position() == ATK; }

    private static boolean faceDown(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).position() == DOWN; }

    private static void step(RealDuel d) {
        if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
        else d.settleOneForTest();
    }

    private static void toEnd(RealDuel d) {
        for (int i = 0; i < 40 && d.e.state().phase() != Phase.END; i++) {
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            else d.settleOneForTest();
        }
    }

    // ------------------------------------------------------------------ Vers

    @Test
    void wormFalcoTurnsOtherWormsFaceDown() {
        RealDuel d = turn(3);
        CardInstance falco = d.monster("Worm Falco", 0, DOWN), gulse = d.monster("Worm Gulse", 0), beaver = d.monster("Beaver Warrior", 0),
                theirs = d.monster("Worm Gulse", 1);
        flip(d, falco);
        d.settle();
        assertTrue(faceDown(d, gulse));
        assertTrue(upAtk(d, beaver));
        assertTrue(upAtk(d, falco), "sauf elle-même");
        assertTrue(upAtk(d, theirs), "seulement les vôtres");
    }

    @Test
    void wormGulseCountsFlippedMonsters() {
        RealDuel d = turn(3);
        CardInstance gulse = d.monster("Worm Gulse", 0), mine = d.monster("Beaver Warrior", 0, DOWN),
                foe = d.monster("Kuriboh", 1, DOWN);
        flip(d, mine);
        d.settle();
        assertEquals(1800, d.atk(gulse));
        CardInstance attacker = d.monster("Gaia The Fierce Knight", 0);
        attack(d, attacker, foe);
        d.settle();
        assertEquals(1500 + 600, d.atk(gulse));
    }

    @Test
    void wormGulseDoesNotCountItsOwnFlip() {
        RealDuel d = turn(3);
        CardInstance gulse = d.monster("Worm Gulse", 0, DOWN);
        flip(d, gulse);
        d.settle();
        assertEquals(1500, d.atk(gulse));
    }

    @Test
    void wormHopeDrawsOnlyWhenFlippedByAnAttack() {
        RealDuel d = turn(2);
        CardInstance hope = d.monster("Worm Hope", 0, DOWN), attacker = d.monster("Kuriboh", 1);
        int before = d.handSize(0);
        attack(d, attacker, hope);
        d.settle();
        assertEquals(before + 1, d.handSize(0));

        RealDuel d2 = turn(3);
        CardInstance h2 = d2.monster("Worm Hope", 0, DOWN);
        int size = d2.handSize(0);
        flip(d2, h2);
        d2.settle();
        assertEquals(size, d2.handSize(0), "pas retournée par une attaque");
    }

    @Test
    void wormHopeSentFromTheFieldSendsAHandCard() {
        RealDuel d = turn(3);
        CardInstance hope = d.monster("Worm Hope", 0), hole = d.hand("Dark Hole", 0);
        emptyHand(d, 0);
        hole = d.hand("Dark Hole", 0);
        CardInstance other = d.hand("Kuriboh", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, where(d, hope));
        assertEquals(ZoneType.GRAVEYARD, where(d, other));
    }

    @Test
    void wormIllidanCountsYourSetCardsAndDestroys() {
        RealDuel d = turn(3);
        CardInstance illidan = d.monster("Worm Illidan", 0), foe = d.monster("Gaia The Fierce Knight", 1);
        CardInstance jar = d.hand("Jar of Greed", 0), beaver = d.hand("Beaver Warrior", 0);
        assertFalse(d.canUse(0, illidan), "aucun compteur");
        d.ok(0, new Action.SetSpellTrap(jar.uid, -1));
        d.settle();
        assertFalse(d.canUse(0, illidan), "un seul compteur");
        d.ok(0, new Action.SetMonster(beaver.uid, List.of(), -1));
        d.settle();
        d.activate(0, illidan, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, where(d, foe));
        assertFalse(d.canUse(0, illidan), "compteurs dépensés");
    }

    @Test
    void wormIllidanIgnoresTheOpponentsSetCardsAndTargetsSetOnes() {
        RealDuel d = turn(2);
        CardInstance illidan = d.monster("Worm Illidan", 0), a = d.hand("Jar of Greed", 1), b = d.hand("Jar of Greed", 1);
        d.ok(1, new Action.SetSpellTrap(a.uid, -1));
        d.settle();
        d.ok(1, new Action.SetSpellTrap(b.uid, -1));
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.canUse(0, illidan));
    }

    @Test
    void wormIllidanCountsAFaceDownSpecialSummon() {
        RealDuel d = turn(3);
        CardInstance illidan = d.monster("Worm Illidan", 0), foe = d.monster("Gaia The Fierce Knight", 1),
                jar = d.hand("Jar of Greed", 0);
        d.grave("Kuriboh", 0);
        d.grave("Kuriboh", 1);
        d.ok(0, new Action.SetSpellTrap(jar.uid, -1));
        d.settle();
        d.activate(0, d.hand("The Shallow Grave", 0));
        d.settle();
        assertTrue(d.canUse(0, illidan), "1 carte Posée + 1 monstre Invoqué face verso");
    }

    @Test
    void wormJetelikpseComesBackWhenDestroyedByTheAttackThatFlippedIt() {
        RealDuel d = turn(2);
        CardInstance jet = d.monster("Worm Jetelikpse", 0, DOWN), attacker = d.monster("Gaia The Fierce Knight", 1);
        attack(d, attacker, jet);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, where(d, jet));
        assertEquals(DEF, d.e.state().card(jet.uid).position());
    }

    @Test
    void wormJetelikpseComesBackOnlyTheTurnItIsFlipped() {
        RealDuel d = turn(3);
        CardInstance jet = d.monster("Worm Jetelikpse", 0, DOWN), hole = d.hand("Dark Hole", 0);
        flip(d, jet);
        d.settle();
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, where(d, jet));

        RealDuel d2 = turn(3);
        CardInstance j2 = d2.monster("Worm Jetelikpse", 0, DOWN);
        flip(d2, j2);
        d2.settle();
        d2.advanceTo(5, Phase.MAIN1);
        d2.activate(0, d2.hand("Dark Hole", 0));
        d2.settle();
        assertEquals(ZoneType.GRAVEYARD, where(d2, j2));
    }

    @Test
    void wormKingTributesOneWorm() {
        RealDuel d = turn(3);
        CardInstance king = d.hand("Worm King", 0), worm = d.monster("Worm Gulse", 0), beaver = d.monster("Beaver Warrior", 0),
                foe = d.monster("Gaia The Fierce Knight", 1);
        assertFalse(d.submit(0, new Action.NormalSummon(king.uid, List.of(beaver.uid), -1)).accepted());
        assertFalse(d.submit(0, new Action.SetMonster(king.uid, List.of(worm.uid), -1)).accepted(), "seulement en Attaque");
        normal(d, 0, king, worm);
        d.settle();
        assertTrue(upAtk(d, king));
        CardInstance fodder = d.monster("Worm Falco", 0);
        d.activate(0, king, foe);
        pick(d, fodder);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, where(d, fodder));
        assertEquals(ZoneType.GRAVEYARD, where(d, foe));
    }

    // ------------------------------------------------------------------ Gravekeepers

    @Test
    void priestessNamesTheFieldNecrovalleyWithoutItsEffects() {
        RealDuel d = turn(3);
        CardInstance priestess = d.monster("Gravekeeper's Priestess", 0), mine = d.monster("Gravekeeper's Spy", 0),
                theirs = d.monster("Gravekeeper's Spy", 1), beaver = d.monster("Beaver Warrior", 0);
        assertEquals(1200, d.atk(priestess));
        assertEquals(1400, d.atk(mine));
        assertEquals(1400, d.atk(theirs));
        assertEquals(1200, d.atk(beaver));
        d.grave("Gravekeeper's Spy", 0);
        assertTrue(d.canUse(0, d.hand("Monster Reborn", 0)), "le Cimetière n'est pas verrouillé");
    }

    @Test
    void priestessLetsTheAssailantActUnlessAFieldSpellIsUp() {
        RealDuel d = turn(3);
        d.monster("Gravekeeper's Priestess", 0);
        CardInstance assailant = d.monster("Gravekeeper's Assailant", 0), foe = d.monster("Gaia The Fierce Knight", 1);
        attack(d, assailant, foe);
        fire(d, assailant, foe);
        d.settle();
        assertEquals(DEF, d.e.state().card(foe.uid).position());

        RealDuel d2 = turn(3);
        d2.monster("Gravekeeper's Priestess", 0);
        CardInstance a2 = d2.monster("Gravekeeper's Assailant", 0), f2 = d2.monster("Kuriboh", 1);
        CardInstance umi = d2.hand("Umi", 0);
        d2.activate(0, umi);
        d2.settle();
        attack(d2, a2, f2);
        d2.settle();
        assertEquals(ZoneType.GRAVEYARD, where(d2, f2), "pas de Necrovalley : pas d'effet");
    }

    @Test
    void visionaryNeedsOneGravekeeperAndGrows() {
        RealDuel d = turn(3);
        CardInstance vis = d.hand("Gravekeeper's Visionary", 0), spy = d.monster("Gravekeeper's Spy", 0),
                beaver = d.monster("Beaver Warrior", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(vis.uid, List.of(beaver.uid), -1)).accepted());
        normal(d, 0, vis, spy);
        d.settle();
        assertEquals(2200, d.atk(vis));
        d.grave("Gravekeeper's Spy", 0);
        d.grave("Gravekeeper's Spy", 1);
        assertEquals(2400, d.atk(vis), "seulement votre Cimetière");
    }

    @Test
    void visionaryMayDiscardInsteadOfBeingDestroyed() {
        RealDuel d = turn(3);
        CardInstance vis = d.monster("Gravekeeper's Visionary", 0), spy = d.hand("Gravekeeper's Spy", 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        d.ok(0, new Action.Select(List.of(spy.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, where(d, vis));
        assertEquals(ZoneType.GRAVEYARD, where(d, spy));
        CardInstance spy2 = d.hand("Gravekeeper's Spy", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.ok(0, new Action.Select(List.of()));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, where(d, vis));
        assertEquals(ZoneType.HAND, where(d, spy2));
    }

    @Test
    void visionaryDiscardsInsteadOfBeingDestroyedByBattle() {
        RealDuel d = turn(2);
        CardInstance vis = d.monster("Gravekeeper's Visionary", 0), spy = d.hand("Gravekeeper's Spy", 0),
                big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, big, vis);
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        d.ok(0, new Action.Select(List.of(spy.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, where(d, vis));
        assertEquals(ZoneType.GRAVEYARD, where(d, spy));
        assertTrue(d.lp(0) < 8000, "les dommages restent");
    }

    @Test
    void descendantTributesAnotherGravekeeper() {
        RealDuel d = turn(3);
        CardInstance desc = d.monster("Gravekeeper's Descendant", 0), foe = d.setCard("Jar of Greed", 1);
        assertFalse(d.canUse(0, desc), "pas d'autre Gravekeeper");
        CardInstance spy = d.monster("Gravekeeper's Spy", 0);
        d.activate(0, desc, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, where(d, spy));
        assertEquals(ZoneType.GRAVEYARD, where(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, where(d, desc));
    }

    @Test
    void steleReturnsTwoGravekeepersEvenUnderNecrovalley() {
        RealDuel d = turn(3);
        CardInstance stele = d.hand("Gravekeeper's Stele", 0);
        d.grave("Gravekeeper's Spy", 0);
        assertFalse(d.canUse(0, stele), "il en faut 2");
        CardInstance valley = d.hand("Necrovalley", 0);
        d.activate(0, valley);
        d.settle();
        CardInstance a = d.grave("Gravekeeper's Spy", 0), b = d.grave("Gravekeeper's Guard", 0);
        d.activate(0, stele, a, b);
        d.settle();
        assertEquals(ZoneType.HAND, where(d, a));
        assertEquals(ZoneType.HAND, where(d, b));
    }

    // ------------------------------------------------------------------ Reptilia

    @Test
    void servantNeedsToBeTheOnlyFaceUpMonster() {
        RealDuel d = turn(3);
        CardInstance servant = d.monster("Reptilianne Servant", 0), down = d.monster("Kuriboh", 1, DOWN);
        assertEquals(ZoneType.MONSTER_ZONE, where(d, servant), "un monstre face verso ne compte pas");
        flip(d, d.monster("Beaver Warrior", 0, DOWN));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, where(d, servant));
        assertNotNull(down);
    }

    @Test
    void servantStopsNormalSummonsButNotSets() {
        RealDuel d = turn(3);
        d.monster("Reptilianne Servant", 0);
        CardInstance mine = d.hand("Beaver Warrior", 0);
        assertFalse(tryNormal(d, 0, mine));
        d.ok(0, new Action.SetMonster(mine.uid, List.of(), -1));
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(tryNormal(d, 1, d.hand("Beaver Warrior", 1)), "les deux joueurs");
    }

    @Test
    void servantDiesWhenASpellTargetsIt() {
        RealDuel d = turn(3);
        CardInstance servant = d.monster("Reptilianne Servant", 0), book = d.hand("Book of Moon", 0);
        d.activate(0, book, servant);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, where(d, servant));
    }

    @Test
    void gardnaSearchesWhenDestroyed() {
        RealDuel d = turn(2);
        CardInstance gardna = d.monster("Reptilianne Gardna", 0, DEF), naga = d.deck("Reptilianne Naga", 0),
                big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, big, gardna);
        d.settle();
        assertEquals(ZoneType.HAND, where(d, naga));
    }

    @Test
    void gardnaGivesNothingWhenDestroyedUnderTheOpponentsControl() {
        RealDuel d = turn(3);
        CardInstance gardna = d.monster("Reptilianne Gardna", 0), naga = d.deck("Reptilianne Naga", 0),
                naga2 = d.deck("Reptilianne Naga", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Change of Heart", 1), gardna);
        d.settle();
        d.activate(1, d.hand("Dark Hole", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, where(d, gardna));
        assertEquals(ZoneType.DECK, where(d, naga));
        assertEquals(ZoneType.DECK, where(d, naga2));
    }

    @Test
    void nagaSurvivesBattleAndZeroesTheAttackerThenStandsUp() {
        RealDuel d = turn(2);
        CardInstance naga = d.monster("Reptilianne Naga", 0, DEF), gaia = d.monster("Gaia The Fierce Knight", 1);
        attack(d, gaia, naga);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, where(d, naga));
        assertEquals(2300, d.atk(gaia), "pas avant la fin de la Battle Phase");
        d.ok(1, new Action.NextPhase());
        d.settle();
        assertEquals(0, d.atk(gaia));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(DEF, d.e.state().card(naga.uid).position(), "pas pendant la End Phase adverse");
        toEnd(d);
        d.settle();
        assertEquals(ATK, d.e.state().card(naga.uid).position());
    }

    @Test
    void vaskiiSummonsByTributingTwoZeroAtkFromBothSides() {
        RealDuel d = turn(3);
        CardInstance vaskii = d.hand("Reptilianne Vaskii", 0), mine = d.monster("Reptilianne Naga", 0),
                theirs = d.monster("Reptilianne Naga", 1), beaver = d.monster("Beaver Warrior", 0);
        assertFalse(tryNormal(d, 0, vaskii));
        assertFalse(tryProcedure(d, 0, vaskii, mine, beaver), "0 ATK seulement");
        assertFalse(tryProcedure(d, 0, vaskii, mine));
        procedure(d, 0, vaskii, mine, theirs);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, where(d, vaskii));
        assertEquals(ZoneType.GRAVEYARD, where(d, mine));
        assertEquals(ZoneType.GRAVEYARD, where(d, theirs));
        CardInstance foe = d.monster("Gaia The Fierce Knight", 1), foe2 = d.monster("Gaia The Fierce Knight", 1);
        d.activate(0, vaskii, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, where(d, foe));
        assertFalse(d.canUse(0, vaskii), "une fois par tour");
        CardInstance second = d.hand("Reptilianne Vaskii", 0), a = d.monster("Reptilianne Naga", 0), b = d.monster("Reptilianne Naga", 0);
        assertFalse(tryProcedure(d, 0, second, a, b), "une seule face recto sur le Terrain");
        assertNotNull(foe2);
    }

    @Test
    void vaskiiCannotBeRevived() {
        RealDuel d = turn(3);
        CardInstance vaskii = d.grave("Reptilianne Vaskii", 0), reborn = d.hand("Monster Reborn", 0);
        d.grave("Beaver Warrior", 0);
        assertTrue(d.offer(0, reborn).map(o -> !o.targetCandidates().contains(vaskii.uid)).orElse(true));
    }

    @Test
    void rageTurnsReptileAndWeakensOnDestruction() {
        RealDuel d = turn(3);
        CardInstance rage = d.hand("Reptilianne Rage", 0), beaver = d.monster("Beaver Warrior", 0),
                foe = d.monster("Gaia The Fierce Knight", 1);
        d.activate(0, rage, beaver);
        d.settle();
        assertEquals(2000, d.atk(beaver));
        d.grave("Reptilianne Naga", 0);
        CardInstance rebirth = d.hand("Viper's Rebirth", 0);
        assertTrue(d.canUse(0, rebirth));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), d.e.state().card(rage.uid));
        d.settle();
        assertEquals(1200, d.atk(beaver));
        assertEquals(1500, d.atk(foe));
    }

    @Test
    void rageAlsoTriggersWhenTheEquippedMonsterLeaves() {
        RealDuel d = turn(3);
        CardInstance beaver = d.monster("Beaver Warrior", 0), foe = d.monster("Gaia The Fierce Knight", 1),
                rage = d.hand("Reptilianne Rage", 0);
        d.activate(0, rage, beaver);
        d.settle();
        d.activate(0, d.hand("Tribute to the Doomed", 0), beaver);
        d.hand("Kuriboh", 0);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, where(d, rage));
        assertEquals(1500, d.atk(foe));
    }

    @Test
    void rageMonsterCountsAsReptileForAlienBrain() {
        RealDuel d = turn(2);
        CardInstance beaver = d.monster("Beaver Warrior", 0), foe = d.monster("Blue-Eyes White Dragon", 1),
                brain = d.setCard("Alien Brain", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Reptilianne Rage", 0), beaver);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        attack(d, foe, beaver);
        d.untilOffered(0, brain);
        d.activate(0, brain);
        d.settle();
        assertEquals(0, d.e.state().card(foe.uid).controller());
    }

    @Test
    void viperRebirthNeedsAnAllReptileGraveyardAndDestroysAtEndPhase() {
        RealDuel d = turn(3);
        CardInstance rebirth = d.hand("Viper's Rebirth", 0), naga = d.grave("Reptilianne Naga", 0);
        CardInstance beaver = d.grave("Beaver Warrior", 0);
        assertFalse(d.canUse(0, rebirth));
        d.e.state().moveCard(d.e.state().card(beaver.uid), ZoneType.BANISHED, 0, -1);
        d.activate(0, rebirth, naga);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, where(d, naga));
        toEnd(d);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, where(d, naga));
    }

    @Test
    void viperRebirthCannotTakeATuner() {
        RealDuel d = turn(3);
        CardInstance rebirth = d.hand("Viper's Rebirth", 0);
        d.grave("Reptilianne Gorgon", 0);
        CardInstance tuner = d.grave("Reptilianne Vaskii", 0);
        assertTrue(d.offer(0, rebirth).isPresent());
        assertFalse(d.offer(0, rebirth).orElseThrow().targetCandidates().contains(tuner.uid), "Vaskii ne s'Invoque pas ainsi");
    }

    @Test
    void serpentSuppressionKeepsZeroAtkMonstersAliveAgainstReptiliannes() {
        RealDuel d = turn(3);
        CardInstance suppression = d.setCard("Serpent Suppression", 0), gardna = d.monster("Reptilianne Gorgon", 0),
                zero = d.monster("Reptilianne Naga", 1), zero2 = d.monster("Fiber Jar", 1);
        d.activate(0, suppression);
        d.settle();
        attack(d, gardna, zero);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, where(d, zero));
        assertNotNull(zero2);
    }

    @Test
    void serpentSuppressionDoesNotProtectAgainstOtherAttackers() {
        RealDuel d = turn(3);
        CardInstance suppression = d.setCard("Serpent Suppression", 0), beaver = d.monster("Beaver Warrior", 0),
                gaia = d.monster("Reptilianne Gorgon", 0), zero = d.monster("Kuriboh", 1);
        d.activate(0, suppression);
        d.settle();
        attack(d, beaver, zero);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, where(d, zero));
        assertNotNull(gaia);
    }

    @Test
    void alienBrainTakesTheAttackerThatKilledAReptile() {
        RealDuel d = turn(2);
        CardInstance naga = d.monster("Reptilianne Gardna", 0), foe = d.monster("Blue-Eyes White Dragon", 1),
                brain = d.setCard("Alien Brain", 0);
        attack(d, foe, naga);
        d.untilOffered(0, brain);
        d.activate(0, brain);
        d.settle();
        assertEquals(0, d.e.state().card(foe.uid).controller());
    }

    @Test
    void alienBrainIgnoresNonReptiles() {
        RealDuel d = turn(2);
        CardInstance beaver = d.monster("Beaver Warrior", 0), foe = d.monster("Blue-Eyes White Dragon", 1),
                brain = d.setCard("Alien Brain", 0);
        attack(d, foe, beaver);
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            assertFalse(d.canUse(0, brain));
            d.settleOneForTest();
        }
    }

    // ------------------------------------------------------------------ Koa'ki Meiru

    @Test
    void urnightUpkeepAndCall() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance urnight = d.monster("Koa'ki Meiru Urnight", 0), core = d.hand(CORE, 0);
        d.deck("Koa'ki Meiru Urnight", 0);
        assertFalse(d.canUse(0, urnight), "pas d'autre « Koa'ki » à appeler");
        CardInstance sandman = d.deck("Koa'ki Meiru Sandman", 0);
        d.activate(0, urnight);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, where(d, sandman));
        assertEquals(ZoneType.HAND, where(d, core), "montré, pas défaussé");
        assertFalse(d.canUse(0, urnight), "une fois par tour");
    }

    @Test
    void urnightIsDestroyedWithoutCoreOrBeastWarrior() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance urnight = d.monster("Koa'ki Meiru Urnight", 0);
        toEnd(d);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, where(d, urnight));
    }

    @Test
    void urnightStaysByRevealingABeastWarrior() {
        RealDuel d = turn(3);
        CardInstance urnight = d.monster("Koa'ki Meiru Urnight", 0);
        toEnd(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, where(d, urnight), "Beaver Warrior montré (1er choix)");
    }

    @Test
    void sandmanUpkeepSendsTheCore() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance sandman = d.monster("Koa'ki Meiru Sandman", 0), core = d.hand(CORE, 0);
        toEnd(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, where(d, sandman));
        assertEquals(ZoneType.GRAVEYARD, where(d, core));
    }

    @Test
    void sandmanTributesItselfToNegateATrap() {
        RealDuel d = turn(3);
        CardInstance sandman = d.monster("Koa'ki Meiru Sandman", 0), jar = d.setCard("Jar of Greed", 1);
        d.hand(CORE, 0);
        d.advanceTo(4, Phase.MAIN1);
        int hand = d.handSize(1);
        d.activate(1, jar);
        d.activate(0, sandman);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, where(d, sandman));
        assertEquals(ZoneType.GRAVEYARD, where(d, jar));
        assertEquals(hand, d.handSize(1), "pas de pioche");
    }

    @Test
    void sandmanIgnoresSpellsAndOwnTraps() {
        RealDuel d = turn(3);
        CardInstance sandman = d.monster("Koa'ki Meiru Sandman", 0), jar = d.setCard("Jar of Greed", 0);
        d.activate(0, jar);
        assertFalse(d.canUse(0, sandman));
    }

    @Test
    void bergzakAttacksOnceMoreAfterAKill() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance bergzak = d.monster("Koa'ki Meiru Bergzak", 0), a = d.monster("Kuriboh", 1), b = d.monster("Kuriboh", 1),
                c = d.monster("Kuriboh", 1);
        attack(d, bergzak, a);
        d.settle();
        attack(d, bergzak, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, where(d, b));
        assertFalse(d.submit(0, new Action.DeclareAttack(bergzak.uid, c.uid)).accepted(), "une seule attaque de plus");
    }

    @Test
    void bergzakUpkeepWithAWarrior() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance bergzak = d.monster("Koa'ki Meiru Bergzak", 0);
        d.hand("Celtic Guardian", 0);
        toEnd(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, where(d, bergzak));
    }

    @Test
    void labDestroysItselfWithoutACore() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance lab = d.hand("Iron Core Specimen Lab", 0);
        d.activate(0, lab);
        d.settle();
        toEnd(d);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, where(d, lab));
    }

    @Test
    void labSearchesAfterAKoakiDiesInTheEndPhase() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance lab = d.hand("Iron Core Specimen Lab", 0), urnight = d.monster("Koa'ki Meiru Urnight", 0),
                core = d.hand(CORE, 0), found = d.deck("Koa'ki Meiru Sandman", 0);
        d.activate(0, lab);
        d.settle();
        toEnd(d);
        for (int i = 0; i < 20 && where(d, found) != ZoneType.HAND; i++) {
            var x = d.decision();
            if (x instanceof PendingDecision.PlaceTrigger t) d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
            else if (x instanceof PendingDecision.SelectCards s && s.promptKey().equals("ygocraft.select.koaki")) {
                // entretien : le Laboratoire montre le Noyau, Urnight se détruit (dernier choix)
                boolean lab1 = s.optionKeys().contains("ygocraft.option.koaki_send");
                d.ok(s.player(), new Action.Select(List.of(lab1 ? s.optionKeys().size() - 1 : 0)));
            } else d.settleOneForTest();
        }
        assertEquals(ZoneType.GRAVEYARD, where(d, urnight));
        assertEquals(ZoneType.HAND, where(d, found));
        assertEquals(ZoneType.FIELD_ZONE, where(d, lab));
        assertNotNull(core);
    }

    @Test
    void labLetsTheOpponentSearchForTheirOwnKoaki() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance lab = d.hand("Iron Core Specimen Lab", 0), theirs = d.monster("Koa'ki Meiru Sandman", 1),
                found = d.deck("Koa'ki Meiru Urnight", 1);
        d.hand(CORE, 0);
        d.activate(0, lab);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        for (int i = 0; i < 60 && where(d, found) != ZoneType.HAND; i++) {
            var x = d.decision();
            if (x instanceof PendingDecision.PlaceTrigger t) d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
            else step(d);
        }
        assertEquals(ZoneType.GRAVEYARD, where(d, theirs));
        assertEquals(ZoneType.HAND, where(d, found));
        assertEquals(1, d.e.state().card(found.uid).owner);
    }

    @Test
    void coreTransportDiscardsToAddACore() {
        RealDuel d = turn(3);
        CardInstance unit = d.hand("Core Transport Unit", 0);
        d.activate(0, unit);
        d.settle();
        assertFalse(d.canUse(0, d.e.state().card(unit.uid)), "pas de Noyau au Deck");
        CardInstance core = d.deck(CORE, 0);
        int grave = d.graveSize(0);
        d.activate(0, d.e.state().card(unit.uid));
        d.settle();
        assertEquals(ZoneType.HAND, where(d, core));
        assertEquals(grave + 1, d.graveSize(0));
        d.deck(CORE, 0);
        assertFalse(d.canUse(0, d.e.state().card(unit.uid)), "une fois par tour");
    }

    @Test
    void coreBlastLevelsTheField() {
        RealDuel d = turn(3);
        d.monster("Koa'ki Meiru Sandman", 0);
        CardInstance blast = d.setCard("Core Blast", 0);
        d.activate(0, blast);
        d.settle();
        d.monster("Kuriboh", 1);
        d.monster("Kuriboh", 1);
        d.setCard("Jar of Greed", 1);
        d.hand(CORE, 0);
        d.advanceTo(4, Phase.MAIN1);
        d.hand(CORE, 0);
        d.toTrigger(blast);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(t.player(), new Action.Activate(blast.uid, t.trigger().effectKey(), List.of()));
        d.settle();
        long left = d.e.state().allCards().stream().filter(c -> c.zone().isOnField() && c.controller() == 1).count();
        assertEquals(1, left, "autant de cartes que vous avez de monstres");
    }

    @Test
    void coreBlastNeedsAKoakiAndMoreOpposingMonsters() {
        RealDuel d = turn(3);
        CardInstance blast = d.setCard("Core Blast", 0);
        d.activate(0, blast);
        d.settle();
        d.monster("Kuriboh", 1);
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, where(d, d.onField(1, "Kuriboh")));
    }

    @Test
    void wormCallSummonsAWormFaceDown() {
        RealDuel d = turn(3);
        CardInstance call = d.hand("Worm Call", 0), worm = d.hand("Worm Falco", 0);
        d.activate(0, call);
        d.settle();
        assertFalse(d.canUse(0, d.e.state().card(call.uid)), "l'adversaire n'a pas de monstre");
        d.monster("Kuriboh", 1);
        CardInstance illidan = d.monster("Worm Illidan", 0);
        assertFalse(d.canUse(0, d.e.state().card(call.uid)), "vous avez un monstre");
        d.e.state().moveCard(d.e.state().card(illidan.uid), ZoneType.HAND, 0, -1);
        d.activate(0, d.e.state().card(call.uid));
        d.passAll();
        pick(d, worm);
        d.settle();
        assertTrue(faceDown(d, worm));
    }

    @Test
    void initializeTributesAKoakiForACore() {
        RealDuel d = turn(3);
        CardInstance init = d.hand("Koa'ki Meiru Initialize!", 0), core = d.grave(CORE, 0);
        assertFalse(d.canUse(0, init), "pas de Koa'ki à sacrifier");
        CardInstance sandman = d.monster("Koa'ki Meiru Sandman", 0);
        d.activate(0, init);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, where(d, sandman));
        assertEquals(ZoneType.HAND, where(d, core));
    }

    @Test
    void shieldNeedsTwoCoresAndDestroysAttackPositionMonsters() {
        RealDuel d = turn(2);
        CardInstance shield = d.setCard("Koa'ki Meiru Shield", 0), a = d.monster("Kuriboh", 1), b = d.monster("Kuriboh", 1, DEF);
        d.grave(CORE, 0);
        attack(d, a, null);
        assertFalse(d.canUse(0, shield), "un seul Noyau");
        d.settle();
        d.grave(CORE, 0);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, a, null);
        d.activate(0, shield);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, where(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, where(d, b), "en Défense : épargné");
    }

    @Test
    void prototypeDiesInPlaceOfAKoakiInTheEndPhase() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance proto = d.monster("Koa'ki Meiru Prototype", 0), sandman = d.monster("Koa'ki Meiru Sandman", 0);
        toEnd(d);
        for (int i = 0; i < 20 && where(d, proto) == ZoneType.MONSTER_ZONE; i++) {
            if (d.decision() instanceof PendingDecision.SelectCards s && s.promptKey().contains("instead")) d.ok(s.player(), new Action.Select(List.of(proto.uid)));
            else step(d);
        }
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, where(d, sandman));
        assertEquals(ZoneType.GRAVEYARD, where(d, proto));
    }

    @Test
    void prototypeMakesATokenWhenAKoakiDiesInTheEndPhase() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance proto = d.monster("Koa'ki Meiru Prototype", 0), sandman = d.monster("Koa'ki Meiru Sandman", 0);
        toEnd(d);
        for (int i = 0; i < 30 && d.onField(0, "Koa'ki Meiru Token") == null; i++) {
            var x = d.decision();
            if (x instanceof PendingDecision.SelectCards s && s.promptKey().contains("instead")) d.ok(s.player(), new Action.Select(List.of()));
            else if (x instanceof PendingDecision.PlaceTrigger t) d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
            else step(d);
        }
        CardInstance token = d.onField(0, "Koa'ki Meiru Token");
        assertNotNull(token);
        assertEquals(1800, d.atk(token));
        assertEquals(ZoneType.GRAVEYARD, where(d, sandman));
        assertEquals(ZoneType.MONSTER_ZONE, where(d, proto));
    }

    @Test
    void overclockBoostsKoakiThenMoreUntilEndPhase() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance oc = d.hand("Core Overclock", 0), sandman = d.monster("Koa'ki Meiru Sandman", 0),
                beaver = d.monster("Beaver Warrior", 0), theirs = d.monster("Koa'ki Meiru Sandman", 1);
        d.activate(0, oc);
        d.settle();
        assertEquals(2400, d.atk(sandman));
        assertEquals(1200, d.atk(beaver));
        assertEquals(1900, d.atk(theirs), "seulement les vôtres");
        assertFalse(d.canUse(0, d.e.state().card(oc.uid)), "pas de Noyau");
        CardInstance core = d.hand(CORE, 0);
        d.hand(CORE, 0);
        d.activate(0, d.e.state().card(oc.uid));
        d.settle();
        assertEquals(3400, d.atk(sandman));
        assertEquals(ZoneType.GRAVEYARD, where(d, core));
        assertFalse(d.canUse(0, d.e.state().card(oc.uid)), "une fois par tour");
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.atk(sandman) <= 2400);
    }

    // ------------------------------------------------------------------ bots

    @Test
    void botsPlayTheLotWithoutProblems() {
        String[] names = {"Worm Falco", "Worm Gulse", "Worm Hope", "Worm Illidan", "Worm Jetelikpse", "Worm King",
                "Gravekeeper's Priestess", "Reptilianne Servant", "Reptilianne Gardna", "Reptilianne Naga", "Reptilianne Vaskii",
                "Koa'ki Meiru Urnight", "Gravekeeper's Visionary", "Gravekeeper's Descendant", "Reptilianne Rage", "Viper's Rebirth",
                "Iron Core Specimen Lab", "Gravekeeper's Stele", "Serpent Suppression", "Core Blast", "Alien Brain",
                "Core Transport Unit", "Koa'ki Meiru Sandman", "Worm Call", "Koa'ki Meiru Initialize!", "Koa'ki Meiru Shield",
                "Koa'ki Meiru Prototype", "Core Overclock", "Koa'ki Meiru Bergzak", CORE, "Gravekeeper's Spy", "Necrovalley"};
        FocusFuzzTest.run(120, 10_102L, rng -> {
            List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(names[rng.nextInt(names.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, List.of());
        });
        FocusFuzzTest.run(30, 10_500L, rng -> {                          // Duel en Équipe
            List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(names[rng.nextInt(names.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, List.of());
        }, true);
    }
}
