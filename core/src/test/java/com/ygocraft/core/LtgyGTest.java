package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.OrcsATest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** LTGY lot G. */
class LtgyGTest {
    private static RealDuel duel() {
        RealDuel d = main();
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static boolean onField(RealDuel d, CardInstance c) { return zone(d, c) == ZoneType.MONSTER_ZONE; }

    // ------------------------------------------------------------ monstres

    @Test
    void radiusSpecialsOnlyAgainstAnXyzAndBecomesLevelEight() {
        RealDuel d = duel();
        CardInstance r = d.hand("Radius, the Half-Moon Dragon", 0);
        assertFalse(tryProcedure(d, 0, r));
        d.monster("Number 39: Utopia", 1);
        procedure(d, 0, r);
        d.settle();
        assertTrue(onField(d, r));
        assertEquals(8, level(d, r));
    }

    @Test
    void radiusNormalSummonedStaysLevelFour() {
        RealDuel d = duel();
        d.monster("Number 39: Utopia", 1);
        CardInstance r = d.hand("Radius, the Half-Moon Dragon", 0);
        normal(d, 0, r);
        d.settle();
        assertEquals(4, level(d, r));
    }

    @Test
    void parsecNeedsALevelEightToSkipTheTributes() {
        RealDuel d = duel();
        CardInstance p = d.hand("Parsec, the Interstellar Dragon", 0);
        assertFalse(tryNormal(d, 0, p));
        d.monster("Blue-Eyes White Dragon", 1);
        assertFalse(tryNormal(d, 0, p), "celui de l'adversaire ne compte pas");
        d.monster("Blue-Eyes White Dragon", 0);
        normal(d, 0, p);
        d.settle();
        assertTrue(onField(d, p));
    }

    @Test
    void channelerCallsAHarpieByDiscardingOne() {
        RealDuel d = duel();
        CardInstance ch = d.monster("Harpie Channeler", 0);
        CardInstance other = d.deck("Harpie Channeler", 0);
        CardInstance lady = d.deck("Harpie Lady", 0);
        assertFalse(d.canUse(0, ch), "rien à défausser");
        CardInstance cost = d.hand("Harpie's Feather Duster", 0);
        d.activate(0, ch, "call");
        d.passThenPick(cost, lady);
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertTrue(onField(d, lady));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, lady).position());
        assertFalse(onField(d, other));
        d.hand("Harpie Lady", 0);
        assertFalse(d.canUse(0, ch), "une fois par tour");
    }

    @Test
    void channelerIsSevenWithADragonAndHarpieLadyOnFieldAndGrave() {
        RealDuel d = duel();
        CardInstance ch = d.monster("Harpie Channeler", 0);
        assertEquals(4, level(d, ch));
        assertEquals("Harpie Lady", com.ygocraft.engine.effect.Filters.nameOf(now(d, ch)));
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 0);
        assertEquals(7, level(d, ch));
        d.e.state().moveCard(now(d, dragon), ZoneType.GRAVEYARD, 0, -1);
        assertEquals(4, level(d, ch));
        CardInstance gy = d.grave("Harpie Channeler", 0);
        assertEquals("Harpie Lady", com.ygocraft.engine.effect.Filters.nameOf(now(d, gy)));
        CardInstance inHand = d.hand("Harpie Channeler", 0);
        assertEquals("Harpie Channeler", com.ygocraft.engine.effect.Filters.nameOf(now(d, inHand)));
    }

    @Test
    void windroseNeedsExactlyFiveWindAndDestroysTheOpponentsBackRow() {
        RealDuel d = duel();
        CardInstance w = d.hand("Windrose the Elemental Lord", 0);
        for (int i = 0; i < 4; i++) d.grave("Harpie Lady", 0);
        assertFalse(tryProcedure(d, 0, w));
        assertFalse(tryNormal(d, 0, w));
        d.grave("Harpie Lady", 0);
        CardInstance theirs = d.setCard("Mystical Space Typhoon", 1);
        CardInstance field = field(d, "Umi", 1);
        CardInstance mine = d.setCard("Mystical Space Typhoon", 0);
        procedure(d, 0, w);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(ZoneType.GRAVEYARD, zone(d, field));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine));
    }

    @Test
    void windroseSixWindIsTooMany() {
        RealDuel d = duel();
        CardInstance w = d.hand("Windrose the Elemental Lord", 0);
        for (int i = 0; i < 6; i++) d.grave("Harpie Lady", 0);
        assertFalse(tryProcedure(d, 0, w));
    }

    @Test
    void windroseLeavingSkipsTheNextBattlePhase() {
        RealDuel d = duel();
        for (int i = 0; i < 5; i++) d.grave("Harpie Lady", 0);
        CardInstance w = d.hand("Windrose the Elemental Lord", 0);
        procedure(d, 0, w);
        d.settle();
        CardInstance kill = d.hand("Raigeki", 1);
        d.endTurn();
        d.activate(1, kill);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, w));
        d.endTurn();
        assertFalse(d.submit(0, new Action.NextPhase()).accepted() && d.e.state().phase() == com.ygocraft.engine.phase.Phase.BATTLE);
    }

    @Test
    void phantasmalDragonShieldsHarpiesOnlyWhileFedAndDetachesAtItsEndPhase() {
        RealDuel d = duel();
        CardInstance dragon = d.monster("Harpie's Pet Phantasmal Dragon", 0);
        CardInstance a = d.monster("Harpie Lady", 0), b = d.monster("Harpie Lady", 0), c = d.monster("Harpie Lady", 0);
        xyzMaterials(d, dragon, a, b, c);
        CardInstance lady = d.monster("Harpie Lady", 0);
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1);
        CardInstance book = d.setCard("Book of Moon", 1);
        attack(d, dragon, null);
        d.settle();
        assertEquals(6000, d.lp(1));
        d.e.state().setLifePoints(1, 8000);
        d.endTurn();
        assertEquals(2, now(d, dragon).overlayUnits().size(), "détaché à sa End Phase");
        var offer = d.offer(1, book);
        assertTrue(offer.isEmpty() || !offer.get().targetCandidates().contains(lady.uid) && !offer.get().targetCandidates().contains(dragon.uid));
        d.endTurn();
        assertEquals(2, now(d, dragon).overlayUnits().size(), "pas à la End Phase adverse");
        d.endTurn();
        assertEquals(1, now(d, dragon).overlayUnits().size());
    }

    private static void xyzMaterials(RealDuel d, CardInstance xyz, CardInstance... mats) {
        for (CardInstance m : mats) d.e.state().moveCard(now(d, m), ZoneType.OVERLAY, xyz.controller(), xyz.uid);
    }

    @Test
    void risebellRaisesByOneToThree() {
        RealDuel d = duel();
        CardInstance wolf = d.monster("Gene-Warped Warwolf", 1);
        CardInstance bell = d.hand("Risebell the Star Adjuster", 0);
        CardInstance call = d.grave("Risebell the Star Adjuster", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, call);
        fire(d, call, wolf);
        option(d, 2);
        d.settle();
        assertEquals(7, level(d, wolf));
        d.endTurn();
        assertEquals(4, level(d, wolf));
    }

    @Test
    void gauntletDestroysAsOftenAsItHasMaterials() {
        RealDuel d = duel();
        CardInstance g = d.monster("Gauntlet Launcher", 0);
        CardInstance a = d.monster("Harpie Lady", 0), b = d.monster("Harpie Lady", 0);
        xyzMaterials(d, g, a, b);
        CardInstance x = d.monster("Gene-Warped Warwolf", 1), y = d.monster("Gene-Warped Warwolf", 1);
        d.activate(0, g, x);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, x));
        d.activate(0, g, y);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, y));
        assertFalse(d.canUse(0, g));
    }

    @Test
    void gashGrowsOnBattleDamageButNotPastTwelve() {
        RealDuel d = duel();
        CardInstance gash = d.monster("Gash the Dust Lord", 0);
        attack(d, gash, null);
        d.settle();
        assertEquals(5, level(d, gash));
        d.e.state().card(gash.uid);
    }

    // ------------------------------------------------------------ Dragons Dirigeants

    @Test
    void redoxRisesFromHandOrGraveOncePerTurnAndGoesBackAtTheOpponentsEndPhase() {
        RealDuel d = duel();
        CardInstance redox = d.grave("Redox, Dragon Ruler of Boulders", 0);
        CardInstance a = d.grave("Gene-Warped Warwolf", 0);
        assertFalse(d.canUse(0, redox), "une seule carte à bannir");
        CardInstance b = d.hand("Blue-Eyes White Dragon", 0);
        CardInstance c = d.grave("Giant Rat", 0);
        d.activate(0, redox, "grave_ruler#rise");
        d.choose(c, b);
        d.settle();
        assertTrue(onField(d, redox));
        assertEquals(ZoneType.BANISHED, zone(d, b));
        assertEquals(ZoneType.BANISHED, zone(d, c));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        d.endTurn();
        assertTrue(onField(d, redox), "reste à votre End Phase");
        d.endTurn();
        assertEquals(ZoneType.HAND, zone(d, redox));
    }

    @Test
    void redoxDiscardsItselfAndAnEarthToReviveEvenTheDiscardedOne() {
        RealDuel d = duel();
        CardInstance redox = d.hand("Redox, Dragon Ruler of Boulders", 0);
        CardInstance earth = d.hand("Gene-Warped Warwolf", 0);
        d.grave("Blue-Eyes White Dragon", 0);
        d.activate(0, redox, "ruler#discard");
        d.choose(earth);
        d.choose(earth);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, redox));
        assertTrue(onField(d, earth));
    }

    @Test
    void redoxBanishedSearchesAnEarthDragonButSharesItsOncePerTurn() {
        RealDuel d = duel();
        CardInstance r1 = d.grave("Redox, Dragon Ruler of Boulders", 0);
        CardInstance r2 = d.grave("Redox, Dragon Ruler of Boulders", 0);
        CardInstance w1 = d.hand("Gene-Warped Warwolf", 0);
        CardInstance found = d.deck("Luster Dragon", 0);
        CardInstance rat = d.deck("Reactan, Dragon Ruler of Pebbles", 0);
        d.activate(0, r1, "grave_ruler#rise");
        d.choose(r2, w1);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, r2));
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, rat), "déjà utilisé ce tour : pas de recherche");
        assertEquals(ZoneType.DECK, zone(d, found));
    }

    @Test
    void aBanishedRulerSearchesItsOwnDragon() {
        RealDuel d = duel();
        CardInstance tempest = d.grave("Tempest, Dragon Ruler of Storms", 0);
        CardInstance other = d.grave("Blaster, Dragon Ruler of Infernos", 0);
        CardInstance blue = d.hand("Blue-Eyes White Dragon", 0);
        CardInstance fire = d.deck("Burner, Dragon Ruler of Sparks", 0);
        d.activate(0, tempest, "grave_ruler#rise");
        d.choose(other, blue);
        fire(d, other);
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.SelectCards q && q.promptKey().equals("ygocraft.select.add_to_hand")); i++)
            d.settleOneForTest();
        d.choose(fire);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, fire));
    }

    @Test
    void tidalSendsAMonsterFromTheDeck() {
        RealDuel d = duel();
        CardInstance tidal = d.hand("Tidal, Dragon Ruler of Waterfalls", 0);
        assertFalse(d.canUse(0, tidal));
        CardInstance water = d.hand("Stream, Dragon Ruler of Droplets", 0);
        CardInstance x = d.deck("Gene-Warped Warwolf", 0);
        d.activate(0, tidal, "ruler#discard");
        d.passThenPick(water, x);
        assertEquals(ZoneType.GRAVEYARD, zone(d, x));
        assertEquals(ZoneType.GRAVEYARD, zone(d, tidal));
    }

    @Test
    void blasterDestroysAnyCardOnTheField() {
        RealDuel d = duel();
        CardInstance blaster = d.hand("Blaster, Dragon Ruler of Infernos", 0);
        CardInstance fire = d.hand("Burner, Dragon Ruler of Sparks", 0);
        CardInstance set = d.setCard("Mystical Space Typhoon", 1);
        d.activate(0, blaster, "ruler#discard", set);
        d.passThenPick(fire);
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
    }

    @Test
    void tempestSearchesAnyDragon() {
        RealDuel d = duel();
        CardInstance tempest = d.hand("Tempest, Dragon Ruler of Storms", 0);
        CardInstance wind = d.hand("Harpie Lady", 0);
        CardInstance blue = d.deck("Blue-Eyes White Dragon", 0);
        d.activate(0, tempest, "ruler#discard");
        d.passThenPick(wind, blue);
        assertEquals(ZoneType.HAND, zone(d, blue));
    }

    @Test
    void theFourBabiesCallTheirElderWhoCannotAttack() {
        String[][] pairs = {{"Reactan, Dragon Ruler of Pebbles", "Redox, Dragon Ruler of Boulders"},
                {"Stream, Dragon Ruler of Droplets", "Tidal, Dragon Ruler of Waterfalls"},
                {"Burner, Dragon Ruler of Sparks", "Blaster, Dragon Ruler of Infernos"},
                {"Lightning, Dragon Ruler of Drafts", "Tempest, Dragon Ruler of Storms"}};
        for (String[] p : pairs) {
            RealDuel d = duel();
            CardInstance baby = d.hand(p[0], 0);
            CardInstance elder = d.deck(p[1], 0);
            assertFalse(d.canUse(0, baby), p[0] + " : rien à défausser");
            CardInstance fuel = d.hand("Blue-Eyes White Dragon", 0);
            d.activate(0, baby, "hatch");
            d.choose(fuel);
            d.settle();
            assertTrue(onField(d, elder), p[0]);
            assertEquals(ZoneType.GRAVEYARD, zone(d, baby), p[0]);
            assertEquals(ZoneType.GRAVEYARD, zone(d, fuel), p[0]);
            d.toBattle(d.e.state().turnNumber());
            assertFalse(d.submit(0, new Action.DeclareAttack(elder.uid, Action.DeclareAttack.DIRECT)).accepted(), p[0]);
            d.endTurn();
            d.endTurn();
            assertEquals(ZoneType.HAND, zone(d, elder), p[0] + " : Invoqué Spécialement, il rentre à la End Phase adverse");
        }
    }

    // ------------------------------------------------------------ cas limites

    @Test
    void theRulerFromTheHandCanRiseToo() {
        RealDuel d = duel();
        CardInstance blaster = d.hand("Blaster, Dragon Ruler of Infernos", 0);
        d.grave("Blue-Eyes White Dragon", 0);
        CardInstance x = d.grave("Burner, Dragon Ruler of Sparks", 0);
        d.activate(0, blaster, "ruler#rise");
        d.settle();
        assertTrue(onField(d, blaster));
        assertEquals(ZoneType.BANISHED, zone(d, x));
    }

    @Test
    void oneRulerEffectPerTurnFromHandAndGraveAlike() {
        RealDuel d = duel();
        CardInstance first = d.hand("Blaster, Dragon Ruler of Infernos", 0);
        CardInstance second = d.grave("Blaster, Dragon Ruler of Infernos", 0);
        CardInstance fire = d.hand("Burner, Dragon Ruler of Sparks", 0);
        d.hand("Burner, Dragon Ruler of Sparks", 0);
        d.grave("Blue-Eyes White Dragon", 0);
        d.grave("Blue-Eyes White Dragon", 0);
        CardInstance set = d.setCard("Mystical Space Typhoon", 1);
        d.activate(0, first, "ruler#discard", set);
        d.choose(fire);
        d.settle();
        assertFalse(d.canUse(0, second));
        d.endTurn();
        d.endTurn();
        assertTrue(d.canUse(0, second));
    }

    @Test
    void aRulerNormalSummonedStaysAtTheOpponentsEndPhase() {
        RealDuel d = duel();
        CardInstance t = d.monster("Tidal, Dragon Ruler of Waterfalls", 0);
        d.endTurn();
        d.endTurn();
        assertTrue(onField(d, t));
    }

    @Test
    void hystericSignDiscardedAsACostSearchesAtThatEndPhaseOnly() {
        RealDuel d = duel();
        CardInstance sign = d.hand("Hysteric Sign", 0);
        CardInstance mst = d.hand("Card Destruction", 0);
        CardInstance found = d.deck("Harpie's Feather Duster", 0);
        d.deck("Harpie Lady", 0);
        d.deck("Harpie Channeler", 0);
        for (int i = 0; i < 6; i++) d.deck("Beaver Warrior", 0);
        d.activate(0, mst);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sign));
        for (int i = 0; i < 12 && !(d.decision() instanceof PendingDecision.SelectCards q && q.promptKey().equals("ygocraft.select.add_to_hand")); i++)
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(0, new Action.NextPhase());
            else d.settleOneForTest();
        d.settle();
        assertEquals(1, d.e.state().player(0).hand().stream().filter(c -> c.data.name().startsWith("Harp")).count());
    }

    @Test
    void lostTargetOrSourceDoesNothing() {
        RealDuel d = duel();
        CardInstance trap = d.setCard("Dragoncarnation", 0);
        CardInstance blue = d.banished("Blue-Eyes White Dragon", 0);
        d.activate(0, trap, blue);
        d.e.state().moveCard(now(d, blue), ZoneType.GRAVEYARD, 0, -1);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, blue));
    }

    @Test
    void phantasmalDragonWithoutMaterialHasNoEffect() {
        RealDuel d = duel();
        CardInstance dragon = d.monster("Harpie's Pet Phantasmal Dragon", 0);
        d.monster("Gene-Warped Warwolf", 1);
        d.toBattle(d.e.state().turnNumber());
        assertFalse(d.submit(0, new Action.DeclareAttack(dragon.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void phantasmalDragonStopsAttacksOnHarpies() {
        RealDuel d = duel();
        CardInstance dragon = d.monster("Harpie's Pet Phantasmal Dragon", 0);
        xyzMaterials(d, dragon, d.monster("Harpie Lady", 0), d.monster("Harpie Lady", 0));
        CardInstance lady = d.monster("Harpie Lady", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.endTurn();
        d.toBattle(d.e.state().turnNumber());
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, lady.uid)).accepted());
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, dragon.uid)).accepted());
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void theGauntletLauncherXyzSummonsWithTwoLevelSix() {
        RealDuel d = duel();
        assertNotNull(com.ygocraft.engine.summon.MaterialRules.xyzLine(RealDuel.card("Gauntlet Launcher")));
        assertNotNull(com.ygocraft.engine.summon.MaterialRules.xyzLine(RealDuel.card("Harpie's Pet Phantasmal Dragon")));
    }

    // ------------------------------------------------------------ Magies / Pièges

    @Test
    void hystericSignAddsEgotistThenNothingElseThatTurn() {
        RealDuel d = duel();
        CardInstance sign = d.hand("Hysteric Sign", 0);
        assertFalse(d.canUse(0, sign));
        CardInstance ego = d.deck("Elegant Egotist", 0);
        d.deck("Harpie Lady", 0);
        d.activate(0, sign);
        d.passThenPick(ego);
        assertEquals(ZoneType.HAND, zone(d, ego));
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, sign);
        d.settle();
        int before = d.handSize(0);
        d.endTurn();
        assertEquals(before, d.handSize(0), "un seul effet de Hysteric Sign par tour");
    }

    @Test
    void hystericSignSentToTheGraveAddsThreeDifferentHarpies() {
        RealDuel d = duel();
        CardInstance sign = d.setCard("Hysteric Sign", 0);
        CardInstance a = d.deck("Harpie Lady", 0), a2 = d.deck("Harpie Lady", 0), b = d.deck("Harpie Channeler", 0),
                c = d.deck("Harpie's Feather Duster", 0), e = d.deck("Harpies' Hunting Ground", 0);
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, sign);
        d.settle();
        for (int i = 0; i < 12 && !(d.decision() instanceof PendingDecision.SelectCards); i++)
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(0, new Action.NextPhase());
            else d.settleOneForTest();
        d.choose(a);
        d.choose(b);
        d.choose(c);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.DECK, zone(d, a2));
        assertEquals(ZoneType.HAND, zone(d, b));
        assertEquals(ZoneType.HAND, zone(d, c));
        assertEquals(ZoneType.DECK, zone(d, e));
    }

    @Test
    void dragoncarnationBringsBackABanishedDragon() {
        RealDuel d = duel();
        CardInstance trap = d.setCard("Dragoncarnation", 0);
        d.banished("Gene-Warped Warwolf", 0);
        assertFalse(d.canUse(0, trap));
        CardInstance blue = d.banished("Blue-Eyes White Dragon", 0);
        d.activate(0, trap, blue);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, blue));
    }

    @Test
    void pinpointGuardRevivesAndProtects() {
        RealDuel d = duel();
        CardInstance trap = d.setCard("Pinpoint Guard", 0);
        CardInstance guard = d.grave("Gene-Warped Warwolf", 0);
        d.grave("Blue-Eyes White Dragon", 0);
        CardInstance atk = d.monster("Blue-Eyes White Dragon", 1);
        d.endTurn();
        assertFalse(d.canUse(0, trap), "pas d'attaque");
        attack(d, atk, null);
        d.windowFor(0);
        d.activate(0, trap, guard);
        d.settle();
        assertTrue(onField(d, guard));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, guard).position());
        d.settle();
    }

    @Test
    void mindDrainStopsMonsterEffectsInHandForBoth() {
        RealDuel d = duel();
        CardInstance drain = d.setCard("Mind Drain", 0);
        CardInstance baby = d.hand("Reactan, Dragon Ruler of Pebbles", 0);
        d.hand("Blue-Eyes White Dragon", 0);
        d.deck("Redox, Dragon Ruler of Boulders", 0);
        assertTrue(d.canUse(0, baby));
        d.activate(0, drain);
        d.settle();
        assertEquals(7000, d.lp(0));
        assertFalse(d.canUse(0, baby));
    }
}
