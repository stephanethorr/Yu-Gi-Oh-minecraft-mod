package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** The New Challengers, lot F : une carte = au moins un test de comportement. */
class NechFTest {
    static final String RUBIC = "Rubic, Malebranche of the Burning Abyss", ALICH = "Alich, Malebranche of the Burning Abyss",
            CALCAB = "Calcab, Malebranche of the Burning Abyss", VIRGIL = "Virgil, Rock Star of the Burning Abyss",
            LAKE = "Fire Lake of the Burning Abyss", MID = "U.A. Midfielder", KEEPER = "U.A. Goalkeeper",
            JERSEY = "U.A. Powered Jersey", BEYOND = "Number 39: Utopia Beyond", HOPE = "CXyz Barian Hope",
            DRAGON = "Number 99: Utopic Dragon", CURSED = "Cursed Bamboo Sword", GOLDEN = "Golden Bamboo Sword",
            FAWN = "Valerifawn, Mystical Beast of the Forest", SPIDER = "Block Spider", SCOLD = "Solemn Scolding",
            DENKO = "Denko Sekka", TACTICS = "Xyz Change Tactics", UTOPIA = "Number 39: Utopia";

    static boolean offered(RealDuel d, CardInstance c) {
        return d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == c.uid;
    }

    private static RealDuel start() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    /** Envoie au Cimetière par un effet (Foolish Burial depuis le Deck). */
    private static void bury(RealDuel d, CardInstance inDeck) {
        d.activate(0, d.hand("Foolish Burial", 0));
        d.passThenPick(inDeck);
        d.passAll();
    }

    // ---------------------------------------------------------------- Burning Abyss

    @Test
    void rubicSummonsItselfOnlyWithoutSpellTrapsAndDiesBesideOtherMonsters() {
        RealDuel d = start();
        var a = d.hand(RUBIC, 0);
        var b = d.hand(RUBIC, 0);
        var trap = d.setCard("Mirror Force", 0);
        assertFalse(d.canUse(0, a), "une Magie/Piège contrôlée");
        d.e.state().moveCard(trap, ZoneType.GRAVEYARD, 0, -1);
        d.activate(0, a);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertFalse(d.canUse(0, b), "1 fois par tour");
        normal(d, 0, d.hand("Beaver Warrior", 0));
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
    }

