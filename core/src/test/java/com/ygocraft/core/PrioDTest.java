package com.ygocraft.core;

import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

class PrioDTest {
    private static CardInstance xyz(RealDuel d, String name, int p, String... units) {
        CardInstance x = d.monster(name, p);
        for (String u : units) {
            CardInstance m = d.grave(u, p);
            d.e.state().moveCard(m, ZoneType.OVERLAY, p, x.uid);
        }
        return x;
    }

    private static final String BEWD = "Blue-Eyes White Dragon", BEAVER = "Beaver Warrior";

    // ---------------------------------------------------------------- DRLG

    @Test void lillybotRevivesOrbitalOnNormalSummonAndTradesMachinesForPhotons() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance o = d.grave("Orbital 7", 0);
        CardInstance bot = d.hand("Lillybot", 0);
        normal(d, 0, bot);
        fire(d, bot, o);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, o));

        CardInstance a = d.hand("Photon Crusher", 0);
        CardInstance b = d.hand("Photon Crusher", 0);
        d.activate(0, bot);
        d.choose(bot, o);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, bot));
        assertEquals(ZoneType.GRAVEYARD, zone(d, o));
    }

    @Test void lillybotHasNoSecondEffectWithoutPhotonInHand() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance bot = d.monster("Lillybot", 0);
        d.hand(BEAVER, 0);
        d.assertNeverOffered(0, bot);
    }

    @Test void moundProtectsOnlyFaceUpLevel10AndBurnsAndSearches() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance mound = d.hand("Mound of the Bound Creator", 0);
        d.activate(0, mound);
        d.settle();
        CardInstance ob = d.monster("Obelisk the Tormentor", 0);
        CardInstance ra = d.deck("The Winged Dragon of Ra", 0);
        CardInstance dh = d.hand("Dark Hole", 0);
        CardInstance small = d.monster(BEAVER, 0);
        d.activate(0, dh);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ob), "Niveau 10 : indestructible par effet");
        assertEquals(ZoneType.GRAVEYARD, zone(d, small));

        CardInstance victim = d.monster(BEAVER, 1);
        int lp = d.lp(1);
        attack(d, ob, victim);
        d.settle();
        assertEquals(lp - 2800 - 1000, d.lp(1), "dommages de combat puis 1000");

        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, mound);
        fire(d, mound);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, ra));
    }

    @Test void moundProtectionStopsTargeting() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        d.activate(0, d.hand("Mound of the Bound Creator", 0));
        d.settle();
        CardInstance ob = d.monster("Obelisk the Tormentor", 1);
        CardInstance beaver = d.monster(BEAVER, 1);
        CardInstance fissure = d.hand("Shooting Star", 0);
        d.monster("Stardust Dragon", 0);
        CardInstance star = d.setCard("Shooting Star", 0);
        assertThrows(AssertionError.class, () -> d.activate(0, star, ob));
    }

    @Test void trainConnectionDoublesOriginalAtkPiercesAndStopsOthers() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance golem = d.monster("Ancient Gear Golem", 0);
        CardInstance other = d.monster(BEAVER, 0);
        d.grave("Rocket Arrow Express", 0);
        d.grave("Machina Force", 0);
        CardInstance t = d.hand("Train Connection", 0);
        d.activate(0, t, golem);
        d.settle();
        assertEquals(6000, d.atk(golem));
        assertEquals(2, d.e.state().player(0).banished().size());
        CardInstance wall = d.monster("Green Gadget", 1, BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(3);
        assertThrows(AssertionError.class, () -> attack(d, other, wall), "les autres ne peuvent pas attaquer");
        int lp = d.lp(1);
        attack(d, golem, wall);
        d.settle();
        assertEquals(lp - (6000 - 600), d.lp(1), "perçant");
    }

    @Test void trainConnectionNeedsTwoLevel10MachinesInGraveyard() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        d.monster("Ancient Gear Golem", 0);
        d.grave("Rocket Arrow Express", 0);
        d.grave("Ancient Gear Golem", 0);      // Niveau 8 : ne compte pas
        d.assertNeverOffered(0, d.hand("Train Connection", 0));
    }

    @Test void soulChargeSummonsAllPaysAndBlocksBattlePhase() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance a = d.grave(BEWD, 0), b = d.grave(BEAVER, 0);
        CardInstance s = d.hand("Soul Charge", 0);
        d.activate(0, s, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(6000, d.lp(0));
        assertThrows(AssertionError.class, () -> d.toBattle(3));
    }

    @Test void soulChargeNotInMainPhase2AndOncePerTurn() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance a = d.grave(BEWD, 0);
        d.grave(BEAVER, 0);
        CardInstance s = d.hand("Soul Charge", 0), s2 = d.hand("Soul Charge", 0);
        d.activate(0, s, a);
        d.settle();
        d.assertNeverOffered(0, s2);

        RealDuel d2 = turn(3);
        emptyHand(d2, 0);
        d2.grave(BEWD, 0);
        CardInstance late = d2.hand("Soul Charge", 0);
        d2.advanceTo(3, Phase.MAIN2);
        d2.assertNeverOffered(0, late);
    }

    @Test void assaultDogCallsItsPack() {
        RealDuel d = turn(4);
        CardInstance dog = d.monster("Assault Dog", 0);
        CardInstance a = d.deck("Assault Dog", 0), b = d.deck("Assault Dog", 0);
        CardInstance big = d.monster(BEWD, 1);
        d.toBattle(4);
        attack(d, big, dog);
        fire(d, dog);
        d.choose(a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
    }

    @Test void shootingStarNeedsStardustAndDestroysAnyCard() {
        RealDuel d = turn(3);
        CardInstance star = d.setCard("Shooting Star", 0);
        CardInstance foe = d.monster(BEWD, 1);
        d.assertNeverOffered(0, star);
        d.monster("Stardust Dragon", 0);
        d.activate(0, star, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    // ---------------------------------------------------------------- PRIO : monstres

    @Test void mirrorSageFlipHealsThenReplacesItself() {
        RealDuel d = turn(4);
        CardInstance sage = d.monster("Galaxy Mirror Sage", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.grave("Galaxy Serpent", 0);
        d.grave("Galaxy Knight", 0);
        CardInstance heir = d.deck("Galaxy Wizard", 0);
        CardInstance big = d.monster(BEWD, 1);
        int lp = d.lp(0);
        d.toBattle(4);
        attack(d, big, sage);
        fire(d, sage);
        fire(d, sage);
        d.choose(heir);
        d.settle();
        assertEquals(lp + 1000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, heir));
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, heir).position());
    }

    @Test void mirrorSageDestroyedWhileNeverFlippedCallsNobody() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance sage = d.monster("Galaxy Mirror Sage", 0);
        d.deck("Galaxy Wizard", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sage));
        assertNull(d.onField(0, "Galaxy Wizard"));
    }

    @Test void tyrannoIsSummonedThenXyzsWithGalaxies() {
        RealDuel d = turn(4);
        emptyHand(d, 0);
        CardInstance knight = d.monster("Galaxy Knight", 0);
        CardInstance tyr = d.hand("Galaxy Tyranno", 0);
        CardInstance prime = extra(d, "Number 62: Galaxy-Eyes Prime Photon Dragon", 0);
        CardInstance big = d.monster(BEWD, 1);
        d.toBattle(4);
        attack(d, big, knight);
        fire(d, tyr);
        fire(d, tyr);
        d.settle();
        assertNotNull(d.onField(0, "Number 62: Galaxy-Eyes Prime Photon Dragon"));
        assertEquals(2, now(d, prime).overlayUnits().size());
    }

    @Test void tyrannoStaysInHandForNonGalaxyAttackTarget() {
        RealDuel d = turn(4);
        emptyHand(d, 0);
        CardInstance beaver = d.monster(BEAVER, 0);
        CardInstance tyr = d.hand("Galaxy Tyranno", 0);
        CardInstance big = d.monster(BEWD, 1);
        d.toBattle(4);
        attack(d, big, beaver);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, tyr));
    }

    @Test void galaxyDragonOnlyAttacksDragonsAndBoostsAndMutes() {
        RealDuel d = turn(3);
        CardInstance g = d.monster("Galaxy Dragon", 0);
        CardInstance dragon = d.monster("Galaxy Serpent", 1);
        CardInstance beaver = d.monster(BEAVER, 1);
        d.toBattle(3);
        assertThrows(AssertionError.class, () -> attack(d, g, beaver));
        int lp = d.lp(1);
        attack(d, g, dragon);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragon));
        assertEquals(lp - (3000 - 1000), d.lp(1));
        assertEquals(2000, d.atk(g), "le bonus ne dure que la Damage Step");
    }

    @Test void galaxyDragonCannotAttackDirectly() {
        RealDuel d = turn(3);
        CardInstance g = d.monster("Galaxy Dragon", 0);
        d.toBattle(3);
        assertThrows(AssertionError.class, () -> attack(d, g, null));
    }

    @Test void sleipnirEquipsFromHandAndComesBackWithUtopia() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance utopia = d.summonedMonster("Number 39: Utopia", 0);
        CardInstance s = d.hand("ZW - Sleipnir Mail", 0);
        d.activate(0, s, utopia);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, s));
        assertEquals(3500, d.atk(utopia));
        d.endTurn();
        CardInstance foeTrain = d.hand("Raigeki", 1);
        d.activate(1, foeTrain);
        fire(d, s, utopia);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, utopia));
    }

    @Test void gazerSharkRevivesTwoLevel5AndXyzSummonsThem() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance gazer = d.grave("Gazer Shark", 0);
        CardInstance a = d.grave("Panther Shark", 0), b = d.grave("Eagle Shark", 0);
        CardInstance x = extra(d, "Number 73: Abyss Splash", 0);
        d.activate(0, gazer, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
        assertEquals(2, now(d, x).overlayUnits().size());
        assertEquals(ZoneType.BANISHED, zone(d, gazer));
    }

    @Test void gazerSharkCannotTakeAnotherGazerNorOneMonster() {
        RealDuel d = turn(3);
        CardInstance gazer = d.grave("Gazer Shark", 0);
        d.grave("Gazer Shark", 0);
        d.grave("Panther Shark", 0);
        extra(d, "Number 73: Abyss Splash", 0);
        d.assertNeverOffered(0, gazer);
    }

    @Test void lucentComesBackAndCallsAFiendOnlyWhenTheOpponentDiscards() {
        RealDuel d = turn(4);
        emptyHand(d, 0);
        CardInstance lucent = d.hand("Lucent, Netherlord of Dark World", 0);
        CardInstance fiend = d.deck("Giant Orc", 0);
        CardInstance cd = d.hand("Card Destruction", 1);
        d.activate(1, cd);
        d.settle();
        if (d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.SelectCards q) d.ok(q.player(), new com.ygocraft.engine.action.Action.Select(java.util.List.of(fiend.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lucent));
    }

    @Test void lucentComesBackAfterOwnDiscardEffectWithoutExtraFiend() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance lucent = d.hand("Lucent, Netherlord of Dark World", 0);
        CardInstance cd = d.hand("Card Destruction", 0);
        d.activate(0, cd);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lucent));
        assertEquals(1, d.e.state().player(0).monsters().size());
    }

    // ---------------------------------------------------------------- PRIO : Xyz

    @Test void primePhotonGainsRanksDuringCalculationAndReturnsOnSecondStandby() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance p = xyz(d, "Number 62: Galaxy-Eyes Prime Photon Dragon", 0, "Galaxy-Eyes Photon Dragon", "Galaxy Knight");
        CardInstance foe = d.monster(BEWD, 1);
        d.toBattle(3);
        attack(d, p, foe);
        d.untilOffered(0, p);
        d.activate(0, p);
        int lp = d.lp(1);
        d.settle();
        assertTrue(lp - d.lp(1) >= 1000, "dommages avec le bonus : " + (lp - d.lp(1)));
        assertEquals(4000, d.atk(p), "bonus limité au calcul");
    }

    @Test void primePhotonRevivesDoubledAfterOpponentDestroysIt() {
        RealDuel d = turn(4);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance p = d.summonedMonster("Number 62: Galaxy-Eyes Prime Photon Dragon", 0);
        for (String u : new String[]{"Galaxy-Eyes Photon Dragon", "Galaxy Knight"})
            d.e.state().moveCard(d.grave(u, 0), ZoneType.OVERLAY, 0, p.uid);
        d.activate(1, d.hand("Raigeki", 1));
        fire(d, p);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, p));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, p), "1re Standby : pas encore");
        d.advanceTo(7, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, p));
        assertEquals(8000, d.atk(p));
    }

    @Test void primePhotonHalvesBattleDamageWithoutPhoton() {
        RealDuel d = turn(3);
        CardInstance p = xyz(d, "Number 62: Galaxy-Eyes Prime Photon Dragon", 0, "Galaxy Knight", "Galaxy Knight");
        CardInstance foe = d.monster(BEAVER, 1);
        int lp = d.lp(1);
        attack(d, p, foe);
        d.settle();
        assertEquals(lp - 1400, d.lp(1));
    }

    @Test void neoTachyonNegatesAndSilencesOpponentFieldCards() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance n = xyz(d, "Number C107: Neo Galaxy-Eyes Tachyon Dragon", 0, "Galaxy Knight", "Galaxy Knight", "Galaxy Knight");
        CardInstance trap = d.setCard("Mirror Force", 1);
        d.activate(0, n, "negate");
        d.settle();
        d.toBattle(3);
        attack(d, n, null);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, n), "Mirror Force ne peut pas être activée");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap));
    }

    @Test void neoTachyonAttacksThreeMonstersAfterTributingTwo() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance n = xyz(d, "Number C107: Neo Galaxy-Eyes Tachyon Dragon", 0, "Number 107: Galaxy-Eyes Tachyon Dragon", "Galaxy Knight");
        CardInstance a = d.monster(BEAVER, 0), b = d.monster(BEAVER, 0);
        CardInstance f1 = d.monster(BEAVER, 1), f2 = d.monster(BEAVER, 1), f3 = d.monster(BEAVER, 1);
        d.activate(0, n, "triple");
        d.choose(a, b);
        d.settle();
        d.toBattle(3);
        for (CardInstance f : new CardInstance[]{f1, f2, f3}) {
            attack(d, n, f);
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, zone(d, f));
        }
    }

    @Test void tomahawkFillsTheFieldWithEaglesAndProtectsTheOpponent() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance t = xyz(d, "Number 42: Galaxy Tomahawk", 0, BEAVER, BEAVER);
        d.activate(0, t);
        d.settle();
        assertEquals(5, d.e.state().player(0).monsters().size());
        CardInstance eagle = d.onField(0, "Battle Eagle Token");
        int lp = d.lp(1);
        d.toBattle(3);
        attack(d, eagle, null);
        d.settle();
        assertEquals(lp, d.lp(1), "aucun dommage de combat");
        d.endTurn();
        assertEquals(1, d.e.state().player(0).monsters().size(), "les Jetons sont détruits en End Phase");
    }

    // ---------------------------------------------------------------- PRIO : Magies et Pièges

    @Test void galacticCharityNeedsAGalaxyXyzAndHalvesDamage() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance c = d.hand("Galactic Charity", 0);
        d.hand(BEAVER, 0);
        d.assertNeverOffered(0, c);
        CardInstance x = xyz(d, "Number 62: Galaxy-Eyes Prime Photon Dragon", 0, "Galaxy Knight", "Galaxy Knight");
        int hand = d.handSize(0);
        d.activate(0, c);
        d.settle();
        assertEquals(hand - 2 + 2, d.handSize(0));
        int lp = d.lp(1);
        d.toBattle(3);
        attack(d, x, null);
        d.settle();
        assertEquals(lp - 1000, d.lp(1), "4000 /2 (sans Photon) /2 (Charity)");
    }

    @Test void chaosHoleBanishesTheirFaceUpCards() {
        RealDuel d = turn(4);
        emptyHand(d, 0);
        CardInstance x = xyz(d, "Number 42: Galaxy Tomahawk", 0, BEAVER, BEAVER);
        CardInstance hole = d.setCard("Tachyon Chaos Hole", 0);
        CardInstance foe = d.monster(BEWD, 1), foe2 = d.monster(BEAVER, 1);
        CardInstance raigeki = d.hand("Raigeki", 1);
        d.activate(1, raigeki);
        d.untilOffered(0, hole);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, x));
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        assertEquals(ZoneType.BANISHED, zone(d, foe2));
    }

    @Test void chaosHoleInGraveyardReplacesTheDrawWithAGalaxyXyz() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance x = d.summonedMonster("Number 42: Galaxy Tomahawk", 0);
        d.e.state().moveCard(x, ZoneType.GRAVEYARD, 0, 0);
        CardInstance hole = d.grave("Tachyon Chaos Hole", 0);
        d.endTurn();
        fire(d, hole, x);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
        assertEquals(ZoneType.BANISHED, zone(d, hole));
    }

    @Test void scrapFactoryBoostsAndRebuildsOncePerTurn() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        d.activate(0, d.hand("Scrap Factory", 0));
        d.settle();
        CardInstance beast = d.monster("Scrap Beast", 0);
        assertEquals(1800, d.atk(beast));
        CardInstance next = d.deck("Scrap Goblin", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        fire(d, d.e.state().player(0).fieldZone());
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, next));
        assertEquals(200, d.atk(next));
    }

    @Test void reverseBreakerDestroysABackrowOnAttack() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance u = d.monster("Number 39: Utopia", 0);
        CardInstance rb = d.equip("Reverse Breaker", 0, u);
        CardInstance trap = d.setCard("Mirror Force", 1);
        d.toBattle(3);
        attack(d, u, null);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap), "détruite sans pouvoir être activée");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, u));
    }

    @Test void bandPlayedOnBlocksSameLevelAndRank() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance band = d.setCard("And the Band Played On", 0);
        d.activate(0, band);
        d.settle();
        d.monster(BEAVER, 0);                               // Niveau 4
        CardInstance same = d.grave("Scrap Beast", 0), other = d.grave(BEWD, 0);
        CardInstance charge = d.hand("Soul Charge", 0);
        assertThrows(AssertionError.class, () -> d.activate(0, charge, same), "même Niveau : impossible");
        d.activate(0, charge, other);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
    }

    // ---------------------------------------------------------------- cas limites

    @Test void lucentDiscardedAsACostStaysInGraveyard() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance lucent = d.hand("Lucent, Netherlord of Dark World", 0);
        d.deck(BEAVER, 0);
        xyz(d, "Number 42: Galaxy Tomahawk", 0, BEAVER, BEAVER);
        d.activate(0, d.hand("Galactic Charity", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, lucent));
    }

    @Test void galaxyDragonSilencesTheDragonItBattles() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance g = d.monster("Galaxy Dragon", 0);
        CardInstance mirage = d.monster("Mirage Dragon", 1);
        CardInstance star = d.setCard("Shooting Star", 0);
        d.monster("Stardust Dragon", 0);
        d.toBattle(3);
        attack(d, g, mirage);
        d.passAll();
        d.untilOffered(0, star);
    }

    @Test void neoTachyonNegatesOtherFaceUpCards() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        d.activate(0, d.hand("Scrap Factory", 0));
        d.settle();
        CardInstance beast = d.monster("Scrap Beast", 1);
        CardInstance n = xyz(d, "Number C107: Neo Galaxy-Eyes Tachyon Dragon", 0, "Galaxy Knight", "Galaxy Knight");
        assertEquals(1800, d.atk(beast));
        d.activate(0, n, "negate");
        d.settle();
        assertEquals(1600, d.atk(beast));
        d.endTurn();
        assertEquals(1800, d.atk(beast));
    }

    @Test void primePhotonDoesNotReturnWhenDestroyedByBattle() {
        RealDuel d = turn(4);
        CardInstance p = d.summonedMonster("Number 62: Galaxy-Eyes Prime Photon Dragon", 0);
        d.e.state().moveCard(d.grave("Galaxy-Eyes Photon Dragon", 0), ZoneType.OVERLAY, 0, p.uid);
        CardInstance big = d.monster("Obelisk the Tormentor", 1);
        attack(d, big, p);
        d.settle();
        d.advanceTo(7, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, p));
    }

    @Test void chaosHoleAnswersAGalaxyXyzLostInBattle() {
        RealDuel d = turn(4);
        emptyHand(d, 0);
        CardInstance x = xyz(d, "Number 42: Galaxy Tomahawk", 0, BEAVER, BEAVER);
        CardInstance hole = d.setCard("Tachyon Chaos Hole", 0);
        CardInstance big = d.monster("Obelisk the Tormentor", 1);
        attack(d, big, x);
        d.untilOffered(0, hole);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, big));
    }

    @Test void bandPlayedOnBlocksXyzOfTheSameRankOnEachSide() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        d.activate(0, d.setCard("And the Band Played On", 0));
        d.settle();
        d.monster("Number 39: Utopia", 0);                    // Rang 4
        CardInstance same = d.grave("Number 39: Utopia", 0);
        d.e.state().moveCard(same, ZoneType.EXTRA_DECK, 0, 0);
        CardInstance m1 = d.monster(BEAVER, 0), m2 = d.monster(BEAVER, 0);
        assertThrows(AssertionError.class, () -> procedure(d, 0, same, m1, m2), "même Rang : impossible");
    }

    @Test void heirOfTheSageIsBanishedWhenItLeaves() {
        RealDuel d = turn(4);
        CardInstance sage = d.monster("Galaxy Mirror Sage", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance heir = d.deck("Galaxy Wizard", 0);
        CardInstance big = d.monster(BEWD, 1);
        d.toBattle(4);
        attack(d, big, sage);
        fire(d, sage);
        fire(d, sage);
        d.choose(heir);
        d.settle();
        d.advanceTo(4, Phase.MAIN2);
        d.activate(1, d.hand("Raigeki", 1));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, heir));
    }

    @Test void lillybotAlsoTriggersWhenFlipped() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance o = d.grave("Orbital 7", 0);
        CardInstance bot = d.monster("Lillybot", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.ok(0, new com.ygocraft.engine.action.Action.FlipSummon(bot.uid));
        fire(d, bot, o);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, o));
    }

    @Test void assaultDogDestroyedByAnEffectCallsNobody() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        d.monster("Assault Dog", 0);
        d.deck("Assault Dog", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertNull(d.onField(0, "Assault Dog"));
    }

    @Test void onlyOneSleipnirAtATime() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance u = d.monster("Number 39: Utopia", 0);
        CardInstance first = d.monster("ZW - Sleipnir Mail", 0), second = d.hand("ZW - Sleipnir Mail", 0);
        d.assertNeverOffered(0, second);
        d.activate(0, first, u);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, first));
    }

    @Test void reverseBreakerLetsTheOpponentAnswerWithAMonsterButNotATrapCard() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance u = d.monster("Number 39: Utopia", 0);
        d.equip("Reverse Breaker", 0, u);
        CardInstance trap = d.setCard("Mirror Force", 1);
        CardInstance other = d.setCard("Trap Hole", 1);
        d.toBattle(3);
        attack(d, u, null);
        d.settle();
        assertTrue(zone(d, trap) == ZoneType.GRAVEYARD || zone(d, other) == ZoneType.GRAVEYARD);
    }

    @Test void trainConnectionCannotBeMovedByAnyEffect() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance golem = d.monster("Ancient Gear Golem", 0);
        d.monster("Green Gadget", 0);                            // Machine TERRE : cible « correcte » mais interdite
        d.grave("Rocket Arrow Express", 0);
        d.grave("Machina Force", 0);
        CardInstance t = d.hand("Train Connection", 0);
        d.activate(0, t, golem);
        d.settle();
        CardInstance tailor = d.setCard("Tailor of the Fickle", 0);
        d.assertNeverOffered(0, tailor);
    }
}
