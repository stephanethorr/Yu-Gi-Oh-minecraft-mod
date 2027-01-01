package com.ygocraft.core;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

/** SHVI (et MIL1 / PGL3 / SR02), lot E. */
class ShviETest {

    private static int atk(RealDuel d, CardInstance c) { return d.e.effectiveAtk(d.e.state().card(c.uid)); }
    private static int lp(RealDuel d, int p) { return d.e.state().player(p).lifePoints(); }

    // ---------------- Deskbot 009

    @Test
    void deskbot009SumsAtkAndOnlyItCanAttack() {
        RealDuel d = clean(3);
        CardInstance nine = d.monster("Deskbot 009", 0), two = d.monster("Deskbot 002", 0), warrior = d.monster("Beaver Warrior", 0);
        int other = atk(d, two), before = atk(d, nine);
        d.activate(0, nine, "desk_sum");
        resolveAll(d);
        assertEquals(before + other, atk(d, nine));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(two.uid, Action.DeclareAttack.DIRECT)).accepted());
        assertFalse(d.submit(0, new Action.DeclareAttack(warrior.uid, Action.DeclareAttack.DIRECT)).accepted());
        assertTrue(d.submit(0, new Action.DeclareAttack(nine.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void deskbot009NeedsAnotherDeskbotAndMutesWhileBattling() {
        RealDuel d = clean(3);
        CardInstance nine = d.monster("Deskbot 009", 0);
        assertFalse(d.canUse(0, nine));
        CardInstance trap = d.setCard("Mirror Force", 1);
        attack(d, nine, null);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, nine));
    }

    @Test
    void deskbot009CanDestroyAnotherDeskbotInsteadAndRefuse() {
        RealDuel d = clean(3);
        CardInstance nine = d.monster("Deskbot 009", 0), two = field(d, "Deskbot Base", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        answer(d, two);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, nine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, two));

        RealDuel e = clean(4);
        CardInstance n = e.monster("Deskbot 009", 0), base = field(e, "Deskbot Base", 0), big = e.monster("Blue-Eyes White Dragon", 1);
        attack(e, big, n);                                  // au combat : la Magie de Terrain part à sa place
        answer(e, base);
        assertEquals(ZoneType.MONSTER_ZONE, zone(e, n));
        assertEquals(ZoneType.GRAVEYARD, zone(e, base));
    }

    // ---------------- Deskbot Base

    @Test
    void deskbotBaseAuraShuffleAndDraw() {
        RealDuel d = clean(3);
        CardInstance two = d.monster("Deskbot 002", 1);
        CardInstance base = field(d, "Deskbot Base", 0);
        assertEquals(1000, atk(d, two));
        CardInstance a = d.hand("Deskbot 004", 0), b = d.hand("Deskbot 005", 0);
        d.activate(0, base, "base_shuffle");
        pick(d, a, b);
        resolveAll(d);
        assertEquals(2, d.e.state().player(0).hand().size());
        assertFalse(d.canUse(0, base));
    }

    @Test
    void deskbotBasePurgeNeedsNineNames() {
        RealDuel d = clean(3);
        CardInstance base = field(d, "Deskbot Base", 0);
        for (int i = 1; i <= 8; i++) d.grave("Deskbot 00" + i, 0);
        CardInstance foe = d.monster("Beaver Warrior", 1), dead = d.grave("Dark Magician", 1), held = d.hand("Summoned Skull", 1);
        assertTrue(d.offer(0, base, "base_purge").isEmpty());
        CardInstance nine = d.monster("Deskbot 009", 0);
        d.activate(0, base, "base_purge");
        pick(d, java.util.stream.Stream.concat(d.e.state().player(0).graveyard().stream(), java.util.stream.Stream.of(nine)).toArray(CardInstance[]::new));
        resolveAll(d);
        assertTrue(d.e.state().player(1).monsters().isEmpty() && d.e.state().player(1).graveyard().isEmpty() && d.e.state().player(1).hand().isEmpty());
        assertEquals(ZoneType.BANISHED, zone(d, nine));
    }

    // ---------------- Kozmo

    @Test
    void scaredyLionJumpsAndRecalls() {
        RealDuel d = clean(3);
        CardInstance lion = d.monster("Kozmo Scaredy Lion", 0);
        CardInstance a = d.banished("Kozmo Farmgirl", 0), b = d.banished("Kozmo Goodwitch", 0), c = d.banished("Kozmo Tincan", 0);
        d.activate(0, lion, "lion_recall", a, b, c);
        resolveAll(d);
        assertEquals(7500 - 0, lp(d, 0));
        assertEquals(7500, lp(d, 1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        CardInstance big = d.hand("Kozmo Sliprider", 0), small = d.hand("Kozmo Tincan", 0);
        d.activate(0, lion, "lion_jump");
        resolveAll(d, big);
        assertEquals(ZoneType.BANISHED, zone(d, lion));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
        assertEquals(ZoneType.HAND, zone(d, small));
    }

    @Test
    void darkLadyNegatesAnotherMonsterEffectAndJumps() {
        RealDuel d = clean(3);
        CardInstance lady = d.monster("Kozmoll Dark Lady", 1), lion = d.monster("Kozmo Scaredy Lion", 0);
        d.hand("Kozmo Sliprider", 0);
        d.activate(0, lion, "lion_jump");
        d.windowFor(1);
        d.activate(1, lady, "lady_negate");
        resolveAll(d);
        assertEquals(7000, lp(d, 1));
        assertEquals(ZoneType.BANISHED, zone(d, lion));
        assertEquals(1, d.e.state().player(0).hand().size());
        RealDuel e = clean(3);
        CardInstance l = e.monster("Kozmoll Dark Lady", 0);
        CardInstance small = e.hand("Kozmo Sliprider", 0), big = e.hand("Kozmo Forerunner", 0);
        e.activate(0, l, "lady_jump");
        resolveAll(e, small, big);
        assertEquals(ZoneType.HAND, zone(e, small));
        assertEquals(ZoneType.MONSTER_ZONE, zone(e, big));
    }

    @Test
    void landwalkerSavesKozmoFromOpponentOnly() {
        RealDuel d = clean(4);                                       // tour du joueur 1
        CardInstance walker = d.monster("Kozmo Landwalker", 0), girl = d.monster("Kozmo Farmgirl", 0), town = field(d, "Kozmotown", 0);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        answer(d, town);                                             // les deux monstres sauvés par une autre carte Kozmo
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, walker));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, girl));
        assertEquals(ZoneType.GRAVEYARD, zone(d, town));

        RealDuel e = clean(3);                                       // mon propre effet : pas de remplacement
        CardInstance w = e.monster("Kozmo Landwalker", 0), t = field(e, "Kozmotown", 0);
        e.activate(0, e.hand("Dark Hole", 0));
        answer(e, t);
        assertEquals(ZoneType.GRAVEYARD, zone(e, w));
        assertEquals(ZoneType.FIELD_ZONE, zone(e, t));
    }

    @Test
    void landwalkerBattleAndWreck() {
        RealDuel d = clean(4);
        CardInstance walker = d.monster("Kozmo Landwalker", 0), girl = d.monster("Kozmo Farmgirl", 0);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, big, girl);
        answer(d, walker);                                           // Landwalker détruit à la place : son effet du Cimetière
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, girl));
        assertEquals(ZoneType.GRAVEYARD, zone(d, walker));
    }

    @Test
    void darkPlanetProcedureNeedsTenLevels() {
        RealDuel d = clean(3);
        CardInstance planet = d.hand("Kozmo Dark Planet", 0);
        CardInstance a = d.hand("Kozmo Sliprider", 0);
        assertFalse(tryNormal(d, 0, planet));
        assertFalse(tryProcedure(d, 0, planet));
        CardInstance b = d.hand("Kozmo Delta Shuttle", 0);
        procedure(d, 0, planet, a, b);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, planet));
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));
    }

    @Test
    void darkPlanetNegatesSpellAndSearches() {
        RealDuel d = clean(4);
        CardInstance planet = d.monster("Kozmo Dark Planet", 0);
        d.grave("Kozmo Tincan", 0);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.windowFor(0);
        d.activate(0, planet, "planet_negate");
        resolveAll(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, planet));
        assertEquals(ZoneType.GRAVEYARD, zone(d, hole));

        RealDuel e = clean(3);
        CardInstance p = e.monster("Kozmo Dark Planet", 0), find = e.deck("Kozmo Dark Eclipser", 0);
        e.activate(0, e.hand("Dark Hole", 0));
        e.passAll();
        fire(e, p);
        resolveAll(e, find);
        assertEquals(ZoneType.HAND, zone(e, find));
        assertEquals(ZoneType.BANISHED, zone(e, p));
    }

    @Test
    void kozmourningShufflesVictimsAndTurnsFirstDamageIntoLp() {
        RealDuel d = clean(3);
        field(d, "Kozmourning", 0);
        CardInstance slip = d.monster("Kozmo Sliprider", 0), foe = d.monster("Beaver Warrior", 1);
        attack(d, slip, foe);
        d.settle();
        assertTrue(d.e.state().player(1).graveyard().isEmpty());

        RealDuel e = clean(4);
        CardInstance mourning = e.grave("Kozmourning", 0), girl = e.monster("Kozmo Farmgirl", 0), girl2 = e.monster("Kozmo Goodwitch", 0);
        CardInstance big = e.monster("Blue-Eyes White Dragon", 1), big2 = e.monster("Blue-Eyes White Dragon", 1);
        opponentWindow(e);
        e.activate(0, mourning, "grave_mourning");
        resolveAll(e);
        attack(e, big, girl);
        e.settle();
        assertEquals(8000 + 1500, lp(e, 0));
        attack(e, big2, girl2);
        e.settle();
        assertEquals(9500 - 1200, lp(e, 0));
    }

    // ---------------- Kaiju

    @Test
    void thunderKingMutesAndAttacksThreeMonsters() {
        RealDuel d = clean(3);
        CardInstance king = d.monster("Thunder King, the Lightningstrike Kaiju", 0), files = field(d, "The Kaiju Files", 0);
        CardInstance a = d.monster("Beaver Warrior", 1), b = d.monster("Beaver Warrior", 1), c = d.monster("Beaver Warrior", 1);
        CardInstance trap = d.setCard("Mirror Force", 1);
        assertFalse(d.canUse(0, king));
        d.e.counterForTest(files, EffectContext.KAIJU_COUNTER, 3);
        d.activate(0, king, "thunder_storm");
        resolveAll(d);
        for (CardInstance t : new CardInstance[]{a, b, c}) {
            attack(d, king, t);
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, zone(d, t));
        }
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap));
    }

    @Test
    void mechaDogoranSummonEquipAndAtk() {
        RealDuel d = clean(3);
        CardInstance mecha = d.hand("Super Anti-Kaiju War Machine Mecha-Dogoran", 0);
        CardInstance t1 = d.monster("Beaver Warrior", 0), t2 = d.monster("Beaver Warrior", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(mecha.uid, java.util.List.of(t1.uid, t2.uid))).accepted());
        assertFalse(tryProcedure(d, 0, mecha));
        d.monster("Dogoran, the Mad Flame Kaiju", 1);
        procedure(d, 0, mecha);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mecha));
        CardInstance files = field(d, "The Kaiju Files", 0), part = d.grave("Gameciel, the Sea Turtle Kaiju", 0);
        d.e.counterForTest(files, EffectContext.KAIJU_COUNTER, 2);
        int before = atk(d, mecha);
        d.activate(0, mecha, "mecha_equip");
        resolveAll(d, part);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, part));
        assertEquals(before + 2200, atk(d, mecha));
    }

    @Test
    void kaijuFilesCountsSwapsAndSearches() {
        RealDuel d = clean(3);
        CardInstance files = field(d, "The Kaiju Files", 0);
        d.monster("Dogoran, the Mad Flame Kaiju", 1);
        CardInstance mecha = d.hand("Gameciel, the Sea Turtle Kaiju", 0);
        procedure(d, 0, mecha);                                     // Invoqué depuis la main : 1 Compteur
        d.passAll();
        assertEquals(1, d.e.counterForTest(files, EffectContext.KAIJU_COUNTER, -1));
        CardInstance next = d.deck("Jizukiru, the Star Destroying Kaiju", 0);
        d.activate(0, files, "files_swap", mecha);
        resolveAll(d, next);
        assertEquals(ZoneType.GRAVEYARD, zone(d, mecha));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, next));
        assertFalse(d.offer(0, files, "files_search").isPresent());
        d.e.counterForTest(files, EffectContext.KAIJU_COUNTER, 3);
        CardInstance slumber = d.deck("Interrupted Kaiju Slumber", 0);
        d.activate(0, files, "files_search");
        resolveAll(d, slumber);
        assertEquals(ZoneType.HAND, zone(d, slumber));
        assertEquals(ZoneType.GRAVEYARD, zone(d, files));
    }

    @Test
    void landwalkerWreckSummonsFromDeckAndRefusalDestroys() {
        RealDuel d = clean(4);
        CardInstance walker = d.monster("Kozmo Landwalker", 0), girl = d.monster("Kozmo Farmgirl", 0);
        CardInstance small = d.deck("Kozmo Sliprider", 0);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, big, walker);                                     // refusé : Landwalker détruit
        d.passAll();
        if (d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.SelectCards q) d.ok(q.player(), new Action.Select(java.util.List.of()));
        fire(d, walker);
        resolveAll(d, small);
        assertEquals(ZoneType.BANISHED, zone(d, walker));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, girl));
    }

    @Test
    void kaijuFilesSwapsTheOpponentsKaijuOnTheirSide() {
        RealDuel d = clean(3);
        CardInstance files = field(d, "The Kaiju Files", 0);
        d.monster("Gameciel, the Sea Turtle Kaiju", 0);
        CardInstance theirs = d.monster("Dogoran, the Mad Flame Kaiju", 1), next = d.deck("Jizukiru, the Star Destroying Kaiju", 0);
        d.activate(0, files, "files_swap", theirs);
        resolveAll(d, next);
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(1, d.e.state().card(next.uid).controller());
    }

    // ---------------- divers

    @Test
    void arkbraveFromGraveBanishesAndReturns() {
        RealDuel d = clean(3);
        CardInstance brave = revivable(d, "Arkbrave Dragon", 0);
        CardInstance s1 = d.setCard("Mirror Force", 1), s2 = field(d, "Kozmotown", 1);
        s1.setFaceUp(true);
        d.activate(0, d.hand("Monster Reborn", 0), brave);
        d.passAll();
        fire(d, brave);
        resolveAll(d);
        assertEquals(ZoneType.BANISHED, zone(d, s1));
        assertEquals(ZoneType.BANISHED, zone(d, s2));
        assertEquals(2800, atk(d, brave));
    }

    @Test
    void arkbraveStandbyTheTurnAfter() {
        RealDuel d = clean(3);
        CardInstance brave = d.monster("Arkbrave Dragon", 0), target = d.grave("Blue-Eyes White Dragon", 0);
        CardInstance other = d.grave("Arkbrave Dragon", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        toUpkeep(d);
        fire(d, brave, target);
        resolveAll(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, target));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test
    void decayChangesLevelOnceAndBurnsTheTurnSent() {
        RealDuel d = clean(3);
        CardInstance ally = d.monster("Blackwing - Bora the Spear", 0), decay = d.hand("Blackwing - Decay the Ill Wind", 0);
        int level = ally.data.monster().level();
        normal(d, 0, decay);
        fire(d, decay, ally);
        resolveAll(d);
        assertEquals(level + 1, d.e.levelForTest(ally));
        assertFalse(d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.PlaceTrigger);

        RealDuel e = clean(3);
        CardInstance x = e.monster("Blackwing - Decay the Ill Wind", 0);
        e.activate(0, e.hand("Dark Hole", 0));
        e.passAll();
        e.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(e, x));
        assertEquals(7000, lp(e, 0));
        e.advanceTo(5, Phase.MAIN1);
        assertEquals(7000, lp(e, 0));
    }

    @Test
    void symbolOfFriendshipOnlyWhenDrawnWithEmptyField() {
        RealDuel d = clean(2);
        for (int i = 0; i < 3; i++) d.monster("Beaver Warrior", 1);
        CardInstance symbol = d.e.state().createCard(RealDuel.card("Symbol of Friendship"), 0, ZoneType.DECK);
                CardInstance wanted = d.deck("Dark Magician", 0);
        d.e.state().moveCard(symbol, ZoneType.DECK, 0, 0);
        symbol = d.e.state().player(0).deck().getFirst();
        d.toTrigger(symbol);
        fire(d, symbol);
        d.passAll();
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.e.state().card(symbol.uid));
        resolveAll(d, wanted);
        assertEquals(ZoneType.HAND, zone(d, wanted));

        RealDuel e = clean(3);
        CardInstance held = e.hand("Symbol of Friendship", 0);
        assertFalse(e.canUse(0, held));
    }

    @Test
    void redEyesToonCallsToonAndAttacksDirectly() {
        RealDuel d = clean(3);
        CardInstance eyes = d.monster("Red-Eyes Toon Dragon", 0), toon = d.hand("Blue-Eyes Toon Dragon", 0);
        CardInstance same = d.hand("Red-Eyes Toon Dragon", 0);
        d.monster("Beaver Warrior", 1);
        d.activate(0, eyes, "toon_call");
        resolveAll(d, same, toon);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, toon));
        assertEquals(ZoneType.HAND, zone(d, same));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(eyes.uid, Action.DeclareAttack.DIRECT)).accepted());
        field(d, "Toon World", 0);
        assertFalse(d.submit(0, new Action.DeclareAttack(toon.uid, Action.DeclareAttack.DIRECT)).accepted(), "Invoqué ce tour");
        assertTrue(d.submit(0, new Action.DeclareAttack(eyes.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void shiningHopeRoadXyzSummonsUtopiaPrime() {
        RealDuel d = clean(3);
        CardInstance a = d.grave("Kozmo Goodwitch", 0), b = d.grave("Kozmo Goodwitch", 0), c = d.grave("Kozmo Goodwitch", 0);
        CardInstance prime = extra(d, "Number S39: Utopia Prime", 0);
        CardInstance road = d.hand("Shining Hope Road", 0);
        d.activate(0, road, a, b, c);
        resolveAll(d, prime);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, prime));
        assertEquals(3, d.e.state().card(prime.uid).overlayUnits().size());
        CardInstance skull = d.hand("Beaver Warrior", 0);
        assertFalse(d.submit(0, new Action.ProcedureSummon(skull.uid, java.util.List.of(), Action.ANY_ZONE)).accepted());
        d.grave("Dark Magician", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.canUse(0, reborn), "plus d'autre Invocation Spéciale ce tour");
    }

    @Test
    void rebellionBorrowsAndBlocksOthers() {
        RealDuel d = clean(3);
        CardInstance mine = d.monster("Beaver Warrior", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance rebellion = d.setCard("Rebellion", 0);
        assertFalse(d.canUse(0, rebellion));
        d.toBattle(3);
        d.activate(0, rebellion, foe);
        resolveAll(d);
        assertEquals(0, d.e.state().card(foe.uid).controller());
        assertFalse(d.submit(0, new Action.DeclareAttack(mine.uid, Action.DeclareAttack.DIRECT)).accepted());
        assertTrue(d.submit(0, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.settle();
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(1, d.e.state().card(foe.uid).controller());
    }

    @Test
    void angmarlRecoversSameSpellWhenTributeSummoned() {
        RealDuel d = clean(3);
        CardInstance angmarl = d.hand("Angmarl the Fiendish Monarch", 0), fodder = d.monster("Beaver Warrior", 0);
        CardInstance used = d.grave("Dark Hole", 0), copy = d.deck("Dark Hole", 0);
        d.grave("Monster Reborn", 0);                                // pas d'exemplaire dans le Deck
        normal(d, 0, angmarl, fodder);
        fire(d, angmarl);
        resolveAll(d, used, copy);
        assertEquals(ZoneType.BANISHED, zone(d, used));
        assertEquals(ZoneType.HAND, zone(d, copy));
    }

    @Test
    void tunersHighFetchesOneLevelHigher() {
        RealDuel d = clean(3);
        CardInstance high = d.hand("Tuner's High", 0), cost = d.hand("Mist Valley Windmaster", 0);
        CardInstance shaman = d.deck("Mist Valley Shaman", 0);
        d.activate(0, high);
        resolveAll(d, cost, shaman);
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, shaman));
        RealDuel e = clean(3);
        CardInstance alone = e.hand("Tuner's High", 0);
        e.hand("Mist Valley Windmaster", 0);
        assertFalse(e.canUse(0, alone));
    }

    @Test
    void scapeghostSummonsChosenNumberOfTokens() {
        RealDuel d = clean(3);
        CardInstance ghost = d.monster("Scapeghost", 0, DOWN);
        d.ok(0, new Action.FlipSummon(ghost.uid));
        fire(d, ghost);
        option(d, 2);                                                // 3 Jetons
        option(d, 1);                                                // en Défense
        resolveAll(d);
        assertEquals(4, d.e.state().player(0).monsters().size());
    }
}
