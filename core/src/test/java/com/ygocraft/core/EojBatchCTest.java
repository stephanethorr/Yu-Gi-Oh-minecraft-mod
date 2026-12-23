package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.EojBatchATest.settleChoosing;
import static com.ygocraft.core.EojBatchBTest.grave;
import static com.ygocraft.core.SoiBatchATest.attack;
import static com.ygocraft.core.SoiBatchATest.dfn;
import static com.ygocraft.core.SoiBatchATest.zone;
import static org.junit.jupiter.api.Assertions.*;

/** EOJ, lot C : cartes à mécanique propre. */
class EojBatchCTest {

    /** Règle le duel jusqu'à cette question puis choisit cette option. */
    private static void choose(RealDuel d, String option) {
        for (int i = 0; i < 40; i++) {
            if (d.decision() instanceof PendingDecision.SelectCards s && s.optionKeys().contains(option)) {
                d.ok(s.player(), new Action.Select(List.of(s.optionKeys().indexOf(option))));
                return;
            }
            d.settleOneForTest();
        }
        fail("jamais demandé : " + option);
    }

    // ------------------------------------------------------------------ Clock Tower Prison, Dreadmaster

    @Test
    void clockTowerPrisonCountsThenProtectsThenFreesDreadmaster() {
        RealDuel d = new RealDuel();
        CardInstance prison = d.hand("Clock Tower Prison", 0), dread = d.deck("Destiny HERO - Dreadmaster", 0);
        CardInstance other = d.monster("Beaver Warrior", 0), lord = d.grave("Destiny HERO - Doom Lord", 0), dude = d.grave("Destiny HERO - Diamond Dude", 0);
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1), mst = d.hand("Mystical Space Typhoon", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, prison);
        d.settle();
        d.toBattle(6);                                                     // 3 compteurs (tours 2, 4, 6)
        attack(d, 1, gaia, other);
        d.settle();
        assertEquals(8000 - 1100, d.lp(0));
        d.toBattle(8);
        attack(d, 1, gaia, null);
        d.settle();
        assertEquals(8000 - 1100, d.lp(0), "4 compteurs : plus de dommages de combat");
        d.advanceTo(8, Phase.MAIN2);
        CardInstance beaver = d.monster("Beaver Warrior", 0), hidden = d.monster("Destiny HERO - Doom Lord", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.activate(1, mst, prison);
        settleChoosing(d, dread, lord, dude);
        grave(d, prison, beaver, hidden);
        for (CardInstance c : List.of(dread, lord, dude)) assertEquals(ZoneType.MONSTER_ZONE, zone(d, c), c.data.name());
        assertEquals(600 + 1400, d.atk(dread));
        assertEquals(600 + 1400, dfn(d, dread));
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lord), "protégé ce tour-ci");
        grave(d, gaia);
    }

    @Test
    void clockTowerPrisonWithFewCountersFreesNobody() {
        RealDuel d = new RealDuel();
        CardInstance prison = d.hand("Clock Tower Prison", 0), dread = d.deck("Destiny HERO - Dreadmaster", 0), mst = d.hand("Mystical Space Typhoon", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, prison);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, mst, prison);
        d.settle();
        grave(d, prison);
        assertEquals(ZoneType.DECK, zone(d, dread));
    }

    @Test
    void dreadmasterRevivedOtherwiseOnlyProtectsForTheTurn() {
        RealDuel d = new RealDuel();
        CardInstance dread = d.grave("Destiny HERO - Dreadmaster", 1), reborn = d.hand("Monster Reborn", 1), beaver = d.monster("Beaver Warrior", 1);
        CardInstance dude = d.monster("Destiny HERO - Diamond Dude", 1), gaia = d.monster("Gaia The Fierce Knight", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, reborn, dread);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beaver));
        assertEquals(1400, d.atk(dread));
        d.toBattle(2);
        attack(d, 1, dude, gaia);
        d.settle();
        assertEquals(8000, d.lp(1));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dude));
        d.toBattle(3);
        attack(d, 0, gaia, dude);
        d.settle();
        grave(d, dude);
        assertEquals(8000 - 900, d.lp(1));
    }

    // ------------------------------------------------------------------ Destiny HERO

    @Test
    void doomLordBanishesUntilTheSecondStandbyPhase() {
        RealDuel d = new RealDuel();
        CardInstance lord = d.monster("Destiny HERO - Doom Lord", 1), foe = d.monster("Gaia The Fierce Knight", 0, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, lord, foe);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(lord.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        d.advanceTo(6, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
        assertEquals(0, d.e.state().card(foe.uid).controller());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, d.e.state().card(foe.uid).position());
    }

    @Test
    void doomLordHidesABanishedFaceDownMonsterAndNeedsAttackPosition() {
        RealDuel d = new RealDuel();
        CardInstance lord = d.monster("Destiny HERO - Doom Lord", 0), foe = d.monster("Gaia The Fierce Knight", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance def = d.monster("Destiny HERO - Doom Lord", 0, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, def));
        d.activate(0, lord, foe);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        assertTrue(d.e.viewFor(0).cards().stream().noneMatch(c -> c.uid() == foe.uid && !c.hidden()));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, d.e.state().card(foe.uid).position());
    }

    @Test
    void captainTenaciousRevivesOnlyWhatFellInBattleSinceTheLastStandby() {
        RealDuel d = new RealDuel();
        CardInstance cap = d.monster("Destiny HERO - Captain Tenacious", 0), lord = d.monster("Destiny HERO - Doom Lord", 0);
        CardInstance old = d.grave("Destiny HERO - Doom Lord", 0), gaia = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(2);
        attack(d, 1, gaia, lord);
        d.settle();
        grave(d, lord);
        d.toTrigger(cap);
        PendingDecision.PlaceTrigger t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(List.of(lord.uid), t.trigger().targetCandidates(), "pas " + old);
        d.ok(0, new Action.Activate(cap.uid, "tenacious", List.of(lord.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lord));
        assertEquals(3, d.e.state().turnNumber());
    }

    @Test
    void captainTenaciousForgetsAfterItsStandbyPhase() {
        RealDuel d = new RealDuel();
        CardInstance cap = d.monster("Destiny HERO - Captain Tenacious", 0), lord = d.monster("Destiny HERO - Doom Lord", 0), gaia = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(2);
        attack(d, 1, gaia, lord);
        d.settle();
        d.advanceTo(5, Phase.MAIN1);                                       // refusé au tour 3, plus proposé au tour 5
        grave(d, lord);
        assertEquals(0, d.e.state().chain().links().size());
        assertTrue(cap.isFaceUp());
    }

    @Test
    void diamondDudeUsesTheSpellFromTheGraveyardNextTurnWithoutItsCost() {
        RealDuel d = new RealDuel();
        CardInstance dude = d.monster("Destiny HERO - Diamond Dude", 0), doomed = d.deck("Tribute to the Doomed", 0), foe = d.monster("Gaia The Fierce Knight", 1);
        d.advanceTo(1, Phase.MAIN1);
        AstBatchKTest.top(d, 0, doomed);
        d.activate(0, dude);
        d.settle();
        grave(d, doomed);
        assertFalse(d.canUse(0, dude));
        assertFalse(d.canUse(0, doomed), "pas ce tour-ci");
        d.advanceTo(2, Phase.MAIN1);
        assertFalse(d.canUse(0, doomed) || d.canUse(1, doomed));
        d.e.state().moveCard(dude, ZoneType.GRAVEYARD, 0, -1);              // même sans Diamond Dude
        d.advanceTo(3, Phase.MAIN1);
        int hand = d.handSize(0);
        d.activate(0, doomed, foe);
        d.settle();
        grave(d, foe, doomed);
        assertEquals(hand, d.handSize(0), "coût non payé");
        assertFalse(d.canUse(0, doomed));
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.canUse(0, doomed));
    }

    @Test
    void diamondDudePutsOtherCardsOnTheBottom() {
        RealDuel d = new RealDuel();
        CardInstance dude = d.monster("Destiny HERO - Diamond Dude", 0), mst = d.deck("Mystical Space Typhoon", 0);
        d.advanceTo(1, Phase.MAIN1);
        AstBatchKTest.top(d, 0, mst);
        d.activate(0, dude);
        d.settle();
        assertEquals("Mystical Space Typhoon", d.e.state().player(0).deck().getLast().data.name());
    }

    // ------------------------------------------------------------------ Fées et Contre-Pièges

    /** Le joueur 1 active Raigeki Break, le joueur 0 l'annule avec Seven Tools of the Bandit. */
    private static void counter(RealDuel d, CardInstance target) {
        CardInstance tools = d.setCard("Seven Tools of the Bandit", 0), rb = d.setCard("Raigeki Break", 1);
        d.hand("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, rb, target);
        d.untilOffered(0, tools);
        d.activate(0, tools);
    }

    @Test
    void layardAddsTwoBanishedFairies() {
        RealDuel d = new RealDuel();
        CardInstance layard = d.monster("Layard the Liberator", 0);
        CardInstance[] f = new CardInstance[3];
        for (int i = 0; i < 3; i++) d.e.state().moveCard(f[i] = d.hand("Royal Knight", 0), ZoneType.BANISHED, 0, -1);
        counter(d, layard);
        settleChoosing(d, f[1], f[2]);
        assertEquals(ZoneType.BANISHED, zone(d, f[0]));
        assertEquals(ZoneType.HAND, zone(d, f[1]));
        assertEquals(ZoneType.HAND, zone(d, f[2]));
        assertInstanceOf(PendingDecision.OpenGameState.class, d.decision());
    }

    @Test
    void layardNeedsTwoFairies() {
        RealDuel d = new RealDuel();
        CardInstance layard = d.monster("Layard the Liberator", 0), one = d.hand("Royal Knight", 0);
        d.e.state().moveCard(one, ZoneType.BANISHED, 0, -1);
        counter(d, layard);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, one));
    }

    @Test
    void voltanisTributesEverythingAndDestroysAsManyCardsAsFairies() {
        RealDuel d = new RealDuel();
        CardInstance v = d.hand("Voltanis the Adjudicator", 0), k = d.monster("Royal Knight", 0), a = d.monster("Bountiful Artemis", 0), b = d.monster("Beaver Warrior", 0);
        CardInstance x = d.monster("Beaver Warrior", 1), y = d.monster("Gaia The Fierce Knight", 1), z = d.setCard("Dark Hole", 1);
        counter(d, b);
        d.toTrigger(v);
        d.ok(0, new Action.Activate(v.uid, "voltanis", List.of()));
        d.toTrigger(v);
        grave(d, k, a, b);
        d.ok(0, new Action.Activate(v.uid, "judge", List.of()));
        while (!(d.decision() instanceof PendingDecision.SelectCards)) d.settleOneForTest();
        PendingDecision.SelectCards s = (PendingDecision.SelectCards) d.decision();
        assertEquals(2, s.max());
        d.ok(0, new Action.Select(List.of(y.uid, z.uid)));
        d.settle();
        grave(d, y, z);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, v));
    }

    // ------------------------------------------------------------------ Victory Viper XX03

    private static CardInstance viperWins(RealDuel d) {
        CardInstance viper = d.monster("Victory Viper XX03", 1), weak = d.monster("Sasuke Samurai", 0);
        d.toBattle(2);
        attack(d, 1, viper, weak);
        return viper;
    }

    @Test
    void victoryViperGainsAtkOrDestroysAFaceUpSpellTrap() {
        RealDuel d = new RealDuel();
        CardInstance viper = viperWins(d);
        choose(d, "ygocraft.option.viper_atk");
        d.settle();
        assertEquals(1600, d.atk(viper));

        RealDuel d2 = new RealDuel();
        CardInstance fissure = d2.setCard("Dimensional Fissure", 0), set = d2.setCard("Dark Hole", 0);
        fissure.setFaceUp(true);
        viperWins(d2);
        choose(d2, "ygocraft.option.viper_destroy");
        d2.settle();
        grave(d2, fissure);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d2, set));
    }

    @Test
    void optionTokenAlwaysCopiesItsViperAndLeavesWithIt() {
        RealDuel d = new RealDuel();
        CardInstance viper = viperWins(d), capsule = d.hand("Power Capsule", 1), rb = d.setCard("Raigeki Break", 0), x = d.hand("Beaver Warrior", 0);
        choose(d, "ygocraft.option.viper_token");
        d.settle();
        CardInstance token = d.onField(1, "Option Token");
        assertEquals(1200, d.atk(token));
        d.advanceTo(2, Phase.MAIN2);
        d.activate(1, capsule, viper);
        choose(d, "ygocraft.option.viper_atk");
        d.settle();
        assertEquals(1600, d.atk(viper));
        assertEquals(1600, d.atk(token), "toujours l'ATK de Victory Viper");
        var seen = d.e.viewFor(0).cards().stream().filter(c -> c.uid() == token.uid).findFirst().orElseThrow();
        assertEquals(1600, seen.atk());
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, rb, viper);
        settleChoosing(d, x);
        assertNull(d.onField(1, "Option Token"));
        assertNull(d.onField(1, "Victory Viper XX03"));
    }

    @Test
    void powerCapsuleCanAlsoCreateATokenOrDestroy() {
        RealDuel d = new RealDuel();
        CardInstance viper = d.monster("Victory Viper XX03", 0), a = d.hand("Power Capsule", 0), b = d.hand("Power Capsule", 0), fissure = d.setCard("Banner of Courage", 1);
        d.advanceTo(1, Phase.MAIN1);
        fissure.setFaceUp(true);
        d.activate(0, a, viper);
        choose(d, "ygocraft.option.viper_token");
        d.settle();
        assertEquals(1000, dfn(d, d.onField(0, "Option Token")));
        d.activate(0, b, viper);
        choose(d, "ygocraft.option.viper_destroy");
        d.settle();
        grave(d, fissure);
    }
}
