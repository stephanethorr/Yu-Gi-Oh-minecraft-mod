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

/** Magies et Pièges de TDGS : un test par carte. */
class TdgsSpellTrapTest {
    private static void cast(RealDuel d, CardInstance c, CardInstance... targets) {
        d.activate(0, c, targets);
        d.settle();
    }

    @Test
    void fightingSpiritGrowsWithEnemiesAndShields() {
        RealDuel d = turn(2);
        CardInstance mine = d.monster("Beaver Warrior", 0), skull = d.monster("Summoned Skull", 1), spirit = d.hand("Fighting Spirit", 0);
        d.advanceTo(3, Phase.MAIN1);
        int base = d.atk(mine);
        cast(d, spirit, mine);
        assertEquals(base + 300, d.atk(mine));
        d.advanceTo(4, Phase.MAIN1);
        attack(d, skull, mine);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, spirit));
    }

    @Test
    void dominoEffectChainsADestruction() {
        RealDuel d = turn(3);
        CardInstance domino = d.hand("Domino Effect", 0), skull = d.monster("Summoned Skull", 0), fodder = d.monster("Kuriboh", 0);
        CardInstance weak = d.monster("Mystical Elf", 1), other = d.monster("Beaver Warrior", 1);
        cast(d, domino);
        attack(d, skull, weak);
        fire(d, domino, other);
        pick(d, fodder);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test
    void junkBarrageBurnsHalfTheAtk() {
        RealDuel d = turn(3);
        CardInstance skull = d.monster("Summoned Skull", 0), foe = d.monster("Beaver Warrior", 1);
        cast(d, d.hand("Junk Barrage", 0), skull);
        attack(d, skull, foe);
        d.settle();
        assertEquals(8000 - 1300 - 600, d.lp(1));
    }

    @Test
    void battleTunedAddsTheBanishedTunerAtk() {
        RealDuel d = turn(1);
        CardInstance mine = d.monster("Beaver Warrior", 0), tuner = d.grave("Junk Synchron", 0);
        int base = d.atk(mine);
        cast(d, d.hand("Battle Tuned", 0), mine);
        assertEquals(base + 1300, d.atk(mine));
        assertEquals(ZoneType.BANISHED, zone(d, tuner));
    }

    @Test
    void deSynchroGivesBackTheMaterials() {
        RealDuel d = turn(1);
        CardInstance tuner = d.monster("Nitro Synchron", 0), hog = d.monster("Quillbolt Hedgehog", 0), lily = d.monster("Counselor Lily", 0);
        CardInstance android = extra(d, "Magical Android", 0);
        procedure(d, 0, android, lily, hog);
        d.settle();
        cast(d, d.hand("De-Synchro", 0), android);
        assertEquals(ZoneType.EXTRA_DECK, zone(d, android));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lily));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hog));
    }

    @Test
    void lightwaveTuningMakesATuner() {
        RealDuel d = turn(1);
        CardInstance elf = d.monster("Mystical Elf", 0), beaver = d.monster("Beaver Warrior", 0);
        CardInstance knight = extra(d, "Avenging Knight Parshath", 0);
        CardInstance light = d.monster("Mystical Elf", 0);
        cast(d, d.hand("Lightwave Tuning", 0), elf);
        procedure(d, 0, knight, elf, light);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, knight));
    }

    @Test
    void psiStationBoostsANormalSummonedPsychic() {
        RealDuel d = turn(1);
        CardInstance station = d.hand("Psi-Station", 0), krebons = d.hand("Krebons", 0);
        cast(d, station);
        normal(d, 0, krebons);
        fire(d, station);
        d.settle();
        assertEquals(7500, d.lp(0));
        assertEquals(1500, d.atk(krebons));
        assertEquals(3, d.e.effectiveLevel(d.e.state().card(krebons.uid)));
    }

    @Test
    void psiImpulseRefillsTheOpponentsHand() {
        RealDuel d = turn(2);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance psy = d.monster("Krebons", 0);
        d.hand("Mystical Elf", 1);
        cast(d, d.hand("Psi-Impulse", 0));
        assertEquals(3, d.handSize(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, psy));
    }

    @Test
    void emergencyTeleportBanishesAtTheEnd() {
        RealDuel d = turn(1);
        CardInstance psy = onDeck(d, "Krebons", 0);
        cast(d, d.hand("Emergency Teleport", 0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, psy));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, psy));
    }

    @Test
    void swordOfKusanagiPiercesOnASpirit() {
        RealDuel d = turn(3);
        CardInstance spirit = d.monster("Maiden of Macabre", 0);
        CardInstance spiritCard = d.monster("Izanami", 0), sword = d.hand("Sword of Kusanagi", 0);
        assertThrows(AssertionError.class, () -> d.activate(0, sword, spirit));
        cast(d, sword, spiritCard);
        attack(d, spiritCard, d.monster("Kuriboh", 1, DEF));
        d.settle();
        assertEquals(8000 - (d.atk(spiritCard) - 200), d.lp(1), "dommages perforants");
    }

    @Test
    void orbOfYasakaHealsAndComesHome() {
        RealDuel d = turn(3);
        CardInstance spirit = d.monster("Izanami", 0), orb = d.hand("Orb of Yasaka", 0);
        cast(d, orb, spirit);
        attack(d, spirit, d.monster("Mystical Elf", 1));
        d.settle();
        assertEquals(8000 + 800, d.lp(0));
    }

    @Test
    void mirrorOfYataShieldsItsSpirit() {
        RealDuel d = turn(2);
        CardInstance spirit = d.monster("Izanami", 0), mirror = d.hand("Mirror of Yata", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.advanceTo(3, Phase.MAIN1);
        cast(d, mirror, spirit);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, skull, spirit);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, spirit));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mirror));
    }

    @Test
    void geartownEasesAncientGearAndRebuilds() {
        RealDuel d = turn(1);
        CardInstance town = d.hand("Geartown", 0), golem = d.hand("Ancient Gear Golem", 0);
        cast(d, town);
        CardInstance fodder = d.monster("Kuriboh", 0);
        normal(d, 0, golem, fodder);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, golem));
        d.advanceTo(2, Phase.MAIN1);
        CardInstance beast = onDeck(d, "Ancient Gear Soldier", 0);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), town);
        fire(d, town);
        pick(d, beast);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beast));
    }

    @Test
    void powerFilterStopsSmallSpecialSummons() {
        RealDuel d = turn(1);
        cast(d, d.hand("Power Filter", 0));
        CardInstance small = d.grave("Kuriboh", 0), reborn = d.hand("Monster Reborn", 0);
        if (d.offer(0, reborn).map(a -> a.targetCandidates().contains(small.uid)).orElse(false)) cast(d, reborn, small);
        assertEquals(ZoneType.GRAVEYARD, zone(d, small));
    }

    @Test
    void lightswornSabreBoostsAndReequipsWhenMilled() {
        RealDuel d = turn(1);
        CardInstance jain = d.monster("Jain, Lightsworn Paladin", 0), sabre = d.hand("Lightsworn Sabre", 0);
        int base = d.atk(jain);
        cast(d, sabre, jain);
        assertEquals(base + 700, d.atk(jain));
    }

    @Test
    void unstableEvolutionFollowsTheLifePoints() {
        RealDuel d = turn(1);
        CardInstance mine = d.monster("Beaver Warrior", 0);
        cast(d, d.hand("Unstable Evolution", 0), mine);
        cast(d, d.hand("Sparks", 0));
        assertEquals(1000, d.atk(mine), "LP plus hauts");
        d.e.state().setLifePoints(0, 100);
        assertEquals(2400, d.atk(mine));
    }

    @Test
    void recyclingBatteriesRecoversTwoThunders() {
        RealDuel d = turn(1);
        CardInstance a = d.grave("Batteryman AA", 0), b = d.grave("Batteryman C", 0);
        cast(d, d.hand("Recycling Batteries", 0), a, b);
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
    }

    @Test
    void bookOfEclipseFlipsThemAllThenPaysCards() {
        RealDuel d = turn(1);
        CardInstance mine = d.monster("Beaver Warrior", 0), theirs = d.monster("Mystical Elf", 1);
        cast(d, d.hand("Book of Eclipse", 0));
        assertEquals(DOWN, now(d, theirs).position());
        int hand = d.handSize(1);
        d.advanceTo(2, Phase.MAIN1);
        assertTrue(now(d, theirs).isFaceUp());
        assertEquals(hand + 2, d.handSize(1));
    }

    @Test
    void equipShotMovesTheSwordAndFights() {
        RealDuel d = turn(3);
        CardInstance mine = d.monster("Summoned Skull", 0), foe = d.monster("Mystical Elf", 1);
        CardInstance axe = d.hand("Axe of Despair", 0), shot = d.setCard("Equip Shot", 0);
        cast(d, axe, mine);
        d.toBattle(3);
        d.activate(0, shot, axe, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void gracefulRevivalLinksTheRevivedMonster() {
        RealDuel d = turn(2);
        CardInstance low = d.grave("Kuriboh", 0), revival = d.setCard("Graceful Revival", 0);
        d.advanceTo(3, Phase.MAIN1);
        cast(d, revival, low);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, low));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), revival);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, low));
    }

    @Test
    void defenseDrawPreventsBattleDamage() {
        RealDuel d = turn(2);
        CardInstance draw = d.setCard("Defense Draw", 0), skull = d.monster("Summoned Skull", 1);
        int hand = d.handSize(0);
        attack(d, skull, null);
        d.untilOffered(0, draw);
        d.activate(0, draw);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void remoteRevengeRedirectsTheDestruction() {
        RealDuel d = turn(3);
        CardInstance revenge = d.setCard("Remote Revenge", 0), mine = d.monster("Beaver Warrior", 0), theirs = d.monster("Mystical Elf", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.hand("Kuriboh", 1);
        d.activate(1, d.hand("Tribute to the Doomed", 1), mine);
        d.ok(1, new Action.Select(List.of(((PendingDecision.SelectCards) d.decision()).candidates().getFirst())));
        d.activate(0, revenge);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
    }

    @Test
    void spacegateCountsAttacksAndSummons() {
        RealDuel d = turn(1);
        CardInstance gate = d.setCard("Spacegate", 0), low = d.hand("Kuriboh", 0);
        cast(d, gate);
        d.advanceTo(2, Phase.MAIN1);
        attack(d, d.monster("Beaver Warrior", 1), null);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, gate, "gate");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, low));
        assertEquals(ZoneType.GRAVEYARD, zone(d, gate));
    }

    @Test
    void synchroDeflectorStopsTheAttackOnASynchro() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Synchro Deflector", 0), synchro = d.monster("Magical Android", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        attack(d, skull, synchro);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, synchro));
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
    }

    @Test
    void brokenBlockerCallsTheSameName() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Broken Blocker", 0), wall = d.monster("Mystical Elf", 0, DEF);
        CardInstance copy = onDeck(d, "Mystical Elf", 0);
        attack(d, d.monster("Summoned Skull", 1), wall);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, copy));
    }

    @Test
    void psychicOverloadShufflesThreeAndDraws() {
        RealDuel d = turn(1);
        CardInstance a = d.grave("Krebons", 0), b = d.grave("Krebons", 0), c = d.grave("Mind Master", 0);
        int hand = d.handSize(0);
        cast(d, d.setCard("Psychic Overload", 0), a, b, c);
        assertEquals(hand + 2, d.handSize(0));
    }

    @Test
    void psychicRejuvenationHealsPerPsychic() {
        RealDuel d = turn(1);
        d.monster("Krebons", 0);
        d.monster("Mind Master", 0);
        cast(d, d.setCard("Psychic Rejuvenation", 0));
        assertEquals(10000, d.lp(0));
    }

    @Test
    void telepathicPowerTurnsTheAttackBack() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Telepathic Power", 0), psy = d.monster("Krebons", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        attack(d, skull, psy);
        d.passAll();
        d.untilOffered(0, trap);
        d.activate(0, trap, skull);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
        assertEquals(8000 - 1300 + 2500, d.lp(0));
    }

    @Test
    void mindOverMatterNegatesASpell() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Mind Over Matter", 0), psy = d.monster("Krebons", 0);
        CardInstance pot = d.hand("Pot of Greed", 1);
        d.activate(1, pot);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, psy));
        assertEquals(0, d.events(com.ygocraft.engine.event.DuelEvent.ChainResolved.class).size() - 1);
    }

    @Test
    void warChariotNegatesAnEffectMonster() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Gladiator Beast War Chariot", 0), glad = d.monster("Gladiator Beast Laquari", 0);
        CardInstance exiled = d.hand("Exiled Force", 1);
        normal(d, 1, exiled);
        d.passAll();
        d.activate(1, exiled, glad);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, glad));
    }

    @Test
    void lightswornBarrierStopsAnAttack() {
        RealDuel d = turn(2);
        CardInstance barrier = d.setCard("Lightsworn Barrier", 0), jain = d.monster("Jain, Lightsworn Paladin", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        barrier.setFaceUp(true);
        int deck = d.e.state().player(0).deck().size();
        attack(d, skull, jain);
        d.activate(0, barrier, "ward");
        d.settle();
        assertEquals(deck - 2, d.e.state().player(0).deck().size());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, jain));
    }

    @Test
    void interceptStealsAOneTributeSummon() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Intercept", 0), skull = d.hand("Summoned Skull", 1);
        CardInstance fodder = d.monster("Kuriboh", 1);
        normal(d, 1, skull, fodder);
        d.activate(0, trap);
        d.settle();
        assertEquals(0, now(d, skull).controller());
    }

    @Test
    void judgmentOfThunderStrikesAfterAThunderSummon() {
        RealDuel d = turn(1);
        CardInstance trap = d.setCard("Judgment of Thunder", 0), victim = d.monster("Beaver Warrior", 1);
        CardInstance battery = d.hand("Batteryman AA", 0);
        normal(d, 0, battery);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, victim));
    }

    @Test
    void fishDepthChargeDestroysAndDraws() {
        RealDuel d = turn(1);
        CardInstance charge = d.setCard("Fish Depth Charge", 0), fish = d.monster("Oyster Meister", 0), foe = d.monster("Summoned Skull", 1);
        int hand = d.handSize(0);
        cast(d, charge, foe);
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void needlebugNestMillsFive() {
        RealDuel d = turn(1);
        int deck = d.e.state().player(0).deck().size();
        cast(d, d.setCard("Needlebug Nest", 0));
        assertEquals(deck - 5, d.e.state().player(0).deck().size());
    }

    @Test
    void overworkedDestroysBoostedMonsters() {
        RealDuel d = turn(1);
        CardInstance boosted = d.monster("Beaver Warrior", 0), plain = d.monster("Mystical Elf", 0);
        cast(d, d.hand("Axe of Despair", 0), boosted);
        cast(d, d.setCard("Overworked", 0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, boosted));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, plain));
    }

    @Test
    void theSelectionNegatesASummonOfAKnownType() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("The Selection", 0);
        d.monster("The Six Samurai - Zanji", 0);
        CardInstance guardian = d.hand("Celtic Guardian", 1);
        normal(d, 1, guardian);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, guardian));
        assertEquals(7000, d.lp(0));
    }

    @Test
    void trapOfDarknessBorrowsAGraveTrap() {
        RealDuel d = turn(1);
        d.e.state().setLifePoints(0, 3000);
        CardInstance trap = d.setCard("Trap of Darkness", 0), nest = d.grave("Needlebug Nest", 0);
        int deck = d.e.state().player(0).deck().size();
        cast(d, trap, nest);
        assertEquals(deck - 5, d.e.state().player(0).deck().size());
        assertEquals(ZoneType.BANISHED, zone(d, nest));
    }

    @Test
    void kunaiWithChainStopsAndEquips() {
        RealDuel d = turn(2);
        CardInstance kunai = d.setCard("Kunai with Chain", 0), mine = d.monster("Beaver Warrior", 0), skull = d.monster("Summoned Skull", 1);
        int base = d.atk(mine);
        attack(d, skull, mine);
        d.activate(0, kunai, "kunai_both", mine);
        d.settle();
        assertEquals(DEF, now(d, skull).position());
        assertEquals(base + 500, d.atk(mine));
    }

    @Test
    void chargingCellSparesLpCosts() {
        RealDuel d = turn(2);
        CardInstance psy = d.monster("Krebons", 0), cell = d.hand("Telekinetic Charging Cell", 0);
        d.advanceTo(3, Phase.MAIN1);
        cast(d, cell, psy);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, d.monster("Summoned Skull", 1), psy);
        fire(d, psy);
        d.settle();
        assertEquals(8000, d.lp(0));
    }

    @Test
    void chargeOfTheLightBrigadeMillsThenSearches() {
        RealDuel d = turn(1);
        CardInstance lyla = onDeck(d, "Lyla, Lightsworn Sorceress", 0);
        int deck = d.e.state().player(0).deck().size();
        cast(d, d.hand("Charge of the Light Brigade", 0));
        assertEquals(ZoneType.HAND, zone(d, lyla));
        assertEquals(deck - 4, d.e.state().player(0).deck().size());
    }

    @Test
    void trickySpell4MakesTokens() {
        RealDuel d = turn(1);
        CardInstance tricky = d.monster("The Tricky", 0);
        d.monster("Beaver Warrior", 1);
        d.monster("Mystical Elf", 1);
        cast(d, d.hand("Tricky Spell 4", 0));
        assertEquals(2, d.e.state().player(0).monsters().stream().filter(c -> c.data.name().equals("Tricky Token")).count());
        assertEquals(ZoneType.GRAVEYARD, zone(d, tricky));
    }
}
