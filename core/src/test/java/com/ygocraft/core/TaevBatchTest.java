package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchDTest.fire;
import static com.ygocraft.core.PotdBatchATest.procedure;
import static com.ygocraft.core.SoiBatchATest.attack;
import static com.ygocraft.core.SoiBatchATest.extra;
import static com.ygocraft.core.SoiBatchATest.zone;
import static org.junit.jupiter.api.Assertions.*;

/** Tactical Evolution : Gemini, Chrysalis, Neo-Spacians et HÉROS. */
class TaevBatchTest {

    static CardInstance at(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }

    static CardInstance active(RealDuel d, String name, int p) {
        CardInstance c = d.setCard(name, p);
        c.setFaceUp(true);
        return c;
    }

    static CardInstance field(RealDuel d, String name, int p) {
        CardInstance c = d.hand(name, p);
        d.e.state().moveCard(c, ZoneType.FIELD_ZONE, p, 0);
        c.setFaceUp(true);
        c.setTurnPlaced(0);
        return c;
    }

    /** Gemini déjà « réveillé » (2e Invocation Normale faite). */
    static CardInstance unlocked(RealDuel d, String name, int p) {
        CardInstance c = d.monster(name, p);
        c.unlockGemini();
        return c;
    }

    static boolean summon(RealDuel d, int p, CardInstance c, CardInstance... tributes) {
        return d.submit(p, new Action.NormalSummon(c.uid, java.util.Arrays.stream(tributes).map(t -> t.uid).toList(), Action.ANY_ZONE)).accepted();
    }

    /** Attaque de {@code a} (tour 3, joueur 0) réglée jusqu'au bout. */
    static void battle(RealDuel d, CardInstance a, CardInstance t) {
        d.toBattle(3);
        attack(d, 0, a, t);
        d.settle();
    }

    private static boolean gemini(RealDuel d, CardInstance c) { return at(d, c).geminiUnlocked(); }

    // ------------------------------------------------------------------ règle Gemini

    @Test
    void aGeminiIsANormalMonsterUntilSummonedAgain() {
        RealDuel d = new RealDuel();
        CardInstance pyron = d.hand("King Pyron", 0);
        assertTrue(summon(d, 0, pyron, d.monster("Beaver Warrior", 0)));
        d.settle();
        assertTrue(at(d, pyron).isNormalMonster());
        assertFalse(d.canUse(0, pyron), "pas d'effet avant la 2e Invocation");
        assertFalse(summon(d, 0, pyron), "1 seule Invocation Normale par tour");
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(summon(d, 0, pyron), "2e Invocation");
        d.settle();
        assertTrue(gemini(d, pyron));
        assertFalse(at(d, pyron).isNormalMonster());
        assertTrue(d.e.state().player(0).normalSummonUsed());
        assertFalse(summon(d, 0, pyron), "déjà réveillé");
        int lp = d.lp(1);
        d.activate(0, at(d, pyron));
        d.passAll();
        assertEquals(lp - 1000, d.lp(1));
    }

    @Test
    void aGeminiInTheGraveyardIsNormalAndLosesItsStatus() {
        RealDuel d = new RealDuel();
        CardInstance c = d.grave("King Pyron", 0);
        assertTrue(c.isNormalMonster());
        CardInstance inHand = d.hand("King Pyron", 0);
        assertFalse(inHand.isNormalMonster());
        CardInstance up = unlocked(d, "King Pyron", 0);
        d.e.state().moveCard(up, ZoneType.HAND, 0, -1);
        assertFalse(at(d, up).geminiUnlocked());
    }

    @Test
    void neosAliusIsNamedNeosOnlyOnceUnlocked() {
        RealDuel d = new RealDuel();
        CardInstance a = d.monster("Elemental HERO Neos Alius", 0);
        assertFalse(com.ygocraft.engine.effect.Filters.hasName(a, "Elemental HERO Neos"));
        a.unlockGemini();
        assertTrue(com.ygocraft.engine.effect.Filters.hasName(a, "Elemental HERO Neos"));
    }

