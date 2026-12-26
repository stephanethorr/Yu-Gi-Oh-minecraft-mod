package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** STBL lot G : les Six Samouraïs Légendaires et leurs soutiens (STOR). */
class StblGStorTest {
    private static final String KIZAN = "Legendary Six Samurai - Kizan", ENISHI = "Legendary Six Samurai - Enishi",
            KAGEKI = "Legendary Six Samurai - Kageki", SHINAI = "Legendary Six Samurai - Shinai",
            MIZUHO = "Legendary Six Samurai - Mizuho", SHIEN = "Legendary Six Samurai - Shi En";

    private static int bushido(RealDuel d, CardInstance c) {
        return d.e.viewFor(0).markersOf(c.uid).stream().filter(m -> m.key().equals("shown_bushido")).mapToInt(m -> m.value()).sum();
    }

    @Test
    void kizanNeedsAnotherNameAndGrowsWithTwoAllies() {
        RealDuel d = turn(1);
        CardInstance k = d.hand(KIZAN, 0);
        assertFalse(tryProcedure(d, 0, k), "aucun allié");
        d.monster(KIZAN, 0);
        assertFalse(tryProcedure(d, 0, k), "même nom");
        d.monster(KAGEKI, 0);
        procedure(d, 0, k);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, k));
        assertEquals(2100, d.atk(k), "deux autres Six Samurai");
    }

    @Test
    void enishiBouncesBanishingTwoAndGainsAtk() {
        RealDuel d = turn(1);
        CardInstance e = d.monster(ENISHI, 0), k = d.monster(KIZAN, 0), foe = d.monster("Sabersaurus", 1);
        CardInstance g1 = d.grave(KAGEKI, 0), g2 = d.grave(SHINAI, 0);
        assertEquals(1700, d.atk(e), "un seul allié");
        CardInstance k2 = d.monster(KAGEKI, 0);
        assertEquals(2200, d.atk(e));
        d.activate(0, e, foe);
        pick(d, g1, g2);
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, foe));
        assertEquals(ZoneType.BANISHED, zone(d, g1));
        assertFalse(d.canUse(0, e), "une fois par tour");
    }

    @Test
    void enishiCannotActivateWithoutAnotherName() {
        RealDuel d = turn(1);
        CardInstance e = d.monster(ENISHI, 0);
        d.monster("Sabersaurus", 1);
        d.grave(KAGEKI, 0);
        d.grave(SHINAI, 0);
        assertFalse(d.canUse(0, e));
    }

    @Test
    void kagekiSummonsFromHandAndGainsAtk() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance k = d.hand(KAGEKI, 0), s = d.hand(SHINAI, 0);
        normal(d, 0, k);
        fire(d, k);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s));
        assertEquals(1700, d.atk(k));
    }

    @Test
    void shinaiAndMizuhoCallEachOtherAndTributeRecovers() {
        RealDuel d = turn(1);
        CardInstance s = d.hand(SHINAI, 0);
        assertFalse(tryProcedure(d, 0, s));
        CardInstance m = d.monster(MIZUHO, 0);
        procedure(d, 0, s);
        d.settle();
        CardInstance old = d.grave(KAGEKI, 0), target = d.monster("Sabersaurus", 1);
        d.activate(0, m);
        pick(d, s);
        d.ok(0, new Action.Select(List.of(target.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
        assertEquals(ZoneType.HAND, zone(d, old), "Shinai sacrifié récupère");
        assertFalse(d.canUse(0, m), "une fois par tour");
        CardInstance s2 = d.hand(SHINAI, 0);
        assertTrue(tryProcedure(d, 0, s2));
    }

    @Test
    void mizuhoSummonsItselfWithShinai() {
        RealDuel d = turn(1);
        CardInstance m = d.hand(MIZUHO, 0);
        assertFalse(tryProcedure(d, 0, m));
        d.monster(SHINAI, 0);
        procedure(d, 0, m);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
    }

    @Test
    void kagemushaTakesTheTargetingInstead() {
        RealDuel d = turn(1);
        CardInstance k = d.monster(KIZAN, 0), kage = d.monster("Kagemusha of the Six Samurai", 0);
        CardInstance fissure = d.setCard("Sakuretsu Armor", 0);
        CardInstance mst = d.hand("Book of Moon", 0);
        d.activate(0, mst, k);
        for (int i = 0; i < 4 && !d.canUse(0, kage); i++) d.ok(((PendingDecision.RespondWindow) d.decision()).player(), new Action.Pass());
        d.activate(0, kage);
        d.settle();
        assertTrue(now(d, k).isFaceUp(), "Kizan épargné");
        assertFalse(now(d, kage).isFaceUp(), "Kagemusha retourné à sa place");
    }

    @Test
    void squireSavesTheBattlingSamurai() {
        RealDuel d = turn(3);
        CardInstance k = d.monster(KIZAN, 0), foe = d.monster("Sabersaurus", 1), squire = d.hand("Shien's Squire", 0);
        d.toBattle(3);
        assertFalse(d.canUse(0, squire), "hors calcul des dommages");
        attack(d, k, foe);
        d.untilOffered(0, squire);
        assertEquals(DamageStepTiming.BEFORE_CALCULATION, d.e.state().damageTiming());
        d.activate(0, squire);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, k));
        assertEquals(ZoneType.GRAVEYARD, zone(d, squire));
        assertEquals(8000 - 100, d.lp(0));
    }

    @Test
    void shiEnSynchroNegatesAndSacrificesAnAlly() {
        RealDuel d = turn(1);
        CardInstance k = d.monster(KIZAN, 0), shi = extra(d, SHIEN, 0);
        assertTrue(d.e.synchroOptions(0).stream().noneMatch(o -> o.extraUid() == shi.uid), "pas de Syntoniseur");
        d.e.state().moveCard(k, ZoneType.GRAVEYARD, 0, -1);
        CardInstance fuma = d.monster(KAGEKI, 0), lv2 = d.monster("Kagemusha of the Six Samurai", 0);
        SynchroTest.synchro(d, shi, lv2, fuma);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, shi));
        d.endTurn();
        d.monster(KIZAN, 0);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(big.uid, shi.uid));
        for (int i = 0; i < 40 && !(d.decision() instanceof PendingDecision.OpenGameState); i++)
            if (d.decision() instanceof PendingDecision.SelectCards q) d.ok(q.player(), new Action.Select(List.of(q.candidates().getFirst())));
            else d.settleOneForTest();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, shi), "un allié détruit à la place");
    }

    @Test
    void shiEnNegatesAnOpponentSpell() {
        RealDuel d = turn(2);
        CardInstance shi = d.monster(SHIEN, 0), hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.untilOffered(0, shi);
        d.activate(0, shi);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, shi));
        assertEquals(ZoneType.GRAVEYARD, zone(d, hole));
    }

    @Test
    void smokeSignalSearchesLevel3() {
        RealDuel d = turn(1);
        CardInstance small = d.deck(KAGEKI, 0);
        d.deck(KIZAN, 0);
        d.activateAndPick(0, d.hand("Shien's Smoke Signal", 0), small);
        assertEquals(ZoneType.HAND, zone(d, small));
    }

    @Test
    void tripleImpactNeedsThreeAndHasThreeEffects() {
        RealDuel d = turn(1);
        CardInstance card = d.hand("Six Strike - Triple Impact", 0), foe = d.monster("Sabersaurus", 1);
        CardInstance set = d.setCard("Dark Hole", 1), trap = d.setCard("Sakuretsu Armor", 1);
        trap.setFaceUp(true);
        d.monster(KIZAN, 0);
        d.monster(KAGEKI, 0);
        assertFalse(d.canUse(0, card));
        d.monster(SHINAI, 0);
        assertTrue(d.offer(0, card, "monsters").isPresent());
        assertTrue(d.offer(0, card, "faceup").isPresent());
        d.activate(0, card, "set");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
    }

    @Test
    void asceticismSummonsSameAtkAndDestroysAtEnd() {
        RealDuel d = turn(1);
        CardInstance k = d.monster(MIZUHO, 0);
        CardInstance twin = d.deck("Hand of the Six Samurai", 0);
        CardInstance card = d.hand("Asceticism of the Six Samurai", 0);
        d.activate(0, card, k);
        d.settle();
        assertEquals(RealDuel.card(MIZUHO).monster().atk(), d.atk(twin));
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, twin));
    }

    @Test
    void templeCountsSummonsAndDrainsOpponent() {
        RealDuel d = turn(1);
        CardInstance temple = d.hand("Temple of the Six", 0), foe = d.monster("Sabersaurus", 1);
        d.activate(0, temple);
        d.settle();
        normal(d, 0, d.hand(SHINAI, 0));
        d.settle();
        assertEquals(1, bushido(d, temple));
        assertEquals(1900 - 100, d.atk(foe));
    }

    @Test
    void musakaniNegatesDestructionWithASamuraiOnly() {
        RealDuel d = turn(2);
        d.monster("Sabersaurus", 1);
        CardInstance card = d.setCard("Musakani Magatama", 0), hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.assertNeverOffered(0, card);
        d.settle();
        CardInstance k = d.monster(KIZAN, 0), hole2 = d.hand("Dark Hole", 1);
        d.activate(1, hole2);
        d.untilOffered(0, card);
        d.activate(0, card);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, k));
    }

    @Test
    void schemeSummonsTwoAfterABattleLoss() {
        RealDuel d = turn(2);
        CardInstance card = d.setCard("Shien's Scheme", 0), weak = d.monster(SHINAI, 0), foe = d.monster("Sabersaurus", 1);
        emptyHand(d, 0);
        CardInstance a = d.hand(KIZAN, 0), b = d.hand(KAGEKI, 0);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, weak.uid));
        d.untilOffered(0, card);
        d.activate(0, card);
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
    }

    @Test
    void daredevilPlacesAndMovesItsCounter() {
        RealDuel d = turn(1);
        CardInstance temple = field(d, "Temple of the Six", 0), dare = d.hand("Shien's Daredevil", 0);
        normal(d, 0, dare);
        d.settle();
        assertEquals(1, bushido(d, dare));
        assertEquals(1900, d.atk(dare));
        int before = bushido(d, temple);
        d.activate(0, dare, temple);
        d.settle();
        assertEquals(0, bushido(d, dare));
        assertEquals(1600, d.atk(dare));
        assertEquals(before + 1, bushido(d, temple));
    }

    @Test
    void thunderBlastSpendsABushidoCounter() {
        RealDuel d = turn(1);
        CardInstance card = d.hand("Six Strike - Thunder Blast", 0), foe = d.monster("Sabersaurus", 1);
        d.activate(0, d.hand("Temple of the Six", 0));
        d.settle();
        CardInstance set = d.setCard("Six Strike - Thunder Blast", 0);
        assertFalse(d.canUse(0, set), "pas de compteur");
        normal(d, 0, d.hand(SHINAI, 0));
        d.settle();
        assertTrue(d.offer(0, set, "bounce").isPresent());
        d.activate(0, set, "destroy", foe);
        pick(d, d.e.state().player(0).fieldZone());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(0, bushido(d, d.e.state().player(0).fieldZone()));
    }

    @Test
    void yakshaReturnsSpellTrapAndGoesBackAtEndPhase() {
        RealDuel d = turn(1);
        CardInstance y = d.hand("Yaksha", 0), set = d.setCard("Dark Hole", 1);
        normal(d, 0, y);
        fire(d, y, set);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, set));
        d.endTurn();
        assertEquals(ZoneType.HAND, zone(d, y));
    }

    @Test
    void stardustPhantomRevivesDragonAndGuardsASynchro() {
        RealDuel d = turn(2);
        CardInstance p = d.monster("Stardust Phantom", 0), dragon = d.grave("Stardust Dragon", 0), foe = d.monster("Sabersaurus", 1);
        dragon.markProperlySummoned();
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, p.uid));
        fire(d, p, dragon);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertFalse(now(d, dragon).position().isAttack());
        d.endTurn();
        d.activate(0, p, "grave_guard", dragon);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, p));
        d.endTurn();
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        int def = d.e.effectiveDef(now(d, dragon));
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(big.uid, dragon.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon), "protégé une fois par tour");
        assertEquals(def - 800, d.e.effectiveDef(now(d, dragon)));
    }

    @Test
    void shimmerBanishesExactLevels() {
        RealDuel d = turn(1);
        CardInstance dragon = d.grave("Stardust Dragon", 0), card = d.hand("Stardust Shimmer", 0);
        dragon.markProperlySummoned();
        CardInstance a = d.grave("Sabersaurus", 0);
        assertFalse(d.canUse(0, card), "4 < 8");
        CardInstance b = d.grave("Beaver Warrior", 0), extraOne = d.grave(KAGEKI, 0);
        d.activate(0, card, dragon);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, extraOne));
    }

    @Test
    void barrierResonatorProtectsATuner() {
        RealDuel d = turn(2);
        CardInstance t = d.monster("Junk Synchron", 0), res = d.hand("Barrier Resonator", 0), foe = d.monster("Sabersaurus", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, t.uid));
        d.untilOffered(0, res);
        d.activate(0, res, t);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void hopeForEscapeDrawsPerTwoThousand() {
        RealDuel d = turn(1);
        CardInstance card = d.setCard("Hope for Escape", 0);
        setLifePoints(d, 0, 4000);
        setLifePoints(d, 1, 4500);
        assertFalse(d.canUse(0, card), "écart < 1000");
        setLifePoints(d, 1, 8000);
        int hand = d.handSize(0);
        d.activate(0, card);
        d.settle();
        assertEquals(3000, d.lp(0));
        assertEquals(hand + 2, d.handSize(0));
    }

    @Test
    void bloodSuckerMillsAndTokenStampedeBoostsTokens() {
        RealDuel d = turn(3);
        CardInstance b = d.monster("Blood Sucker", 0);
        int grave = d.graveSize(1);
        attack(d, b, null);
        d.settle();
        assertEquals(grave + 1, d.graveSize(1));
        CardInstance card = field(d, "Token Stampede", 0);
        CardInstance token = d.monster("Kuriboh", 0);
        assertEquals(300, d.atk(token), "pas un Jeton");
        assertTrue(card.isFaceUp());
    }

    @Test
    void tokenStampedeOnAnActualToken() {
        RealDuel d = turn(1);
        field(d, "Token Stampede", 0);
        CardInstance scape = d.hand("Scapegoat", 0);
        d.activate(0, scape);
        d.settle();
        CardInstance sheep = d.e.state().player(0).monsters().getFirst();
        assertEquals(0, d.atk(sheep), "en Défense");
        sheep.setPosition(com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK);
        assertEquals(1000, d.atk(sheep));
    }

    @Test
    void psiBlockerAlsoStopsAContinuousEffectAlreadyOnTheField() {
        RealDuel d = turn(1);
        CardInstance psi = d.monster("Psi-Blocker", 0), boost = d.monster("Boost Warrior", 1);
        CardInstance warrior = d.monster("Junk Warrior", 1);
        assertEquals(2600, d.atk(warrior));
        d.activate(0, psi);
        var q = (com.ygocraft.engine.decision.PendingDecision.SelectCards) d.decision();
        d.ok(0, new Action.Select(java.util.List.of(q.optionKeys().indexOf("card:" + RealDuel.card("Boost Warrior").id()))));
        d.settle();
        assertEquals(2300, d.atk(warrior), "plus de +300");
    }

    @Test
    void barrierResonatorTargetsAMonsterTreatedAsTuner() {
        RealDuel d = turn(2);
        CardInstance t = d.monster("Tuned Magician", 0), res = d.hand("Barrier Resonator", 0), foe = d.monster("Sabersaurus", 1);
        t.unlockGemini();                                  // 2e Invocation : « traité comme Syntoniseur »
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, t.uid));
        d.untilOffered(0, res);
        d.activate(0, res, t);
        d.settle();
        assertEquals(8000, d.lp(0));
    }

}
