package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.MfcBatchATest.pick;
import static com.ygocraft.core.PgdBatchBTest.until;
import static com.ygocraft.core.PgdBatchCTest.attack;
import static org.junit.jupiter.api.Assertions.*;

/** MFC, compteurs de Magie (24f-5) : la règle des compteurs et les 13 cartes qui s'en servent ({@link RealDuel}). */
class MfcSpellCounterTest {

    /** Compteurs de Magie de {@code c}, tels que le joueur {@code viewer} les voit. */
    static int counters(RealDuel d, int viewer, CardInstance c) {
        return d.e.viewFor(viewer).markersOf(c.uid).stream().filter(m -> m.key().equals("shown_spell"))
                .mapToInt(m -> m.value()).findFirst().orElse(0);
    }

    static void castHinotama(RealDuel d, int p) {
        d.activate(p, d.hand("Hinotama", p));
        d.settle();
    }

    /** Active Pitch-Black Power Stone (Posée) : 3 compteurs. */
    static CardInstance powerStone(RealDuel d, int p) {
        CardInstance s = d.setCard("Pitch-Black Power Stone", p);
        d.activate(p, s);
        d.settle();
        assertEquals(3, counters(d, p, s));
        return s;
    }

    // ================================================================== la règle

    @Test
    void royalMagicalLibraryCountsResolvedSpellsUpToThreeThenDraws() {
        RealDuel d = new RealDuel();
        CardInstance library = d.monster("Royal Magical Library", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.offer(0, library, "library").isEmpty(), "sans 3 compteurs");
        castHinotama(d, 0);
        assertEquals(1, counters(d, 0, library));
        assertEquals(1, counters(d, 1, library), "visible par l'adversaire");
        castHinotama(d, 0);
        castHinotama(d, 0);
        castHinotama(d, 0);
        assertEquals(3, counters(d, 0, library), "maximum 3");
        int hand = d.e.state().player(0).hand().size();
        d.activate(0, library, "library");
        d.settle();
        assertEquals(0, counters(d, 0, library));
        assertEquals(hand + 1, d.e.state().player(0).hand().size(), "pioche 1");
    }