    @Test
    void chthonianEmperorAttacksTwiceOnlyWhenUnlocked() {
        RealDuel d = new RealDuel();
        CardInstance dragon = unlocked(d, "Chthonian Emperor Dragon", 0);
        d.toBattle(3);
        attack(d, 0, dragon, null);
        d.settle();
        attack(d, 0, dragon, null);
        d.settle();
        assertEquals(8000 - 4800, d.lp(1));
    }

    @Test
    void alessaMakesDiscardAndPiperDraws() {
        RealDuel d = new RealDuel();
        CardInstance alessa = unlocked(d, "Aquarian Alessa", 0), victim = d.monster("Venom Snake", 1);
        d.advanceTo(3, Phase.MAIN1);
        int hand = d.handSize(1);
        battle(d, alessa, victim);
        assertEquals(hand - 1, d.handSize(1));

        RealDuel d2 = new RealDuel();
        CardInstance piper = unlocked(d2, "Lucky Pied Piper", 0), weak = d2.monster("Chrysalis Larva", 1);
        d2.advanceTo(3, Phase.MAIN1);
        int mine = d2.handSize(0);
        battle(d2, piper, weak);
        assertEquals(mine + 1, d2.handSize(0));
    }

    @Test
    void grasschopperAttacksEveryMonster() {
        RealDuel d = new RealDuel();
        CardInstance g = unlocked(d, "Grasschopper", 0), a = d.monster("Chrysalis Larva", 1), b = d.monster("Chrysalis Mole", 1);
        d.toBattle(3);
        attack(d, 0, g, a);
        d.settle();
        attack(d, 0, g, b);
        d.settle();
        assertEquals(0, d.e.state().player(1).monsters().size());
    }

    @Test
    void golemAndGardnaOnlyGrowWhenUnlocked() {
        RealDuel d = new RealDuel();
        CardInstance golem = d.monster("Goggle Golem", 0), gardna = d.monster("Dawnbreak Gardna", 0);
        assertEquals(1500, d.atk(golem));
        assertEquals(500, d.e.effectiveDef(gardna));
        golem.unlockGemini();
        gardna.unlockGemini();
        assertEquals(2100, d.atk(golem));
        assertEquals(2300, d.e.effectiveDef(gardna));
    }

