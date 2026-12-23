package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchDTest.fire;
import static com.ygocraft.core.PotdBatchATest.procedure;
import static com.ygocraft.core.SoiBatchATest.attack;
import static com.ygocraft.core.SoiBatchATest.zone;
import static com.ygocraft.core.TaevBatchTest.*;
import static org.junit.jupiter.api.Assertions.*;

/** Tactical Evolution : serpents « Venom » et Reptiles. */
class TaevBatch2Test {

    private static int venom(RealDuel d, CardInstance c) {
        return d.e.viewFor(0).markersOf(c.uid).stream().filter(m -> m.key().equals("shown_venom")).mapToInt(m -> m.value()).sum();
    }

    private static void clearHand(RealDuel d, int p) {
        for (CardInstance h : List.copyOf(d.e.state().player(p).hand())) d.e.state().moveCard(h, ZoneType.BANISHED, p, -1);
    }

    @Test
    void venomSnakesPlaceCountersAndTheStrongOnesCannotAttack() {
        RealDuel d = new RealDuel();
        CardInstance snake = d.monster("Venom Snake", 0), boa = d.monster("Venom Boa", 0), serpent = d.monster("Venom Serpent", 0),
                t = d.monster("Chthonian Emperor Dragon", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, snake, t);
        d.passAll();
        d.activate(0, boa, t);
        d.passAll();
        d.activate(0, serpent, t);
        d.passAll();
        assertEquals(4, venom(d, t));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(snake.uid, t.uid)).accepted(), "Snake n'attaque pas");
        assertFalse(d.submit(0, new Action.DeclareAttack(boa.uid, t.uid)).accepted());
        attack(d, 0, serpent, t);
        d.settle();
    }

    @Test
    void venomSwampSapsAndDestroys() {
        RealDuel d = new RealDuel();
        field(d, "Venom Swamp", 0);
        CardInstance weak = d.monster("Chrysalis Larva", 1), strong = d.monster("Chthonian Emperor Dragon", 1),
                venomous = d.monster("Venom Cobra", 0), king = d.monster("Vennominon the King of Poisonous Snakes", 0);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, weak), "ATK 300 - 500");
        assertEquals(1900, d.atk(strong));
        assertEquals(0, venom(d, venomous));
        assertEquals(0, venom(d, king));
    }

    @Test
    void venomShotAndBurn() {
        RealDuel d = new RealDuel();
        d.monster("Venom Cobra", 0);
        CardInstance t = d.monster("Chthonian Emperor Dragon", 1), inDeck = d.deck("Venom Snake", 0);
        d.activate(0, d.hand("Venom Shot", 0), t);
        d.settle();
        assertEquals(2, venom(d, t));
        assertEquals(ZoneType.GRAVEYARD, zone(d, inDeck));
        d.activate(0, d.setCard("Venom Burn", 0), t);
        d.settle();
        assertEquals(8000 - 1400, d.lp(1));
        assertEquals(0, venom(d, t));
    }

    @Test
    void snakeRainSendsFourReptiles() {
        RealDuel d = new RealDuel();
        for (int i = 0; i < 4; i++) d.deck("Venom Snake", 0);
        d.hand("Beaver Warrior", 0);
        d.activate(0, d.hand("Snake Rain", 0));
        d.settle();
        assertEquals(4, d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("Venom Snake")).size());
    }

    @Test
    void ambushFangsStopsTheAttack() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Ambush Fangs", 0), cobra = d.monster("Venom Cobra", 0), big = d.monster("Chthonian Emperor Dragon", 1);
        d.toBattle(2);
        attack(d, 1, big, cobra);
        d.activate(0, trap);
        d.settle();
        assertEquals(1, venom(d, big));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, cobra));
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void snakeDeitysCommandNegatesASpell() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Snake Deity's Command", 0), venom = d.hand("Venom Snake", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance bolt = d.hand("Raigeki", 1);
        d.monster("Beaver Warrior", 0);
        d.activate(1, bolt);
        d.activate(0, trap);
        d.settle();
        assertEquals(1, d.e.state().player(0).monsters().size());
        assertEquals(ZoneType.HAND, zone(d, venom));
    }

    @Test
    void vennominaComesFromTheSnakeDeityAndCannotBeTouched() {
        RealDuel d = new RealDuel();
        CardInstance rise = d.setCard("Rise of the Snake Deity", 0), king = d.monster("Vennominon the King of Poisonous Snakes", 0),
                naga = d.deck("Vennominaga the Deity of Poisonous Snakes", 0);
        d.grave("Venom Snake", 0);
        d.grave("Venom Boa", 0);
        assertEquals(1000, d.atk(king));
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Raigeki", 1));
        d.untilOffered(0, rise);
        d.activate(0, rise);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, naga));
        assertEquals(1500, d.atk(naga), "le Vennominon détruit est au Cimetière : 3 Reptiles");
        d.activate(1, d.hand("Raigeki", 1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, naga));
    }

    @Test
    void vennominaWinsWithThreeHyperVenomCountersAndComesBack() {
        RealDuel d = new RealDuel();
        CardInstance naga = d.monster("Vennominaga the Deity of Poisonous Snakes", 0);
        for (int i = 0; i < 6; i++) d.grave("Venom Snake", 0);
        for (int turn = 3; turn <= 7; turn += 2) {
            d.toBattle(turn);
            attack(d, 0, naga, null);
            d.settle();
        }
        assertTrue(d.e.state().isOver());
        assertEquals(0, d.e.state().winner());
    }

    @Test
    void vennominonReturnsByBanishingAReptile() {
        RealDuel d = new RealDuel();
        CardInstance king = d.monster("Vennominon the King of Poisonous Snakes", 0), big = d.monster("Chthonian Emperor Dragon", 1),
                food = d.grave("Venom Snake", 0);
        d.toBattle(2);
        attack(d, 1, big, king);
        d.toTrigger(king);
        fire(d, king, "rebirth");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, king));
        assertEquals(ZoneType.BANISHED, zone(d, food));
    }

    @Test
    void snakeWhistleAnswersAReptileDestroyed() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Snake Whistle", 0), snake = d.monster("Venom Snake", 0), next = d.deck("Venom Serpent", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Raigeki", 1));
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, next));
    }

    @Test
    void damageReptileCallsAReptileNoStrongerThanTheDamage() {
        RealDuel d = new RealDuel();
        CardInstance trap = active(d, "Damage = Reptile", 0), snake = d.monster("Venom Snake", 0), big = d.monster("Chthonian Emperor Dragon", 1),
                next = d.deck("Venom Cobra", 0);
        d.toBattle(2);
        attack(d, 1, big, snake);
        d.toTrigger(trap);
        fire(d, trap, "answer");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, next));
    }

    @Test
    void razorLizardCutsAFaceDownMonster() {
        RealDuel d = new RealDuel();
        CardInstance lizard = d.monster("Razor Lizard", 0), other = d.monster("Venom Cobra", 0),
                hidden = d.monster("Gravitic Orb", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.toBattle(3);
        attack(d, 0, lizard, hidden);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, hidden));
        assertEquals(8000, d.lp(0));
    }

    // ------------------------------------------------------------------ monstres divers

    @Test
    void necroGardnaNegatesOneAttackFromTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance gardna = d.grave("Necro Gardna", 0), big = d.monster("Chthonian Emperor Dragon", 1);
        d.toBattle(2);
        attack(d, 1, big, null);
        d.activate(0, gardna);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.BANISHED, zone(d, gardna));
    }

    @Test
    void rainbowDragonNeedsSevenCrystalBeasts() {
        RealDuel d = new RealDuel();
        String[] beasts = {"Crystal Beast Amethyst Cat", "Crystal Beast Emerald Tortoise", "Crystal Beast Topaz Tiger",
                "Crystal Beast Amber Mammoth", "Crystal Beast Cobalt Eagle", "Crystal Beast Sapphire Pegasus"};
        for (String n : beasts) d.grave(n, 0);
        CardInstance dragon = d.hand("Rainbow Dragon", 0);
        assertFalse(procedure(d, 0, dragon).accepted());
        CardInstance ruby = d.monster("Crystal Beast Ruby Carbuncle", 0);
        assertTrue(procedure(d, 0, dragon).accepted());
        d.settle();
        assertFalse(d.canUse(0, at(d, dragon)), "pas d'effet le tour de l'Invocation");
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, at(d, dragon), "rainbow");
        d.settle();
        assertEquals(5000, d.atk(dragon));
        d.activate(0, at(d, dragon), "sweep");
        d.settle();
        assertEquals(0, d.e.state().monstersOnField().size());
    }

    @Test
    void frostAndTwisterDragonsBanishThreeAndDestroy() {
        RealDuel d = new RealDuel();
        d.grave("Volcanic Rat", 0);
        d.grave("Ocean's Keeper", 0);
        d.grave("Ocean's Keeper", 0);
        CardInstance frost = d.hand("Frost and Flame Dragon", 0), t = d.monster("Beaver Warrior", 1);
        assertTrue(procedure(d, 0, frost).accepted());
        d.settle();
        d.hand("Beaver Warrior", 0);
        d.activate(0, at(d, frost), t);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, t));

        RealDuel d2 = new RealDuel();
        d2.grave("Chrysalis Chicky", 0);
        d2.grave("Chrysalis Chicky", 0);
        d2.grave("Venom Cobra", 0);
        CardInstance twister = d2.hand("Desert Twister", 0), s = d2.setCard("Mystical Space Typhoon", 1);
        assertTrue(procedure(d2, 0, twister).accepted());
        d2.settle();
        d2.hand("Beaver Warrior", 0);
        d2.activate(0, at(d2, twister), s);
        d2.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d2, s));
    }

    @Test
    void flipMonstersOfTheSet() {
        RealDuel d = new RealDuel();
        CardInstance orb = d.monster("Gravitic Orb", 0, BattlePosition.FACE_DOWN_DEFENSE), foe = d.monster("Beaver Warrior", 1);
        d.ok(0, new Action.FlipSummon(orb.uid));
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, at(d, foe).position());

        RealDuel d2 = new RealDuel();
        CardInstance cricket = d2.monster("Phantom Cricket", 0, BattlePosition.FACE_DOWN_DEFENSE), hidden = d2.monster("Beaver Warrior", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d2.ok(0, new Action.FlipSummon(cricket.uid));
        d2.settle();
        assertTrue(d2.e.state().player(1).deck().getFirst().data.name().equals("Beaver Warrior"));
        assertEquals(0, d2.e.state().player(1).monsters().size());

        RealDuel d3 = new RealDuel();
        CardInstance seer = d3.monster("Crystal Seer", 0, BattlePosition.FACE_DOWN_DEFENSE);
        int hand = d3.handSize(0), deck = d3.e.state().player(0).deck().size();
        d3.ok(0, new Action.FlipSummon(seer.uid));
        d3.settle();
        assertEquals(hand + 1, d3.handSize(0));
        assertEquals(deck - 1, d3.e.state().player(0).deck().size());
    }

    @Test
    void ritualRavenPaysADarkRitualAlone() {
        RealDuel d = new RealDuel();
        clearHand(d, 0);
        CardInstance spell = d.hand("Zera Ritual", 0), zera = d.hand("Zera the Mant", 0), raven = d.hand("Ritual Raven", 0);
        d.activate(0, spell);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, zera));
        assertEquals(ZoneType.GRAVEYARD, zone(d, raven));
    }

    @Test
    void effigiesCountDoubleForTheirNormalMonsters() {
        RealDuel d = new RealDuel();
        CardInstance dark = d.monster("Dark Effigy", 0), monster = d.hand("Vennominon the King of Poisonous Snakes", 0);
        CardInstance light = d.monster("Light Effigy", 0), rainbow = d.hand("Renge, Gatekeeper of Dark World", 0);
        CardInstance hunter = d.hand("Hunter Dragon", 0);
        CardInstance lv7 = d.hand("Gemini Summoner", 0);
        CardInstance high = d.hand("Elemental HERO Neos", 0);
        assertFalse(summon(d, 0, high, light, dark), "Neos est LUMIÈRE : Dark compte 1, Light 2 : 3 en tout, trop");
        assertTrue(summon(d, 0, high, light));
    }

    @Test
    void zombieMasterRevivesAZombie() {
        RealDuel d = new RealDuel();
        CardInstance master = d.monster("Zombie Master", 0), cost = d.hand("Beaver Warrior", 0), z = d.grave("Zombie Master", 1);
        d.activate(0, master, z);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, z));
        assertEquals(0, at(d, z).controller());
    }

    @Test
    void flintLockUsesItsFlintAndIsUntouchedByIt() {
        RealDuel d = new RealDuel();
        CardInstance lock = d.monster("Flint Lock", 0), flint = d.setCard("Flint", 0), foe = d.monster("Beaver Warrior", 1);
        d.activate(0, lock, "grab", flint);
        d.settle();
        assertEquals(1500, d.atk(lock), "Flint ne l'affaiblit pas");
        d.activate(0, lock, "hand_over", flint, foe);
        d.settle();
        assertEquals(900, d.atk(foe));
        d.activate(0, d.hand("Flint Missile", 0), foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void mormolithDestroysTheWeakWalls() {
        RealDuel d = new RealDuel();
        CardInstance m = d.monster("Mormolith", 0), food = d.monster("Chrysalis Mole", 0), weak = d.monster("Gravitic Orb", 1),
                tough = d.monster("Chthonian Emperor Dragon", 1);
        d.activate(0, m);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, food));
        assertEquals(ZoneType.GRAVEYARD, zone(d, weak), "DEF 700 <= ATK 700");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tough));
    }

    @Test
    void fossilTuskerBurnsAfterAWin() {
        RealDuel d = new RealDuel();
        CardInstance tusk = d.monster("Fossil Tusker", 0), t = d.monster("Chrysalis Larva", 1);
        battle(d, tusk, t);
        assertEquals(8000 - 1500 - 400, d.lp(1));
    }

    @Test
    void kingsharkSurvivesOneUntargetedDestructionPerTurn() {
        RealDuel d = new RealDuel();
        CardInstance shark = d.monster("Abyssal Kingshark", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Raigeki", 1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, shark));
        d.activate(1, d.hand("Raigeki", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, shark));
    }

    @Test
    void theFishTrio() {
        RealDuel d = new RealDuel();
        CardInstance keeper = d.monster("Ocean's Keeper", 0), big = d.monster("Chthonian Emperor Dragon", 1),
                jelly = d.deck("Thousand-Eyes Jellyfish", 0);
        d.toBattle(2);
        attack(d, 1, big, keeper);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, jelly));

        RealDuel d2 = new RealDuel();
        CardInstance k2 = d2.monster("Ocean's Keeper", 0), fish = d2.hand("Thousand-Eyes Jellyfish", 0);
        assertFalse(summon(d2, 0, fish), "ni Invocation Normale");
        assertTrue(procedure(d2, 0, fish, k2).accepted());
        d2.settle();
        assertTrue(d2.e.viewFor(0).markersOf(0).isEmpty());
        assertTrue(d2.e.viewFor(0).cards().stream().anyMatch(c -> c.zone() == ZoneType.HAND && c.controller() == 1 && !c.hidden()));

        RealDuel d3 = new RealDuel();
        CardInstance k3 = d3.monster("Ocean's Keeper", 0), cranium = d3.hand("Cranium Fish", 0), target = d3.setCard("Ambush Fangs", 1);
        CardInstance water = d3.hand("Ocean's Keeper", 0);
        assertTrue(procedure(d3, 0, cranium, k3).accepted());
        d3.settle();
        d3.activate(0, at(d3, cranium), target);
        d3.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d3, target));
        assertEquals(ZoneType.GRAVEYARD, zone(d3, water));
    }

    // ------------------------------------------------------------------ Magies et Pièges

    @Test
    void doubleSummonGivesExactlyOneMore() {
        RealDuel d = new RealDuel();
        CardInstance a = d.hand("Beaver Warrior", 0), b = d.hand("Beaver Warrior", 0), c = d.hand("Beaver Warrior", 0);
        assertTrue(summon(d, 0, a));
        d.settle();
        d.activate(0, d.hand("Double Summon", 0));
        d.settle();
        d.activate(0, d.hand("Double Summon", 0));
        d.settle();
        assertTrue(summon(d, 0, b));
        d.settle();
        assertFalse(summon(d, 0, c), "non cumulable");
    }

    @Test
    void summonersArtAndGiftsAndCharity() {
        RealDuel d = new RealDuel();
        CardInstance big = d.deck("Elemental HERO Neos", 0);
        d.deck("King Pyron", 0);
        d.activate(0, d.hand("Summoner's Art", 0));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, big), "un Gemini au Deck n’est pas un Monstre Normal");

        d.activate(0, d.setCard("Gift Card", 0));
        d.settle();
        assertEquals(11000, d.lp(1));
        int hand = d.handSize(1);
        d.activate(0, d.setCard("The Gift of Greed", 0));
        d.settle();
        assertEquals(hand + 2, d.handSize(1));
    }

    @Test
    void commonCharityBanishesANormalMonsterOrDumpsTheHand() {
        RealDuel d = new RealDuel();
        clearHand(d, 0);
        d.activate(0, d.setCard("Common Charity", 0));
        d.settle();
        assertEquals(1, d.where(0, ZoneType.BANISHED, c -> c.data.name().equals("Beaver Warrior")).stream().filter(x -> true).count() > 0 ? 1 : 0);
    }

    @Test
    void creatureSeizureSwapsOneMonsterEach() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Beaver Warrior", 0), theirs = d.monster("Venom Cobra", 1);
        d.activate(0, d.hand("Creature Seizure", 0));
        d.settle();
        assertEquals(1, at(d, mine).controller());
        assertEquals(0, at(d, theirs).controller());
    }

    @Test
    void phalanxPikeAndBambooSword() {
        RealDuel d = new RealDuel();
        CardInstance m = d.monster("Beaver Warrior", 0);
        d.grave("Beaver Warrior", 0);
        d.grave("Beaver Warrior", 1);
        d.activate(0, d.hand("Phalanx Pike", 0), m);
        d.settle();
        assertEquals(1200 + 1800, d.atk(m));
        d.activate(0, d.hand("Broken Bamboo Sword", 0), m);
        d.settle();
        assertEquals(3000, d.atk(m));
    }

    @Test
    void symbolsOfDutyRevivesAndTheMonsterLeavesWithIt() {
        RealDuel d = new RealDuel();
        CardInstance cost = d.monster("Beaver Warrior", 0), dead = d.grave("Chthonian Emperor Dragon", 1), symbols = d.hand("Symbols of Duty", 0);
        d.activate(0, symbols, dead);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), symbols);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dead));
    }

    @Test
    void amuletOfAmbitionAddsTheLevelGapAndReturnsToTheDeck() {
        RealDuel d = new RealDuel();
        CardInstance m = d.monster("Beaver Warrior", 0), big = d.monster("Chthonian Emperor Dragon", 1), amulet = d.hand("Amulet of Ambition", 0);
        d.activate(0, amulet, m);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        battle(d, m, big);
        assertEquals(8000 - 200, d.lp(0), "1200 + 500 x 2 Niveaux contre 2400");
    }

    @Test
    void destructiveDrawAsksItsTollAndExplodes() {
        RealDuel d = new RealDuel();
        CardInstance draw = d.setCard("Destructive Draw", 0);
        d.activate(0, draw);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(7300, d.lp(0));
        d.activate(1, d.hand("Mystical Space Typhoon", 1), draw);
        d.settle();
        assertEquals(4300, d.lp(0));
    }

    @Test
    void shieldSpearAndStrikeSlash() {
        RealDuel d = new RealDuel();
        CardInstance m = d.monster("Beaver Warrior", 0), wall = d.monster("Gravitic Orb", 1, BattlePosition.FACE_UP_DEFENSE);
        d.activate(0, d.setCard("Shield Spear", 0), m);
        d.settle();
        assertEquals(1600, d.atk(m));
        CardInstance slash = d.setCard("Strike Slash", 0);
        d.toBattle(3);
        attack(d, 0, m, wall);
        d.activate(0, slash);
        d.settle();
        assertEquals(8000 - (1900 - 700), d.lp(1));
    }

    @Test
    void reclamationBringsTheCardBackAndCounterCounterNegates() {
        RealDuel d = new RealDuel();
        CardInstance back = d.setCard("Spell Reclamation", 0), gift = d.hand("Shield Crush", 0), wall = d.monster("Gravitic Orb", 1, BattlePosition.FACE_UP_DEFENSE);
        d.hand("Beaver Warrior", 0);
        d.activate(0, gift, wall);
        for (int i = 0; i < 3 && !d.canUse(0, back); i++) d.settleOneForTest();
        d.activate(0, back);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, gift));

        RealDuel d2 = new RealDuel();
        CardInstance trapBack = d2.setCard("Trap Reclamation", 0), shot = d2.setCard("Shield Spear", 0), m = d2.monster("Beaver Warrior", 0);
        d2.hand("Beaver Warrior", 0);
        d2.activate(0, shot, m);
        for (int i = 0; i < 3 && !d2.canUse(0, trapBack); i++) d2.settleOneForTest();
        d2.activate(0, trapBack);
        d2.settle();
        assertEquals(ZoneType.HAND, zone(d2, shot));

        RealDuel d3 = new RealDuel();
        CardInstance cc = d3.setCard("Counter Counter", 0), judgment = d3.setCard("Solemn Judgment", 1), g = d3.setCard("Gift Card", 0);
        d3.activate(0, g);
        for (int i = 0; i < 3 && !d3.canUse(1, judgment); i++) d3.settleOneForTest();
        d3.activate(1, judgment);
        for (int i = 0; i < 3 && !d3.canUse(0, cc); i++) d3.settleOneForTest();
        d3.activate(0, cc);
        d3.settle();
        assertEquals(7000, d3.lp(1), "Solemn paie la moitié, puis la Gift Card résout");
    }
}
