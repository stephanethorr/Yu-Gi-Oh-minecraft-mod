package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** The New Challengers, lot B. */
class NechBTest {

    private static RealDuel start(int t) {
        RealDuel d = turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static int atk(RealDuel d, CardInstance c) { return d.e.effectiveAtk(now(d, c)); }

    private static int def(RealDuel d, CardInstance c) { return d.e.effectiveDef(now(d, c)); }

    // ------------------------------------------------------------------ Geargia

    @Test
    void mk3AssemblesAfterAGeargiaEffectAndLocksOtherSpecialSummons() {
        RealDuel d = start(3);
        CardInstance gear = d.setCard("Geargiagear", 0);
        CardInstance mk3 = d.deck("Geargiano Mk-III", 0), other = d.deck("Geargiano", 0);
        CardInstance revived = d.grave("Geargiarmor", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.grave("Kuriboh", 0);
        d.activate(0, gear);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, mk3, other);
        for (int i = 0; i < 4 && d.decision() instanceof PendingDecision.SelectCards; i++) option(d, 0);
        fire(d, mk3);
        d.passAll();
        pick(d, revived);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, revived));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, revived).position());
        assertFalse(d.canUse(0, reborn), "plus d'Invocation Spéciale hors Geargia");
    }

    @Test
    void mk3NotOfferedWhenNotSummonedByGeargia() {
        RealDuel d = start(3);
        CardInstance mk3 = d.grave("Geargiano Mk-III", 0);
        d.grave("Geargiano", 0);
        d.activate(0, d.hand("Monster Reborn", 0), mk3);
        d.settle();
        assertEquals(1, d.e.state().player(0).monsters().size());
    }

    @Test
    void attackerFlipsDownAndDestroysAsManyAsOtherGeargias() {
        RealDuel d = start(3);
        CardInstance attacker = d.monster("Geargiattacker", 0);
        d.monster("Geargiano", 0);
        CardInstance s1 = d.setCard("Mirror Force", 1), s2 = d.setCard("Dark Hole", 1);
        d.activate(0, attacker, "fold");
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, attacker).position());
        d.advanceTo(5, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(attacker.uid));
        fire(d, attacker);
        d.passAll();
        pick(d, s1);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, s1));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, s2), "1 seul autre Geargia");
    }

    @Test
    void augerSearchesThenForbidsAttacksAndNonMachineSummons() {
        RealDuel d = start(3);
        CardInstance auger = d.hand("Geargiauger", 0), found = d.deck("Geargiarmor", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.grave("Kuriboh", 0);
        normal(d, 0, auger);
        fire(d, auger);
        d.passAll();
        pick(d, found);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, found));
        assertFalse(d.canUse(0, reborn), "seuls des Machines");
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(auger.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void gigantXgNegatesAndSilencesUntilTheEndOfTheDamageStep() {
        RealDuel d = start(3);
        CardInstance xg = extra(d, "Geargiagear Gigant XG", 0);
        d.e.state().moveCard(xg, ZoneType.MONSTER_ZONE, 0, 0);
        xg.setPosition(BattlePosition.FACE_UP_ATTACK);
        xg.setTurnPlaced(0);
        CardInstance mat = d.hand("Geargiano", 0);
        d.e.state().moveCard(mat, ZoneType.OVERLAY, 0, xg.uid);
        CardInstance foe = d.monster("Celtic Guardian", 1), mirror = d.setCard("Mirror Force", 1);
        assertFalse(d.canUse(0, xg), "pas en Main Phase");
        attack(d, xg, foe);
        for (int i = 0; i < 3 && d.offer(0, xg).isEmpty(); i++) d.settleOneForTest();
        d.activate(0, xg);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mirror), "l'adversaire ne pouvait rien activer");
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void gigantXgSearchesItsGraveWhenItLeaves() {
        RealDuel d = start(3);
        CardInstance xg = extra(d, "Geargiagear Gigant XG", 0);
        d.e.state().moveCard(xg, ZoneType.MONSTER_ZONE, 0, 0);
        xg.setPosition(BattlePosition.FACE_UP_ATTACK);
        xg.setTurnPlaced(0);
        CardInstance card = d.grave("Geargiagear", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, xg, card);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, card));
    }

    // ------------------------------------------------------------------ Superheavy Samurai

    @Test
    void kabutoBracesAgainstASpecialSummon() {
        RealDuel d = start(4);
        CardInstance kabuto = d.monster("Superheavy Samurai Kabuto", 0);
        CardInstance grave = d.grave("Celtic Guardian", 1);
        d.activate(1, d.hand("Monster Reborn", 1), grave);
        d.passAll();
        fire(d, kabuto);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, kabuto).position());
        assertEquals(2500, def(d, kabuto));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(2000, def(d, kabuto));
    }

    @Test
    void scalesComesFromHandAndRevives() {
        RealDuel d = start(3);
        CardInstance scales = d.hand("Superheavy Samurai Scales", 0);
        CardInstance small = d.grave("Superheavy Samurai Kabuto", 0);
        d.monster("Celtic Guardian", 1);
        assertFalse(tryProcedure(d, 0, scales), "1 seul monstre adverse");
        d.monster("Kuriboh", 1);
        procedure(d, 0, scales);
        fire(d, scales, small);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, small).position());
    }

    @Test
    void wallEquipsFromHandThenNegatesTheAttack() {
        RealDuel d = start(4);
        CardInstance host = d.monster("Superheavy Samurai Kabuto", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance wall = d.hand("Superheavy Samurai Soulshield Wall", 0);
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, wall, host);
        d.settle();
        assertEquals(3200, def(d, host));
        d.advanceTo(6, Phase.MAIN1);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, foe, host);
        fire(d, wall);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, host));
        assertEquals(0, def(d, host));
    }

    @Test
    void breakerEquipsProtectsAndBurnsFromTheGraveyard() {
        RealDuel d = start(3);
        CardInstance host = d.monster("Superheavy Samurai Kabuto", 0);
        CardInstance breaker = d.monster("Superheavy Samurai Soulbreaker Armor", 0);
        d.activate(0, breaker, host);
        d.settle();
        assertEquals(1000, def(d, host));
        CardInstance g1 = d.grave("Superheavy Samurai Soulbreaker Armor", 0), g2 = d.grave("Superheavy Samurai Soulbreaker Armor", 0);
        int lp = d.lp(1);
        d.activate(0, g1, host);
        d.settle();
        assertEquals(lp - 1000, d.lp(1));
        assertEquals(ZoneType.BANISHED, zone(d, g2), "toutes les copies");
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        attack(d, host, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, host), "indestructible au combat");
    }

    @Test
    void cannonNegatesInTheBattlePhaseAndSweeps() {
        RealDuel d = start(4);
        CardInstance host = d.monster("Superheavy Samurai Kabuto", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance cannon = d.grave("Superheavy Samurai Soulbang Cannon", 0);
        CardInstance foe = d.monster("Celtic Guardian", 1), mst = d.setCard("Mystical Space Typhoon", 1);
        CardInstance target = d.setCard("Mirror Force", 0);
        d.toBattle(4);
        int a = d.lp(0), b = d.lp(1);
        d.activate(1, mst, target);
        d.activate(0, cannon);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, target));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mst));
        assertEquals(ZoneType.BANISHED, zone(d, cannon));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, host));
        assertEquals(a - 1000, d.lp(0));
        assertEquals(b - 1000, d.lp(1));
    }

    // ------------------------------------------------------------------ Autres

    @Test
    void zaborgTributesATributeSummonedLightAndEmptiesExtraDecks() {
        RealDuel d = start(3);
        CardInstance zaborg = d.hand("Zaborg the Mega Monarch", 0);
        CardInstance body = d.summonedMonster("Summoned Skull", 0);
        d.e.state().moveCard(body, ZoneType.GRAVEYARD, 0, -1);
        CardInstance t1 = d.monster("Kuriboh", 0), t2 = d.monster("Kuriboh", 0);
        CardInstance light = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance mine = extra(d, "Geargiagear Gigant XG", 0), theirs = extra(d, "Stardust Dragon", 1);
        normal(d, 0, zaborg, t1, t2);
        fire(d, zaborg, light);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, light));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
    }

    @Test
    void jormungardrLandsOnTheOtherSideAndHurtsItsController() {
        RealDuel d = start(3);
        CardInstance serpent = d.hand("Jormungardr the Nordic Serpent", 0);
        assertFalse(tryProcedure(d, 0, serpent), "pas d'Aesir");
        CardInstance odin = d.monster("Odin, Father of the Aesir", 0);
        procedure(d, 0, serpent);
        d.settle();
        assertEquals(1, now(d, serpent).controller());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, serpent).position());
        d.advanceTo(4, Phase.MAIN1);
        int lp = d.lp(1);
        d.ok(1, new Action.ChangePosition(serpent.uid));
        d.settle();
        assertEquals(lp - 3000, d.lp(1));
        d.activate(1, d.hand("Smashing Ground", 1));
        d.settle();
    }

    @Test
    void jormungardrDiesWithoutAesir() {
        RealDuel d = start(3);
        CardInstance serpent = d.hand("Jormungardr the Nordic Serpent", 0);
        CardInstance odin = d.monster("Odin, Father of the Aesir", 0);
        procedure(d, 0, serpent);
        d.settle();
        d.activate(0, d.hand("Smashing Ground", 0));
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, serpent));
    }

    @Test
    void strikeNegatesDrawsThenDeclaresAnAttributeFromTheGrave() {
        RealDuel d = start(3);
        CardInstance body = d.hand("Summoned Skull", 0);
        normal(d, 0, body, d.monster("Kuriboh", 0));
        d.settle();
        CardInstance foe = d.monster("Celtic Guardian", 1), strike = d.hand("Strike of the Monarchs", 0);
        CardInstance drawn = d.e.state().createCard(RealDuel.card("Kuriboh"), 0, ZoneType.DECK);
        int before = d.handSize(0);
        d.activate(0, strike);
        pick(d, body);
        for (int i = 0; i < 2 && d.decision() instanceof PendingDecision.SelectCards; i++) pick(d, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, body));
        assertEquals(before, d.handSize(0), "Strike joué, 1 pioche");
        d.activate(0, strike);
        option(d, Attribute.WATER.ordinal());
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, strike));
        assertEquals(Attribute.WATER, d.e.currentAttribute(now(d, foe)));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(Attribute.EARTH, d.e.currentAttribute(now(d, foe)), "jusqu'à la fin du tour");
    }

    @Test
    void lastChapterRevivesAndEquips() {
        RealDuel d = start(3);
        CardInstance chapter = d.hand("Last Chapter of the Noble Knights", 0);
        CardInstance knight = d.grave("Noble Knight Artorigus", 0), arms = d.grave("Noble Arms - Gallatin", 0);
        assertFalse(d.canUse(0, chapter), "adversaire sans monstre");
        d.monster("Celtic Guardian", 1);
        d.activate(0, chapter, knight, arms);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, knight));
        assertEquals(knight.uid, now(d, arms).equippedToUid());
    }

    @Test
    void mimiclayBringsASameNameCopyThatIsBanishedWhenItLeaves() {
        RealDuel d = start(3);
        CardInstance clay = d.hand("Mimiclay", 0);
        CardInstance small = d.monster("Kuriboh", 0, BattlePosition.FACE_UP_DEFENSE), copy = d.deck("Kuriboh", 0);
        assertFalse(d.canUse(0, clay));
        d.monster("Celtic Guardian", 1);
        d.activate(0, clay, small);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, copy));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, copy).position());
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, copy));
    }

    @Test
    void oasisRevivesAsWyrmAndBothLeaveTogether() {
        RealDuel d = start(3);
        CardInstance oasis = d.setCard("Oasis of Dragon Souls", 0), dead = d.grave("Summoned Skull", 0);
        d.activate(0, oasis, dead);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        assertEquals(MonsterRace.WYRM, d.e.currentRace(now(d, dead)));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), oasis);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dead));
    }

    @Test
    void oasisDiesWithItsMonster() {
        RealDuel d = start(3);
        CardInstance oasis = d.setCard("Oasis of Dragon Souls", 0), dead = d.grave("Summoned Skull", 0);
        d.activate(0, oasis, dead);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, oasis));
    }

    @Test
    void lindbloomSwapsAttackForDefenseInBothFighters() {
        RealDuel d = start(3);
        CardInstance bloom = d.monster("Lindbloom", 0), mine = d.monster("Celtic Guardian", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        int b = d.lp(1);
        d.toBattle(3);
        attack(d, mine, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine), "1200 contre 2500");
        assertNotNull(bloom);
        assertEquals(b, d.lp(1));
        assertEquals(8000 - (2500 - 1200), d.lp(0), "ATK = DEF des deux côtés (sinon 1600)");
        assertEquals(3000, atk(d, foe), "rétabli après le Damage Step");
    }

    @Test
    void steamSynchronSynchroSummonsDuringTheOpponentsMainPhase() {
        RealDuel d = start(4);
        CardInstance steam = d.monster("Steam Synchron", 0), other = d.monster("Celtic Guardian", 0);
        CardInstance synchro = extra(d, "Stardust Dragon", 0);
        d.monster("Kuriboh", 0);
        normal(d, 1, d.hand("Kuriboh", 1));
        d.activate(0, steam);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, synchro));
    }

    @Test
    void stardustFlashRevivesOnlyStardust() {
        RealDuel d = start(3);
        CardInstance flash = d.setCard("Stardust Flash", 0);
        d.grave("Celtic Guardian", 0);
        assertFalse(d.canUse(0, flash));
        CardInstance star = d.grave("Stardust Xiaolong", 0);
        d.activate(0, flash, star);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, star));
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void strikeNeedsANormalSummonedLevel5() {
        RealDuel d = start(3);
        d.monster("Summoned Skull", 0);
        d.monster("Celtic Guardian", 1);
        assertFalse(d.canUse(0, d.setCard("Strike of the Monarchs", 0)), "posé par le test : pas Invoqué Normalement");
    }

    @Test
    void zaborgWithOneTributeChoosesTheOpponentsCardsWhenTheTributeWasLight() {
        RealDuel d = start(3);
        CardInstance zaborg = d.hand("Zaborg the Mega Monarch", 0);
        CardInstance first = d.hand("Summoned Skull", 0);
        normal(d, 0, first, d.monster("Kuriboh", 0));
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        CardInstance light = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance t1 = extra(d, "Stardust Dragon", 1);
        for (int i = 0; i < 9; i++) extra(d, "Stardust Dragon", 1);
        normal(d, 0, zaborg, first);
        fire(d, zaborg, light);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, light));
        assertEquals(8, d.e.state().player(1).graveyard().stream().filter(c -> c.data.name().equals("Stardust Dragon")).count(),
                "8 au plus (Niveau du détruit)");
        assertNotNull(t1);
    }

    @Test
    void zaborgSendsNothingForANonLightMonster() {
        RealDuel d = start(3);
        CardInstance zaborg = d.hand("Zaborg the Mega Monarch", 0);
        CardInstance foe = d.monster("Summoned Skull", 1), theirs = extra(d, "Stardust Dragon", 1);
        normal(d, 0, zaborg, d.monster("Kuriboh", 0), d.monster("Kuriboh", 0));
        fire(d, zaborg, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, theirs));
    }

    @Test
    void wallGoesToTheGraveyardWhenItsTargetIsGone() {
        RealDuel d = start(3);
        CardInstance host = d.monster("Superheavy Samurai Kabuto", 0);
        CardInstance wall = d.monster("Superheavy Samurai Soulshield Wall", 0);
        d.activate(0, wall, host);
        d.e.state().moveCard(host, ZoneType.GRAVEYARD, 0, -1);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
    }

    @Test
    void cannonOnlyInTheBattlePhaseWithADefendingSamurai() {
        RealDuel d = start(4);
        d.monster("Superheavy Samurai Kabuto", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance cannon = d.grave("Superheavy Samurai Soulbang Cannon", 0);
        CardInstance target = d.setCard("Mirror Force", 0);
        d.activate(1, d.setCard("Mystical Space Typhoon", 1), target);
        assertFalse(d.canUse(0, cannon), "Main Phase");
    }

    @Test
    void breakerNeedsAReducedDefense() {
        RealDuel d = start(3);
        d.monster("Superheavy Samurai Kabuto", 0);
        assertFalse(d.canUse(0, d.grave("Superheavy Samurai Soulbreaker Armor", 0)));
    }

    @Test
    void steamSynchronOnlyInTheOpponentsTurn() {
        RealDuel d = start(3);
        CardInstance steam = d.monster("Steam Synchron", 0);
        d.monster("Celtic Guardian", 0);
        d.monster("Kuriboh", 0);
        extra(d, "Stardust Dragon", 0);
        assertFalse(d.canUse(0, steam));
    }

    @Test
    void gigantXgLetsTheOpponentActAgainAfterTheDamageStep() {
        RealDuel d = start(3);
        CardInstance xg = extra(d, "Geargiagear Gigant XG", 0);
        d.e.state().moveCard(xg, ZoneType.MONSTER_ZONE, 0, 0);
        xg.setPosition(BattlePosition.FACE_UP_ATTACK);
        xg.setTurnPlaced(0);
        d.e.state().moveCard(d.hand("Geargiano", 0), ZoneType.OVERLAY, 0, xg.uid);
        CardInstance foe = d.monster("Kuriboh", 1), mst = d.setCard("Mystical Space Typhoon", 1);
        CardInstance mine = d.setCard("Mirror Force", 0);
        attack(d, xg, foe);
        for (int i = 0; i < 3 && d.offer(0, xg).isEmpty(); i++) d.settleOneForTest();
        d.activate(0, xg);
        d.passAll();
        d.settle();
        d.advanceTo(3, Phase.MAIN2);
        d.ok(0, new Action.NextPhase());
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine));
        assertNotNull(mst);
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.canUse(1, mst), "le verrou est levé");
    }

    // ------------------------------------------------------------------ écran : ce qui est proposé, cibles, clés des boutons

    @Test
    void screenEquipIsOfferedFromHandAndFieldWithOnlySamuraiTargets() {
        RealDuel d = start(3);
        CardInstance wall = d.hand("Superheavy Samurai Soulshield Wall", 0);
        CardInstance field = d.monster("Superheavy Samurai Soulbang Cannon", 0);
        CardInstance host = d.monster("Superheavy Samurai Kabuto", 0);
        d.monster("Celtic Guardian", 0);
        d.monster("Superheavy Samurai Kabuto", 1);
        var fromHand = d.offer(0, wall).orElseThrow();
        assertEquals("equip_hand", fromHand.effectKey());
        assertEquals(java.util.Set.of(field.uid, host.uid), java.util.Set.copyOf(fromHand.targetCandidates()));
        var fromField = d.offer(0, field).orElseThrow();
        assertEquals("equip_field", fromField.effectKey());
        assertEquals(java.util.List.of(host.uid), fromField.targetCandidates(), "pas lui-même");
    }

    @Test
    void screenGraveEffectsUseTheGraveKeys() {
        RealDuel d = start(3);
        CardInstance host = d.monster("Superheavy Samurai Kabuto", 0);
        d.activate(0, d.monster("Superheavy Samurai Soulbreaker Armor", 0), host);
        d.settle();
        CardInstance breaker = d.grave("Superheavy Samurai Soulbreaker Armor", 0);
        CardInstance strike = d.grave("Strike of the Monarchs", 0);
        assertEquals("grave_break", d.offer(0, breaker).orElseThrow().effectKey());
        assertEquals(java.util.List.of(host.uid), d.offer(0, breaker).orElseThrow().targetCandidates());
        assertEquals("grave_decree", d.offer(0, strike).orElseThrow().effectKey());
    }

    @Test
    void screenOasisAndLastChapterOnlyShowLegalGraveTargets() {
        RealDuel d = start(3);
        CardInstance oasis = d.setCard("Oasis of Dragon Souls", 0), chapter = d.hand("Last Chapter of the Noble Knights", 0);
        d.monster("Celtic Guardian", 1);
        CardInstance knight = d.grave("Noble Knight Artorigus", 0), arms = d.grave("Noble Arms - Gallatin", 0);
        d.grave("Dark Hole", 0);
        d.grave("Summoned Skull", 1);
        assertEquals(java.util.List.of(knight.uid), d.offer(0, oasis).orElseThrow().targetCandidates());
        assertEquals(java.util.Set.of(knight.uid, arms.uid), java.util.Set.copyOf(d.offer(0, chapter).orElseThrow().targetCandidates()));
    }

    // ------------------------------------------------------------------ autres cas limites

    @Test
    void oasisNegatedByRoyalDecreeLeavesItsMonsterAlone() {
        RealDuel d = start(3);
        CardInstance oasis = d.setCard("Oasis of Dragon Souls", 0), dead = d.grave("Summoned Skull", 0);
        d.activate(0, oasis, dead);
        d.settle();
        d.activate(0, d.setCard("Royal Decree", 0));
        d.settle();
        d.activate(0, d.hand("Mystical Space Typhoon", 0), oasis);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
    }

    @Test
    void cannonBothAtOneThousandIsADraw() {
        RealDuel d = start(4);
        d.monster("Superheavy Samurai Kabuto", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance cannon = d.grave("Superheavy Samurai Soulbang Cannon", 0);
        CardInstance target = d.setCard("Mirror Force", 0);
        setLifePoints(d, 0, 1000);
        setLifePoints(d, 1, 1000);
        d.toBattle(4);
        d.activate(1, d.setCard("Mystical Space Typhoon", 1), target);
        d.activate(0, cannon);
        d.passAll();
        d.settle();
        assertTrue(d.e.state().isOver());
        assertEquals(2, d.e.state().winner(), "match nul");
    }

    @Test
    void kabutoIgnoresYourOwnSpecialSummon() {
        RealDuel d = start(3);
        CardInstance kabuto = d.monster("Superheavy Samurai Kabuto", 0);
        d.activate(0, d.hand("Monster Reborn", 0), d.grave("Celtic Guardian", 0));
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, kabuto).position());
    }

    @Test
    void attackerAloneOffersNothingWhenFlipped() {
        RealDuel d = start(3);
        CardInstance attacker = d.monster("Geargiattacker", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.setCard("Mirror Force", 1);
        d.ok(0, new Action.FlipSummon(attacker.uid));
        d.passAll();
        assertTrue(d.decision() instanceof PendingDecision.OpenGameState);
    }

    @Test
    void augerStillAllowsMachines() {
        RealDuel d = start(3);
        CardInstance auger = d.hand("Geargiauger", 0);
        d.deck("Geargiarmor", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0), machine = d.grave("Geargiano", 0);
        normal(d, 0, auger);
        fire(d, auger);
        d.settle();
        d.activate(0, reborn, machine);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, machine));
    }

    @Test
    void lindbloomIgnoresDirectAttacks() {
        RealDuel d = start(3);
        d.monster("Lindbloom", 0);
        CardInstance mine = d.monster("Celtic Guardian", 0);
        d.toBattle(3);
        attack(d, mine, null);
        d.settle();
        assertEquals(8000 - 1400, d.lp(1));
    }

    // ------------------------------------------------------------------ chaque phrase

    private static CardInstance gigant(RealDuel d) {
        CardInstance xg = extra(d, "Geargiagear Gigant XG", 0);
        d.e.state().moveCard(xg, ZoneType.MONSTER_ZONE, 0, 0);
        xg.setPosition(BattlePosition.FACE_UP_ATTACK);
        xg.setTurnPlaced(0);
        d.e.state().moveCard(d.hand("Geargiano", 0), ZoneType.OVERLAY, 0, xg.uid);
        return xg;
    }

    @Test
    void gigantXgNegatesOpposingAurasForTheDamageStepOnly() {
        RealDuel d = start(3);
        CardInstance xg = gigant(d), knight = d.monster("Command Knight", 1);
        assertEquals(1600, atk(d, knight));
        attack(d, xg, knight);
        for (int i = 0; i < 3 && d.offer(0, xg).isEmpty(); i++) d.settleOneForTest();
        d.activate(0, xg);
        d.passAll();
        d.settle();
        assertEquals(8000 - (2500 - 1200), d.lp(1), "aura annulée pendant le Damage Step");
    }

    @Test
    void strikeNegatesTheTargetUntilTheEndOfTheTurn() {
        RealDuel d = start(3);
        CardInstance body = d.hand("Summoned Skull", 0);
        normal(d, 0, body, d.monster("Kuriboh", 0));
        d.settle();
        CardInstance knight = d.monster("Command Knight", 1), strike = d.hand("Strike of the Monarchs", 0);
        d.activate(0, strike);
        pick(d, body);
        for (int i = 0; i < 2 && d.decision() instanceof PendingDecision.SelectCards; i++) pick(d, knight);
        d.settle();
        assertEquals(1200, atk(d, knight));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1600, atk(d, knight));
    }

    @Test
    void mk3SummonsWithEffectsNegated() {
        RealDuel d = start(3);
        CardInstance gear = d.setCard("Geargiagear", 0);
        CardInstance mk3 = d.deck("Geargiano Mk-III", 0), other = d.deck("Geargiano", 0);
        CardInstance revived = d.grave("Geargiattacker", 0);
        d.activate(0, gear);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, mk3, other);
        for (int i = 0; i < 4 && d.decision() instanceof PendingDecision.SelectCards; i++) option(d, 0);
        fire(d, mk3);
        d.passAll();
        pick(d, revived);
        d.settle();
        if (d.canUse(0, revived)) {
            d.activate(0, revived);
            d.settle();
        }
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, revived).position(), "effet annulé : ne se retourne pas");
    }

    @Test
    void scalesOnlyOncePerTurn() {
        RealDuel d = start(3);
        CardInstance first = d.hand("Superheavy Samurai Scales", 0), second = d.hand("Superheavy Samurai Scales", 0);
        CardInstance small = d.grave("Superheavy Samurai Kabuto", 0);
        d.grave("Superheavy Samurai Kabuto", 0);
        d.monster("Celtic Guardian", 1);
        d.monster("Kuriboh", 1);
        procedure(d, 0, first);
        fire(d, first, small);
        d.settle();
        normal(d, 0, second);
        d.passAll();
        assertTrue(d.decision() instanceof PendingDecision.OpenGameState, "" + d.decision());
    }

    @Test
    void zaborgLightTributeLetsItsControllerChooseBothExtraDecks() {
        RealDuel d = start(3);
        CardInstance first = d.hand("Cyber Dragon", 0);
        normal(d, 0, first, d.monster("Kuriboh", 0));
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        CardInstance light = d.monster("Command Knight", 1), body = d.monster("Blue-Eyes White Dragon", 1);
        for (int i = 0; i < 10; i++) extra(d, "Stardust Dragon", 1);
        normal(d, 0, d.hand("Zaborg the Mega Monarch", 0), first);
        fire(d, d.onField(0, "Zaborg the Mega Monarch"), body);
        var q = untilQuestion(d);
        assertEquals(0, q.player(), "c'est Zaborg qui choisit les cartes adverses");
        assertEquals(8, q.min());
        d.ok(0, new Action.Select(q.candidates().subList(0, 8)));
        d.settle();
        assertEquals(8, d.e.state().player(1).graveyard().stream().filter(c -> c.data.name().equals("Stardust Dragon")).count());
        assertNotNull(light);
    }

    @Test
    void jormungardrCannotBeNormalSummonedAndHurtsOnlyOnce() {
        RealDuel d = start(3);
        CardInstance serpent = d.hand("Jormungardr the Nordic Serpent", 0);
        assertFalse(tryNormal(d, 0, serpent));
        d.monster("Odin, Father of the Aesir", 0);
        procedure(d, 0, serpent);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        d.ok(1, new Action.ChangePosition(serpent.uid));
        d.settle();
        d.advanceTo(6, Phase.MAIN1);
        d.ok(1, new Action.ChangePosition(serpent.uid));
        d.settle();
        d.advanceTo(8, Phase.MAIN1);
        int lp = d.lp(1);
        d.ok(1, new Action.ChangePosition(serpent.uid));
        d.settle();
        assertEquals(lp, d.lp(1));
    }
}
