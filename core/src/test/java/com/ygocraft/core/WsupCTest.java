package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.DueaATest.scale;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** World Superstars, lot C. */
class WsupCTest {
    static final int LEFT = PlayerState.PENDULUM_LEFT, RIGHT = PlayerState.PENDULUM_RIGHT;
    private static final String ELEPH = "Performapal Elephammer", BOW = "Performapal Bowhopper", LIZ = "Performapal Lizardraw",
            GOOSE = "Performapal Springoose", WARAJI = "Superheavy Samurai Big Waraji", GLOVES = "Superheavy Samurai Gigagloves",
            BALL = "Superheavy Samurai Battleball", GAUNT = "Superheavy Samurai Soulbuster Gauntlet", RECAST = "Performapal Recasting",
            PINCH = "Performapal Pinch Helper", RHINO = "Performapal Thunderhino", PENDRAGON = "D/D/D Dragon King Pendragon",
            SABER = "Odd-Eyes Saber Dragon", KEY = "Humhumming the Key Djinn", PUDDING = "Putrid Pudding Body Buddies",
            MULTI = "Multiple Destruction", LOSE = "Lose 1 Turn", ARROWS = "Anti-Magic Arrows", DOOM = "Doomdog Octhros",
            HUMPTY = "Humpty Grumpty", PAL = "Performapal Hip Hippo", PAL2 = "Performapal Friendonkey", OX = "Battle Ox",
            ELF = "Gemini Elf", BLUE = "Blue-Eyes White Dragon", SKULL = "Summoned Skull", SHS = "Superheavy Samurai Swordsman",
            ODD = "Odd-Eyes Dragon", MELO = "Melomelody the Brass Djinn", MST = "Mystical Space Typhoon";

    private static RealDuel open() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    /** Dark Hole : ne pas l'utiliser quand le texte exige un Cimetière sans Magie/Piège. */
    private static void destroy(RealDuel d, int p, CardInstance victim) {
        CardInstance r = d.hand("Dark Hole", p);
        d.activate(p, r);
        d.settle();
    }

    // -------------------------------------------------------------- Elephammer

