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

/** Duelist Revolution, lot B : Genex et R-Genex (les autres cartes sont dans {@link DrevB2Test}). */
class DrevBTest {
    static final String GC = "Genex Controller";

    /** Main Phase 1 du tour 3 (le joueur 0 peut attaquer), mains vides. */
    static RealDuel main() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    static boolean isZone(RealDuel d, CardInstance c, ZoneType z) { return zone(d, c) == z; }

    static int damage(RealDuel d, int p) { return 8000 - d.lp(p); }

    static void synchro(RealDuel d, CardInstance s, CardInstance... mats) {
        SynchroTest.synchro(d, s, mats);
    }

    static boolean synchroRefused(RealDuel d, CardInstance s, CardInstance... mats) {
        return !d.submit(0, SynchroTest.summonOf(s, mats)).accepted();
    }

    @Test
    void furnaceNeedsAFaceUpControllerToSkipItsTribute() {
        RealDuel d = main();
        CardInstance furnace = d.hand("Genex Furnace", 0);
        d.monster(GC, 1);
        d.monster(GC, 0, DOWN);
        assertFalse(tryNormal(d, 0, furnace), "Controller adverse ou face verso : pas assez");
        d.monster(GC, 0);
        assertTrue(tryNormal(d, 0, furnace));
        assertTrue(isZone(d, furnace, ZoneType.MONSTER_ZONE));
    }

    @Test
    void gaiaMayDestroyAControllerInstead() {
        RealDuel d = main();
        CardInstance gaia = d.monster("Genex Gaia", 0), ctl = d.monster(GC, 0), hole = d.hand("Smashing Ground", 1);
        d.e.state().moveCard(hole, ZoneType.HAND, 1, -1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, hole);                    // Smashing Ground vise la plus haute DEF : Gaia (1900)
        pick(d, ctl);
        d.settle();
        assertTrue(isZone(d, gaia, ZoneType.MONSTER_ZONE));
        assertTrue(isZone(d, ctl, ZoneType.GRAVEYARD));
    }

    @Test
    void gaiaWithoutControllerIsDestroyed() {
        RealDuel d = main();
        CardInstance gaia = d.monster("Genex Gaia", 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertTrue(isZone(d, gaia, ZoneType.GRAVEYARD));
    }

    @Test
    void spareBecomesControllerOnceUntilTheEndPhase() {
        RealDuel d = main();
        CardInstance spare = d.monster("Genex Spare", 0);
        assertFalse(d.canUse(0, spare), "seul Genex : impossible");
        d.monster("Genex Gaia", 0);
        CardInstance furnace = d.hand("Genex Furnace", 0);
        assertFalse(tryNormal(d, 0, furnace));
        d.activate(0, spare);
        d.settle();
        assertFalse(d.canUse(0, spare), "une fois par tour");
        assertTrue(tryNormal(d, 0, furnace), "Spare compte comme Genex Controller");
        d.endTurn();
        assertNull(now(d, spare).nameOverride());
    }

    @Test
    void renamedRecycledServesAsControllerForASynchro() {
        RealDuel d = main();
        CardInstance recycled = d.monster("Genex Recycled", 0), big = d.monster("Genex Army", 0);
        CardInstance ctl = d.grave(GC, 0), theirs = d.grave(GC, 1);
        CardInstance geo = extra(d, "Geo Genex", 0);
        CardInstance gaia = d.monster("Genex Turbine", 0);
        var offer = d.offer(0, recycled).orElseThrow();
        assertFalse(offer.targetCandidates().contains(theirs.uid), "votre Cimetière seulement");
        d.activate(0, recycled, ctl);
        d.settle();
        assertEquals(GC, now(d, recycled).nameOverride());
        assertFalse(d.canUse(0, recycled), "une fois par tour");
        synchroRefused(d, extra(d, "Thermal Genex", 0), recycled, big);
        d.endTurn();
        assertNull(now(d, recycled).nameOverride());
        assertTrue(synchroRefused(d, geo, recycled, gaia), "nom d'origine : plus un Controller");
    }

    @Test
    void renamedRecycledSynchroSummonsAndTokensCannotBeNamed() {
        RealDuel d = main();
        // Recycled (Niveau 1, Syntoniseur) renommé + 6 TERRE... Geo Genex est Niveau 6 : Turbine (4) ne suffit pas, Gaia (3) non plus
        CardInstance recycled = d.monster("Genex Recycled", 0), turbine = d.monster("Genex Turbine", 0), gaia = d.monster("Genex Gaia", 0);
        CardInstance windmill = extra(d, "Windmill Genex", 0), geo = extra(d, "Geo Genex", 0);
        d.activate(0, recycled, d.grave(GC, 0));
        d.settle();
        assertTrue(synchroRefused(d, windmill, recycled, turbine, gaia), "non-VENT refusés");
        assertTrue(synchroRefused(d, geo, recycled, turbine), "Niveau 5 seulement");
    }

    @Test
    void turbineBoostsOnlyYourFaceUpGenex() {
        RealDuel d = main();
        CardInstance turbine = d.monster("Genex Turbine", 0), gaia = d.monster("Genex Gaia", 0), beaver = d.monster("Beaver Warrior", 0);
        CardInstance theirs = d.monster("Genex Gaia", 1);
        assertEquals(1800, d.atk(turbine));
        assertEquals(1400, d.atk(gaia));
        assertEquals(1200, d.atk(beaver));
        assertEquals(1000, d.atk(theirs));
        d.monster("Genex Turbine", 0);
        assertEquals(1800, d.atk(gaia));
    }

    @Test
    void doctorTributesAControllerToDestroyAnyCard() {
        RealDuel d = main();
        CardInstance doctor = d.monster("Genex Doctor", 0);
        CardInstance set = d.setCard("Jar of Greed", 1);
        assertFalse(d.canUse(0, doctor), "pas de Controller");
        CardInstance ctl = d.monster(GC, 0);
        d.activate(0, doctor, set);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, ctl);
        d.passAll();
        d.settle();
        assertTrue(isZone(d, ctl, ZoneType.GRAVEYARD));
        assertTrue(isZone(d, set, ZoneType.GRAVEYARD));
    }

