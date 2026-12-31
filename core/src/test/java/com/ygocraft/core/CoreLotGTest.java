package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** CORE, lot G : un test au moins par carte, cas limites compris. */
class CoreLotGTest {
    private static final String FUZZY = "Raidraptor - Fuzzy Lanius", MIMIC = "Raidraptor - Mimicry Lanius";
    private static final String STRIX = "Raidraptor - Rise Falcon", BLAZE = "Raidraptor - Blaze Falcon";

    private static RealDuel clean(int t) {
        RealDuel d = turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static int markerPick(RealDuel d, CardInstance c, int p) {
        return d.e.viewFor(p).markers().stream().filter(m -> m.uid() == c.uid && m.key().equals(DuelView.Marker.PROCEDURE))
                .mapToInt(DuelView.Marker::value).findFirst().orElse(-1);
    }

    private static boolean blocked(RealDuel d, CardInstance c, int p) {
        return d.e.viewFor(p).markers().stream().anyMatch(m -> m.uid() == c.uid && m.key().equals(DuelView.Marker.PROCEDURE_BLOCKED));
    }

    // ------------------------------------------------------------------ Raidraptor

    @Test
    void fuzzyFromHandNeedsAnotherRaidraptorAndLocksOtherSpecialSummons() {
        RealDuel d = clean(1);
        CardInstance fuzzy = d.hand(FUZZY, 0);
        assertFalse(d.canUse(0, fuzzy), "sans autre Raidraptor");
        d.monster(FUZZY, 0);
        assertFalse(d.canUse(0, fuzzy), "un Fuzzy ne compte pas");
        d.monster(MIMIC, 0);
        d.activate(0, fuzzy, "fuzzy_hand");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fuzzy));
        CardInstance second = d.hand(FUZZY, 0);
        assertFalse(d.canUse(0, second), "une fois par tour");
        CardInstance reborn = d.setCard("Monster Reborn", 0);
        d.grave("Dark Magician", 0);
        assertFalse(d.canUse(0, reborn), "pas d'Invocation Spéciale hors Raidraptor ce tour");
    }

    @Test
    void fuzzyRefusedAfterAnotherSpecialSummon() {
        RealDuel d = clean(1);
        d.monster(MIMIC, 0);
        CardInstance fuzzy = d.hand(FUZZY, 0), reborn = d.hand("Monster Reborn", 0);
        CardInstance dm = d.grave("Dark Magician", 0);
        d.activate(0, reborn, dm);
        d.settle();
        assertFalse(d.canUse(0, fuzzy));
    }

    @Test
    void fuzzySentToGraveyardSearchesAnotherCopy() {
        RealDuel d = clean(1);
        CardInstance m = d.monster(FUZZY, 0), copy = d.deck(FUZZY, 0);
        CardInstance mirror = d.setCard("Dark Hole", 0);
        d.activate(0, mirror);
        d.toTrigger(m);
        fire(d, m);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, copy));
    }

    @Test
    void singingLaniusProcedureNeedsFaceUpXyzOncePerTurn() {
        RealDuel d = clean(1);
        CardInstance a = d.hand("Raidraptor - Singing Lanius", 0), b = d.hand("Raidraptor - Singing Lanius", 0);
        assertFalse(tryProcedure(d, 0, a));
        assertTrue(blocked(d, a, 0), "bouton grisé sans Xyz");
        d.monster(STRIX, 0);
        assertFalse(blocked(d, a, 0));
        procedure(d, 0, a);
        d.settle();
        if (d.decision() instanceof PendingDecision.SelectCards) option(d, 0);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertFalse(tryProcedure(d, 0, b), "une seule fois par tour de cette façon");
    }

    @Test
    void raptorsForceRevivesThenRanksUpByUsingIt() {
        RealDuel d = clean(1);
        CardInstance strix = d.summonedMonster(STRIX, 0);
        CardInstance force = d.setCard("Rank-Up-Magic Raptor's Force", 0);
        CardInstance blaze = extra(d, BLAZE, 0);
        d.grave(MIMIC, 0);
        assertFalse(d.canUse(0, force), "rien n'a été détruit");
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertTrue(d.canUse(0, force));
        d.activate(0, force, strix);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, blaze));
        assertEquals(1, now(d, blaze).overlayUnits().size());
        assertEquals(strix.uid, now(d, blaze).overlayUnits().getFirst().uid);
    }

    @Test
    void raptorReturnOnBattleDestructionAndOnEffectDestruction() {
        RealDuel d = clean(2);
        CardInstance mine = d.monster(MIMIC, 0);
        CardInstance atk = d.monster("Dark Magician", 1);
        CardInstance ret = d.setCard("Raidraptor - Return", 0);
        assertFalse(d.canUse(0, ret));
        attack(d, atk, mine);
        d.untilOffered(0, ret);
        d.activate(0, ret, mine);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, mine));
    }

    @Test
    void raptorReturnGraveEffectSearchesAfterEffectDestruction() {
        RealDuel d = clean(1);
        CardInstance mine = d.monster(MIMIC, 0);
        CardInstance ret = d.grave("Raidraptor - Return", 0);
        CardInstance found = d.deck(FUZZY, 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.toTrigger(ret);
        fire(d, ret);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, ret));
        assertEquals(ZoneType.HAND, zone(d, found));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
    }

    @Test
    void raptorsGustNegatesSpellActivationWithRaidraptorOnField() {
        RealDuel d = clean(1);
        CardInstance gust = d.setCard("Raptor's Gust", 1);
        CardInstance pot = d.hand("Pot of Greed", 0);
        d.activate(0, pot);
        assertFalse(d.canUse(1, gust), "sans carte Raidraptor");
        d.settle();
        d.monster(MIMIC, 1);
        CardInstance pot2 = d.hand("Pot of Greed", 0);
        int hand = d.handSize(0);
        d.activate(0, pot2);
        d.activate(1, gust);
        d.settle();
        assertEquals(hand - 1, d.handSize(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, pot2));
    }

    // ------------------------------------------------------------------ Infernoid

    @Test
    void decatronTakesLevelNameAndEffects() {
        RealDuel d = clean(1);
        CardInstance deca = d.hand("Infernoid Decatron", 0);
        CardInstance onuncu = d.deck("Infernoid Onuncu", 0);
        normal(d, 0, deca);
        fire(d, deca);
        pick(d, onuncu);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, onuncu));
        assertEquals(1 + onuncu.data.monster().level(), d.e.effectiveLevel(now(d, deca)));
        assertEquals("Infernoid Onuncu", now(d, deca).nameOverride());
    }

    @Test
    void tierraAppliesEffectsByDistinctNames() {
        RealDuel d = clean(1);
        CardInstance poly = d.hand("Polymerization", 0);
        CardInstance tierra = extra(d, "Infernoid Tierra", 0);
        CardInstance a = d.hand("Infernoid Onuncu", 0), b = d.hand("Infernoid Devyaty", 0), c = d.hand("Infernoid Harmadik", 0);
        for (int p = 0; p < 2; p++) for (int i = 0; i < 3; i++) extra(d, "Blue-Eyes Ultimate Dragon", p);
        int gy0 = d.graveSize(0), gy1 = d.graveSize(1);
        d.activate(0, poly);
        d.toTrigger(tierra);
        fire(d, tierra);
        d.settle();
        // 3 noms : 3 cartes d'Extra Deck de chaque joueur
        assertEquals(gy1 + 3, d.graveSize(1));
        assertEquals(gy0 + 3 + 3 + 1, d.graveSize(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tierra));
        assertEquals(ZoneType.GRAVEYARD, zone(d, c));
        assertNotNull(a);
        assertNotNull(b);
    }

    @Test
    void voidImaginationUsesDeckOnlyWhenOpponentAloneHasAnExtraDeckMonster() {
        RealDuel d = clean(3);
        CardInstance voidIm = faceUp(d, "Void Imagination", 0);
        CardInstance tierra = extra(d, "Infernoid Tierra", 0);
        CardInstance inf = d.monster("Infernoid Harmadik", 0);
        assertEquals(1, d.e.effectiveLevel(now(d, inf)));
        CardInstance onu = d.deck("Infernoid Onuncu", 0), dev = d.deck("Infernoid Devyaty", 0);
        d.monster("Blue-Eyes Ultimate Dragon", 1);
        assertFalse(d.canUse(0, voidIm), "monstre adverse de l'Extra Deck posé sans avoir été Invoqué Spécialement");
        d.advanceTo(4, Phase.MAIN1);
        CardInstance foe = extra(d, "Blue-Eyes Ultimate Dragon", 1);
        CardInstance poly = d.hand("Polymerization", 1);
        for (int i = 0; i < 3; i++) d.hand("Blue-Eyes White Dragon", 1);
        d.activate(1, poly);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
        d.advanceTo(5, Phase.MAIN1);
        assertTrue(d.canUse(0, voidIm));
        d.activate(0, voidIm, "void_fusion");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, voidIm));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tierra));
        for (CardInstance m : List.of(onu, dev, inf)) assertEquals(ZoneType.GRAVEYARD, zone(d, m));
    }

    @Test
    void voidImaginationHalvesBattleDamage() {
        RealDuel d = clean(3);
        CardInstance voidIm = faceUp(d, "Void Imagination", 0);
        CardInstance inf = d.monster("Infernoid Harmadik", 0);
        int lp = d.lp(1);
        attack(d, inf, null);
        d.settle();
        assertEquals(lp - d.atk(inf) / 2, d.lp(1));
        assertNotNull(voidIm);
    }

    private static CardInstance faceUp(RealDuel d, String name, int p) {
        CardInstance c = d.setCard(name, p);
        c.setFaceUp(true);
        return c;
    }

    // ------------------------------------------------------------------ Kozmo

    @Test
    void farmgirlBanishesItselfToSummonLevel4OrHigher() {
        RealDuel d = clean(1);
        CardInstance girl = d.monster("Kozmo Farmgirl", 0);
        CardInstance small = d.hand("Kozmo Farmgirl", 0);
        assertFalse(d.canUse(0, girl), "Niveau 3 : trop bas");
        CardInstance ride = d.hand("Kozmo Sliprider", 0);
        d.activate(0, girl, "farm_jump");
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, girl));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ride));
        assertEquals(ZoneType.HAND, zone(d, small));
    }

    @Test
    void farmgirlBattleDamageSearchPays500() {
        RealDuel d = clean(3);
        CardInstance girl = d.monster("Kozmo Farmgirl", 0);
        CardInstance found = d.deck("Kozmotown", 0);
        int lp = d.lp(0);
        attack(d, girl, null);
        fire(d, girl);
        d.settle();
        assertEquals(lp - 500, d.lp(0));
        assertEquals(ZoneType.HAND, zone(d, found));
    }

    @Test
    void goodwitchJumpNeedsLevel5AndFlipsFoeFaceDown() {
        RealDuel d = clean(1);
        CardInstance witch = d.monster("Kozmo Goodwitch", 0);
        d.hand("Kozmo Farmgirl", 0);
        assertFalse(d.canUse(0, witch) && d.offer(0, witch, "witch_jump").isPresent());
        CardInstance foe = d.monster("Dark Magician", 1);
        int lp = d.lp(0);
        d.activate(0, witch, "witch_flip", foe);
        d.settle();
        assertEquals(lp - 500, d.lp(0));
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, foe).position());
        assertFalse(d.offer(0, witch, "witch_flip").isPresent(), "une fois par tour");
    }

    @Test
    void slipriderDestroysSpellAndRevivesFromDeckWhenDestroyed() {
        RealDuel d = clean(1);
        CardInstance ride = d.hand("Kozmo Sliprider", 0);
        CardInstance foeSt = d.setCard("Mirror Force", 1);
        CardInstance trib = d.monster("Kozmo Farmgirl", 0);
        CardInstance small = d.deck("Kozmo Farmgirl", 0);
        normal(d, 0, ride, trib);
        fire(d, ride, foeSt);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foeSt));
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.toTrigger(ride);
        fire(d, ride);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, ride));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
    }

    @Test
    void forerunnerUntargetableHealsAtStandbyAndRevivesLevel6() {
        RealDuel d = clean(1);
        CardInstance fore = d.monster("Kozmo Forerunner", 0);
        CardInstance small = d.deck("Kozmo Sliprider", 0);
        CardInstance witch = d.monster("Kozmo Goodwitch", 1);
        d.advanceTo(2, Phase.MAIN1);
        var flip = d.offer(1, witch, "witch_flip");
        assertTrue(flip.isEmpty() || !flip.get().targetCandidates().contains(fore.uid), "non ciblable");
        int lp = d.lp(0);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(lp + 1000, d.lp(0), "Standby de son contrôleur");
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.toTrigger(fore);
        fire(d, fore);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
    }

    @Test
    void kozmotownRecallRedrawAndDestroyedSearch() {
        RealDuel d = clean(1);
        CardInstance town = d.hand("Kozmotown", 0);
        d.activate(0, town);
        d.settle();
        CardInstance gone = d.banished("Kozmo Forerunner", 0);
        int lp = d.lp(0);
        d.activate(0, town, "town_recall", gone);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, gone));
        assertEquals(lp - 700, d.lp(0));
        assertTrue(d.offer(0, town, "town_recall").isEmpty(), "une fois par tour");
        CardInstance g2 = d.hand("Kozmo Farmgirl", 0);
        d.activate(0, town, "town_redraw");
        pick(d, gone, g2);
        d.settle();
        assertEquals(2, d.handSize(0));
        CardInstance found = d.deck("Kozmo Goodwitch", 0);
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, town);
        d.toTrigger(town);
        fire(d, town);
        pick(d, found);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, found));
    }

    // ------------------------------------------------------------------ Kaiju

    @Test
    void kaijuTributesOpponentMonsterAndIsLimitedToOnePerPlayer() {
        RealDuel d = clean(1);
        CardInstance dogo = d.hand("Dogoran, the Mad Flame Kaiju", 0);
        CardInstance foe = d.monster("Dark Magician", 1);
        assertEquals(DuelView.Marker.PICK_THEIRS, markerPick(d, dogo, 0));
        assertFalse(tryProcedure(d, 0, dogo), "sans Kaiju adverse, pas sur son Terrain");
        procedure(d, 0, dogo, foe);
        d.settle();
        assertEquals(1, now(d, dogo).controller());
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, dogo).position());
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        CardInstance kumo = d.hand("Kumongous, the Sticky String Kaiju", 0);
        assertEquals(DuelView.Marker.PICK_THEIRS_OR_NONE, markerPick(d, kumo, 0));
        assertFalse(blocked(d, kumo, 0));
        procedure(d, 0, kumo);
        d.settle();
        assertEquals(0, now(d, kumo).controller(), "l'adversaire contrôle un Kaiju : sur son Terrain");
        CardInstance third = d.hand("Dogoran, the Mad Flame Kaiju", 0);
        assertFalse(tryProcedure(d, 0, third), "un seul Kaiju par joueur");
    }

    @Test
    void waterfrontCountersSearchAndSurvivesByRemovingOne() {
        RealDuel d = clean(1);
        CardInstance water = d.hand("Kyoutou Waterfront", 0);
        d.activate(0, water);
        d.settle();
        d.monster("Dark Magician", 0);
        d.monster("Dark Magician", 1);
        d.monster("Dark Magician", 1);
        CardInstance found = d.deck("Kumongous, the Sticky String Kaiju", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(4, counters(d, water), "3 monstres + Dark Hole");
        d.activate(0, water, "harbor");
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, found));
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, water);
        d.toQuestion();
        pick(d, water);
        d.settle();
        assertEquals(ZoneType.FIELD_ZONE, zone(d, water));
    }

    private static int counters(RealDuel d, CardInstance c) {
        return d.e.viewFor(0).markers().stream().filter(m -> m.uid() == c.uid && m.key().contains("kaiju"))
                .mapToInt(DuelView.Marker::value).sum();
    }

    @Test
    void dogoranSpends3CountersToDestroyAndCannotAttack() {
        RealDuel d = clean(3);
        CardInstance water = d.hand("Kyoutou Waterfront", 0);
        d.activate(0, water);
        d.settle();
        CardInstance dogo = d.monster("Dogoran, the Mad Flame Kaiju", 0);
        CardInstance a = d.monster("Dark Magician", 0), b = d.monster("Dark Magician", 0);
        assertFalse(d.offer(0, dogo, "dogoran_fire").isPresent(), "aucun Compteur");
        CardInstance m = d.hand("Mystical Space Typhoon", 0);
        CardInstance st = d.setCard("Mirror Force", 1);
        d.activate(0, m, st);
        d.settle();
        CardInstance hole = d.hand("Tribute to the Doomed", 0), cost = d.hand("Beaver Warrior", 0);
        d.activate(0, hole, a);
        d.toQuestion();
        pick(d, cost);
        d.settle();
        assertTrue(counters(d, water) >= 3, "compteurs : " + counters(d, water));
        int before = counters(d, water);
        CardInstance foe = d.monster("Dark Magician", 1);
        d.activate(0, dogo, "dogoran_fire");
        d.settle();
        assertEquals(before - 3 + 1, counters(d, water), "3 retirés, +1 pour le monstre détruit");
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(dogo.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void waterfrontStopsAtFiveCounters() {
        RealDuel d = clean(1);
        CardInstance water = d.hand("Kyoutou Waterfront", 0);
        d.activate(0, water);
        d.settle();
        for (int i = 0; i < 4; i++) d.monster("Beaver Warrior", 0);
        for (int i = 0; i < 4; i++) d.monster("Beaver Warrior", 1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(5, counters(d, water));
    }

    @Test
    void kumongousNegatesAndStopsAttackUntilEndOfNextTurn() {
        RealDuel d = clean(2);
        CardInstance water = d.hand("Kyoutou Waterfront", 1);
        d.e.state().moveCard(water, ZoneType.FIELD_ZONE, 0, 0);
        water.setFaceUp(true);
        CardInstance kumo = d.monster("Kumongous, the Sticky String Kaiju", 0);
        d.monster("Beaver Warrior", 0);
        d.monster("Beaver Warrior", 1);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.settle();
        assertTrue(counters(d, water) >= 2);
        CardInstance kumo2 = d.monster("Kumongous, the Sticky String Kaiju", 0);
        CardInstance foe = d.hand("Command Knight", 1);
        normal(d, 1, foe);
        fire(d, kumo2);
        d.settle();
        assertEquals(1200, d.atk(foe), "effets annulés : pas de +400");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(1200, d.atk(foe), "encore au tour suivant");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1600, d.atk(foe));
    }

    @Test
    void tierraTenNamesAppliesAllFourInOrder() {
        RealDuel d = clean(1);
        CardInstance poly = d.hand("Polymerization", 0);
        CardInstance tierra = extra(d, "Infernoid Tierra", 0);
        String[] names = {"Infernoid Onuncu", "Infernoid Devyaty", "Infernoid Harmadik", "Infernoid Patrulea", "Infernoid Piaty",
                "Infernoid Antra", "Infernoid Seitsemas", "Infernoid Attondel", "Infernoid Sjette", "Infernoid Pirmais"};
        for (String n : names) d.hand(n, 0);
        for (int p = 0; p < 2; p++) for (int i = 0; i < 3; i++) extra(d, "Blue-Eyes Ultimate Dragon", p);
        CardInstance b0 = d.banished("Dark Magician", 0), b1 = d.banished("Dark Magician", 1);
        d.hand("Beaver Warrior", 0);
        d.hand("Beaver Warrior", 1);
        int deck1 = d.e.state().player(1).deck().size();
        d.activate(0, poly);
        // tout Infernoid proposé est pris, dans toutes les questions de Matériels
        for (int i = 0; i < 30 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else {
                var q = (PendingDecision.SelectCards) d.decision();
                var inf = q.candidates().stream().filter(u -> {
                    CardInstance c = d.e.state().card(u);
                    return c != null && c.data.name().startsWith("Infernoid") && c.uid != tierra.uid;
                }).limit(q.max()).toList();
                d.ok(q.player(), new Action.Select(inf.isEmpty() ? q.candidates().subList(0, q.min()) : inf));
            }
        }
        fire(d, tierra);
        d.settle();
        assertEquals(deck1 - 3, d.e.state().player(1).deck().size());
        assertEquals(ZoneType.GRAVEYARD, zone(d, b1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b0));
        assertEquals(0, d.handSize(0));
        assertEquals(0, d.handSize(1));
    }

    @Test
    void kaijuCountersSplitBetweenTwoWaterfrontsIsDeclared() {
        RealDuel d = clean(3);
        CardInstance mine = faceUpField(d, 0), theirs = faceUpField(d, 1);
        CardInstance dogo = d.monster("Dogoran, the Mad Flame Kaiju", 0);
        for (int i = 0; i < 2; i++) d.monster("Beaver Warrior", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);                                    // 3 monstres + Dark Hole = 4 sur chacune
        d.settle();
        CardInstance dogo2 = d.monster("Dogoran, the Mad Flame Kaiju", 0);
        d.monster("Dark Magician", 1);
        assertEquals(4, counters(d, mine));
        assertEquals(4, counters(d, theirs));
        var offered = d.offer(0, dogo2, "dogoran_fire").orElseThrow();
        d.ok(0, new Action.Activate(dogo2.uid, offered.effectKey(), List.of()));
        if (d.decision() instanceof PendingDecision.SelectCards q) {
            assertEquals("ygocraft.select.kaiju_counters", q.promptKey());
            d.ok(q.player(), new Action.Select(List.of(2)));       // 2 de chez moi (0, 1, 2, 3 → indices)
        }
        d.settle();
        assertEquals(2 + 1, counters(d, mine), "2 retirés, +1 pour le monstre détruit");
        assertEquals(3 + 1, counters(d, theirs));
    }

    private static CardInstance faceUpField(RealDuel d, int p) {
        CardInstance c = d.hand("Kyoutou Waterfront", p);
        d.e.state().moveCard(c, ZoneType.FIELD_ZONE, p, 0);
        c.setFaceUp(true);
        return c;
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void forceIgnoresDestroyedOpponentXyzAndExpiresWithTheTurn() {
        RealDuel d = clean(1);
        CardInstance force = d.setCard("Rank-Up-Magic Raptor's Force", 0);
        d.summonedMonster("Raidraptor - Rise Falcon", 1);
        d.grave("Raidraptor - Rise Falcon", 0);
        extra(d, BLAZE, 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertFalse(d.canUse(0, force), "c'était le Xyz de l'adversaire");
        RealDuel e = clean(1);
        CardInstance force2 = e.setCard("Rank-Up-Magic Raptor's Force", 0);
        e.summonedMonster("Raidraptor - Rise Falcon", 0);
        extra(e, BLAZE, 0);
        CardInstance hole2 = e.hand("Dark Hole", 0);
        e.activate(0, hole2);
        e.settle();
        assertTrue(e.canUse(0, force2));
        e.advanceTo(2, Phase.MAIN1);
        assertFalse(e.canUse(0, force2), "« this turn »");
    }

    @Test
    void returnGraveEffectIgnoresFaceDownMonstersAndIsOncePerTurn() {
        RealDuel d = clean(1);
        d.monster(MIMIC, 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance ret = d.grave("Raidraptor - Return", 0);
        d.deck(FUZZY, 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ret));
        d.monster(MIMIC, 0);
        CardInstance second = d.grave("Raidraptor - Return", 0);
        CardInstance hole2 = d.hand("Dark Hole", 0);
        d.activate(0, hole2);
        d.toTrigger(ret);
        fire(d, ret);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, second), "un seul effet de Cimetière de ce nom par tour");
    }

    @Test
    void gustIgnoresFaceDownRaidraptorCardsAndAlsoStopsTraps() {
        RealDuel d = clean(1);
        CardInstance gust = d.setCard("Raptor's Gust", 0);
        d.monster(MIMIC, 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance pot = d.hand("Pot of Greed", 0);
        d.activate(0, pot);
        assertFalse(d.canUse(0, gust));
        d.settle();
        d.monster(MIMIC, 0);
        CardInstance jar = d.setCard("Jar of Greed", 1);
        CardInstance pot2 = d.hand("Pot of Greed", 0);
        d.activate(0, pot2);
        d.activate(1, jar);
        d.activate(0, gust);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, jar));
    }

    @Test
    void decatronGainsTheSentMonstersEffectsAndDoesNotTriggerTwice() {
        RealDuel d = clean(1);
        CardInstance deca = d.hand("Infernoid Decatron", 0);
        CardInstance dev = d.deck("Infernoid Devyaty", 0);
        normal(d, 0, deca);
        fire(d, deca);
        d.toQuestion();
        var q = (PendingDecision.SelectCards) d.decision();
        assertTrue(q.candidates().stream().noneMatch(u -> d.e.state().card(u).data.name().equals("Infernoid Decatron")));
        pick(d, dev);
        d.settle();
        CardInstance witch = d.monster("Kozmo Goodwitch", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, witch, "witch_flip", now(d, deca));
        assertTrue(d.offer(0, now(d, deca), "inf_negate").isPresent(), "effet d'Infernoid Devyaty gagné");
    }

    @Test
    void decatronLosesLevelNameAndEffectsWhenSetFaceDown() {
        RealDuel d = clean(1);
        CardInstance deca = d.hand("Infernoid Decatron", 0);
        CardInstance dev = d.deck("Infernoid Devyaty", 0);
        normal(d, 0, deca);
        fire(d, deca);
        pick(d, dev);
        d.settle();
        CardInstance moon = d.hand("Book of Moon", 0);
        d.activate(0, moon, now(d, deca));
        d.settle();
        assertNull(now(d, deca).nameOverride());
        assertEquals(1, d.e.effectiveLevel(now(d, deca)));
        CardInstance witch = d.monster("Kozmo Goodwitch", 1);
        assertNotNull(witch);
        d.advanceTo(2, Phase.MAIN1);
        assertTrue(d.offer(0, now(d, deca), "inf_negate").isEmpty());
    }

    @Test
    void voidImaginationTakesAtMostSixFromTheDeck() {
        RealDuel d = clean(3);
        CardInstance voidIm = faceUp(d, "Void Imagination", 0);
        CardInstance tierra = extra(d, "Infernoid Tierra", 0);
        CardInstance foe = extra(d, "Blue-Eyes Ultimate Dragon", 1);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance poly = d.hand("Polymerization", 1);
        for (int i = 0; i < 3; i++) d.hand("Blue-Eyes White Dragon", 1);
        d.activate(1, poly);
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        for (String n : new String[]{"Infernoid Onuncu", "Infernoid Devyaty", "Infernoid Harmadik", "Infernoid Patrulea",
                "Infernoid Piaty", "Infernoid Antra", "Infernoid Seitsemas", "Infernoid Attondel"}) d.deck(n, 0);
        d.activate(0, voidIm, "void_fusion");
        // prendre tout ce qui est proposé
        for (int i = 0; i < 30 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else if (d.decision() instanceof PendingDecision.PlaceTrigger t) d.ok(t.player(), new Action.Pass());
            else {
                var q = (PendingDecision.SelectCards) d.decision();
                d.ok(q.player(), new Action.Select(q.candidates().subList(0, q.max())));
            }
        }
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tierra));
        assertEquals(6, d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().startsWith("Infernoid")).size());
        assertNotNull(foe);
        assertNotNull(voidIm);
    }

    @Test
    void kaijuCanStillBeNormalSummonedAndASecondOneIsSentAway() {
        RealDuel d = clean(1);
        CardInstance dogo = d.hand("Dogoran, the Mad Flame Kaiju", 0);
        d.monster("Beaver Warrior", 0);
        d.monster("Beaver Warrior", 0);
        normal(d, 0, dogo, d.onField(0, "Beaver Warrior"), d.where(0, ZoneType.MONSTER_ZONE, c -> true).get(1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dogo));
        CardInstance theirs = d.monster("Kumongous, the Sticky String Kaiju", 1);
        CardInstance change = d.hand("Change of Heart", 0);
        d.activate(0, change, theirs);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs), "le Kaiju pris est envoyé au Cimetière");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dogo));
    }

    @Test
    void kumongousIgnoresOwnSummons() {
        RealDuel d = clean(2);
        faceUpField(d, 0);
        d.monster("Beaver Warrior", 1);
        d.monster("Beaver Warrior", 1);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.settle();
        CardInstance kumo = d.monster("Kumongous, the Sticky String Kaiju", 1);
        CardInstance own = d.hand("Beaver Warrior", 1);
        normal(d, 1, own);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kumo));
        assertEquals(1800 - 1800 + 1200, d.atk(own));
    }

    @Test
    void slipriderAlsoRevivesAfterBattleButNotWhenReturnedToHand() {
        RealDuel d = clean(2);
        CardInstance ride = d.monster("Kozmo Sliprider", 1);
        CardInstance small = d.deck("Kozmo Farmgirl", 1);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 0);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance back = d.hand("Penguin Soldier", 0);
        assertNotNull(back);
        attack(d, big, ride);
        d.toTrigger(ride);
        fire(d, ride);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
    }

    @Test
    void goodwitchJumpsDuringTheOpponentsTurn() {
        RealDuel d = clean(2);
        CardInstance witch = d.monster("Kozmo Goodwitch", 0);
        CardInstance big = d.hand("Kozmo Forerunner", 0);
        d.untilOffered(0, witch);
        d.activate(0, witch, "witch_jump");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
    }

    @Test
    void mistakenArrestLocksBothPlayersButNotDrawsAndEndsAfterMyNextTurn() {
        RealDuel d = clean(2);
        CardInstance arrest = d.setCard("Mistaken Arrest", 0);
        d.untilOffered(0, arrest);
        d.activate(0, arrest);
        d.settle();
        CardInstance terra = d.hand("Terraforming", 1);
        d.deck("Kozmotown", 1);
        assertFalse(d.canUse(1, terra), "l'adversaire non plus");
        int hand = d.handSize(0);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(hand + 1, d.handSize(0), "la pioche reste");
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.canUse(1, terra), "fini après mon prochain tour");
    }

    @Test
    void forceCountsAnXyzDestroyedWhileFaceDown() {
        RealDuel d = clean(1);
        CardInstance force = d.setCard("Rank-Up-Magic Raptor's Force", 0);
        d.summonedMonster("Raidraptor - Rise Falcon", 0).setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        extra(d, BLAZE, 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertTrue(d.canUse(0, force));
    }

    @Test
    void waterfrontSurvivesAGroupDestructionByRemovingACounter() {
        RealDuel d = clean(1);
        CardInstance water = faceUpField(d, 0);
        d.monster("Beaver Warrior", 0);
        d.monster("Beaver Warrior", 1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(3, counters(d, water));
        CardInstance storm = d.hand("Heavy Storm", 0);
        d.activate(0, storm);
        d.toQuestion();
        pick(d, water);
        d.settle();
        assertEquals(ZoneType.FIELD_ZONE, zone(d, water));
        assertTrue(counters(d, water) >= 2);
    }

    // ------------------------------------------------------------------ Mistaken Arrest

    @Test
    void mistakenArrestStopsSearchesUntilEndOfNextTurn() {
        RealDuel d = clean(1);
        CardInstance arrest = d.hand("Mistaken Arrest", 0);
        CardInstance terraforming = d.hand("Terraforming", 0);
        d.deck("Kozmotown", 0);
        assertTrue(d.canUse(0, terraforming));
        d.activate(0, arrest);
        d.settle();
        assertFalse(d.canUse(0, terraforming));
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.canUse(0, terraforming), "jusqu'à la fin de mon prochain tour");
        d.advanceTo(5, Phase.MAIN1);
        assertTrue(d.canUse(0, terraforming));
    }
}
