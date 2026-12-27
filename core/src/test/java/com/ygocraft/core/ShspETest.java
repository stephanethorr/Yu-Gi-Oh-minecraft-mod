package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Shadow Specters, lot E (+ Number 47). */
class ShspETest {
    private static final String B = "Mecha Phantom Beast ";

    private static CardInstance xyz(RealDuel d, String name, int p, String... units) {
        CardInstance x = d.summonedMonster(name, p);
        for (String u : units) d.e.state().moveCard(d.hand(u, p), ZoneType.OVERLAY, p, x.uid);
        return x;
    }

    private static void token(RealDuel d, CardInstance grif) {
        d.activate(0, grif, "drone");
        d.settle();
    }

    private static int level(RealDuel d, CardInstance c) {
        var v = d.e.viewFor(c.controller());
        return v.cards().stream().filter(x -> x.uid() == c.uid).findFirst().orElseThrow().level();
    }

    // ---- Mythic Tree / Water ----

    @Test
    void treeCopiesTheLevelOfAWaterDragonOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance tree = d.monster("Mythic Tree Dragon", 0);
        assertFalse(d.canUse(0, tree), "pas de Dragon EAU");
        d.monster("Blue-Eyes White Dragon", 0);
        CardInstance water = d.monster("Mythic Water Dragon", 0);
        assertEquals(java.util.List.of(water.uid), d.offer(0, tree).orElseThrow().targetCandidates());
        d.activate(0, tree, water);
        d.passAll();
        assertEquals(8, level(d, tree));
        assertFalse(d.canUse(0, tree));
        d.endTurn();
        assertEquals(8, level(d, tree), "sans durée");
    }

    @Test
    void waterDragonSpecialSummonsItselfOncePerTurnWithAnEarthMonster() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance one = d.hand("Mythic Water Dragon", 0), two = d.hand("Mythic Water Dragon", 0);
        assertFalse(tryProcedure(d, 0, one), "pas de monstre TERRE");
        d.monster("Mythic Tree Dragon", 0);
        procedure(d, 0, one);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, one));
        assertFalse(tryProcedure(d, 0, two), "une fois par tour");
        d.advanceTo(5, Phase.MAIN1);
        assertTrue(tryProcedure(d, 0, two));
    }

    // ---- Mecha Phantom Beast ----

    @Test
    void sabreHawkAttackRulesLevelArmorAndBanish() {
        RealDuel d = turn(3);
        CardInstance hawk = d.monster(B + "Sabre Hawk", 0), grif = d.monster(B + "Kalgriffin", 0);
        assertFalse(d.canUse(0, hawk), "pas de Jeton");
        CardInstance corpse = d.grave("Dark Magician", 1);
        d.hand(B + "Hamstrat", 0);
        token(d, grif);
        assertEquals(7, level(d, hawk), "4 + 3");
        d.activate(0, hawk, corpse);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, corpse));
        assertEquals(4, level(d, hawk), "le Jeton est Sacrifié");
        assertFalse(d.canUse(0, hawk));
    }

    @Test
    void sabreHawkNeverAttacksDirectlyNorWithAForeignMonsterInTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance hawk = d.monster(B + "Sabre Hawk", 0);
        CardInstance foe = d.monster("Mythic Tree Dragon", 1);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(hawk.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.grave(B + "Hamstrat", 0);
        d.grave("Dark Hole", 0);
        d.grave("Dark Magician", 0);
        assertFalse(d.submit(0, new Action.DeclareAttack(hawk.uid, foe.uid)).accepted(), "monstre étranger au Cimetière");
    }

    @Test
    void kalgriffinNeedsTwoBeastsAndOnlyOncePerTurn() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance one = d.hand(B + "Kalgriffin", 0), two = d.hand(B + "Kalgriffin", 0);
        CardInstance a = d.monster(B + "Hamstrat", 0);
        assertFalse(d.canUse(0, one), "un seul");
        CardInstance b = d.monster(B + "Sabre Hawk", 0);
        d.monster(B + "Hamstrat", 0);
        d.monster(B + "Sabre Hawk", 0);
        d.activate(0, one, "takeoff");
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, one));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertFalse(d.canUse(0, two), "une fois par tour");
    }

    @Test
    void kalgriffinDiscardsABeastForATokenAndIsProtected() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance grif = d.monster(B + "Kalgriffin", 0);
        assertFalse(d.canUse(0, grif), "rien à défausser");
        CardInstance food = d.hand(B + "Hamstrat", 0);
        d.hand("Dark Magician", 0);
        token(d, grif);
        assertEquals(ZoneType.GRAVEYARD, zone(d, food));
        assertNotNull(d.onField(0, B + "Token"));
        d.hand(B + "Hamstrat", 0);
        assertFalse(d.canUse(0, grif), "une fois par tour");
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, grif));
    }

    // ---- jumeaux ----

    @Test
    void wyverbursterIsSummonedOnlyByBanishingAndSearchesItsTwin() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance white = d.hand("White Dragon Wyverburster", 0), other = d.hand("White Dragon Wyverburster", 0);
        CardInstance black = d.deck("Black Dragon Collapserpent", 0);
        assertFalse(tryNormal(d, 0, white));
        assertFalse(tryProcedure(d, 0, white), "pas de TÉNÈBRES au Cimetière");
        d.grave("Dark Magician", 0);
        d.grave("Summoned Skull", 0);
        procedure(d, 0, white);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, white));
        assertFalse(tryProcedure(d, 0, other), "une fois par tour");
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, white);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, black));
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(a -> a.targetCandidates().contains(white.uid)).orElse(false), "jamais ressuscité");
    }

    @Test
    void collapserpentBanishesALightMonsterAndDiscardedItFindsNothing() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance black = d.hand("Black Dragon Collapserpent", 0);
        d.deck("White Dragon Wyverburster", 0);
        d.grave("Dark Magician", 0);
        assertFalse(tryProcedure(d, 0, black));
        CardInstance light = d.grave("Blue-Eyes White Dragon", 0);
        procedure(d, 0, black);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, light));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, black));
    }

    // ---- Aratama / Swarm / Risebell ----

    @Test
    void aratamaSearchesAnotherSpiritAndReturns() {
        RealDuel d = turn(3);
        CardInstance a = d.hand("Aratama", 0);
        d.deck("Aratama", 0);
        CardInstance spirit = d.deck("Yata-Garasu", 0);
        normal(d, 0, a);
        fire(d, a);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(java.util.List.of(spirit.uid), q.candidates());
        pick(d, spirit);
        assertEquals(ZoneType.HAND, zone(d, spirit));
        d.endTurn();
        assertEquals(ZoneType.HAND, zone(d, a));
    }

    @Test
    void swarmTurnsDownThenDiscardsOnFlipSummon() {
        RealDuel d = turn(3);
        CardInstance s = d.monster("Swarm of Crows", 0);
        d.activate(0, s);
        d.passAll();
        assertFalse(now(d, s).isFaceUp());
        int hand = d.handSize(1);
        d.advanceTo(5, Phase.MAIN1);
        int before = d.handSize(1);
        d.ok(0, new Action.FlipSummon(s.uid));
        d.settle();
        assertEquals(before - 1, d.handSize(1));
    }

    @Test
    void swarmCannotBeSummonedFromTheDeck() {
        RealDuel d = turn(3);
        CardInstance crows = d.deck("Swarm of Crows", 0), ok = d.deck("Sangan", 0);
        CardInstance witch = d.monster("Mystic Tomato", 0);
        d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(witch.uid, d.e.state().player(1).monsters().getFirst().uid));
        fire(d, witch);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertFalse(q.candidates().contains(crows.uid));
        assertTrue(q.candidates().contains(ok.uid));
    }

    @Test
    void risebellRaisesAnyLevelInEitherTurn() {
        RealDuel d = turn(3);
        CardInstance rise = d.monster("Risebell the Star Psycher", 0), foe = d.monster("Dark Magician", 1);
        d.activate(0, rise, foe);
        d.passAll();
        assertEquals(8, level(d, foe));
        assertFalse(d.canUse(0, rise));
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(foe.uid, rise.uid));
        d.untilOffered(0, rise);
        d.activate(0, rise, rise);
        d.passAll();
    }

    // ---- Xyz ----

    private static void xyzOffered(String name, int count, String material) {
        RealDuel d = turn(3);
        extra(d, name, 0);
        for (int i = 0; i < count - 1; i++) d.monster(material, 0);
        assertTrue(d.e.xyzOptions(0).isEmpty(), name + " : pas assez");
        d.monster(material, 0);
        assertFalse(d.e.xyzOptions(0).isEmpty(), name + " : " + count + " " + material);
    }

    @Test
    void everyXyzOfTheLotReadsItsMaterials() {
        xyzOffered("Number C96: Dark Storm", 4, "Sangan");
        xyzOffered("Number 65: Djinn Buster", 2, "Giant Germ");
        xyzOffered("Number C65: King Overfiend", 3, "Sangan");
        xyzOffered("Number 46: Dragluon", 2, "Mythic Water Dragon");
        xyzOffered("Number 64: Ronin Raccoon Sandayu", 2, "Nimble Momonga");
        xyzOffered("Number 47: Nightmare Shark", 2, "Sangan");
        xyzOffered("Mira the Star-Bearer", 3, "Kuriboh");
    }


    @Test
    void darkStormOnlyWithDarkMistStealsTheAttack() {
        RealDuel d = turn(3);
        CardInstance storm = xyz(d, "Number C96: Dark Storm", 0, "Number 96: Dark Mist");
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, storm, foe);
        fire(d, storm);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "ATK 0 contre 4000");
        assertEquals(4000, d.atk(storm));
        assertEquals(8000, d.lp(0));
        assertEquals(4000, d.lp(1));
    }

    @Test
    void darkStormWithoutMistSharesItsBattleDamageAndSurvives() {
        RealDuel d = turn(3);
        CardInstance storm = xyz(d, "Number C96: Dark Storm", 0, "Dark Magician");
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, storm, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, storm));
        assertEquals(6000, d.lp(0));
        assertEquals(6000, d.lp(1));
    }

    @Test
    void djinnBusterNegatesAnOpponentsMonsterEffectWithoutDestroying() {
        RealDuel d = turn(3);
        CardInstance djinn = xyz(d, "Number 65: Djinn Buster", 1, "Dark Magician", "Summoned Skull");
        CardInstance rise = d.monster("Risebell the Star Psycher", 0);
        d.activate(0, rise, rise);
        d.activate(1, djinn);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rise));
        assertEquals(7500, d.lp(0));
    }

    @Test
    void kingOverfiendWeakensAndWithDjinnSilences() {
        RealDuel d = turn(3);
        CardInstance king = xyz(d, "Number C65: King Overfiend", 0, "Dark Magician");
        CardInstance rise = d.monster("Risebell the Star Psycher", 1);
        d.activate(0, king, rise);
        d.settle();
        assertEquals(500, d.atk(rise));
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.canUse(1, rise), "sans Djinn");
        d.e.state().moveCard(d.hand("Number 65: Djinn Buster", 0), ZoneType.OVERLAY, 0, king.uid);
        assertFalse(d.canUse(1, rise), "avec Djinn");
    }

    @Test
    void dragluonSummonsStealsOrSilencesOnceAndOnlyAlone() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance luon = xyz(d, "Number 46: Dragluon", 0, "Dark Magician", "Summoned Skull");
        CardInstance mine = d.hand("Blue-Eyes White Dragon", 0);
        CardInstance foe = d.monster("Mythic Tree Dragon", 1);
        assertTrue(d.offer(0, luon, "call").isPresent() && d.offer(0, luon, "seize").isPresent() && d.offer(0, luon, "roar").isPresent());
        CardInstance other = d.monster("Sangan", 0);
        assertFalse(d.canUse(0, luon), "pas seul");
        d.e.state().moveCard(other, ZoneType.GRAVEYARD, 0, -1);
        d.activate(0, luon, "seize", foe);
        d.settle();
        assertEquals(0, now(d, foe).controller());
        assertFalse(d.canUse(0, luon), "une fois par tour, et plus seul");
    }

    @Test
    void dragluonSilencesUntilTheEndOfTheOpponentsTurn() {
        RealDuel d = turn(3);
        CardInstance luon = xyz(d, "Number 46: Dragluon", 0, "Dark Magician");
        CardInstance tree = d.monster("Mythic Tree Dragon", 1), water = d.monster("Mythic Water Dragon", 1);
        d.activate(0, luon, "roar");
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(d.canUse(1, tree));
        d.advanceTo(6, Phase.MAIN1);
        assertTrue(d.canUse(1, tree));
        assertNotNull(water);
    }

    @Test
    void dragluonCallsADragonFromTheHand() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance luon = xyz(d, "Number 46: Dragluon", 0, "Dark Magician");
        CardInstance mine = d.hand("Blue-Eyes White Dragon", 0);
        d.activate(0, luon, "call");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
    }

    @Test
    void raccoonTokenTakesTheHighestAttackAndProtects() {
        RealDuel d = turn(3);
        CardInstance rac = xyz(d, "Number 64: Ronin Raccoon Sandayu", 0, "Dark Magician");
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, rac);
        d.settle();
        CardInstance token = d.onField(0, "Kagemusha Raccoon Token");
        assertEquals(3000, d.atk(token));
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rac), "protégé par le Jeton");
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void nightmareSharkAttachesAndAttacksDirectly() {
        RealDuel d = turn(3);
        CardInstance shark = xyz(d, "Number 47: Nightmare Shark", 0, "Dark Magician");
        CardInstance other = d.monster("Mythic Water Dragon", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, shark, shark);
        d.settle();
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(other.uid, foe.uid)).accepted());
        d.ok(0, new Action.DeclareAttack(shark.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(6000, d.lp(1));
    }

    @Test
    void miraDetachesInsteadAndShieldsSmallMonsters() {
        RealDuel d = turn(3);
        CardInstance mira = xyz(d, "Mira the Star-Bearer", 0, "Dark Magician");
        CardInstance small = d.monster("Sangan", 0), big = d.monster("Summoned Skull", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        var unit = now(d, mira).overlayUnits().getFirst();
        pick(d, unit);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
        assertEquals(ZoneType.GRAVEYARD, zone(d, big));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mira));
        assertEquals(0, now(d, mira).overlayUnits().size());
    }

    // ---- Magies / Pièges ----

    @Test
    void overlayBoostAttachesTwoHandMonstersToAnEmptyNumber() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance trap = d.setCard("Numbers Overlay Boost", 0);
        CardInstance num = xyz(d, "Number 65: Djinn Buster", 0);
        CardInstance a = d.hand("Dark Magician", 0);
        assertFalse(d.canUse(0, trap), "un seul monstre en main");
        CardInstance b = d.hand("Sangan", 0);
        d.activate(0, trap, num);
        d.settle();
        assertEquals(2, now(d, num).overlayUnits().size());
        assertEquals(ZoneType.OVERLAY, zone(d, b));
    }

    @Test
    void mistakeStopsSearchesButNotTheDraw() {
        RealDuel d = turn(3);
        CardInstance mistake = d.setCard("Mistake", 0);
        d.activate(0, mistake);
        d.passAll();
        CardInstance a = d.hand("Aratama", 0), spirit = d.deck("Yata-Garasu", 0);
        normal(d, 0, a);
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, spirit));
        int before = d.handSize(1);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(before + 1, d.handSize(1));
    }
}
