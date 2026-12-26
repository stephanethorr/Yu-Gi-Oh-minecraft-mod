package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.OrcsEKit.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Abyss Rising, lot F : les cartes une par une. */
class AbyrFTest {

    /** Le coût « détachez » demande quel Matériel : le premier proposé, puis la chaîne se résout. */
    static void use(RealDuel d) {
        for (int i = 0; i < 6 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            if (d.decision() instanceof PendingDecision.SelectCards q) d.ok(q.player(), new Action.Select(q.candidates().subList(0, q.min())));
            d.passAll();
        }
    }

    // ------------------------------------------------------------------ Gagaga Caesar

    @Test
    void caesarAttacksOnlyWithAnotherGagagaAndIsNoSynchroMaterial() {
        RealDuel d = turn(3);
        CardInstance caesar = d.monster("Gagaga Caesar", 0);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(caesar.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.monster("Gagaga Girl", 0);
        d.ok(0, new Action.DeclareAttack(caesar.uid, Action.DeclareAttack.DIRECT));
        assertTrue(RealDuel.card("Gagaga Caesar").text().contains("cannot be used as a Synchro Material"));
    }

    @Test
    void caesarGivesTheBanishedLevelToEveryGagaga() {
        RealDuel d = main();
        CardInstance caesar = d.monster("Gagaga Caesar", 0), girl = d.monster("Gagaga Girl", 0), other = d.monster("Beaver Warrior", 0);
        CardInstance dragon = d.grave("Galaxy-Eyes Photon Dragon", 0);
        d.activate(0, caesar);
        d.passThenPick(dragon);
        assertEquals(8, d.e.effectiveLevel(now(d, caesar)));
        assertEquals(8, d.e.effectiveLevel(now(d, girl)));
        assertEquals(4, d.e.effectiveLevel(now(d, other)));
        assertEquals(ZoneType.BANISHED, zone(d, dragon));
        assertFalse(d.canUse(0, caesar), "une fois par tour");
    }

    @Test
    void caesarNeedsAGraveMonsterWithAnotherLevel() {
        RealDuel d = main();
        CardInstance caesar = d.monster("Gagaga Caesar", 0);
        assertFalse(d.canUse(0, caesar));
        d.grave("Gagaga Girl", 0);                                    // Niveau 3 = le sien : rien à changer
        assertFalse(d.canUse(0, caesar));
    }

    // ------------------------------------------------------------------ Deep Sweeper

    @Test
    void sweeperTributesItselfAndDestroysASpellOrTrap() {
        RealDuel d = main();
        CardInstance sweeper = d.monster("Deep Sweeper", 0), trap = d.setCard("Mirror Force", 1);
        d.activate(0, sweeper, trap);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sweeper));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    // ------------------------------------------------------------------ Extra Sword

    @Test
    void extraSwordGivesThousandToTheXyzItBuilds() {
        RealDuel d = main();
        CardInstance a = d.monster("Heroic Challenger - Extra Sword", 0), b = d.monster("Heroic Challenger - Extra Sword", 0);
        CardInstance utopia = extra(d, "Number 39: Utopia", 0);
        summonXyz(d, 0, utopia, a, b);
        d.settle();
        assertEquals(4500, d.atk(utopia), "les deux Épées");
    }

    @Test
    void extraSwordDoesNothingForAFusionOrAloneOnTheField() {
        RealDuel d = main();
        CardInstance sword = d.monster("Heroic Challenger - Extra Sword", 0), b = d.monster("Beaver Warrior", 0);
        CardInstance utopia = extra(d, "Number 39: Utopia", 0);
        summonXyz(d, 0, utopia, b, sword);
        d.settle();
        assertEquals(3500, d.atk(utopia));
    }

    @Test
    void extraSwordStillCountsWhenDetachedBeforeItResolves() {
        RealDuel d = main();
        CardInstance sword = d.monster("Heroic Challenger - Extra Sword", 0), b = d.monster("Beaver Warrior", 0);
        CardInstance utopia = extra(d, "Number 39: Utopia", 0);
        summonXyz(d, 0, utopia, sword, b);
        for (int i = 0; i < 10 && d.e.state().chain().isEmpty(); i++) d.settleOneForTest();
        d.e.state().moveCard(now(d, sword), ZoneType.GRAVEYARD, 0, -1);
        d.settle();
        assertEquals(3500, d.atk(utopia));
    }