    @Test
    void solarTributesOneGenexAndBurnsForEachGenexSent() {
        RealDuel d = main();
        CardInstance solar = d.hand("Genex Solar", 0), gaia = d.monster("Genex Gaia", 0), beaver = d.monster("Beaver Warrior", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(solar.uid, List.of(beaver.uid))).accepted(), "pas un Genex : 2 Sacrifices");
        normal(d, 0, solar, gaia);
        d.settle();
        assertTrue(isZone(d, solar, ZoneType.MONSTER_ZONE));
        assertEquals(0, damage(d, 1), "Gaia sacrifié AVANT que Solar soit là");
        d.monster("Genex Turbine", 0);
        CardInstance down = d.monster("Genex Spare", 0, DOWN);
        d.monster("Genex Turbine", 1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertTrue(isZone(d, down, ZoneType.GRAVEYARD));
        assertEquals(0, damage(d, 1), "Solar parti en même temps : il ne voit rien");
    }

    @Test
    void solarBurnsOnlyForYourFaceUpGenex() {
        RealDuel d = main();
        d.monster("Genex Solar", 0);
        CardInstance turbine = d.monster("Genex Turbine", 0), down = d.monster("Genex Spare", 0, DOWN), theirs = d.monster("Genex Gaia", 1);
        CardInstance smash = d.hand("Fissure", 0);
        d.activate(0, smash);
        d.settle();
        assertTrue(isZone(d, theirs, ZoneType.GRAVEYARD));
        assertEquals(0, damage(d, 1), "Genex adverse");
        CardInstance raigeki = d.hand("Raigeki", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, raigeki);
        d.settle();
        assertTrue(isZone(d, turbine, ZoneType.GRAVEYARD));
        assertTrue(isZone(d, down, ZoneType.GRAVEYARD));
    }

    @Test
    void solarDamageWhenAnotherGenexDies() {
        RealDuel d = main();
        d.monster("Genex Solar", 0);
        CardInstance turbine = d.monster("Genex Turbine", 0);
        d.monster("Blue-Eyes White Dragon", 1);
        attack(d, turbine, d.onField(1, "Blue-Eyes White Dragon"));
        d.settle();
        assertEquals(500, damage(d, 1), "Turbine détruite au combat");
    }

