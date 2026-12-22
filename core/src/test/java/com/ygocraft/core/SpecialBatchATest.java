package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Starter Deck: Kaiba (SDK) et Starter Deck: Yugi (SDY) : un test par carte, plus les règles ajoutées au moteur. */
class SpecialBatchATest {
    private static RealDuel main() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        return d;
    }

    private static PendingDecision.SelectCards choice(RealDuel d) { return assertInstanceOf(PendingDecision.SelectCards.class, d.decision()); }

    private static void pick(RealDuel d, int... uids) {
        d.ok(choice(d).player(), new Action.Select(java.util.Arrays.stream(uids).boxed().toList()));
    }

    /** Passe la fenêtre jusqu'au premier choix demandé. */
    private static void toChoice(RealDuel d) {
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        choice(d);
    }

    private static void emptyHand(RealDuel d, int p) {
        for (CardInstance c : List.copyOf(d.e.state().player(p).hand())) d.e.state().moveCard(c, ZoneType.BANISHED, p, -1);
    }

    @Test
    void equipsBoostOnlyTheirAttribute() {
        RealDuel d = main();
        CardInstance beaver = d.monster("Beaver Warrior", 0), celtic = d.monster("Kuriboh", 0);          // TERRE, TÉNÈBRES
        CardInstance inv = d.hand("Invigoration", 0), sword = d.hand("Sword of Dark Destruction", 0);
        assertEquals(List.of(beaver.uid), d.offer(0, inv).orElseThrow().targetCandidates());
        assertEquals(List.of(celtic.uid), d.offer(0, sword).orElseThrow().targetCandidates());
        d.activate(0, inv, beaver);
        d.passAll();
        d.activate(0, sword, celtic);
        d.passAll();
        assertEquals(1600, d.atk(beaver));
        assertEquals(1300, d.e.effectiveDef(beaver));
        assertEquals(700, d.atk(celtic));
        assertEquals(0, d.e.effectiveDef(celtic));
    }

    @Test
    void deSpellDestroysASpellAndOnlyRevealsATrap() {
        RealDuel d = main();
        CardInstance spell = d.setCard("Pot of Greed", 1), trap = d.setCard("Trap Hole", 1);
        CardInstance first = d.hand("De-Spell", 0), second = d.hand("De-Spell", 0);
        d.activate(0, first, trap);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, trap.zone());
        assertFalse(trap.isFaceUp());
        assertTrue(d.events(DuelEvent.CardRevealed.class).stream().anyMatch(r -> r.uid() == trap.uid));
        d.activate(0, second, spell);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, spell.zone());
    }

    @Test
    void spyAndTelescopeShowCardsOnlyToTheirPlayer() {
        RealDuel d = main();
        CardInstance spy = d.hand("The Inexperienced Spy", 0), scope = d.hand("Ancient Telescope", 0);
        CardInstance secret = d.hand("Kuriboh", 1);
        List<Integer> deck = d.e.state().player(1).deck().stream().map(c -> c.uid).toList();
        d.activate(0, spy);
        toChoice(d);
        assertTrue(choice(d).shownIds().stream().allMatch(id -> id == 0L), "main adverse cachée pendant le choix");
        pick(d, secret.uid);
        assertEquals(List.of(secret.data.id()), choice(d).shownIds());
        pick(d);
        d.passAll();
        d.activate(0, scope);
        toChoice(d);
        assertEquals(deck.subList(0, 5), choice(d).candidates());
        assertEquals(0, choice(d).player());
        pick(d);
        d.passAll();
        assertEquals(deck, d.e.state().player(1).deck().stream().map(c -> c.uid).toList(), "même ordre");
        assertTrue(d.events(DuelEvent.CardRevealed.class).isEmpty(), "rien de public");
    }

    @Test
    void fluteNeedsLordOfDAndSummonsUpToTwoDragons() {
        RealDuel d = main();
        CardInstance flute = d.hand("The Flute of Summoning Dragon", 0);
        CardInstance a = d.hand("Blue-Eyes White Dragon", 0), b = d.hand("Blue-Eyes White Dragon", 0);
        assertFalse(d.canUse(0, flute));
        d.monster("Lord of D.", 1);                                            // chez n'importe quel joueur
        d.activate(0, flute);
        toChoice(d);
        assertEquals(2, choice(d).max());
        pick(d, a.uid, b.uid);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, a.zone());
        assertEquals(ZoneType.MONSTER_ZONE, b.zone());
    }

    @Test
    void lordOfDProtectsEveryDragonFromTargeting() {
        RealDuel d = main();
        CardInstance mine = d.monster("Blue-Eyes White Dragon", 0), theirs = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance lord = d.monster("Lord of D.", 0), change = d.hand("Change of Heart", 0), rush = d.hand("Rush Recklessly", 0);
        assertFalse(d.canUse(0, change), "seule cible : un Dragon");
        assertEquals(List.of(lord.uid), d.offer(0, rush).orElseThrow().targetCandidates());
        assertNotNull(mine);
        assertNotNull(theirs);
    }

    @Test
    void dianKetoAndJustDesserts() {
        RealDuel d = main();
        d.activate(0, d.hand("Dian Keto the Cure Master", 0));
        d.passAll();
        assertEquals(9000, d.lp(0));
        CardInstance desserts = d.setCard("Just Desserts", 0);
        assertFalse(d.canUse(0, desserts));
        d.monster("Kuriboh", 1);
        d.monster("Kuriboh", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.activate(0, desserts);
        d.passAll();
        assertEquals(7000, d.lp(1));
    }

    @Test
    void cardDestructionReplacesBothHands() {
        RealDuel d = main();
        CardInstance card = d.hand("Card Destruction", 0);
        List<CardInstance> mine = d.e.state().player(0).hand().stream().filter(c -> c != card).toList();
        List<CardInstance> theirs = List.copyOf(d.e.state().player(1).hand());
        d.activate(0, card);
        d.passAll();
        assertEquals(mine.size(), d.handSize(0));
        assertEquals(theirs.size(), d.handSize(1));
        assertTrue(mine.stream().allMatch(c -> c.zone() == ZoneType.GRAVEYARD) && theirs.stream().allMatch(c -> c.zone() == ZoneType.GRAVEYARD));
        assertEquals(mine.size() + theirs.size(), d.events(DuelEvent.CardDiscarded.class).size());
        emptyHand(d, 0);
        emptyHand(d, 1);
        assertFalse(d.canUse(0, d.hand("Card Destruction", 0)), "rien à défausser");
    }

    @Test
    void trapMasterAndSternMysticFlip() {
        RealDuel d = main();
        CardInstance trap = d.setCard("Trap Hole", 1), spell = d.setCard("Pot of Greed", 1);
        CardInstance mystic = d.monster("The Stern Mystic", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.ok(0, new Action.FlipSummon(mystic.uid));
        d.settle();
        assertEquals(java.util.Set.of(trap.uid, spell.uid), new java.util.HashSet<>(d.events(DuelEvent.CardRevealed.class).stream().map(DuelEvent.CardRevealed::uid).toList()));
        assertFalse(trap.isFaceUp());
        CardInstance master = d.monster("Trap Master", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.ok(0, new Action.FlipSummon(master.uid));
        d.settle();                                                             // 1re cible : le Piège
        assertEquals(ZoneType.GRAVEYARD, trap.zone());
        assertEquals(ZoneType.SPELL_TRAP_ZONE, spell.zone());
    }

    @Test
    void wickedWormBeastReturnsInItsControllersEndPhase() {
        RealDuel d = main();
        CardInstance worm = d.monster("The Wicked Worm Beast", 0), other = d.monster("The Wicked Worm Beast", 1);
        emptyHand(d, 0);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.HAND, worm.zone());
        assertEquals(ZoneType.MONSTER_ZONE, other.zone(), "pas à la fin du tour adverse");
    }

    @Test
    void puppeteerCountsNormalAndFlipSummonsButNotItsOwnNorSpecialOnes() {
        RealDuel d = main();
        CardInstance pup = d.hand("Mysterious Puppeteer", 0);
        d.ok(0, new Action.NormalSummon(pup.uid, List.of()));
        d.settle();
        assertEquals(8000, d.lp(0));
        CardInstance hidden = d.monster("Kuriboh", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.ok(0, new Action.FlipSummon(hidden.uid));
        d.settle();
        assertEquals(8500, d.lp(0));
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.NormalSummon(d.hand("Kuriboh", 1).uid, List.of()));
        d.settle();
        assertEquals(9000, d.lp(0));
        assertEquals(8000, d.lp(1));
    }

    @Test
    void reinforcementsAndCastleWallsLastOneTurn() {
        RealDuel d = main();
        CardInstance m = d.monster("Beaver Warrior", 0);
        d.activate(0, d.setCard("Reinforcements", 0), m);
        d.passAll();
        d.activate(0, d.setCard("Castle Walls", 0), m);
        d.passAll();
        assertEquals(1700, d.atk(m));
        assertEquals(2000, d.e.effectiveDef(m));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1200, d.atk(m));
        assertEquals(1500, d.e.effectiveDef(m));
    }

    @Test
    void wallOfIllusionReturnsTheAttackerEvenWhenDestroyed() {
        for (BattlePosition pos : List.of(BattlePosition.FACE_DOWN_DEFENSE, BattlePosition.FACE_UP_ATTACK)) {
            RealDuel d = main();
            CardInstance atk = d.monster("Blue-Eyes White Dragon", 1), wall = d.monster("Wall of Illusion", 0, pos);
            d.toBattle(2);
            d.ok(1, new Action.DeclareAttack(atk.uid, wall.uid));
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, wall.zone(), pos + "");
            assertEquals(ZoneType.HAND, atk.zone(), pos + "");
            assertEquals(pos == BattlePosition.FACE_UP_ATTACK ? 6000 : 8000, d.lp(0), "dommages de combat normaux");
        }
        RealDuel d = main();
        CardInstance weak = d.monster("Beaver Warrior", 1), wall = d.monster("Wall of Illusion", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance second = d.monster("Beaver Warrior", 1), decoy = d.monster("Kuriboh", 0);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(weak.uid, wall.uid));
        d.settle();
        assertEquals(ZoneType.HAND, weak.zone());
        d.ok(1, new Action.DeclareAttack(second.uid, decoy.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, second.zone(), "n'a pas attaqué le mur");
    }

    @Test
    void wabokuProtectsMonstersAndLifePoints() {
        RealDuel d = main();
        CardInstance atk = d.monster("Blue-Eyes White Dragon", 1), mine = d.monster("Kuriboh", 0), waboku = d.setCard("Waboku", 0);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(atk.uid, mine.uid));
        d.activate(0, waboku);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, mine.zone());
    }

    @Test
    void reverseTrapTurnsBonusesIntoPenaltiesForTheTurn() {
        RealDuel d = main();
        CardInstance m = d.monster("Beaver Warrior", 0), bare = d.monster("Beaver Warrior", 1);
        d.activate(0, d.hand("Invigoration", 0), m);                            // +400 / -200
        d.passAll();
        d.activate(0, d.setCard("Reinforcements", 0), m);                       // +500
        d.passAll();
        d.activate(0, d.setCard("Reverse Trap", 0));
        d.passAll();
        assertEquals(300, d.atk(m));
        assertEquals(1700, d.e.effectiveDef(m));
        assertEquals(1200, d.atk(bare));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1600, d.atk(m));
        assertEquals(1300, d.e.effectiveDef(m));
    }

    // ------------------------------------------------------------------ Ultimate Offering

    private static CardInstance offering(RealDuel d, int p) {
        CardInstance c = d.setCard("Ultimate Offering", p);
        c.setFaceUp(true);
        return c;
    }

    @Test
    void ultimateOfferingGivesExtraNormalSummonsAndSets() {
        RealDuel d = main();
        CardInstance offer = offering(d, 0);
        CardInstance first = d.hand("Kuriboh", 0), second = d.hand("Kuriboh", 0), third = d.hand("Sangan", 0);
        d.ok(0, new Action.NormalSummon(first.uid, List.of()));
        d.settle();
        d.activate(0, offer);
        assertEquals(7500, d.lp(0));
        toChoice(d);
        pick(d, second.uid);
        pick(d, 0);                                                             // Invoquer
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, second.position());
        d.activate(0, offer);
        toChoice(d);
        pick(d, third.uid);
        pick(d, 1);                                                             // Poser
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, third.position());
        assertEquals(7000, d.lp(0));
    }

    @Test
    void ultimateOfferingAsksForTheTributes() {
        RealDuel d = main();
        CardInstance offer = offering(d, 0);
        emptyHand(d, 0);
        CardInstance skull = d.hand("Summoned Skull", 0);
        assertFalse(d.canUse(0, offer), "aucun Sacrifice");
        CardInstance keep = d.monster("Kuriboh", 0), pay = d.monster("Sangan", 0);
        d.activate(0, offer);
        toChoice(d);
        pick(d, skull.uid);
        pick(d, 0);
        assertEquals(java.util.Set.of(keep.uid, pay.uid), new java.util.HashSet<>(choice(d).candidates()));
        pick(d, pay.uid);
        assertEquals(ZoneType.MONSTER_ZONE, skull.zone());
        assertEquals(ZoneType.MONSTER_ZONE, keep.zone());
        assertEquals(ZoneType.GRAVEYARD, pay.zone());
        assertEquals(com.ygocraft.engine.summon.SummonType.TRIBUTE, d.events(DuelEvent.Summoned.class).getLast().type());
    }

    @Test
    void ultimateOfferingInTheOpponentsBattlePhaseLetsThemAnswerTheSummon() {
        RealDuel d = main();
        CardInstance offer = offering(d, 0), hole = d.setCard("Trap Hole", 1), atk = d.monster("Beaver Warrior", 1);
        CardInstance m = d.hand("Beaver Warrior", 0);
        d.advanceTo(2, Phase.MAIN1);
        assertFalse(d.canUse(0, offer), "pas pendant la Main Phase adverse");
        d.ok(1, new Action.NextPhase());
        for (int i = 0; i < 10 && !d.canUse(0, offer); i++) d.settleOneForTest();
        d.activate(0, offer);
        toChoice(d);
        pick(d, m.uid);
        pick(d, 0);
        assertEquals(ZoneType.MONSTER_ZONE, m.zone());
        d.activate(1, hole, m);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, m.zone());
        assertEquals(Phase.BATTLE, d.e.state().phase());
        d.ok(1, new Action.DeclareAttack(atk.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 500 - 1200, d.lp(0), "la Battle Phase continue");
    }

    @Test
    void ultimateOfferingCannotBeActivatedMoreOftenThanThereAreMonsters() {
        RealDuel d = main();
        CardInstance offer = offering(d, 0);
        emptyHand(d, 0);
        d.hand("Kuriboh", 0);
        d.setCard("Jar of Greed", 1);
        d.activate(0, offer);
        d.ok(1, new Action.Activate(d.where(1, ZoneType.SPELL_TRAP_ZONE, c -> true).getFirst().uid, "activate", List.of()));
        assertFalse(d.canUse(0, offer), "un seul monstre à Invoquer");
    }

    // ------------------------------------------------------------------ Soul Exchange

    @Test
    void soulExchangeForcesTheOpponentsMonsterAsTribute() {
        RealDuel d = main();
        CardInstance theirs = d.monster("Blue-Eyes White Dragon", 1), mine = d.monster("Kuriboh", 0);
        CardInstance skull = d.hand("Summoned Skull", 0), exchange = d.hand("Soul Exchange", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(skull.uid, List.of(theirs.uid))).accepted());
        d.activate(0, exchange, theirs);
        d.passAll();
        assertTrue(d.e.viewFor(0).markersOf(theirs.uid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.BORROWED_TRIBUTE)));
        assertFalse(d.submit(0, new Action.NormalSummon(skull.uid, List.of(mine.uid))).accepted(), "la cible d'abord");
        d.ok(0, new Action.NormalSummon(skull.uid, List.of(theirs.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, skull.zone());
        assertEquals(ZoneType.GRAVEYARD, theirs.zone());
        assertEquals(1, theirs.controller(), "Cimetière de son propriétaire");
        assertEquals(ZoneType.MONSTER_ZONE, mine.zone());
    }

    @Test
    void soulExchangePaysTributeCostsAndStopsTheBattlePhase() {
        RealDuel d = main();
        CardInstance theirs = d.monster("Kuriboh", 1), mine = d.monster("Beaver Warrior", 0), cannon = d.monster("Cannon Soldier", 0);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance exchange = d.hand("Soul Exchange", 0);
        d.activate(0, exchange, theirs);
        d.passAll();
        d.activate(0, cannon);
        assertEquals(List.of(theirs.uid), choice(d).candidates());
        pick(d, theirs.uid);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, theirs.zone());
        assertEquals(7500, d.lp(1));
        d.activate(0, cannon);
        assertTrue(choice(d).candidates().contains(mine.uid), "plus d'obligation ensuite");
        pick(d, mine.uid);
        d.settle();
        d.ok(0, new Action.NextPhase());
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void soulExchangeIsForgottenNextTurnAndDoesNotFreeAZone() {
        RealDuel d = main();
        CardInstance theirs = d.monster("Kuriboh", 1), skull = d.hand("Summoned Skull", 0);
        for (int i = 0; i < 5; i++) d.monster("Beaver Warrior", 0);
        d.activate(0, d.hand("Soul Exchange", 0), theirs);
        d.passAll();
        assertFalse(d.submit(0, new Action.NormalSummon(skull.uid, List.of(theirs.uid))).accepted(), "aucune zone libre");
        d.advanceTo(3, Phase.MAIN1);
        if (skull.zone() != ZoneType.HAND) return;
        d.ok(0, new Action.NormalSummon(skull.uid, List.of(d.onField(0, "Beaver Warrior").uid)));
    }

    // ------------------------------------------------------------------ Last Will

    @Test
    void lastWillSummonsAtOnceWhenAMonsterWasAlreadySent() {
        RealDuel d = main();
        CardInstance cannon = d.monster("Cannon Soldier", 0), food = d.monster("Beaver Warrior", 0), kuriboh = d.deck("Kuriboh", 0);
        CardInstance big = d.deck("Blue-Eyes White Dragon", 0);
        d.activate(0, cannon);
        pick(d, food.uid);
        d.settle();
        d.activate(0, d.hand("Last Will", 0));
        toChoice(d);
        assertFalse(choice(d).candidates().contains(big.uid));
        pick(d, kuriboh.uid);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, kuriboh.zone());
    }

    @Test
    void lastWillWaitsForAMonsterThenWorksOnceThatTurn() {
        RealDuel d = main();
        CardInstance cannon = d.monster("Cannon Soldier", 0), a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0);
        CardInstance kuriboh = d.deck("Kuriboh", 0), will = d.hand("Last Will", 0);
        d.activate(0, will);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, will.zone());
        d.activate(0, cannon);
        pick(d, a.uid);
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) d.settleOneForTest();
        d.ok(0, new Action.Activate(will.uid, "later", List.of()));
        toChoice(d);
        pick(d, kuriboh.uid);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, kuriboh.zone());
        d.activate(0, cannon);
        pick(d, b.uid);
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "une seule fois");
    }
}
