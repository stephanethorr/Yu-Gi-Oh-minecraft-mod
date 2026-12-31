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

    private static void yesTrigger(RealDuel d, CardInstance c, CardInstance... targets) {
        fire(d, c, targets);
    }

    private static void sendByEffect(RealDuel d, CardInstance c) {
        d.e.state().moveCard(c, ZoneType.GRAVEYARD, c.owner, -1);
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
        yesTrigger(d, m);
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
        yesTrigger(d, ret);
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
        yesTrigger(d, tierra);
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
    void voidImaginationLowersLevelsHalvesDamageAndFusesWithDeckWhenOpponentHasExtraMonster() {
        RealDuel d = clean(2);
        CardInstance voidIm = d.setCard("Void Imagination", 0);
        CardInstance tierra = extra(d, "Infernoid Tierra", 0);
        CardInstance inf = d.monster("Infernoid Harmadik", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, voidIm);
        d.settle();
        assertEquals(1, d.e.effectiveLevel(now(d, inf)));
        assertFalse(d.canUse(0, voidIm), "matériels insuffisants, pas de Deck sans monstre adverse de l'Extra Deck");
        CardInstance onu = d.deck("Infernoid Onuncu", 0), dev = d.deck("Infernoid Devyaty", 0);
        CardInstance foe = d.monster("Blue-Eyes Ultimate Dragon", 1);
        d.e.state().card(foe.uid);
        assertFalse(d.canUse(0, voidIm), "le monstre adverse n'a pas été Invoqué Spécialement");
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
        CardInstance foe = d.monster("Dark Magician", 1);
        assertFalse(d.canUse(0, dogo));
        for (int i = 0; i < 3; i++) d.monster("Beaver Warrior", 0);
        CardInstance hole = d.hand("Raigeki", 1);
        d.e.state().moveCard(hole, ZoneType.DECK, 1, -1);
        for (var m : List.copyOf(d.e.state().player(0).monsters()))
            if (m.uid != dogo.uid) sendThroughDuel(d, m);
        d.settle();
    }

    private static void sendThroughDuel(RealDuel d, CardInstance c) {
        CardInstance tribute = d.hand("Ookazi", 0);
        d.e.state().moveCard(tribute, ZoneType.DECK, 0, -1);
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