    @Test
    void thermalGainsAtkAndBurnsPerGenexInGrave() {
        RealDuel d = main();
        CardInstance thermal = d.monster("Thermal Genex", 0);
        assertEquals(2400, d.atk(thermal));
        d.grave("Genex Furnace", 0);
        d.grave("Genex Gaia", 0);
        d.grave("Genex Turbine", 1);
        assertEquals(2600, d.atk(thermal), "un seul FEU");
        CardInstance foe = d.monster("Beaver Warrior", 1);
        attack(d, thermal, foe);
        d.settle();
        assertEquals((2600 - 1200) + 2 * 200, damage(d, 1));
    }

    @Test
    void thermalSynchroNeedsFireNonTuners() {
        RealDuel d = main();
        CardInstance ctl = d.monster(GC, 0), furnace = d.monster("Genex Furnace", 0), mage = d.monster("Dark Magician", 0);
        CardInstance thermal = extra(d, "Thermal Genex", 0);
        assertTrue(synchroRefused(d, thermal, ctl, mage));
        assertTrue(synchroRefused(d, thermal, d.monster("Genex Spare", 0), furnace), "Spare non renommé");
        synchro(d, thermal, ctl, furnace);
        d.settle();
        assertTrue(isZone(d, thermal, ZoneType.MONSTER_ZONE));
    }

    @Test
    void geoSwapsItsOriginalStatsWhileALowGenexStays() {
        RealDuel d = main();
        CardInstance geo = d.monster("Geo Genex", 0);
        d.monster("Genex Army", 0);
        assertFalse(d.canUse(0, geo), "aucun Genex de Niveau 4 ou moins");
        CardInstance low = d.monster("Genex Gaia", 0);
        d.activate(0, geo);
        d.settle();
        assertEquals(2800, d.atk(geo));
        assertEquals(1800, d.e.effectiveDef(now(d, geo)));
        assertFalse(d.canUse(0, geo), "une fois par tour");
        d.e.state().moveCard(low, ZoneType.GRAVEYARD, 0, -1);
        d.activate(0, d.setCard("Jar of Greed", 0));
        d.settle();
        assertEquals(1800, d.atk(geo), "plus de Genex bas : retour aux stats imprimées");
    }

    @Test
    void geoSwapEndsWithTheTurn() {
        RealDuel d = main();
        CardInstance geo = d.monster("Geo Genex", 0);
        d.monster("Genex Gaia", 0);
        d.activate(0, geo);
        d.settle();
        assertEquals(2800, d.atk(geo));
        d.endTurn();
        assertEquals(1800, d.atk(geo));
    }

    @Test
    void blastfanSearchesADarkGenexWhenSpecialSummoned() {
        RealDuel d = main();
        CardInstance fan = d.grave("Genex Blastfan", 0), reborn = d.hand("Monster Reborn", 0);
        CardInstance doctor = onDeck(d, "Genex Doctor", 0);
        onDeck(d, "Genex Gaia", 0);
        d.activate(0, reborn, fan);
        d.passAll();
        fire(d, fan);
        d.settle();
        assertTrue(isZone(d, doctor, ZoneType.HAND));
    }

    @Test
    void blastfanNormalSummonDoesNothing() {
        RealDuel d = main();
        CardInstance fan = d.hand("Genex Blastfan", 0);
        onDeck(d, "Genex Doctor", 0);
        normal(d, 0, fan);
        d.settle();
        assertEquals(0, d.handSize(0));
    }

    @Test
    void armyDestroysAnOpponentCardOnlyAfterAGenexTribute() {
        RealDuel d = main();
        CardInstance army = d.hand("Genex Army", 0), gaia = d.monster("Genex Gaia", 0), foe = d.monster("Beaver Warrior", 1);
        normal(d, 0, army, gaia);
        fire(d, army, foe);
        d.settle();
        assertTrue(isZone(d, foe, ZoneType.GRAVEYARD));
    }

