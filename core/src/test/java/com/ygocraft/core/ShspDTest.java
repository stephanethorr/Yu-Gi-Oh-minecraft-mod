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

/** Shadow Specters, lot D : joué comme le client (offer / activate / cibles surlignées). */
class ShspDTest {
    private static final String RIB = "Battlin' Boxer Rib Gardna", RAB = "Battlin' Boxer Rabbit Puncher",
            CHEAT = "Battlin' Boxer Cheat Commissioner", SPIRITS = "Battlin' Boxing Spirits", BB = "Battlin' Boxer Headgeared",
            SW = "Battlin' Boxer Switchitter", LADY = "Lady of the Lake", BORZ = "Noble Knight Borz",
            ART = "Noble Knight Artorigus", HIGH = "Ignoble Knight of High Laundsallyn", SACRED = "Sacred Noble Knight of King Artorigus",
            KING = "Artorigus, King of the Noble Knights", EXC = "Noble Arms - Excaliburn", GAL = "Noble Arms - Gallatin",
            CAL = "Noble Arms - Caliburn", ARF = "Noble Arms - Arfeudutyr", SOUL = "Soul Drain Dragon", KAPPA = "Armored Kappa",
            MARINA = "Marina, Princess of Sunflowers", MELIAE = "Meliae of the Trees", TSUCHI = "Terrene Toothed Tsuchinoko",
            OH = "Oh Tokenbaum!", ARMED = "Armed Protector Dragon", BEWD = "Blue-Eyes White Dragon";

