package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

/** Août à novembre 2007 (SJCS B, CT04, JUMP, TAEV SE, GX04, PT03, SDRL) : un test par carte nouvelle. */
class SpecialBatchLot03Test {
    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static void pick(RealDuel d, CardInstance... c) {
        var x = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        d.ok(x.player(), new Action.Select(Arrays.stream(c).map(m -> m.uid).toList()));
    }

    /** Invocation Normale au tour 3 avec 3 Sacrifices. */
    private static CardInstance god(RealDuel d, String name) {
        d.advanceTo(3, Phase.MAIN1);
        CardInstance g = d.hand(name, 0);
        List<Integer> t = List.of(d.monster("Beaver Warrior", 0).uid, d.monster("Beaver Warrior", 0).uid, d.monster("Beaver Warrior", 0).uid);
        d.ok(0, new Action.NormalSummon(g.uid, t));
        d.settle();
        return d.e.state().card(g.uid);
    }

    private static void procedure(RealDuel d, CardInstance c, CardInstance... mats) {
        d.ok(0, new Action.ProcedureSummon(c.uid, Arrays.stream(mats).map(m -> m.uid).toList(), 0));
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(s.candidates().subList(0, 1)));
        d.settle();
    }

    @Test
    void goldSarcophagusGivesTheCardAtTheSecondStandby() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance wanted = d.deck("Dark Hole", 0), box = d.hand("Gold Sarcophagus", 0);
        d.activate(0, box);
        d.passAll();
        pick(d, wanted);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, wanted));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, wanted), "1re Standby Phase seulement");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, wanted));
    }

    @Test
    void plasmaNegatesAndAbsorbs() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance plasma = d.hand("Destiny HERO - Plasma", 0);
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0), c = d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster("Summoned Skull", 1), jinzo = d.monster("Jinzo", 1);
        CardInstance tornado = d.setCard("Dust Tornado", 0);
        d.setCard("Sakuretsu Armor", 1);
        assertFalse(d.canUse(0, tornado), "Jinzo");
        procedure(d, plasma, a, b, c);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, plasma));
        assertTrue(d.canUse(0, tornado), "Jinzo annulé par Plasma");
        d.activate(0, d.e.state().card(plasma.uid), foe);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, foe));
        assertEquals(1900 + 2500 / 2, d.atk(plasma));
    }

    @Test
    void eraserCountsOpponentCardsAndErasesTheField() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance trap = d.setCard("Sakuretsu Armor", 1), foe = d.monster("Beaver Warrior", 1);
        CardInstance eraser = god(d, "The Wicked Eraser");
        assertEquals(2000, d.atk(eraser));
        d.activate(0, d.e.state().card(eraser.uid), "suicide");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, eraser));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void wickedGodsNeedThreeTributes() {
        RealDuel d = SpecialBatchATest.main();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance g = d.hand("The Wicked Eraser", 0);
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(g.uid, List.of(a.uid, b.uid))).accepted());
        CardInstance c = d.monster("Beaver Warrior", 0);
        d.ok(0, new Action.SetMonster(g.uid, List.of(a.uid, b.uid, c.uid)));
    }

    @Test
    void avatarIsAlwaysOneHundredAboveAndSilencesTwoTurns() {
        RealDuel d = SpecialBatchATest.main();
        d.monster("Summoned Skull", 1);
        CardInstance trap = d.setCard("Sakuretsu Armor", 1);
        CardInstance avatar = god(d, "The Wicked Avatar");
        assertEquals(2600, d.atk(avatar));
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(avatar.uid, d.onField(1, "Summoned Skull").uid));
        assertFalse(d.canUse(1, trap), "Piège bloqué");
        d.settle();
        d.advanceTo(6, Phase.MAIN1);
        CardInstance spell = d.hand("Dark Hole", 1);
        assertFalse(d.canUse(1, spell), "2e tour adverse");
        d.advanceTo(8, Phase.MAIN1);
        assertTrue(d.canUse(1, spell));
    }

    @Test
    void gerniaReturnsAfterAnOpponentEffectDestroysIt() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance gernia = d.monster("Gernia", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance hole = d.hand("Raigeki", 1);
        d.activate(1, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gernia));
        d.advanceTo(3, Phase.MAIN1);
        assertNotNull(d.onField(0, "Gernia"));
    }

    @Test
    void desGardiusNeedsATikiAndEquipsTheMask() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance gardius = d.hand("Masked Beast Des Gardius", 0), mask = d.deck("The Mask of Remnants", 0);
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0), tiki = d.monster("Grand Tiki Elder", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        assertFalse(d.submit(0, new Action.ProcedureSummon(gardius.uid, List.of(a.uid, b.uid), 0)).accepted());
        procedure(d, gardius, a, tiki);
        CardInstance doom = d.hand("Tribute to the Doomed", 0), fuel = d.hand("Beaver Warrior", 0);
        d.activate(0, doom, d.e.state().card(gardius.uid));
        pick(d, fuel);
        d.passAll();
        PgdBatchDTest.fire(d, d.e.state().card(gardius.uid), "mask");
        d.passAll();
        pick(d, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gardius));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mask));
        assertEquals(0, d.e.state().card(foe.uid).controller(), "contrôle changé");
    }

    @Test
    void maskOfRemnantsGoesBackToTheDeck() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance mask = d.hand("The Mask of Remnants", 0);
        d.activate(0, mask);
        d.settle();
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals("The Mask of Remnants")));
    }

    @Test
    void madReloaderExchangesTwoCards() {
        RealDuel d = SpecialBatchATest.main();
        d.advanceTo(2, Phase.MAIN1);
        d.monster("Mad Reloader", 0, BattlePosition.FACE_UP_ATTACK);
        CardInstance attacker = d.monster("Beaver Warrior", 1);
        d.hand("Dark Hole", 0);
        d.hand("Dark Hole", 0);
        int size = d.handSize(0);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(attacker.uid, d.onField(0, "Mad Reloader").uid));
        d.settle();
        assertEquals(size, d.handSize(0));
        assertEquals(3, d.graveSize(0), "2 envoyées + Reloader");
    }

    @Test
    void darkBribeNegatesAndLetsThemDraw() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance bribe = d.setCard("Dark Bribe", 0), foe = d.monster("Beaver Warrior", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance hole = d.hand("Raigeki", 1);
        int size = d.handSize(1);
        d.activate(1, hole);
        d.untilOffered(0, bribe);
        d.activate(0, bribe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
        assertEquals(size, d.handSize(1), "-1 Raigeki, +1 pioche");
    }

    @Test
    void chaosBurstDestroysTheAttackerAndBurns() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance burst = d.setCard("Chaos Burst", 0), fuel = d.monster("Beaver Warrior", 0);
        CardInstance attacker = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        int lp = d.lp(1);
        d.ok(1, new Action.DeclareAttack(attacker.uid, fuel.uid));
        d.activate(0, burst, attacker);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, attacker));
        assertEquals(lp - 1000, d.lp(1));
    }

    @Test
    void felgrandOnlyRevivesAfterLeavingTheFieldAndGrows() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance fromHand = d.grave("Felgrand Dragon", 0), reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.canUse(0, reborn), "jamais sur le Terrain");
        CardInstance felgrand = d.monster("Felgrand Dragon", 0);
        d.grave("Summoned Skull", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        d.activate(0, reborn, d.e.state().card(felgrand.uid));
        d.passAll();
        d.settle();
        assertNotNull(d.onField(0, "Felgrand Dragon"));
        assertTrue(d.atk(felgrand) > 2800, "Niveau x 200");
        assertEquals(ZoneType.GRAVEYARD, zone(d, fromHand));
    }

    @Test
    void darkblazeDoublesAndBurns() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance blaze = d.grave("Darkblaze Dragon", 0), reborn = d.hand("Monster Reborn", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, reborn, blaze);
        d.settle();
        assertEquals(2400, d.atk(blaze));
        CardInstance food = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        int lp = d.lp(1);
        d.ok(0, new Action.DeclareAttack(blaze.uid, food.uid));
        d.settle();
        assertEquals(lp - (2400 - 1200) - 1200, d.lp(1));
    }

    @Test
    void heraldRecallsAHighLevelMonster() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance herald = d.monster("Herald of Creation", 0), skull = d.grave("Felgrand Dragon", 0), fuel = d.hand("Beaver Warrior", 0);
        d.activate(0, herald, skull);
        pick(d, fuel);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, skull));
    }

    @Test
    void decoyDragonCallsABigDragonToTakeTheHit() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance decoy = d.monster("Decoy Dragon", 0), big = d.grave("Red-Eyes Black Dragon", 0);
        CardInstance attacker = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(attacker.uid, decoy.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, decoy));
        assertEquals(ZoneType.GRAVEYARD, zone(d, big), "a pris le coup à sa place");
    }

    @Test
    void tradeInDiscardsALevelEightAndDrawsTwo() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance trade = d.hand("Trade-In", 0), big = d.hand("Felgrand Dragon", 0);
        d.deck("Beaver Warrior", 0);
        d.deck("Beaver Warrior", 0);
        int size = d.handSize(0);
        d.activate(0, trade);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, big);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, big));
        assertEquals(size, d.handSize(0));
    }

    @Test
    void foolishBurialSendsAMonsterFromTheDeck() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance burial = d.hand("Foolish Burial", 0), target = d.deck("Summoned Skull", 0);
        d.activate(0, burial);
        d.passAll();
        pick(d, target);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
    }

    @Test
    void malevolentCatastropheWipesSpellsAndTraps() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance trap = d.setCard("Malevolent Catastrophe", 0), mine = d.setCard("Sakuretsu Armor", 0);
        CardInstance theirs = d.setCard("Sakuretsu Armor", 1), wall = d.monster("Summoned Skull", 0);
        CardInstance attacker = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(attacker.uid, wall.uid));
        d.activate(0, trap);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wall));
    }

    @Test
    void fuzzOfTheBatch() {
        String[] cards = {"Gold Sarcophagus", "Destiny HERO - Plasma", "The Wicked Eraser", "The Wicked Avatar", "Gernia",
                "Masked Beast Des Gardius", "The Mask of Remnants", "Grand Tiki Elder", "Mad Reloader", "Dark Bribe", "Chaos Burst",
                "Felgrand Dragon", "Darkblaze Dragon", "Herald of Creation", "Decoy Dragon", "Trade-In", "Foolish Burial",
                "Malevolent Catastrophe", "Monster Reborn", "Dark Hole", "Beaver Warrior", "Beaver Warrior", "Beaver Warrior"};
        FocusFuzzTest.run(120, 2_007_003, (SplittableRandom rng) -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.List.of());
        });
    }
}
