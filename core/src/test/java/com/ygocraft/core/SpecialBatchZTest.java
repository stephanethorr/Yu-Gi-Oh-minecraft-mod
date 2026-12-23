package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** GX02, McDonald's 2, Hobby League 5, Jump, GX03 : un test par carte à script. */
class SpecialBatchZTest {
    private static RealDuel main() { return SpecialBatchATest.main(); }

    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static void pickFirst(RealDuel d) {
        PendingDecision.SelectCards q = (PendingDecision.SelectCards) d.decision();
        d.ok(q.player(), new Action.Select(List.of(q.candidates().getFirst())));
    }

    private static void attack(RealDuel d, CardInstance a, CardInstance t) {
        d.ok(0, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid));
    }

    @Test
    void crossWingBoostsPhantomBeastsFromTheGraveyardOnly() {
        RealDuel d = main();
        CardInstance horn = d.monster("Phantom Beast Wild-Horn", 0), gazelle = d.monster("Gazelle the King of Mythical Beasts", 0);
        CardInstance wing = d.monster("Phantom Beast Cross-Wing", 0), other = d.monster("Beaver Warrior", 0);
        assertEquals(1700, d.atk(horn));
        d.grave("Phantom Beast Cross-Wing", 0);
        assertEquals(2000, d.atk(horn));
        assertEquals(1800, d.atk(gazelle));
        assertEquals(1600, d.atk(wing));
        assertEquals(1200, d.atk(other));
    }

    @Test
    void wildHornPierces() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance horn = d.monster("Phantom Beast Wild-Horn", 0);
        CardInstance wall = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        int lp = d.lp(1);
        attack(d, horn, wall);
        d.settle();
        assertEquals(lp - 200, d.lp(1));
    }

    @Test
    void thunderPegasusSavesTheAttackedPhantomBeast() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance attacker = d.monster("Summoned Skull", 0);
        CardInstance horn = d.monster("Phantom Beast Wild-Horn", 1);
        CardInstance pegasus = d.grave("Phantom Beast Thunder-Pegasus", 1);
        int lp = d.lp(1);
        attack(d, attacker, horn);
        d.toTrigger(pegasus);
        PgdBatchDTest.fire(d, pegasus, "grave_guard");
        d.settle();
        assertEquals(lp, d.lp(1));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, horn));
        assertEquals(ZoneType.BANISHED, zone(d, pegasus));
    }

    @Test
    void electrumRestoresBanishedCardsAndFeedsOnAttributes() {
        RealDuel d = main();
        CardInstance poly = d.hand("Polymerization", 0);
        for (String n : List.of("Elemental HERO Avian", "Elemental HERO Burstinatrix", "Elemental HERO Clayman", "Elemental HERO Bubbleman")) d.hand(n, 0);
        d.e.state().createCard(RealDuel.card("Elemental HERO Electrum"), 0, ZoneType.EXTRA_DECK);
        CardInstance gone = d.grave("Beaver Warrior", 1);
        d.e.state().moveCard(gone, ZoneType.BANISHED, 1, -1);
        d.monster("Beaver Warrior", 1);              // TERRE
        d.monster("Summoned Skull", 1);              // TÉNÈBRES
        d.activate(0, poly);
        d.settle();
        CardInstance electrum = d.onField(0, "Elemental HERO Electrum");
        assertNotNull(electrum);
        assertEquals(3200, d.atk(electrum));
        assertEquals(0, d.e.state().player(1).banished().size());
    }

    @Test
    void mudballmanOnlyByFusion() {
        RealDuel d = main();
        CardInstance mud = d.grave("Elemental HERO Mudballman", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.grave("Beaver Warrior", 0);
        assertFalse(d.offer(0, reborn).orElseThrow().targetCandidates().contains(mud.uid));
    }

    @Test
    void fluteFetchesOrSummonsKuriboh() {
        for (String option : List.of("ygocraft.option.add_to_hand", "ygocraft.option.special_summon")) {
            RealDuel d = main();
            CardInstance flute = d.hand("The Flute of Summoning Kuriboh", 0);
            CardInstance kuriboh = d.deck("Winged Kuriboh", 0);
            d.activate(0, flute);
            d.passAll();
            pickFirst(d);
            PgdBatchATest.option(d, option);
            if (d.decision() instanceof PendingDecision.SelectCards) PgdBatchATest.option(d, "ygocraft.option.attack");
            d.settle();
            if (option.endsWith("hand")) assertTrue(d.e.state().player(0).hand().stream().anyMatch(c -> c.data.name().equals("Winged Kuriboh")));
            else assertNotNull(d.onField(0, "Winged Kuriboh"));
        }
    }

    @Test
    void mistBodySurvivesBattle() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance small = d.monster("Beaver Warrior", 0);
        CardInstance big = d.monster("Summoned Skull", 1);
        CardInstance body = d.hand("Mist Body", 0);
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, body, small);
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        d.toBattle(5);
        attack(d, small, big);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
    }

    @Test
    void whiteHornedDragonBanishesOpposingSpells() {
        RealDuel d = main();
        CardInstance dragon = d.hand("White-Horned Dragon", 0);
        CardInstance fodder = d.monster("Beaver Warrior", 0);
        CardInstance a = d.grave("Pot of Greed", 1), b = d.grave("Dark Hole", 1), mine = d.grave("Fissure", 0);
        d.ok(0, new Action.NormalSummon(dragon.uid, List.of(fodder.uid)));
        PgdBatchDTest.fire(d, dragon, "devour", a, b);
        d.settle();
        assertEquals(2800, d.atk(dragon));
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
    }

    @Test
    void zoneEaterDestroysItsPreyFiveTurnsLater() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance eater = d.monster("Zone Eater", 0);
        CardInstance wall = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        attack(d, eater, wall);
        d.settle();
        d.advanceTo(8, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wall));
        d.advanceTo(9, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
    }

    @Test
    void rubyCarbuncleBecomesASpellAndComesBack() {
        RealDuel d = main();
        CardInstance first = d.monster("Crystal Beast Ruby Carbuncle", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, first));
        assertTrue(d.e.state().card(first.uid).isFaceUp());
        d.deck("Crystal Beast Ruby Carbuncle", 0);
        CardInstance second = d.monster("Crystal Beast Ruby Carbuncle", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, second));
        d.activate(0, d.hand("Crystal Beacon", 0));
        d.passAll();
        pickFirst(d);
        PgdBatchATest.option(d, "ygocraft.option.attack");
        CardInstance third = d.onField(0, "Crystal Beast Ruby Carbuncle");
        assertNotNull(third);
        PgdBatchDTest.fire(d, third, "call");
        d.passAll();
        PgdBatchATest.option(d, "ygocraft.option.attack");
        d.settle();
        assertEquals(3, d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Crystal Beast Ruby Carbuncle")).size());
    }

    @Test
    void crystalBeaconNeedsTwoStoredBeasts() {
        RealDuel d = main();
        CardInstance beacon = d.hand("Crystal Beacon", 0);
        d.deck("Crystal Beast Ruby Carbuncle", 0);
        assertFalse(d.canUse(0, beacon));
    }

    @Test
    void greenGadgetSummonsEvenWithoutRedGadget() {
        RealDuel d = main();
        CardInstance gadget = d.hand("Green Gadget", 0);
        d.ok(0, new Action.NormalSummon(gadget.uid, List.of()));
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "aucun Red Gadget dans le mod : rien à chercher");
    }

    /** Aucun autre « Six Samurai » n'est encore dans le mod : un monstre factice en tient lieu. */
    private static CardInstance otherSamurai(RealDuel d) {
        CardInstance c = d.e.state().createCard(CardData.monster(999_000_001L, "The Six Samurai - Test",
                new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH, MonsterRace.WARRIOR, 4, 100, 100), ""), 0, ZoneType.HAND);
        d.e.state().moveCard(c, ZoneType.MONSTER_ZONE, 0, d.e.state().player(0).freeMonsterZone());
        c.setPosition(BattlePosition.FACE_UP_ATTACK);
        return c;
    }

    @Test
    void zanjiNeedsASamuraiWithAnotherName() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance zanji = d.monster("The Six Samurai - Zanji", 0);
        d.monster("The Six Samurai - Zanji", 0);
        CardInstance wall = d.monster("Labyrinth Wall", 1, BattlePosition.FACE_UP_DEFENSE);
        attack(d, zanji, wall);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wall));
    }

    @Test
    void zanjiDestroysWhatItAttacks() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance zanji = d.monster("The Six Samurai - Zanji", 0);
        otherSamurai(d);
        CardInstance wall = d.monster("Labyrinth Wall", 1, BattlePosition.FACE_UP_DEFENSE);
        attack(d, zanji, wall);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
    }

    @Test
    void anotherSamuraiDiesInsteadOfZanji() {
        RealDuel d = main();
        CardInstance zanji = d.monster("The Six Samurai - Zanji", 0);
        CardInstance other = otherSamurai(d);
        d.toBattle(3);
        attack(d, zanji, d.monster("Summoned Skull", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, zanji));
    }

    @Test
    void victoryDragonNeedsThreeDragons() {
        RealDuel d = main();
        CardInstance victory = d.hand("Victory Dragon", 0);
        CardInstance a = d.monster("Meteor Dragon", 0), b = d.monster("Meteor Dragon", 0), c = d.monster("Meteor Dragon", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(victory.uid, List.of(a.uid, b.uid))).accepted());
        assertFalse(d.submit(0, new Action.NormalSummon(victory.uid, List.of(a.uid, b.uid, beaver.uid))).accepted());
        d.ok(0, new Action.NormalSummon(victory.uid, List.of(a.uid, b.uid, c.uid)));
    }

    @Test
    void brainCrusherStealsItsVictim() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance crusher = d.monster("Brain Crusher", 0);
        CardInstance prey = d.monster("Beaver Warrior", 1);
        attack(d, crusher, prey);
        d.toTrigger(crusher);
        PgdBatchDTest.fire(d, crusher, "brainwash", prey);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, prey));
        assertEquals(0, d.e.state().card(prey.uid).controller());
    }

    @Test
    void hunterOwlGrowsAndHides() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance skull = d.monster("Summoned Skull", 0);
        CardInstance owl = d.monster("Hunter Owl", 1);
        assertEquals(1500, d.atk(owl));
        d.monster("Harpie Girl", 1);
        assertEquals(2000, d.atk(owl));
        assertFalse(d.submit(0, new Action.DeclareAttack(skull.uid, owl.uid)).accepted());
    }

    @Test
    void maskedChopperDealsTwoThousand() {
        RealDuel d = main();
        d.toBattle(3);
        CardInstance chopper = d.monster("Masked Chopper", 0);
        CardInstance prey = d.monster("Kuriboh", 1);
        CardInstance boost = d.setCard("Rush Recklessly", 0);
        int lp = d.lp(1);
        attack(d, chopper, prey);
        d.activate(0, boost, chopper);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, prey));
        assertEquals(lp - 500 - 2000, d.lp(1));
    }
}
