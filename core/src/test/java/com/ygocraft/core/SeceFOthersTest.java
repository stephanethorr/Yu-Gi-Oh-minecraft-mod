package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** SECE lot F : Shaddoll, Metaphys, Jinzo et les cartes isolées. */
class SeceFOthersTest {

    /** Passe les fenêtres et répond « Attaque » aux questions de position. */
    private static void run(RealDuel d) {
        for (int i = 0; i < 40; i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else if (d.decision() instanceof PendingDecision.SelectCards q && q.promptKey().equals("ygocraft.select.position"))
                d.ok(q.player(), new Action.Select(java.util.List.of(0)));
            else return;
        }
    }

    // ---- El Shaddoll Wendigo

    @Test
    void wendigoProtectsAgainstSpecialSummonedFoesOnly() {
        RealDuel d = turn(3);
        CardInstance wendigo = d.summonedMonster("El Shaddoll Wendigo", 0);
        CardInstance mine = d.monster("Celtic Guardian", 0);
        CardInstance foe = d.grave("Blue-Eyes White Dragon", 1);
        d.endTurn();
        d.activate(1, d.hand("Monster Reborn", 1), foe);
        run(d);
        attack(d, now(d, foe), mine);
        d.windowFor(0);
        d.activate(0, wendigo, mine);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertTrue(d.lp(0) < 8000);
    }

    @Test
    void wendigoDoesNotProtectAgainstNormalSummonedFoes() {
        RealDuel d = turn(3);
        CardInstance wendigo = d.summonedMonster("El Shaddoll Wendigo", 0);
        CardInstance mine = d.monster("Celtic Guardian", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, wendigo, mine);
        d.passAll();
        d.endTurn();
        attack(d, foe, mine);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
    }