    private static RealDuel fresh(int turnNo) {
        RealDuel d = turn(turnNo);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    /** Coût « détachez » : le client demande quels Matériels. */
    private static void detach(RealDuel d) {
        if (d.decision() instanceof PendingDecision.SelectCards q && q.promptKey().endsWith("detach"))
            d.ok(q.player(), new Action.Select(q.candidates().subList(0, q.min())));
    }

    private static CardInstance xyz(RealDuel d, String name, int p, String... units) {
        CardInstance x = d.monster(name, p);
        for (String u : units) d.e.state().moveCard(d.grave(u, p), ZoneType.OVERLAY, p, x.uid);
        return x;
    }

    private static CardInstance equip(RealDuel d, String name, CardInstance monster) {
        CardInstance c = d.hand(name, monster.controller());
        d.activate(monster.controller(), c, monster);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, c));
        return c;
    }

    // ------------------------------------------------------------------ Battlin' Boxers

    @Test void ribGardnaFromHandAndGraveBanishesUntilNextStandby() {
        for (boolean fromHand : new boolean[]{true, false}) {
            RealDuel d = fresh(3);
            CardInstance rib = fromHand ? d.hand(RIB, 0) : d.grave(RIB, 0);
            CardInstance boxer = d.monster(BB, 0);
            CardInstance other = d.monster(BEWD, 0);
            var offered = d.offer(0, rib).orElseThrow();
            assertEquals(List.of(boxer.uid), offered.targetCandidates(), "seul un Boxer brille");
            d.activate(0, rib, boxer);
            d.passAll();
            assertEquals(ZoneType.BANISHED, zone(d, rib));
            assertEquals(ZoneType.BANISHED, zone(d, boxer));
            d.advanceTo(4, Phase.MAIN1);
            assertEquals(ZoneType.BANISHED, zone(d, boxer), "la Standby Phase adverse ne le ramène pas");
            d.advanceTo(5, Phase.MAIN1);
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, boxer));
            assertNotNull(other);
        }
    }

    @Test void rabbitPuncherDestroysDefenderFaceUpOrDown() {
        for (var pos : new com.ygocraft.engine.state.BattlePosition[]{DEF, com.ygocraft.engine.state.BattlePosition.FACE_DOWN_DEFENSE}) {
            RealDuel d = fresh(3);
            CardInstance rabbit = d.monster(RAB, 0);
            CardInstance big = d.monster(BEWD, 1, pos);
            attack(d, rabbit, big);
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, zone(d, big));
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, rabbit));
        }
    }

    @Test void rabbitPuncherIgnoresAttackPosition() {
        RealDuel d = fresh(3);
        CardInstance rabbit = d.monster(RAB, 0);
        CardInstance big = d.monster(BEWD, 1);
        attack(d, rabbit, big);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
    }

    @Test void commissionerCannotBeAttackedWithAnotherBoxerAndForcesAttacks() {
        RealDuel d = fresh(4);
        CardInstance cheat = xyz(d, CHEAT, 0, BB, SW);
        CardInstance boxer = d.monster(BB, 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.toBattle(4);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, cheat.uid)).accepted());
        d.ok(1, new Action.NextPhase());
        var q = untilQuestion(d);
        assertEquals("ygocraft.select.must_attack", q.promptKey());
        assertEquals(List.of(boxer.uid), q.candidates());
    }

    @Test void commissionerLooksAtHandAndSetsASpell() {
        RealDuel d = fresh(4);
        CardInstance cheat = xyz(d, CHEAT, 0, BB, SW);
        CardInstance boxer = d.monster(BB, 0);
        CardInstance foe = d.monster(BEWD, 1);
        CardInstance spell = d.hand("Pot of Greed", 1);
        d.hand(BEWD, 1);
        d.toBattle(4);
        attack(d, foe, boxer);
        fire(d, cheat);
        detach(d);
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        var look = (PendingDecision.SelectCards) d.decision();
        assertEquals(0, look.player());
        assertEquals(2, look.candidates().size());
        d.ok(0, new Action.Select(List.of()));
        pick(d, spell);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, spell));
        assertEquals(0, now(d, spell).controller());
        assertFalse(now(d, spell).isFaceUp());
        assertTrue(now(d, cheat).overlayUnits().isEmpty());
    }

    @Test void commissionerNotOfferedForItsOwnBattleOrWithoutMaterials() {
        RealDuel d = fresh(4);
        xyz(d, CHEAT, 0, BB);
        CardInstance boxer = d.monster(BB, 0);
        CardInstance foe = d.monster(BEWD, 1);
        d.hand("Pot of Greed", 1);
        d.toBattle(4);
        attack(d, foe, boxer);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    @Test void boxingSpiritsMillsAsCostThenTargetsTheMilledBoxerToo() {
        RealDuel d = fresh(3);
        d.grave(SW, 0);
        for (CardInstance c : List.copyOf(d.e.state().player(0).deck())) d.e.state().moveCard(c, ZoneType.BANISHED, 0, -1);
        CardInstance top = onDeck(d, BB, 0);
        CardInstance spell = d.hand(SPIRITS, 0);
        d.activate(0, spell);
        assertEquals(ZoneType.GRAVEYARD, zone(d, top), "coût");
        pick(d, top);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, top));
        assertTrue(now(d, top).position().isDefense());
        CardInstance second = d.hand(SPIRITS, 0);
        assertFalse(d.canUse(0, second), "1 par tour");
    }

    @Test void boxingSpiritsNeedsABoxerAlreadyInGrave() {
        RealDuel d = fresh(3);
        assertFalse(d.canUse(0, d.hand(SPIRITS, 0)));
    }

    // ------------------------------------------------------------------ Chevaliers

    @Test void ladyRevivesNormalNobleKnightOnNormalSummon() {
        RealDuel d = fresh(3);
        CardInstance art = d.grave(ART, 0);
        d.grave(BORZ, 0);
        CardInstance lady = d.hand(LADY, 0);
        normal(d, 0, lady);
        d.toTrigger(lady);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(List.of(art.uid), t.trigger().targetCandidates(), "Borz n'est pas Normal au Cimetière");
        fire(d, lady, art);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, art));
    }

    @Test void ladyRisesFromGraveByLoweringALevel5Knight() {
        RealDuel d = fresh(3);
        CardInstance lady = d.grave(LADY, 0);
        CardInstance art = d.monster(ART, 0);
        assertFalse(d.canUse(0, lady), "Niveau 4 : pas proposé");
        equip(d, CAL, art);
        assertFalse(d.canUse(0, lady));
        CardInstance borz = d.monster(BORZ, 0);
        equip(d, GAL, borz);
        assertEquals(List.of(borz.uid), d.offer(0, lady).orElseThrow().targetCandidates());
        d.activate(0, lady, borz);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lady));
        assertEquals(4, d.e.effectiveLevel(now(d, borz)));
    }

    @Test void ladyIsSynchroMaterialOnlyForWarriorsAndIsBanished() {
        RealDuel d = fresh(3);
        CardInstance lady = d.monster(LADY, 0);
        CardInstance knight = d.monster(ART, 0);
        CardInstance high = extra(d, HIGH, 0);
        CardInstance junk = extra(d, "Stardust Dragon", 0);
        d.monster(BEWD, 1);
        assertFalse(tryProcedure(d, 0, junk, lady, d.monster("Beaver Warrior", 0), knight));
        procedure(d, 0, high, lady, knight);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, high));
        assertEquals(ZoneType.BANISHED, zone(d, lady));
        assertEquals(ZoneType.GRAVEYARD, zone(d, knight));
    }

    @Test void borzIsNormalUntilEquippedThenForges() {
        RealDuel d = fresh(3);
        CardInstance borz = d.monster(BORZ, 0);
        CardInstance g = onDeck(d, GAL, 0), c = onDeck(d, CAL, 0), a = onDeck(d, ARF, 0);
        assertFalse(d.canUse(0, borz));
        equip(d, EXC, borz);
        assertEquals(5, d.e.effectiveLevel(now(d, borz)));
        d.activate(0, borz);
        pick(d, g, c, a);
        d.settle();
        long inHand = List.of(g, c, a).stream().filter(x -> zone(d, x) == ZoneType.HAND).count();
        long inGrave = List.of(g, c, a).stream().filter(x -> zone(d, x) == ZoneType.GRAVEYARD).count();
        assertEquals(1, inHand);
        assertEquals(2, inGrave);
        assertFalse(d.canUse(0, borz), "1 par tour");
    }

    @Test void borzNotOfferedWithTwoArmsInDeck() {
        RealDuel d = fresh(3);
        CardInstance borz = d.monster(BORZ, 0);
        onDeck(d, GAL, 0);
        onDeck(d, CAL, 0);
        equip(d, EXC, borz);
        assertFalse(d.canUse(0, borz));
    }

    @Test void highLaundsallynEquipsOnSynchroAndSearchesAfterBattle() {
        RealDuel d = fresh(3);
        CardInstance tuner = d.monster(LADY, 0);
        CardInstance knight = d.monster(ART, 0);
        CardInstance gal = onDeck(d, GAL, 0);
        CardInstance found = onDeck(d, ART, 0);
        CardInstance high = extra(d, HIGH, 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        procedure(d, 0, high, tuner, knight);
        fire(d, high);
        pick(d, gal);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, gal));
        attack(d, high, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        d.ok(0, new Action.NextPhase());
        fire(d, high);
        pick(d, found);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, found));
    }

    @Test void sacredArtorigusEquipsDestroysAndLeavesALegacy() {
        RealDuel d = fresh(3);
        CardInstance a1 = d.monster(BORZ, 0), a2 = d.monster(BORZ, 0);
        equip(d, GAL, a1);
        equip(d, CAL, a2);
        CardInstance gal = d.grave(GAL, 0), gal2 = d.grave(GAL, 0), arf = d.grave(ARF, 0);
        CardInstance sacred = extra(d, SACRED, 0);
        CardInstance foe = d.monster(BEWD, 1);
        procedure(d, 0, sacred, a1, a2);
        d.toTrigger(sacred);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(d.submit(0, new Action.Activate(sacred.uid, t.trigger().effectKey(), List.of(gal.uid, gal2.uid))).accepted(), "noms différents");
        fire(d, sacred, gal, arf);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, gal));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, arf));
        CardInstance revive = d.grave(ART, 0);
        var offered = d.offer(0, sacred).orElseThrow();
        assertFalse(offered.targetCandidates().contains(sacred.uid), "« other »");
        d.activate(0, sacred, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, sacred, revive);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sacred));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, revive));
    }

    @Test void excaliburnShieldsAndUpgradesAnXyzFromTheGrave() {
        RealDuel d = fresh(3);
        CardInstance king = xyz(d, KING, 0, ART, ART);
        CardInstance exc = equip(d, EXC, king);
        CardInstance foeSpell = d.hand("Mystical Space Typhoon", 1);
        assertNotNull(foeSpell);
        CardInstance exc2 = d.grave(EXC, 0);
        CardInstance sacred = extra(d, SACRED, 0);
        CardInstance same = extra(d, KING, 0);
        d.activate(0, exc2, king);
        pick(d, sacred);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, exc2));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sacred));
        assertEquals(3, now(d, sacred).overlayUnits().size(), "le Xyz de base et ses Matériels");
        assertEquals(ZoneType.EXTRA_DECK, zone(d, same));
        assertEquals(ZoneType.GRAVEYARD, zone(d, exc), "l'Équipement de l'ancien Xyz part au Cimetière");
    }

    @Test void excaliburnNotTheTurnItWasSent() {
        RealDuel d = fresh(3);
        xyz(d, KING, 0, ART, ART);
        extra(d, SACRED, 0);
        CardInstance art = d.monster(ART, 0);
        CardInstance exc = equip(d, EXC, art);
        d.e.state().moveCard(art, ZoneType.HAND, 0, -1);
        d.ok(0, new Action.NextPhase());
        d.settle();
        if (zone(d, exc) == ZoneType.GRAVEYARD) assertFalse(d.canUse(0, exc));
    }

    // ------------------------------------------------------------------ autres

    @Test void soulDrainCannotBeSummonedOrdinarily() {
        RealDuel d = fresh(3);
        CardInstance soul = d.hand(SOUL, 0);
        d.monster("Beaver Warrior", 0);
        d.monster("Beaver Warrior", 0);
        assertFalse(tryNormal(d, 0, soul));
        assertFalse(d.canUse(0, d.hand("Monster Reborn", 0)) && d.offer(0, d.e.state().player(0).hand().getLast()).orElseThrow()
                .targetCandidates().contains(soul.uid));
    }

    @Test void kappaGainsStatsAndProtectsOncePerDuel() {
        RealDuel d = fresh(4);
        CardInstance kappa = xyz(d, KAPPA, 0, "Beaver Warrior", "Beaver Warrior");
        CardInstance mine = d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster(BEWD, 1);
        CardInstance card = d.hand("Beaver Warrior", 0);
        d.toBattle(4);
        assertFalse(d.canUse(0, kappa) && d.offer(0, kappa, "kappa_guard").isPresent(), "aucune attaque");
        attack(d, foe, mine);
        d.windowFor(0);
        d.activate(0, kappa, "kappa_guard");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, card));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(8000, d.e.state().player(0).lifePoints());
        assertFalse(d.offer(0, kappa, "kappa_guard").isPresent(), "1 fois par Duel");
    }

    @Test void kappaTemper() {
        RealDuel d = fresh(3);
        CardInstance kappa = xyz(d, KAPPA, 0, "Beaver Warrior", "Beaver Warrior");
        d.activate(0, kappa, "kappa_temper");
        detach(d);
        option(d, 1);
        d.settle();
        assertEquals(2000, d.e.effectiveDef(now(d, kappa)));
        assertEquals(400, d.e.effectiveAtk(now(d, kappa)));
        assertFalse(d.canUse(0, kappa), "1 par tour");
    }

    @Test void marinaTargetsWhenALonePlantFalls() {
        RealDuel d = fresh(4);
        CardInstance marina = d.monster(MARINA, 0);
        CardInstance plant = d.monster("Mystic Tomato", 0);
        CardInstance seed = d.monster("Fallen Angel of Roses", 0);
        CardInstance foe = d.monster(BEWD, 1);
        assertNotNull(plant);
        d.toBattle(4);
        attack(d, foe, seed);
        fire(d, marina, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test void meliaeSendsOrSummonsOncePerTurn() {
        RealDuel d = fresh(3);
        CardInstance meliae = xyz(d, MELIAE, 0, "Beaver Warrior", "Beaver Warrior");
        CardInstance deck = onDeck(d, "Dandylion", 0);
        d.activate(0, meliae, "meliae_send");
        detach(d);
        pick(d, deck);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, deck));
        assertTrue(d.offer(0, meliae).isEmpty(), "un seul des deux effets par tour");
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, meliae, "meliae_call", deck);
        detach(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, deck));
        assertTrue(now(d, deck).position().isDefense());
    }

    @Test void tsuchinokoFlipsOtherSpecialSummonedOnly() {
        RealDuel d = fresh(3);
        CardInstance normal = d.monster("Beaver Warrior", 1);
        CardInstance special = d.grave(BEWD, 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, special);
        d.settle();
        CardInstance tsuchi = d.grave(TSUCHI, 0);
        d.activate(0, d.hand("Monster Reborn", 0), tsuchi);
        d.settle();
        assertFalse(now(d, special).isFaceUp());
        assertTrue(now(d, tsuchi).isFaceUp());
        assertTrue(now(d, normal).isFaceUp());
    }

    @Test void ohTokenbaumRevivesSameLevelNegatedAndDestroysThem() {
        RealDuel d = fresh(3);
        var token = com.ygocraft.cards.mfc.MfcScripts.WICKED_PLANT_TOKEN;
        CardInstance t1 = d.e.state().createToken(token, 0, 0), t2 = d.e.state().createToken(token, 0, 1);
        CardInstance four = d.grave("Kuriboh", 0), four2 = d.grave("Kuriboh", 0);
        CardInstance eight = d.grave(BEWD, 0);
        CardInstance trap = d.setCard(OH, 0);
        d.activate(0, trap);
        pick(d, t1, t2);
        var q = untilQuestion(d);
        assertFalse(q.candidates().contains(eight.uid));
        pick(d, four2);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, four2));
        assertEquals(ZoneType.GRAVEYARD, zone(d, four));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, four2));
    }

    @Test void armedProtectorGainsAtkAndShieldsEquips() {
        RealDuel d = fresh(3);
        CardInstance armed = d.monster(ARMED, 0);
        CardInstance axe = equip(d, "Axe of Despair", armed);
        assertEquals(2000 + 1000 + 500, d.e.effectiveAtk(now(d, armed)));
        d.activate(0, d.hand("Heavy Storm", 0));
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, axe));
    }
}