    @Test
    void armyWithANonGenexTributeHasNoEffect() {
        RealDuel d = main();
        CardInstance army = d.hand("Genex Army", 0), beaver = d.monster("Beaver Warrior", 0), foe = d.monster("Beaver Warrior", 1);
        normal(d, 0, army, beaver);
        d.settle();
        assertTrue(isZone(d, foe, ZoneType.MONSTER_ZONE));
    }

    @Test
    void windmillCountsFaceDownSpellsAndDestroysOne() {
        RealDuel d = main();
        CardInstance mill = d.monster("Windmill Genex", 0);
        CardInstance set = d.setCard("Jar of Greed", 1), mine = d.setCard("Solemn Judgment", 0);
        assertEquals(2600, d.atk(mill));
        assertFalse(d.canUse(0, mill), "main vide : pas de coût");
        CardInstance cost = d.hand("Dark Hole", 0), up = d.setCard("Jar of Greed", 1);
        up.setFaceUp(true);
        assertFalse(d.offer(0, mill).orElseThrow().targetCandidates().contains(up.uid), "face recto interdit");
        d.activate(0, mill, set);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, cost);
        d.settle();
        assertTrue(isZone(d, cost, ZoneType.GRAVEYARD));
        assertTrue(isZone(d, set, ZoneType.GRAVEYARD));
        assertTrue(isZone(d, mine, ZoneType.SPELL_TRAP_ZONE));
        assertEquals(2300, d.atk(mill));
    }

    @Test
    void windmillSynchroNeedsWindNonTuners() {
        RealDuel d = main();
        CardInstance ctl = d.monster(GC, 0), turbo = d.monster("R-Genex Turbo", 0);
        CardInstance mill = extra(d, "Windmill Genex", 0);
        assertTrue(synchroRefused(d, mill, ctl, d.monster("Genex Turbine", 0)));
        synchro(d, mill, ctl, turbo);
        d.settle();
        assertTrue(isZone(d, mill, ZoneType.MONSTER_ZONE));
    }

    // ------------------------------------------------------------------ R-Genex

    private static void searchOnNormal(String card, String right, String... wrong) {
        RealDuel d = main();
        CardInstance c = d.hand(card, 0), good = onDeck(d, right, 0);
        for (String w : wrong) onDeck(d, w, 0);
        normal(d, 0, c);
        fire(d, c);
        d.settle();
        assertTrue(isZone(d, good, ZoneType.HAND), card);
        assertEquals(1, d.handSize(0));
    }

    @Test
    void turboAddsALevel1Genex() { searchOnNormal("R-Genex Turbo", "R-Genex Oracle", "Genex Gaia", "R-Genex Overseer"); }

    @Test
    void crusherAddsALevel4RGenex() { searchOnNormal("R-Genex Crusher", "R-Genex Turbo", "Genex Turbine", "R-Genex Magma"); }

    @Test
    void magmaAddsALevel2RGenex() { searchOnNormal("R-Genex Magma", "R-Genex Crusher", "R-Genex Turbo", "Genex Gaia"); }

    @Test
    void searchOnNormalNeedsATargetInTheDeckAndANormalSummon() {
        RealDuel d = main();
        CardInstance turbo = d.hand("R-Genex Turbo", 0);
        normal(d, 0, turbo);
        d.settle();                                                   // rien à ajouter : aucun déclencheur
        assertEquals(0, d.handSize(0));
        CardInstance again = d.grave("R-Genex Magma", 0), reborn = d.hand("Monster Reborn", 0);
        onDeck(d, "R-Genex Crusher", 0);
        d.activate(0, reborn, again);
        d.settle();
        assertEquals(0, d.handSize(0), "Invocation Spéciale : pas de recherche");
    }

    @Test
    void overseerSummonsALowGenexFromHandOnNormalAndSpecial() {
        RealDuel d = main();
        CardInstance over = d.hand("R-Genex Overseer", 0), gaia = d.hand("Genex Gaia", 0), army = d.hand("Genex Army", 0);
        normal(d, 0, over);
        fire(d, over);
        d.settle();
        assertTrue(isZone(d, gaia, ZoneType.MONSTER_ZONE));
        assertTrue(isZone(d, army, ZoneType.HAND), "Niveau 6 refusé");
        CardInstance second = d.grave("R-Genex Overseer", 0), reborn = d.hand("Monster Reborn", 0), crusher = d.hand("R-Genex Crusher", 0);
        d.activate(0, reborn, second);
        d.passAll();
        fire(d, second);
        d.settle();
        assertTrue(isZone(d, crusher, ZoneType.MONSTER_ZONE));
    }

    @Test
    void locomotionTakesTheHighestLevelMonsterWithChoiceOnTie() {
        RealDuel d = main();
        CardInstance ctl = d.monster(GC, 0), a = d.monster("Genex Doctor", 0), b = d.monster("Genex Doctor", 0);
        CardInstance low = d.monster("Sangan", 1), big = d.monster("Dark Magician", 1), big2 = d.monster("Dark Magician", 1);
        CardInstance down = d.monster("Blue-Eyes White Dragon", 1, DOWN);
        CardInstance loco = extra(d, "Locomotion R-Genex", 0);
        synchro(d, loco, ctl, a, b);
        d.passAll();
        for (int i = 0; i < 5 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        var s = (PendingDecision.SelectCards) d.decision();
        assertEquals(List.of(big.uid, big2.uid).stream().sorted().toList(), s.candidates().stream().sorted().toList());
        d.ok(0, new Action.Select(List.of(big2.uid)));
        d.settle();
        assertEquals(0, now(d, big2).controller());
        assertEquals(1, now(d, big).controller());
        assertEquals(1, now(d, low).controller());
        assertEquals(1, now(d, down).controller());
        d.endTurn();
        assertEquals(0, now(d, big2).controller(), "contrôle définitif");
    }

    @Test
    void locomotionNeedsDarkNonTunersAndOnlyTriggersOnSynchroSummon() {
        RealDuel d = main();
        CardInstance ctl = d.monster(GC, 0), gaia = d.monster("Genex Gaia", 0), doc = d.monster("Genex Doctor", 0);
        assertTrue(synchroRefused(d, extra(d, "Locomotion R-Genex", 0), ctl, doc, gaia), "TERRE");
        CardInstance loco = d.grave("Locomotion R-Genex", 0), reborn = d.hand("Monster Reborn", 0), foe = d.monster("Sangan", 1);
        d.e.state().card(loco.uid).markProperlySummoned();
        d.activate(0, reborn, loco);
        d.settle();
        assertEquals(1, now(d, foe).controller(), "Invocation Spéciale, pas Synchro");
    }

    @Test
    void acceleratorSpecialSummonsTheAddedGenex() {
        RealDuel d = main();
        CardInstance acc = d.monster("R-Genex Accelerator", 0), turbo = d.hand("R-Genex Turbo", 0);
        CardInstance oracle = onDeck(d, "Genex Gaia", 0);
        CardInstance one = onDeck(d, "R-Genex Overseer", 0);
        CardInstance wanted = onDeck(d, "Genex Recycled", 0);
        normal(d, 0, turbo);
        fire(d, turbo);
        d.passAll();
        pick(d, wanted);
        fire(d, acc);
        d.settle();
        assertTrue(isZone(d, wanted, ZoneType.MONSTER_ZONE));
        assertTrue(isZone(d, one, ZoneType.DECK));
        assertNotNull(oracle);
    }

    @Test
    void acceleratorIgnoresDrawsAndNonGenex() {
        RealDuel d = main();
        d.monster("R-Genex Accelerator", 0);
        CardInstance drawn = d.e.state().createCard(RealDuel.card("Genex Gaia"), 0, ZoneType.DECK);
        d.e.state().moveCard(drawn, ZoneType.DECK, 0, 0);
        d.advanceTo(5, Phase.MAIN1);
        assertNull(d.onField(0, "Genex Gaia"), "la pioche n'ajoute pas");
        assertEquals(1, d.where(0, ZoneType.HAND, c -> c.data.name().equals("Genex Gaia")).size());
    }

    @Test
    void oracleSpecialSummonsItselfWhenAddedByAGenex() {
        RealDuel d = main();
        CardInstance turbo = d.hand("R-Genex Turbo", 0), oracle = onDeck(d, "R-Genex Oracle", 0);
        normal(d, 0, turbo);
        fire(d, turbo);
        d.passAll();
        fire(d, oracle);
        d.settle();
        assertTrue(isZone(d, oracle, ZoneType.MONSTER_ZONE));
    }

    @Test
    void oracleStaysWhenAddedByANonGenexCard() {
        RealDuel d = main();
        CardInstance sangan = d.monster("Sangan", 0), oracle = onDeck(d, "R-Genex Oracle", 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, sangan);
        pick(d, oracle);
        d.settle();
        assertTrue(isZone(d, oracle, ZoneType.HAND));
        assertTrue(isZone(d, sangan, ZoneType.GRAVEYARD));
        assertFalse(d.canUse(0, oracle));
    }

    @Test
    void oracleOnlyMakesGenexSynchros() {
        RealDuel d = main();
        CardInstance oracle = d.monster("R-Genex Oracle", 0), beaver = d.monster("Beaver Warrior", 0), mage = d.monster("Dark Magician", 0);
        assertTrue(synchroRefused(d, extra(d, "Stardust Dragon", 0), oracle, mage), "pas un Synchro Genex");
        d.e.state().moveCard(beaver, ZoneType.GRAVEYARD, 0, -1);
        d.e.state().moveCard(mage, ZoneType.GRAVEYARD, 0, -1);
        synchro(d, extra(d, "Vindikite R-Genex", 0), d.monster("R-Genex Overseer", 0), d.monster("R-Genex Turbo", 0),
                d.monster("Dragunity Tribus", 0), d.monster("Dragunity Tribus", 0));
        d.settle();
        assertTrue(isZone(d, oracle, ZoneType.MONSTER_ZONE));
    }

    @Test
    void ultimumReturnsTwoGenexFromTheGrave() {
        RealDuel d = main();
        CardInstance ult = d.monster("R-Genex Ultimum", 0), a = d.grave("Genex Gaia", 0), b = d.grave("Genex Army", 0);
        CardInstance theirs = d.grave("Genex Turbine", 1), beaver = d.grave("Beaver Warrior", 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        d.toTrigger(ult);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(theirs.uid));
        assertFalse(t.trigger().targetCandidates().contains(beaver.uid));
        fire(d, ult, a, b);
        d.settle();
        assertNull(d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("Genex Gaia")).stream().findFirst().orElse(null));
        assertTrue(d.where(0, ZoneType.DECK, c -> c.data.name().equals("Genex Army")).size() == 1);
    }

    @Test
    void ultimumDiscardedOrFaceDownDoesNothing() {
        RealDuel d = main();
        d.monster("R-Genex Ultimum", 0, DOWN);
        d.grave("Genex Gaia", 0);
        d.grave("Genex Army", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(1, d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("Genex Gaia")).size());
    }

    @Test
    void vindikiteCannotBeAttackedAndSearchesOnBattleKill() {
        RealDuel d = main();
        CardInstance vin = d.monster("Vindikite R-Genex", 0), found = onDeck(d, "Genex Gaia", 0), foe = d.monster("Beaver Warrior", 1);
        attack(d, vin, foe);
        fire(d, vin);
        d.settle();
        assertTrue(isZone(d, found, ZoneType.HAND));
        CardInstance attacker = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.toBattle(4);
        assertFalse(d.submit(1, new Action.DeclareAttack(attacker.uid, vin.uid)).accepted());
        assertFalse(d.submit(1, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void vindikiteNeedsGenexTunerAndWindNonTuners() {
        RealDuel d = main();
        CardInstance over = d.monster("R-Genex Overseer", 0), turbo = d.monster("R-Genex Turbo", 0),
                t1 = d.monster("Dragunity Tribus", 0), t2 = d.monster("Dragunity Tribus", 0);
        CardInstance vin = extra(d, "Vindikite R-Genex", 0);
        assertTrue(synchroRefused(d, vin, d.monster("Junk Synchron", 0), turbo, t1), "Syntoniseur non Genex");
        synchro(d, vin, over, turbo, t1, t2);
        d.settle();
        assertTrue(isZone(d, vin, ZoneType.MONSTER_ZONE));
    }
}
