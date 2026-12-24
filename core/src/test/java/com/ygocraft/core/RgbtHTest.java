package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.CrmsHTest.option;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Raging Battle, lot H. */
class RgbtHTest {

    @Test
    void oneForOneSendsAMonsterAndSummonsALevelOneFromTheDeck() {
        RealDuel d = turn(1);
        CardInstance card = d.hand("One for One", 0), cost = d.hand("Summoned Skull", 0), dancing = d.deck("Dancing Elf", 0);
        d.activate(0, card);
        pick(d, cost);
        pick(d, dancing);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertNotNull(d.onField(0, "Dancing Elf"));
    }

    @Test
    void oneForOneCannotUseItsOnlyLevelOneAsCost() {
        RealDuel d = turn(1);
        CrmsHTest.emptyHand(d, 0);
        CardInstance card = d.hand("One for One", 0);
        d.hand("Dancing Elf", 0);
        assertFalse(d.canUse(0, card));
        d.hand("Summoned Skull", 0);
        assertTrue(d.canUse(0, card));
    }

    @Test
    void magicPlanterSendsAFaceUpContinuousTrapToDrawTwo() {
        RealDuel d = turn(1);
        CardInstance planter = d.hand("Magic Planter", 0), drain = d.setCard("Skill Drain", 0);
        assertFalse(d.canUse(0, planter), "face verso");
        drain.setFaceUp(true);
        int hand = d.handSize(0);
        d.activate(0, planter);
        pick(d, drain);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, drain));
        assertEquals(hand - 1 + 2, d.handSize(0));
    }

    @Test
    void wonderCloverAttacksTwiceButOtherMonstersCannotAttack() {
        RealDuel d = turn(3);
        CardInstance clover = d.hand("Wonder Clover", 0), plant = d.hand("Botanical Lion", 0);
        CardInstance wolf = d.monster("Gene-Warped Warwolf", 0), other = d.monster("Summoned Skull", 0);
        d.activate(0, clover, wolf);
        pick(d, plant);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, plant));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(other.uid, Action.DeclareAttack.DIRECT)).accepted());
        attack(d, wolf, null);
        d.settle();
        attack(d, wolf, null);
        d.settle();
        assertEquals(8000 - 4000, d.lp(1));
    }

    @Test
    void wonderCloverNeedsALevelFourPlantInHand() {
        RealDuel d = turn(1);
        CardInstance clover = d.hand("Wonder Clover", 0);
        d.monster("Mokey Mokey", 0);
        d.hand("Dandylion", 0);                              // Niveau 3
        assertFalse(d.canUse(0, clover));
    }

    @Test
    void forbiddenChaliceBoostsAndNegatesUntilEndOfTurn() {
        RealDuel d = turn(1);
        CardInstance chalice = d.hand("Forbidden Chalice", 0), lion = d.monster("Botanical Lion", 0);
        assertEquals(1900, d.atk(lion));
        d.activate(0, chalice, lion);
        d.settle();
        assertEquals(2000, d.atk(lion), "1600 sans son effet + 400");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1900, d.atk(lion));
    }

    @Test
    void miracleLocusBoostsAttacksTwiceWithoutDealingDamage() {
        RealDuel d = turn(3);
        CardInstance locus = d.setCard("Miracle Locus", 0), wolf = d.monster("Gene-Warped Warwolf", 0);
        CardInstance mokey = d.monster("Mokey Mokey", 1), elf = d.monster("Dancing Elf", 1);
        d.deck("Mokey Mokey", 1);
        int hand = d.handSize(1);
        d.activate(0, locus, wolf);
        d.settle();
        assertEquals(hand + 1, d.handSize(1));
        assertEquals(3000, d.atk(wolf));
        d.toBattle(3);
        attack(d, wolf, mokey);
        d.settle();
        attack(d, wolf, elf);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mokey));
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
        assertEquals(8000, d.lp(1), "aucun dommage de ce monstre");
    }

    @Test
    void miracleLocusSecondAttackCannotBeDirect() {
        RealDuel d = turn(3);
        CardInstance locus = d.setCard("Miracle Locus", 0), wolf = d.monster("Gene-Warped Warwolf", 0);
        CardInstance mokey = d.monster("Mokey Mokey", 1);
        d.activate(0, locus, wolf);
        d.settle();
        d.toBattle(3);
        attack(d, wolf, mokey);
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(wolf.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void miracleLocusNoDamageWhenAttacked() {
        RealDuel d = turn(2);
        CardInstance locus = d.setCard("Miracle Locus", 0), mokey = d.monster("Mokey Mokey", 0);
        CardInstance dance = d.monster("Dancing Elf", 1);       // 300
        attack(d, dance, mokey);
        d.activate(0, locus, mokey);
        d.settle();
        assertEquals(8000, d.lp(1));
    }

    @Test
    void crimsonFireDoublesTheDamageBackWhileRedDragonArchfiendIsThere() {
        RealDuel d = turn(2);
        CardInstance fire = d.setCard("Crimson Fire", 0), sparks = d.hand("Sparks", 1);
        d.activate(1, sparks);
        assertFalse(d.canUse(0, fire), "sans Dragon Rouge");
        d.settle();
        d.monster("Red Dragon Archfiend", 0);
        CardInstance ookazi = d.hand("Ookazi", 1);
        d.activate(1, ookazi);
        d.activate(0, fire);
        d.settle();
        assertEquals(8000 - 200, d.lp(0));
        assertEquals(8000 - 1600, d.lp(1));
    }

    @Test
    void spellOfPainSendsTheDamageToTheOpponent() {
        RealDuel d = turn(2);
        CardInstance pain = d.setCard("Spell of Pain", 0), ookazi = d.hand("Ookazi", 1);
        d.activate(1, ookazi);
        d.activate(0, pain);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(7200, d.lp(1));
        CardInstance pain2 = d.setCard("Spell of Pain", 0);
        assertFalse(d.canUse(0, pain2), "aucun dommage en vue");
    }

    @Test
    void tunerCaptureStealsTheTunerUsedForASynchro() {
        RealDuel d = turn(2);
        CardInstance capture = d.setCard("Tuner Capture", 0);
        CardInstance tuner = d.monster("Junk Synchron", 1), other = d.monster("Mokey Mokey", 1);
        CardInstance extraCard = extra(d, "Armory Arm", 1);
        d.ok(1, new Action.ProcedureSummon(extraCard.uid, List.of(tuner.uid, other.uid), Action.ANY_ZONE));
        d.ok(1, new Action.Select(List.of(0)));
        d.untilOffered(0, capture);
        d.activate(0, capture);
        pick(d, tuner);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tuner));
        assertEquals(0, now(d, tuner).controller());
    }

    @Test
    void overdoomLineBoostsRevivedPlantsAndDestroysItselfAtTheSecondEndPhase() {
        RealDuel d = turn(1);
        CardInstance line = d.setCard("Overdoom Line", 0), reborn = d.hand("Monster Reborn", 0), lion = d.grave("Botanical Lion", 0);
        d.activate(0, line);
        d.settle();
        d.activate(0, reborn, lion);
        d.settle();
        assertEquals(1900 + 1000, d.atk(lion));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, line));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, line));
        assertEquals(1900, d.atk(lion));
    }

    @Test
    void overdoomLineIgnoresOtherPlantsSummons() {
        RealDuel d = turn(1);
        CardInstance line = d.setCard("Overdoom Line", 0), lion = d.hand("Botanical Lion", 0);
        d.activate(0, line);
        d.settle();
        normal(d, 0, lion);
        d.settle();
        assertEquals(1900, d.atk(lion));
    }

    static CardInstance buried(RealDuel d, String name, int p) {
        CardInstance c = extra(d, name, p);
        d.e.state().moveCard(c, ZoneType.GRAVEYARD, p, -1);
        c.markProperlySummoned();
        return c;
    }

    @Test
    void wickedRebirthRevivesASynchroAndDiesWithIt() {
        RealDuel d = turn(3);
        CardInstance rebirth = d.setCard("Wicked Rebirth", 0), dust = buried(d, "Stardust Dragon", 0);
        d.activate(0, rebirth, dust);
        d.settle();
        assertEquals(7200, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dust));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(dust.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.advanceTo(5, Phase.MAIN1);
        d.toBattle(5);
        attack(d, now(d, dust), null);
        d.settle();
        d.advanceTo(6, Phase.MAIN1);
        CardInstance mst = d.hand("Mystical Space Typhoon", 1);
        d.activate(1, mst, rebirth);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dust));
    }

    @Test
    void wickedRebirthLeavesWhenTheMonsterIsDestroyed() {
        RealDuel d = turn(2);
        CardInstance rebirth = d.setCard("Wicked Rebirth", 0), dust = buried(d, "Stardust Dragon", 0);
        CardInstance bewd = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, bewd, null);
        d.activate(0, rebirth, dust);
        d.settle();
        attack(d, d.monster("Summoned Skull", 1), now(d, dust));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, rebirth));
    }

    @Test
    void trapStunNegatesEveryOtherTrap() {
        RealDuel d = turn(2);
        CardInstance stun = d.setCard("Trap Stun", 0), drain = d.setCard("Skill Drain", 1);
        drain.setFaceUp(true);
        CardInstance lion = d.monster("Botanical Lion", 0);
        assertEquals(1600, d.atk(lion));
        CardInstance desserts = d.setCard("Just Desserts", 1);
        attack(d, d.monster("Mokey Mokey", 1), lion);
        d.ok(1, new Action.Pass());
        d.activate(0, stun);
        d.settle();
        assertEquals(1900, d.atk(lion));
        d.activate(1, desserts);
        d.settle();
        assertEquals(8000, d.lp(0), "Juste Récompense annulée");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(1600, d.atk(lion));
    }

    @Test
    void reckonedPowerRevealsACoreAndDestroysFaceDownCards() {
        RealDuel d = turn(1);
        CardInstance power = d.setCard("Reckoned Power", 0), hidden = d.setCard("Jar of Greed", 1), drain = d.setCard("Skill Drain", 1);
        drain.setFaceUp(true);
        assertFalse(d.canUse(0, power), "pas de Noyau");
        CardInstance core = d.hand("Iron Core of Koa'ki Meiru", 0);
        d.activate(0, power);
        pick(d, core);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, hidden));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, drain));
        assertEquals(ZoneType.HAND, zone(d, core));
    }

    @Test
    void automaticLaserDestroysTheSummonedMonsterWithAtLeast1000Atk() {
        RealDuel d = turn(2);
        CardInstance laser = d.setCard("Automatic Laser", 0), core = d.hand("Iron Core of Koa'ki Meiru", 0);
        CardInstance weak = d.hand("Mokey Mokey", 1);
        normal(d, 1, weak);
        assertFalse(d.canUse(0, laser), "300 ATK");
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        CardInstance wolf = d.hand("Gene-Warped Warwolf", 1);
        normal(d, 1, wolf);
        d.untilOffered(0, laser);
        d.activate(0, laser);
        pick(d, core);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wolf));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, weak));
    }

    @Test
    void corneredRatPaysToLowerTheOpposingMonster() {
        RealDuel d = turn(2);
        CardInstance rat = d.setCard("Attack of the Cornered Rat", 0), mine = d.monster("Mokey Mokey", 0);   // Niveau 1, Normal
        rat.setFaceUp(true);
        CardInstance wolf = d.monster("Gene-Warped Warwolf", 1);
        attack(d, wolf, mine);
        d.untilOffered(0, rat);
        d.activate(0, rat);
        option(d, 16);                                       // 1700 LP
        d.settle();
        assertEquals(8000 - 1700, d.lp(0), "seulement les LP payés : ATK adverse 300, comme Mokey Mokey");
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine), "égalité à 300 en Attaque : les deux détruits");
        assertEquals(ZoneType.GRAVEYARD, zone(d, wolf));
    }

    @Test
    void corneredRatOnlyForSmallNormalMonsters() {
        RealDuel d = turn(2);
        CardInstance rat = d.setCard("Attack of the Cornered Rat", 0), mine = d.monster("Dandylion", 0);   // à Effet
        rat.setFaceUp(true);
        attack(d, d.monster("Gene-Warped Warwolf", 1), mine);
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(0, rat));
            d.ok(w.player(), new Action.Pass());
        }
    }

    @Test
    void proofOfPowerlessnessClearsSmallMonstersAndForbidsAttacks() {
        RealDuel d = turn(3);
        CardInstance proof = d.setCard("Proof of Powerlessness", 0);
        CardInstance wolf = d.monster("Gene-Warped Warwolf", 1), skull = d.monster("Summoned Skull", 1);
        assertFalse(d.canUse(0, proof), "pas de Niveau 7+");
        CardInstance bewd = d.monster("Blue-Eyes White Dragon", 0);
        d.activate(0, proof);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wolf));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull), "Niveau 6");
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(bewd.uid, skull.uid)).accepted());
    }

    @Test
    void boneTempleBlockSwapsGraveyardMonstersThenDestroysThem() {
        RealDuel d = turn(1);
        CardInstance block = d.setCard("Bone Temple Block", 0), discard = d.hand("Summoned Skull", 0);
        CardInstance mine = d.grave("Mokey Mokey", 0), theirs = d.grave("Gene-Warped Warwolf", 1);
        d.activate(0, block);
        pick(d, discard);
        pick(d, theirs);
        pick(d, mine);
        option(d, 0);
        option(d, 0);
        d.settle();
        assertEquals(0, now(d, theirs).controller());
        assertEquals(1, now(d, mine).controller());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, theirs));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, theirs), "End Phase du PROCHAIN tour");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
    }

    @Test
    void graveOfTheSuperAncientOrganismStopsBigSpecialSummonedMonsters() {
        RealDuel d = turn(1);
        CardInstance tomb = d.setCard("Grave of the Super Ancient Organism", 0);
        d.activate(0, tomb);
        d.settle();
        CardInstance reborn = d.hand("Monster Reborn", 0), bewd = d.grave("Blue-Eyes White Dragon", 0);
        d.activate(0, reborn, bewd);
        d.settle();
        CardInstance placed = d.monster("Summoned Skull", 0);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(bewd.uid, Action.DeclareAttack.DIRECT)).accepted());
        attack(d, placed, null);
        d.settle();
        assertEquals(8000 - 2500, d.lp(1), "pas Invoqué Spécialement");
    }

    @Test
    void swallowFlipNegatesAnOnSpecialSummonEffect() {
        RealDuel d = turn(1);
        CardInstance flip = d.setCard("Swallow Flip", 1);
        CardInstance tuner = d.monster("Junk Synchron", 0), bug = d.monster("Man-Eater Bug", 0);
        CardInstance warrior = extra(d, "Junk Warrior", 0);
        d.ok(0, new Action.ProcedureSummon(warrior.uid, List.of(tuner.uid, bug.uid), Action.ANY_ZONE));
        d.ok(0, new Action.Select(List.of(0)));
        d.untilOffered(1, flip);
        d.activate(1, flip);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, warrior));
        assertEquals(ZoneType.GRAVEYARD, zone(d, flip));
    }

    @Test
    void swallowFlipIgnoresOnNormalSummonEffects() {
        RealDuel d = turn(1);
        CardInstance flip = d.setCard("Swallow Flip", 1), bird = d.hand("Sonic Bird", 0);
        d.deck("Black Luster Ritual", 0);
        normal(d, 0, bird);
        fire(d, bird);
        assertFalse(d.canUse(1, flip));
    }

    @Test
    void mirrorOfOathsDestroysAMonsterSummonedFromTheDeckAndDraws() {
        RealDuel d = turn(2);
        CardInstance mirror = d.setCard("Mirror of Oaths", 0), rat = d.monster("Giant Rat", 1);
        CardInstance wolf = d.monster("Summoned Skull", 0);
        d.toBattle(2);
        attack(d, rat, wolf);
        d.passAll();
        fire(d, rat);
        d.passAll();
        var choice = (PendingDecision.SelectCards) d.decision();
        CardInstance from = d.e.state().card(choice.candidates().getFirst());
        pick(d, from);
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.SelectCards; i++) option(d, 0);
        int hand = d.handSize(0);
        d.untilOffered(0, mirror);
        d.activate(0, mirror);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, from));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void swallowsNestReplacesAWingedBeastWithOneOfTheSameLevel() {
        RealDuel d = turn(1);
        CardInstance nest = d.hand("Swallow's Nest", 0), bird = d.monster("Sonic Bird", 0), harpie = d.deck("Harpie Lady", 0);
        d.activate(0, nest);
        pick(d, bird);
        pick(d, harpie);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bird));
        assertNotNull(d.onField(0, "Harpie Lady"));
    }

    @Test
    void swallowsNestNeedsAMatchInTheDeck() {
        RealDuel d = turn(1);
        CardInstance nest = d.hand("Swallow's Nest", 0);
        d.monster("Sonic Bird", 0);
        assertFalse(d.canUse(0, nest));
    }

    @Test
    void overwhelmNegatesATrapWithATributeSummonedBigMonster() {
        RealDuel d = turn(1);
        CardInstance overwhelm = d.setCard("Overwhelm", 0);
        CardInstance a = d.monster("Mokey Mokey", 0), b = d.monster("Mokey Mokey", 0), bewd = d.hand("Blue-Eyes White Dragon", 0);
        normal(d, 0, bewd, a, b);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance desserts = d.setCard("Just Desserts", 1);
        d.activate(1, desserts);
        d.activate(0, overwhelm);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, desserts));
    }

    @Test
    void overwhelmNeedsATributeSummonedMonster() {
        RealDuel d = turn(2);
        CardInstance overwhelm = d.setCard("Overwhelm", 0), desserts = d.setCard("Just Desserts", 1);
        d.monster("Blue-Eyes White Dragon", 0);                   // placé, pas Invoqué par Sacrifice
        d.activate(1, desserts);
        assertFalse(d.canUse(0, overwhelm));
    }

    @Test
    void berserkingMovesHalfTheAtkBetweenBeasts() {
        RealDuel d = turn(1);
        CardInstance card = d.setCard("Berserking", 0), a = d.monster("Mad Dog of Darkness", 0), b = d.monster("Pale Beast", 1);
        card.setFaceUp(true);
        int atkA = d.atk(a), atkB = d.atk(b);
        d.activate(0, card, "berserk", a, b);
        pick(d, b);
        d.settle();
        assertEquals(atkB - atkB / 2, d.atk(b));
        assertEquals(atkA + atkB / 2, d.atk(a));
        assertFalse(d.canUse(0, card), "une fois par tour");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(atkA, d.atk(a));
        assertFalse(d.canUse(0, card), "pas en Main Phase adverse");
    }

    @Test
    void wickedRebirthNegatesTheEffects() {
        RealDuel d = turn(1);
        CardInstance rebirth = d.setCard("Wicked Rebirth", 0), dust = buried(d, "Stardust Dragon", 0);
        d.activate(0, rebirth, dust);
        d.settle();
        CrmsHTest.assertStardustNegated(d, dust);
    }

    @Test
    void graveOfTheOrganismStopsTheirEffects() {
        RealDuel d = turn(1);
        CardInstance tomb = d.setCard("Grave of the Super Ancient Organism", 0);
        d.activate(0, tomb);
        d.settle();
        CardInstance reborn = d.hand("Monster Reborn", 0), dust = buried(d, "Stardust Dragon", 0);
        d.activate(0, reborn, dust);
        d.settle();
        CrmsHTest.assertStardustNegated(d, dust);
    }

    @Test
    void overwhelmNegatesAMonsterEffectToo() {
        RealDuel d = turn(1);
        CardInstance overwhelm = d.setCard("Overwhelm", 1);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance a = d.monster("Mokey Mokey", 1), b = d.monster("Mokey Mokey", 1), bewd = d.hand("Blue-Eyes White Dragon", 1);
        normal(d, 1, bewd, a, b);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance bird = d.hand("Sonic Bird", 0);
        d.deck("Black Luster Ritual", 0);
        normal(d, 0, bird);
        fire(d, bird);
        d.untilOffered(1, overwhelm);
        d.activate(1, overwhelm);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bird));
        assertEquals(ZoneType.DECK, d.where(0, ZoneType.DECK, c -> c.data.name().equals("Black Luster Ritual")).getFirst().zone());
    }

    private static final String[] FUZZ = {"Star Blast", "Spirit Force", "Descending Lost Star", "Shining Silver Force", "Half or Nothing",
            "Nightmare Archfiends", "Ebon Arrow", "Fake Explosion", "Synchro Change", "One for One", "Magic Planter", "Wonder Clover",
            "Forbidden Chalice", "Miracle Locus", "Crimson Fire", "Tuner Capture", "Overdoom Line", "Wicked Rebirth", "Trap Stun",
            "Reckoned Power", "Automatic Laser", "Attack of the Cornered Rat", "Proof of Powerlessness", "Bone Temple Block",
            "Grave of the Super Ancient Organism", "Swallow Flip", "Mirror of Oaths", "Swallow's Nest", "Overwhelm", "Berserking",
            "Spell of Pain"};
    private static final String[] PARTNERS = {"Junk Synchron", "Summon Reactor SK", "Iron Core of Koa'ki Meiru", "Botanical Lion",
            "Sonic Bird", "Harpie Lady", "Mad Dog of Darkness", "Mokey Mokey", "Dancing Elf", "Man-Eater Bug", "Summoned Skull",
            "Ookazi", "Just Desserts", "Monster Reborn", "Giant Rat", "Dandylion", "Rose, Warrior of Revenge", "Gene-Warped Warwolf",
            "Red Dragon Archfiend", "Skill Drain"};

    private static void fuzz(int duels, long seed) {
        FocusFuzzTest.run(duels, seed, rng -> {
            List<Long> ids = new java.util.ArrayList<>();
            // toutes les cartes du lot, 2 fois moins probables que leurs partenaires
            while (ids.size() < 40) {
                String name = rng.nextInt(2) == 0 ? FUZZ[rng.nextInt(FUZZ.length)] : PARTNERS[rng.nextInt(PARTNERS.length)];
                if (name.equals("Red Dragon Archfiend")) continue;
                ids.add(RealDuel.card(name).id());
            }
            List<Long> extra = new java.util.ArrayList<>();
            for (String n : new String[]{"Junk Warrior", "Stardust Dragon", "Red Dragon Archfiend", "Armory Arm"})
                for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
            return new com.ygocraft.engine.DuelDeck(ids, extra);
        });
    }

    @Test
    void fuzzLotH() { fuzz(240, 2_600_001); }
}
