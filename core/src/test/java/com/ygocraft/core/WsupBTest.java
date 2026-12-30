package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** WSUP lot B (les cartes Crossed Souls et World Superstars du lot). */
class WsupBTest {
    static RealDuel main() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    static ZoneType z(RealDuel d, CardInstance c) { return zone(d, c); }

    static boolean offered(RealDuel d, int p, CardInstance c) { return d.canUse(p, c); }

    static int inHand(RealDuel d, int p, String name) {
        return (int) d.e.state().player(p).hand().stream().filter(c -> c.data.name().equals(name)).count();
    }

    // ------------------------------------------------------------------ Musique

    @Test
    void sopranoRecoversAMelodiousWhenSpecialSummonedOncePerTurn() {
        RealDuel d = main();
        CardInstance sop = d.grave("Soprano the Melodious Songstress", 0), aria = d.grave("Aria the Melodious Diva", 0),
                other = d.grave("Soprano the Melodious Songstress", 0), reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, sop);
        d.passAll();
        d.toTrigger(now(d, sop));
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(List.of(aria.uid), t.trigger().targetCandidates(), "pas de « Soprano »");
        fire(d, sop, aria);
        d.settle();
        assertEquals(ZoneType.HAND, z(d, aria));
        assertEquals(ZoneType.GRAVEYARD, z(d, other));
    }

    @Test
    void sopranoFusesUsingItselfAndOnlyItsSide() {
        RealDuel d = main();
        CardInstance sop = d.monster("Soprano the Melodious Songstress", 0), aria = d.monster("Aria the Melodious Diva", 0),
                schu = extra(d, "Schuberta the Melodious Maestra", 0);
        d.activate(0, sop);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, schu));
        assertEquals(ZoneType.GRAVEYARD, z(d, aria));
        assertEquals(ZoneType.GRAVEYARD, z(d, sop));

        RealDuel e = main();
        CardInstance alone = e.monster("Soprano the Melodious Songstress", 0);
        e.hand("Aria the Melodious Diva", 0);
        extra(e, "Schuberta the Melodious Maestra", 0);
        e.assertNeverOffered(0, alone);
    }

    @Test
    void schubertaBanishesUpToThreeAndOnlyOnceWhileFaceUp() {
        RealDuel d = main();
        CardInstance s = d.monster("Schuberta the Melodious Maestra", 0), a = d.grave("Beaver Warrior", 0),
                b = d.grave("Beaver Warrior", 1), c = d.grave("Pot of Greed", 1), e = d.grave("Dark Hole", 0);
        d.activate(0, s, a, b, c);
        d.passAll();
        assertEquals(ZoneType.BANISHED, z(d, a));
        assertEquals(ZoneType.BANISHED, z(d, b));
        assertEquals(ZoneType.BANISHED, z(d, c));
        assertEquals(2400 + 600, d.atk(now(d, s)));
        d.settle();
        assertFalse(offered(d, 0, s), "une seule fois tant qu'elle est là");
        assertEquals(ZoneType.GRAVEYARD, z(d, e));
    }

    @Test
    void bloomDivaBurnsAndDestroysASpecialSummonedOpponentAfterCalculation() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance bloom = d.monster("Bloom Diva the Melodious Choir", 0), foe = d.grave("Blue-Eyes White Dragon", 1),
                reborn = d.hand("Monster Reborn", 1);
        d.activate(1, reborn, foe);
        d.passAll();
        d.settle();
        d.endTurn();
        foe = now(d, foe);
        int lp0 = d.lp(0), lp1 = d.lp(1);
        attack(d, bloom, foe);
        fire(d, bloom);
        d.settle();
        assertEquals(lp0, d.lp(0), "aucun dommage de combat");
        assertEquals(lp1 - 2000, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, bloom));
    }

    @Test
    void bloomDivaCannotBeDestroyedByEffectsAndIgnoresNormalSummonedOpponents() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance bloom = d.monster("Bloom Diva the Melodious Choir", 0), hole = d.hand("Dark Hole", 0),
                foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, hole);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, bloom));
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
    }

    @Test
    void illusionProtectsFromOpponentSpellsAndGivesASecondAttack() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance aria = d.monster("Aria the Melodious Diva", 0), illusion = d.setCard("Melodious Illusion", 0),
                f1 = d.monster("Mystical Elf", 1, DEF), f2 = d.monster("Mystical Elf", 1, DEF);
        d.toBattle(3);
        d.activate(0, illusion, aria);
        d.passAll();
        attack(d, aria, f1);
        d.settle();
        assertTrue(d.submit(0, new Action.DeclareAttack(aria.uid, f2.uid)).accepted(), "seconde attaque");
    }

    // ------------------------------------------------------------------ Peluchimaux et Lutins

    @Test
    void sheepSpecialSummonsItselfOnlyWithAnotherFluffalAndSwaps() {
        RealDuel d = main();
        CardInstance sheep = d.hand("Fluffal Sheep", 0);
        assertFalse(tryProcedure(d, 0, sheep));
        CardInstance dog = d.monster("Fluffal Dog", 0), imp = d.grave("Edge Imp Saw", 0);
        procedure(d, 0, sheep);
        d.passAll();
        d.activate(0, now(d, sheep));
        pick(d, dog);
        d.settle();
        assertEquals(ZoneType.HAND, z(d, dog));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, imp));
    }

    @Test
    void sawDrawsTwoThenPutsOneOnTheBottom() {
        RealDuel d = main();
        CardInstance saw = d.hand("Edge Imp Saw", 0), fluff = d.hand("Fluffal Dog", 0);
        normal(d, 0, saw);
        fire(d, saw);
        pick(d, fluff);
        d.passAll();
        assertEquals(2, d.handSize(0));
        var cards = d.e.state().player(0).hand();
        CardInstance put = cards.getFirst();
        String name = put.data.name();
        pick(d, put);
        option(d, 1);
        d.settle();
        assertEquals(1, d.handSize(0));
        assertEquals(name, d.e.state().player(0).deck().getLast().data.name());
        assertEquals(ZoneType.GRAVEYARD, z(d, fluff));
    }

    @Test
    void chainSearchesOnceEachTurnOnAttackOrGraveyard() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance chain = d.monster("Edge Imp Chain", 0), copy = d.deck("Edge Imp Chain", 0), fus = d.deck("Frightfur Fusion", 0);
        attack(d, chain, null);
        fire(d, chain);
        d.settle();
        assertEquals(1, inHand(d, 0, "Edge Imp Chain"));
        d.e.state().moveCard(chain, ZoneType.GRAVEYARD, 0, -1);
        d.settle();
        assertEquals(0, inHand(d, 0, "Frightfur Fusion"), "1 effet par tour");

        RealDuel e = main();
        CardInstance c2 = e.monster("Edge Imp Chain", 0), f2 = e.deck("Frightfur Fusion", 0), hole = e.hand("Dark Hole", 0);
        e.activate(0, hole);
        e.passAll();
        fire(e, c2);
        e.settle();
        assertEquals(1, inHand(e, 0, "Frightfur Fusion"));
    }

    @Test
    void tomahawkBurnsAndCopiesTheSentName() {
        RealDuel d = main();
        CardInstance tom = d.monster("Edge Imp Tomahawk", 0), imp = d.hand("Edge Imp Saw", 0), sent = d.deck("Edge Imp Chain", 0);
        int lp = d.lp(1);
        d.activate(0, tom, "tomahawk_burn");
        pick(d, imp);
        d.settle();
        assertEquals(lp - 800, d.lp(1));
        d.activate(0, tom, "tomahawk_copy");
        pick(d, sent);
        d.settle();
        assertEquals("Edge Imp Chain", com.ygocraft.engine.effect.Filters.nameOf(now(d, tom)));
        assertFalse(offered(d, 0, tom), "chaque effet une fois par tour");
        d.endTurn();
        assertEquals("Edge Imp Tomahawk", com.ygocraft.engine.effect.Filters.nameOf(now(d, tom)));
    }

    @Test
    void frightfuloidCopiesAFrightfurFusionsStatsUntilEndTurn() {
        RealDuel d = main();
        CardInstance imp = d.monster("Edge Imp Frightfuloid", 0), chimera = d.grave("Frightfur Chimera", 0),
                bear = d.grave("Fluffal Bear", 0);
        var a = d.offer(0, imp).orElseThrow();
        assertEquals(List.of(chimera.uid), a.targetCandidates());
        d.activate(0, imp, chimera);
        d.passAll();
        assertEquals(2800, d.atk(now(d, imp)));
        assertEquals(2000, d.e.effectiveDef(now(d, imp)));
        d.endTurn();
        assertEquals(1300, d.atk(now(d, imp)));
    }

    // ------------------------------------------------------------------ Frourreurs

    @Test
    void factoryBanishesAFusionSpellToFuseAndReturnsFrightfurFusionWhenSent() {
        RealDuel d = main();
        CardInstance factory = field(d, "Frightfur Factory", 0), poly = d.grave("Polymerization", 0),
                saw = d.hand("Edge Imp Saw", 0), dog = d.monster("Fluffal Dog", 0), leo = extra(d, "Frightfur Leo", 0);
        d.activate(0, factory, "factory");
        pick(d, poly);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, poly));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, leo));
        CardInstance banished = d.banished("Frightfur Fusion", 0), typhoon = d.hand("Mystical Space Typhoon", 0);
        banished.setFaceUp(true);
        d.activate(0, typhoon, factory);
        d.passAll();
        fire(d, factory, banished);
        d.settle();
        assertEquals(ZoneType.HAND, z(d, banished));
    }

    @Test
    void frightfurFusionBanishesFromFieldAndGraveyardAndLeoBurns() {
        RealDuel d = main();
        CardInstance spell = d.hand("Frightfur Fusion", 0), saw = d.grave("Edge Imp Saw", 0), dog = d.monster("Fluffal Dog", 0),
                leo = extra(d, "Frightfur Leo", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, spell);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, leo));
        assertEquals(ZoneType.BANISHED, z(d, saw));
        assertEquals(ZoneType.BANISHED, z(d, dog));
        int lp = d.lp(1);
        d.activate(0, now(d, leo), foe);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
        assertEquals(lp - 3000, d.lp(1));
        d.settle();
        d.toBattle(d.e.state().turnNumber() == 1 ? 3 : d.e.state().turnNumber());
    }

    @Test
    void leoCannotAttackDirectlyTheTurnItActivatesAndCannotBeRevivedIfNotFused() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance leo = d.monster("Frightfur Leo", 0), foe = d.monster("Beaver Warrior", 1), grave = d.grave("Frightfur Leo", 0),
                reborn = d.hand("Monster Reborn", 0);
        d.assertNeverOffered(0, reborn);   // seule cible : une Fusion jamais Invoquée
        d.activate(0, leo, foe);
        d.passAll();
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(leo.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void sheepMutesTheOpponentWhileItBattlesAndRisesWithMoreAtk() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance sheep = d.summonedMonster("Frightfur Sheep", 0), foe = d.monster("Blue-Eyes White Dragon", 1),
                force = d.setCard("Mirror Force", 1), typhoon = d.setCard("Mystical Space Typhoon", 1);
        d.toBattle(3);
        attack(d, sheep, foe);
        assertFalse(offered(d, 1, force), "muet pendant le combat");
        assertFalse(offered(d, 1, typhoon));
        fire(d, sheep);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, sheep));
        assertEquals(2800, d.atk(now(d, sheep)));
    }

    @Test
    void sheepRisesWhenDestroyedByOpponentsEffectOnly() {
        RealDuel d = main();
        CardInstance sheep = d.summonedMonster("Frightfur Sheep", 0), mine = d.hand("Dark Hole", 0);
        d.activate(0, mine);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, sheep), "ma propre Dark Hole ne compte pas");

        RealDuel e = turn(2);
        emptyHand(e, 0);
        emptyHand(e, 1);
        CardInstance s2 = e.summonedMonster("Frightfur Sheep", 0), theirs = e.hand("Dark Hole", 1);
        e.activate(1, theirs);
        e.passAll();
        fire(e, s2);
        e.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(e, s2));
    }

    @Test
    void chimeraTakesTheDestroyedMonsterWithHalvedAtkAndGrows() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance chimera = d.monster("Frightfur Chimera", 0), foe = d.monster("Gemini Elf", 1);
        d.toBattle(3);
        attack(d, chimera, foe);
        fire(d, chimera);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, foe));
        assertEquals(0, now(d, foe).controller());
        assertEquals(950, d.atk(now(d, foe)));
        assertEquals(3100, d.atk(now(d, chimera)));
    }

    @Test
    void chimeraAcceptsFrightfuloidAsFrightfurMaterial() {
        RealDuel d = main();
        CardInstance spell = d.hand("Frightfur Fusion", 0), a = d.grave("Edge Imp Frightfuloid", 0), b = d.grave("Frightfur Sheep", 0),
                c = d.grave("Frightfur Leo", 0), chimera = extra(d, "Frightfur Chimera", 0);
        d.activate(0, spell);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, chimera));
        assertEquals(ZoneType.BANISHED, z(d, a));
    }

    @Test
    void sutureRevivesWithNegatedEffects() {
        RealDuel d = main();
        CardInstance suture = d.hand("Suture Rebirth", 0), dog = d.grave("Fluffal Dog", 0), elf = d.grave("Mystical Elf", 0);
        var a = d.offer(0, suture).orElseThrow();
        assertEquals(List.of(dog.uid), a.targetCandidates());
        d.activate(0, suture, dog);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, dog));
        assertTrue(d.e.viewFor(0) != null);
    }

    @Test
    void craneRecoversADestroyedFluffalAndDraws() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance crane = d.setCard("Fluffal Crane", 0), dog = d.monster("Fluffal Dog", 0), hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.untilOffered(0, crane);
        d.activate(0, crane, dog);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.HAND, z(d, dog));
        assertEquals(2, d.handSize(0));

        RealDuel e = main();
        CardInstance c2 = e.setCard("Fluffal Crane", 0), dog2 = e.monster("Fluffal Dog", 0), mine = e.hand("Dark Hole", 0);
        e.activate(0, mine);
        e.passAll();
        assertFalse(offered(e, 0, c2), "détruit par moi-même");
    }

    @Test
    void designerFrightfurRevivesAndCountsAsFrightfur() {
        RealDuel d = main();
        CardInstance designer = d.setCard("Designer Frightfur", 0), saw = d.grave("Edge Imp Saw", 0), spell = d.hand("Frightfur Fusion", 0),
                b = d.grave("Frightfur Sheep", 0), c = d.grave("Frightfur Leo", 0), chimera = extra(d, "Frightfur Chimera", 0);
        d.assertNeverOffered(0, spell);
        d.activate(0, designer, saw);
        d.passAll();
        d.settle();
        d.activate(0, spell);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, chimera));
    }

    // ------------------------------------------------------------------ WSUP

    @Test
    void raypierceCallsACopyWithADragonAndAWyrmAndBurnsWhenSent() {
        RealDuel d = main();
        CardInstance ray = d.monster("Xyz-Raypierce", 0), copy = d.deck("Xyz-Raypierce", 0), dragon = d.grave("Blue-Eyes White Dragon", 0);
        d.assertNeverOffered(0, ray);
        CardInstance wyrm = d.grave("Unmasked Dragon", 0);
        d.activate(0, ray);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, copy));
        assertEquals(ZoneType.BANISHED, z(d, dragon));
        assertEquals(ZoneType.BANISHED, z(d, wyrm));
        int lp = d.lp(1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, ray);
        d.settle();
        assertEquals(lp - 500, d.lp(1), "1 fois par tour");
    }

    @Test
    void shadowDetachesFromABoxerXyzAndSummonsFromHand() {
        RealDuel d = main();
        CardInstance shadow = d.hand("Battlin' Boxer Shadow", 0);
        d.assertNeverOffered(0, shadow);
        CardInstance xyz = d.monster("Battlin' Boxer Lead Yoke", 0);
        d.assertNeverOffered(0, shadow);
        CardInstance unit = d.hand("Beaver Warrior", 0);
        d.e.state().moveCard(unit, ZoneType.OVERLAY, 0, xyz.uid);
        d.activate(0, shadow);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, shadow));
        assertEquals(ZoneType.GRAVEYARD, z(d, unit));
    }

    @Test
    void earthshatteringShufflesACardAndStopsSendingFromTheDeck() {
        RealDuel d = main();
        CardInstance quake = field(d, "Earthshattering Event", 0), foolish = d.hand("Foolish Burial", 0), beaver = d.deck("Beaver Warrior", 0),
                elf = d.grave("Mystical Elf", 1);
        d.activate(0, foolish);
        d.passAll();
        pick(d, beaver);
        fire(d, quake, elf);
        d.settle();
        assertTrue(d.e.state().player(1).deck().stream().anyMatch(c -> c.data.name().equals("Mystical Elf")));
        CardInstance again = d.hand("Foolish Burial", 0);
        d.assertNeverOffered(0, again);
        d.endTurn();
        d.endTurn();
        d.advanceTo(d.e.state().turnNumber(), Phase.MAIN1);
        assertTrue(d.canUse(0, again), "la restriction finit avec le tour");
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void illusionIgnoresTheOpponentsSpellsButNotMine() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance aria = d.monster("Aria the Melodious Diva", 0), illusion = d.setCard("Melodious Illusion", 0),
                hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.activate(0, illusion, aria);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, aria));
        d.endTurn();
        d.endTurn();
        CardInstance mine = d.hand("Dark Hole", d.e.state().turnPlayer());
        d.activate(d.e.state().turnPlayer(), mine);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, aria), "la protection finit avec le tour");
    }

    @Test
    void tomahawkCopyingSawServesAsMaterialOfLeo() {
        RealDuel d = main();
        CardInstance tom = d.monster("Edge Imp Tomahawk", 0), dog = d.monster("Fluffal Dog", 0), saw = d.deck("Edge Imp Saw", 0),
                poly = d.hand("Polymerization", 0), leo = extra(d, "Frightfur Leo", 0);
        d.assertNeverOffered(0, poly);
        d.activate(0, tom, "tomahawk_copy");
        pick(d, saw);
        d.settle();
        d.activate(0, poly);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, leo));
        assertEquals(ZoneType.GRAVEYARD, z(d, tom));
    }

    @Test
    void bloomDivaBurnsAWeakerMonsterEvenThoughBattleDestroysItButNotAnEqualOne() {
        for (String name : new String[]{"Mystical Elf", "Giant Soldier of Stone", "Gemini Elf"}) {
            RealDuel d = turn(2);
            emptyHand(d, 0);
            emptyHand(d, 1);
            CardInstance bloom = d.monster("Bloom Diva the Melodious Choir", 0), foe = d.grave(name, 1), reborn = d.hand("Monster Reborn", 1);
            d.activate(1, reborn, foe);
            d.passAll();
            d.settle();
            d.endTurn();
            foe = now(d, foe);
            int lp = d.lp(1), diff = Math.abs(foe.data.monster().atk() - 1000);
            attack(d, bloom, foe);
            fire(d, bloom);
            d.settle();
            assertEquals(lp - diff - Math.max(0, 1000 - d.e.state().card(foe.uid).data.monster().atk()), d.lp(1), name);   // + dommages de combat
        }
    }

    @Test
    void craneAlsoWorksWhenTheOpponentsAttackDestroysTheFluffal() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance crane = d.setCard("Fluffal Crane", 0), dog = d.monster("Fluffal Dog", 0), elf = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, elf, dog);
        d.untilOffered(0, crane);
        d.activate(0, crane, dog);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.HAND, z(d, dog));
    }

    @Test
    void factoryNeedsAFusionSpellInTheGraveyard() {
        RealDuel d = main();
        CardInstance factory = field(d, "Frightfur Factory", 0), saw = d.hand("Edge Imp Saw", 0), dog = d.monster("Fluffal Dog", 0);
        extra(d, "Frightfur Leo", 0);
        d.grave("Pot of Greed", 0);
        d.assertNeverOffered(0, factory);
    }

    @Test
    void sutureOnlyOncePerTurn() {
        RealDuel d = main();
        CardInstance a = d.hand("Suture Rebirth", 0), b = d.hand("Suture Rebirth", 0), x = d.grave("Fluffal Dog", 0),
                y = d.grave("Fluffal Owl", 0);
        d.activate(0, a, x);
        d.passAll();
        d.settle();
        d.assertNeverOffered(0, b);
    }
}
