package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** DREV, lot A : « Naturia » et « Mist Valley ». */
class DrevATest {
    private static final String FILL = "Beaver Warrior";

    private static void pass(RealDuel d) { d.settle(); }

    private static void direct(RealDuel d, CardInstance a) { attack(d, a, null); d.settle(); }

    private static boolean canAttack(RealDuel d, CardInstance a, CardInstance t) {
        return d.submit(d.e.state().turnPlayer(), new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid)).accepted();
    }

    @Test
    void mosquitoHidesBehindOtherNaturiaAndSendsBattleDamageBack() {
        RealDuel d = turn(2);
        CardInstance mosquito = d.monster("Naturia Mosquito", 0), strong = d.monster("Gaia The Fierce Knight", 1);
        CardInstance bean = d.monster("Naturia Beans", 0);
        d.toBattle(2);
        assertFalse(canAttack(d, strong, mosquito), "intouchable avec un autre Naturia");
        attack(d, strong, bean);
        d.settle();
        assertEquals(8000, d.lp(0), "dommages de combat renvoyés");
        assertTrue(d.lp(1) < 8000 - 0);

        RealDuel alone = turn(2);
        CardInstance m = alone.monster("Naturia Mosquito", 0), g = alone.monster("Gaia The Fierce Knight", 1);
        alone.toBattle(2);
        attack(alone, g, m);
        alone.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(alone, m));
        assertEquals(8000 - 2100, alone.lp(0), "« except this card » : le Moustique seul les subit");
        assertEquals(8000, alone.lp(1));
    }

    @Test
    void beansSurvivesOneBattlePerTurnAndDealsDamageWhenAttacked() {
        RealDuel d = turn(2);
        CardInstance beans = d.monster("Naturia Beans", 0, DEF), gaia = d.monster("Gaia The Fierce Knight", 1),
                second = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        attack(d, gaia, beans);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beans));
        assertEquals(7500, d.lp(1));
        attack(d, second, beans);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, beans));
        assertEquals(7000, d.lp(1));

        RealDuel down = turn(2);
        CardInstance hidden = down.monster("Naturia Beans", 0, DOWN), g = down.monster("Gaia The Fierce Knight", 1);
        down.toBattle(2);
        attack(down, g, hidden);
        down.settle();
        assertEquals(8000, down.lp(1), "face verso à la déclaration : pas de dommages");
    }

    @Test
    void bambooShootLocksSpellsAndTrapsOnlyWhenNaturiaTributed() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance bamboo = d.hand("Naturia Bamboo Shoot", 0), bean = d.monster("Naturia Beans", 0);
        CardInstance jar = d.setCard("Jar of Greed", 1), mine = d.hand("Pot of Greed", 0);
        normal(d, 0, bamboo, bean);
        d.settle();
        assertTrue(d.canUse(0, mine), "pour l'adversaire seulement");
        d.activate(0, mine);
        assertFalse(d.canUse(1, jar));

        RealDuel other = turn(3);
        emptyHand(other, 0);
        CardInstance b2 = other.hand("Naturia Bamboo Shoot", 0), beaver = other.monster(FILL, 0), jar2 = other.setCard("Jar of Greed", 1);
        normal(other, 0, b2, beaver);
        other.settle();
        other.activate(0, other.hand("Pot of Greed", 0));
        assertTrue(other.canUse(1, jar2));
    }

    @Test
    void pineappleMakesPlantsAndReturnsFromGraveyard() {
        RealDuel d = turn(3);
        d.monster("Naturia Pineapple", 0);
        CardInstance beaver = d.monster(FILL, 0), foe = d.monster(FILL, 1);
        assertEquals(MonsterRace.PLANT, d.e.currentRace(beaver));
        assertEquals(MonsterRace.BEAST_WARRIOR, d.e.currentRace(foe), "vos monstres seulement");

        RealDuel back = turn(2);
        CardInstance pine = back.grave("Naturia Pineapple", 0);
        back.grave("Naturia Beetle", 0);
        back.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(back, pine), "Insecte au Cimetière : activation impossible");
    }

    @Test
    void pineappleRevivesWithOnlyPlantsAndBeastsAndNoSpellTrap() {
        RealDuel d = turn(2);
        CardInstance pine = d.grave("Naturia Pineapple", 0);
        d.grave("Naturia Beans", 0);
        fire(d, pine);
        pass(d);
        if (d.decision() instanceof PendingDecision.SelectCards) option(d, 0);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pine));

        RealDuel blocked = turn(2);
        CardInstance p2 = blocked.grave("Naturia Pineapple", 0);
        blocked.setCard("Jar of Greed", 0);
        blocked.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(blocked, p2));
    }

    @Test
    void beetleSwapsOriginalStatsOnEverySpellActivation() {
        RealDuel d = turn(3);
        CardInstance beetle = d.monster("Naturia Beetle", 0);
        assertEquals(400, d.atk(beetle));
        d.activate(0, d.hand("Pot of Greed", 0));
        d.settle();
        assertEquals(1800, d.atk(beetle));
        d.activate(0, d.hand("Pot of Greed", 0));
        d.settle();
        assertEquals(400, d.atk(beetle));
        d.activate(0, d.setCard("Jar of Greed", 0));
        d.settle();
        assertEquals(400, d.atk(beetle), "pas pour un Piège");
    }

    @Test
    void rockComesOutOfTheHandWhenATrapIsActivated() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance rock = d.hand("Naturia Rock", 0), jar = d.setCard("Jar of Greed", 0);
        int deck = d.e.state().player(0).deck().size(), grave = d.graveSize(0);
        d.activate(0, jar);
        d.ok(1, new Action.Pass());
        d.activate(0, rock);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rock));
        assertEquals(grave + 2, d.graveSize(0), "carte du dessus (coût) + Jar of Greed");
        assertTrue(d.e.state().player(0).deck().size() < deck);

        RealDuel spell = turn(3);
        CardInstance r2 = spell.hand("Naturia Rock", 0);
        spell.activate(0, spell.hand("Pot of Greed", 0));
        assertFalse(spell.canUse(0, r2), "une Magie ne compte pas");
    }

    @Test
    void guardianGrowsWhenTheOpponentNormalSummonsUntilTheEndPhase() {
        RealDuel d = turn(2);
        CardInstance guardian = d.monster("Naturia Guardian", 0);
        normal(d, 1, d.hand(FILL, 1));
        d.settle();
        assertEquals(1900, d.atk(guardian));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(1600, d.atk(guardian));
        normal(d, 0, d.hand(FILL, 0));
        d.settle();
        assertEquals(1600, d.atk(guardian), "pas sur votre Invocation");
    }

    @Test
    void veinTributesItselfAndANaturiaToNegateAnOpponentsSpell() {
        RealDuel d = turn(2);
        CardInstance vein = d.monster("Naturia Vein", 0), bean = d.monster("Naturia Beans", 0), pot = d.hand("Pot of Greed", 1);
        int hand = d.handSize(1);
        d.activate(1, pot);
        d.activate(0, vein);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, vein));
        assertEquals(ZoneType.GRAVEYARD, zone(d, bean));
        assertEquals(ZoneType.GRAVEYARD, zone(d, pot));
        assertEquals(hand - 1, d.handSize(1), "pas de pioche");

        RealDuel alone = turn(2);
        CardInstance v2 = alone.monster("Naturia Vein", 0);
        alone.monster(FILL, 0);
        alone.activate(1, alone.hand("Pot of Greed", 1));
        assertFalse(alone.canUse(0, v2), "il faut 1 autre Naturia");

        RealDuel own = turn(3);
        CardInstance v3 = own.monster("Naturia Vein", 0);
        own.monster("Naturia Beans", 0);
        own.activate(0, own.hand("Pot of Greed", 0));
        assertFalse(own.canUse(0, v3), "seulement l'adversaire");
    }

    @Test
    void beastSendsTwoCardsToNegateAnySpell() {
        RealDuel d = turn(2);
        CardInstance beast = d.monster("Naturia Beast", 0), pot = d.hand("Pot of Greed", 1);
        int grave = d.graveSize(0), hand = d.handSize(1);
        d.activate(1, pot);
        d.activate(0, beast);
        d.settle();
        assertEquals(grave + 2, d.graveSize(0));
        assertEquals(hand - 1, d.handSize(1));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beast));
        CardInstance jar = d.setCard("Jar of Greed", 1);
        d.activate(1, jar);
        assertFalse(d.canUse(0, beast), "pas sur un Piège");
    }

    @Test
    void antjawRecruitsASmallNaturiaWhenTheOpponentSpecialSummons() {
        RealDuel d = turn(2);
        CardInstance antjaw = d.monster("Naturia Antjaw", 0), bean = d.deck("Naturia Beans", 0), big = d.deck("Naturia Bamboo Shoot", 0);
        CardInstance target = d.grave(FILL, 1);
        d.activate(1, d.hand("Monster Reborn", 1), target);
        fire(d, antjaw);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bean));
        assertEquals(ZoneType.DECK, zone(d, big), "Niveau 3 ou moins");
    }

    @Test
    void spiderfangAttacksOnlyAfterTheOpponentActivatedSomething() {
        RealDuel d = turn(3);
        CardInstance fang = d.monster("Naturia Spiderfang", 0);
        d.activate(0, d.hand("Pot of Greed", 0));
        d.settle();
        d.toBattle(3);
        assertFalse(canAttack(d, fang, null), "votre propre carte ne compte pas");

        RealDuel other = turn(3);
        CardInstance f2 = other.monster("Naturia Spiderfang", 0), jar = other.setCard("Jar of Greed", 1);
        other.activate(0, other.hand("Pot of Greed", 0));
        other.activate(1, jar);
        other.settle();
        other.toBattle(3);
        assertTrue(canAttack(other, f2, null));
    }

    @Test
    void rosewhipAllowsOneSpellTrapCardPerTurn() {
        RealDuel d = turn(2);
        d.monster("Naturia Rosewhip", 0);
        CardInstance first = d.hand("Pot of Greed", 1), second = d.hand("Pot of Greed", 1), mine = d.setCard("Jar of Greed", 0),
                mine2 = d.setCard("Jar of Greed", 0);
        d.activate(1, first);
        d.activate(0, mine);
        d.ok(1, new Action.Pass());
        assertTrue(d.canUse(0, mine2), "le contrôleur n'est pas limité");
        d.settle();
        assertFalse(d.canUse(1, second));
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.canUse(1, second), "nouveau tour");
    }

    @Test
    void cosmobeetAppearsWhenTheOpponentSummonsOrSets() {
        RealDuel d = turn(2);
        CardInstance beet = d.hand("Naturia Cosmobeet", 0);
        normal(d, 1, d.hand(FILL, 1));
        fire(d, beet);
        d.settle();
        if (d.decision() instanceof PendingDecision.SelectCards) option(d, 0);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, beet));

        RealDuel set = turn(2);
        CardInstance b2 = set.hand("Naturia Cosmobeet", 0), s = set.hand(FILL, 1);
        set.ok(1, new Action.SetMonster(s.uid, List.of()));
        fire(set, b2);
        set.settle();
        if (set.decision() instanceof PendingDecision.SelectCards) option(set, 0);
        assertEquals(ZoneType.MONSTER_ZONE, zone(set, b2));
    }

    @Test
    void leodrakeBarkionAndBeastAcceptOnlyEarthMaterials() {
        record Case(String synchro, String tuner, List<String> others, String wind) {}
        for (Case c : List.of(new Case("Naturia Beast", "Naturia Vein", List.of("Naturia Beetle"), "Harpie Lady"),
                new Case("Naturia Barkion", "Naturia Beans", List.of("Naturia Beetle"), "Harpie Lady"),
                new Case("Naturia Leodrake", "Naturia Beans", List.of("Gaia The Fierce Knight"), "Harpie Lady"))) {
            var synchro = RealDuel.card(c.synchro());
            var tuner = RealDuel.card(c.tuner());
            var other = RealDuel.card(c.others().getFirst());
            assertEquals(synchro.text().contains("EARTH Tuner"), true, c.synchro());
            assertFalse(com.ygocraft.engine.summon.MaterialRules.synchro(synchro, List.of(tuner, RealDuel.card(c.wind()))), c.synchro());
            assertNotNull(other);
        }
    }

    @Test
    void dragonflyGrowsAndSurvivesStrongAttackers() {
        RealDuel d = turn(2);
        CardInstance fly = d.monster("Naturia Dragonfly", 0, DEF), blue = d.monster("Blue-Eyes White Dragon", 1);
        d.grave("Naturia Beans", 0);
        d.grave("Naturia Rock", 0);
        assertEquals(1600, d.atk(fly));
        d.toBattle(2);
        attack(d, blue, fly);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fly));

        RealDuel weak = turn(2);
        CardInstance f2 = weak.monster("Naturia Dragonfly", 0, DEF), gemini = weak.monster("Gemini Elf", 1);
        weak.toBattle(2);
        attack(weak, gemini, f2);
        weak.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(weak, f2), "1900 ATK la détruit");
    }

    @Test
    void sunflowerNegatesAMonsterEffectAndDestroysTheMonster() {
        RealDuel d = turn(2);
        CardInstance sun = d.monster("Naturia Sunflower", 0), bean = d.monster("Naturia Beans", 0);
        CardInstance cannon = d.monster("Cannon Soldier", 1), fodder = d.monster(FILL, 1);
        d.activate(1, cannon);
        pick(d, fodder);
        d.activate(0, sun);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cannon));
        assertEquals(ZoneType.GRAVEYARD, zone(d, sun));
        assertEquals(ZoneType.GRAVEYARD, zone(d, bean));
    }

    @Test
    void sunflowerNegatesAnEffectWhoseMonsterTributedItselfAsCost() {
        RealDuel d = turn(2);
        CardInstance sun = d.monster("Naturia Sunflower", 0);
        d.monster("Naturia Beans", 0);
        CardInstance cannon = d.monster("Cannon Soldier", 1);
        d.activate(1, cannon);
        pick(d, cannon);
        d.activate(0, sun);
        d.settle();
        assertEquals(8000, d.lp(0), "l'effet est annulé bien que Cannon Soldier ait quitté le Terrain");
        assertEquals(ZoneType.GRAVEYARD, zone(d, cannon));
    }

    @Test
    void cliffRecruitsInAttackPositionWhenSentFromTheField() {
        RealDuel d = turn(2);
        CardInstance cliff = d.monster("Naturia Cliff", 0, DEF), rock = d.deck("Naturia Rock", 0), big = d.deck("Naturia Bamboo Shoot", 0);
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(2);
        attack(d, gaia, cliff);
        fire(d, cliff);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rock));
        assertEquals(ATK, now(d, rock).position());
        assertEquals(ZoneType.DECK, zone(d, big));
    }

    @Test
    void tulipCheersOnOpponentSpellTrapActivations() {
        RealDuel d = turn(2);
        CardInstance tulip = d.monster("Naturia Tulip", 0), bean = d.monster("Naturia Beans", 0), beaver = d.monster(FILL, 0);
        d.activate(1, d.hand("Pot of Greed", 1));
        d.settle();
        assertEquals(1100, d.atk(tulip));
        assertEquals(600, d.atk(bean));
        assertEquals(1200, d.atk(beaver));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(600, d.atk(tulip));
        d.activate(0, d.hand("Pot of Greed", 0));
        d.settle();
        assertEquals(600, d.atk(tulip), "pas sur votre Magie");
    }

    @Test
    void barkionBanishesTwoCardsToNegateATrap() {
        RealDuel d = turn(3);
        CardInstance barkion = d.monster("Naturia Barkion", 0), jar = d.setCard("Jar of Greed", 1);
        CardInstance g1 = d.grave(FILL, 0), g2 = d.grave(FILL, 0);
        d.activate(0, d.hand("Pot of Greed", 0));
        d.activate(1, jar);
        int hand = d.handSize(1);
        d.activate(0, barkion);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, g1));
        assertEquals(ZoneType.BANISHED, zone(d, g2));
        assertEquals(hand, d.handSize(1));
    }

    @Test
    void horneedleTributesANaturiaToDestroyTheSpecialSummonedMonster() {
        RealDuel d = turn(2);
        CardInstance needle = d.monster("Naturia Horneedle", 0), bean = d.monster("Naturia Beans", 0), target = d.grave(FILL, 1);
        d.activate(1, d.hand("Monster Reborn", 1), target);
        fire(d, needle);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bean));
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, needle), "jamais lui-même");
    }

    @Test
    void fruitflyWiltsAndStealsAMonsterWithZeroDef() {
        RealDuel d = turn(3);
        CardInstance fly = d.monster("Naturia Fruitfly", 0);
        d.monster("Naturia Beans", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);                        // 1900 / 900
        assertEquals(1900 - 600, d.atk(foe));
        assertFalse(d.canUse(0, fly), "DEF non nulle");
        d.monster("Naturia Rock", 0);
        assertEquals(0, d.e.effectiveDef(d.e.state().card(foe.uid)));
        d.activate(0, fly, foe);
        d.settle();
        assertEquals(0, now(d, foe).controller());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1, now(d, foe).controller());
    }

    @Test
    void hydrangeaNeedsANaturiaEffectActivatedThisTurn() {
        RealDuel d = turn(2);
        CardInstance hydrangea = d.hand("Naturia Hydrangea", 0), antjaw = d.monster("Naturia Antjaw", 0);
        d.deck("Naturia Beans", 0);
        assertFalse(tryProcedure(d, 0, hydrangea));
        d.activate(1, d.hand("Monster Reborn", 1), d.grave(FILL, 1));
        fire(d, antjaw);
        d.settle();
        assertTrue(tryProcedure(d, 1, hydrangea) == false, "tour adverse : pas d'Invocation");

        RealDuel mine = turn(3);
        CardInstance h = mine.hand("Naturia Hydrangea", 0), fly = mine.monster("Naturia Fruitfly", 0);
        mine.monster("Naturia Beans", 0);
        mine.monster("Naturia Rock", 0);
        CardInstance weak = mine.monster("Gemini Elf", 1);                     // DEF 900 : 0 avec 3 Naturia
        assertFalse(tryProcedure(mine, 0, h));
        mine.activate(0, fly, weak);
        mine.settle();
        procedure(mine, 0, h);
        assertEquals(ZoneType.MONSTER_ZONE, zone(mine, h));
    }

    @Test
    void babyRocComesBackWhenDiscardedFromTheHand() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance roc = d.hand("Mist Valley Baby Roc", 0), raigeki = d.hand("Raigeki Break", 0);
        d.e.state().moveCard(raigeki, ZoneType.SPELL_TRAP_ZONE, 0, d.e.state().player(0).freeSpellTrapZone());
        now(d, raigeki).setFaceUp(false);
        now(d, raigeki).setTurnPlaced(0);
        CardInstance foe = d.monster(FILL, 1);
        d.activate(0, raigeki, foe);
        fire(d, roc);
        d.settle();
        if (d.decision() instanceof PendingDecision.SelectCards) option(d, 0);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, roc));
    }

    @Test
    void executorReturnsEveryFaceUpSpellTrapWhenNormalSummoned() {
        RealDuel d = turn(3);
        CardInstance executor = d.hand("Mist Valley Executor", 0), field = d.hand("Naturia Forest", 1), set = d.setCard("Jar of Greed", 1);
        CardInstance up = d.setCard("Messenger of Peace", 0);
        now(d, up).setFaceUp(true);
        d.e.state().moveCard(field, ZoneType.FIELD_ZONE, 1, 0);
        now(d, field).setFaceUp(true);
        normal(d, 0, executor, d.monster(FILL, 0));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, up));
        assertEquals(ZoneType.HAND, zone(d, field));
        assertEquals(1, now(d, field).controller());
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, set));
    }

    @Test
    void falconMustReturnACardToAttack() {
        RealDuel d = turn(3);
        CardInstance falcon = d.monster("Mist Valley Falcon", 0);
        d.toBattle(3);
        assertFalse(canAttack(d, falcon, null), "aucune autre carte à renvoyer");
        CardInstance jar = d.setCard("Jar of Greed", 0);
        direct(d, falcon);
        assertEquals(ZoneType.HAND, zone(d, jar));
        assertEquals(6000, d.lp(1));
    }

    @Test
    void apexAvianReturnsAMistValleyCardToNegate() {
        RealDuel d = turn(2);
        CardInstance apex = d.monster("Mist Valley Apex Avian", 0), roc = d.monster("Mist Valley Baby Roc", 0), pot = d.hand("Pot of Greed", 1);
        int hand = d.handSize(1);
        d.activate(1, pot);
        d.activate(0, apex, roc);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, roc));
        assertEquals(hand - 1, d.handSize(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, pot));

        RealDuel self = turn(2);
        CardInstance a2 = self.monster("Mist Valley Apex Avian", 0), p2 = self.hand("Pot of Greed", 1);
        int h2 = self.handSize(1);
        self.activate(1, p2);
        self.activate(0, a2, a2);
        self.settle();
        assertEquals(ZoneType.HAND, zone(self, a2), "peut se cibler lui-même");
        assertEquals(h2 - 1, self.handSize(1));
    }

    @Test
    void thunderLordReturnsACardForFiveHundredAtkOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance lord = d.monster("Mist Valley Thunder Lord", 0), jar = d.setCard("Jar of Greed", 0), other = d.setCard("Jar of Greed", 0);
        d.activate(0, lord, jar);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, jar));
        assertEquals(3100, d.atk(lord));
        assertFalse(d.canUse(0, lord), "une fois par tour");
        assertNotNull(other);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2600, d.atk(lord));
    }

    @Test
    void forestSearchesWhenYouNegateTheOpponentsActivation() {
        RealDuel d = turn(2);
        CardInstance forest = d.hand("Naturia Forest", 0);
        d.e.state().moveCard(forest, ZoneType.FIELD_ZONE, 0, 0);
        now(d, forest).setFaceUp(true);
        CardInstance beast = d.monster("Naturia Beast", 0), found = d.deck("Naturia Beans", 0), big = d.deck("Naturia Cliff", 0);
        d.activate(1, d.hand("Pot of Greed", 1));
        d.activate(0, beast);
        fire(d, forest);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, found));
        assertEquals(ZoneType.DECK, zone(d, big), "Niveau 3 ou moins");
    }

    @Test
    void luminousMossSilencesOpposingEffectMonsters() {
        RealDuel d = turn(3);
        CardInstance moss = d.setCard("Landoise's Luminous Moss", 0);
        d.monster("Naturia Beans", 0);
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 0), sangan = d.monster("Sangan", 1);
        d.activate(0, moss);
        d.settle();
        attack(d, gaia, sangan);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sangan));
        assertTrue(d.events(com.ygocraft.engine.event.DuelEvent.ChainLinkAdded.class).stream().noneMatch(e -> e.uid() == sangan.uid));

        RealDuel none = turn(3);
        assertFalse(none.canUse(0, none.hand("Landoise's Luminous Moss", 0)), "sans Naturia face recto");
    }

    @Test
    void miraclesWakeRevivesAMonsterDestroyedByBattleThisTurn() {
        RealDuel d = turn(2);
        CardInstance bean = d.monster(FILL, 0), gaia = d.monster("Gaia The Fierce Knight", 1), wake = d.setCard("Miracle's Wake", 0),
                old = d.grave("Gemini Elf", 0);
        assertFalse(d.canUse(0, wake));
        d.toBattle(2);
        attack(d, gaia, bean);
        d.passAll();
        d.untilOffered(0, wake);
        assertNotNull(old);
        d.activate(0, wake, bean);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bean));
    }
}
