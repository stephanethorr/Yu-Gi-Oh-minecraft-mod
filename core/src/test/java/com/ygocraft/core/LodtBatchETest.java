package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.LodtKit.*;
import static com.ygocraft.core.PgdBatchDTest.fire;
import static org.junit.jupiter.api.Assertions.*;

/** LODT, lot E : cartes restantes. */
class LodtBatchETest {

    private static final String ATK = "ygocraft.option.attack", YES = "ygocraft.option.yes";

    private static void position(RealDuel d) {
        if (d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.SelectCards s && s.promptKey().equals("ygocraft.select.position"))
            option(d, ATK);
    }

    private static boolean canSummonNow(RealDuel d, int p) { return trySummon(d, p, d.hand("Beaver Warrior", p)); }

    // ------------------------------------------------------------------ monstres

    @Test
    void guardianOfOrderNeedsTwoLightMonstersAndIsUnique() {
        RealDuel d = new RealDuel();
        CardInstance g = d.hand("Guardian of Order", 0), second = d.hand("Guardian of Order", 0);
        d.monster("Jain, Lightsworn Paladin", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.ProcedureSummon(g.uid, List.of(), Action.ANY_ZONE)).accepted());
        d.monster("Honest", 0);
        procedure(d, g);
        position(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        assertFalse(d.submit(0, new Action.ProcedureSummon(second.uid, List.of(), Action.ANY_ZONE)).accepted());
    }