    @Test
    void rubicIsOnlyMaterialForBurningAbyssSynchros() {
        RealDuel d = start();
        var rubic = d.monster(RUBIC, 0);
        var other = d.monster("Graff, Malebranche of the Burning Abyss", 0);
        var goyo = extra(d, "Goyo Guardian", 0);
        var virgil = extra(d, VIRGIL, 0);
        assertNotNull(d.whySynchro(goyo, rubic, other));
        d.synchro(0, virgil, rubic, other);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, virgil));
    }

    @Test
    void alichNegatesAFaceUpMonsterAndSharesItsOncePerTurnWithTheHandSummon() {
        RealDuel d = start();
        var alich = d.deck(ALICH, 0);
        var second = d.hand(ALICH, 0);
        var foe = d.monster("Jinzo", 1);
        bury(d, alich);
        assertTrue(offered(d, alich));
        fire(d, alich, foe);
        d.settle();
        assertTrue(JotlATest.negated(d, now(d, foe)));
        assertFalse(d.canUse(0, second), "1 seul des effets par tour");
        d.endTurn();
        assertFalse(JotlATest.negated(d, now(d, foe)), "jusqu'à la fin du tour");
    }

    @Test
    void alichHandSummonBlocksItsGraveEffect() {
        RealDuel d = start();
        var first = d.hand(ALICH, 0);
        var buried = d.deck(ALICH, 0);
        d.monster("Jinzo", 1);
        d.activate(0, first);
        d.settle();
        bury(d, buried);
        assertFalse(offered(d, buried));
    }

    @Test
    void calcabReturnsASetSpellTrapOnly() {
        RealDuel d = start();
        var calcab = d.deck(CALCAB, 0);
        var set = d.setCard("Mirror Force", 1);
        var faceUp = field(d, "Swords of Revealing Light", 1);
        var mine = d.setCard("Trap Hole", 0);
        bury(d, calcab);
        fire(d, calcab, set);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, set));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, faceUp));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine));
    }

    @Test
    void calcabNotOfferedWithoutSetCards() {
        RealDuel d = start();
        var calcab = d.deck(CALCAB, 0);
        bury(d, calcab);
        assertFalse(offered(d, calcab));
    }

    @Test
    void virgilShufflesFromFieldOrGraveAndDrawsWhenDestroyed() {
        RealDuel d = start();
        var virgil = d.summonedMonster(VIRGIL, 0);
        var cost = d.hand(RUBIC, 0);
        var dead = d.grave("Jinzo", 1);
        var mine = d.grave("Beaver Warrior", 0);
        assertThrows(Throwable.class, () -> d.activate(0, virgil, mine), "seulement l'adversaire");
        d.activate(0, virgil, dead);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertNull(d.e.state().card(dead.uid));
        assertTrue(d.e.state().player(1).deck().stream().anyMatch(c -> c.data.name().equals("Jinzo")));
        d.hand(ALICH, 0);
        assertFalse(d.canUse(0, virgil), "1 fois par tour");
        int before = d.handSize(0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        assertTrue(offered(d, virgil));
        fire(d, virgil);
        d.settle();
        assertEquals(before + 1, d.handSize(0));
    }

    @Test
    void virgilNeedsABurningAbyssCardAndOnlyOneCanBeControlled() {
        RealDuel d = start();
        var virgil = d.summonedMonster(VIRGIL, 0);
        d.monster("Jinzo", 1);
        d.hand("Beaver Warrior", 0);
        assertFalse(d.canUse(0, virgil));
        var tuner = d.monster(RUBIC, 0);
        var other = d.monster("Graff, Malebranche of the Burning Abyss", 0);
        assertNotNull(d.whySynchro(extra(d, VIRGIL, 0), tuner, other));
    }

    @Test
    void fireLakeSendsTwoAndDestroysUpToThree() {
        RealDuel d = start();
        var a = d.monster(RUBIC, 0);
        var b = d.monster("Graff, Malebranche of the Burning Abyss", 0);
        var x = d.monster("Celtic Guardian", 1);
        var y = d.setCard("Trap Hole", 1);
        var lake = d.setCard(LAKE, 0);
        d.activate(0, lake, x, y);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, x));
        assertEquals(ZoneType.GRAVEYARD, zone(d, y));
    }

    @Test
    void fireLakeNeedsTwoBurningAbyssAndATargetLeft() {
        RealDuel d = start();
        d.monster(RUBIC, 0);
        var lake = d.setCard(LAKE, 0);
        d.monster("Celtic Guardian", 1);
        assertFalse(d.canUse(0, lake), "1 seul monstre Abysses Ardents");
        var s = start();
        s.monster(RUBIC, 0);
        s.monster("Graff, Malebranche of the Burning Abyss", 0);
        assertFalse(s.canUse(0, s.setCard(LAKE, 0)), "rien d'autre à cibler après le coût");
    }

    // ---------------------------------------------------------------- U.A.

    @Test
    void midfielderProcedureReturnsAUaMonsterOncePerTurn() {
        RealDuel d = start();
        var slugger = d.monster("U.A. Mighty Slugger", 0);
        var mid = d.hand(MID, 0);
        procedure(d, 0, mid, slugger);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mid));
        assertEquals(ZoneType.HAND, zone(d, slugger));
        var again = d.hand(MID, 0);
        assertFalse(tryProcedure(d, 0, again, now(d, mid)), "1 fois par tour");
    }

    @Test
    void midfielderSwapsAUaMonsterDuringEitherTurn() {
        RealDuel d = start();
        var mid = d.monster(MID, 0);
        var out = d.monster("U.A. Mighty Slugger", 0);
        var sameName = d.hand("U.A. Mighty Slugger", 0);
        assertFalse(d.canUse(0, mid), "il faut un nom différent en main");
        var in = d.hand(KEEPER, 0);
        d.endTurn();
        d.untilOffered(0, mid);
        d.activate(0, mid, out);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, out));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, in));
        assertEquals(ZoneType.HAND, zone(d, sameName));
    }

    @Test
    void goalkeeperProtectsOnceDuringTheOpponentTurn() {
        RealDuel d = start();
        var keeper = d.monster(KEEPER, 0);
        assertFalse(d.canUse(0, keeper), "pas à son tour");
        d.endTurn();
        d.untilOffered(0, keeper);
        d.activate(0, keeper, keeper);
        d.settle();
        d.advanceTo(d.e.state().turnNumber(), Phase.MAIN2);
        d.activate(1, d.hand("Dark Hole", 1));
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, keeper));
        d.activate(1, d.hand("Dark Hole", 1));
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, keeper), "une seule fois");
    }

    private static CardInstance wear(RealDuel d, CardInstance holder) {
        var jersey = d.hand(JERSEY, 0);
        d.activate(0, jersey, holder);
        d.settle();
        return jersey;
    }

    @Test
    void jerseyBoostsDoublesDamageAndGivesASecondAttack() {
        RealDuel d = start();
        var slugger = d.monster("U.A. Mighty Slugger", 0);
        int atk = d.atk(slugger);
        var jersey = wear(d, slugger);
        assertEquals(atk + 1000, d.atk(slugger));
        var foe = d.monster("Beaver Warrior", 1);
        int lp = d.lp(1);
        attack(d, slugger, foe);
        d.toTrigger(jersey);
        fire(d, jersey);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(lp - 2 * (atk + 1000 - 1200), d.lp(1));
        int lp2 = d.lp(1);
        attack(d, slugger, null);
        d.settle();
        assertEquals(lp2 - (atk + 1000), d.lp(1), "2e attaque ; attaque directe non doublée");
    }

    @Test
    void jerseyRefusesNonUaBanishesInStandbyAndReturnsWhenTheMonsterIsBounced() {
        RealDuel d = start();
        d.monster("Jinzo", 0);
        assertFalse(d.canUse(0, d.hand(JERSEY, 0)));
        var slugger = d.monster("U.A. Mighty Slugger", 0);
        var jersey = wear(d, slugger);
        var keeper = d.hand(KEEPER, 0);
        procedure(d, 0, keeper, slugger);
        d.passAll();
        assertTrue(offered(d, jersey), "retour en main proposé");
        fire(d, jersey);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, jersey));
        RealDuel s = start();
        var held = s.monster("U.A. Mighty Slugger", 0);
        var j = wear(s, held);
        s.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(s, held));
        assertEquals(ZoneType.GRAVEYARD, zone(s, j));
    }

    @Test
    void jerseyNotReturnedWhenDestroyedOtherwise() {
        RealDuel d = start();
        var slugger = d.monster("U.A. Mighty Slugger", 0);
        var jersey = wear(d, slugger);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), jersey);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, jersey));
        assertFalse(offered(d, jersey));
    }

    // ---------------------------------------------------------------- Xyz

    @Test
    void utopiaBeyondZeroesOpposingMonstersAndSwapsAnXyz() {
        RealDuel d = start();
        var foe = d.monster("Jinzo", 1);
        var a = d.monster("Jinzo", 0);
        var b = d.monster("Jinzo", 0);
        var beyond = extra(d, BEYOND, 0);
        procedure(d, 0, beyond, a, b);
        d.settle();
        assertEquals(0, d.atk(foe));
        var utopia = d.grave(UTOPIA, 0);
        utopia.markProperlySummoned();
        int lp = d.lp(0);
        d.activate(0, beyond, now(d, beyond), utopia);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, beyond));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, utopia));
        assertEquals(lp + 1250, d.lp(0));
        assertEquals(0, d.atk(foe), "l'ATK reste à 0");
    }

    private CardInstance barian(RealDuel d) {
        var base = d.summonedMonster("Number C101: Silent Honor DARK", 0);
        var hope = extra(d, HOPE, 0);
        procedure(d, 0, hope, base);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hope));
        return hope;
    }

    @Test
    void barianHopeGoesOnTopOfANumberC101To107AndCopiesANumberUntilTheNextOpposingEndPhase() {
        RealDuel d = start();
        var hope = barian(d);
        assertEquals(1000, d.atk(hope), "1 matériel");
        var number = d.grave(UTOPIA, 0);
        d.activate(0, hope, number);
        d.settle();
        assertEquals(UTOPIA, now(d, hope).data.name());
        assertEquals(1000, d.atk(hope), "le bonus reste");
        d.endTurn();
        assertEquals(UTOPIA, now(d, hope).data.name(), "jusqu'à la End Phase adverse");
        var foe = d.monster("Jinzo", 1);
        d.toBattle(d.e.state().turnNumber());
        d.ok(1, new Action.DeclareAttack(foe.uid, hope.uid));
        fire(d, hope);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hope), "effet d'origine de Utopie : annule l'attaque");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(HOPE, now(d, hope).data.name());
    }

    @Test
    void barianHopeRejectsOtherNumbersAsMaterial() {
        RealDuel d = start();
        var base = d.summonedMonster(UTOPIA, 0);
        assertFalse(tryProcedure(d, 0, extra(d, HOPE, 0), base));
    }

    @Test
    void utopicDragonNeedsARankUpDiscardOnTopOfUtopia() {
        RealDuel d = start();
        var utopia = d.summonedMonster(UTOPIA, 0);
        var dragon = extra(d, DRAGON, 0);
        assertFalse(tryProcedure(d, 0, dragon, utopia), "aucune Magie-Rang-Plus en main");
        var rum = d.hand("Rank-Up-Magic Barian's Force", 0);
        assertFalse(tryProcedure(d, 0, dragon, utopia), "il faut désigner la Magie à défausser");
        procedure(d, 0, dragon, utopia, rum);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertEquals(ZoneType.GRAVEYARD, zone(d, rum));
        assertEquals(ZoneType.OVERLAY, zone(d, utopia));
    }

    @Test
    void utopicDragonRevivesANumberNegated() {
        RealDuel d = start();
        var dragon = d.summonedMonster(DRAGON, 0);
        var number = d.grave(UTOPIA, 0);
        number.markProperlySummoned();
        d.activate(0, dragon, number);
        d.settle();
        assertEquals(DEF, now(d, number).position());
        assertTrue(JotlATest.negated(d, now(d, number)));
        assertFalse(d.canUse(0, dragon), "1 fois par tour");
    }

    @Test
    void utopicDragonNegatesAMonsterEffectTargetingIt() {
        RealDuel d = start();
        var dragon = d.summonedMonster(DRAGON, 0);
        var unit = d.grave("Jinzo", 0);
        d.e.state().moveCard(unit, ZoneType.OVERLAY, 0, dragon.uid);
        var alich = d.deck(ALICH, 1);
        d.endTurn();
        d.activate(1, d.hand("Foolish Burial", 1));
        d.passThenPick(alich);
        d.passAll();
        fire(d, alich, dragon);
        d.windowFor(0);
        d.activate(0, dragon);
        d.settle();
        assertFalse(JotlATest.negated(d, now(d, dragon)));
        assertEquals(0, now(d, dragon).overlayUnits().size());
    }

    // ---------------------------------------------------------------- autres

    @Test
    void cursedBambooReturnsAnotherSwordForADirectAttackAndSearchesWhenSent() {
        RealDuel d = start();
        var mon = d.monster("Beaver Warrior", 0);
        var cursed = d.hand(CURSED, 0);
        d.activate(0, cursed, mon);
        d.settle();
        assertEquals(1200, d.atk(mon));
        assertFalse(d.canUse(0, cursed), "aucune autre Épée de Bambou");
        var golden = field(d, "Broken Bamboo Sword", 0);
        d.monster("Jinzo", 1);
        d.activate(0, cursed, golden);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, golden));
        int lp = d.lp(1);
        attack(d, mon, null);
        d.settle();
        assertEquals(lp - 1200, d.lp(1));
        var found = d.deck(GOLDEN, 0);
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), cursed);
        d.passAll();
        assertTrue(offered(d, cursed));
        fire(d, cursed);
        d.passThenPick(found);
        assertEquals(ZoneType.HAND, zone(d, found));
    }

    @Test
    void valerifawnDiscardsToSummonASmallBeastSetOrInAttack() {
        RealDuel d = start();
        var fawn = d.monster(FAWN, 0);
        var cost = d.hand("Jinzo", 0);
        var beast = d.grave("Des Koala", 0);
        assertFalse(d.canUse(0, fawn), "Des Koala est Niveau 3");
        var rabbit = d.grave("Nimble Momonga", 0);
        var fawn2 = d.grave(FAWN, 0);
        assertThrows(Throwable.class, () -> d.activate(0, fawn, fawn2), "pas un homonyme");
        d.activate(0, fawn, rabbit);
        pick(d, cost);
        option(d, 1);
        d.settle();
        assertEquals(DOWN, now(d, rabbit).position());
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
    }

    @Test
    void blockSpiderCoversOtherInsectsAndFetchesAnotherSpider() {
        RealDuel d = start();
        var spider = d.hand(SPIDER, 0);
        var copy = d.deck(SPIDER, 0);
        var bug = d.monster("Basic Insect", 0);
        var grave = d.grave(SPIDER, 0);
        d.activate(0, d.hand("Monster Reborn", 0), grave);
        option(d, 0);
        d.passAll();
        fire(d, grave);
        pick(d, copy);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, copy));
        var foe = d.monster("Jinzo", 1);
        d.e.state().moveCard(copy, ZoneType.GRAVEYARD, 0, -1);
        d.e.state().moveCard(spider, ZoneType.DECK, 0, -1);
        d.endTurn();
        d.toBattle(d.e.state().turnNumber());
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, bug.uid)).accepted(), "Insecte protégé");
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT)).accepted());
        assertTrue(d.submit(1, new Action.DeclareAttack(foe.uid, grave.uid)).accepted(), "Araignée Bloc attaquable");
    }

    @Test
    void solemnScoldingNegatesSummonsSpellsAndMonsterEffects() {
        RealDuel d = start();
        var scold = d.setCard(SCOLD, 0);
        d.endTurn();
        var foe = d.hand("Beaver Warrior", 1);
        normal(d, 1, foe);
        d.windowFor(0);
        int lp = d.lp(0);
        d.activate(0, scold);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(lp - 3000, d.lp(0));

        RealDuel s = start();
        var trap = s.setCard(SCOLD, 0);
        var mine = s.monster("Celtic Guardian", 0);
        s.endTurn();
        var hole = s.hand("Dark Hole", 1);
        s.activate(1, hole);
        s.windowFor(0);
        s.activate(0, trap);
        s.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(s, mine));

        RealDuel m = start();
        var t = m.setCard(SCOLD, 0);
        var alich = m.deck(ALICH, 1);
        var target = m.monster("Celtic Guardian", 0);
        m.endTurn();
        m.activate(1, m.hand("Foolish Burial", 1));
        m.passThenPick(alich);
        fire(m, alich, target);
        m.windowFor(0);
        m.activate(0, t);
        m.settle();
        assertFalse(JotlATest.negated(m, now(m, target)));
    }

    @Test
    void solemnScoldingNeedsToBeTheOnlySetCardAndEnoughLifePoints() {
        RealDuel d = start();
        var scold = d.setCard(SCOLD, 0);
        d.setCard("Trap Hole", 0);
        d.monster("Celtic Guardian", 0);
        d.endTurn();
        d.activate(1, d.hand("Dark Hole", 1));
        d.windowFor(0);
        assertFalse(d.canUse(0, scold), "une autre carte Posée");
        RealDuel s = start();
        var t = s.setCard(SCOLD, 0);
        setLifePoints(s, 0, 3000);
        s.monster("Celtic Guardian", 0);
        s.endTurn();
        s.activate(1, s.hand("Dark Hole", 1));
        s.windowFor(0);
        assertFalse(s.canUse(0, t));
    }

    @Test
    void denkoSekkaStopsSettingAndSetActivationsWhileYouHaveNoSetCard() {
        RealDuel d = start();
        d.monster(DENKO, 0);
        var theirs = d.setCard("Mystical Space Typhoon", 1);
        var mine = d.hand("Trap Hole", 0);
        assertFalse(d.submit(0, new Action.SetSpellTrap(mine.uid)).accepted());
        assertFalse(d.canUse(1, theirs), "carte Posée non activable");
        var hand = d.hand("Pot of Greed", 0);
        assertTrue(d.canUse(0, hand), "activation depuis la main permise");
        d.setCard("Trap Hole", 0);
        assertTrue(d.submit(0, new Action.SetSpellTrap(mine.uid)).accepted(), "avec une Posée à soi, tout revient");
    }

    @Test
    void denkoSekkaCannotBeSpecialSummoned() {
        RealDuel d = start();
        var denko = d.grave(DENKO, 0);
        var reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.canUse(0, reborn));
        assertEquals(ZoneType.GRAVEYARD, zone(d, denko));
    }

    @Test
    void xyzChangeTacticsDrawsForA500LifePointPayment() {
        RealDuel d = start();
        var tactics = d.hand(TACTICS, 0);
        d.activate(0, tactics);
        d.settle();
        assertFalse(d.canUse(0, d.hand(TACTICS, 0)), "1 seul");
        var a = d.monster("Celtic Guardian", 0);
        var b = d.monster("Celtic Guardian", 0);
        var utopia = extra(d, UTOPIA, 0);
        int lp = d.lp(0), hand = d.handSize(0);
        procedure(d, 0, utopia, a, b);
        d.passAll();
        assertTrue(offered(d, tactics));
        fire(d, tactics);
        d.settle();
        assertEquals(lp - 500, d.lp(0));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void uaCardsNeverTargetAUaSpellAsAMonster() {
        RealDuel d = start();
        var slugger = d.monster("U.A. Mighty Slugger", 0);
        wear(d, slugger);
        var keeper = d.monster(KEEPER, 0);
        var stadium = field(d, "U.A. Stadium", 0);
        d.endTurn();
        d.untilOffered(0, keeper);
        assertThrows(Throwable.class, () -> d.activate(0, keeper, stadium));
    }

    @Test
    void barianHopeCopyEndsWhenTurnedFaceDown() {
        RealDuel d = start();
        var hope = barian(d);
        var number = d.grave(UTOPIA, 0);
        d.activate(0, hope, number);
        d.settle();
        now(d, hope).setPosition(DOWN);
        assertEquals(HOPE, now(d, hope).data.name());
    }

    @Test
    void utopiaBeyondSwapNeedsBothTargets() {
        RealDuel d = start();
        var beyond = d.summonedMonster(BEYOND, 0);
        d.e.state().moveCard(d.grave("Jinzo", 0), ZoneType.OVERLAY, 0, beyond.uid);
        assertFalse(d.canUse(0, beyond), "aucun monstre Utopie au Cimetière");
        d.grave(UTOPIA, 0).markProperlySummoned();
        assertTrue(d.canUse(0, beyond));
    }

    @Test
    void utopicDragonAlsoUsesThreeLevelTenMonstersWithoutDiscarding() {
        RealDuel d = start();
        var rum = d.hand("Rank-Up-Magic Barian's Force", 0);
        var utopia = d.summonedMonster(UTOPIA, 0);
        assertFalse(tryProcedure(d, 0, extra(d, DRAGON, 0), now(d, utopia), rum, d.monster("Jinzo", 0)), "un seul monstre Utopie");
        assertEquals(ZoneType.HAND, zone(d, rum));
    }
}
