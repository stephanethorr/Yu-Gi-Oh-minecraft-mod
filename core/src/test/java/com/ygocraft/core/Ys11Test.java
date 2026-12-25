package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** YS11 : les règles Xyz (Invocation, Matériels superposés, détachement, Rang) puis les cartes. */
class Ys11Test {
    private static RealDuel main() { return SpecialBatchATest.main(); }

    private static CardInstance extra(RealDuel d, String name) { return d.e.state().createCard(RealDuel.card(name), 0, ZoneType.EXTRA_DECK); }

    private static Action.ProcedureSummon summonOf(CardInstance xyz, CardInstance... mats) {
        return new Action.ProcedureSummon(xyz.uid, Arrays.stream(mats).map(m -> m.uid).toList(), Action.ANY_ZONE);
    }

    /** Invocation Xyz en Attaque, fenêtres passées. */
    private static void xyz(RealDuel d, CardInstance x, CardInstance... mats) {
        d.ok(0, summonOf(x, mats));
        d.ok(0, new Action.Select(List.of(0)));
        d.settle();
    }

    /** Utopia (2500/2000) Invoqué avec deux Warwolf. */
    private static CardInstance utopia(RealDuel d) {
        CardInstance u = extra(d, "Number 39: Utopia");
        xyz(d, u, d.monster("Gene-Warped Warwolf", 0), d.monster("Gene-Warped Warwolf", 0));
        return u;
    }

    private static List<CardInstance> units(RealDuel d, CardInstance x) { return d.e.state().card(x.uid).overlayUnits(); }

    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static void refused(RealDuel d, CardInstance x, CardInstance... mats) {
        assertFalse(d.submit(0, summonOf(x, mats)).accepted());
    }

    private static PendingDecision.SelectCards choice(RealDuel d) {
        return assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
    }

    private static void pick(RealDuel d, int... uids) {
        d.ok(choice(d).player(), new Action.Select(Arrays.stream(uids).boxed().toList()));
    }

    // ------------------------------------------------------------------ règles Xyz

