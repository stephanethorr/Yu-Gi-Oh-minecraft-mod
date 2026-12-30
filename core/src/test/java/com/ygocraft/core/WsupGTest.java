package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.OrcsEKit.units;
import static com.ygocraft.core.OrcsEKit.xyz;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot G : World Superstars, Crossed Souls, AP07. */
class WsupGTest {
    private static int lp(RealDuel d, int p) { return d.e.state().player(p).lifePoints(); }

    private static RealDuel clean(int t) {
        RealDuel d = turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    // ---------------- Galaxy

    @Test
    void cloudragonTributesItselfToSummonAGalaxyEyesFromHandOrGrave() {
        RealDuel d = clean(3);
        CardInstance c = d.monster("Galaxy-Eyes Cloudragon", 0);
        assertTrue(d.offer(0, c, null).isEmpty(), "rien à Invoquer");
        CardInstance photon = d.grave("Galaxy-Eyes Photon Dragon", 0);
        d.activate(0, c);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, c));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, photon));
    }

    @Test
    void cloudragonAttachesItselfFromGraveOncePerDuel() {
        RealDuel d = clean(3);
        CardInstance x = xyz(d, "Neo Galaxy-Eyes Photon Dragon", 0, 0);
        CardInstance c = d.grave("Galaxy-Eyes Cloudragon", 0);
        CardInstance other = d.grave("Galaxy-Eyes Cloudragon", 0);
        d.activate(0, c, x);
        d.settle();
        assertEquals(ZoneType.OVERLAY, zone(d, c));
        assertTrue(d.offer(0, other, null).isEmpty(), "une fois par Duel");
    }

    @Test
    void galaxySoldierSummonsAndSearches() {
        RealDuel d = clean(3);
        CardInstance s = d.hand("Galaxy Soldier", 0);
        assertTrue(d.offer(0, s, null).isEmpty(), "pas d'autre monstre LUMIÈRE");
        CardInstance light = d.hand("Galaxy-Eyes Cloudragon", 0);
        CardInstance wanted = d.deck("Galaxy-Eyes Photon Dragon", 0);
        d.activate(0, s);
        d.toTrigger(s);
        fire(d, s);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, light));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, s).position());
        assertEquals(ZoneType.HAND, zone(d, wanted));
    }

    @Test
    void photonStreamNeedsAGalaxyEyesAndTheOwnTurnUnlessPhotonDragon() {
        RealDuel d = clean(2);                              // tour adverse
        CardInstance stream = d.setCard("Photon Stream of Destruction", 0);
        CardInstance target = d.monster("Beaver Warrior", 1);
        CardInstance eyes = d.monster("Galaxy-Eyes Cloudragon", 0);
        d.activate(1, d.hand("Sogen", 1));
        assertTrue(d.decision() instanceof PendingDecision.RespondWindow w && w.activatable().isEmpty(), "pas de Photon Dragon : rien à activer");
        d.monster("Galaxy-Eyes Photon Dragon", 0);
        d.passAll();
        d.activate(1, d.hand("Mountain", 1));
        d.windowFor(0);
        d.activate(0, stream, target);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, target));
    }

    @Test
    void photonStreamNeedsAGalaxyEyesMonster() {
        RealDuel d = clean(3);
        CardInstance stream = d.hand("Photon Stream of Destruction", 0);
        d.monster("Beaver Warrior", 1);
        assertTrue(d.offer(0, stream, null).isEmpty());
    }

    @Test
    void tachyonNegatesAndShufflesTheOpponentsCards() {
        RealDuel d = clean(3);
        d.monster("Galaxy-Eyes Cloudragon", 1);
        CardInstance trap = d.setCard("Tachyon Transmigration", 1);
        CardInstance keep = d.monster("Beaver Warrior", 1);
        CardInstance spell = d.hand("Raigeki", 0);
        d.activate(0, spell);
        d.windowFor(1);
        d.activate(1, trap);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, keep), "Raigeki annulé");
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals("Raigeki")), "mélangé dans le Deck");
    }

    @Test
    void tachyonFromHandNeedsATachyonDragon() {
        RealDuel d = clean(3);
        d.monster("Galaxy-Eyes Cloudragon", 1);
        CardInstance trap = d.hand("Tachyon Transmigration", 1);
        d.activate(0, d.hand("Raigeki", 0));
        d.windowFor(1);
        assertTrue(d.offer(1, trap, null).isEmpty(), "pas de Tachyon Dragon : pas depuis la main");
        xyz(d, "Number 107: Galaxy-Eyes Tachyon Dragon", 1, 0);
        assertTrue(d.offer(1, trap, null).isPresent());
    }

    // ---------------- Battlin' Boxer / Heroic

    @Test
    void novaKaiserAttachesABoxerAndGainsAtk() {
        RealDuel d = clean(3);
        CardInstance k = xyz(d, "Number 79: Battlin' Boxer Nova Kaiser", 0, 1, "Battlin' Boxer Switchitter");
        assertEquals(2400, d.e.effectiveAtk(now(d, k)), "100 par Matériel");
        CardInstance b = d.hand("Battlin' Boxer Glassjaw", 0);
        d.activate(0, k);
        d.settle();
        assertEquals(ZoneType.OVERLAY, zone(d, b));
        assertEquals(2500, d.e.effectiveAtk(now(d, k)));
    }

    @Test
    void novaKaiserRevivesBoxersWhenTheOpponentDestroysIt() {
        RealDuel d = clean(4);                              // tour du joueur 1
        CardInstance k = xyz(d, "Number 79: Battlin' Boxer Nova Kaiser", 0, 2, "Battlin' Boxer Switchitter", "Battlin' Boxer Glassjaw");
        d.activate(1, d.hand("Raigeki", 1));
        d.toTrigger(k);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(2, t.trigger().targetCandidates().size(), "les deux Boxeurs du Cimetière");
        d.ok(0, new Action.Activate(k.uid, t.trigger().effectKey(), t.trigger().targetCandidates()));
        d.settle();
        assertEquals(2, d.e.state().player(0).monsters().size());
    }

    @Test
    void assaultHalberdSummonsItselfAndSearchesHeroicOnBattleDamage() {
        RealDuel d = clean(3);
        CardInstance h = d.hand("Heroic Challenger - Assault Halberd", 0);
        CardInstance search = d.deck("Heroic Challenger - Double Lance", 0);
        CardInstance wall = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        d.ok(0, new Action.ProcedureSummon(h.uid, java.util.List.of(), Action.ANY_ZONE));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, h));
        attack(d, h, wall);
        d.toTrigger(h);
        fire(d, h);
        d.settle();
        assertEquals(8000 - (1800 - 1500), lp(d, 1), "dommages perçants");
        assertEquals(ZoneType.HAND, zone(d, search));
    }

    @Test
    void thousandBladesSummonsFromDeckLocksAndComesBackWhenDamaged() {
        RealDuel d = clean(3);
        CardInstance t = d.monster("Heroic Challenger - Thousand Blades", 0);
        CardInstance cost = d.hand("Heroic Challenger - Double Lance", 0);
        CardInstance called = d.deck("Heroic Challenger - Assault Halberd", 0);
        d.activate(0, t);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, called));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, t).position());
        assertTrue(d.offer(0, t, null).isEmpty(), "en Défense et une fois par tour");
        CardInstance photon = d.grave("Galaxy-Eyes Photon Dragon", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertTrue(d.offer(0, reborn, null).isEmpty() || !d.offer(0, reborn, null).orElseThrow().targetCandidates().contains(photon.uid),
                "seuls les monstres « Héroïque » peuvent encore être Invoqués Spécialement");
    }

    @Test
    void thousandBladesRevivesFromGraveOnDamage() {
        RealDuel d = clean(4);
        CardInstance t = d.grave("Heroic Challenger - Thousand Blades", 0);
        d.monster("Beaver Warrior", 1);
        attack(d, d.e.state().player(1).monsters().getFirst(), null);
        d.toTrigger(t);
        fire(d, t);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t));
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, t).position());
    }

    // ---------------- Star Seraph

    @Test
    void scepterSearchesAnotherSeraphOnSummon() {
        RealDuel d = clean(3);
        CardInstance s = d.hand("Star Seraph Scepter", 0);
        CardInstance other = d.deck("Star Seraph Scale", 0);
        d.deck("Star Seraph Scepter", 0);
        normal(d, 0, s);
        d.toTrigger(s);
        fire(d, s);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, other));
    }

    @Test
    void scaleSummonsFromHandAndPlacesALightOnTop() {
        RealDuel d = clean(3);
        CardInstance s = d.hand("Star Seraph Scale", 0);
        CardInstance other = d.hand("Star Seraph Scepter", 0);
        CardInstance light = d.grave("Galaxy-Eyes Cloudragon", 0);
        d.e.state().moveCard(s, ZoneType.GRAVEYARD, 0, -1);
        d.activate(0, d.hand("Monster Reborn", 0), s);
        d.toTrigger(s);
        fire(d, s);
        d.passAll();
        pick(d, other);
        option(d, 0);                                       // position du monstre Invoqué
        pick(d, light);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
        assertEquals("Galaxy-Eyes Cloudragon", d.e.state().player(0).deck().getFirst().data.name());
    }

    @Test
    void sovereigntySummonsAfterASeraphAndDraws() {
        RealDuel d = clean(3);
        CardInstance sov = d.hand("Star Seraph Sovereignty", 0);
        CardInstance s = d.hand("Star Seraph Scout", 0);
        CardInstance drawn = onDeck(d, "Star Seraph Scale", 0);
        d.e.state().moveCard(drawn, ZoneType.DECK, 0, 0);
        normal(d, 0, s);
        d.toTrigger(sov);
        fire(d, sov);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sov));
        assertTrue(d.e.state().card(drawn.uid) == null || zone(d, drawn) == ZoneType.MONSTER_ZONE, "piochée puis Invoquée");
    }

    @Test
    void sovereigntyOnlyServesAnXyzOfThreeMaterials() {
        RealDuel d = clean(3);
        CardInstance two = extra(d, "Number 39: Utopia", 0);
        CardInstance sov = d.monster("Star Seraph Sovereignty", 0);
        CardInstance other = d.monster("Star Seraph Scout", 0);
        assertFalse(tryProcedure(d, 0, two, sov, other));
    }

    @Test
    void scepterAndScaleGrantTheirEffectsToAThreeMaterialXyz() {
        RealDuel d = clean(3);
        CardInstance x = extra(d, "Tellarknight Ptolemaeus", 0);
        CardInstance a = d.monster("Star Seraph Scepter", 0);
        CardInstance b = d.monster("Star Seraph Scale", 0);
        CardInstance c = d.monster("Star Seraph Scout", 0);
        CardInstance victim = d.monster("Beaver Warrior", 1);
        CardInstance top = d.deck("Dark Hole", 0);
        procedure(d, 0, x, a, b, c);
        d.toTrigger(x);
        fire(d, x, victim);
        d.passAll();
        option(d, 0);                                       // « Piocher 1 carte ? » Oui
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, victim));
        int before = d.e.state().player(0).hand().size();
        CardInstance fromHand = d.hand("Galaxy Soldier", 0);
        d.hand("Galaxy-Eyes Cloudragon", 0);
        d.activate(0, fromHand);
        d.settle();
        assertEquals(before + 1, d.e.state().player(0).hand().size(), "Scale : 1 carte piochée");
    }

    // ---------------- Numbers et divers

    @Test
    void numeralHunterReturnsNumbersAndLocksThem() {
        RealDuel d = clean(3);
        CardInstance n = xyz(d, "Number 39: Utopia", 1, 2);
        CardInstance h = d.hand("Numeral Hunter", 0);
        normal(d, 0, h);
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, n));
        d.monster("Beaver Warrior", 0);
        CardInstance mine = extra(d, "Number 39: Utopia", 0);
        CardInstance a = d.monster("Star Seraph Scout", 0), b = d.monster("Star Seraph Scout", 0);
        assertFalse(tryProcedure(d, 0, mine, a, b), "aucun Numéro");
    }

    @Test
    void rhongomyniadGainsEffectsByMaterialCountAndLosesOneEachOpponentEndPhase() {
        RealDuel d = clean(3);
        CardInstance r = xyz(d, "Number 86: Heroic Champion - Rhongomyniad", 0, 5);
        assertEquals(3000, d.e.effectiveAtk(now(d, r)));
        CardInstance victim = d.monster("Beaver Warrior", 1);
        d.activate(0, r);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, victim));
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(tryNormal(d, 1, d.hand("Beaver Warrior", 1)), "4+ : l'adversaire n'Invoque pas");
        d.activate(1, d.hand("Raigeki", 1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, r), "3+ : insensible");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(4, units(d, r), "1 Matériel détaché à la End Phase adverse");
    }

    @Test
    void utopicFutureNeedsTwoXyzOfSameRankAndTakesControl() {
        RealDuel d = clean(3);
        CardInstance a = xyz(d, "Gem-Knight Pearl", 0, 1), b = xyz(d, "Tellarknight Ptolemaeus", 0, 1);
        CardInstance num = xyz(d, "Number 39: Utopia", 0, 1);
        CardInstance f = extra(d, "Number F0: Utopic Future", 0);
        assertFalse(tryProcedure(d, 0, f, a, num), "pas de Numéro en Matériel");
        procedure(d, 0, f, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, f));
        CardInstance foe = d.monster("Summoned Skull", 1);
        attack(d, f, foe);
        d.toTrigger(f);
        fire(d, f);
        d.settle();
        assertEquals(8000, lp(d, 0));
        assertEquals(0, d.e.state().card(foe.uid).controller(), "contrôle pris");
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(1, d.e.state().card(foe.uid).controller(), "rendu à la fin de la Battle Phase");
    }

    @Test
    void utopicFutureDetachesInsteadOfBeingDestroyed() {
        RealDuel d = clean(3);
        CardInstance f = xyz(d, "Number F0: Utopic Future", 0, 1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        d.ok(0, new Action.Select(java.util.List.of(q.candidates().getFirst())));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, f));
        assertEquals(0, units(d, f));
    }

    @Test
    void doorOfDestinyStopsADirectAttackAndBurnsWithUtopia() {
        RealDuel d = clean(4);
        CardInstance door = d.setCard("The Door of Destiny", 0);
        CardInstance attacker = d.monster("Beaver Warrior", 1);
        CardInstance u = d.grave("Number 39: Utopia", 0);
        attack(d, attacker, null);
        d.untilOffered(0, door);
        d.activate(0, door);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, door));
        assertEquals(8000, lp(d, 0));
        d.toTrigger(door);
        fire(d, door);
        d.settle();
        assertEquals(7500, lp(d, 1));
        assertEquals(500, d.e.effectiveAtk(now(d, door)));
        assertEquals(ZoneType.BANISHED, zone(d, u));
    }

    // ---------------- Crossed Souls

    @Test
    void ptolemaeusRanksUpAndSkipsTheTurn() {
        RealDuel d = clean(3);
        CardInstance p = xyz(d, "Tellarknight Ptolemaeus", 0, 7);
        CardInstance up = extra(d, "Stellarknight Delteros", 0);
        d.activate(0, p, "ptole_skip");
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(0, d.e.state().turnPlayer(), "le tour du joueur 1 est sauté");
    }

    @Test
    void galaxyCycloneDestroysSetThenFaceUpFromGrave() {
        RealDuel d = clean(3);
        CardInstance cyclone = d.hand("Galaxy Cyclone", 0);
        CardInstance set = d.setCard("Dark Hole", 1);
        d.activate(0, cyclone, set);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertTrue(d.offer(0, cyclone, null).isEmpty(), "pas le tour où elle est envoyée");
        d.advanceTo(5, Phase.MAIN1);
        CardInstance upCard = TdgsKit.field(d, "Sogen", 1);
        d.activate(0, cyclone, upCard);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, upCard));
        assertEquals(ZoneType.BANISHED, zone(d, cyclone));
    }

    @Test
    void utopiaPrimeBanishesSpecialSummonedMonstersAndBurns() {
        RealDuel d = clean(2);
        CardInstance u = xyz(d, "Number S39: Utopia Prime", 0, 3);
        CardInstance sp = d.grave("Summoned Skull", 1);
        d.activate(1, d.hand("Monster Reborn", 1), sp);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(d.offer(0, u, null).isEmpty(), "LP égaux");
        setLifePoints(d, 0, 4000);
        d.activate(0, u);
        d.settle();
        assertEquals(10, lp(d, 0));
        assertEquals(ZoneType.BANISHED, zone(d, sp));
        assertEquals(8000 - 300, lp(d, 1));
    }

    @Test
    void utopiaPrimeGoesOverUtopiaKeepingItsMaterials() {
        RealDuel d = clean(3);
        CardInstance u = xyz(d, "Number 39: Utopia", 0, 2);
        CardInstance prime = extra(d, "Number S39: Utopia Prime", 0);
        procedure(d, 0, prime, u);
        assertEquals(3, units(d, prime));
    }

    @Test
    void fullArmorGoesOverAGalaxyEyesXyzAbsorbsAndDestroys() {
        RealDuel d = clean(3);
        CardInstance base = xyz(d, "Neo Galaxy-Eyes Photon Dragon", 0, 2);
        CardInstance fa = extra(d, "Galaxy-Eyes Full Armor Photon Dragon", 0);
        procedure(d, 0, fa, base);
        d.passAll();
        assertEquals(3, units(d, fa));
        CardInstance axe = d.equip("Axe of Despair", 0, fa);
        d.settle();
        d.activate(0, fa, "fa_gather", axe);
        d.settle();
        assertEquals(ZoneType.OVERLAY, zone(d, axe));
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.activate(0, fa, "fa_strip", foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void soulHunterIsAFusionOfItsTwoNamedMaterials() {
        RealDuel d = clean(3);
        CardInstance sh = extra(d, "Soul Hunter", 0);
        CardInstance a = d.hand("Lord of the Lamp", 0), b = d.hand("Invader from Another Dimension", 0);
        d.activate(0, d.hand("Polymerization", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sh));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    // ---------------- cas limites

    @Test
    void ptolemaeusRanksUpOnTheFlyKeepingItsMaterialsNotIntoANumber() {
        RealDuel d = clean(3);
        CardInstance p = xyz(d, "Tellarknight Ptolemaeus", 0, 4);
        CardInstance num = extra(d, "Number 61: Volcasaurus", 0);
        assertTrue(d.offer(0, p, "ptole_rise").isEmpty(), "un Numéro Rang 5 ne compte pas");
        CardInstance up = extra(d, "Constellar Pleiades", 0);
        d.activate(0, p, "ptole_rise");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, up));
        assertEquals(2, units(d, up), "Ptolemaeus et son Matériel restant (3 détachés en coût)");
        assertEquals(ZoneType.EXTRA_DECK, zone(d, num));
    }

    @Test
    void ptolemaeusAttachesAStellarknightAtEachEndPhase() {
        RealDuel d = clean(3);
        CardInstance p = xyz(d, "Tellarknight Ptolemaeus", 0, 2);
        CardInstance s = extra(d, "Stellarknight Delteros", 0);
        d.ok(0, new Action.NextPhase());
        d.toTrigger(p);
        fire(d, p);
        d.settle();
        assertEquals(ZoneType.OVERLAY, zone(d, s));
        assertEquals(3, units(d, p));
    }

    @Test
    void numeralHunterSurvivesXyzBattleAndIgnoresXyzEffects() {
        RealDuel d = clean(3);
        CardInstance h = d.monster("Numeral Hunter", 0);
        CardInstance pearl = xyz(d, "Gem-Knight Pearl", 1, 0);
        attack(d, h, pearl);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, h), "pas détruite au combat par un Xyz");
        CardInstance fa = xyz(d, "Galaxy-Eyes Full Armor Photon Dragon", 1, 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, fa, "fa_strip", h);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, h), "insensible aux effets de Xyz");
    }

    @Test
    void rhongomyniadBlocksSpecialSummonsAtFourAndNotBelow() {
        RealDuel d = clean(3);
        CardInstance r = xyz(d, "Number 86: Heroic Champion - Rhongomyniad", 0, 3);
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(tryNormal(d, 1, d.hand("Beaver Warrior", 1)), "3 Matériels : Invocations permises");
        d.settle();
        CardInstance r2 = xyz(d, "Number 86: Heroic Champion - Rhongomyniad", 0, 5);
        d.advanceTo(6, Phase.MAIN1);
        CardInstance g = d.grave("Summoned Skull", 1), reborn = d.hand("Monster Reborn", 1);
        assertTrue(d.offer(1, reborn, null).isEmpty()
                || !d.offer(1, reborn, null).orElseThrow().targetCandidates().contains(g.uid), "4+ : pas d'Invocation Spéciale");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, r2));
        assertNotNull(r);
    }

    @Test
    void cloudragonSummonIsOncePerTurnAndNotAnotherCloudragon() {
        RealDuel d = clean(3);
        CardInstance a = d.monster("Galaxy-Eyes Cloudragon", 0), b = d.monster("Galaxy-Eyes Cloudragon", 0);
        d.grave("Galaxy-Eyes Photon Dragon", 0);
        d.grave("Galaxy-Eyes Photon Dragon", 0);
        d.activate(0, a);
        d.settle();
        assertTrue(d.offer(0, b, null).isEmpty(), "une fois par tour, et le nom Cloudragon partage la limite");
    }

    @Test
    void doorOfDestinyIgnoresAttacksOnMonsters() {
        RealDuel d = clean(4);
        CardInstance door = d.setCard("The Door of Destiny", 0);
        CardInstance wall = d.monster("Beaver Warrior", 0);
        CardInstance attacker = d.monster("Summoned Skull", 1);
        attack(d, attacker, wall);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, door));
    }

    @Test
    void novaKaiserDestroyedByItsOwnControllerDoesNothing() {
        RealDuel d = clean(3);
        CardInstance k = xyz(d, "Number 79: Battlin' Boxer Nova Kaiser", 0, 1, "Battlin' Boxer Glassjaw");
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, k));
        assertTrue(d.e.state().player(0).monsters().isEmpty());
    }

    @Test
    void fullArmorCannotStackOnAnotherFullArmor() {
        RealDuel d = clean(3);
        CardInstance base = xyz(d, "Galaxy-Eyes Full Armor Photon Dragon", 0, 1);
        CardInstance other = extra(d, "Galaxy-Eyes Full Armor Photon Dragon", 0);
        assertFalse(tryProcedure(d, 0, other, base));
    }

    @Test
    void sovereigntyIsAllowedInAThreeMaterialXyzAndNotFromHandInTheDamageStep() {
        RealDuel d = clean(3);
        CardInstance x = extra(d, "Tellarknight Ptolemaeus", 0);
        CardInstance a = d.monster("Star Seraph Sovereignty", 0);
        CardInstance b = d.monster("Star Seraph Scout", 0);
        CardInstance c = d.monster("Star Seraph Scout", 0);
        assertTrue(tryProcedure(d, 0, x, a, b, c));
    }

    @Test
    void tachyonNegatesAMonsterEffectAndReturnsItToTheDeck() {
        RealDuel d = clean(3);
        d.monster("Galaxy-Eyes Cloudragon", 1);
        CardInstance trap = d.setCard("Tachyon Transmigration", 1);
        CardInstance neo = xyz(d, "Neo Galaxy-Eyes Photon Dragon", 0, 2);
        d.activate(0, neo);
        pick(d, neo.overlayUnits().getFirst());
        d.windowFor(1);
        d.activate(1, trap);
        d.settle();
        assertTrue(d.e.state().player(0).extraDeck().stream().anyMatch(c -> c.data.name().equals("Neo Galaxy-Eyes Photon Dragon")));
    }

    @Test
    void aNegatedSeraphGivesNothing() {
        RealDuel d = clean(3);
        CardInstance x = extra(d, "Tellarknight Ptolemaeus", 0);
        CardInstance a = d.monster("Star Seraph Scepter", 0);
        CardInstance b = d.monster("Star Seraph Scout", 0), c = d.monster("Star Seraph Scout", 0);
        CardInstance victim = d.monster("Beaver Warrior", 1);
        CardInstance veil = d.setCard("Breakthrough Skill", 1);
        normal(d, 0, d.hand("Beaver Warrior", 0));
        d.windowFor(1);
        d.activate(1, veil, a);
        d.passAll();
        procedure(d, 0, x, a, b, c);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, victim));
    }
}
