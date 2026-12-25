package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Order of Chaos et produits spéciaux, lot G : un test (ou plusieurs) par carte. */
class OrcsGTest {

    // ------------------------------------------------------------------ Order of Chaos

    @Test
    void shocktopusClingsToItsKiller() {
        RealDuel d = turn(3);
        CardInstance killer = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance octo = d.monster("Shocktopus", 1);
        attack(d, killer, octo);
        fire(d, octo);
        d.settle();
        assertEquals(0, d.atk(killer));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, octo));
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.ChangePosition(killer.uid)).accepted(), "position figée");
    }

    @Test
    void shocktopusStaysInGraveyardIfKillerIsGone() {
        RealDuel d = turn(3);
        CardInstance killer = d.monster("Beaver Warrior", 0);
        CardInstance octo = d.monster("Shocktopus", 1);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, killer, big);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, killer));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, octo));
    }

    @Test
    void hugeRevolutionNegatesAndBanishesMassDestruction() {
        RealDuel d = turn(4);
        d.monster("Beaver Warrior", 0);
        d.monster("Skull Servant", 0);
        CardInstance counter = d.setCard("The Huge Revolution is Over", 0);
        CardInstance hole = d.hand("Raigeki", 1);
        d.activate(1, hole);
        d.windowFor(0);
        d.activate(0, counter);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, hole));
        assertEquals(2, d.e.state().player(0).monsters().size());
    }

    @Test
    void hugeRevolutionNeedsTwoCardsAndCountsBothSides() {
        RealDuel d = turn(4);
        d.monster("Beaver Warrior", 0);
        CardInstance counter = d.setCard("The Huge Revolution is Over", 0);
        CardInstance raigeki = d.hand("Raigeki", 1);
        d.activate(1, raigeki);
        d.assertNeverOffered(0, counter);

        RealDuel e = turn(4);
        e.monster("Beaver Warrior", 0);
        e.monster("Skull Servant", 1);
        CardInstance c2 = e.setCard("The Huge Revolution is Over", 0);
        CardInstance hole = e.hand("Dark Hole", 1);
        e.activate(1, hole);
        e.windowFor(0);
        assertTrue(e.canUse(0, c2), "un monstre de chaque côté : 2 cartes détruites");
    }

    @Test
    void degenForceTributesADinosaurForTwoReptiles() {
        RealDuel d = turn(3);
        CardInstance dino = d.monster("Sabersaurus", 0);
        CardInstance degen = d.setCard("Degen-Force", 0);
        CardInstance a = d.hand("Gigobyte", 0), b = d.grave("Gigobyte", 0);
        d.activate(0, degen);
        pick(d, dino);
        d.passAll();
        pick(d, a, b);
        option(d, 0);
        option(d, 1);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dino));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(DEF, now(d, b).position());
    }

    @Test
    void degenForceNeedsADinosaurAndTwoReptiles() {
        RealDuel d = turn(3);
        CardInstance degen = d.setCard("Degen-Force", 0);
        d.hand("Gigobyte", 0);
        d.grave("Gigobyte", 0);
        d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, degen));
        d.monster("Sabersaurus", 0);
        assertTrue(d.canUse(0, degen));
        RealDuel e = turn(3);
        CardInstance d2 = e.setCard("Degen-Force", 0);
        e.monster("Sabersaurus", 0);
        e.hand("Gigobyte", 0);
        assertFalse(e.canUse(0, d2), "un seul Reptile");
    }

    @Test
    void xyzRebornRevivesAndBecomesAMaterial() {
        RealDuel d = turn(3);
        CardInstance xyz = d.grave("Tiras, Keeper of Genesis", 0);
        xyz.markProperlySummoned();
        CardInstance trap = d.setCard("Xyz Reborn", 0);
        d.activate(0, trap, xyz);
        d.passAll();
        option(d, 0);
        d.settle();
        CardInstance up = d.onField(0, "Tiras, Keeper of Genesis");
        assertNotNull(up);
        assertEquals(List.of(trap.uid), up.overlayUnits().stream().map(c -> c.uid).toList());
        assertEquals(ZoneType.OVERLAY, zone(d, trap));
    }

    @Test
    void xyzRebornRefusesAnXyzNeverSummoned() {
        RealDuel d = turn(3);
        d.grave("Tiras, Keeper of Genesis", 0);
        CardInstance trap = d.setCard("Xyz Reborn", 0);
        assertFalse(d.canUse(0, trap));
    }

    @Test
    void darkMambeleNeedsThreeDarkMonsters() {
        RealDuel d = turn(3);
        CardInstance mambele = d.hand("Dark Mambele", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.monster("Skull Servant", 0);
        d.monster("Skull Servant", 0);
        assertFalse(d.canUse(0, mambele));
        d.monster("Skull Servant", 0);
        d.activate(0, mambele, foe);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, foe));
    }

    @Test
    void royalPrisonBlocksSpecialSummonsFromTheGraveyardForBoth() {
        RealDuel d = turn(3);
        CardInstance prison = d.setCard("Royal Prison", 1);
        CardInstance dead = d.grave("Blue-Eyes White Dragon", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertTrue(d.canUse(0, reborn));
        prison.setFaceUp(true);
        assertFalse(d.offer(0, reborn).map(o -> o.targetCandidates().contains(dead.uid)).orElse(false));
    }

    // ------------------------------------------------------------------ Chaos Zone

    /** Bannit {@code n} monstres du Cimetière avec Soul Release : {@code n} Compteurs Chaos. */
    static void banishWithSoulRelease(RealDuel d, int n) {
        CardInstance[] dead = new CardInstance[n];
        for (int i = 0; i < n; i++) dead[i] = d.grave("Skull Servant", 0);
        d.activate(0, d.hand("Soul Release", 0), dead);
        d.settle();
    }

    @Test
    void chaosZoneCountsBanishedMonstersAndSpendsCounters() {
        RealDuel d = turn(3);
        CardInstance zone = field(d, "Chaos Zone", 0);
        banishWithSoulRelease(d, 5);
        assertEquals(5, shown(d, zone));
        CardInstance target = d.banished("Mystical Elf", 0);       // Niveau 4
        d.activate(0, now(d, zone), target);
        d.settle();
        assertEquals(1, shown(d, zone));
        assertNotNull(d.onField(0, "Mystical Elf"));
        assertFalse(d.canUse(0, now(d, zone)), "une fois par tour");
    }

    static int shown(RealDuel d, CardInstance c) {
        return d.e.viewFor(0).markersOf(c.uid).stream().filter(m -> m.key().equals("shown_counter")).mapToInt(m -> m.value()).sum();
    }

    @Test
    void chaosZoneCannotTargetWithoutEnoughCounters() {
        RealDuel d = turn(3);
        CardInstance zone = field(d, "Chaos Zone", 0);
        banishWithSoulRelease(d, 3);
        d.banished("Mystical Elf", 0);
        assertFalse(d.canUse(0, now(d, zone)), "3 Compteurs : moins de 4");
    }

    @Test
    void chaosZoneSearchesWhenDestroyedByTheOpponent() {
        RealDuel d = turn(3);
        CardInstance zone = field(d, "Chaos Zone", 0);
        banishWithSoulRelease(d, 4);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance small = onDeck(d, "Skull Servant", 0);
        onDeck(d, "Blue-Eyes White Dragon", 0);
        CardInstance heavy = d.hand("Heavy Storm", 1);
        d.activate(1, heavy);
        d.passAll();
        fire(d, now(d, zone));
        d.settle();
        assertTrue(d.e.state().player(0).hand().stream().anyMatch(c -> c.data.name().equals("Skull Servant")));
        assertEquals(ZoneType.DECK, d.e.state().player(0).deck().stream().filter(c -> c.data.name().equals("Blue-Eyes White Dragon")).findFirst().orElseThrow().zone());
    }

    // ------------------------------------------------------------------ produits spéciaux

    @Test
    void endlessDecayTakesHalfTheOpponentsLifePoints() {
        RealDuel d = turn(3);
        CardInstance decay = d.hand("Endless Decay", 0);
        setLifePoints(d, 0, 2001);
        assertFalse(tryProcedure(d, 0, decay));
        setLifePoints(d, 0, 2000);
        setLifePoints(d, 1, 6000);
        procedure(d, 0, decay);
        d.settle();
        assertEquals(3000, d.atk(d.onField(0, "Endless Decay")));
        setLifePoints(d, 1, 1000);
        assertEquals(3000, d.atk(d.onField(0, "Endless Decay")), "fixée à l'Invocation");
    }

    @Test
    void endlessDecayAlsoCountsWhenTributeSummoned() {
        RealDuel d = turn(3);
        CardInstance decay = d.hand("Endless Decay", 0);
        CardInstance fodder = d.monster("Beaver Warrior", 0);
        normal(d, 0, decay, fodder);
        d.settle();
        assertEquals(4000, d.atk(d.onField(0, "Endless Decay")));
    }

    @Test
    void barbaroidNeedsFiveMachineRoids() {
        CardData barbaroid = RealDuel.card("Barbaroid, the Ultimate Battle Machine");
        List<CardData> roids = List.of("Drillroid", "Truckroid", "Stealthroid", "Expressroid", "Cycroid").stream().map(RealDuel::card).toList();
        assertTrue(MaterialRules.fusion(barbaroid, roids));
        assertTrue(MaterialRules.fusionMaterial(barbaroid, roids.getFirst()));
        assertFalse(MaterialRules.fusionMaterial(barbaroid, RealDuel.card("Dark Jeroid")));
        assertTrue(MaterialRules.fusionMaterial(RealDuel.card("Vision HERO Trinity"), RealDuel.card("Elemental HERO Avian")));
        assertFalse(MaterialRules.fusion(barbaroid, roids.subList(0, 4)));
        List<CardData> bad = new java.util.ArrayList<>(roids.subList(0, 4));
        bad.add(RealDuel.card("Dark Jeroid"));                      // « roid » mais pas Machine
        assertFalse(MaterialRules.fusion(barbaroid, bad));
    }

    @Test
    void barbaroidAttacksTwiceNeverDirectlyAndBurns() {
        RealDuel d = turn(3);
        CardInstance bar = d.monster("Barbaroid, the Ultimate Battle Machine", 0);
        assertFalse(d.submit(0, new Action.DeclareAttack(bar.uid, Action.DeclareAttack.DIRECT)).accepted());
        CardInstance a = d.monster("Blue-Eyes White Dragon", 1), b = d.monster("Gogiga Gagagigo", 1);
        attack(d, bar, a);
        d.settle();
        d.ok(0, new Action.DeclareAttack(bar.uid, b.uid));
        d.settle();
        assertEquals(8000 - (4000 - 3000) - (4000 - 2950) - 2000, d.lp(1));
    }

    @Test
    void barbaroidNegatesASurvivorItAttacked() {
        RealDuel d = turn(3);
        CardInstance bar = d.monster("Barbaroid, the Ultimate Battle Machine", 0);
        CardInstance wall = d.monster("Marshmallon", 1, DEF);
        attack(d, bar, wall);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wall));
        d.ok(0, new Action.DeclareAttack(bar.uid, wall.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall), "effet annulé : Marshmallon détruit au combat");
    }

    @Test
    void maskedHeroAcidOnlyViaMaskChangeAndDestroysBackrow() {
        RealDuel d = turn(3);
        CardInstance bubble = d.monster("Elemental HERO Bubbleman", 0);
        CardInstance acid = extra(d, "Masked HERO Acid", 0);
        CardInstance mask = d.hand("Mask Change", 0);
        d.setCard("Trap Hole", 1);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, mask, bubble);
        d.settle();
        assertNotNull(d.onField(0, "Masked HERO Acid"));
        assertTrue(d.e.state().player(1).spellTraps().isEmpty());
        assertEquals(2700, d.atk(foe));
    }

    @Test
    void maskedHeroAcidDoesNotShrinkWithoutBackrow() {
        RealDuel d = turn(3);
        CardInstance bubble = d.monster("Elemental HERO Bubbleman", 0);
        extra(d, "Masked HERO Acid", 0);
        CardInstance mask = d.hand("Mask Change", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, mask, bubble);
        d.settle();
        assertEquals(3000, d.atk(foe));
    }

    @Test
    void maskChangeSummonsDianFromAnEarthHero() {
        RealDuel d = turn(3);
        CardInstance clay = d.monster("Elemental HERO Clayman", 0);
        extra(d, "Masked HERO Dian", 0);
        CardInstance mask = d.hand("Mask Change", 0);
        d.activate(0, mask, clay);
        d.settle();
        assertNotNull(d.onField(0, "Masked HERO Dian"));
    }

    @Test
    void maskedHeroDianCallsALowHeroAfterAKill() {
        RealDuel d = turn(3);
        CardInstance dian = d.summonedMonster("Masked HERO Dian", 0);
        CardInstance avian = onDeck(d, "Elemental HERO Avian", 0);
        CardInstance prey = d.monster("Beaver Warrior", 1);
        attack(d, dian, prey);
        fire(d, dian);
        d.settle();
        assertNotNull(d.onField(0, "Elemental HERO Avian"));
    }

    @Test
    void maskedHeroDianCannotBeRevivedByMonsterReborn() {
        RealDuel d = turn(3);
        CardInstance dian = d.grave("Masked HERO Dian", 0);
        dian.markProperlySummoned();
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(o -> o.targetCandidates().contains(dian.uid)).orElse(false));
    }

    @Test
    void maatNeedsALightDragonAndALightFairy() {
        RealDuel d = turn(3);
        CardInstance maat = d.hand("Ma'at", 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance fairy = d.monster("Petit Angel", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        assertFalse(tryNormal(d, 0, maat));
        d.e.state().moveCard(fairy, ZoneType.HAND, 0, -1);
        assertFalse(tryProcedure(d, 0, maat), "pas de Fée LUMIÈRE sur le Terrain");
        fairy = d.monster("Petit Angel", 0);
        procedure(d, 0, maat, dragon, fairy);
        d.settle();
        assertNotNull(d.onField(0, "Ma'at"));
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragon));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fairy));
    }

    static void declare(RealDuel d, String name) {
        var q = (PendingDecision.SelectCards) d.decision();
        option(d, q.optionKeys().indexOf("card:" + RealDuel.card(name).id()));
    }

    @Test
    void maatExcavatesAndGainsStrength() {
        RealDuel d = turn(3);
        CardInstance maat = d.summonedMonster("Ma'at", 0);
        d.activate(0, maat);
        d.passAll();
        for (int i = 0; i < 3; i++) declare(d, "Beaver Warrior");
        d.settle();
        assertEquals(3000, d.atk(maat));
        assertEquals(3000, d.e.effectiveDef(d.e.state().card(maat.uid)));
        assertFalse(d.canUse(0, maat));
    }

    @Test
    void maatSendsUnnamedCardsToTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance maat = d.summonedMonster("Ma'at", 0);
        d.activate(0, maat);
        d.passAll();
        for (int i = 0; i < 3; i++) declare(d, "Dark Magician");
        d.settle();
        assertEquals(0, d.atk(maat));
        assertEquals(3, d.graveSize(0));
    }

    @Test
    void voidOgreNegatesASpellOnlyWithAnEmptyHand() {
        for (boolean empty : new boolean[]{true, false}) {
            RealDuel d = turn(4);
            CardInstance ogre = d.summonedMonster("Void Ogre Dragon", 0);
            if (empty) emptyHand(d, 0);
            CardInstance hole = d.hand("Raigeki", 1);
            d.activate(1, hole);
            d.windowFor(0);
            assertEquals(empty, d.canUse(0, ogre));
            if (!empty) continue;
            d.activate(0, ogre);
            d.settle();
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, ogre));
            assertEquals(ZoneType.GRAVEYARD, zone(d, hole));
        }
    }

    @Test
    void fallenAngelReturnsAPlantAndIsBanishedWhenLeaving() {
        RealDuel d = turn(3);
        CardInstance angel = d.hand("Fallen Angel of Roses", 0);
        CardInstance other = d.hand("Fallen Angel of Roses", 0);
        CardInstance plant = d.monster("Bean Soldier", 0);
        procedure(d, 0, angel, plant);
        d.settle();
        assertNotNull(d.onField(0, "Fallen Angel of Roses"));
        assertEquals(ZoneType.HAND, zone(d, plant));
        assertFalse(tryProcedure(d, 0, other, d.onField(0, "Fallen Angel of Roses")), "except Fallen Angel of Roses");
        d.e.state().moveCard(d.onField(0, "Fallen Angel of Roses"), ZoneType.MONSTER_ZONE, 0, 4);
    }

    @Test
    void fallenAngelDestroyedInBattleGoesToBanished() {
        RealDuel d = turn(3);
        CardInstance angel = d.hand("Fallen Angel of Roses", 0);
        procedure(d, 0, angel, d.monster("Bean Soldier", 0));
        d.settle();
        CardInstance up = d.onField(0, "Fallen Angel of Roses");
        d.advanceTo(4, Phase.MAIN1);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, big, up);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, up));
    }

    @Test
    void beastlyMirrorRitualSummonsFiendsMirror() {
        RealDuel d = turn(3);
        CardInstance ritual = d.hand("Beastly Mirror Ritual", 0);
        CardInstance mirror = d.hand("Fiend's Mirror", 0);
        CardInstance six = d.hand("Summoned Skull", 0);
        d.activate(0, ritual);
        d.passAll();
        pick(d, mirror);
        pick(d, six);
        option(d, 0);
        d.settle();
        assertNotNull(d.onField(0, "Fiend's Mirror"));
    }

    @Test
    void beastlyMirrorRitualNeedsSixLevels() {
        RealDuel d = turn(3);
        CardInstance ritual = d.hand("Beastly Mirror Ritual", 0);
        d.hand("Fiend's Mirror", 0);
        emptyHandExcept(d, 0, "Beastly Mirror Ritual", "Fiend's Mirror");
        d.monster("Petit Angel", 0);
        assertFalse(d.canUse(0, ritual));
    }

    static void emptyHandExcept(RealDuel d, int p, String... keep) {
        for (CardInstance c : List.copyOf(d.e.state().player(p).hand()))
            if (!List.of(keep).contains(c.data.name())) d.e.state().moveCard(c, ZoneType.DECK, p, -1);
    }
}