    @Test
    void wendigoRecoversAShaddollSpellFromTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance wendigo = d.summonedMonster("El Shaddoll Wendigo", 0);
        CardInstance spell = d.grave("Shaddoll Fusion", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, wendigo, spell);
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, spell));
    }

    @Test
    void wendigoNeverFusionSummonedCannotBeRevived() {
        RealDuel d = turn(3);
        CardInstance wendigo = d.grave("El Shaddoll Wendigo", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertTrue(d.offer(0, reborn).map(o -> !o.targetCandidates().contains(wendigo.uid)).orElse(true));
    }

    // ---- Nephe Shaddoll Fusion

    @Test
    void nepheChangesTheAttributeAndFusesWithTheEquippedMonster() {
        RealDuel d = turn(3);
        CardInstance beast = d.monster("Shaddoll Beast", 0);
        CardInstance wind = d.hand("Sonic Bird", 0);
        CardInstance nephe = d.hand("Nephe Shaddoll Fusion", 0);
        CardInstance wendigo = extra(d, "El Shaddoll Wendigo", 0);
        d.activate(0, nephe, beast);
        option(d, java.util.Arrays.asList(Attribute.values()).indexOf(Attribute.LIGHT));
        d.passAll();
        assertEquals(beast.uid, now(d, nephe).equippedToUid());
        d.activate(0, nephe, "fusion");
        d.passAll();
        for (CardInstance pick : new CardInstance[]{wendigo, beast, wind}) {
            var q = (PendingDecision.SelectCards) d.decision();
            d.ok(q.player(), new Action.Select(java.util.List.of(pick.uid)));
        }
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wendigo));
        assertEquals(ZoneType.GRAVEYARD, zone(d, beast));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wind));
    }

    @Test
    void nepheFusionMustUseTheEquippedMonster() {
        RealDuel d = turn(3);
        CardInstance beast = d.monster("Shaddoll Beast", 0);
        CardInstance other = d.monster("Shaddoll Hound", 0);
        d.hand("Sonic Bird", 0);
        CardInstance nephe = d.hand("Nephe Shaddoll Fusion", 0);
        extra(d, "El Shaddoll Wendigo", 0);
        d.activate(0, nephe, beast);
        option(d, java.util.Arrays.asList(Attribute.values()).indexOf(Attribute.LIGHT));
        d.passAll();
        d.activate(0, nephe, "fusion");
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        d.ok(q.player(), new Action.Select(q.candidates().subList(0, 1)));   // la Fusion
        var mats = (PendingDecision.SelectCards) d.decision();
        assertTrue(mats.candidates().contains(beast.uid));
        d.ok(0, new Action.Select(java.util.List.of(mats.candidates().stream().filter(u -> u != beast.uid).findFirst().orElseThrow())));
        var partner = (PendingDecision.SelectCards) d.decision();
        assertEquals(java.util.List.of(beast.uid), partner.candidates(), "l'autre Matériel est forcément le monstre équipé");
    }

    @Test
    void nepheIsNotOfferedWithoutAShaddoll() {
        RealDuel d = turn(3);
        d.monster("Celtic Guardian", 0);
        CardInstance nephe = d.hand("Nephe Shaddoll Fusion", 0);
        assertFalse(d.canUse(0, nephe));
    }

    // ---- Metaphys Horus

    private static CardInstance horus(RealDuel d, String tuner, String other) {
        CardInstance h = extra(d, "Metaphys Horus", 0);
        CardInstance t = d.monster(tuner, 0), o = d.monster(other, 0);
        d.synchro(0, h, t, o);
        return h;
    }

    @Test
    void horusWithNormalPendulumMaterialOffersImmunityAndControl() {
        RealDuel d = turn(3);
        CardInstance foe = d.monster("Celtic Guardian", 1);
        CardInstance h = horus(d, "Effect Veiler", "Qliphort Monolith");
        for (int i = 0; i < 3 && d.decision() instanceof PendingDecision.PlaceTrigger t; i++) {
            d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), java.util.List.of()));
        }
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(1, q.player(), "l'adversaire choisit");
        d.ok(1, new Action.Select(java.util.List.of(foe.uid)));
        d.settle();
        assertEquals(0, now(d, foe).controller());
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT)).accepted(), "ne peut pas attaquer ce tour");
        d.ok(0, new Action.NextPhase());
        d.settle();
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, h), "insensible aux autres cartes ce tour");
    }

    @Test
    void horusWithEffectMaterialNegatesAFaceUpCard() {
        RealDuel d = turn(3);
        CardInstance knight = d.monster("Command Knight", 1);
        CardInstance h = horus(d, "Effect Veiler", "Cyber Dragon");
        fire(d, h, knight);
        d.passAll();
        assertEquals(1200, d.atk(knight), "le bonus de Command Knight est annulé");
    }

    @Test
    void horusNegatesAFaceUpSpell() {
        RealDuel d = turn(3);
        CardInstance axe = d.monster("Celtic Guardian", 0);
        CardInstance equip = d.equip("Axe of Despair", 0, axe);
        CardInstance h = horus(d, "Effect Veiler", "Cyber Dragon");
        fire(d, h, equip);
        d.passAll();
        assertEquals(1400, d.atk(axe), "bonus de la Magie annulé");
    }

    // ---- Jinzo - Jector

    @Test
    void jectorSearchesRevealsAndSummonsOneJinzoPerTrap() {
        RealDuel d = turn(3);
        CardInstance jector = d.monster("Jinzo - Jector", 0);
        CardInstance j1 = d.deck("Jinzo - Returner", 0);
        CardInstance inHand = d.hand("Jinzo - Returner", 0);
        CardInstance trap = d.setCard("Mirror Force", 1), spell = d.setCard("Dark Hole", 1);
        d.activate(0, jector);
        d.passAll();
        d.choose(j1);
        d.choose(inHand);
        run(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, jector));
        assertEquals(ZoneType.HAND, zone(d, j1));
        assertEquals(1, d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().startsWith("Jinzo")).size());
    }

    @Test
    void jectorNameIsJinzoAndItIsNeverItsOwnSearch() {
        RealDuel d = turn(3);
        CardInstance jector = d.monster("Jinzo - Jector", 0);
        assertEquals("Jinzo", com.ygocraft.engine.effect.Filters.nameOf(now(d, jector)));
        d.deck("Jinzo - Jector", 0);
        d.assertNeverOffered(0, jector);
    }

    @Test
    void thunderKingBlocksJectorAndObserverSearches() {
        RealDuel d = turn(3);
        d.monster("Thunder King Rai-Oh", 1);
        CardInstance jector = d.monster("Jinzo - Jector", 0);
        d.deck("Jinzo", 0);
        assertFalse(d.canUse(0, jector));
    }

    // ---- Swordsman of Revealing Light

    @Test
    void swordsmanAppearsOnDirectAttackAndKillsAWeakerAttacker() {
        RealDuel d = turn(3);
        CardInstance sword = d.hand("Swordsman of Revealing Light", 0);
        CardInstance foe = d.monster("Celtic Guardian", 1);
        d.endTurn();
        attack(d, foe, null);
        fire(d, sword);
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sword));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void swordsmanDoesNotDestroyAStrongerAttacker() {
        RealDuel d = turn(3);
        CardInstance sword = d.hand("Swordsman of Revealing Light", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.endTurn();
        attack(d, foe, null);
        fire(d, sword);
        run(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
    }

    @Test
    void xyzSummonedWithSwordsmanSurvivesOneBattlePerTurn() {
        RealDuel d = turn(3);
        CardInstance sword = d.monster("Swordsman of Revealing Light", 0), other = d.monster("Swordsman of Revealing Light", 0);
        CardInstance rank8 = extra(d, "Divine Dragon Knight Felgrand", 0);
        procedure(d, 0, rank8, sword, other);
        d.settle();
        d.endTurn();
        CardInstance strong = d.monster("Blue-Eyes Ultimate Dragon", 1);
        attack(d, strong, rank8);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rank8));
    }

    // ---- Frontline Observer

    @Test
    void observerSearchesAtTheEndPhaseThenOnTheNextOwnTurn() {
        RealDuel d = turn(3);
        CardInstance obs = d.hand("Frontline Observer", 0);
        CardInstance pend = d.deck("Qliphort Scout", 0), earth = d.deck("Celtic Guardian", 0);
        normal(d, 0, obs);
        d.settle();
        d.ok(0, new Action.NextPhase());
        fire(d, obs);
        d.passThenPick(pend);
        assertEquals(ZoneType.HAND, zone(d, pend));
        d.endTurn();
        d.advanceTo(5, Phase.MAIN1);
        d.ok(0, new Action.NextPhase());
        fire(d, obs);
        d.passThenPick(earth);
        assertEquals(ZoneType.GRAVEYARD, zone(d, obs));
        assertEquals(ZoneType.HAND, zone(d, earth));
    }

    @Test
    void observerSpecialSummonedGetsNothing() {
        RealDuel d = turn(3);
        CardInstance dead = d.grave("Frontline Observer", 0);
        d.deck("Qliphort Scout", 0);
        d.activate(0, d.hand("Monster Reborn", 0), dead);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.assertNeverOffered(0, now(d, dead));
    }

    // ---- Santa Claws

    @Test
    void santaClawsGoesToTheOpponentWhoDrawsAtTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance santa = d.hand("Santa Claws", 0);
        CardInstance victim = d.monster("Blue-Eyes White Dragon", 1);
        procedure(d, 0, santa, victim);
        d.settle();
        assertEquals(1, now(d, santa).controller());
        assertEquals(ZoneType.GRAVEYARD, zone(d, victim));
        int hand = d.handSize(1);
        d.ok(0, new Action.NextPhase());
        fire(d, santa);
        d.passAll();
        int drawnAtTurnStart = d.e.state().turnNumber() > 3 ? 1 : 0;
        assertEquals(hand + 1 + drawnAtTurnStart, d.handSize(1));
    }

    @Test
    void santaClawsRevivedByAnotherEffectGivesNothing() {
        RealDuel d = turn(3);
        CardInstance santa = d.grave("Santa Claws", 1);
        d.activate(0, d.hand("Monster Reborn", 0), santa);
        run(d);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.assertNeverOffered(0, now(d, santa));
    }

    @Test
    void santaClawsCanBeTributeSummonedNormally() {
        RealDuel d = turn(3);
        CardInstance santa = d.hand("Santa Claws", 0);
        normal(d, 0, santa, d.monster("Celtic Guardian", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, santa));
        d.ok(0, new Action.NextPhase());
        d.assertNeverOffered(0, santa);
    }

    // ---- Extra Net

    @Test
    void extraNetLetsTheOpponentOfTheSummonerDraw() {
        RealDuel d = turn(3);
        field(d, "Extra Net", 1);
        CardInstance xyz = extra(d, "Sky Cavalry Centaurea", 0);
        CardInstance a = d.monster("Turu-Purun", 0), b = d.monster("Ojama Yellow", 0);
        int hand = d.handSize(1);
        procedure(d, 0, xyz, a, b);
        var q = untilQuestion(d);
        assertEquals(1, q.player());
        d.ok(1, new Action.Select(java.util.List.of(0)));
        d.settle();
        assertEquals(hand + 1, d.handSize(1));
    }

    @Test
    void extraNetIgnoresSummonsFromElsewhere() {
        RealDuel d = turn(3);
        field(d, "Extra Net", 1);
        CardInstance dead = d.grave("Celtic Guardian", 0);
        int hand = d.handSize(1);
        d.activate(0, d.hand("Monster Reborn", 0), dead);
        d.settle();
        assertEquals(hand, d.handSize(1));
    }
}
