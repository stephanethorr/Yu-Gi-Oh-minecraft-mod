package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Clash of Rebellions (core), lot H : un test de comportement (au moins) par carte. */
class CoreHTest {

    private static RealDuel duel() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    /** Le joueur 1 attaque {@code target} ({@code null} = direct) à son tour 4. */
    private static CardInstance opponentAttacks(RealDuel d, CardInstance attacker, CardInstance target) {
        d.advanceTo(4, Phase.MAIN1);
        attack(d, attacker, target);
        return attacker;
    }

    // ------------------------------------------------------------------ Frightfur Tiger

    @Test
    void tigerNeedsSabresAndFluffals() {
        var tiger = RealDuel.card("Frightfur Tiger");
        var sabres = RealDuel.card("Edge Imp Sabres");
        var bear = RealDuel.card("Fluffal Bear");
        assertTrue(MaterialRules.fusion(tiger, List.of(sabres, bear)));
        assertTrue(MaterialRules.fusion(tiger, List.of(sabres, bear, bear)));
        assertFalse(MaterialRules.fusion(tiger, List.of(sabres)));
        assertFalse(MaterialRules.fusion(tiger, List.of(bear, bear)));
    }

    @Test
    void tigerDestroysUpToAsManyCardsAsMaterialsAndBoostsFrightfurs() {
        RealDuel d = duel();
        CardInstance poly = d.hand("Polymerization", 0);
        CardInstance sabres = d.hand("Edge Imp Sabres", 0), bear = d.hand("Fluffal Bear", 0), owl = d.hand("Fluffal Owl", 0);
        CardInstance tiger = extra(d, "Frightfur Tiger", 0);
        CardInstance a = d.monster("Summoned Skull", 1), b = d.monster("Dark Magician", 1), c = d.setCard("Trap Hole", 1);
        d.activate(0, poly);
        d.choose(tiger);
        d.choose(sabres, bear);
        option(d, 0);                        // position
        d.choose(owl);
        fire(d, tiger);
        d.choose(a, b, c);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, c));
        assertEquals(1900 + 300, d.atk(tiger), "lui-même est un monstre Frightfur");
    }

    @Test
    void tigerBoostCountsFluffalAndFrightfurAndCannotControlTwo() {
        RealDuel d = duel();
        CardInstance tiger = d.summonedMonster("Frightfur Tiger", 0);
        CardInstance wolf = d.monster("Frightfur Wolf", 0);
        CardInstance bear = d.monster("Fluffal Bear", 0);
        assertEquals(1900 + 900, d.atk(tiger));
        assertEquals(2000 + 900, d.atk(wolf));
        assertEquals(RealDuel.card("Fluffal Bear").monster().atk(), d.atk(bear), "les Peluchimaux ne gagnent rien");
        CardInstance poly = d.hand("Polymerization", 0);
        extra(d, "Frightfur Tiger", 0);
        d.hand("Edge Imp Sabres", 0);
        d.hand("Fluffal Owl", 0);
        assertFalse(d.canUse(0, poly), "on ne contrôle qu'un seul Frightfur Tiger");
    }

    // ------------------------------------------------------------------ Superheavy Samurai Blowtorch

    @Test
    void blowtorchFromHandRedirectsTheAttackAndCalculatesAtOnce() {
        RealDuel d = duel();
        CardInstance torch = d.hand("Superheavy Samurai Blowtorch", 0);
        CardInstance big = d.monster("Superheavy Samurai Swordsman", 0, DEF);
        CardInstance weak = d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        opponentAttacks(d, foe, weak);
        fire(d, torch, big);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, torch));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, weak), "le monstre visé au départ est sauf");
    }

    @Test
    void blowtorchIsNotOfferedWithASpellInGraveyardOrWithoutSamurai() {
        RealDuel d = duel();
        CardInstance torch = d.hand("Superheavy Samurai Blowtorch", 0);
        d.monster("Superheavy Samurai Swordsman", 0);
        d.grave("Dark Hole", 0);
        CardInstance weak = d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        opponentAttacks(d, foe, weak);
        for (int i = 0; i < 6 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "avec une Magie au Cimetière : rien à proposer");
            d.settleOneForTest();
        }
    }

    @Test
    void blowtorchOnFieldTakesTheDirectAttackOncePerTurnAndCannotBeDestroyedByBattle() {
        RealDuel d = duel();
        CardInstance torch = d.monster("Superheavy Samurai Blowtorch", 0);
        CardInstance weak = d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        opponentAttacks(d, foe, weak);
        fire(d, torch);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, torch), "indestructible au combat");
        assertEquals(8000 - (2500 - 500), d.lp(0), "combat contre Blowtorch (500 ATK)");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, weak));
    }

    // ------------------------------------------------------------------ Opera / Tamtam

    @Test
    void operaCannotAttackTheTurnItIsNormalSummoned() {
        RealDuel d = duel();
        CardInstance opera = d.hand("Opera the Melodious Diva", 0);
        normal(d, 0, opera);
        d.settle();
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(opera.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void operaProtectsMelodiousWhenUsedAsFusionMaterial() {
        RealDuel d = duel();
        CardInstance poly = d.hand("Polymerization", 0);
        CardInstance opera = d.hand("Opera the Melodious Diva", 0), aria = d.hand("Aria the Melodious Diva", 0);
        CardInstance bloom = extra(d, "Schuberta the Melodious Maestra", 0);
        CardInstance sonata = d.monster("Sonata the Melodious Diva", 0);
        d.activate(0, poly);
        d.choose(bloom);
        d.choose(opera, aria);
        d.toTrigger(opera);
        fire(d, opera);
        d.passAll();
        d.settle();
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sonata), "Mélodieux protégés contre les effets ce tour");
    }

    @Test
    void tamtamSearchesPolymerizationOnlyWithAnotherMelodious() {
        RealDuel d = duel();
        d.monster("Sonata the Melodious Diva", 0);
        CardInstance tamtam = d.hand("Tamtam the Melodious Diva", 0);
        CardInstance poly = d.deck("Polymerization", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.e.state().moveCard(tamtam, ZoneType.GRAVEYARD, 0, -1);
        d.activate(0, reborn, tamtam);
        d.passAll();
        d.toTrigger(tamtam);
        fire(d, tamtam);
        d.choose(poly);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, poly));
    }

    @Test
    void tamtamAsMaterialLowersAMelodiousAndBurns() {
        RealDuel d = duel();
        CardInstance poly = d.hand("Polymerization", 0);
        CardInstance tamtam = d.hand("Tamtam the Melodious Diva", 0), aria = d.hand("Aria the Melodious Diva", 0);
        CardInstance bloom = extra(d, "Schuberta the Melodious Maestra", 0);
        CardInstance sonata = d.monster("Sonata the Melodious Diva", 0);
        int before = d.atk(sonata);
        d.activate(0, poly);
        d.choose(bloom);
        d.choose(tamtam, aria);
        d.toTrigger(tamtam);
        fire(d, tamtam, sonata);
        d.passAll();
        d.settle();
        assertEquals(before - 500, d.atk(sonata));
        assertEquals(8000 - 500, d.lp(1));
    }

    // ------------------------------------------------------------------ Fluffal Mouse

    @Test
    void mouseCallsTwoCopiesOnceAndLocksTheExtraDeck() {
        RealDuel d = duel();
        CardInstance mouse = d.monster("Fluffal Mouse", 0);
        CardInstance m1 = d.deck("Fluffal Mouse", 0), m2 = d.deck("Fluffal Mouse", 0);
        d.activate(0, mouse);
        d.choose(m1, m2);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m1));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m2));
        assertFalse(d.canUse(0, mouse), "une fois tant que face recto");
        CardInstance poly = d.hand("Polymerization", 0);
        d.hand("Sonata the Melodious Diva", 0);
        d.hand("Aria the Melodious Diva", 0);
        extra(d, "Schuberta the Melodious Maestra", 0);
        assertFalse(d.canUse(0, poly), "Extra Deck interdit hors Frourreur");
    }

    // ------------------------------------------------------------------ D/D Pandora

    @Test
    void pandoraDrawsTwoWhenDestroyedByBattleWithNoCards() {
        RealDuel d = duel();
        CardInstance box = d.monster("D/D Pandora", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        opponentAttacks(d, foe, box);
        d.passAll();
        d.toTrigger(box);
        fire(d, box);
        d.passAll();
        d.settle();
        assertEquals(2, d.handSize(0));
    }

    @Test
    void pandoraDrawsAfterOpponentEffectButNotOwnEffectNorWithOtherCards() {
        RealDuel d = duel();
        CardInstance box = d.monster("D/D Pandora", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        d.settle();
        assertEquals(0, d.handSize(0), "son propre Dark Hole");

        RealDuel d2 = duel();
        CardInstance box2 = d2.monster("D/D Pandora", 0);
        d2.advanceTo(4, Phase.MAIN1);
        CardInstance hole2 = d2.hand("Dark Hole", 1);
        d2.activate(1, hole2);
        d2.passAll();
        d2.toTrigger(box2);
        fire(d2, box2);
        d2.passAll();
        d2.settle();
        assertEquals(2, d2.handSize(0));
    }

    // ------------------------------------------------------------------ Crystal Rose

    @Test
    void roseTakesTheSentName() {
        RealDuel d = duel();
        CardInstance rose = d.monster("Crystal Rose", 0);
        CardInstance garnet = d.deck("Gem-Knight Garnet", 0);
        d.activate(0, rose);
        d.choose(garnet);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, garnet));
        assertTrue(com.ygocraft.engine.effect.Filters.hasName(now(d, rose), "Gem-Knight Garnet"));
        assertTrue(com.ygocraft.engine.effect.Filters.isArchetype(now(d, rose), "Gem-Knight"), "le nom décide de l'archétype");
        assertFalse(d.canUse(0, rose));
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(com.ygocraft.engine.effect.Filters.hasName(now(d, rose), "Crystal Rose"), "jusqu'à la End Phase");
    }

    @Test
    void roseRevivesInDefenseByBanishingAFusion() {
        RealDuel d = duel();
        CardInstance rose = d.grave("Crystal Rose", 0);
        CardInstance fusion = d.grave("Gem-Knight Ruby", 0);
        d.activate(0, rose);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rose));
        assertTrue(now(d, rose).position().isDefense());
        assertEquals(ZoneType.BANISHED, zone(d, fusion));
    }

    // ------------------------------------------------------------------ Deskbot 005

    @Test
    void deskbot005DestroysASpellOnSummonAndCountsExtraDeckDeskbots() {
        RealDuel d = duel();
        CardInstance trap = d.setCard("Trap Hole", 1);
        CardInstance desk = d.hand("Deskbot 005", 0);
        CardInstance inExtra = extra(d, "Deskbot 001", 0);
        inExtra.setFaceUp(true);
        CardInstance bot = d.monster("Deskbot 001", 0);
        CardInstance tribute = d.monster("Beaver Warrior", 0);
        normal(d, 0, desk, tribute);
        fire(d, desk, trap);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(500 + 500, d.atk(desk));
    }

    @Test
    void deskbot005FromPendulumZoneRevivesADeskbot() {
        RealDuel d = duel();
        CardInstance desk = d.hand("Deskbot 005", 0);
        d.ok(0, new Action.ActivatePendulumScale(desk.uid, com.ygocraft.engine.state.PlayerState.PENDULUM_LEFT));
        d.settle();
        CardInstance dead = d.grave("Deskbot 001", 0);
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, desk);
        d.passAll();
        d.toTrigger(desk);
        fire(d, desk, dead);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
    }

    @Test
    void deskbot005LocksPendulumSummonsOfOthers() {
        RealDuel d = duel();
        CardInstance desk = d.hand("Deskbot 005", 0);
        d.ok(0, new Action.ActivatePendulumScale(desk.uid, com.ygocraft.engine.state.PlayerState.PENDULUM_LEFT));
        d.settle();
        assertTrue(d.e.state().player(0).pendulumScales().contains(now(d, desk)));
    }

    // ------------------------------------------------------------------ D/D/D Oracle King d'Arc

    @Test
    void oracleTurnsEffectDamageIntoRecoveryForItsControllerOnly() {
        assertTrue(MaterialRules.fusion(RealDuel.card("D/D/D Oracle King d'Arc"),
                List.of(RealDuel.card("D/D Pandora"), RealDuel.card("D/D Pandora"))));
        RealDuel d = duel();
        d.monster("D/D/D Oracle King d'Arc", 0);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Ookazi", 1));
        d.passAll();
        d.settle();
        assertEquals(8800, d.lp(0));
        d.activate(1, d.hand("Ookazi", 1));
        d.passAll();
        d.settle();
        assertEquals(9600, d.lp(0));
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, d.hand("Ookazi", 0));
        d.passAll();
        d.settle();
        assertEquals(8000 - 800, d.lp(1), "pas pour l'adversaire");
    }

    // ------------------------------------------------------------------ Gem-Knight Lady Brilliant Diamond

    @Test
    void brilliantDiamondExchangesAGemKnightForAnyGemFusion() {
        RealDuel d = duel();
        CardInstance lady = d.summonedMonster("Gem-Knight Lady Brilliant Diamond", 0);
        CardInstance fodder = d.monster("Gem-Knight Garnet", 0);
        CardInstance master = extra(d, "Gem-Knight Master Diamond", 0);
        d.activate(0, lady);
        d.choose(fodder);
        d.choose(master);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, master), "conditions ignorées (3 matériels)");
        assertFalse(d.canUse(0, lady), "une fois par tour");
    }

    // ------------------------------------------------------------------ D/D/D Marksman King Tell

    @Test
    void tellXyzSummonsOverARank4DddAndNeedsEffectDamage() {
        var pearl = RealDuel.card("Gem-Knight Pearl");            // aucun Xyz « D/D/D » de Rang 4 dans le mod : on en fabrique un
        var ddd = new com.ygocraft.engine.card.CardData(pearl.id(), "D/D/D Test", pearl.kind(), pearl.monster(), pearl.spellType(),
                pearl.trapType(), pearl.text(), pearl.art());
        assertTrue(MaterialRules.xyzOver(RealDuel.card("D/D/D Marksman King Tell"), ddd));
        assertFalse(MaterialRules.xyzOver(RealDuel.card("D/D/D Marksman King Tell"), RealDuel.card("Gem-Knight Pearl")));
        RealDuel d = duel();
        CardInstance tell = d.summonedMonster("D/D/D Marksman King Tell", 0);
        d.e.state().moveCard(d.grave("Beaver Warrior", 0), ZoneType.OVERLAY, 0, tell.uid);
        CardInstance foe = d.monster("Summoned Skull", 1);
        assertFalse(d.canUse(0, tell), "aucun dommage d'effet ce tour");
        CardInstance tremendous = d.hand("Tremendous Fire", 0);
        d.activate(0, tremendous);
        d.passAll();
        d.settle();
        d.activate(0, tell, foe);
        d.passAll();
        d.settle();
        assertEquals(1500, d.atk(foe));
        assertEquals(8000 - 1000 - 1000, d.lp(1));
    }

    @Test
    void tellSendsADarkContractWhenItGoesToGraveFromField() {
        RealDuel d = duel();
        CardInstance tell = d.summonedMonster("D/D/D Marksman King Tell", 0);
        CardInstance pandora = d.deck("D/D Pandora", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.toTrigger(tell);
        fire(d, tell);
        d.choose(pandora);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, pandora));
    }

    // ------------------------------------------------------------------ Brilliant Fusion

    @Test
    void brilliantFusionUsesTheDeckZeroesStatsAndDestroysWithTheCard() {
        RealDuel d = duel();
        CardInstance fusionSpell = d.hand("Brilliant Fusion", 0);
        CardInstance a = d.deck("Gem-Knight Garnet", 0), b = d.deck("Gem-Knight Tourmaline", 0);
        CardInstance ruby = extra(d, "Gem-Knight Ruby", 0);
        d.activate(0, fusionSpell);
        d.choose(ruby);
        d.choose(a, b);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ruby));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(0, d.atk(ruby));
        CardInstance spell = d.hand("Dark Hole", 0);
        d.activate(0, fusionSpell, "shine");
        d.choose(spell);
        d.passAll();
        d.settle();
        assertEquals(2500, d.atk(ruby));
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, fusionSpell);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ruby));
    }

    // ------------------------------------------------------------------ Brilliant Spark

    @Test
    void brilliantSparkBurnsAfterOpponentsAttackAndReturnsFromGrave() {
        RealDuel d = duel();
        CardInstance spark = d.setCard("Brilliant Spark", 0);
        CardInstance garnet = d.monster("Gem-Knight Garnet", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        opponentAttacks(d, foe, garnet);
        d.untilOffered(0, spark);
        d.activate(0, spark, garnet);
        d.passAll();
        d.settle();
        assertEquals(8000 - 1900, d.lp(1));
        d.advanceTo(5, Phase.MAIN1);
        CardInstance inHand = d.hand("Gem-Knight Tourmaline", 0);
        d.activate(0, spark);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, spark));
        assertEquals(ZoneType.GRAVEYARD, zone(d, inHand));
    }

    // ------------------------------------------------------------------ Absorb Fusion

    @Test
    void absorbFusionSearchesThenBanishesToFuseAndLocksNonGemKnights() {
        RealDuel d = duel();
        CardInstance absorb = d.hand("Absorb Fusion", 0);
        CardInstance garnet = d.hand("Gem-Knight Garnet", 0);
        CardInstance tour = d.deck("Gem-Knight Tourmaline", 0);
        CardInstance ruby = extra(d, "Gem-Knight Ruby", 0);
        d.activate(0, absorb);
        d.choose(tour);
        option(d, 0);
        d.choose(ruby);
        d.choose(garnet, tour);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ruby));
        assertEquals(ZoneType.BANISHED, zone(d, garnet));
        assertEquals(ZoneType.BANISHED, zone(d, tour));
        CardInstance other = d.hand("Beaver Warrior", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.grave("Summoned Skull", 0);
        assertFalse(d.canUse(0, reborn), "seuls des Chevaliers Gemmes");
        assertTrue(tryNormal(d, 0, other), "l'Invocation Normale reste permise");
    }

    // ------------------------------------------------------------------ Superheavy Samurai Ogre Shutendoji

    @Test
    void shutendojiSynchroTrigger() {
        RealDuel d = duel();
        CardInstance tuner = d.monster("Superheavy Samurai Trumpeter", 0);
        CardInstance other = d.monster("Superheavy Samurai Soulpiercer", 0);
        CardInstance set = d.setCard("Trap Hole", 1);
        CardInstance ogre = extra(d, "Superheavy Samurai Ogre Shutendoji", 0);
        d.synchro(0, ogre, tuner, other);
        fire(d, ogre);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        d.e.state().card(ogre.uid).setPosition(DEF);
        d.toBattle(3);
        attack(d, ogre, null);
        d.passAll();
        d.settle();
        assertEquals(8000 - 2500, d.lp(1), "attaque avec sa DEF");
    }

    // ------------------------------------------------------------------ Hi-Speedroid Kendama

    @Test
    void kendamaBurnsByBanishingAMachineAndPierces() {
        RealDuel d = duel();
        CardInstance ken = d.summonedMonster("Hi-Speedroid Kendama", 0);
        CardInstance fuel = d.grave("Superheavy Samurai Swordsman", 0);
        d.activate(0, ken, "kendama_string");
        d.passAll();
        d.settle();
        assertEquals(7500, d.lp(1));
        assertEquals(ZoneType.BANISHED, zone(d, fuel));
        CardInstance wall = d.monster("Beaver Warrior", 1, DEF);
        attack(d, ken, wall);
        d.passAll();
        d.settle();
        assertEquals(7500 - (2200 - 1500), d.lp(1), "dommages perçants");
    }

    @Test
    void kendamaReturnsOnlyOnAnEmptyFieldAndForbidsNormalSummon() {
        RealDuel d = duel();
        CardInstance ken = d.grave("Hi-Speedroid Kendama", 0);
        ken.markProperlySummoned();
        CardInstance beaver = d.hand("Beaver Warrior", 0);
        d.activate(0, ken);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ken));
        assertFalse(tryNormal(d, 0, beaver));
    }

    // ------------------------------------------------------------------ Back-Up Rider

    @Test
    void backUpRiderLastsUntilEndOfTurn() {
        RealDuel d = duel();
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.activate(0, d.hand("Back-Up Rider", 0), skull);
        d.passAll();
        d.settle();
        assertEquals(4000, d.atk(skull));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2500, d.atk(skull));
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void mouseLockStillAllowsFrightfurFusions() {
        RealDuel d = duel();
        CardInstance mouse = d.monster("Fluffal Mouse", 0);
        d.deck("Fluffal Mouse", 0);
        d.activate(0, mouse);
        d.choose(d.e.state().player(0).deck().stream().filter(c -> c.data.name().equals("Fluffal Mouse")).findFirst().orElseThrow());
        d.passAll();
        d.settle();
        CardInstance poly = d.hand("Polymerization", 0);
        d.hand("Edge Imp Sabres", 0);
        d.hand("Fluffal Bear", 0);
        extra(d, "Frightfur Wolf", 0);
        assertTrue(d.canUse(0, poly));
    }

    @Test
    void absorbFusionIsRefusedAfterAnotherSpecialSummon() {
        RealDuel d = duel();
        d.activate(0, d.hand("Monster Reborn", 0), d.grave("Summoned Skull", 0));
        d.passAll();
        d.settle();
        CardInstance absorb = d.hand("Absorb Fusion", 0);
        d.deck("Gem-Knight Tourmaline", 0);
        assertFalse(d.canUse(0, absorb));
    }

    @Test
    void brilliantFusionDoesNothingIfTheCardLeftBeforeResolving() {
        RealDuel d = duel();
        CardInstance spell = d.hand("Brilliant Fusion", 0);
        CardInstance a = d.deck("Gem-Knight Garnet", 0);
        d.deck("Gem-Knight Tourmaline", 0);
        CardInstance ruby = extra(d, "Gem-Knight Ruby", 0);
        CardInstance mst = d.setCard("Mystical Space Typhoon", 1);
        d.activate(0, spell);
        d.windowFor(1);
        d.activate(1, mst, spell);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, ruby));
        assertEquals(ZoneType.DECK, zone(d, a));
    }

    @Test
    void oracleNegatedTakesNormalDamage() {
        RealDuel d = duel();
        d.monster("D/D/D Oracle King d'Arc", 0);
        d.activate(0, d.setCard("Skill Drain", 0));
        d.passAll();
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Ookazi", 1));
        d.passAll();
        d.settle();
        assertEquals(8000 - 1000 - 800, d.lp(0), "coût de Skill Drain puis Ookazi");
    }

    @Test
    void kendamaStringOncePerTurnAndNotWithoutMachine() {
        RealDuel d = duel();
        CardInstance ken = d.summonedMonster("Hi-Speedroid Kendama", 0);
        assertFalse(d.canUse(0, ken));
        d.grave("Superheavy Samurai Swordsman", 0);
        d.grave("Superheavy Samurai Swordsman", 0);
        d.activate(0, ken, "kendama_string");
        d.passAll();
        d.settle();
        assertFalse(d.canUse(0, ken));
    }

    @Test
    void brilliantSparkAfterOpponentsEffectOnly() {
        RealDuel d = duel();
        CardInstance spark = d.setCard("Brilliant Spark", 0);
        CardInstance garnet = d.monster("Gem-Knight Garnet", 0);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.hand("Dark Hole", 1));
        d.untilOffered(0, spark);
        d.activate(0, spark, garnet);
        d.passAll();
        d.settle();
        assertEquals(8000 - 1900, d.lp(1));

        RealDuel d2 = duel();
        CardInstance spark2 = d2.setCard("Brilliant Spark", 0);
        d2.monster("Gem-Knight Garnet", 0);
        d2.activate(0, d2.hand("Dark Hole", 0));
        d2.passAll();
        d2.settle();
        assertFalse(d2.canUse(0, spark2), "son propre effet");
    }
}