    @Test
    void extraSwordGainIsNegatedBySkillDrain() {
        RealDuel d = main();
        field(d, "Skill Drain", 1);
        CardInstance sword = d.monster("Heroic Challenger - Extra Sword", 0), b = d.monster("Beaver Warrior", 0);
        CardInstance utopia = extra(d, "Number 39: Utopia", 0);
        summonXyz(d, 0, utopia, sword, b);
        d.settle();
        assertEquals(2500, d.atk(utopia));
    }

    // ------------------------------------------------------------------ Night Watchman

    @Test
    void watchmanDestroysTheDefenderBeforeDamage() {
        RealDuel d = turn(3);
        CardInstance watch = d.monster("Heroic Challenger - Night Watchman", 0), wall = d.monster("Gogogo Golem", 1, DEF);
        attack(d, watch, wall);
        fire(d, watch);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
        assertEquals(8000, d.lp(0), "pas de retour de dommages");
    }

    @Test
    void watchmanIgnoresAttackPositionMonsters() {
        RealDuel d = turn(3);
        CardInstance watch = d.monster("Heroic Challenger - Night Watchman", 0), foe = d.monster("Gogogo Golem", 1);
        attack(d, watch, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
    }

    // ------------------------------------------------------------------ Plesion

    @Test
    void plesionNeedsASeaSerpentToSkipTheTribute() {
        RealDuel d = main();
        CardInstance plesion = d.hand("Mecha Sea Dragon Plesion", 0);
        assertFalse(tryNormal(d, 0, plesion), "Niveau 5 sans Serpent de Mer");
        d.monster("Spined Gillman", 0);
        assertTrue(tryNormal(d, 0, plesion));
    }

    @Test
    void plesionDestroysOnlyFaceUpOpponentCards() {
        RealDuel d = main();
        CardInstance plesion = d.monster("Mecha Sea Dragon Plesion", 0), water = d.monster("Deep Sweeper", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1), hidden = d.setCard("Mirror Force", 1);
        var offer = d.offer(0, plesion).orElseThrow();
        assertFalse(offer.targetCandidates().contains(hidden.uid));
        d.activate(0, plesion, foe);
        d.passThenPick(water);
        assertEquals(ZoneType.GRAVEYARD, zone(d, water));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertFalse(d.canUse(0, plesion), "une fois par tour");
    }

    // ------------------------------------------------------------------ Missing Force

    @Test
    void missingForceTakesControlThenBlocksSpecialSummonsAndBattle() {
        RealDuel d = turn(3);
        CardInstance force = d.monster("Missing Force", 0), foe = d.monster("Gogogo Giant", 1), clerk = d.hand("Gagaga Clerk", 0);
        d.activate(0, force, foe);
        d.passAll();
        assertEquals(0, now(d, foe).controller());
        assertEquals(ZoneType.GRAVEYARD, zone(d, force));
        d.monster("Gagaga Girl", 0);
        assertFalse(tryProcedure(d, 0, clerk), "pas d'Invocation Spéciale ce tour");
        d.ok(0, new Action.NextPhase());
        assertNotEquals(Phase.BATTLE, d.e.state().phase(), "pas de Battle Phase");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1, now(d, foe).controller(), "rendu à la End Phase");
    }

