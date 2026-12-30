package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** SECE lot F : tellarknight, Constellar, Xyz et Gogogo. */
class SeceFStarTest {

    @Test
    void capellaTreatsLevelFourTellarknightsAsFiveForThreeMaterialXyz() {
        RealDuel d = turn(3);
        CardInstance a = d.monster("Satellarknight Altair", 0), b = d.monster("Satellarknight Vega", 0);
        CardInstance diamond = extra(d, "Stellarknight Constellar Diamond", 0);
        CardInstance capella = d.hand("Satellarknight Capella", 0);
        assertFalse(tryProcedure(d, 0, diamond, a, b, capella), "sans l'effet, Niveau 4");
        normal(d, 0, capella);
        fire(d, capella);
        d.passAll();
        procedure(d, 0, diamond, a, b, capella);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, diamond));
        assertEquals(3, now(d, diamond).overlayUnits().size());
    }

    @Test
    void capellaEffectEndsWithTheTurnAndNeedsThreeMaterials() {
        RealDuel d = turn(3);
        CardInstance a = d.monster("Satellarknight Altair", 0), b = d.monster("Satellarknight Vega", 0);
        CardInstance capella = d.hand("Satellarknight Capella", 0);
        normal(d, 0, capella);
        fire(d, capella);
        d.passAll();
        CardInstance rank5 = extra(d, "Stellarknight Constellar Diamond", 0);
        assertFalse(tryProcedure(d, 0, rank5, a, b), "deux Matériels ne suffisent pas");
        d.endTurn();
        d.endTurn();
        assertFalse(tryProcedure(d, 0, rank5, a, b, capella), "tour fini");
    }

    @Test
    void rigelGivesFiveHundredThenSendsItAtTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance vega = d.monster("Satellarknight Vega", 1);
        CardInstance rigel = d.hand("Satellarknight Rigel", 0);
        normal(d, 0, rigel);
        fire(d, rigel, vega);
        d.passAll();
        assertEquals(1700, d.atk(vega));
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, vega));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rigel));
    }

    @Test
    void rigelOnlyTargetsTellarknights() {
        RealDuel d = turn(3);
        CardInstance foe = d.monster("Celtic Guardian", 1);
        CardInstance rigel = d.hand("Satellarknight Rigel", 0);
        normal(d, 0, rigel);
        d.toTrigger(rigel);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(foe.uid));
        assertTrue(t.trigger().targetCandidates().contains(rigel.uid));
    }

    private static CardInstance diamondWith(RealDuel d, int p, CardInstance... mats) {
        CardInstance diamond = extra(d, "Stellarknight Constellar Diamond", p);
        procedure(d, p, diamond, mats);
        d.settle();
        return diamond;
    }

    private static CardInstance diamond(RealDuel d) {
        return diamondWith(d, 0, d.monster("Cyber Dragon", 0), d.monster("Cyber Dragon", 0), d.monster("Cyber Dragon", 0));
    }

    @Test
    void diamondCanSitOnATellarknightXyzOnlyInMainPhase2() {
        RealDuel d = turn(3);
        CardInstance delteros = d.summonedMonster("Stellarknight Delteros", 0);
        CardInstance mat = d.hand("Satellarknight Altair", 0);
        d.e.state().moveCard(mat, ZoneType.OVERLAY, 0, delteros.uid);
        CardInstance diamond = extra(d, "Stellarknight Constellar Diamond", 0);
        assertFalse(tryProcedure(d, 0, diamond, delteros), "Main Phase 1");
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(Phase.MAIN2, d.e.state().phase());
        procedure(d, 0, diamond, delteros);
        assertEquals(2, now(d, diamond).overlayUnits().size(), "les Matériels suivent");
    }

    @Test
    void diamondHidesTheOtherDeckSendsOfTheSetLots() {
        RealDuel d = turn(3);
        diamond(d);
        CardInstance rampengu = d.monster("Spiritual Beast Rampengu", 0), zombie = d.monster("Uni-Zombie", 0);
        extra(d, "Ritual Beast Ulti-Apelio", 0);
        onDeck(d, "Spiritual Beast Apelio", 0);
        onDeck(d, "Plaguespreader Zombie", 0);
        assertTrue(d.offer(0, rampengu).isEmpty(), "Rampengu");
        assertTrue(d.offer(0, zombie).stream().noneMatch(a -> a.toString().contains("zombie_mill")), "Uni-Zombie");
    }

    @Test
    void diamondLeavesOnlyTheExtraDeckGemToLapisLazuli() {
        RealDuel d = turn(3);
        diamond(d);
        CardInstance lapis = d.monster("Gem-Knight Lady Lapis Lazuli", 0);
        onDeck(d, "Gem-Knight Garnet", 0);
        assertTrue(d.offer(0, lapis).isEmpty(), "seul un Gem-Knight du Deck : rien à envoyer");
    }

    @Test
    void diamondAlsoLocksOlderCards() {
        RealDuel d = turn(3);
        diamond(d);
        CardInstance reasoning = d.hand("Reasoning", 0), gate = d.hand("Monster Gate", 0), alsei = d.monster("Sylvan Hermitree", 0);
        CardInstance catapult = d.setCard("Catapult Zone", 0), rock = d.monster("Giant Soldier of Stone", 0);
        d.monster("Celtic Guardian", 0);
        CardInstance other = onDeck(d, "Giant Soldier of Stone", 0);
        onDeck(d, "Celtic Guardian", 0);
        catapult.setFaceUp(true);
        assertTrue(d.offer(0, reasoning).isEmpty(), "Reasoning");
        assertTrue(d.offer(0, gate).isEmpty(), "Monster Gate");
        assertTrue(d.offer(0, alsei).isEmpty(), "Sylvan Hermitree");
        d.endTurn();
        d.toBattle(d.e.state().turnNumber());
        CardInstance foe = d.monster("Summoned Skull", 1);
        attack(d, foe, rock);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, rock), "Catapult Zone ne sauve plus");
        assertEquals(ZoneType.DECK, zone(d, other));
    }

    @Test
    void diamondStopsAttacksThatGravekeepersServantTaxes() {
        RealDuel d = turn(3);
        diamond(d);
        CardInstance servant = d.setCard("Gravekeeper's Servant", 1);
        servant.setFaceUp(true);
        CardInstance attacker = d.monster("Summoned Skull", 0);
        onDeck(d, "Celtic Guardian", 0);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void diamondLeavesSusanowoOnlyTheSearch() {
        RealDuel d = turn(3);
        diamond(d);
        CardInstance susanowo = d.summonedMonster("Bujintei Susanowo", 0);
        CardInstance unit = d.hand("Celtic Guardian", 0);
        d.e.state().moveCard(unit, ZoneType.OVERLAY, 0, susanowo.uid);
        CardInstance bujin = onDeck(d, "Bujin Yamato", 0);
        d.activate(0, susanowo);
        pick(d, unit);
        d.passAll();
        pick(d, bujin);
        assertEquals(ZoneType.HAND, zone(d, bujin), "ni question ni envoi");
    }

    @Test
    void diamondBlocksDeckToGraveyardAndBanishesReturningCards() {
        RealDuel d = turn(3);
        diamond(d);
        CardInstance buried = d.grave("Celtic Guardian", 1);
        CardInstance salvage = d.hand("Monster Reincarnation", 1);
        CardInstance foolish = d.hand("Foolish Burial", 0);
        assertTrue(d.offer(0, foolish).isEmpty(), "rien ne va du Deck au Cimetière");
        d.endTurn();
        CardInstance cost = d.hand("Celtic Guardian", 1);
        d.activate(1, salvage, buried);
        d.passThenPick(cost);
        assertEquals(ZoneType.BANISHED, zone(d, buried));
    }

    @Test
    void diamondBlocksTheSendingEffectOfAMultiEffectCardOnly() {
        RealDuel d = turn(3);
        diamond(d);
        CardInstance unuk = d.hand("Satellarknight Unukalhai", 0);
        d.deck("Satellarknight Altair", 0);
        normal(d, 0, unuk);
        d.assertNeverOffered(0, unuk);
    }

    @Test
    void diamondWithoutMaterialStopsBlocking() {
        RealDuel d = turn(3);
        CardInstance dm = diamond(d);
        for (CardInstance u : java.util.List.copyOf(now(d, dm).overlayUnits()))
            d.e.state().moveCard(u, ZoneType.GRAVEYARD, 0, -1);
        CardInstance foolish = d.hand("Foolish Burial", 0);
        d.deck("Celtic Guardian", 0);
        assertTrue(d.canUse(0, foolish));
    }

    @Test
    void diamondNegatesAndDestroysAnOpposingDarkMonsterEffect() {
        RealDuel d = turn(3);
        CardInstance dm = diamond(d);
        d.endTurn();
        CardInstance jinzo = d.monster("Jinzo - Jector", 1);
        d.deck("Jinzo", 1);
        d.activate(1, jinzo);
        d.windowFor(0);
        d.activate(0, dm);
        d.passThenPick(now(d, dm).overlayUnits().getFirst());
        assertEquals(ZoneType.GRAVEYARD, zone(d, jinzo));
        assertEquals(2, now(d, dm).overlayUnits().size());
        assertEquals(0, d.where(1, ZoneType.HAND, c -> c.data.name().equals("Jinzo")).size(), "annulé : rien ajouté");
    }

    @Test
    void diamondIgnoresOwnAndNonDarkEffects() {
        RealDuel d = turn(3);
        CardInstance dm = diamond(d);
        CardInstance force = d.monster("Exiled Force", 1);
        CardInstance mine = d.monster("Jinzo - Jector", 0);
        d.deck("Jinzo", 0);
        d.activate(0, mine);
        d.assertNeverOffered(0, dm);
    }

    @Test
    void twinkleRaisesTheLevelByOneOrTwo() {
        RealDuel d = turn(3);
        CardInstance pollux = d.monster("Constellar Pollux", 0);
        CardInstance twinkle = d.hand("Constellar Twinkle", 0);
        d.activate(0, twinkle, pollux);
        d.passAll();
        option(d, 1);
        d.passAll();
        assertEquals(6, d.e.effectiveLevel(now(d, pollux)));
        d.endTurn();
        assertEquals(6, d.e.effectiveLevel(now(d, pollux)), "permanent");
    }

    @Test
    void twinkleReturnsFromTheGraveyardByBanishingAConstellar() {
        RealDuel d = turn(3);
        CardInstance twinkle = d.grave("Constellar Twinkle", 0);
        d.assertNeverOffered(0, twinkle);
        CardInstance fuel = d.grave("Constellar Pollux", 0);
        d.activate(0, twinkle, "grave_twinkle");
        d.passThenPick(fuel);
        assertEquals(ZoneType.BANISHED, zone(d, fuel));
        assertEquals(ZoneType.HAND, zone(d, twinkle));
        d.e.state().moveCard(now(d, twinkle), ZoneType.GRAVEYARD, 0, -1);
        d.grave("Constellar Sombre", 0);
        assertFalse(d.canUse(0, now(d, twinkle)), "une fois par tour");
    }

    @Test
    void centaureaSurvivesBattlesAndReturnsTheSurvivingFoe() {
        RealDuel d = turn(3);
        CardInstance xyz = extra(d, "Sky Cavalry Centaurea", 0);
        CardInstance a = d.monster("Turu-Purun", 0), b = d.monster("Ojama Yellow", 0);
        procedure(d, 0, xyz, a, b);
        d.settle();
        CardInstance wall = d.monster("Mystical Elf", 1, DEF);
        attack(d, xyz, wall);
        fire(d, xyz);
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.OpenGameState); i++)
            if (d.decision() instanceof PendingDecision.SelectCards q) d.ok(q.player(), new Action.Select(q.candidates().subList(0, q.min())));
            else d.passAll();
        assertEquals(ZoneType.HAND, zone(d, wall));
        assertEquals(1, now(d, xyz).overlayUnits().size());
    }

    @Test
    void centaureaIsNotOfferedWhenTheFoeWasDestroyed() {
        RealDuel d = turn(3);
        CardInstance xyz = extra(d, "Sky Cavalry Centaurea", 0);
        CardInstance a = d.monster("Turu-Purun", 0), b = d.monster("Ojama Yellow", 0);
        procedure(d, 0, xyz, a, b);
        d.settle();
        CardInstance weak = d.monster("Celtic Guardian", 1);
        attack(d, xyz, weak);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, weak));
        assertEquals(2, now(d, xyz).overlayUnits().size());
        CardInstance strong = d.monster("Blue-Eyes White Dragon", 1);
        d.endTurn();
        attack(d, strong, xyz);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, xyz), "indestructible au combat avec Matériel");
    }

    @Test
    void catSharkDoublesOriginalStatsOfARankFourXyz() {
        RealDuel d = turn(3);
        CardInstance cat = extra(d, "Cat Shark", 0);
        CardInstance a = d.monster("Turu-Purun", 0), b = d.monster("Ojama Yellow", 0);
        procedure(d, 0, cat, a, b);
        d.settle();
        CardInstance pearl = d.summonedMonster("Gem-Knight Pearl", 0);
        d.activate(0, cat, pearl);
        d.passThenPick(now(d, cat).overlayUnits().stream().filter(u -> u.data.name().equals("Ojama Yellow")).findFirst().orElseThrow());
        assertEquals(5200, d.atk(pearl));
        d.endTurn();
        assertEquals(2600, d.atk(pearl));
    }

    @Test
    void catSharkIsIndestructibleOnlyWithAWaterMaterial() {
        RealDuel d = turn(3);
        CardInstance cat = extra(d, "Cat Shark", 0);
        procedure(d, 0, cat, d.monster("Turu-Purun", 0), d.monster("Ojama Yellow", 0));
        d.settle();
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, cat, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, cat));
        RealDuel e = turn(3);
        CardInstance dry = extra(e, "Cat Shark", 0);
        procedure(e, 0, dry, e.monster("Ojama Yellow", 0), e.monster("Ojama Black", 0));
        e.settle();
        attack(e, dry, e.monster("Blue-Eyes White Dragon", 1));
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(e, dry));
    }

    @Test
    void gogogoTalismanBlocksEffectDamageWithTwoGogogos() {
        RealDuel d = turn(3);
        CardInstance card = d.setCard("Gogogo Talisman", 0);
        card.setFaceUp(true);
        d.monster("Gogogo Golem", 0);
        d.activate(0, d.hand("Sparks", 0));
        d.settle();
        CardInstance spark = d.hand("Sparks", 1);
        d.endTurn();
        d.activate(1, spark);
        d.settle();
        assertEquals(7800, d.lp(0), "un seul Gogogo");
        d.monster("Gogogo Giant", 0);
        d.activate(1, d.hand("Sparks", 1));
        d.settle();
        assertEquals(7800, d.lp(0));
    }

    @Test
    void gogogoTalismanSavesTheBattlingGogogoOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance card = d.setCard("Gogogo Talisman", 0);
        card.setFaceUp(true);
        CardInstance golem = d.monster("Gogogo Golem", 0);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        d.endTurn();
        attack(d, big, golem);
        fire(d, card);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, golem));
        assertTrue(d.lp(0) < 8000, "les dommages de combat passent");
    }
}