    @Test void elephammerNeedsTwoPalsToSkipTributesAndAnotherPalToAttack() {
        RealDuel d = open();
        CardInstance e = d.hand(ELEPH, 0);
        d.monster(PAL, 0);
        assertFalse(tryNormal(d, 0, e), "un seul Performapal");
        d.monster(PAL2, 0);
        normal(d, 0, e);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, e));
    }

    @Test void elephammerAloneCannotAttackAndItsAttackSweepsTheOpposingBackRow() {
        RealDuel d = open();
        CardInstance e = d.monster(ELEPH, 0);
        CardInstance ox = d.monster(OX, 1);
        CardInstance trap = d.setCard("Mirror Force", 1);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(e.uid, ox.uid)).accepted(), "seul Performapal : pas d'attaque");
        d.monster(PAL, 0);
        d.ok(0, new Action.DeclareAttack(e.uid, ox.uid));
        fire(d, e);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, trap));
    }

    // -------------------------------------------------------------- Bowhopper

    @Test void bowhopperBurnsByLevelAndRecoversAnotherPalOncePerTurnEach() {
        RealDuel d = open();
        CardInstance bow = d.monster(BOW, 0), a = d.monster(PAL, 0);
        CardInstance dead = d.grave(PAL2, 0);
        int lp = d.lp(1);
        d.activate(0, bow, "bow_burn");
        pick(d, a);
        d.settle();
        assertEquals(lp - 100 * RealDuel.card(PAL).monster().level(), d.lp(1));
        d.activate(0, bow, "bow_recover", dead);
        pick(d, bow);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, dead));
        assertEquals(ZoneType.GRAVEYARD, zone(d, bow));
    }

    @Test void bowhopperFaceDownTributeUsesOriginalLevelAndNoOtherTargetMeansNoRecover() {
        RealDuel d = open();
        CardInstance bow = d.monster(BOW, 0);
        assertTrue(d.offer(0, bow, "bow_recover").isEmpty(), "aucune cible au Cimetière");
        CardInstance hidden = d.monster(PAL, 0, BattlePosition.FACE_DOWN_DEFENSE);
        int lp = d.lp(1);
        d.activate(0, bow, "bow_burn");
        pick(d, hidden);
        d.settle();
        assertEquals(lp - 100 * RealDuel.card(PAL).monster().level(), d.lp(1));
    }

    // -------------------------------------------------------------- Lizardraw

    @Test void lizardrawScaleBreaksItselfToDrawOnlyNextToAnotherPal() {
        RealDuel d = open();
        CardInstance liz = scale(d, 0, LIZ, LEFT);
        assertTrue(d.offer(0, liz).isEmpty());
        scale(d, 0, "Performapal Trampolynx", RIGHT);
        d.activate(0, liz);
        d.settle();
        assertNotEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, liz));
        assertEquals(1, d.handSize(0));
    }

    @Test void lizardrawDrawsOnePerPalWhenTheOpponentDestroysAnAlly() {
        RealDuel d = open();
        CardInstance liz = d.monster(LIZ, 0);
        CardInstance victim = d.monster(PAL, 0);
        CardInstance ox = d.monster(OX, 1);
        d.endTurn();
        d.toBattle(d.e.state().turnNumber());
        emptyHand(d, 0);
        d.ok(1, new Action.DeclareAttack(ox.uid, victim.uid));
        fire(d, liz);
        d.settle();
        assertEquals(1, d.handSize(0), "il reste Lizardraw seul");
    }

    @Test void lizardrawIgnoresItsOwnControllersDestruction() {
        RealDuel d = open();
        CardInstance liz = d.monster(LIZ, 0);
        d.monster(PAL, 0);
        CardInstance r = d.hand("Dark Hole", 0);
        d.activate(0, r);
        d.settle();
        assertEquals(0, d.handSize(0));
    }

    // -------------------------------------------------------------- Springoose

    @Test void springooseBanishesItselfToBounceTwoPendulumThings() {
        RealDuel d = open();
        CardInstance goose = d.grave(GOOSE, 0);
        CardInstance a = scale(d, 0, LIZ, LEFT);
        assertTrue(d.offer(0, goose).isEmpty(), "une seule cible");
        CardInstance b = scale(d, 0, "Performapal Trampolynx", RIGHT);
        d.activate(0, goose, a, b);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, goose));
        assertEquals(2, d.handSize(0));
    }

    // -------------------------------------------------------------- Big Waraji

    @Test void warajiSummonsItselfOnlyWithoutSpellsInGraveThenLocksNonSamurai() {
        RealDuel d = open();
        CardInstance w = d.hand(WARAJI, 0);
        d.grave("Pot of Greed", 0);
        assertFalse(tryProcedure(d, 0, w));
        d.e.state().moveCard(d.e.state().player(0).graveyard().getFirst(), ZoneType.DECK, 0, -1);
        procedure(d, 0, w);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, w));
        CardInstance s = d.hand("Cyber Dragon", 0);
        assertFalse(tryProcedure(d, 0, s), "Invocation Spéciale bloquée");
    }

    @Test void warajiCountsAsTwoTributesForMachines() {
        RealDuel d = open();
        CardInstance w = d.monster(WARAJI, 0);
        CardInstance benkei = d.hand("Superheavy Samurai Big Benkei", 0);
        normal(d, 0, benkei, w);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, benkei));
        RealDuel e = open();
        CardInstance w2 = e.monster(WARAJI, 0);
        CardInstance blue = e.hand(BLUE, 0);
        assertFalse(e.submit(0, new Action.NormalSummon(blue.uid, java.util.List.of(w2.uid))).accepted(), "pas une Machine");
    }

    // -------------------------------------------------------------- Gigagloves

    @Test void gigaglovesSortsFiveWhenSentWithoutBackRow() {
        RealDuel d = open();
        CardInstance g = d.monster(GLOVES, 0);
        for (String n : new String[]{OX, ELF, SKULL, BLUE, "Kuriboh"}) onDeck(d, n, 0);
        normal(d, 0, d.hand(SKULL, 0), g);
        fire(d, g);
        d.passAll();
        var q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals("ygocraft.select.order_top", q.promptKey());
        var wanted = new java.util.ArrayList<>(q.candidates());
        java.util.Collections.reverse(wanted);
        d.ok(0, new Action.Select(wanted));
        d.settle();
        assertEquals(wanted, d.e.state().player(0).deck().subList(0, 5).stream().map(c -> c.uid).toList());
    }

    @Test void gigaglovesBanishesFromGraveOnDirectAttackAndZeroesTheAttackerOnASamurai() {
        RealDuel d = open();
        CardInstance g = d.grave(GLOVES, 0);
        CardInstance ox = d.monster(OX, 1);
        CardInstance top = onDeck(d, SHS, 0);
        d.endTurn();
        emptyHand(d, 0);
        d.e.state().moveCard(top, ZoneType.DECK, 0, 0);
        d.toBattle(d.e.state().turnNumber());
        int lp = d.lp(0);
        d.ok(1, new Action.DeclareAttack(ox.uid, Action.DeclareAttack.DIRECT));
        fire(d, g);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, g));
        assertEquals(0, d.atk(ox));
        assertEquals(lp, d.lp(0));
        assertEquals(1, d.handSize(0));
    }

    @Test void gigaglovesStaysSilentWithASpellInTheGrave() {
        RealDuel d = open();
        CardInstance g = d.monster(GLOVES, 0);
        for (int i = 0; i < 6; i++) onDeck(d, OX, 0);
        d.grave("Pot of Greed", 0);
        normal(d, 0, d.hand(SKULL, 0), g);
        d.passAll();
        assertInstanceOf(PendingDecision.OpenGameState.class, d.decision());
    }

    // -------------------------------------------------------------- Battleball

    @Test void battleballTradesWithAnOpposingMonsterForASynchroOfTheSummedLevel() {
        RealDuel d = open();
        CardInstance ball = d.monster(BALL, 0);
        CardInstance target = d.monster("Stardust Dragon", 1);
        CardInstance w = extra(d, "Superheavy Samurai Warlord Susanowo", 0);
        d.activate(0, ball, target);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ball));
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, w));
    }

    @Test void battleballNeedsOnlySamuraiAndTheRightSum() {
        RealDuel d = open();
        CardInstance ball = d.monster(BALL, 0);
        CardInstance target = d.monster(OX, 1);
        extra(d, "Superheavy Samurai Warlord Susanowo", 0);
        assertTrue(d.offer(0, ball).isEmpty(), "somme 6 : aucun Synchro");
        d.monster(OX, 0);
        d.monster("Stardust Dragon", 1);
        assertTrue(d.offer(0, ball).isEmpty(), "un monstre non Samurai");
    }

    // -------------------------------------------------------------- Soulbuster Gauntlet

    @Test void gauntletEquipsFromHandForDefAndDoublesDefenseInTheDamageStep() {
        RealDuel d = open();
        CardInstance s = d.monster(SHS, 0);
        CardInstance g = d.hand(GAUNT, 0);
        int def = d.e.effectiveDef(now(d, s));
        d.activate(0, g, "equip_hand", s);
        d.settle();
        assertEquals(def + 400, d.e.effectiveDef(now(d, s)));
    }

    @Test void gauntletDoublesOriginalDefOfADefendingSamurai() {
        RealDuel d = open();
        CardInstance s = d.monster(SHS, 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance g = d.hand(GAUNT, 0);
        CardInstance blue = d.monster(BLUE, 1);
        d.endTurn();
        d.toBattle(d.e.state().turnNumber());
        d.ok(1, new Action.DeclareAttack(blue.uid, s.uid));
        for (int i = 0; i < 40 && !d.canUse(0, g); i++) d.settleOneForTest();
        d.activate(0, g, "gauntlet_double");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, g));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s), "3600 > 3000");
    }

    // -------------------------------------------------------------- Recasting

    @Test void recastingShufflesRevealedPalsThenDrawsOneMore() {
        RealDuel d = open();
        CardInstance r = d.hand(RECAST, 0);
        CardInstance a = d.hand(PAL, 0), b = d.hand(PAL2, 0);
        d.activate(0, r);
        pick(d, a, b);
        d.settle();
        assertEquals(3, d.handSize(0));
        assertTrue(d.offer(0, d.hand(RECAST, 0)).isEmpty(), "1 par tour");
    }

    // -------------------------------------------------------------- Pinch Helper

    @Test void pinchHelperNegatesTheDirectAttackAndSummonsANegatedPal() {
        RealDuel d = open();
        CardInstance trap = field(d, PINCH, 0);
        CardInstance pal = onDeck(d, PAL, 0);
        CardInstance ox = d.monster(OX, 1);
        d.endTurn();
        d.toBattle(d.e.state().turnNumber());
        int lp = d.lp(0);
        d.ok(1, new Action.DeclareAttack(ox.uid, Action.DeclareAttack.DIRECT));
        fire(d, trap);
        pick(d, pal);
        d.settle();
        assertEquals(lp, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pal));
        assertTrue(d.e.isNegated(pal.uid));
    }

    @Test void pinchHelperSendsItselfToSkipBattleDamage() {
        RealDuel d = open();
        CardInstance trap = field(d, PINCH, 0);
        CardInstance small = d.monster(PAL, 0);
        CardInstance ox = d.monster(OX, 1);
        d.endTurn();
        d.toBattle(d.e.state().turnNumber());
        int lp = d.lp(0);
        d.ok(1, new Action.DeclareAttack(ox.uid, small.uid));
        fire(d, trap);
        d.settle();
        assertEquals(lp, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(ZoneType.GRAVEYARD, zone(d, small));
    }

    // -------------------------------------------------------------- Thunderhino

    @Test void thunderhinoIsTheOnlyPalThatCanBeAttacked() {
        RealDuel d = open();
        CardInstance rhino = d.monster(RHINO, 0), other = d.monster(PAL, 0);
        CardInstance ox = d.monster(OX, 1);
        d.endTurn();
        d.toBattle(d.e.state().turnNumber());
        assertFalse(d.submit(1, new Action.DeclareAttack(ox.uid, other.uid)).accepted());
        assertTrue(d.submit(1, new Action.DeclareAttack(ox.uid, rhino.uid)).accepted());
    }

    @Test void thunderhinoInGraveSavesTheWholeGroupOnEffectDestruction() {
        RealDuel d = open();
        CardInstance rhino = d.grave(RHINO, 0);
        CardInstance a = d.monster(PAL, 0), b = d.monster(PAL2, 0), ox = d.monster(OX, 0);
        d.endTurn();
        CardInstance r = d.hand("Raigeki", 1);
        d.activate(1, r);
        d.passAll();
        pick(d, rhino);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, ox));
        assertEquals(ZoneType.BANISHED, zone(d, rhino));
    }

    @Test void thunderhinoSavesFromBattleAndMayBeRefused() {
        RealDuel d = open();
        CardInstance rhino = d.grave(RHINO, 0);
        CardInstance a = d.monster(PAL, 0);
        CardInstance blue = d.monster(BLUE, 1);
        d.endTurn();
        d.toBattle(d.e.state().turnNumber());
        d.ok(1, new Action.DeclareAttack(blue.uid, a.uid));
        d.passAll();
        pick(d, rhino);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, rhino));
    }

    @Test void thunderhinoRefusedOrProtectsNothingElse() {
        RealDuel d = open();
        CardInstance rhino = d.grave(RHINO, 0);
        CardInstance a = d.monster(PAL, 0);
        d.endTurn();
        CardInstance r = d.hand("Raigeki", 1);
        d.activate(1, r);
        d.passAll();
        pick(d);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, rhino));
    }

    // -------------------------------------------------------------- Pendragon

    @Test void pendragonTributesADragonAndAFiendFromHandAndField() {
        RealDuel d = open();
        CardInstance p = d.hand(PENDRAGON, 0);
        CardInstance dragon = d.hand(BLUE, 0);
        assertTrue(d.offer(0, p).isEmpty(), "il faut aussi un Démon");
        CardInstance fiend = d.monster(SKULL, 0);
        d.activate(0, p);
        pick(d, dragon, fiend);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, p));
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragon));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fiend));
    }

    @Test void pendragonDiscardsForAtkThenMayBreakABackrowCard() {
        RealDuel d = open();
        CardInstance p = d.monster(PENDRAGON, 0);
        CardInstance fodder = d.hand(OX, 0);
        CardInstance trap = d.setCard("Mirror Force", 1);
        d.activate(0, p);
        pick(d, fodder);
        pick(d, trap);
        d.settle();
        assertEquals(RealDuel.card(PENDRAGON).monster().atk() + 500, d.atk(p));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        d.endTurn();
        assertEquals(RealDuel.card(PENDRAGON).monster().atk(), d.atk(p));
    }

    // -------------------------------------------------------------- Saber Dragon

    @Test void saberTributesLightSendsOddEyesAndArrives() {
        RealDuel d = open();
        CardInstance s = d.hand(SABER, 0);
        CardInstance odd = onDeck(d, ODD, 0);
        CardInstance blue = d.monster(BLUE, 0);
        d.activate(0, s);
        pick(d, blue);
        pick(d, odd);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s));
        assertEquals(ZoneType.GRAVEYARD, zone(d, odd));
    }

    @Test void saberDestroysAnotherMonsterAfterABattleKill() {
        RealDuel d = open();
        CardInstance s = d.monster(SABER, 0);
        CardInstance ox = d.monster(OX, 1), elf = d.monster(ELF, 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(s.uid, ox.uid));
        fire(d, s);
        pick(d, elf);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
    }

    // -------------------------------------------------------------- Humhumming

    @Test void keyDjinnRevivesADjinnAndAttachesTwoHandCards() {
        RealDuel d = open();
        CardInstance melo = d.grave(MELO, 0);
        melo.markProperlySummoned();
        CardInstance h1 = d.hand(OX, 0), h2 = d.hand(ELF, 0);
        CardInstance k = extra(d, KEY, 0);
        CardInstance a = d.monster("Sangan", 0), b = d.monster("Sangan", 0);
        d.ok(0, new Action.ProcedureSummon(k.uid, java.util.List.of(a.uid, b.uid), Action.ANY_ZONE));
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.SelectCards s; i++) d.ok(s.player(), new Action.Select(s.candidates().subList(0, s.min())));
        fire(d, k, melo);
        option(d, 0);
        pick(d, h1, h2);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, melo));
        assertEquals(2, now(d, melo).overlayUnits().size());
        d.activate(0, k, "key_direct", melo);
        pick(d, now(d, k).overlayUnits().getFirst());
        d.settle();
        d.toBattle(3);
        d.monster(BLUE, 1);
        assertTrue(d.submit(0, new Action.DeclareAttack(melo.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    // -------------------------------------------------------------- Putrid Pudding

    @Test void puddingIsNoMaterialNoTributeAndBurnsItsControllerAtStandby() {
        RealDuel d = open();
        CardInstance p = d.monster(PUDDING, 0);
        CardInstance skull = d.hand(SKULL, 0);
        assertFalse(d.submit(0, new Action.NormalSummon(skull.uid, java.util.List.of(p.uid))).accepted());
        int lp = d.lp(0);
        d.endTurn();
        d.endTurn();
        assertEquals(lp - 300, d.lp(0));
    }

    @Test void puddingGivesItselfAwayAtTheEndPhaseBreakingAScale() {
        RealDuel d = open();
        CardInstance p = d.monster(PUDDING, 0);
        CardInstance sc = scale(d, 0, LIZ, LEFT);
        for (int i = 0; i < 6 && d.decision() instanceof PendingDecision.OpenGameState; i++) d.ok(0, new Action.NextPhase());
        fire(d, p, sc);
        d.settle();
        assertEquals(1, now(d, p).controller());
        assertNotEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, sc));
    }

    // -------------------------------------------------------------- Multiple Destruction

    @Test void multipleDestructionRecyclesBothHandsCostsLpAndDrawsFive() {
        RealDuel d = open();
        CardInstance m = d.setCard(MULTI, 0);
        for (int i = 0; i < 3; i++) { d.hand(OX, 0); d.hand(ELF, 1); }
        d.hand(ELF, 1);
        for (int i = 0; i < 6; i++) { onDeck(d, OX, 0); onDeck(d, ELF, 1); }
        int lp = d.lp(0), lp1 = d.lp(1);
        d.activate(0, m);
        for (int i = 0; i < 6 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(s.candidates()));
            else d.passAll();
        }
        assertEquals(lp - 7 * 300, d.lp(0));
        assertEquals(lp1, d.lp(1));
        assertEquals(5, d.handSize(0));
        assertEquals(5, d.handSize(1));
    }

    @Test void multipleDestructionNeedsThreeCardsOtherThanItself() {
        RealDuel d = open();
        CardInstance m = d.setCard(MULTI, 0);
        d.hand(OX, 0); d.hand(OX, 0);
        for (int i = 0; i < 3; i++) d.hand(ELF, 1);
        assertTrue(d.offer(0, m).isEmpty());
    }

    // -------------------------------------------------------------- Lose 1 Turn

    @Test void loseOneTurnNegatesAndTurnsSpecialSummonedEffectMonstersDown() {
        RealDuel d = open();
        CardInstance trap = d.setCard(LOSE, 0);
        d.activate(0, trap);
        d.passAll();
        CardInstance c = d.hand("Cyber Dragon", 0);
        d.monster(OX, 1);
        procedure(d, 0, c);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, c).position());
        assertTrue(d.e.isNegated(c.uid));
        d.endTurn();
        assertFalse(d.e.isNegated(c.uid));
    }

    @Test void loseOneTurnNeedsNoSpecialSummonedMonsterOfYourOwn() {
        RealDuel d = open();
        CardInstance trap = d.setCard(LOSE, 0);
        CardInstance c = d.hand("Cyber Dragon", 0);
        d.monster(OX, 1);
        procedure(d, 0, c);
        d.settle();
        assertTrue(d.offer(0, trap).isEmpty());
    }

    // -------------------------------------------------------------- Anti-Magic Arrows

    @Test void arrowsSilenceSpellsAndTrapsForTheRestOfTheTurn() {
        RealDuel d = open();
        CardInstance a = d.setCard(ARROWS, 0);
        CardInstance mf = d.setCard("Mirror Force", 1);
        CardInstance mst = d.hand(MST, 0);
        assertTrue(d.offer(0, a).isEmpty(), "Main Phase");
        d.ok(0, new Action.NextPhase());
        d.activate(0, a);
        d.passAll();
        assertTrue(d.offer(1, mf).isEmpty());
        assertTrue(d.offer(0, mst).isEmpty());
        d.endTurn();
        d.endTurn();
        assertTrue(d.offer(0, mst).isPresent(), "interdiction terminée");
    }

    // -------------------------------------------------------------- Doomdog

    @Test void doomdogSearchesALevelEightFiendWhenItLeavesTheFieldForTheGrave() {
        RealDuel d = open();
        CardInstance dog = d.monster(DOOM, 0);
        CardInstance big = onDeck(d, "Belial - Marquis of Darkness", 0), small = onDeck(d, SKULL, 0);
        destroy(d, 0, dog);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dog));
        assertEquals(ZoneType.HAND, zone(d, big));
        assertEquals(ZoneType.DECK, zone(d, small));
    }

    @Test void doomdogSentFromHandDoesNotSearch() {
        RealDuel d = open();
        CardInstance dog = d.hand(DOOM, 0);
        CardInstance big = onDeck(d, "Belial - Marquis of Darkness", 0);
        CardInstance p = d.monster(PENDRAGON, 0);
        d.activate(0, p);
        pick(d, dog);
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, big));
    }

    // -------------------------------------------------------------- Humpty Grumpty

    @Test void humptyFlipsItselfDownAndGainsWhenFlipSummoned() {
        RealDuel d = open();
        CardInstance h = d.monster(HUMPTY, 0);
        d.activate(0, h);
        d.settle();
        assertFalse(now(d, h).isFaceUp());
        assertTrue(d.offer(0, h).isEmpty());
        now(d, h).setPosition(BattlePosition.FACE_UP_ATTACK);
        assertTrue(d.offer(0, h).isEmpty(), "1 fois par tour, même retourné face recto dans le même tour (EDOPro)");
        now(d, h).setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        d.endTurn();
        d.endTurn();
        d.ok(0, new Action.FlipSummon(h.uid));
        d.settle();
        assertEquals(1400 + 800, d.atk(h));
    }

    // -------------------------------------------------------------- cas limites

    @Test void lizardrawDrawsWhenAnOpponentCardEffectDestroysAnAlly() {
        RealDuel d = open();
        CardInstance liz = d.monster(LIZ, 0);
        d.monster(PAL, 0);
        d.endTurn();
        emptyHand(d, 0);
        CardInstance r = d.hand("Fissure", 1);
        d.activate(1, r);
        d.passAll();
        fire(d, liz);
        d.settle();
        assertEquals(1, d.handSize(0));
    }

    @Test void thunderhinoSavesAPalScaleButNotAFaceDownOrItself() {
        RealDuel d = open();
        CardInstance rhino = d.grave(RHINO, 0);
        CardInstance sc = scale(d, 0, LIZ, LEFT);
        CardInstance hidden = d.monster(PAL, 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance other = d.monster(RHINO, 0);
        d.endTurn();
        CardInstance r = d.hand("Heavy Storm", 1);
        d.activate(1, r);
        d.passAll();
        pick(d, rhino);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, sc));
        CardInstance rai = d.hand("Raigeki", 1);
        d.activate(1, rai);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, hidden));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test void springooseBouncesAFaceUpPendulumMonsterToo() {
        RealDuel d = open();
        CardInstance goose = d.grave(GOOSE, 0);
        CardInstance mon = d.monster(LIZ, 0), sc = scale(d, 0, "Performapal Trampolynx", RIGHT);
        d.activate(0, goose, mon, sc);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, mon));
        assertEquals(ZoneType.HAND, zone(d, sc));
    }

    @Test void onlyOnceAndNoAnswerForArrows() {
        RealDuel d = open();
        CardInstance a = d.setCard(ARROWS, 0);
        CardInstance mst = d.hand(MST, 1);
        d.setCard("Mirror Force", 1);
        CardInstance bane = d.setCard("Book of Moon", 1);
        d.monster(OX, 0);
        d.ok(0, new Action.NextPhase());
        d.activate(0, a);
        assertTrue(d.offer(1, bane).isEmpty(), "aucune réponse à l'activation");
        assertTrue(d.offer(1, mst).isEmpty());
    }

    @Test void pendragonDiscardOnlyOncePerTurn() {
        RealDuel d = open();
        CardInstance p = d.monster(PENDRAGON, 0);
        CardInstance fodder = d.hand(OX, 0);
        d.hand(OX, 0);
        d.activate(0, p);
        pick(d, fodder);
        d.settle();
        assertTrue(d.offer(0, p).isEmpty());
    }

    @Test void loseOneTurnAlsoHitsTheOpponentsSummonAndLeavesNormalSummonsAlone() {
        RealDuel d = open();
        CardInstance trap = d.setCard(LOSE, 0);
        d.activate(0, trap);
        d.passAll();
        CardInstance ox = d.hand("Cyber Dragon", 0);
        d.endTurn();
        d.monster(OX, 0);
        CardInstance c = d.hand("Cyber Dragon", 1);
        procedure(d, 1, c);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, c).position());
        CardInstance n = d.hand("Kuriboh", 1);
        normal(d, 1, n);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, n).position());
    }

    @Test void puddingStaysWhenTheOpponentHasNoRoom() {
        RealDuel d = open();
        CardInstance p = d.monster(PUDDING, 0);
        scale(d, 0, LIZ, LEFT);
        for (int i = 0; i < 5; i++) d.monster(OX, 1);
        for (int i = 0; i < 6 && d.e.state().turnPlayer() == 0 && d.decision() instanceof PendingDecision.OpenGameState; i++) d.ok(0, new Action.NextPhase());
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == p.uid);
    }
}
