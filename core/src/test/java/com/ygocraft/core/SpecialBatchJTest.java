package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Produits spéciaux, lot J (été 2004) : Exclusive Pack, World Championship 2004, Movie Pack, Collectible Tins 2004. */
class SpecialBatchJTest {
    private static void emptyHand(RealDuel d, int p) {
        for (CardInstance c : List.copyOf(d.e.state().player(p).hand())) d.e.state().moveCard(c, ZoneType.BANISHED, p, -1);
    }

    private static void attack(RealDuel d, int p, CardInstance a, CardInstance t) {
        d.ok(p, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid));
    }

    private static boolean summon(RealDuel d, CardInstance c, CardInstance... tributes) {
        return d.submit(0, new Action.NormalSummon(c.uid, Arrays.stream(tributes).map(t -> t.uid).toList())).accepted();
    }

    private static boolean procedure(RealDuel d, CardInstance c, CardInstance... mats) {
        boolean ok = d.submit(0, new Action.ProcedureSummon(c.uid, Arrays.stream(mats).map(t -> t.uid).toList(), Action.ANY_ZONE)).accepted();
        if (ok) d.settle();
        return ok;
    }

    private static boolean marked(RealDuel d, int viewer, CardInstance c, String key) {
        return d.e.viewFor(viewer).markersOf(c.uid).stream().anyMatch(m -> m.key().equals(key));
    }

    private static CardInstance faceUpTrap(RealDuel d, String name, int p) {
        CardInstance c = d.setCard(name, p);
        c.setFaceUp(true);
        return c;
    }

    private static CardInstance now(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }

    // ------------------------------------------------------------------ EP1

    @Test
    void sphinxCosts500WithThePyramidAndRestsThisTurn() {
        RealDuel d = SpecialBatchATest.main();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance andro = d.hand("Andro Sphinx", 0);
        assertFalse(procedure(d, andro), "sans Pyramid of Light");
        faceUpTrap(d, "Pyramid of Light", 1);                        // « on the field » : aussi chez l'adversaire
        int before = d.lp(0);
        assertTrue(procedure(d, andro));
        assertEquals(before - 500, d.lp(0));
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(andro.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void sphinxesBurnHalfTheStatOfADefenseVictim() {
        for (String name : List.of("Andro Sphinx", "Sphinx Teleia")) {
            RealDuel d = new RealDuel();
            d.toBattle(3);
            CardInstance sphinx = d.monster(name, 0), foe = d.monster("Command Knight", 1, BattlePosition.FACE_UP_DEFENSE);   // 1200 / 1900
            int before = d.lp(1);
            attack(d, 0, sphinx, foe);
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, now(d, foe).zone());
            assertEquals(before - (name.startsWith("Andro") ? 600 : 950), d.lp(1), name);
        }
        RealDuel d = new RealDuel();
        d.toBattle(3);
        CardInstance andro = d.monster("Andro Sphinx", 0), foe = d.monster("Beaver Warrior", 1);
        int before = d.lp(1);
        attack(d, 0, andro, foe);
        d.settle();
        assertEquals(before - 1800, d.lp(1), "victime en Attaque : seulement les dommages de combat");
    }

    @Test
    void pyramidLeavingBanishesBothSphinxesAndTheinenRisesFromTheDeck() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance pyramid = faceUpTrap(d, "Pyramid of Light", 0);
        CardInstance andro = d.monster("Andro Sphinx", 0), teleia = d.monster("Sphinx Teleia", 0), theirs = d.monster("Andro Sphinx", 1);
        CardInstance theinen = d.deck("Theinen the Great Sphinx", 0);
        int before = d.lp(0);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), pyramid);
        PgdBatchDTest.fire(d, theinen, "rise");
        d.passAll();
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.SelectCards; i++) d.settleOneForTest();
        assertEquals(ZoneType.BANISHED, now(d, andro).zone());
        assertEquals(ZoneType.BANISHED, now(d, teleia).zone());
        assertEquals(ZoneType.MONSTER_ZONE, now(d, theirs).zone(), "« on your side of the field »");
        assertEquals(ZoneType.MONSTER_ZONE, now(d, theinen).zone());
        PgdBatchDTest.fire(d, theinen, "might");
        d.passAll();
        assertEquals(6500, d.atk(theinen));
        assertEquals(before - 1000, d.lp(0));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(3500, d.atk(theinen));
    }

    @Test
    void oneSphinxAloneDoesNotWakeTheinen() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance pyramid = faceUpTrap(d, "Pyramid of Light", 0), andro = d.monster("Andro Sphinx", 0), theinen = d.hand("Theinen the Great Sphinx", 0);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), pyramid);
        d.settle();
        assertEquals(ZoneType.BANISHED, now(d, andro).zone());
        assertEquals(ZoneType.HAND, now(d, theinen).zone());
        assertFalse(summon(d, theinen));
    }

    @Test
    void familiarKnightLetsEachPlayerSummonALevelFour() {
        RealDuel d = new RealDuel();
        d.toBattle(3);
        CardInstance knight = d.monster("Familiar Knight", 0), foe = d.monster("Andro Sphinx", 1);
        CardInstance mine = d.hand("Blade Knight", 0), theirs = d.hand("Command Knight", 1);
        attack(d, 0, knight, foe);
        for (int i = 0; i < 40 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            if (d.decision() instanceof PendingDecision.SelectCards s && s.candidates().contains(mine.uid)) d.ok(0, new Action.Select(List.of(mine.uid)));
            else if (d.decision() instanceof PendingDecision.SelectCards s && s.candidates().contains(theirs.uid)) {
                assertEquals(1, s.player(), "chacun choisit dans sa main");
                d.ok(1, new Action.Select(List.of(theirs.uid)));
            } else if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(s.candidates().subList(0, 1)));
            else d.settleOneForTest();
        }
        assertEquals(ZoneType.MONSTER_ZONE, now(d, mine).zone());
        assertEquals(ZoneType.MONSTER_ZONE, now(d, theirs).zone());
        assertEquals(1, now(d, theirs).controller());
    }

    @Test
    void infernoTempestNeeds3000BattleDamage() {
        RealDuel d = new RealDuel();
        d.toBattle(2);
        CardInstance big = d.monster("Andro Sphinx", 1), tempest = d.setCard("Inferno Tempest", 0), grave = d.grave("Kuriboh", 1);
        assertFalse(d.canUse(0, tempest));
        attack(d, 1, big, null);
        d.untilOffered(0, tempest);
        d.activate(0, tempest);
        d.settle();
        for (int p = 0; p < 2; p++) assertTrue(d.where(p, ZoneType.DECK, c -> c.data.isMonster()).isEmpty());
        assertEquals(ZoneType.BANISHED, now(d, grave).zone());
        assertEquals(ZoneType.MONSTER_ZONE, now(d, big).zone());
    }

    @Test
    void petenCallsTheNextPeten() {
        RealDuel d = new RealDuel();
        d.toBattle(3);
        CardInstance first = d.monster("Peten the Dark Clown", 0), next = d.deck("Peten the Dark Clown", 0), foe = d.monster("Andro Sphinx", 1);
        attack(d, 0, first, foe);
        PgdBatchDTest.fire(d, first, "encore");
        assertEquals(ZoneType.BANISHED, now(d, first).zone(), "coût");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, next).zone());
    }

    @Test
    void rareMetalDragonIsOnlySpecialSummoned() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance inHand = d.hand("Rare Metal Dragon", 0);
        assertFalse(summon(d, inHand));
        assertFalse(d.submit(0, new Action.SetMonster(inHand.uid, List.of(), Action.ANY_ZONE)).accepted());
        CardInstance dead = d.grave("Rare Metal Dragon", 0);
        d.activate(0, d.hand("Monster Reborn", 0), dead);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, dead).zone(), "n'importe quel effet peut l'Invoquer");
    }

    @Test
    void returnFromTheDifferentDimensionLendsTheBanishedForATurn() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance a = d.grave("Blade Knight", 0), b = d.grave("Kuriboh", 0);
        d.e.state().moveCard(a, ZoneType.BANISHED, 0, -1);
        d.e.state().moveCard(b, ZoneType.BANISHED, 0, -1);
        a.setFaceUp(true);
        b.setFaceUp(true);
        CardInstance trap = d.setCard("Return from the Different Dimension", 0);
        int before = d.lp(0);
        d.activate(0, trap);
        d.settle();
        assertEquals(before - before / 2, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, now(d, a).zone());
        assertEquals(ZoneType.MONSTER_ZONE, now(d, b).zone());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, now(d, a).zone());
        assertEquals(ZoneType.BANISHED, now(d, b).zone());
    }

    // ------------------------------------------------------------------ WCS

    @Test
    void prizeCardsNeedThreeTributesOfTheirType() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance meteo = d.hand("Meteo the Matchless", 0);
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0), c = d.monster("Beaver Warrior", 0);   // Bête-Guerrier
        CardInstance other = d.monster("Kuriboh", 0);
        assertFalse(summon(d, meteo, a, b), "2 Sacrifices");
        assertFalse(summon(d, meteo, a, b, other), "mauvais Type");
        assertFalse(d.submit(0, new Action.SetMonster(meteo.uid, List.of(a.uid, b.uid, c.uid), Action.ANY_ZONE)).accepted(), "Pose");
        assertTrue(summon(d, meteo, a, b, c));
        CardInstance ulevo = d.grave("Ulevo", 1);
        d.settle();
        assertTrue(d.offer(0, d.hand("Monster Reborn", 0)).map(o -> !o.targetCandidates().contains(ulevo.uid)).orElse(true), "jamais Invoqué Spécialement");
    }

    // ------------------------------------------------------------------ MOV

    @Test
    void shiningDragonCountsDragonsAndRefusesToBeTargeted() {
        RealDuel d = SpecialBatchATest.main();
        // pas encore sortie dans le mod (promo Shonen Jump de janvier 2006) : carte de test
        CardData fusion = CardData.monster(23995346L, "Blue-Eyes Ultimate Dragon",
                new MonsterData(MonsterFrame.FUSION, Set.of(), Attribute.LIGHT, MonsterRace.DRAGON, 12, 4500, 3800), "");
        CardInstance ultimate = d.e.state().createCard(fusion, 0, ZoneType.HAND);
        d.e.state().moveCard(ultimate, ZoneType.MONSTER_ZONE, 0, 0);
        ultimate.setPosition(BattlePosition.FACE_UP_ATTACK);
        CardInstance shining = d.hand("Blue-Eyes Shining Dragon", 0);
        assertFalse(summon(d, shining, ultimate));
        assertTrue(procedure(d, shining, ultimate));
        assertEquals(3300, d.atk(shining), "Blue-Eyes Ultimate Dragon au Cimetière");
        d.activate(0, d.hand("Tribute to the Doomed", 0), shining);
        for (int i = 0; i < 10 && !d.canUse(0, shining); i++) d.settleOneForTest();
        d.activate(0, shining);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, shining).zone());
    }

    @Test
    void sorcererOfDarkMagicNegatesTraps() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance m1 = d.monster("Dark Magician", 0), m2 = d.monster("Dark Magician Girl", 0), weak = d.monster("Peten the Dark Clown", 0);
        CardInstance sorcerer = d.hand("Sorcerer of Dark Magic", 0);
        assertFalse(procedure(d, sorcerer, m1, weak), "Niveau 3");
        assertTrue(procedure(d, sorcerer, m1, m2));
        CardInstance foe = d.monster("Beaver Warrior", 1), trap = d.setCard("Pyramid of Light", 0);
        d.activate(0, trap);
        for (int i = 0; i < 10 && !d.canUse(0, sorcerer); i++) d.settleOneForTest();
        d.activate(0, sorcerer);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, trap).zone());
        assertEquals(ZoneType.MONSTER_ZONE, now(d, foe).zone());
    }

    @Test
    void wataponArrivesWhenDrawnByAnEffectOnly() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance watapon = d.e.state().moveCard(d.deck("Watapon", 0), ZoneType.DECK, 0, 0);      // sur le dessus
        d.activate(0, d.hand("Pot of Greed", 0));
        PgdBatchDTest.fire(d, watapon, "puff");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, watapon).zone());

        RealDuel n = SpecialBatchATest.main();
        CardInstance normal = n.e.state().moveCard(n.deck("Watapon", 1), ZoneType.DECK, 1, 0);
        n.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.HAND, now(n, normal).zone());
        assertTrue(n.log.stream().noneMatch(e -> e instanceof com.ygocraft.engine.event.DuelEvent.ChainLinkAdded), "pioche normale : rien");
    }

    // ------------------------------------------------------------------ CT1

    @Test
    void bladeKnightWithASmallHand() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance blade = d.monster("Blade Knight", 0);
        assertEquals(1600, d.atk(blade));
        emptyHand(d, 0);
        d.hand("Kuriboh", 0);
        assertEquals(2000, d.atk(blade));
    }

    @Test
    void bladeKnightAloneSilencesFlipVictims() {
        for (boolean alone : new boolean[]{true, false}) {
            RealDuel d = new RealDuel();
            d.toBattle(3);
            CardInstance blade = d.monster("Blade Knight", 0), jar = d.monster("Morphing Jar", 1, BattlePosition.FACE_DOWN_DEFENSE);
            if (!alone) d.monster("Kuriboh", 0);
            int before = d.graveSize(1) + d.handSize(1);
            attack(d, 0, blade, jar);
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, now(d, jar).zone());
            assertEquals(alone, d.graveSize(1) + d.handSize(1) == before + 1, "seul = " + alone);
        }
    }

    @Test
    void commandKnightLeadsAndHides() {
        RealDuel d = new RealDuel();
        d.toBattle(2);
        CardInstance command = d.monster("Command Knight", 0), foe = d.monster("Andro Sphinx", 1);
        assertEquals(1600, d.atk(command));
        CardInstance blade = d.monster("Kuriboh", 0);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, command.uid)).accepted());
        assertTrue(d.submit(1, new Action.DeclareAttack(foe.uid, blade.uid)).accepted());
    }

    @Test
    void insectQueenEatsToAttackAndLaysAToken() {
        RealDuel d = new RealDuel();
        d.toBattle(3);
        CardInstance queen = d.monster("Insect Queen", 0), foe = d.monster("Beaver Warrior", 1);
        assertEquals(2400, d.atk(queen));
        assertFalse(d.submit(0, new Action.DeclareAttack(queen.uid, foe.uid)).accepted(), "aucun autre monstre à Sacrifier");
        CardInstance keep = d.monster("Kuriboh", 0), eaten = d.monster("Peten the Dark Clown", 0);
        attack(d, 0, queen, foe);
        var s = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals(Set.of(keep.uid, eaten.uid), Set.copyOf(s.candidates()), "jamais elle-même");
        d.ok(0, new Action.Select(List.of(eaten.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, eaten).zone());
        assertEquals(ZoneType.MONSTER_ZONE, now(d, keep).zone());
        assertEquals(ZoneType.GRAVEYARD, now(d, foe).zone());
        d.advanceTo(4, Phase.MAIN1);
        assertNotNull(d.onField(0, "Insect Monster Token"));
        assertEquals(2600, d.atk(queen));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(1, d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Insect Monster Token")).size(), "rien au tour suivant");
    }

    @Test
    void obnoxiousCelticGuardSurvivesOnlyTheStrong() {
        RealDuel d = new RealDuel();
        d.toBattle(3);
        CardInstance strong = d.monster("Andro Sphinx", 0), weak = d.monster("Blade Knight", 0), guard = d.monster("Obnoxious Celtic Guard", 1);
        attack(d, 0, strong, guard);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, guard).zone());
        attack(d, 0, weak, guard);                                  // 1600
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, guard).zone());
    }

    @Test
    void swiftGaiaAloneInHandNeedsNoTribute() {
        RealDuel d = SpecialBatchATest.main();
        emptyHand(d, 0);
        CardInstance gaia = d.hand("Swift Gaia the Fierce Knight", 0), other = d.hand("Kuriboh", 0);
        assertFalse(marked(d, 0, gaia, DuelView.Marker.NO_TRIBUTE));
        assertFalse(summon(d, gaia));
        d.e.state().moveCard(other, ZoneType.GRAVEYARD, 0, -1);
        assertTrue(marked(d, 0, gaia, DuelView.Marker.NO_TRIBUTE));
        assertFalse(marked(d, 1, gaia, DuelView.Marker.NO_TRIBUTE), "main cachée à l'adversaire");
        assertFalse(d.submit(0, new Action.SetMonster(gaia.uid, List.of(), Action.ANY_ZONE)).accepted(), "la Pose demande 2 Sacrifices");
        assertTrue(summon(d, gaia));
    }

    @Test
    void totalDefenseShogunAttacksFromDefenseWithItsAtk() {
        RealDuel d = SpecialBatchATest.main();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance shogun = d.hand("Total Defense Shogun", 0), foe = d.monster("Beaver Warrior", 1);   // 1200
        assertTrue(summon(d, shogun, d.monster("Kuriboh", 0)));
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, shogun.position());
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertTrue(marked(d, 0, shogun, DuelView.Marker.ATTACKS_IN_DEFENSE));
        assertFalse(marked(d, 0, shogun, DuelView.Marker.DIRECT_ATTACK));
        int before = d.lp(1);
        attack(d, 0, shogun, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, foe).zone());
        assertEquals(before - 350, d.lp(1));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, shogun.position());
    }
}
