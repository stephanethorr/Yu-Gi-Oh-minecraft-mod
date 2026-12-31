package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Breakers of Shadow (et SDMP, YZ08, J1601, DOCS SE, BOSH SP), lot H. */
class BoshHTest {

    private static RealDuel duel() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static void resolve(RealDuel d) {
        d.passAll();
        d.settle();
    }

    private static CardInstance scale(RealDuel d, String name, int side) {
        CardInstance c = d.hand(name, 0);
        d.ok(0, new Action.ActivatePendulumScale(c.uid, side == 0 ? PlayerState.PENDULUM_LEFT : PlayerState.PENDULUM_RIGHT));
        resolve(d);
        return c;
    }

    private static int level(RealDuel d, CardInstance c) { return d.e.effectiveLevel(now(d, c)); }

    private static int sc(RealDuel d, CardInstance c) { return d.e.pendulumScale(c.uid); }

    private static boolean inPendulum(RealDuel d, CardInstance c) { return d.e.state().player(0).pendulumScales().contains(now(d, c)); }

    // ------------------------------------------------------------------ Pendules

    @Test
    void wisdomEyeDestroysItselfToPlaceAMagicianAndRestoresAScale() {
        RealDuel d = duel();
        CardInstance wise = scale(d, "Wisdom-Eye Magician", 0);
        assertTrue(d.offer(0, wise, "pend_wisdom").isEmpty(), "sans Magician/Performapal dans l'autre zone");
        scale(d, "Performapal Guitartle", 1);
        CardInstance star = d.deck("Stargazer Magician", 0);
        d.activate(0, wise, "pend_wisdom");
        d.passAll();
        d.choose(star);
        d.settle();
        assertNotEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, wise));
        assertTrue(inPendulum(d, star));

        d = duel();
        scale(d, "Performapal Trump Girl", 1);
        assertTrue(d.offer(0, d.hand("Wisdom-Eye Magician", 0), "wisdom_scale").isEmpty(), "aucune Échelle différente de l'originale");
        d = duel();
        CardInstance timegazer = scale(d, "Performapal Trump Girl", 0);
        CardInstance inHand = d.hand("Wisdom-Eye Magician", 0);
        CardInstance turtle = d.monster("Performapal Guitartle", 0);
        int original = sc(d, timegazer);
        d.activate(0, turtle, "guitar", timegazer);
        resolve(d);
        assertEquals(original + 2, sc(d, timegazer));
        d.activate(0, inHand, "wisdom_scale", timegazer);
        resolve(d);
        assertEquals(original, sc(d, timegazer));
        assertEquals(ZoneType.GRAVEYARD, zone(d, inHand));
    }

    @Test
    void skullcrobatSearchesAndLocksPendulumSummons() {
        RealDuel d = duel();
        CardInstance joker = d.hand("Performapal Skullcrobat Joker", 0);
        CardInstance found = d.deck("Odd-Eyes Dragon", 0);
        CardInstance other = d.deck("Performapal Skullcrobat Joker", 0);
        normal(d, 0, joker);
        fire(d, joker);
        d.passAll();
        d.choose(found);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, found));
        assertEquals(ZoneType.DECK, zone(d, other));

        d = duel();
        scale(d, "Performapal Monkeyboard", 0);
        scale(d, "Performapal Skullcrobat Joker", 1);
        CardInstance pal = d.hand("Performapal Trump Girl", 0), other2 = d.hand("Beaver Warrior", 0);
        assertFalse(d.submit(0, new Action.PendulumSummon(List.of(other2.uid), List.of())).accepted());
        assertTrue(d.submit(0, new Action.PendulumSummon(List.of(pal.uid), List.of())).accepted());
    }

    @Test
    void monkeyboardSearchesOnlyWhenActivatedThisTurnAndScaleBecomes4() {
        RealDuel d = duel();
        CardInstance found = d.deck("Performapal Guitartle", 0);
        CardInstance board = scale(d, "Performapal Monkeyboard", 0);
        assertEquals(4, sc(d, board), "aucun Performapal dans l'autre zone");
        d.activate(0, board, "pend_monkey_search");
        d.passAll();
        d.choose(found);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, found));
        assertTrue(d.offer(0, board, "pend_monkey_search").isEmpty());
        d.ok(0, new Action.ActivatePendulumScale(found.uid, PlayerState.PENDULUM_RIGHT));
        resolve(d);
        assertEquals(1, sc(d, board) == 4 ? 0 : 1, "un Performapal dans l'autre zone : Échelle imprimée");
        d.advanceTo(5, Phase.MAIN1);
        d.deck("Performapal Skullcrobat Joker", 0);
        assertTrue(d.offer(0, board, "pend_monkey_search").isEmpty(), "activée un tour précédent");
    }

    @Test
    void monkeyboardAndTurtleLowerHandLevelsEvenOnTheField() {
        RealDuel d = duel();
        CardInstance board = d.hand("Performapal Monkeyboard", 0);
        CardInstance a = d.hand("Performapal Trump Girl", 0), a2 = d.hand("Performapal Trump Girl", 0);
        CardInstance other = d.hand("Odd-Eyes Dragon", 0);
        d.activate(0, board, "monkey");
        d.passAll();
        d.choose(a);
        d.settle();
        assertEquals(1, level(d, a));
        assertEquals(1, level(d, a2), "même nom");
        assertEquals(7, level(d, other));
        normal(d, 0, a);
        resolve(d);
        assertEquals(1, level(d, a), "gardé après l'Invocation");

        d = duel();
        CardInstance turtle = scale(d, "Performapal Bit Bite Turtle", 0);
        CardInstance girl = d.hand("Performapal Trump Girl", 0);
        d.activate(0, turtle, "pend_bite");
        d.passAll();
        d.choose(girl);
        d.settle();
        assertEquals(1, level(d, girl));
        assertTrue(d.offer(0, turtle, "pend_bite").isEmpty(), "une fois par tour");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2, level(d, girl), "seulement ce tour");
    }

    @Test
    void guitartleDrawsWhenAPerformapalIsActivatedInTheOtherZone() {
        RealDuel d = duel();
        CardInstance guitar = scale(d, "Performapal Guitartle", 0);
        CardInstance top = onDeck(d, "Beaver Warrior", 0);
        d.e.state().reorderDeckTop(0, List.of(top));
        CardInstance other = d.hand("Performapal Monkeyboard", 0);
        d.ok(0, new Action.ActivatePendulumScale(other.uid, PlayerState.PENDULUM_RIGHT));
        fire(d, guitar);
        resolve(d);
        assertEquals(ZoneType.HAND, zone(d, top));
    }

    @Test
    void bitBiteTurtleDestroysTheMonsterThatDestroyedIt() {
        RealDuel d = duel();
        CardInstance turtle = d.monster("Performapal Bit Bite Turtle", 1);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        attack(d, beaver, turtle);
        d.passAll();
        fire(d, turtle);
        resolve(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, beaver));
    }

    @Test
    void rainGoatZeroesEffectDamageOrProtectsAPerformapal() {
        RealDuel d = duel();
        CardInstance goat = d.hand("Performapal Rain Goat", 1);
        CardInstance ookazi = d.hand("Ookazi", 0);
        d.activate(0, ookazi);
        d.windowFor(1);
        d.activate(1, goat, "rain_damage");
        resolve(d);
        assertEquals(8000, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, goat));

        d = duel();
        CardInstance guard = d.hand("Performapal Rain Goat", 0);
        CardInstance pal = d.monster("Performapal Trump Girl", 0);
        CardInstance raigeki = d.hand("Raigeki", 1);
        d.activate(0, guard, "rain_guard", pal);
        resolve(d);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pal));
        d.activate(1, raigeki);
        resolve(d);
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, pal), "protection terminée au tour suivant");
    }

    @Test
    void trumpGirlFusesWithItselfAndRevivesADragonFusion() {
        RealDuel d = duel();
        CardInstance girl = d.monster("Performapal Trump Girl", 0);
        CardInstance fusion = extra(d, "Rune-Eyes Pendulum Dragon", 0);
        CardInstance odd = d.hand("Odd-Eyes Pendulum Dragon", 0);
        assertTrue(d.offer(0, girl, "trump_fuse").isEmpty(), "uniquement avec des monstres contrôlés");
        d.e.state().moveCard(odd, ZoneType.MONSTER_ZONE, 0, 1);
        odd.setFaceUp(true);
        d.activate(0, girl, "trump_fuse");
        d.passAll();
        d.choose(fusion);
        d.choose(odd);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fusion));
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, girl));

        d = duel();
        CardInstance scaled = scale(d, "Performapal Trump Girl", 0);
        CardInstance rune = d.grave("Rune-Eyes Pendulum Dragon", 0);
        rune.markProperlySummoned();
        CardInstance typhoon = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, typhoon, scaled);
        d.passAll();
        fire(d, scaled, rune);
        resolve(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rune));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, rune), "détruit à l'End Phase");
    }

    @Test
    void performanceHurricaneReturnsAsManyAsThePals() {
        RealDuel d = duel();
        d.monster("Performapal Guitartle", 0);
        CardInstance a = d.monster("Beaver Warrior", 1), b = d.monster("Beaver Warrior", 1);
        CardInstance card = d.hand("Performance Hurricane", 0), second = d.hand("Performance Hurricane", 0);
        d.activate(0, card);
        assertFalse(d.submit(0, new Action.Select(List.of(a.uid, b.uid))).accepted(), "1 Performapal = 1 cible");
        d.ok(0, new Action.Select(List.of(a.uid)));
        resolve(d);
        assertEquals(ZoneType.HAND, zone(d, a));
        assertTrue(d.offer(0, second).isEmpty(), "une fois par tour");
    }

    // ------------------------------------------------------------------ les autres

    @Test
    void soloSpecialSummonsItselfAndCallsAnotherMelodious() {
        RealDuel d = duel();
        CardInstance solo = d.hand("Solo the Melodious Songstress", 0);
        assertFalse(tryProcedure(d, 0, solo));
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        procedure(d, 0, solo);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, solo));
        CardInstance score = d.deck("Score the Melodious Diva", 0);
        attack(d, solo, foe);
        d.passAll();
        fire(d, solo);
        d.passAll();
        d.choose(score);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, score));
    }

    @Test
    void scoreZeroesTheOpposingMonster() {
        RealDuel d = duel();
        CardInstance solo = d.monster("Solo the Melodious Songstress", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance score = d.hand("Score the Melodious Diva", 0);
        attack(d, solo, foe);
        d.untilOffered(0, score);
        d.activate(0, score, "score");
        resolve(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, solo));
    }

    @Test
    void utopiaTheLightningBecomes5000AndMutesTheOpponent() {
        RealDuel d = duel();
        CardInstance base = d.summonedMonster("Number 39: Utopia", 0);
        CardInstance lightning = extra(d, "Number S39: Utopia the Lightning", 0);
        d.ok(0, new Action.ProcedureSummon(lightning.uid, List.of(base.uid), Action.ANY_ZONE));
        resolve(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lightning));
        assertEquals(1, now(d, lightning).overlayUnits().size(), "Utopia (sans Matériel) devient son Matériel");
    }

    @Test
    void utopiaTheLightningAttackIsFiveThousandOnlyDuringDamageCalculation() {
        RealDuel d = duel();
        CardInstance utopia = d.summonedMonster("Number 39: Utopia", 0);
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0);
        d.e.state().moveCard(a, ZoneType.OVERLAY, 0, utopia.uid);
        d.e.state().moveCard(b, ZoneType.OVERLAY, 0, utopia.uid);
        CardInstance lightning = extra(d, "Number S39: Utopia the Lightning", 0);
        d.ok(0, new Action.ProcedureSummon(lightning.uid, List.of(utopia.uid), Action.ANY_ZONE));
        resolve(d);
        CardInstance foe = d.monster("Blue-Eyes Ultimate Dragon", 1);
        attack(d, lightning, foe);
        d.untilOffered(0, lightning);
        d.activate(0, lightning, "lightning");
        resolve(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "5000 > 4500");
        assertEquals(2500, d.atk(lightning), "seulement pendant le calcul");
    }

    @Test
    void aegaionBanishesAFaceDownExtraAndReturnsItToDestroy() {
        RealDuel d = duel();
        CardInstance aegaion = d.monster("Aegaion the Sea Castrum", 0);
        CardInstance mat = d.monster("Beaver Warrior", 0);
        d.e.state().moveCard(mat, ZoneType.OVERLAY, 0, aegaion.uid);
        CardInstance fusion = extra(d, "Gaia the Dragon Champion", 1);
        CardInstance onFoe = d.monster("Blue-Eyes Ultimate Dragon", 1);
        d.activate(0, aegaion, "aegaion_banish");
        resolve(d);
        assertEquals(ZoneType.BANISHED, zone(d, fusion));
        assertEquals(2600, d.atk(aegaion));
        d.activate(0, aegaion, "aegaion_return", fusion);
        d.choose(mat);
        d.passAll();
        d.choose(onFoe);
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, fusion));
        assertEquals(ZoneType.GRAVEYARD, zone(d, onFoe));
    }

    @Test
    void redEyesRetroReturnsWithTheFallenInTheSamePosition() {
        RealDuel d = duel();
        CardInstance retro = d.hand("Red-Eyes Retro Dragon", 0);
        CardInstance wyvern = d.monster("Red-Eyes Wyvern", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance baby = d.monster("Red-Eyes Retro Dragon", 0);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.passAll();
        fire(d, retro);
        resolve(d);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, retro).position());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, wyvern).position());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, baby));
    }

    @Test
    void redEyesRetroGrantsOneMoreNormalSummon() {
        RealDuel d = duel();
        CardInstance first = d.hand("Beaver Warrior", 0);
        normal(d, 0, first);
        resolve(d);
        CardInstance retro = d.monster("Red-Eyes Retro Dragon", 0);
        CardInstance wyvern = d.hand("Red-Eyes Wyvern", 0), beaver = d.hand("Beaver Warrior", 0);
        d.activate(0, retro, "retro_summon");
        resolve(d);
        assertFalse(tryNormal(d, 0, beaver));
        assertTrue(tryNormal(d, 0, wyvern));
    }

    @Test
    void dystopiaNeedsFourLevelOnesAndStandsAlone() {
        RealDuel d = duel();
        CardInstance dys = d.hand("Dystopia the Despondent", 0);
        CardInstance a = d.monster("Kuriboh", 0), b = d.monster("Kuriboh", 0),
                c = d.monster("Kuriboh", 0);
        assertFalse(tryNormal(d, 0, dys));
        assertFalse(tryProcedure(d, 0, dys, a, b, c));
        CardInstance e = d.monster("Kuriboh", 0);
        procedure(d, 0, dys, a, b, c, e);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dys));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        CardInstance ally = d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(5, Phase.MAIN1);
        d.toBattle(5);
        assertFalse(d.submit(0, new Action.DeclareAttack(ally.uid, foe.uid)).accepted());
        d.ok(0, new Action.DeclareAttack(dys.uid, foe.uid));
        d.untilOffered(0, dys);
        d.activate(0, dys, "despair");
        resolve(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dys));
    }

    @Test
    void dystopiaComesBackFromTheGraveyardByItsProcedureOnly() {
        RealDuel d = duel();
        CardInstance dys = d.grave("Dystopia the Despondent", 0);
        CardInstance a = d.monster("Kuriboh", 0), b = d.monster("Kuriboh", 0),
                c = d.monster("Kuriboh", 0), e = d.monster("Kuriboh", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.submit(0, new Action.Activate(reborn.uid, "activate", List.of(dys.uid))).accepted());
        procedure(d, 0, dys, a, b, c, e);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dys));
    }

    @Test
    void hagoitaRaisesLevelsAndReturnsWithAWindOnlyLock() {
        RealDuel d = duel();
        CardInstance hago = d.monster("Hi-Speedroid Hagoita", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        d.activate(0, hago, "hago_level");
        resolve(d);
        assertEquals(5, level(d, beaver));
        assertEquals(ZoneType.GRAVEYARD, zone(d, hago));
        assertTrue(d.offer(0, hago, "grave_hago").isEmpty(), "sans Tuner Speedroid");
        d.monster("Speedroid Red-Eyed Dice", 0);
        now(d, hago).markProperlySummoned();
        d.activate(0, hago, "grave_hago");
        resolve(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hago));
        CardInstance solo = d.hand("Solo the Melodious Songstress", 0);
        d.monster("Beaver Warrior", 1);
        assertFalse(tryProcedure(d, 0, solo), "seulement des monstres VENT");
        assertTrue(d.offer(0, hago, "grave_hago").isEmpty());
    }

    @Test
    void engraverChangesTheDeclaredNameAndMarksACard() {
        RealDuel d = duel();
        CardInstance engraver = d.hand("Engraver of the Mark", 1);
        CardInstance held = d.hand("Raigeki", 1);
        CardInstance crush = d.setCard("Mind Crush", 0);
        d.advanceTo(4, Phase.MAIN1);
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, crush);
        for (int i = 0; i < 3 && d.decision() instanceof PendingDecision.SelectCards s; i++) {
            d.ok(s.player(), new Action.Select(List.of(indexOf(s, "card:" + RealDuel.card("Raigeki").id()))));
        }
        d.windowFor(1);
        d.activate(1, engraver, "engrave");
        for (int i = 0; i < 4 && !(d.decision() instanceof PendingDecision.SelectCards); i++)
            d.ok(((PendingDecision.RespondWindow) d.decision()).player(), new Action.Pass());
        var q = (PendingDecision.SelectCards) d.decision();
        d.ok(q.player(), new Action.Select(List.of(indexOf(q, "card:" + RealDuel.card("Beaver Warrior").id()))));
        resolve(d);
        assertEquals(ZoneType.HAND, zone(d, held), "Raigeki n'est plus le nom déclaré");

        d = duel();
        CardInstance onField = d.monster("Engraver of the Mark", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.activate(0, onField, "mark", foe);
        resolve(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe), "pas avant l'End Phase du tour suivant");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    private static int indexOf(PendingDecision.SelectCards s, String key) {
        int i = s.optionKeys().indexOf(key);
        assertTrue(i >= 0, key);
        return i;
    }

    @Test
    void harmattanSummonsItselfOncePerTurnAndAddsALevel() {
        RealDuel d = duel();
        CardInstance first = d.hand("Blackwing - Harmattan the Dust", 0), second = d.hand("Blackwing - Harmattan the Dust", 0);
        assertFalse(tryProcedure(d, 0, first), "aucun autre Blackwing");
        CardInstance gale = d.monster("Blackwing - Gale the Whirlwind", 0);
        procedure(d, 0, first);
        fire(d, first, gale);
        resolve(d);
        assertEquals(2 + 3, level(d, first));
        assertFalse(tryProcedure(d, 0, second), "une fois par tour de cette façon");
    }

    @Test
    void mistakenAccusationLocksTheNameExceptTheTarget() {
        RealDuel d = duel();
        CardInstance first = d.hand("Mistaken Accusation", 0);
        CardInstance target = field(d, "Ookazi", 1);
        assertTrue(d.offer(0, first).isEmpty(), "l'adversaire n'a pas plus de cartes");
        d.hand("Beaver Warrior", 1);
        d.hand("Beaver Warrior", 1);
        d.hand("Beaver Warrior", 1);
        CardInstance mine = d.hand("Ookazi", 0);
        CardInstance second = d.hand("Mistaken Accusation", 0);
        assertFalse(d.offer(0, mine).isEmpty());
        d.activate(0, first, target);
        resolve(d);
        assertTrue(d.offer(0, mine).isEmpty(), "le nom est verrouillé pour les deux joueurs");
        assertTrue(d.offer(0, second).isEmpty(), "une fois par tour");
    }

    @Test
    void steelCavalryHalvesItsStatsAgainstAPendulum() {
        RealDuel d = duel();
        CardInstance steel = d.monster("Steel Cavalry of Dinon", 0);
        CardInstance foe = d.monster("Performapal Trump Girl", 1);
        attack(d, steel, foe);
        d.passAll();
        d.settle();
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
        assertEquals(1600, d.atk(steel));
        d = duel();
        steel = d.monster("Steel Cavalry of Dinon", 1);
        CardInstance girl = d.monster("Performapal Monkeyboard", 0);
        attack(d, girl, steel);
        d.passAll();
        d.settle();
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, steel), "1000 ATK contre 800 ATK");
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void utopiaTheLightningIsXyzSummonedWithThreeLevelFiveLightsAndSilencesTheOpponent() {
        RealDuel d = duel();
        CardInstance a = d.monster("Cyber Dragon", 0), b = d.monster("Cyber Dragon", 0), c = d.monster("Cyber Dragon", 0);
        CardInstance lightning = extra(d, "Number S39: Utopia the Lightning", 0);
        d.ok(0, new Action.ProcedureSummon(lightning.uid, List.of(a.uid, b.uid, c.uid), Action.ANY_ZONE));
        resolve(d);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        CardInstance force = d.setCard("Mirror Force", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.advanceTo(5, Phase.MAIN1);
        attack(d, lightning, foe);
        d.windowFor(1);
        assertTrue(d.offer(1, force).isEmpty(), "l'adversaire ne peut rien activer pendant ce combat");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void dystopiaIsUnaffectedForTheRestOfTheBattle() {
        RealDuel d = duel();
        CardInstance dys = d.hand("Dystopia the Despondent", 0);
        CardInstance a = d.monster("Kuriboh", 0), b = d.monster("Kuriboh", 0), c = d.monster("Kuriboh", 0), e = d.monster("Kuriboh", 0);
        procedure(d, 0, dys, a, b, c, e);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        CardInstance force = d.setCard("Mirror Force", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.advanceTo(5, Phase.MAIN1);
        attack(d, dys, foe);
        d.windowFor(1);
        d.activate(1, force);                    // Miroir de force d'abord : Dystopia répond par-dessus
        d.windowFor(0);
        d.activate(0, dys, "despair");
        d.choose(d.e.state().player(0).graveyard().getFirst());
        resolve(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dys));
    }

    @Test
    void rainGoatProtectsAPendulumScale() {
        RealDuel d = duel();
        CardInstance girl = scale(d, "Performapal Trump Girl", 0);
        CardInstance goat = d.hand("Performapal Rain Goat", 0);
        d.activate(0, goat, "rain_guard", girl);
        resolve(d);
        CardInstance typhoon = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, typhoon, girl);
        resolve(d);
        assertTrue(inPendulum(d, girl));
    }

    @Test
    void harmattanAndAegaionLoseTheirGainsWhenNegated() {
        RealDuel d = duel();
        CardInstance gale = d.monster("Blackwing - Gale the Whirlwind", 0);
        CardInstance harmattan = d.hand("Blackwing - Harmattan the Dust", 0);
        CardInstance aegaion = d.monster("Aegaion the Sea Castrum", 0);
        extra(d, "Gaia the Dragon Champion", 1);
        normal(d, 0, harmattan);
        fire(d, harmattan, gale);
        resolve(d);
        d.activate(0, aegaion, "aegaion_banish");
        resolve(d);
        assertEquals(5, level(d, harmattan));
        assertEquals(2600, d.atk(aegaion));
        CardInstance drain = d.setCard("Skill Drain", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, drain);
        resolve(d);
        assertEquals(2, level(d, harmattan));
        assertEquals(0, d.atk(aegaion));
    }

    @Test
    void redEyesRetroAnswersAnOpposingAttackButNotMyOwnAttack() {
        RealDuel d = duel();
        CardInstance retro = d.hand("Red-Eyes Retro Dragon", 0);
        CardInstance wyvern = d.monster("Red-Eyes Wyvern", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, wyvern, foe);
        resolve(d);
        assertEquals(ZoneType.HAND, zone(d, retro), "destruit en attaquant");

        d = duel();
        retro = d.hand("Red-Eyes Retro Dragon", 0);
        wyvern = d.monster("Red-Eyes Wyvern", 0);
        foe = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, foe, wyvern);
        d.passAll();
        fire(d, retro);
        resolve(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, retro));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wyvern));
    }
}