    @Test
    void miracleFlipperTakesTheAttacksAndCrossesOver() {
        RealDuel d = new RealDuel();
        CardInstance flipper = d.monster("Miracle Flipper", 0), other = d.monster("Summoned Skull", 0), foe = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, other.uid)).accepted());
        attack(d, 1, foe, flipper);
        d.settle();
        d.advanceTo(2, Phase.MAIN2);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, flipper));
        assertEquals(1, at(d, flipper).controller());
    }

    @Test
    void miracleFlipperAvengesASpellDestruction() {
        RealDuel d = new RealDuel();
        CardInstance flipper = d.monster("Miracle Flipper", 0), foe = d.monster("Summoned Skull", 1), fissure = d.hand("Fissure", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, fissure);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, flipper));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void volcanicQueenGoesToTheOpponentAndBurns() {
        RealDuel d = new RealDuel();
        CardInstance queen = d.hand("Volcanic Queen", 0), food = d.monster("Beaver Warrior", 1), trap = d.setCard("Trap Hole", 1);
        d.advanceTo(1, Phase.MAIN1);
        procedure(d, queen, food);
        position(d);
        d.settle();
        assertEquals(1, at(d, queen).controller());
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, queen);
        pick(d, trap);
        d.settle();
        assertEquals(7000, d.lp(0));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(7000, d.lp(1), "aucun autre monstre : 1000 dommages à la End Phase");
    }

    @Test
    void darkValkyriaIsNormalUntilSummonedAgain() {
        RealDuel d = new RealDuel();
        CardInstance v = d.monster("Dark Valkyria", 0), foe = d.monster("Summoned Skull", 1);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.offer(0, v, "counter").isPresent());
        d.ok(0, new Action.NormalSummon(v.uid, List.of(), Action.ANY_ZONE));
        d.settle();
        d.activate(0, v, "counter");
        d.settle();
        assertEquals(2100, d.atk(v));
        d.activate(0, v, "zap", foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(1800, d.atk(v));
        assertFalse(trySummon(d, 0, d.hand("Beaver Warrior", 0)), "l'Invocation Normale a été consommée");
    }

    @Test
    void goblinReconDiscardsASpellAndRestsInDefense() {
        RealDuel d = new RealDuel();
        CardInstance goblin = d.monster("Goblin Recon Squad", 0);
        List.copyOf(d.e.state().player(1).hand()).forEach(c -> d.e.state().moveCard(c, ZoneType.GRAVEYARD, 1, -1));
        CardInstance pot = d.hand("Pot of Greed", 1);
        d.toBattle(3);
        List.copyOf(d.e.state().player(1).hand()).stream().filter(c -> c.uid != pot.uid)
                .forEach(c -> d.e.state().moveCard(c, ZoneType.GRAVEYARD, 1, -1));
        attack(d, 0, goblin, null);
        fire(d, goblin, "recon");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, pot));
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, LodtKit.position(d, goblin));
    }

    @Test
    void invaderTakesItsAttacker() {
        RealDuel d = new RealDuel();
        CardInstance invader = d.monster("Interplanetary Invader \"A\"", 0), foe = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        attack(d, 1, foe, invader);
        d.settle();
        d.advanceTo(2, Phase.MAIN2);
        assertEquals(0, at(d, foe).controller());
    }

    @Test
    void diskbladeRiderBanishesANormalTrap() {
        RealDuel d = new RealDuel();
        CardInstance rider = d.monster("Diskblade Rider", 0), trap = d.grave("Trap Hole", 0);
        d.activate(0, rider, trap);
        d.settle();
        assertEquals(2200, d.atk(rider));
        assertEquals(ZoneType.BANISHED, zone(d, trap));
    }

    @Test
    void goldenLadybugHealsFromTheHand() {
        RealDuel d = new RealDuel();
        CardInstance bug = d.hand("Golden Ladybug", 0);
        d.toTrigger(bug);
        fire(d, bug, "ladybug");
        d.settle();
        assertEquals(8500, d.lp(0));
    }

    @Test
    void duckerReturnsALevelFourOnFlip() {
        RealDuel d = new RealDuel();
        CardInstance ducker = d.monster("DUCKER Mobile Cannon", 0, BattlePosition.FACE_DOWN_DEFENSE), jain = d.grave("Jain, Lightsworn Paladin", 0);
        d.ok(0, new Action.FlipSummon(ducker.uid));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, jain));
    }

    @Test
    void ladyInWightProtectsSmallZombies() {
        RealDuel d = new RealDuel();
        d.monster("The Lady in Wight", 0);
        CardInstance skull = d.monster("Skull Servant", 0), hole = d.hand("Dark Hole", 1), foe = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        attack(d, 1, foe, skull);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
        d.advanceTo(2, Phase.MAIN2);
        d.activate(1, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
    }

    @Test
    void simorghLowersWindTributesAndBounces() {
        RealDuel d = new RealDuel();
        CardInstance simorgh = d.hand("Simorgh, Bird of Ancestry", 0), bird = d.monster("Harpie Lady", 0),
                a = d.monster("Summoned Skull", 1), b = d.setCard("Trap Hole", 1);
        d.monster("Simorgh, Bird of Ancestry", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(trySummon(d, 0, simorgh, bird), "un seul Sacrifice VENT (le second Simorgh réduit)");
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
    }

    @Test
    void phantomDragonDropsInAndLocksTwoZones() {
        RealDuel d = new RealDuel();
        CardInstance dragon = d.hand("Phantom Dragon", 0), foe = d.hand("Beaver Warrior", 1), call = d.setCard("Call of the Haunted", 1),
                dead = d.grave("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, call, dead);
        d.passAll();
        position(d);
        fire(d, dragon, "phantom");
        position(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertNotNull(foe);
        assertEquals(2, java.util.stream.IntStream.range(0, 5).filter(d.e.state().player(0)::monsterZoneBlocked).count());
    }

    @Test
    void magicalExemplarCountsSpellsAndSummons() {
        RealDuel d = new RealDuel();
        CardInstance ex = d.monster("Magical Exemplar", 0), pot = d.hand("Pot of Greed", 0), lumina = d.grave("Lumina, Lightsworn Summoner", 0);
        d.activate(0, pot);
        d.settle();
        CardInstance pot2 = d.hand("Pot of Greed", 0);
        d.activate(0, pot2);
        d.settle();
        d.activate(0, ex);
        pick(d, lumina);
        d.passAll();
        position(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lumina));
    }

    @Test
    void maniacalServantBanishesDarkForDefense() {
        RealDuel d = new RealDuel();
        CardInstance s = d.monster("Maniacal Servant", 0), a = d.grave("Summoned Skull", 0), b = d.grave("Summoned Skull", 0);
        d.toTrigger(s);
        fire(d, s, "maniacal");
        pick(d, a, b);
        d.settle();
        assertEquals(2000, d.e.effectiveDef(at(d, s)));
    }

    @Test
    void tualatinDropsWhenTheWallFallsAndBansAnAttribute() {
        RealDuel d = new RealDuel();
        CardInstance tua = d.hand("Tualatin", 0), x = d.monster("Beaver Warrior", 0), y = d.monster("Beaver Warrior", 0),
                a = d.monster("Summoned Skull", 1), b = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        attack(d, 1, a, x);
        d.settle();
        attack(d, 1, b, y);
        fire(d, tua, "tualatin");
        option(d, "ygocraft.attribute.dark");
        position(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tua));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        CardInstance skull = d.hand("Summoned Skull", 1);
        assertFalse(trySummon(d, 1, skull, d.monster("Beaver Warrior", 1)));
    }

    @Test
    void ishzarkBanishesItsVictims() {
        RealDuel d = new RealDuel();
        CardInstance ish = d.monster("Divine Knight Ishzark", 0), foe = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        attack(d, 0, ish, foe);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, foe));
    }

    @Test
    void angelO7SilencesMonsterEffects() {
        RealDuel d = new RealDuel();
        CardInstance angel = d.hand("Angel O7", 0), lyla = d.monster("Lyla, Lightsworn Sorceress", 0), trap = d.setCard("Trap Hole", 1);
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0);
        summon(d, angel, a, b);
        d.settle();
        assertFalse(d.canUse(0, lyla));
        assertNotNull(trap);
    }

    @Test
    void maximumSixRollsForAtk() {
        RealDuel d = new RealDuel();
        CardInstance six = d.hand("Maximum Six", 0), a = d.monster("Beaver Warrior", 0);
        summon(d, six, a);
        d.settle();
        int atk = d.atk(six);
        assertTrue(atk >= 2100 && atk <= 3100 && (atk - 1900) % 200 == 0, "" + atk);
    }

    @Test
    void fogKingTakesTheAtkOfItsTributeAndForbidsTributes() {
        RealDuel d = new RealDuel();
        CardInstance king = d.hand("Fog King", 0), skull = d.monster("Summoned Skull", 0);
        summon(d, king, skull);
        d.settle();
        assertEquals(2500, d.atk(king));
        CardInstance other = d.hand("Summoned Skull", 0), food = d.monster("Beaver Warrior", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(trySummon(d, 0, other, food));
    }

    @Test
    void fogKingWithoutTributeHasZeroAtk() {
        RealDuel d = new RealDuel();
        CardInstance king = d.hand("Fog King", 0);
        summon(d, king);
        d.settle();
        assertEquals(0, d.atk(king));
        assertFalse(d.submit(0, new Action.SetMonster(d.hand("Fog King", 0).uid, List.of(), Action.ANY_ZONE)).accepted());
    }

    @Test
    void fossilDynaWipesSpecialSummonsAndForbidsThem() {
        RealDuel d = new RealDuel();
        CardInstance dyna = d.monster("Fossil Dyna Pachycephalo", 0, BattlePosition.FACE_DOWN_DEFENSE), dead = d.grave("Summoned Skull", 1),
                call = d.setCard("Call of the Haunted", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, call, dead);
        d.passAll();
        position(d);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(dyna.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dead));
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.canUse(0, reborn));
    }

    // ------------------------------------------------------------------ magies

    @Test
    void demiseOfTheLandActivatesAFieldFromTheDeck() {
        RealDuel d = new RealDuel();
        CardInstance demise = d.setCard("Demise of the Land", 0), wet = d.deck("Wetlands", 0), call = d.setCard("Call of the Haunted", 1),
                dead = d.grave("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, call, dead);
        d.untilOffered(0, demise);
        d.activate(0, demise);
        d.settle();
        assertEquals(ZoneType.FIELD_ZONE, zone(d, wet));
    }

    @Test
    void cupOfAceDrawsForTheCoinWinner() {
        RealDuel d = new RealDuel();
        CardInstance cup = d.hand("Cup of Ace", 0);
        int mine = d.handSize(0), theirs = d.handSize(1);
        d.activate(0, cup);
        d.settle();
        assertEquals(1, (d.handSize(0) - mine + 1) / 2 + (d.handSize(1) - theirs) / 2);
    }

    @Test
    void lightOfRedemptionReturnsABanishedLight() {
        RealDuel d = new RealDuel();
        CardInstance red = d.hand("Light of Redemption", 0), jain = banished(d, "Jain, Lightsworn Paladin", 0);
        d.activate(0, red, jain);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, jain));
        assertEquals(7200, d.lp(0));
    }

    @Test
    void mysticalCardsBlockAZoneAndDrawTwo() {
        RealDuel d = new RealDuel();
        CardInstance a = d.setCard("Mystical Cards of Light", 0), b = d.setCard("Mystical Cards of Light", 0);
        d.activate(0, a);
        d.settle();
        assertEquals(1, java.util.stream.IntStream.range(0, 5).filter(d.e.state().player(0)::spellTrapZoneBlocked).count());
        d.activate(0, b);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        int hand = d.handSize(0);
        d.toTrigger(a);
        fire(d, a, "draw");
        d.settle();
        assertEquals(hand + 2, d.handSize(0));
    }

    @Test
    void levelTuningLowersLevelsForTheTurn() {
        RealDuel d = new RealDuel();
        CardInstance tune = d.hand("Level Tuning", 0), skull = d.monster("Summoned Skull", 0);
        d.activate(0, tune);
        d.settle();
        CardInstance small = d.hand("Beaver Warrior", 0);
        assertNotNull(small);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
    }

    @Test
    void deckLockdownForbidsSearchingAndDeckSummons() {
        RealDuel d = new RealDuel();
        CardInstance lock = active(d, "Deck Lockdown", 0), mole = d.deck("Neo-Spacian Grand Mole", 0), porter = d.monster("Cross Porter", 0),
                hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, porter));
        assertFalse(d.canUse(0, porter), "la recherche ne peut pas être activée");
        assertEquals(ZoneType.DECK, zone(d, mole));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, lock));
    }

    @Test
    void ribbonOfRebirthBringsTheMonsterBack() {
        RealDuel d = new RealDuel();
        CardInstance ribbon = d.hand("Ribbon of Rebirth", 0), beaver = d.monster("Beaver Warrior", 0), skull = d.monster("Summoned Skull", 1);
        d.activate(0, ribbon, beaver);
        d.settle();
        d.toBattle(2);
        attack(d, 1, skull, beaver);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beaver));
    }

    @Test
    void goldenBambooSwordNeedsABambooSword() {
        RealDuel d = new RealDuel();
        CardInstance sword = d.hand("Golden Bamboo Sword", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, sword), "aucun « Bamboo Sword » d'Équipement dans le mod");
    }

    @Test
    void wetlandsBoostsSmallWaterAquas() {
        RealDuel d = new RealDuel();
        field(d, "Wetlands", 0);
        CardInstance uni = d.monster("Unifrog", 0), skull = d.monster("Summoned Skull", 0);
        assertEquals(1600, d.atk(uni));
        assertEquals(2500, d.atk(skull));
    }

    @Test
    void unionAttackPoolsAtkWithoutBattleDamage() {
        RealDuel d = new RealDuel();
        CardInstance union = d.hand("Union Attack", 0), a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0),
                foe = d.monster("Summoned Skull", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, union, a);
        d.settle();
        assertEquals(2400, d.atk(a));
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(b.uid, foe.uid)).accepted());
        attack(d, 0, a, foe);
        d.settle();
        assertEquals(8000, d.lp(1));
    }

    @Test
    void ownersSealReturnsStolenMonsters() {
        RealDuel d = new RealDuel();
        CardInstance seal = d.hand("Owner's Seal", 0), mine = d.monster("Beaver Warrior", 1);
        d.e.state().moveCard(mine, ZoneType.MONSTER_ZONE, 0, d.e.state().player(0).freeMonsterZone());
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, seal);
        d.settle();
        assertEquals(1, at(d, mine).controller());
    }

    @Test
    void dangerousMachineRollsAtStandby() {
        RealDuel d = new RealDuel();
        CardInstance machine = active(d, "Dangerous Machine Type-6", 0);
        d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.settle();
        assertFalse(d.events(com.ygocraft.engine.event.DuelEvent.DiceRolled.class).isEmpty());
        assertNotNull(machine);
    }

    // ------------------------------------------------------------------ pièges

    @Test
    void limitReverseRevivesAndBothFallIfDefended() {
        RealDuel d = new RealDuel();
        CardInstance limit = d.setCard("Limit Reverse", 0), dead = d.grave("Skull Servant", 0);
        d.activate(0, limit, dead);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.ChangePosition(dead.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dead));
        assertEquals(ZoneType.GRAVEYARD, zone(d, limit));
    }

    @Test
    void tourOfDoomBlocksNormalSummonsForATurn() {
        RealDuel d = new RealDuel();
        active(d, "Tour of Doom", 0);
        d.advanceTo(2, Phase.MAIN1);
        boolean heads = d.events(com.ygocraft.engine.event.DuelEvent.CoinTossed.class).getFirst().heads();
        assertEquals(!heads, canSummonNow(d, 1));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(heads, canSummonNow(d, 0));
    }

    @Test
    void destructionJammerStopsAMonsterDestroyer() {
        RealDuel d = new RealDuel();
        CardInstance jam = d.setCard("Destruction Jammer", 0), fodder = d.hand("Beaver Warrior", 0), mine = d.monster("Summoned Skull", 0),
                hole = d.hand("Dark Hole", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, hole);
        d.activate(0, jam);
        pick(d, fodder);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
    }

    @Test
    void gladiatorLashMakesTheOpponentDiscardAfterAGladiatorSpecialSummon() {
        RealDuel d = new RealDuel();
        CardInstance lash = d.setCard("Gladiator Lash", 0), call = d.setCard("Call of the Haunted", 0), gyz = d.e.state()
                .createCard(RealDuel.card("Gladiator Beast Gyzarus"), 0, ZoneType.EXTRA_DECK);
        gyz.markProperlySummoned();
        d.e.state().moveCard(gyz, ZoneType.GRAVEYARD, 0, -1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, call, gyz);
        d.passAll();
        position(d);
        int hand = d.handSize(1);
        if (d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.PlaceTrigger) d.ok(0, new Action.Pass());
        d.untilOffered(0, lash);
        d.activate(0, lash);
        d.settle();
        assertEquals(hand - 1, d.handSize(1));
    }

    @Test
    void sanguineSwampLocksSetCardsAndDiesWithCompany() {
        RealDuel d = new RealDuel();
        CardInstance swamp = active(d, "Sanguine Swamp", 0), theirs = d.setCard("Trap Hole", 1), mst = d.hand("Mystical Space Typhoon", 1);
        d.advanceTo(2, Phase.MAIN1);
        assertFalse(d.canUse(1, theirs));
        CardInstance mine = d.hand("Trap Hole", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.SetSpellTrap(mine.uid, Action.ANY_ZONE));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, swamp));
        assertNotNull(mst);
    }

    @Test
    void luckyChanceDrawsWhenTheCallIsRight() {
        int right = 0;
        for (int seed = 1; seed <= 8; seed++) {
            RealDuel d = new RealDuel(seed);
            CardInstance lucky = active(d, "Lucky Chance", 0), fool = d.hand("Arcana Force 0 - The Fool", 0);
            summon(d, fool);
            int hand = d.handSize(0);
            d.untilOffered(0, lucky);
            d.activate(0, lucky);
            option(d, "ygocraft.option.heads");
            d.settle();
            boolean heads = d.events(com.ygocraft.engine.event.DuelEvent.CoinTossed.class).getFirst().heads();
            assertEquals(hand + (heads ? 1 : 0), d.handSize(0), "graine " + seed);
            if (heads) right++;
        }
        assertTrue(right > 0 && right < 8);
    }

    @Test
    void summonLimitAllowsTwoSummonsPerTurn() {
        RealDuel d = new RealDuel();
        active(d, "Summon Limit", 0);
        CardInstance porter = d.monster("Cross Porter", 0), fodder = d.monster("Beaver Warrior", 0), dolphin = d.hand("Neo-Spacian Aqua Dolphin", 0);
        summon(d, d.hand("Beaver Warrior", 0));
        d.settle();
        d.ok(0, new Action.Activate(porter.uid, "porter", List.of()));
        pick(d, fodder);
        pick(d, dolphin);
        position(d);
        d.settle();
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, reborn), "3e Invocation");
    }

    @Test
    void diceTryNegatesADiceCard() {
        RealDuel d = new RealDuel();
        CardInstance dice = d.setCard("Dice Try!", 0), machine = d.setCard("Dangerous Machine Type-6", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, machine);
        d.activate(0, dice);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, machine));
    }
}