    @Test
    void materialsAreTwoFaceUpMonstersYouControlOfTheSameLevelAsTheRank() {
        RealDuel d = main();
        CardInstance u = extra(d, "Number 39: Utopia");
        CardInstance a = d.monster("Gene-Warped Warwolf", 0), b = d.monster("Gene-Warped Warwolf", 0);
        CardInstance three = d.monster("Zubaba Knight", 0), down = d.monster("Beaver Warrior", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance theirs = d.monster("Beaver Warrior", 1);
        refused(d, u, a);
        refused(d, u, a, a);
        refused(d, u, a, three);
        refused(d, u, a, down);
        refused(d, u, a, theirs);
        assertEquals(1, d.e.xyzOptions(0).size(), "seul le couple des deux Niveau 4 face recto");
        xyz(d, u, a, b);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, u));
        assertEquals(2, units(d, u).size());
        assertEquals(ZoneType.OVERLAY, zone(d, a));
        assertTrue(d.events(DuelEvent.Summoned.class).stream().anyMatch(s -> s.type() == SummonType.XYZ && s.uid() == u.uid));
        assertEquals(1, d.e.state().player(0).monsters().stream().filter(m -> m == u).count());
        assertTrue(d.e.state().card(u.uid).properlySummoned());
    }

    @Test
    void tokensAreNeverMaterials() {
        RealDuel d = main();
        CardInstance u = extra(d, "Number 39: Utopia");
        CardInstance a = d.monster("Gene-Warped Warwolf", 0);
        CardInstance token = d.e.state().createToken(RealDuel.card("Beaver Warrior"), 0, 3);
        token.setPosition(BattlePosition.FACE_UP_ATTACK);
        refused(d, u, a, token);
        assertTrue(d.e.xyzOptions(0).isEmpty());
    }

    @Test
    void theOpponentSeesTheMaterialsButNotTheExtraDeck() {
        RealDuel d = main();
        CardInstance other = extra(d, "Grenosaurus");
        CardInstance u = utopia(d);
        DuelView v = d.e.viewFor(1);
        var shown = v.cards().stream().filter(c -> c.zone() == ZoneType.OVERLAY).toList();
        assertEquals(2, shown.size());
        assertTrue(shown.stream().allMatch(c -> c.sequence() == u.uid && c.cardId() == RealDuel.card("Gene-Warped Warwolf").id()));
        assertTrue(v.cards().stream().noneMatch(c -> c.uid() == other.uid), "Extra Deck adverse jamais envoyé");
        assertEquals(2, v.markersOf(u.uid).stream().filter(m -> m.key().equals(DuelView.Marker.MATERIALS)).findFirst().orElseThrow().value());
    }

    @Test
    void materialsGoToTheGraveyardWhenTheXyzIsDestroyedBouncedOrBanished() {
        for (String how : List.of("Dark Hole", "Compulsory Evacuation Device", "Dimensional Prison")) {
            RealDuel d = main();
            CardInstance u = utopia(d);
            List<CardInstance> mats = units(d, u);
            if (how.equals("Dark Hole")) {
                d.activate(0, d.hand(how, 0));
                d.settle();
                assertEquals(ZoneType.GRAVEYARD, zone(d, u));
            } else if (how.equals("Compulsory Evacuation Device")) {
                CardInstance trap = d.setCard(how, 0);
                d.untilOffered(0, trap);
                d.activate(0, trap, u);
                d.settle();
                assertEquals(ZoneType.EXTRA_DECK, zone(d, u));
            } else {
                CardInstance trap = d.setCard(how, 1);
                d.toBattle(3);
                d.ok(0, new Action.DeclareAttack(u.uid, Action.DeclareAttack.DIRECT));
                for (int i = 0; i < 6 && (d.decision() instanceof PendingDecision.PlaceTrigger || !d.canUse(1, trap)); i++) {
                    if (d.decision() instanceof PendingDecision.PlaceTrigger t) d.ok(t.player(), new Action.Pass());
                    else d.ok(((PendingDecision.RespondWindow) d.decision()).player(), new Action.Pass());
                }
                d.activate(1, trap, u);
                d.settle();
                assertEquals(ZoneType.BANISHED, zone(d, u));
            }
            for (CardInstance m : mats) assertEquals(ZoneType.GRAVEYARD, zone(d, m), how);
        }
    }

    @Test
    void materialsFollowAStolenMonsterAndGoToTheirOwnersGraveyard() {
        RealDuel d = main();
        CardInstance u = utopia(d);
        List<CardInstance> mats = units(d, u);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Change of Heart", 1), u);
        d.settle();
        assertEquals(1, d.e.state().card(u.uid).controller());
        assertTrue(units(d, u).stream().allMatch(m -> m.controller() == 1));
        // Xyz Energy du voleur : détache un Matériel du monstre volé, qui retourne chez son propriétaire
        CardInstance victim = d.monster("Beaver Warrior", 0);
        d.activate(1, d.hand("Xyz Energy", 1), victim);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, mats.getFirst().uid);
        d.settle();
        assertEquals(1, units(d, u).size());
        assertEquals(ZoneType.GRAVEYARD, zone(d, mats.getFirst()));
        assertEquals(0, d.e.state().card(mats.getFirst().uid).controller());
        assertEquals(ZoneType.GRAVEYARD, zone(d, victim));
        d.advanceTo(3, Phase.MAIN1);                                 // le contrôle revient, avec le Matériel restant
        assertEquals(0, d.e.state().card(u.uid).controller());
        assertTrue(units(d, u).stream().allMatch(m -> m.controller() == 0));
    }

    @Test
    void rankIsNotALevel() {
        RealDuel d = main();
        CardInstance u = utopia(d);
        assertEquals(0, d.e.effectiveLevel(u));
        CardInstance gaia = extra(d, "Gaia Knight, the Force of Earth");
        CardInstance tuner = d.monster("Frequency Magician", 0);
        assertFalse(d.submit(0, summonOf(gaia, tuner, u)).accepted(), "pas de Matériel Synchro");
        CardInstance waves = d.hand("Harmonic Waves", 0);
        var offered = d.offer(0, waves).orElseThrow();
        assertFalse(offered.targetCandidates().contains(u.uid), "Harmonic Waves ne cible pas un Xyz");
        d.grave("Number 39: Utopia", 0);
        CardInstance revive = d.hand("The Warrior Returning Alive", 0);
        assertNotNull(revive);
        assertEquals(0, d.e.effectiveLevel(d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().startsWith("Number")).getFirst()));
    }

    @Test
    void solemnJudgmentNegatesTheXyzSummonAndTheMaterialsGoToTheGraveyard() {
        RealDuel d = main();
        CardInstance solemn = d.setCard("Solemn Judgment", 1);
        CardInstance u = extra(d, "Number 39: Utopia");
        CardInstance a = d.monster("Gene-Warped Warwolf", 0), b = d.monster("Gene-Warped Warwolf", 0);
        d.ok(0, summonOf(u, a, b));
        d.ok(0, new Action.Select(List.of(0)));
        d.windowFor(1);
        d.activate(1, solemn);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, u));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void xyzSummonInATagDuel() {
        RealDuel d = tag();
        CardInstance u = utopia(d);
        assertEquals(2, units(d, u).size());
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, u));
        assertEquals(3, d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("Gene-Warped Warwolf")
                || c.data.name().equals("Number 39: Utopia")).size());
    }

    private static RealDuel tag() {
        var e = new com.ygocraft.engine.DuelEngine(RealDuel.catalog(), RealDuel.scripts(), com.ygocraft.engine.DuelConfig.STANDARD, 5L);
        var deck = RealDuel.fillerDeck();
        e.startTag(List.of(deck, deck), List.of(deck, deck), 0);
        RealDuel d = new RealDuel(e);
        d.advanceTo(1, Phase.MAIN1);
        return d;
    }

    // ------------------------------------------------------------------ Utopia

    @Test
    void utopiaDetachesToNegateAnyAttackAndTheDetachedCardGoesToTheGraveyard() {
        RealDuel d = main();
        CardInstance u = utopia(d);
        List<CardInstance> mats = units(d, u);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, u.uid));
        d.toTrigger(u);
        d.ok(0, new Action.Activate(u.uid, "negate", List.of()));
        pick(d, mats.getFirst().uid);                                 // le joueur choisit lequel
        d.settle();
        assertEquals(List.of(mats.get(1)), units(d, u));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mats.getFirst()));
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe), "attaque annulée : Utopia (2500) n'a rien détruit");
    }

    @Test
    void utopiaWithoutMaterialIsDestroyedWhenTargetedByAnAttack() {
        RealDuel d = main();
        CardInstance u = d.summonedMonster("Number 39: Utopia", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, u.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, u));
    }

    // ------------------------------------------------------------------ Gachi Gachi Gantetsu

    private static CardInstance gantetsu(RealDuel d) {
        CardInstance g = extra(d, "Gachi Gachi Gantetsu");
        xyz(d, g, d.monster("Tenshin", 0), d.monster("Key Man the Key Warrior", 0));
        return g;
    }

    @Test
    void gantetsuGivesTwoHundredPerMaterialAndDetachesInsteadOfBeingDestroyed() {
        RealDuel d = main();
        CardInstance g = gantetsu(d);
        CardInstance ally = d.monster("Gene-Warped Warwolf", 0), foe = d.monster("Gene-Warped Warwolf", 1);
        assertEquals(900, d.atk(g));
        assertEquals(2400, d.atk(ally));
        assertEquals(2000, d.atk(foe), "seulement vos monstres");
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.SelectCards q; i++) {
            d.ok(q.player(), new Action.Select(List.of(q.candidates().getFirst())));
            d.passAll();
        }
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        assertEquals(1, units(d, g).size());
        assertEquals(700, d.atk(g));
        assertEquals(ZoneType.GRAVEYARD, zone(d, ally));
    }

    // ------------------------------------------------------------------ Grenosaurus

    private static CardInstance grenosaurus(RealDuel d) {
        CardInstance g = extra(d, "Grenosaurus");
        xyz(d, g, d.monster("Zubaba Knight", 0), d.monster("Feedback Warrior", 0));
        return g;
    }

    @Test
    void grenosaurusBurnsForOneThousandWhenItDestroysByBattle() {
        RealDuel d = main();
        CardInstance g = grenosaurus(d);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(g.uid, foe.uid));
        d.toTrigger(g);
        d.ok(0, new Action.Activate(g.uid, "bite", List.of()));
        if (d.decision() instanceof PendingDecision.SelectCards q) pick(d, q.candidates().getFirst());
        d.settle();
        assertEquals(8000 - 800 - 1000, d.lp(1));
        assertEquals(1, units(d, g).size());
    }

    // ------------------------------------------------------------------ Magies et Pièges Xyz

    @Test
    void xyzEnergyNeedsAMaterialAndPaysItAsACost() {
        RealDuel d = main();
        CardInstance foe = d.monster("Beaver Warrior", 1);
        CardInstance energy = d.hand("Xyz Energy", 0);
        assertFalse(d.canUse(0, energy), "aucun Matériel à détacher");
        CardInstance u = utopia(d);
        List<CardInstance> mats = units(d, u);
        d.activate(0, energy, foe);
        pick(d, mats.getFirst().uid);
        assertEquals(ZoneType.GRAVEYARD, zone(d, mats.getFirst()), "coût payé à l'activation");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void reinforcedSpaceAddsThreeHundredPerMaterialUntilTheEndPhase() {
        RealDuel d = main();
        CardInstance trap = d.setCard("Reinforced Space", 0);
        assertFalse(d.canUse(0, trap), "aucun Xyz");
        CardInstance u = utopia(d);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(2500 + 600, d.atk(u));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(2500, d.atk(u));
    }

    @Test
    void xyzEffectDestroysACardWhenYouXyzSummon() {
        RealDuel d = main();
        CardInstance trap = d.setCard("Xyz Effect", 0), foe = d.setCard("Mirror Force", 1);
        CardInstance u = extra(d, "Number 39: Utopia");
        CardInstance a = d.monster("Gene-Warped Warwolf", 0), b = d.monster("Gene-Warped Warwolf", 0);
        assertFalse(d.canUse(0, trap));
        d.ok(0, summonOf(u, a, b));
        d.ok(0, new Action.Select(List.of(0)));
        d.ok(1, new Action.Pass());                                 // l'adversaire d'abord, puis le joueur du tour
        d.activate(0, trap, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void theXyzEffectTrapOnlyAnswersAnXyzSummon() {
        RealDuel d = main();
        CardInstance trap = d.setCard("Xyz Effect", 0);
        d.setCard("Mirror Force", 1);
        CardInstance f = d.hand("Feedback Warrior", 0);
        d.ok(0, new Action.NormalSummon(f.uid, List.of(), Action.ANY_ZONE));
        d.settle();
        assertFalse(d.canUse(0, trap));
    }

    // ------------------------------------------------------------------ monstres et Magies de Niveau

    @Test
    void zubabaKnightDestroysAFaceUpDefenderAtTheStartOfTheDamageStep() {
        RealDuel d = main();
        CardInstance z = d.monster("Zubaba Knight", 0);
        CardInstance wall = d.monster("Spirit of the Harp", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance hidden = d.monster("Beaver Warrior", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(z.uid, wall.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hidden));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void zubabaKnightDoesNotDestroyAFaceDownMonster() {
        RealDuel d = main();
        CardInstance z = d.monster("Zubaba Knight", 0);
        CardInstance hidden = d.monster("Spirit of the Harp", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(z.uid, hidden.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hidden));
    }

    @Test
    void ganbaraKnightSwitchesToDefenseWhenTargeted() {
        RealDuel d = main();
        CardInstance g = d.monster("Ganbara Knight", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, g.uid));
        d.toTrigger(g);
        d.ok(0, new Action.Activate(g.uid, "brace", List.of()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, d.e.state().card(g.uid).position());
        assertEquals(8000, d.lp(0), "1200 contre 1800 de DEF");
    }

    @Test
    void feedbackWarriorMakesAMonsterLevelThreeForGood() {
        RealDuel d = main();
        CardInstance wolf = d.monster("Gene-Warped Warwolf", 0);
        CardInstance f = d.hand("Feedback Warrior", 0);
        d.ok(0, new Action.NormalSummon(f.uid, List.of(), Action.ANY_ZONE));
        d.toTrigger(f);
        d.ok(0, new Action.Activate(f.uid, "echo", List.of(wolf.uid)));
        d.settle();
        assertEquals(3, d.e.effectiveLevel(wolf));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(3, d.e.effectiveLevel(wolf));
        CardInstance g = extra(d, "Grenosaurus");
        xyz(d, g, wolf, d.e.state().card(f.uid));
        assertEquals(2, units(d, g).size());
    }

    @Test
    void keyManAndHarmonicWavesChangeLevelsForTheTurnOnly() {
        RealDuel d = main();
        CardInstance key = d.monster("Key Man the Key Warrior", 0), dragon = d.monster("Luster Dragon #2", 0);
        d.activate(0, key);
        d.settle();
        assertEquals(3, d.e.effectiveLevel(key));
        assertFalse(d.canUse(0, key), "une fois par tour");
        d.activate(0, d.hand("Harmonic Waves", 0), dragon);
        d.settle();
        assertEquals(4, d.e.effectiveLevel(dragon));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(2, d.e.effectiveLevel(key));
        assertEquals(6, d.e.effectiveLevel(dragon));
    }

    @Test
    void shineKnightIsLevelFourInFaceUpDefense() {
        RealDuel d = main();
        CardInstance shine = d.monster("Shine Knight", 0, BattlePosition.FACE_UP_DEFENSE);
        assertEquals(4, d.e.effectiveLevel(shine));
        CardInstance u = extra(d, "Number 39: Utopia");
        xyz(d, u, shine, d.monster("Beaver Warrior", 0));
        assertEquals(ZoneType.OVERLAY, zone(d, shine));
        CardInstance attack = d.monster("Shine Knight", 0);
        assertEquals(3, d.e.effectiveLevel(attack));
    }

    @Test
    void tenshinGainsFourHundredPerFaceUpLevelTwoMonster() {
        RealDuel d = main();
        CardInstance t = d.monster("Tenshin", 0);
        assertEquals(1200, d.atk(t), "lui-même");
        d.monster("Key Man the Key Warrior", 0);
        d.monster("Key Man the Key Warrior", 1);
        d.monster("Key Man the Key Warrior", 0, BattlePosition.FACE_DOWN_DEFENSE);
        assertEquals(1600, d.atk(t));
    }

    @Test
    void blusteringWindsLastsUntilYourNextStandbyPhase() {
        RealDuel d = main();
        CardInstance wolf = d.monster("Gene-Warped Warwolf", 0);
        d.activate(0, d.hand("Blustering Winds", 0), wolf);
        d.settle();
        assertEquals(3000, d.atk(wolf));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(3000, d.atk(wolf), "la Standby adverse ne compte pas");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(2000, d.atk(wolf));
    }

    @Test
    void speedBirdRevivesTwoLevelTwoMonstersWithTheirEffectsNegated() {
        RealDuel d = main();
        CardInstance bird = d.monster("Speed Bird", 0);
        CardInstance t = d.grave("Tenshin", 0), k = d.grave("Key Man the Key Warrior", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, bird.uid));
        d.toTrigger(bird);
        d.ok(0, new Action.Activate(bird.uid, "flock", List.of(t.uid, k.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, k));
        assertEquals(800, d.atk(t), "effet annulé : pas de +400");
    }
}