    @Test
    void brontoHas2300AndDefendsAfterItsBattlePhase() {
        RealDuel d = new RealDuel();
        CardInstance b = unlocked(d, "Phantom Dragonray Bronto", 0);
        assertEquals(2300, d.atk(b));
        battle(d, b, null);
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, at(d, b).position());
        assertFalse(d.submit(0, new Action.ChangePosition(b.uid)).accepted());
    }

    @Test
    void shadowDelverLetsADarkMonsterAttackDirectly() {
        RealDuel d = new RealDuel();
        CardInstance delver = unlocked(d, "Shadow Delver", 0), other = d.monster("Necro Gardna", 0);
        d.monster("Chrysalis Mole", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, delver, other);
        d.passAll();
        d.toBattle(3);
        attack(d, 0, other, null);
        d.settle();
        assertEquals(8000 - 600, d.lp(1));
    }

    @Test
    void doomShamanSummonsFiendsThatLeaveWithIt() {
        RealDuel d = new RealDuel();
        CardInstance shaman = unlocked(d, "Doom Shaman", 0), fiend = d.grave("Renge, Gatekeeper of Dark World", 1);
        d.activate(0, shaman);
        d.settle();
        CardInstance summoned = d.e.state().card(fiend.uid);
        assertEquals(ZoneType.MONSTER_ZONE, summoned.zone());
        assertEquals(0, summoned.controller());
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Smashing Ground", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fiend));
    }

    @Test
    void ilBludSummonsAZombie() {
        RealDuel d = new RealDuel();
        CardInstance blud = unlocked(d, "Il Blud", 0), zombie = d.grave("Zombie Master", 0);
        d.activate(0, blud);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, zombie));
    }

    @Test
    void blazewingRevivesAGeminiAlreadyUnlocked() {
        RealDuel d = new RealDuel();
        CardInstance fly = unlocked(d, "Blazewing Butterfly", 0), pyron = d.grave("King Pyron", 0);
        d.activate(0, fly, pyron);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pyron));
        assertTrue(gemini(d, pyron));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fly));
    }

    @Test
    void geminiSummonerPaysAtTheOpponentsEndPhaseAndResistsOnce() {
        RealDuel d = new RealDuel();
        CardInstance caller = d.monster("Gemini Summoner", 0), pyron = d.hand("King Pyron", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.NextPhase());
        d.toTrigger(caller);
        fire(d, caller, "gemini_call");
        d.settle();
        assertEquals(7500, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pyron));

        RealDuel d2 = new RealDuel();
        CardInstance attacker = d2.monster("Gemini Imps", 0), shielded = d2.monster("Gemini Summoner", 1, BattlePosition.FACE_UP_DEFENSE);
        battle(d2, attacker, shielded);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d2, shielded));
    }

    // ------------------------------------------------------------------ Chrysalis, Neo-Spacians

    private static void chrysalis(String name, String partner) {
        RealDuel d = new RealDuel();
        field(d, "Neo Space", 0);
        CardInstance c = d.monster(name, 0), p = d.hand(partner, 0);
        d.activate(0, c);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, p), name);
        assertEquals(ZoneType.GRAVEYARD, zone(d, c), name);
    }

    @Test
    void theFiveChrysalisesBecomeTheirNeoSpacian() {
        chrysalis("Chrysalis Pantail", "Neo-Spacian Dark Panther");
        chrysalis("Chrysalis Chicky", "Neo-Spacian Air Hummingbird");
        chrysalis("Chrysalis Pinny", "Neo-Spacian Glow Moss");
        chrysalis("Chrysalis Larva", "Neo-Spacian Flare Scarab");
        chrysalis("Chrysalis Mole", "Neo-Spacian Grand Mole");
    }

    @Test
    void chrysalisNeedsNeoSpace() {
        RealDuel d = new RealDuel();
        CardInstance c = d.monster("Chrysalis Mole", 0);
        d.hand("Neo-Spacian Grand Mole", 0);
        assertFalse(d.canUse(0, c));
    }

    @Test
    void cocoonRebirthAndVeilBringTheNeoSpacianOfTheTributedChrysalis() {
        RealDuel d = new RealDuel();
        CardInstance rebirth = active(d, "Cocoon Rebirth", 0), c = d.monster("Chrysalis Mole", 0), mole = d.grave("Neo-Spacian Grand Mole", 1);
        d.activate(0, rebirth, "rebirth");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mole));
        assertEquals(0, at(d, mole).controller());

        RealDuel d2 = new RealDuel();
        CardInstance veil = d2.setCard("Cocoon Veil", 0), larva = d2.monster("Chrysalis Larva", 0), scarab = d2.deck("Neo-Spacian Flare Scarab", 0);
        d2.advanceTo(2, Phase.MAIN1);
        CardInstance gift = d2.hand("The Gift of Greed", 1);
        CardInstance burn = d2.hand("Hinotama", 1);
        d2.activate(1, burn);
        d2.activate(0, veil);
        d2.settle();
        assertEquals(8000, d2.lp(0), "dommages d'effet annulés");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d2, scarab));
    }

    @Test
    void cocoonPartyBringsOneChrysalisPerDifferentName() {
        RealDuel d = new RealDuel();
        d.grave("Neo-Spacian Grand Mole", 0);
        d.grave("Neo-Spacian Grand Mole", 0);
        d.grave("Neo-Spacian Flare Scarab", 0);
        d.deck("Chrysalis Mole", 0);
        d.deck("Chrysalis Larva", 0);
        d.deck("Chrysalis Pinny", 0);
        d.activate(0, d.hand("Cocoon Party", 0));
        d.settle();
        assertEquals(2, d.e.state().player(0).monsters().size());
    }

    @Test
    void nexTurnsAquaDolphinIntoMarineDolphin() {
        RealDuel d = new RealDuel();
        CardInstance aqua = d.monster("Neo-Spacian Aqua Dolphin", 0), marine = extra(d, "Neo-Spacian Marine Dolphin", 0);
        d.activate(0, d.hand("NEX", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, aqua));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, marine));
        d.hand("Raigeki", 1);
        CardInstance strong = d.hand("Beaver Warrior", 1);
        d.hand("Chrysalis Mole", 0);
        d.activate(0, at(d, marine));
        d.settle();
        assertTrue(d.lp(1) <= 8000);
        assertEquals(ZoneType.HAND, zone(d, strong), "ATK 1200 > 900 : le Guerrier reste");
    }

    // ------------------------------------------------------------------ Fusions de Neos et HÉROS

    @Test
    void marineAndMagmaNeosAreContactFusions() {
        RealDuel d = new RealDuel();
        CardInstance neos = d.monster("Elemental HERO Neos", 0), dolphin = d.monster("Neo-Spacian Marine Dolphin", 0),
                marine = extra(d, "Elemental HERO Marine Neos", 0);
        d.hand("Beaver Warrior", 1);
        assertTrue(procedure(d, 0, marine, neos, dolphin).accepted());
        d.settle();
        int hand = d.handSize(1);
        d.activate(0, at(d, marine));
        d.settle();
        assertEquals(hand - 1, d.handSize(1));
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals("Elemental HERO Neos")));

        RealDuel d2 = new RealDuel();
        CardInstance n = d2.monster("Elemental HERO Neos", 0), scarab = d2.monster("Neo-Spacian Flare Scarab", 0),
                mole = d2.monster("Neo-Spacian Grand Mole", 0), magma = extra(d2, "Elemental HERO Magma Neos", 0),
                theirs = d2.monster("Beaver Warrior", 1);
        assertTrue(procedure(d2, 0, magma, n, scarab, mole).accepted());
        d2.settle();
        assertEquals(3000 + 800, d2.atk(magma), "2 cartes sur le Terrain");
        d2.advanceTo(1, Phase.END);
        d2.settle();
        assertEquals(ZoneType.EXTRA_DECK, zone(d2, magma));
        assertEquals(ZoneType.HAND, zone(d2, theirs));
    }

    @Test
    void darkbrightPiercesRestsAndAvengesItself() {
        RealDuel d = new RealDuel();
        CardInstance bright = d.monster("Elemental HERO Darkbright", 0);
        at(d, bright).markProperlySummoned();
        CardInstance wall = d.monster("Venom Cobra", 1, BattlePosition.FACE_UP_DEFENSE);
        battle(d, bright, wall);
        assertEquals(8000 - 0, d.lp(1), "DEF 2000 = ATK 2000 : rien");
        assertEquals(BattlePosition.FACE_UP_DEFENSE, at(d, bright).position());
        d.advanceTo(3, Phase.MAIN2);
        CardInstance bolt = d.hand("Raigeki", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, bolt);
        d.settle();
        assertEquals(0, d.e.state().player(1).monsters().size());
    }

    @Test
    void ojamaKnightBlocksUpToTwoZones() {
        RealDuel d = new RealDuel();
        CardInstance knight = extra(d, "Ojama Knight", 0), a = d.hand("Ojama Green", 0), b = d.hand("Ojama Yellow", 0);
        d.activate(0, d.hand("Polymerization", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, knight));
        assertEquals(3, java.util.stream.IntStream.range(0, 5).filter(z -> d.e.state().player(1).monsterZoneUsable(z)).count());
    }

    @Test
    void fifthHopeShufflesFiveHeroesAndDraws() {
        RealDuel d = new RealDuel();
        CardInstance[] heroes = new CardInstance[5];
        String[] names = {"Elemental HERO Neos", "Elemental HERO Sparkman", "Elemental HERO Avian", "Elemental HERO Clayman", "Elemental HERO Burstinatrix"};
        for (int i = 0; i < 5; i++) heroes[i] = d.grave(names[i], 0);
        for (CardInstance h : List.copyOf(d.e.state().player(0).hand())) d.e.state().moveCard(h, ZoneType.BANISHED, 0, -1);
        CardInstance hope = d.hand("Fifth Hope", 0);
        d.activate(0, hope, heroes);
        d.settle();
        assertEquals(3, d.handSize(0));
    }

    @Test
    void reverseOfNeosCallsNeosFromTheDeckWhenANeosFusionDies() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Reverse of Neos", 0), marine = d.monster("Elemental HERO Marine Neos", 0), neos = d.deck("Elemental HERO Neos", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance bolt = d.hand("Raigeki", 1);
        d.activate(1, bolt);
        for (int i = 0; i < 6 && !d.canUse(0, trap); i++) d.settleOneForTest();
        d.activate(0, trap);
        d.settle();
        assertEquals(3500, d.atk(neos));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, neos));
    }

    @Test
    void convertContactAndPathfinder() {
        RealDuel d = new RealDuel();
        CardInstance inHand = d.hand("Neo-Spacian Grand Mole", 0), inDeck = d.deck("Neo-Spacian Flare Scarab", 0);
        int before = d.handSize(0);
        d.activate(0, d.hand("Convert Contact", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, inHand));
        assertEquals(ZoneType.GRAVEYARD, zone(d, inDeck));
        assertEquals(before - 1 + 2, d.handSize(0));

        CardInstance finder = d.hand("Neo Space Pathfinder", 0), space = d.deck("Neo Space", 0);
        d.activate(0, finder);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, space));
        assertEquals(ZoneType.GRAVEYARD, zone(d, finder));
    }

    @Test
    void heroCounterattackSummonsTheRevealedHeroAndDestroys() {
        RealDuel d = new RealDuel();
        for (CardInstance h : List.copyOf(d.e.state().player(0).hand())) d.e.state().moveCard(h, ZoneType.BANISHED, 0, -1);
        CardInstance trap = d.setCard("Hero Counterattack", 0), lost = d.monster("Elemental HERO Avian", 0), inHand = d.hand("Elemental HERO Clayman", 0);
        CardInstance attacker = d.monster("Chthonian Emperor Dragon", 1);
        d.toBattle(2);
        attack(d, 1, attacker, lost);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, inHand));
        assertEquals(ZoneType.GRAVEYARD, zone(d, attacker));
    }

    @Test
    void mirrorGateSwapsAttackerAndTargetBeforeDamage() {
        RealDuel d = new RealDuel();
        CardInstance gate = d.setCard("Mirror Gate", 0), hero = d.monster("Elemental HERO Avian", 0), big = d.monster("Chthonian Emperor Dragon", 1);
        d.toBattle(2);
        attack(d, 1, big, hero);
        d.untilOffered(0, gate);
        d.activate(0, gate);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertTrue(d.lp(1) < 8000, "son dragon me sert, mon Avian lui coûte des LP");
    }

    @Test
    void cyberdarkImpactShufflesThePiecesAndCallsTheDragon() {
        RealDuel d = new RealDuel();
        CardInstance horn = d.hand("Cyberdark Horn", 0), edge = d.grave("Cyberdark Edge", 0), keel = d.monster("Cyberdark Keel", 0),
                dragon = extra(d, "Cyberdark Dragon", 0);
        d.activate(0, d.hand("Cyberdark Impact!", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        for (CardInstance c : List.of(horn, edge, keel))
            assertTrue(d.e.state().player(0).deck().stream().anyMatch(x -> x.data.name().equals(c.data.name())), c.toString());
    }
}