    @Test
    void missingForceNeedsToBeAloneAndNoEarlierSpecialSummon() {
        RealDuel d = main();
        CardInstance force = d.monster("Missing Force", 0);
        d.monster("Gogogo Giant", 1);
        assertTrue(d.canUse(0, force));
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, force));
        d.e.state().moveCard(beaver, ZoneType.GRAVEYARD, 0, -1);
        d.monster("Gagaga Girl", 0);
        CardInstance clerk = d.hand("Gagaga Clerk", 0);
        procedure(d, 0, clerk);
        d.settle();
        d.e.state().moveCard(now(d, clerk), ZoneType.GRAVEYARD, 0, -1);
        d.e.state().moveCard(d.onField(0, "Gagaga Girl"), ZoneType.GRAVEYARD, 0, -1);
        assertFalse(d.canUse(0, force), "déjà une Invocation Spéciale");
    }

    // ------------------------------------------------------------------ One-Eyed Skill Gainer

    @Test
    void skillGainerCopiesTheNameAndEffectOfAnOpposingXyzOnce() {
        RealDuel d = main();
        CardInstance gainer = xyz(d, "One-Eyed Skill Gainer", 0, 3), leviathan = xyz(d, "Number 17: Leviathan Dragon", 1, 2);
        d.activate(0, gainer, leviathan);
        use(d);
        assertEquals("Number 17: Leviathan Dragon", com.ygocraft.engine.effect.Filters.nameOf(now(d, gainer)));
        assertEquals(2500, d.atk(gainer), "l'ATK ne change pas");
        d.activate(0, gainer, "surge");
        use(d);
        assertEquals(3000, d.atk(gainer));
        assertEquals(1, units(d, gainer));
        assertTrue(d.offer(0, gainer, "skill_gain").isEmpty(), "une seule fois");
    }

    @Test
    void skillGainerNeedsAFaceUpXyzOfTheOpponent() {
        RealDuel d = main();
        CardInstance gainer = xyz(d, "One-Eyed Skill Gainer", 0, 3);
        xyz(d, "Number 39: Utopia", 0, 1);
        d.monster("Beaver Warrior", 1);
        assertFalse(d.canUse(0, gainer));
    }

    // ------------------------------------------------------------------ Gagaga Cowboy

    @Test
    void cowboyInDefenseBurns800() {
        RealDuel d = main();
        CardInstance cowboy = xyz(d, "Gagaga Cowboy", 0, 2);
        cowboy.setPosition(DEF);
        d.activate(0, cowboy);
        use(d);
        assertEquals(7200, d.lp(1));
        assertEquals(1, units(d, cowboy));
    }

    @Test
    void cowboyInAttackBoostsOnlyDuringTheDamageStep() {
        RealDuel d = turn(3);
        CardInstance cowboy = xyz(d, "Gagaga Cowboy", 0, 2), foe = d.monster("Gogogo Giant", 1);   // 2000
        d.activate(0, cowboy);
        use(d);
        assertEquals(1500, d.atk(cowboy), "pas avant le combat");
        attack(d, cowboy, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "2500 contre 1500");
        assertEquals(7000, d.lp(1));
        assertEquals(1500, d.atk(cowboy));
    }

    @Test
    void cowboyEffectEndsWithTheTurn() {
        RealDuel d = turn(3);
        CardInstance cowboy = xyz(d, "Gagaga Cowboy", 0, 2), foe = d.monster("Gogogo Giant", 1);
        d.activate(0, cowboy);
        use(d);
        d.advanceTo(5, Phase.MAIN1);
        attack(d, cowboy, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
    }

    // ------------------------------------------------------------------ Gandiva

    @Test
    void gandivaIsBuiltFromWarriorsAndShootsSpecialSummonedSmallMonsters() {
        RealDuel d = main();
        CardInstance a = d.monster("Heroic Challenger - Night Watchman", 0), b = d.monster("Gagaga Magician", 0);
        CardInstance gandiva = extra(d, "Heroic Champion - Gandiva", 0);
        assertFalse(tryProcedure(d, 0, gandiva, a, b), "Magicien : pas un Guerrier");
        CardInstance w = d.monster("Heroic Challenger - Extra Sword", 0);
        summonXyz(d, 0, gandiva, a, w);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gandiva));
    }

    @Test
    void gandivaDestroysAnOpposingSpecialSummon() {
        RealDuel d = turn(2);
        CardInstance gandiva = xyz(d, "Heroic Champion - Gandiva", 0, 2);
        d.monster("Gagaga Girl", 1);
        CardInstance clerk = d.hand("Gagaga Clerk", 1);
        procedure(d, 1, clerk);
        fire(d, gandiva);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, clerk));
        assertEquals(1, units(d, gandiva));
    }

    // ------------------------------------------------------------------ Kusanagi

    @Test
    void kusanagiNegatesATrapAndGrows() {
        RealDuel d = turn(3);
        CardInstance kusanagi = xyz(d, "Heroic Champion - Kusanagi", 0, 3), force = d.setCard("Mirror Force", 1);
        attack(d, kusanagi, null);
        d.windowFor(1);
        d.activate(1, force);
        d.windowFor(0);
        d.activate(0, kusanagi);
        use(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, force));
        assertEquals(3000, d.atk(kusanagi));
        assertEquals(2, units(d, kusanagi));
    }

    // ------------------------------------------------------------------ Different Dimension Deepsea Trench

    @Test
    void trenchBanishesAWaterMonsterAndGivesItBackWhenDestroyed() {
        RealDuel d = main();
        CardInstance trench = d.hand("Different Dimension Deepsea Trench", 0), sweeper = d.grave("Deep Sweeper", 0);
        d.activate(0, trench);
        d.passThenPick(sweeper);
        assertEquals(ZoneType.BANISHED, zone(d, sweeper));
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, now(d, trench));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sweeper));
        assertEquals(0, now(d, sweeper).controller());
    }

    @Test
    void trenchNeedsAWaterMonster() {
        RealDuel d = main();
        d.assertNeverOffered(0, d.hand("Different Dimension Deepsea Trench", 0));
    }

    // ------------------------------------------------------------------ Heroic Gift

    @Test
    void heroicGiftRaisesTheOpponentTo8000AndDraws() {
        RealDuel d = main();
        CardInstance gift = d.setCard("Heroic Gift", 0);
        assertFalse(d.canUse(0, gift), "adversaire à 8000");
        setLifePoints(d, 1, 2000);
        int hand = d.handSize(0);
        d.activate(0, gift);
        d.passAll();
        assertEquals(8000, d.lp(1));
        assertEquals(hand + 2, d.handSize(0));
        CardInstance second = d.setCard("Heroic Gift", 0);
        setLifePoints(d, 1, 100);
        assertFalse(d.canUse(0, second), "un seul par tour");
    }

    // ------------------------------------------------------------------ Heroic Advance

    @Test
    void heroicAdvanceRedirectsDoublesAndNobodyDies() {
        RealDuel d = turn(2);
        CardInstance watch = d.monster("Heroic Challenger - Night Watchman", 0), sword = d.monster("Heroic Challenger - Extra Sword", 0);
        CardInstance advance = d.setCard("Heroic Advance", 0), foe = d.monster("Gogogo Giant", 1);   // 2000
        attack(d, foe, watch);
        d.windowFor(0);
        d.activate(0, advance, sword);
        d.passAll();
        assertEquals(8000, d.lp(0), "2000 contre 2000 : aucun dommage");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sword));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, watch));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(1000, d.atk(sword));
    }

    @Test
    void heroicAdvanceNeedsAnotherSmallHeroic() {
        RealDuel d = turn(2);
        CardInstance watch = d.monster("Heroic Challenger - Night Watchman", 0), advance = d.setCard("Heroic Advance", 0);
        d.monster("Beaver Warrior", 0);
        attack(d, d.monster("Gogogo Giant", 1), watch);
        d.assertNeverOffered(0, advance);
    }

    // ------------------------------------------------------------------ That Wacky Alchemy!

    @Test
    void wackyAlchemyAnswersAnOpposingSpellGoingToTheGrave() {
        RealDuel d = turn(2);
        CardInstance alchemy = d.setCard("That Wacky Alchemy!", 0), foe = d.monster("Gogogo Giant", 1);
        CardInstance hole = d.hand("Pot of Greed", 1);
        d.activate(1, hole);
        d.untilOffered(0, alchemy);
        d.activate(0, alchemy, foe);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void wackyAlchemyIgnoresYourOwnSpells() {
        RealDuel d = main();
        CardInstance alchemy = d.setCard("That Wacky Alchemy!", 0);
        d.monster("Gogogo Giant", 1);
        d.activate(0, d.hand("Pot of Greed", 0));
        d.assertNeverOffered(0, alchemy);
    }
}
