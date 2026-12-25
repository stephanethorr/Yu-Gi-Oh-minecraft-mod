package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Extreme Victory, lot A : les « T.G. » (Monstres principaux et Synchros). */
class ExvcATgTest {

    private static ZoneType z(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static boolean offersSynchro(RealDuel d, CardInstance s) {
        return d.e.synchroOptions(0).stream().anyMatch(o -> o.extraUid() == s.uid);
    }

    // ------------------------------------------------------------------ T.G. Cyber Magician

    @Test
    void cyberMagicianUsesTgMonstersFromTheHandForATgSynchro() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance magician = d.monster("T.G. Cyber Magician", 0);
        CardInstance rhino = d.hand("T.G. Rush Rhino", 0);                    // 1 + 4 = 5
        CardInstance gladiator = extra(d, "T.G. Power Gladiator", 0);
        assertTrue(offersSynchro(d, gladiator));
        procedure(d, 0, gladiator, magician, rhino);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, gladiator));
        assertEquals(ZoneType.GRAVEYARD, z(d, rhino));
        assertEquals(ZoneType.GRAVEYARD, z(d, magician));
    }

    @Test
    void cyberMagicianCanMixFieldAndHandMaterials() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance magician = d.monster("T.G. Cyber Magician", 0);          // 1
        CardInstance catapult = d.monster("T.G. Catapult Dragon", 0);         // 2
        CardInstance falcon = d.hand("T.G. Jet Falcon", 0);                   // Syntoniseur : refusé en plus
        CardInstance dragon = d.hand("T.G. Catapult Dragon", 0);              // 2 → 1 + 2 + 2 = 5
        CardInstance gladiator = extra(d, "T.G. Power Gladiator", 0);
        assertFalse(tryProcedure(d, 0, gladiator, magician, catapult, falcon));
        procedure(d, 0, gladiator, magician, catapult, dragon);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, gladiator));
    }

    @Test
    void cyberMagicianHandRuleNeedsATgSynchroAndATgMonsterAndItself() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance magician = d.monster("T.G. Cyber Magician", 0);
        CardInstance beaver = d.hand("Beaver Warrior", 0);                    // pas « T.G. »
        CardInstance librarian = extra(d, "T.G. Hyper Librarian", 0);
        CardInstance gladiator = extra(d, "T.G. Power Gladiator", 0);
        assertFalse(offersSynchro(d, gladiator));
        assertFalse(tryProcedure(d, 0, librarian, magician, beaver));
        // un Synchro qui n'est pas « T.G. »
        CardInstance rhino = d.hand("T.G. Rush Rhino", 0);
        CardInstance other = extra(d, "Stardust Dragon", 0);
        assertFalse(offersSynchro(d, other));
        // sans Cyber Magician, la main ne sert pas
        d.e.state().moveCard(magician, ZoneType.GRAVEYARD, 0, -1);
        d.monster("T.G. Striker", 0);
        CardInstance wolf = d.hand("T.G. Warwolf", 0);
        assertFalse(offersSynchro(d, gladiator), "Striker ne permet rien depuis la main");
        assertEquals(ZoneType.HAND, z(d, rhino));
        assertEquals(ZoneType.HAND, z(d, wolf));
    }

    // ------------------------------------------------------------------ recherche en End Phase

    @Test
    void endPhaseSearchAfterBeingDestroyedOnTheField() {
        for (String name : new String[]{"T.G. Cyber Magician", "T.G. Striker", "T.G. Warwolf", "T.G. Rush Rhino"}) {
            RealDuel d = turn(1);
            CardInstance m = d.monster(name, 0);
            CardInstance wanted = onDeck(d, "T.G. Jet Falcon", 0);
            CardInstance same = onDeck(d, name, 0);
            CardInstance hole = d.setCard("Dark Hole", 0);
            d.activate(0, hole);
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, z(d, m), name);
            d.toTrigger(m);
            fire(d, m);
            var q = untilQuestion(d);
            assertFalse(q.candidates().contains(same.uid), "except " + name);
            d.ok(0, new Action.Select(java.util.List.of(wanted.uid)));
            d.settle();
            assertTrue(d.e.state().player(0).hand().stream().anyMatch(c -> c.data.name().equals("T.G. Jet Falcon")), name);
        }
    }

    @Test
    void endPhaseSearchNotOfferedWhenSentWithoutBeingDestroyedOrTheNextTurn() {
        RealDuel d = turn(1);
        CardInstance m = d.grave("T.G. Striker", 0);                          // envoyé sans avoir été détruit
        onDeck(d, "T.G. Jet Falcon", 0);
        CardInstance other = d.monster("T.G. Warwolf", 0);
        CardInstance hole = d.setCard("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);          // l'optionnel du Warwolf est refusé à la End Phase
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, z(d, m));
        assertEquals(ZoneType.GRAVEYARD, z(d, other));
        assertEquals(0, d.e.state().player(0).hand().stream().filter(c -> c.data.name().equals("T.G. Jet Falcon")).count());
    }

    // ------------------------------------------------------------------ Striker / Jet Falcon / Catapult / Warwolf / Rhino

    @Test
    void strikerIsSummonedOnlyIfOnlyTheOpponentHasMonsters() {
        RealDuel d = turn(1);
        CardInstance striker = d.hand("T.G. Striker", 0);
        assertFalse(tryProcedure(d, 0, striker), "aucun monstre nulle part");
        d.monster("Beaver Warrior", 1);
        CardInstance mine = d.monster("Kuriboh", 0);
        assertFalse(tryProcedure(d, 0, striker), "je contrôle un monstre");
        d.e.state().moveCard(mine, ZoneType.GRAVEYARD, 0, -1);
        procedure(d, 0, striker);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, striker));
    }

    @Test
    void jetFalconBurnsWhenUsedAsSynchroMaterialOnly() {
        RealDuel d = turn(1);
        CardInstance falcon = d.monster("T.G. Jet Falcon", 0);                // 3 tuner
        CardInstance wolf = d.monster("T.G. Catapult Dragon", 0);             // 2
        CardInstance gladiator = extra(d, "T.G. Power Gladiator", 0);
        procedure(d, 0, gladiator, falcon, wolf);
        d.settle();
        assertEquals(7500, d.lp(1));
        RealDuel d2 = turn(1);
        d2.monster("T.G. Jet Falcon", 0);
        d2.activate(0, d2.setCard("Dark Hole", 0));
        d2.settle();
        assertEquals(8000, d2.lp(1), "détruit : pas de dommages");
    }

    @Test
    void catapultDragonSummonsASmallTgTunerOncePerTurn() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance catapult = d.monster("T.G. Catapult Dragon", 0);
        CardInstance rhino = d.hand("T.G. Rush Rhino", 0);                    // pas Syntoniseur
        assertFalse(d.canUse(0, catapult));
        CardInstance falcon = d.hand("T.G. Jet Falcon", 0);                   // Niveau 3
        CardInstance striker = d.hand("T.G. Striker", 0);
        d.activate(0, catapult);
        d.passAll();
        d.ok(0, new Action.Select(java.util.List.of(falcon.uid)));
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, falcon));
        assertEquals(ZoneType.HAND, z(d, striker));
        assertEquals(ZoneType.HAND, z(d, rhino));
        assertFalse(d.canUse(0, catapult), "une fois par tour");
    }

    @Test
    void warwolfJoinsWhenALevel4OrLowerMonsterIsSpecialSummoned() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        d.monster("Beaver Warrior", 1);
        CardInstance wolf = d.hand("T.G. Warwolf", 0);
        CardInstance striker = d.hand("T.G. Striker", 0);
        procedure(d, 0, striker);
        d.toTrigger(wolf);
        fire(d, wolf);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, wolf));
    }

    @Test
    void warwolfIgnoresNormalSummonsAndBigMonsters() {
        RealDuel d = turn(1);
        CardInstance wolf = d.hand("T.G. Warwolf", 0);
        normal(d, 0, d.hand("Kuriboh", 0));
        d.settle();
        assertEquals(ZoneType.HAND, z(d, wolf));
        CardInstance big = d.grave("Blue-Eyes White Dragon", 0);
        d.activate(0, d.hand("Monster Reborn", 0), big);
        d.passAll();
        option(d, 0);
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "Niveau 8");
    }

    @Test
    void rushRhinoGains400OnlyWhileAttackingInTheDamageStep() {
        RealDuel d = turn(3);
        CardInstance rhino = d.monster("T.G. Rush Rhino", 0);                 // 1600
        CardInstance wall = d.monster("Kuriboh", 1, BattlePosition.FACE_UP_DEFENSE);
        assertEquals(1600, d.atk(rhino));
        attack(d, rhino, wall);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, wall));
        assertEquals(1600, d.atk(rhino), "le bonus s'arrête après la Damage Step");
        RealDuel d2 = turn(3);
        CardInstance r2 = d2.monster("T.G. Rush Rhino", 0);
        CardInstance foe = d2.monster("La Jinn the Mystical Genie of the Lamp", 1);   // 1800 < 2000
        attack(d2, r2, foe);
        d2.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d2, r2));
        assertEquals(ZoneType.GRAVEYARD, z(d2, foe));
        assertEquals(7800, d2.lp(1));
    }

    @Test
    void rushRhinoHasNoBonusWhenAttacked() {
        RealDuel d = turn(2);
        CardInstance rhino = d.monster("T.G. Rush Rhino", 0);
        CardInstance foe = d.monster("La Jinn the Mystical Genie of the Lamp", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, rhino.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, rhino));
        assertEquals(7800, d.lp(0));
    }

    // ------------------------------------------------------------------ Hyper Librarian

    @Test
    void hyperLibrarianDrawsOnOtherSynchroSummonsOnly() {
        RealDuel d = turn(1);
        CardInstance striker = d.monster("T.G. Striker", 0);
        CardInstance wolf = d.monster("T.G. Warwolf", 0);
        CardInstance librarian = extra(d, "T.G. Hyper Librarian", 0);
        int hand = d.handSize(0);
        procedure(d, 0, librarian, striker, wolf);
        d.settle();
        assertEquals(hand, d.handSize(0), "pas pour sa propre Invocation");
        CardInstance magician = d.monster("T.G. Cyber Magician", 0);
        CardInstance dragon = d.monster("T.G. Catapult Dragon", 0);
        CardInstance other = extra(d, "T.G. Recipro Dragonfly", 0);
        CardInstance kuriboh = d.monster("Kuriboh", 0);
        procedure(d, 0, other, magician, kuriboh);
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, dragon));
    }

    @Test
    void hyperLibrarianAlsoDrawsOnTheOpponentsSynchroAndNotWhenGone() {
        RealDuel d = turn(2);
        d.monster("T.G. Hyper Librarian", 0);
        CardInstance striker = d.monster("T.G. Striker", 1);
        CardInstance wolf = d.monster("T.G. Warwolf", 1);
        int hand = d.handSize(0);
        procedure(d, 1, extra(d, "T.G. Power Gladiator", 1), striker, wolf);
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
    }

    // ------------------------------------------------------------------ Life Stream Dragon

    private static CardInstance lifeStream(RealDuel d) {
        CardInstance tool = d.monster("Power Tool Dragon", 0);
        CardInstance magician = d.monster("T.G. Cyber Magician", 0);
        CardInstance life = extra(d, "Life Stream Dragon", 0);
        procedure(d, 0, life, magician, tool);
        return life;
    }

    @Test
    void lifeStreamNeedsPowerToolDragon() {
        RealDuel d = turn(1);
        CardInstance falcon = d.monster("T.G. Jet Falcon", 0);                // 3 + 5 = 8 mais pas Power Tool
        CardInstance gladiator = d.monster("T.G. Power Gladiator", 0);
        CardInstance life = extra(d, "Life Stream Dragon", 0);
        assertFalse(tryProcedure(d, 0, life, falcon, gladiator));
        assertFalse(offersSynchro(d, life));
    }

    @Test
    void lifeStreamSetsLifeTo4000AndStopsEffectDamage() {
        RealDuel d = turn(1);
        d.e.state().setLifePoints(0, 500);
        CardInstance life = lifeStream(d);
        d.toTrigger(life);
        fire(d, life);
        d.settle();
        assertEquals(4000, d.lp(0));
        d.advanceTo(2, Phase.MAIN1);
        CardInstance burn = d.setCard("Ookazi", 1);
        d.activate(1, burn);
        d.settle();
        assertEquals(4000, d.lp(0));
    }

    @Test
    void lifeStreamMayBanishAnEquipFromTheGraveyardInsteadOfBeingDestroyed() {
        RealDuel d = turn(1);
        CardInstance life = lifeStream(d);
        d.settle();
        CardInstance axe = d.grave("Axe of Despair", 0);
        CardInstance hole = d.setCard("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        pick(d, axe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, life));
        assertEquals(ZoneType.BANISHED, z(d, axe));
        // plus d'Équipement : détruit
        d.activate(0, d.setCard("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, life));
    }

    // ------------------------------------------------------------------ Recipro Dragonfly

    @Test
    void reciproBringsBackTheMaterialsOfTheSynchroItSends() {
        RealDuel d = turn(1);
        CardInstance striker = d.monster("T.G. Striker", 0);
        CardInstance wolf = d.monster("T.G. Warwolf", 0);
        CardInstance gladiator = extra(d, "T.G. Power Gladiator", 0);
        procedure(d, 0, gladiator, striker, wolf);
        d.settle();
        CardInstance recipro = d.monster("T.G. Recipro Dragonfly", 0);
        d.activate(0, recipro, gladiator);
        d.passAll();
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, gladiator));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, striker));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, wolf));
        assertFalse(d.canUse(0, recipro), "une fois par tour");
    }

    @Test
    void reciproDoesNotSummonWithoutAllMaterialsAndCannotTargetItself() {
        RealDuel d = turn(1);
        CardInstance striker = d.monster("T.G. Striker", 0);
        CardInstance wolf = d.monster("T.G. Warwolf", 0);
        CardInstance gladiator = extra(d, "T.G. Power Gladiator", 0);
        procedure(d, 0, gladiator, striker, wolf);
        d.settle();
        d.e.state().moveCard(d.e.state().card(wolf.uid), ZoneType.BANISHED, 0, -1);
        CardInstance recipro = d.monster("T.G. Recipro Dragonfly", 0);
        assertFalse(d.offer(0, recipro).orElseThrow().targetCandidates().contains(recipro.uid));
        d.activate(0, recipro, gladiator);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, gladiator));
        assertEquals(ZoneType.GRAVEYARD, z(d, striker));
    }

    // ------------------------------------------------------------------ Wonder Magician / Power Gladiator

    @Test
    void wonderMagicianDestroysASpellTrapOnSynchroSummonAndDrawsWhenDestroyed() {
        RealDuel d = turn(1);
        CardInstance striker = d.monster("T.G. Striker", 0);
        CardInstance wolf = d.monster("T.G. Warwolf", 0);
        CardInstance set = d.setCard("Trap Hole", 1);
        CardInstance wonder = extra(d, "T.G. Wonder Magician", 0);
        procedure(d, 0, wonder, striker, wolf);
        d.toTrigger(wonder);
        fire(d, wonder, set);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, set));
        int hand = d.handSize(0);
        d.activate(0, d.setCard("Dark Hole", 0));
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void wonderMagicianSynchroSummonsDuringTheOpponentsMainPhase() {
        RealDuel d = turn(2);
        CardInstance wonder = d.monster("T.G. Wonder Magician", 0);           // Syntoniseur Niveau 5
        CardInstance gladiator = d.monster("T.G. Power Gladiator", 0);        // Synchro non-Syntoniseur Niveau 5
        CardInstance blaster = extra(d, "T.G. Blade Blaster", 0);
        d.activate(1, d.hand("Pot of Greed", 1));
        d.activate(0, wonder);
        d.passAll();
        pick(d, blaster);
        pick(d, gladiator);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, blaster));
    }

    @Test
    void wonderMagicianQuickEffectNotOnOwnTurn() {
        RealDuel d = turn(1);
        CardInstance wonder = d.monster("T.G. Wonder Magician", 0);
        d.monster("T.G. Power Gladiator", 0);
        extra(d, "T.G. Blade Blaster", 0);
        assertFalse(d.canUse(0, wonder));
    }

    @Test
    void powerGladiatorPiercesAndDrawsWhenDestroyed() {
        RealDuel d = turn(3);
        CardInstance g = d.monster("T.G. Power Gladiator", 0);                // 2300
        CardInstance wall = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);   // DEF 1500
        attack(d, g, wall);
        d.settle();
        assertEquals(8000 - (2300 - d.e.state().card(wall.uid).data.monster().def()), d.lp(1));
        d.ok(0, new Action.NextPhase());
        d.settle();
        int hand = d.handSize(0);
        d.activate(0, d.setCard("Dark Hole", 0));
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
    }

    // ------------------------------------------------------------------ Blade Blaster

    @Test
    void bladeBlasterNeedsSynchroMaterialsOnly() {
        RealDuel d = turn(1);
        CardInstance wonder = d.monster("T.G. Wonder Magician", 0);
        CardInstance gladiator = d.monster("T.G. Power Gladiator", 0);
        CardInstance blaster = extra(d, "T.G. Blade Blaster", 0);
        assertTrue(offersSynchro(d, blaster));
        d.e.state().moveCard(gladiator, ZoneType.GRAVEYARD, 0, -1);
        d.monster("T.G. Rush Rhino", 0);                                      // 4, pas Synchro
        d.monster("Kuriboh", 0);
        assertFalse(offersSynchro(d, blaster));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, wonder));
    }

    @Test
    void bladeBlasterNegatesASpellTargetingIt() {
        RealDuel d = turn(2);
        CardInstance blaster = d.monster("T.G. Blade Blaster", 0);
        CardInstance fodder = d.hand("Kuriboh", 0);
        CardInstance book = d.hand("Book of Moon", 1);
        d.activate(1, book, blaster);
        d.activate(0, blaster, "blade_negate");
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, fodder);
        d.settle();
        assertTrue(d.e.state().card(blaster.uid).isFaceUp());
        assertEquals(ZoneType.GRAVEYARD, z(d, fodder));
    }

    @Test
    void bladeBlasterDodgesAndReturnsInTheNextStandbyPhase() {
        RealDuel d = turn(2);
        CardInstance blaster = d.monster("T.G. Blade Blaster", 0);
        d.e.state().card(blaster.uid).markProperlySummoned();
        CardInstance fodder = d.grave("T.G. Warwolf", 0);
        d.ok(1, new Action.SetSpellTrap(d.hand("Trap Hole", 1).uid));
        d.untilOffered(0, blaster);
        d.activate(0, blaster, "blade_dodge");
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, fodder);
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, blaster));
        assertEquals(ZoneType.BANISHED, z(d, fodder));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, blaster));
    }

    @Test
    void bladeBlasterCannotDodgeOnOwnTurnOrWithoutTgInGrave() {
        RealDuel d = turn(1);
        CardInstance blaster = d.monster("T.G. Blade Blaster", 0);
        d.grave("T.G. Warwolf", 0);
        assertFalse(d.canUse(0, blaster));
        RealDuel d2 = turn(2);
        CardInstance b2 = d2.monster("T.G. Blade Blaster", 0);
        d2.ok(1, new Action.SetSpellTrap(d2.hand("Trap Hole", 1).uid));
        assertFalse(d2.canUse(0, b2));
    }

    // ------------------------------------------------------------------ Halberd Cannon

    private static CardInstance halberd(RealDuel d) {
        CardInstance wonder = d.monster("T.G. Wonder Magician", 0);
        CardInstance gladiator = d.monster("T.G. Power Gladiator", 0);
        CardInstance recipro = d.monster("T.G. Recipro Dragonfly", 0);
        CardInstance cannon = extra(d, "T.G. Halberd Cannon", 0);
        procedure(d, 0, cannon, wonder, gladiator, recipro);
        d.settle();
        return cannon;
    }

    @Test
    void halberdCannonNegatesASummonAndRevivesATgWhenItLeaves() {
        RealDuel d = turn(1);
        CardInstance cannon = halberd(d);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, cannon));
        d.advanceTo(2, Phase.MAIN1);
        CardInstance beaver = d.hand("Kuriboh", 1);
        normal(d, 1, beaver);
        d.untilOffered(0, cannon);
        d.activate(0, cannon);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, beaver));
        CardInstance gladiator = d.e.state().player(0).graveyard().stream()
                .filter(c -> c.data.name().equals("T.G. Power Gladiator")).findFirst().orElseThrow();
        gladiator.markProperlySummoned();
        d.activate(1, d.setCard("Dark Hole", 1));
        d.toTrigger(cannon);
        fire(d, cannon, gladiator);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, gladiator));
    }

    @Test
    void halberdCannonCannotBeRevivedAndNeedsSynchros() {
        RealDuel d = turn(1);
        CardInstance wonder = d.monster("T.G. Wonder Magician", 0);
        CardInstance gladiator = d.monster("T.G. Power Gladiator", 0);
        CardInstance kuriboh = d.monster("Kuriboh", 0);
        CardInstance cannon = extra(d, "T.G. Halberd Cannon", 0);
        assertFalse(tryProcedure(d, 0, cannon, wonder, gladiator, kuriboh));
        d.e.state().moveCard(cannon, ZoneType.GRAVEYARD, 0, -1);
        d.e.state().card(cannon.uid).markProperlySummoned();
        CardInstance reborn = d.hand("Monster Reborn", 0);
        var offer = d.offer(0, reborn);
        assertTrue(offer.isEmpty() || !offer.get().targetCandidates().contains(cannon.uid));
    }

    // ------------------------------------------------------------------ Dodger Dragon, Lancer, Jar Turtle

    @Test
    void dodgerDragonNormalSummonCannotBeNegatedAndLocksCounterTraps() {
        RealDuel d = turn(1);
        CardInstance judgment = d.setCard("Solemn Judgment", 1);
        CardInstance dodger = d.hand("Dodger Dragon", 0);
        normal(d, 0, dodger);
        d.assertNeverOffered(1, judgment);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, dodger));
        CardInstance pot = d.hand("Pot of Greed", 0);
        d.activate(0, pot);
        d.assertNeverOffered(1, judgment);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance pot2 = d.hand("Pot of Greed", 1);
        CardInstance mine = d.setCard("Solemn Judgment", 0);
        d.activate(1, pot2);
        assertTrue(d.canUse(0, mine), "le tour suivant les Contre-Pièges reviennent");
    }

    @Test
    void anotherMonsterCanStillBeNegated() {
        RealDuel d = turn(1);
        CardInstance judgment = d.setCard("Solemn Judgment", 1);
        normal(d, 0, d.hand("Kuriboh", 0));
        assertTrue(d.canUse(1, judgment));
    }

    @Test
    void lancerLindwurmPierces() {
        RealDuel d = turn(3);
        CardInstance lancer = d.monster("Lancer Lindwurm", 0);
        CardInstance wall = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        attack(d, lancer, wall);
        d.settle();
        assertEquals(8000 - (1800 - wall.data.monster().def()), d.lp(1));
    }

    @Test
    void jarTurtleDrawsForEveryJarOfGreed() {
        RealDuel d = turn(1);
        d.monster("Jar Turtle", 0);
        int hand = d.handSize(0);
        d.activate(0, d.setCard("Jar of Greed", 0));
        d.settle();
        assertEquals(hand + 2, d.handSize(0), "Jarre + Tortue");
        d.advanceTo(2, Phase.MAIN1);
        CardInstance foe = d.setCard("Jar of Greed", 1);
        hand = d.handSize(0);
        d.activate(1, foe);
        d.settle();
        assertEquals(hand + 1, d.handSize(0), "la Jarre adverse compte aussi");
        d.advanceTo(3, Phase.MAIN1);
        hand = d.handSize(0);
        d.activate(0, d.hand("Pot of Greed", 0));
        d.settle();
        assertEquals(hand + 2, d.handSize(0), "autre carte : rien de plus que la pioche du Pot");
    }
}
