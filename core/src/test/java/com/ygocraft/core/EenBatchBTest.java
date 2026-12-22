package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.EenBatchATest.*;
import static com.ygocraft.core.LodBatchBTest.question;
import static com.ygocraft.core.PgdBatchDTest.fire;
import static com.ygocraft.core.PgdBatchDTest.neverOffered;
import static com.ygocraft.core.RdsBatchETest.toQuestion;
import static org.junit.jupiter.api.Assertions.*;

/** EEN, lot B : Monde Ténébreux, Water Dragon, Boss Rush et les Magies / Pièges à primitives légères. */
class EenBatchBTest {

    private static void pick(RealDuel d, CardInstance... cards) {
        toQuestion(d);
        d.ok(question(d).player(), new Action.Select(java.util.Arrays.stream(cards).map(c -> c.uid).toList()));
    }

    /** {@code name}, seule carte de la main du joueur 0, est défaussée au hasard par l'effet de Delinquent Duo (joueur 1). */
    private static CardInstance discardedByOpponent(RealDuel d, String name) {
        d.advanceTo(2, Phase.MAIN1);
        emptyHand(d, 0);
        CardInstance c = d.hand(name, 0);
        d.activate(1, d.hand("Delinquent Duo", 1));
        return c;
    }

    /** {@code name} est défaussée par l'effet de Dark World Lightning de son propre contrôleur. */
    private static CardInstance discardedByMyself(RealDuel d, String name) {
        CardInstance c = d.hand(name, 0), set = d.setCard("Trap Hole", 1);
        d.activate(0, d.hand("Dark World Lightning", 0), set);
        pick(d, c);
        return c;
    }

