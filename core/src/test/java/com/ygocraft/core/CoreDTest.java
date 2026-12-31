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

/** Clash of Rebellions, lot D. */
class CoreDTest {

    private static int lp(RealDuel d, int p) { return d.e.state().player(p).lifePoints(); }

    private static void answer(RealDuel d, CardInstance... cards) {
        var q = untilQuestion(d);
        d.ok(q.player(), new Action.Select(java.util.Arrays.stream(cards).map(x -> x.uid).toList()));
    }

    // ------------------------------------------------------------------ Return of the Red-Eyes

    @Test
    void returnSummonsNormalMonsterWhileControllingRedEyes() {
        RealDuel d = turn(3);
        CardInstance armor = field(d, "Return of the Red-Eyes", 0);
        CardInstance skull = d.grave("Summoned Skull", 0);
        CardInstance effect = d.grave("Red-Eyes Wyvern", 0);
        CardInstance gemini = d.grave("Red-Eyes Black Flare Dragon", 0);
        assertTrue(d.offer(0, armor).isEmpty(), "aucun « Red-Eyes » contrôlé");
        d.monster("Black Dragon's Chick", 0);
        assertTrue(d.offer(0, armor).isEmpty(), "B. Chick ne compte pas");
        d.monster("Red-Eyes Wyvern", 0);
        var a = d.offer(0, armor, "armor_normal").orElseThrow();
        assertTrue(a.targetCandidates().containsAll(List.of(skull.uid, gemini.uid)), "Monstre Normal, Gemini au Cimetière compris");
        assertFalse(a.targetCandidates().contains(effect.uid));
        d.activate(0, armor, "armor_normal", gemini);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gemini));
        assertTrue(d.offer(0, armor, "armor_normal").isEmpty(), "une fois par tour");
    }

    @Test
    void returnDestroyedByOpponentRevivesRedEyes() {
        RealDuel d = turn(4);
        CardInstance armor = field(d, "Return of the Red-Eyes", 0);
        CardInstance wyvern = d.grave("Red-Eyes Wyvern", 0);
        d.grave("Black Dragon's Chick", 0);
        CardInstance typhoon = d.hand("Mystical Space Typhoon", 1);
        d.activate(1, typhoon, armor);
        d.passAll();
        d.toTrigger(armor);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertTrue(t.optional());
        assertEquals(List.of(wyvern.uid), t.trigger().targetCandidates());
        d.ok(0, new Action.Activate(armor.uid, t.trigger().effectKey(), List.of(wyvern.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wyvern));
    }

    // ------------------------------------------------------------------ Gemini

    @Test
    void flareBurnsOnlyOnceSummonedAgainAndAfterBattle() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance flare = d.monster("Red-Eyes Black Flare Dragon", 0);
        attack(d, flare, null);
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(8000 - 2400, lp(d, 1), "Gemini non ré-Invoqué : pas d'effet");
        d.advanceTo(5, Phase.MAIN1);
        normal(d, 0, flare);
        attack(d, flare, null);
        d.passAll();
        d.ok(0, new Action.NextPhase());
        d.toTrigger(flare);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertTrue(t.optional());
        d.ok(0, new Action.Activate(flare.uid, t.trigger().effectKey(), List.of()));
        d.settle();
        assertEquals(8000 - 3 * 2400, lp(d, 1));
    }

    @Test
    void lightningDestroysWeakerDefenseOnlyWhenSummonedAgain() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance fiend = d.monster("Red-Eyes Archfiend of Lightning", 0);
        CardInstance weak = d.monster("Beaver Warrior", 1);                 // DEF 1500
        CardInstance strong = d.monster("Big Shield Gardna", 1, DEF);        // DEF 2600
        CardInstance hidden = d.monster("Beaver Warrior", 1, DOWN);
        assertTrue(d.offer(0, fiend).isEmpty(), "Monstre Normal : pas d'effet");
        normal(d, 0, fiend);
        d.passAll();
        d.activate(0, fiend);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, weak));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, strong));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hidden), "face verso épargné");
        assertTrue(d.offer(0, fiend).isEmpty(), "une fois par tour");
    }

    @Test
    void flareNeedsABattleInTheCurrentBattlePhase() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance flare = d.monster("Red-Eyes Black Flare Dragon", 0);
        normal(d, 0, flare);
        d.passAll();
        CardInstance report = d.setCard("An Unfortunate Report", 1);                     // 2e Battle Phase accordée au joueur 0
        d.activate(0, d.hand("Pot of Greed", 0));
        d.windowFor(1);
        d.activate(1, report);
        d.settle();
        attack(d, flare, null);
        d.passAll();
        d.ok(0, new Action.NextPhase());
        d.toTrigger(flare);
        d.ok(0, new Action.Pass());                                        // refusé dans la 1re Battle Phase
        for (int i = 0; i < 20 && d.e.state().phase() != Phase.MAIN2; i++) {
            assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "pas de combat dans la 2e Battle Phase");
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(0, new Action.NextPhase());
            else d.settleOneForTest();
        }
        assertEquals(8000 - 2400, lp(d, 1));
    }

    // ------------------------------------------------------------------ The Black Stone of Legend

    @Test
    void stoneSummonsFromDeckOrReturnsOnlyOneEffectPerTurn() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance stone = d.monster("The Black Stone of Legend", 0);
        CardInstance wyvern = d.deck("Red-Eyes Wyvern", 0);
        CardInstance metal = d.deck("Red-Eyes Darkness Metal Dragon", 0);   // Niveau 10
        CardInstance chick = d.deck("Black Dragon's Chick", 0);
        d.activate(0, stone, "stone#tribute");
        var q = untilQuestion(d);
        assertTrue(q.candidates().contains(wyvern.uid));
        assertFalse(q.candidates().contains(metal.uid) || q.candidates().contains(chick.uid));
        d.ok(0, new Action.Select(List.of(wyvern.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wyvern));
        assertTrue(d.offer(0, stone).isEmpty(), "1 seul effet « Black Stone » par tour");
        CardInstance dead = d.grave("Red-Eyes Black Dragon", 0);
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, stone, "grave_stone#grave", dead);
        d.settle();
        assertNull(d.e.state().card(dead.uid), "partie dans le Deck (nouvelle instance)");
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data == dead.data));
        assertEquals(ZoneType.HAND, zone(d, stone));
    }

    // ------------------------------------------------------------------ Black Metal Dragon

    @Test
    void metalEquipsFromHandThenSearchesWhenSent() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance metal = d.hand("Black Metal Dragon", 0);
        CardInstance dragon = d.monster("Red-Eyes Black Dragon", 0);
        CardInstance other = d.monster("Summoned Skull", 0);
        var a = d.offer(0, metal, "metal_hand").orElseThrow();
        assertEquals(List.of(dragon.uid), a.targetCandidates());
        d.activate(0, metal, "metal_hand", dragon);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, metal));
        assertEquals(2400 + 600, d.e.effectiveAtk(now(d, dragon)));
        CardInstance found = d.deck("Red-Eyes Burn", 0);
        CardInstance typhoon = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, typhoon, metal);
        d.passAll();
        d.toTrigger(metal);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(metal.uid, t.trigger().effectKey(), List.of()));
        answer(d, found);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, found));
    }

    @Test
    void metalEquipsFromFieldAndNotToItself() {
        RealDuel d = turn(3);
        CardInstance metal = d.monster("Black Metal Dragon", 0);
        assertTrue(d.offer(0, metal).isEmpty(), "il faut un autre « Red-Eyes »");
        CardInstance chick = d.monster("Black Dragon's Chick", 0);
        d.activate(0, metal, "metal_field", chick);
        d.settle();
        assertEquals(chick.uid, now(d, metal).equippedToUid());
        assertEquals(800 + 600, d.e.effectiveAtk(now(d, chick)));
    }

    // ------------------------------------------------------------------ Archfiend Black Skull Dragon + Red-Eyes Fusion

    @Test
    void redEyesFusionUsesDeckRenamesAndLocksSummons() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance fusionSpell = d.hand("Red-Eyes Fusion", 0);
        CardInstance fusion = extra(d, "Archfiend Black Skull Dragon", 0);
        assertTrue(d.offer(0, fusionSpell).isEmpty(), "aucun matériel");
        CardInstance skull = d.deck("Summoned Skull", 0);
        CardInstance dragon = d.deck("Red-Eyes Black Dragon", 0);
        CardInstance beast = d.hand("Beaver Warrior", 0);
        d.activate(0, fusionSpell);
        answer(d, fusion);
        var q = untilQuestion(d);
        assertFalse(q.candidates().contains(beast.uid));
        d.ok(0, new Action.Select(List.of(skull.uid, dragon.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fusion));
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
        assertEquals("Red-Eyes Black Dragon", com.ygocraft.engine.effect.Filters.nameOf(now(d, fusion)));
        assertFalse(tryNormal(d, 0, beast), "plus d'Invocation ce tour");
    }

    @Test
    void redEyesFusionImpossibleAfterASummonAndSummonsBlackSkull() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance spell = d.hand("Red-Eyes Fusion", 0);
        extra(d, "Black Skull Dragon", 0);
        d.hand("Summoned Skull", 0);
        d.hand("Red-Eyes Black Dragon", 0);
        assertTrue(d.canUse(0, spell), "Black Skull Dragon liste « Red-Eyes »");
        normal(d, 0, d.hand("Beaver Warrior", 0));
        d.passAll();
        assertTrue(d.offer(0, spell).isEmpty());
    }

    @Test
    void geminiInDeckIsNotANormalMaterial() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance spell = d.hand("Red-Eyes Fusion", 0);
        extra(d, "Archfiend Black Skull Dragon", 0);
        d.deck("Summoned Skull", 0);
        d.deck("Red-Eyes Black Flare Dragon", 0);
        assertTrue(d.offer(0, spell).isEmpty(), "dans le Deck, un Gemini est un Monstre à Effet");
        d.monster("Red-Eyes Black Flare Dragon", 0);
        assertTrue(d.canUse(0, spell), "sur le Terrain, il est Normal");
    }

    private static CardInstance blackSkull(RealDuel d) {
        CardInstance f = d.summonedMonster("Archfiend Black Skull Dragon", 0);
        return f;
    }

    @Test
    void blackSkullMutesOpponentWhileBattling() {
        RealDuel d = turn(3);
        CardInstance skull = blackSkull(d);
        CardInstance trap = d.setCard("Waboku", 1);
        attack(d, skull, null);
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(1, trap), "l'adversaire ne peut rien activer");
            d.ok(w.player(), new Action.Pass());
        }
        assertEquals(8000 - 3200, lp(d, 1));
        assertTrue(d.canUse(1, trap) || d.decision() instanceof PendingDecision.OpenGameState);
    }

    @Test
    void blackSkullBurnsFromGraveyardAfterBattleOnlyIfFusionSummoned() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance spell = d.hand("Red-Eyes Fusion", 0);
        CardInstance fusion = extra(d, "Archfiend Black Skull Dragon", 0);
        CardInstance skull = d.hand("Summoned Skull", 0);
        CardInstance dragon = d.hand("Red-Eyes Black Dragon", 0);
        d.activate(0, spell);
        answer(d, fusion);
        answer(d, skull, dragon);
        d.settle();
        CardInstance dead = d.grave("Red-Eyes Black Dragon", 0);
        attack(d, fusion, null);
        d.passAll();
        d.ok(0, new Action.NextPhase());
        d.toTrigger(fusion);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertTrue(t.optional());
        assertTrue(t.trigger().targetCandidates().contains(dead.uid));
        d.ok(0, new Action.Activate(fusion.uid, t.trigger().effectKey(), List.of(dead.uid)));
        d.settle();
        assertEquals(8000 - 3200 - 2400, lp(d, 1));
        assertNull(d.e.state().card(dead.uid), "partie dans le Deck (nouvelle instance)");
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data == dead.data));
    }

    // ------------------------------------------------------------------ Red-Eyes Flare Metal Dragon

    @Test
    void flareMetalTaxesShieldsAndRevives() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance xyz = extra(d, "Red-Eyes Flare Metal Dragon", 0);
        CardInstance a = d.monster("Red-Eyes Black Dragon", 0);
        CardInstance b = d.monster("Red-Eyes Black Flare Dragon", 0);
        procedure(d, 0, xyz, a, b);
        d.settle();
        assertEquals(2, now(d, xyz).overlayUnits().size());
        CardInstance pot = d.hand("Pot of Greed", 1);
        d.advanceTo(4, Phase.MAIN1);
        int before = lp(d, 1);
        d.activate(1, pot);
        d.settle();
        assertEquals(before - 500, lp(d, 1), "500 après la résolution");
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, xyz), "indestructible par effet tant qu'il a des Matériels");
        CardInstance dead = d.grave("Red-Eyes Black Dragon", 0);
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, xyz, "flare_call", dead);
        answerDetach(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
    }

    @Test
    void flareMetalDoesNotTaxANegatedActivation() {
        RealDuel d = turn(3);
        CardInstance xyz = extra(d, "Red-Eyes Flare Metal Dragon", 0);
        procedure(d, 0, xyz, d.monster("Red-Eyes Black Dragon", 0), d.monster("Red-Eyes Black Flare Dragon", 0));
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        CardInstance jammer = d.setCard("Magic Jammer", 0);
        d.hand("Beaver Warrior", 0);
        CardInstance pot = d.hand("Pot of Greed", 1);
        d.activate(1, pot);
        d.windowFor(0);
        d.activate(0, jammer);
        d.settle();
        assertEquals(8000, lp(d, 1), "activation annulée : pas de 500");
    }

    private static void answerDetach(RealDuel d) {
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(s.candidates().subList(0, 1)));
    }

    // ------------------------------------------------------------------ Magies et Pièges

    @Test
    void redStoneSendsDrawsAndMillsOptionally() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance stone = d.hand("Cards of the Red Stone", 0);
        CardInstance inHand = d.hand("Red-Eyes Black Dragon", 0);
        CardInstance inDeck = d.deck("Red-Eyes Black Flare Dragon", 0);
        int handBefore = d.e.state().player(0).hand().size();
        d.activate(0, stone);
        answer(d, inHand);
        answer(d, inDeck);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, inHand));
        assertEquals(ZoneType.GRAVEYARD, zone(d, inDeck));
        assertEquals(handBefore, d.e.state().player(0).hand().size());
        CardInstance second = d.hand("Cards of the Red Stone", 0);
        d.hand("Red-Eyes Black Dragon", 0);
        assertTrue(d.offer(0, second).isEmpty(), "1 par tour");
    }

    @Test
    void secretBlastCountsOpponentCardsAndRevenges() {
        RealDuel d = turn(3);
        CardInstance blast = d.setCard("Secret Blast", 0);
        d.monster("Beaver Warrior", 1);
        d.setCard("Waboku", 1);
        d.activate(0, blast);
        d.settle();
        assertEquals(8000 - 600, lp(d, 1));

        RealDuel d2 = turn(4);
        CardInstance b2 = d2.setCard("Secret Blast", 0);
        CardInstance typhoon = d2.hand("Mystical Space Typhoon", 1);
        d2.activate(1, typhoon, b2);
        d2.settle();
        assertEquals(8000 - 1000, lp(d2, 1));
    }

    @Test
    void extraBuckCountsAndDraws() {
        RealDuel d = turn(3);
        CardInstance buck = field(d, "Extra Buck", 0);
        for (int i = 0; i < 3; i++) {
            assertTrue(d.offer(0, buck).isEmpty(), "pas encore 3 compteurs");
            CardInstance f = d.summonedMonster("Black Skull Dragon", 0);
            CardInstance back = d.setCard("Compulsory Evacuation Device", 0);
            d.activate(0, back, f);
            d.settle();
            assertEquals(ZoneType.EXTRA_DECK, zone(d, f));
        }
        int hand = d.e.state().player(0).hand().size();
        d.activate(0, buck, "buck_draw");
        d.settle();
        assertEquals(hand + 2, d.e.state().player(0).hand().size());
        assertEquals(ZoneType.GRAVEYARD, zone(d, buck));
    }

    @Test
    void sideEffectsOpponentChoosesAndYouGain() {
        RealDuel d = turn(3);
        CardInstance side = d.setCard("Side Effects?", 0);
        int hand = d.e.state().player(1).hand().size();
        d.activate(0, side);
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(1, q.player(), "c'est l'adversaire qui choisit");
        d.ok(1, new Action.Select(List.of(2)));
        d.settle();
        assertEquals(hand + 3, d.e.state().player(1).hand().size());
        assertEquals(8000 + 6000, lp(d, 0));
    }
}
