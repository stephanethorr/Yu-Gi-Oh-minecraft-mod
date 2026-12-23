package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** SD6, DP1, DP2 (janvier-février 2006) : un test par carte à script. */
class SpecialBatchRTest {
    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static RealDuel main() { return SpecialBatchATest.main(); }

    private static void emptyHand(RealDuel d, int p) {
        for (CardInstance c : List.copyOf(d.e.state().player(p).hand())) d.e.state().moveCard(c, ZoneType.BANISHED, p, -1);
    }

    /** Passe les fenêtres puis répond à la prochaine question avec ces cartes. */
    private static void pick(RealDuel d, CardInstance... cards) {
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        var q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        d.ok(q.player(), new Action.Select(java.util.Arrays.stream(cards).map(c -> c.uid).toList()));
    }

    @Test
    void magicalBlastDamagesAndComesBackInsteadOfDrawing() {
        RealDuel d = main();
        CardInstance blast = d.hand("Magical Blast", 0);
        assertFalse(d.canUse(0, blast));
        d.monster("Dark Magician", 0);
        d.monster("Apprentice Magician", 0);
        int lp = d.lp(1);
        d.activate(0, blast);
        d.settle();
        assertEquals(lp - 400, d.lp(1));
        int hand = d.handSize(0);
        d.toTrigger(blast);                                             // Draw Phase du tour 3
        PgdBatchDTest.fire(d, blast, "return");
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, blast));
        assertEquals(hand + 1, d.handSize(0), "la carte, pas la pioche");
    }

    @Test
    void mysticBoxDestroysTheirsThenGivesMine() {
        RealDuel d = main();
        CardInstance box = d.hand("Mystic Box", 0), mine = d.monster("Kuriboh", 0), theirs = d.monster("Summoned Skull", 1);
        d.activate(0, box, theirs, mine);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(1, d.e.state().card(mine.uid).controller());
    }

    @Test
    void steelcageStopsEveryAttackForTwoOpponentTurns() {
        RealDuel d = main();
        CardInstance cage = d.hand("Nightmare's Steelcage", 0), mine = d.monster("Summoned Skull", 0);
        CardInstance theirs = d.monster("Summoned Skull", 1);
        d.activate(0, cage);
        d.settle();
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(theirs.uid, mine.uid)).accepted());
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(mine.uid, theirs.uid)).accepted(), "les miens non plus");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, cage));
    }

    @Test
    void magicalDimensionSwapsASpellcasterAndDestroys() {
        RealDuel d = main();
        CardInstance dim = d.hand("Magical Dimension", 0), apprentice = d.monster("Apprentice Magician", 0);
        CardInstance magician = d.hand("Dark Magician", 0), theirs = d.monster("Summoned Skull", 1);
        d.activate(0, dim, apprentice);
        pick(d, magician);
        d.ok(0, new Action.Select(List.of(0)));                         // position d'Attaque
        pick(d, theirs);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, apprentice));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, magician));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
    }

    @Test
    void warlockComesFromDarkMagicianAndPunishesNormalSpells() {
        RealDuel d = main();
        CardInstance warlock = d.hand("Dark Eradicator Warlock", 0), magician = d.monster("Dark Magician", 0);
        d.ok(0, new Action.ProcedureSummon(warlock.uid, List.of(magician.uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, warlock));
        int lp = d.lp(1);
        CardInstance pot = d.hand("Pot of Greed", 0);
        d.activate(0, pot);
        d.settle();
        assertEquals(lp - 1000, d.lp(1));
        CardInstance typhoon = d.hand("Mystical Space Typhoon", 0), set = d.setCard("Mirror Force", 1);
        d.activate(0, typhoon, set);
        d.settle();
        assertEquals(lp - 1000, d.lp(1), "Jeu-Rapide : pas de dommages");
    }

    @Test
    void cerberusGrowsWithSpellsAndResetsAfterFighting() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance dog = d.monster("Mythical Beast Cerberus", 0), foe = d.monster("Kuriboh", 1);
        d.ok(0, new Action.NextPhase());
        d.advanceTo(3, Phase.MAIN2);
        CardInstance pot = d.hand("Pot of Greed", 0);
        d.activate(0, pot);
        d.settle();
        assertEquals(1900, d.atk(dog));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(1900, d.atk(dog), "sans combat, les compteurs restent");
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.ok(0, new Action.DeclareAttack(dog.uid, foe.uid));
        d.settle();
        d.advanceTo(5, Phase.MAIN2);
        assertEquals(1400, d.atk(dog));
    }

    @Test
    void bubbleBlasterIsDestroyedInsteadWithoutDamage() {
        RealDuel d = main();
        CardInstance blaster = d.hand("Bubble Blaster", 0), bubble = d.monster("Elemental HERO Bubbleman", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.activate(0, blaster, bubble);
        d.settle();
        assertEquals(1600, d.atk(bubble));
        d.toBattle(2);
        int lp = d.lp(0);
        d.ok(1, new Action.DeclareAttack(skull.uid, bubble.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bubble));
        assertEquals(ZoneType.GRAVEYARD, zone(d, blaster));
        assertEquals(lp, d.lp(0));
    }

    @Test
    void burstReturnBouncesTheOtherHeroes() {
        RealDuel d = main();
        CardInstance burst = d.hand("Burst Return", 0), avian = d.monster("Elemental HERO Avian", 0);
        assertFalse(d.canUse(0, burst), "sans Burstinatrix");
        CardInstance lady = d.monster("Elemental HERO Burstinatrix", 0), theirs = d.monster("Elemental HERO Clayman", 1);
        d.activate(0, burst);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, avian));
        assertEquals(ZoneType.HAND, zone(d, theirs));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lady));
    }

    @Test
    void bubbleIllusionPlaysATrapFromHand() {
        RealDuel d = main();
        CardInstance illusion = d.hand("Bubble Illusion", 0);
        d.monster("Elemental HERO Bubbleman", 0);
        CardInstance trap = d.hand("Jar of Greed", 0);
        d.activate(0, illusion);
        d.settle();
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test
    void steamHealerGainsTheAtkOfItsVictim() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance healer = d.monster("Elemental HERO Steam Healer", 0), victim = d.monster("Beaver Warrior", 1);
        int lp = d.lp(0);
        d.ok(0, new Action.DeclareAttack(healer.uid, victim.uid));
        d.settle();
        assertEquals(lp + 1200, d.lp(0));
    }

    @Test
    void clayChargeTakesTheAttackerWithClayman() {
        RealDuel d = main();
        d.toBattle(2);
        CardInstance clay = d.monster("Elemental HERO Clayman", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance trap = d.setCard("Clay Charge", 0), skull = d.monster("Summoned Skull", 1);
        int lp = d.lp(1);
        d.ok(1, new Action.DeclareAttack(skull.uid, clay.uid));
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, clay));
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
        assertEquals(lp - 800, d.lp(1));
    }

    @Test
    void magicalMalletRedrawsTheChosenCards() {
        RealDuel d = main();
        emptyHand(d, 0);
        CardInstance mallet = d.hand("Magical Mallet", 0), a = d.hand("Kuriboh", 0), b = d.hand("Summoned Skull", 0);
        CardInstance keep = d.hand("Dark Magician", 0);
        d.activate(0, mallet);
        pick(d, a, b);
        d.settle();
        assertEquals(3, d.handSize(0));
        assertEquals(ZoneType.HAND, zone(d, keep));
    }

    @Test
    void ringOfDefenseZeroesTrapDamage() {
        RealDuel d = main();
        d.toBattle(2);
        CardInstance ring = d.setCard("Ring of Defense", 0), cylinder = d.setCard("Ceasefire", 1);
        d.monster("Man-Eater Bug", 0);
        int lp = d.lp(0);
        d.activate(1, cylinder);
        d.activate(0, ring);
        d.settle();
        assertEquals(lp, d.lp(0));
    }

    @Test
    void recklessSummonBringsEveryCopyOnBothSides() {
        RealDuel d = main();
        CardInstance reckless = d.hand("Inferno Reckless Summon", 0), reborn = d.hand("Monster Reborn", 0);
        CardInstance first = d.grave("Kuriboh", 0), second = d.deck("Kuriboh", 0), third = d.hand("Kuriboh", 0);
        CardInstance theirs = d.monster("Summoned Skull", 1), copy = d.deck("Summoned Skull", 1);
        d.activate(0, reborn, first);
        d.untilOffered(0, reckless);
        d.activate(0, reckless);
        d.settle();
        for (CardInstance c : List.of(first, second, third)) assertEquals(ZoneType.MONSTER_ZONE, zone(d, c), c.data.name() + " " + c.uid + " " + java.util.List.of(first.uid, second.uid, third.uid, theirs.uid, copy.uid));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, theirs));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, copy));
    }

    @Test
    void armedDragonLv10ClearsTheOpponentsFaceUpMonsters() {
        RealDuel d = main();
        CardInstance lv10 = d.hand("Armed Dragon LV10", 0), lv7 = d.monster("Armed Dragon LV7", 0);
        CardInstance up = d.monster("Summoned Skull", 1), down = d.monster("Kuriboh", 1, BattlePosition.FACE_DOWN_DEFENSE);
        assertFalse(d.submit(0, new Action.NormalSummon(lv10.uid, List.of(lv7.uid))).accepted());
        d.ok(0, new Action.ProcedureSummon(lv10.uid, List.of(lv7.uid), Action.ANY_ZONE));
        d.settle();
        CardInstance cost = d.hand("Kuriboh", 0);
        d.activate(0, lv10);
        pick(d, cost);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, up));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, down));
    }

    @Test
    void graveOfEnkindlingRevivesBothSidesLocked() {
        RealDuel d = main();
        d.toBattle(2);
        CardInstance trap = d.setCard("The Grave of Enkindling", 0), mine = d.monster("Beaver Warrior", 0);
        CardInstance theirs = d.grave("Dark Magician", 1), skull = d.monster("Summoned Skull", 1);
        d.ok(1, new Action.DeclareAttack(skull.uid, mine.uid));
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, d.e.state().card(mine.uid).position());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, theirs));
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.ChangePosition(mine.uid)).accepted());
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Magical Blast", "Mystic Box", "Nightmare's Steelcage", "Magical Dimension", "Dark Eradicator Warlock",
                "Mythical Beast Cerberus", "Bubble Blaster", "Burst Return", "Bubble Illusion", "Clay Charge", "Magical Mallet",
                "Ring of Defense", "Inferno Reckless Summon", "Armed Dragon LV10", "The Grave of Enkindling", "Armed Dragon LV7",
                "Dark Magician", "Elemental HERO Bubbleman", "Elemental HERO Clayman", "Elemental HERO Burstinatrix", "Kuriboh",
                "Ceasefire", "Dark Hole", "Pot of Greed", "Monster Reborn", "Beaver Warrior"};
        FocusFuzzTest.run(200, 752_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, List.of());
        });
    }
}