    @Test
    void rapidFireMagicianShootsAfterYourNormalSpellsOnly() {
        RealDuel d = main1();
        d.monster("Rapid-Fire Magician", 0);
        d.activate(0, d.hand("Pot of Greed", 0));
        d.settle();
        assertEquals(7600, d.lp(1));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), d.setCard("Trap Hole", 1));      // Magie Jeu-Rapide
        d.settle();
        assertEquals(7600, d.lp(1));
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Pot of Greed", 1));
        d.settle();
        assertEquals(7600, d.lp(1), "pas pour la Magie de l'adversaire");
    }

    @Test
    void chthonianSoldierSharesTheBattleDamage() {
        RealDuel d = new RealDuel();
        CardInstance soldier = d.monster("Chthonian Soldier", 0), gaia = d.monster("Gaia The Fierce Knight", 1);   // 1200 contre 2300
        d.toBattle(2);
        battle(d, 1, gaia, soldier);
        assertEquals(8000 - 1100, d.lp(0));
        assertEquals(8000 - 1100, d.lp(1));

        RealDuel attacker = new RealDuel();                                    // il attaque lui-même : rien
        CardInstance s2 = attacker.monster("Chthonian Soldier", 0), g2 = attacker.monster("Gaia The Fierce Knight", 1);
        attacker.toBattle(3);
        battle(attacker, 0, s2, g2);
        assertEquals(8000 - 1100, attacker.lp(0));
        assertEquals(8000, attacker.lp(1));
    }

    @Test
    void beiigeReturnsWhenDiscardedByAnEffectNotByACost() {
        RealDuel d = main1();
        CardInstance beiige = discardedByMyself(d, "Beiige, Vanguard of Dark World");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beiige));

        RealDuel cost = main1();
        CardInstance b2 = cost.hand("Beiige, Vanguard of Dark World", 0), victim = cost.monster("Beaver Warrior", 1);
        emptyHand(cost, 0);
        cost.e.state().moveCard(now(cost, b2), ZoneType.HAND, 0, -1);
        cost.activate(0, cost.hand("Tribute to the Doomed", 0), victim);
        cost.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(cost, b2), "défaussée en coût : pas d'effet");
    }

    @Test
    void browwDrawsOneOrTwo() {
        RealDuel d = main1();
        discardedByMyself(d, "Broww, Huntsman of Dark World");
        int before = d.handSize(0);
        d.settle();
        assertEquals(before + 1, d.handSize(0));

        RealDuel opp = new RealDuel();
        discardedByOpponent(opp, "Broww, Huntsman of Dark World");
        opp.settle();
        assertEquals(2, opp.handSize(0));
    }

    @Test
    void brronMayDiscardAfterBattleDamage() {
        RealDuel d = new RealDuel();
        CardInstance brron = d.monster("Brron, Mad King of Dark World", 0), beiige = d.hand("Beiige, Vanguard of Dark World", 0);
        d.toBattle(3);
        attack(d, 0, brron, null);
        fire(d, brron, "mad_king");
        pick(d, beiige);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beiige), "la défausse est un effet");
    }

    @Test
    void sillvaMakesTheOpponentReturnTwoCardsOnlyIfTheyDiscardedIt() {
        RealDuel d = new RealDuel();
        CardInstance sillva = discardedByOpponent(d, "Sillva, Warlord of Dark World");
        int hand = d.handSize(1), deck = d.e.state().player(1).deck().size();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sillva));
        assertEquals(hand - 2, d.handSize(1));
        assertEquals(deck + 2, d.e.state().player(1).deck().size());

        RealDuel own = main1();
        CardInstance s2 = discardedByMyself(own, "Sillva, Warlord of Dark World");
        int h = own.handSize(1);
        own.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(own, s2));
        assertEquals(h, own.handSize(1));
    }

    @Test
    void golddDestroysUpToTwoCardsOnlyIfTheOpponentDiscardedIt() {
        RealDuel d = new RealDuel();
        CardInstance a = d.monster("Beaver Warrior", 1), b = d.setCard("Trap Hole", 1);
        CardInstance goldd = discardedByOpponent(d, "Goldd, Wu-Lord of Dark World");
        fire(d, goldd, "wu_lord", a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, goldd));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));

        RealDuel gone = new RealDuel();                                      // cible partie : Goldd s'Invoque quand même
        CardInstance m = gone.monster("Beaver Warrior", 1);
        CardInstance g2 = discardedByOpponent(gone, "Goldd, Wu-Lord of Dark World");
        fire(gone, g2, "wu_lord", m);
        gone.e.state().moveCard(m, ZoneType.GRAVEYARD, 1, -1);
        gone.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(gone, g2));

        RealDuel own = main1();
        CardInstance c = own.monster("Beaver Warrior", 1);
        CardInstance g3 = discardedByMyself(own, "Goldd, Wu-Lord of Dark World");
        fire(own, g3, "wu_lord");
        own.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(own, g3));
        assertEquals(ZoneType.MONSTER_ZONE, zone(own, c));
    }

    @Test
    void gatewayIsTheOnlySummonOfTheTurn() {
        RealDuel d = main1();
        CardInstance zure = d.grave("Zure, Knight of Dark World", 0), beaver = d.hand("Beaver Warrior", 0);
        d.activate(0, d.hand("Gateway to Dark World", 0), zure);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, zure));
        assertFalse(d.submit(0, new Action.NormalSummon(beaver.uid, List.of())).accepted());
        d.ok(0, new Action.SetMonster(beaver.uid, List.of()));

        RealDuel late = main1();
        late.grave("Zure, Knight of Dark World", 0);
        CardInstance gate = late.hand("Gateway to Dark World", 0), b2 = late.hand("Beaver Warrior", 0);
        assertTrue(late.canUse(0, gate));
        late.ok(0, new Action.NormalSummon(b2.uid, List.of()));
        late.passAll();
        assertFalse(late.canUse(0, gate), "déjà Invoqué ce tour");
    }

    private static CardInstance bondWaterDragon(RealDuel d) {
        CardInstance h1 = d.monster("Hydrogeddon", 0), h2 = d.monster("Hydrogeddon", 0), o = d.monster("Oxygeddon", 0);
        CardInstance dragon = d.deck("Water Dragon", 0);
        d.activate(0, d.hand("Bonding - H2O", 0));
        pick(d, h1, h2, o);
        d.settle();
        assertEquals(1, fieldCount(d, 0, "Water Dragon"));
        assertEquals(ZoneType.GRAVEYARD, zone(d, o));
        return d.onField(0, "Water Dragon");
    }

    @Test
    void bondingCallsTheWaterDragonWhichQuenchesFireAndSplitsBack() {
        RealDuel d = main1();
        CardInstance fire = d.monster("Flame Manipulator", 1), beaver = d.monster("Beaver Warrior", 1);
        CardInstance dragon = bondWaterDragon(d);
        assertEquals(0, d.atk(fire));
        assertEquals(1200, d.atk(beaver));
        d.activate(0, d.hand("Dark Core", 0), dragon);
        d.settle();
        assertEquals(900, d.atk(fire), "bannie, elle n'éteint plus rien");

        RealDuel split = main1();
        CardInstance w = bondWaterDragon(split);
        List<CardInstance> geddons = split.where(0, ZoneType.GRAVEYARD, c -> c.data.name().endsWith("geddon"));
        split.activate(0, split.hand("Tribute to the Doomed", 0), w);
        toQuestion(split);
        if (split.decision() instanceof PendingDecision.SelectCards) pick(split, split.where(0, ZoneType.HAND, c -> true).getFirst());
        fire(split, w, "electrolysis", geddons.toArray(CardInstance[]::new));
        split.settle();
        assertEquals(2, fieldCount(split, 0, "Hydrogeddon"));
        assertEquals(1, fieldCount(split, 0, "Oxygeddon"));
    }

    @Test
    void waterDragonHasNoOtherWayIn() {
        RealDuel d = main1();
        CardInstance dragon = d.hand("Water Dragon", 0);
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(dragon.uid, List.of(a.uid, b.uid))).accepted());
        CardInstance grave = d.grave("Water Dragon", 0), reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(o -> o.targetCandidates().contains(grave.uid)).orElse(false));
    }

    @Test
    void levelModulationRevivesASleepingLvMonster() {
        RealDuel d = new RealDuel();
        CardInstance horus = d.grave("Horus the Black Flame Dragon LV8", 0);
        d.advanceTo(3, Phase.MAIN1);
        int hand = d.handSize(1);
        d.activate(0, d.hand("Level Modulation", 0), horus);
        d.settle();
        assertEquals(hand + 2, d.handSize(1));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, horus));
        CardInstance pot = d.hand("Pot of Greed", 0);
        d.activate(0, pot);
        for (int i = 0; i < 3; i++) assertFalse(d.canUse(0, horus), "effet inactivable ce tour");
        d.settle();
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(horus.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void armedChangerCostsAnEquipAndFetchesAWeakerMonster() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 0), changer = d.hand("Armed Changer", 0);
        assertFalse(d.canUse(0, changer), "aucune autre Magie d'Équipement en main");
        CardInstance axe = d.hand("Axe of Despair", 0);
        d.activate(0, changer, gaia);
        toQuestion(d);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, axe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, axe));
        CardInstance weak = d.grave("Beaver Warrior", 0), strong = d.grave("Blue-Eyes White Dragon", 0), foe = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        attack(d, 0, gaia, foe);
        d.toTrigger(changer);
        var t = assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision());
        assertFalse(t.trigger().targetCandidates().contains(strong.uid));
        fire(d, changer, "changer", weak);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, weak));
    }

    @Test
    void branchBringsBackOneMaterialOfTheDestroyedFusion() {
        RealDuel d = main1();
        d.e.state().createCard(RealDuel.card("Elemental HERO Flame Wingman"), 0, ZoneType.EXTRA_DECK);
        CardInstance avian = d.hand("Elemental HERO Avian", 0), burst = d.hand("Elemental HERO Burstinatrix", 0);
        CardInstance stranger = d.grave("Beaver Warrior", 0), branch = d.hand("Branch!", 0);
        d.activate(0, branch);
        d.settle();
        d.activate(0, d.hand("Polymerization", 0));
        pick(d, d.where(0, ZoneType.EXTRA_DECK, c -> true).getFirst());
        pick(d, avian, burst);
        d.settle();
        CardInstance wingman = d.onField(0, "Elemental HERO Flame Wingman");
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Smashing Ground", 1));
        d.toTrigger(branch);
        var t = assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision());
        assertFalse(t.trigger().targetCandidates().contains(stranger.uid));
        assertEquals(2, t.trigger().targetCandidates().size());
        fire(d, branch, "branch", avian);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, avian));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wingman));
    }

    @Test
    void bossRushTradesNormalSummonsForABossEachTimeOneFalls() {
        RealDuel d = main1();
        d.deck("B.E.S. Crystal Core", 0);
        CardInstance rush = d.hand("Boss Rush", 0), beaver = d.hand("Beaver Warrior", 0), core = d.monster("B.E.S. Crystal Core", 0);
        d.activate(0, rush);
        d.settle();
        assertFalse(d.submit(0, new Action.NormalSummon(beaver.uid, List.of())).accepted());
        assertFalse(d.submit(0, new Action.SetMonster(beaver.uid, List.of())).accepted());
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Smashing Ground", 1));
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, core));
        d.toTrigger(rush);
        fire(d, rush, "boss_rush");
        d.settle();
        assertEquals(1, fieldCount(d, 0, "B.E.S. Crystal Core"));

        RealDuel late = main1();
        CardInstance r2 = late.hand("Boss Rush", 0), b2 = late.hand("Beaver Warrior", 0);
        late.ok(0, new Action.NormalSummon(b2.uid, List.of()));
        late.passAll();
        assertFalse(late.canUse(0, r2));
    }

    @Test
    void heroBarrierStopsOneAttackNowOrLater() {
        for (boolean early : new boolean[]{true, false}) {
            RealDuel d = new RealDuel();
            CardInstance hero = d.monster("Elemental HERO Avian", 0), barrier = d.setCard("Hero Barrier", 0);
            CardInstance gaia = d.monster("Gaia The Fierce Knight", 1), beaver = d.monster("Summoned Skull", 1);
            if (early) {
                d.advanceTo(2, Phase.MAIN1);
                d.untilOffered(0, barrier);
                d.activate(0, barrier);
                d.settle();
                if (d.e.state().phase() != Phase.BATTLE) d.toBattle(2);
                attack(d, 1, gaia, hero);
            } else {
                d.toBattle(2);
                attack(d, 1, gaia, hero);
                d.untilOffered(0, barrier);
                d.activate(0, barrier);
            }
            d.settle();
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, hero), "attaque annulée");
            battle(d, 1, beaver, hero);
            assertEquals(ZoneType.GRAVEYARD, zone(d, hero), "une seule attaque");
        }
    }

    @Test
    void chthonianBlastDestroysTheWeakestAndHurtsBoth() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Beaver Warrior", 0), blast = d.setCard("Chthonian Blast", 0);
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1), weak = d.monster("Elemental HERO Avian", 1);   // 1000
        d.toBattle(2);
        attack(d, 1, gaia, mine);
        d.untilOffered(0, blast);
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        d.activate(0, blast);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, weak));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gaia));
        assertEquals(8000 - 1100 - 500, d.lp(0));
        assertEquals(7500, d.lp(1));
    }

    @Test
    void rollOutEquipsAUnionFromTheGraveyardToItsPartner() {
        RealDuel d = main1();
        CardInstance wing = d.grave("W-Wing Catapult", 0), roll = d.setCard("Roll Out!", 0);
        d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, roll), "aucun monstre approprié");
        CardInstance tiger = d.monster("V-Tiger Jet", 0);
        d.activate(0, roll, wing);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, wing));
        assertEquals(1600 + 400, d.atk(tiger));
        d.ok(0, new Action.Activate(wing.uid, "union_unequip", List.of()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wing));
    }

    @Test
    void chthonianPolymerTakesTheFreshFusion() {
        RealDuel d = main1();
        d.e.state().createCard(RealDuel.card("Elemental HERO Flame Wingman"), 0, ZoneType.EXTRA_DECK);
        CardInstance avian = d.hand("Elemental HERO Avian", 0), burst = d.hand("Elemental HERO Burstinatrix", 0);
        CardInstance polymer = d.setCard("Chthonian Polymer", 1), fodder = d.monster("Beaver Warrior", 1);
        d.activate(0, d.hand("Polymerization", 0));
        pick(d, d.where(0, ZoneType.EXTRA_DECK, c -> true).getFirst());
        pick(d, avian, burst);
        toQuestionOrOffer(d, polymer);
        CardInstance wingman = d.onField(0, "Elemental HERO Flame Wingman");
        d.activate(1, polymer, wingman);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, fodder);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        assertEquals(1, now(d, wingman).controller());
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(1, now(d, wingman).controller(), "définitif");
    }

    private static void toQuestionOrOffer(RealDuel d, CardInstance c) {
        for (int i = 0; i < 50 && !d.canUse(1, c); i++) d.settleOneForTest();
    }
}