    @Test
    void anEffectOfAFaceUpSpellIsNotASpellActivationAndCountersVanishFaceDown() {
        RealDuel d = new RealDuel();
        CardInstance library = d.monster("Royal Magical Library", 0);
        CardInstance base = d.setCard("Frontline Base", 0);
        d.hand("Y-Dragon Head", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, base);
        d.settle();
        assertEquals(1, counters(d, 0, library), "activation de Frontline Base : 1 compteur");
        d.activate(0, base, "frontline");
        d.settle();
        assertEquals(1, counters(d, 0, library), "effet d'une Magie déjà face recto : rien");
        d.activate(0, d.hand("Book of Moon", 0), library);
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, library.position());
        assertEquals(0, counters(d, 0, library), "retournée face verso : compteurs perdus");
    }

    @Test
    void antiSpellNegatesASpellSoNoCounterIsPlaced() {
        RealDuel d = new RealDuel();
        CardInstance library = d.monster("Royal Magical Library", 0);
        CardInstance anti = d.setCard("Anti-Spell", 1);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance stone = powerStone(d, 1);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance hino = d.hand("Hinotama", 0);
        d.activate(0, hino);
        d.activate(1, anti);
        d.settle();
        assertEquals(1, counters(d, 1, stone), "coût : 2 compteurs retirés");
        assertEquals(ZoneType.GRAVEYARD, hino.zone());
        assertEquals(8000, d.lp(1), "Hinotama annulée");
        assertEquals(0, counters(d, 0, library), "Magie annulée : pas de compteur");
        assertTrue(d.offer(1, d.setCard("Anti-Spell", 1)).isEmpty(), "plus que 1 compteur");
    }

    // ================================================================== Pitch-Black Power Stone, Exhausting Spell

    @Test
    void powerStoneMovesOneCounterOncePerTurnAndIsDestroyedWhenEmpty() {
        RealDuel d = new RealDuel();
        CardInstance library = d.monster("Royal Magical Library", 0);
        CardInstance breaker = d.monster("Breaker the Magical Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance stone = powerStone(d, 0);
        assertEquals(0, counters(d, 0, library), "un Piège n'est pas une Magie");
        d.activate(0, stone, "power_stone", breaker);
        d.settle();
        assertEquals(2, counters(d, 0, stone));
        assertEquals(1, counters(d, 0, breaker));
        assertEquals(1600 + 300, d.e.effectiveAtk(breaker));
        assertTrue(d.offer(0, stone, "power_stone").isEmpty(), "une fois par tour");
        d.activate(0, d.setCard("Exhausting Spell", 0));
        d.settle();
        assertEquals(0, counters(d, 0, breaker));
        assertEquals(ZoneType.GRAVEYARD, stone.zone(), "dernier compteur retiré : détruite");
        assertEquals(0, counters(d, 0, library), "Exhausting Spell est un Piège : pas de compteur");
    }

    // ================================================================== monstres

    @Test
    void breakerChargesOnNormalSummonAndSpendsItToDestroyASpellTrap() {
        RealDuel d = new RealDuel();
        CardInstance foe = d.setCard("Mirror Force", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance breaker = d.hand("Breaker the Magical Warrior", 0);
        d.ok(0, new Action.NormalSummon(breaker.uid, List.of()));
        d.settle();
        assertEquals(1, counters(d, 0, breaker));
        assertEquals(1900, d.e.effectiveAtk(breaker));
        d.activate(0, breaker, "breaker", foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
        assertEquals(1600, d.e.effectiveAtk(breaker));
        assertTrue(d.offer(0, breaker, "breaker").isEmpty(), "plus de compteur");
    }

    @Test
    void marionetteGainsAtkPerCounterAndDestroysAMonster() {
        RealDuel d = new RealDuel();
        CardInstance mario = d.monster("Magical Marionette", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(1, Phase.MAIN1);
        castHinotama(d, 0);
        assertTrue(d.offer(0, mario, "marionette").isEmpty(), "il faut 2 compteurs");
        for (int i = 0; i < 4; i++) castHinotama(d, 0);
        assertEquals(5, counters(d, 0, mario), "sans maximum");
        assertEquals(2000 + 1000, d.e.effectiveAtk(mario));
        d.activate(0, mario, "marionette", foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
        assertEquals(2000 + 600, d.e.effectiveAtk(mario));
    }

    @Test
    void skilledDarkMagicianTributesItselfForDarkMagicianFromTheDeck() {
        RealDuel d = new RealDuel();
        CardInstance sdm = d.monster("Skilled Dark Magician", 0);
        CardInstance dm = d.deck("Dark Magician", 0);
        d.advanceTo(1, Phase.MAIN1);
        castHinotama(d, 0);
        castHinotama(d, 0);
        assertTrue(d.offer(0, sdm, "skilled").isEmpty(), "il faut 3 compteurs");
        castHinotama(d, 0);
        d.activate(0, sdm, "skilled");
        until(d, "ygocraft.select.special_summon");
        pick(d, dm);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, sdm.zone(), "Sacrifié");
        assertEquals(ZoneType.MONSTER_ZONE, dm.zone());
    }

    @Test
    void skilledWhiteMagicianCallsBusterBladerFromTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance swm = d.monster("Skilled White Magician", 0);
        CardInstance bb = d.grave("Buster Blader", 0);
        d.advanceTo(1, Phase.MAIN1);
        for (int i = 0; i < 3; i++) castHinotama(d, 0);
        d.activate(0, swm, "skilled");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, bb.zone());
    }

    @Test
    void apprenticeMagicianPlacesACounterThenCallsALevel2SpellcasterFaceDown() {
        RealDuel d = new RealDuel();
        CardInstance library = d.monster("Royal Magical Library", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance next = d.deck("Apprentice Magician", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance app = d.hand("Apprentice Magician", 0);
        d.ok(0, new Action.NormalSummon(app.uid, List.of()));
        PendingDecision.PlaceTrigger t = null;
        for (int i = 0; i < 10 && t == null; i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger p) t = p;
            else d.ok(d.decision().player(), new Action.Pass());
        }
        assertNotNull(t);
        assertEquals(List.of(library.uid), t.trigger().targetCandidates(), "seulement une carte qui peut recevoir un compteur");
        d.settle();
        assertEquals(1, counters(d, 0, library));
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, app.uid));
        for (int i = 0; i < 30; i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger p && p.trigger().uid() == app.uid) {
                d.ok(0, new Action.Activate(app.uid, "apprentice_call", List.of()));
                break;
            }
            d.ok(d.decision().player(), d.decision() instanceof PendingDecision.SelectCards s
                    ? new Action.Select(s.candidates().subList(0, s.min())) : new Action.Pass());
        }
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, next.zone(), "Apprentice Magician du Deck");
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, next.position());
    }

    @Test
    void mandragolaChargesEveryFaceUpCardThatCanTakeACounter() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Royal Magical Library", 0);
        CardInstance theirs = d.monster("Magical Marionette", 1);
        CardInstance hidden = d.monster("Royal Magical Library", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance mandra = d.monster("Magical Plant Mandragola", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(mandra.uid));
        d.settle();
        assertTrue(mandra.isFaceUp());
        assertEquals(1, counters(d, 0, mine));
        assertEquals(1, counters(d, 0, theirs), "des deux côtés");
        assertEquals(0, counters(d, 1, hidden), "pas face verso");
    }

    @Test
    void armorExeCannotAttackTheTurnItIsSummonedAndEatsACounterEachStandby() {
        RealDuel d = new RealDuel();
        CardInstance library = d.monster("Royal Magical Library", 0);
        d.advanceTo(3, Phase.MAIN1);
        castHinotama(d, 0);
        CardInstance exe = d.hand("Armor Exe", 0);
        d.ok(0, new Action.NormalSummon(exe.uid, List.of()));
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(Phase.BATTLE, d.e.state().phase());
        assertFalse(d.submit(0, new Action.DeclareAttack(exe.uid, Action.DeclareAttack.DIRECT)).accepted(), "Invoqué ce tour-ci");
        PendingDecision.SelectCards q = null;
        for (int i = 0; i < 60 && q == null; i++) {
            if (d.decision() instanceof PendingDecision.SelectCards s && s.promptKey().equals("ygocraft.select.armor_exe")) q = s;
            else if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            else if (d.decision() instanceof PendingDecision.PlaceTrigger t)
                d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
            else d.ok(d.decision().player(), new Action.Pass());
        }
        assertNotNull(q, "Standby Phase adverse : question posée");
        assertEquals(4, d.e.state().turnNumber());
        d.ok(0, new Action.Select(List.of(0)));
        d.settle();
        assertEquals(0, counters(d, 0, library), "compteur retiré");
        assertEquals(ZoneType.MONSTER_ZONE, exe.zone());
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, exe.zone(), "plus de compteur à la Standby Phase suivante : détruit");
    }

    // ================================================================== Magies / Pièges

    @Test
    void megaTonMagicalCannonRemovesTenCountersToWipeTheOpponentsSide() {
        RealDuel d = new RealDuel();
        CardInstance library = d.monster("Royal Magical Library", 0);
        CardInstance mario = d.monster("Magical Marionette", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance trap = d.setCard("Mirror Force", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance stone = powerStone(d, 0);
        for (int i = 0; i < 7; i++) castHinotama(d, 0);
        assertEquals(3, counters(d, 0, library));
        assertEquals(7, counters(d, 0, mario));
        CardInstance cannon = d.hand("Mega Ton Magical Cannon", 0);
        d.activate(0, cannon);
        pick(d, mario, library);
        d.settle();
        assertEquals(1, counters(d, 0, mario), "vidée, puis 1 compteur à la résolution de Mega Ton Magical Cannon");
        assertEquals(1, counters(d, 0, library));
        assertEquals(3, counters(d, 0, stone), "pris dans l'ordre choisi");
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
        assertEquals(ZoneType.GRAVEYARD, trap.zone());
    }

    @Test
    void miracleRestoringSpendsTwoCountersToReviveDarkMagician() {
        RealDuel d = new RealDuel();
        CardInstance dm = d.grave("Dark Magician", 0);
        CardInstance mr = d.setCard("Miracle Restoring", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.offer(0, mr).isEmpty(), "sans compteur");
        CardInstance stone = powerStone(d, 0);
        d.activate(0, mr, dm);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, dm.zone());
        assertEquals(1, counters(d, 0, stone));
    }
}
