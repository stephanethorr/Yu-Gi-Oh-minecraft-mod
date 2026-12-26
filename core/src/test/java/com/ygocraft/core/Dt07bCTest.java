package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot C (ABYR, DT07b, CBLZ, ZTIN) : un test de comportement par carte, au moins. */
class Dt07bCTest {

    static final String FILLER = "Beaver Warrior";

    static RealDuel d() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    static void settle(RealDuel d) { d.settle(); }

    static boolean negated(RealDuel d, CardInstance c) {
        try {
            var m = com.ygocraft.engine.DuelEngine.class.getDeclaredMethod("effectsNegated", CardInstance.class);
            m.setAccessible(true);
            return (boolean) m.invoke(d.e, c);
        } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
    }

    static ZoneType zone(RealDuel d, CardInstance c) { return TdgsKit.zone(d, c); }

    static boolean offered(RealDuel d, CardInstance c) { return d.canUse(0, c); }

    static void xyz(RealDuel d, CardInstance x, CardInstance... mats) {
        procedure(d, 0, x, mats);
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
    }

    static void trig(RealDuel d, CardInstance c, CardInstance... targets) {
        fire(d, c, targets);
        d.passAll();
    }

    /** Déclenche l'effet proposé au joueur 0 en Main Phase, avec ces cibles, et règle. */
    static void use(RealDuel d, CardInstance c, CardInstance... targets) {
        d.activate(0, c, targets);
        finish(d);
    }

    /** Matériel détaché (coût), fenêtres passées, puis toute question de résolution (1er choix). */
    static void finish(RealDuel d) {
        for (int i = 0; i < 6 && d.decision() instanceof PendingDecision.SelectCards q; i++)
            d.ok(q.player(), new Action.Select(q.candidates().subList(0, q.min())));
        d.passAll();
        for (int i = 0; i < 6 && d.decision() instanceof PendingDecision.SelectCards q; i++) {
            d.ok(q.player(), new Action.Select(q.candidates().subList(0, q.min())));
            d.passAll();
        }
    }

    // ------------------------------------------------------------------ monstres simples

    @Test
    void tinGoldfishSummonsALevel4FromHandOnNormalSummonOnly() {
        RealDuel d = d();
        CardInstance fish = d.hand("Tin Goldfish", 0), big = d.hand("Summoned Skull", 0), four = d.hand(FILLER, 0);
        normal(d, 0, fish);
        fire(d, fish);
        d.passAll();
        assertEquals(java.util.List.of(four.uid), ((PendingDecision.SelectCards) d.decision()).candidates(), "seul le Niveau 4");
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, four));

        RealDuel e = d();
        CardInstance lone = e.hand("Tin Goldfish", 0);
        normal(e, 0, lone);
        e.settle();
        assertNull(e.onField(0, FILLER), "rien sans Niveau 4 en main");
    }

    @Test
    void siatSpecialSummonsItselfCopiesALevelAndIsOnlyAConstellarMaterial() {
        RealDuel d = d();
        d.monster(FILLER, 1);
        CardInstance siat = d.hand("Constellar Siat", 0);
        d.ok(0, new Action.ProcedureSummon(siat.uid, java.util.List.of(), Action.ANY_ZONE));
        settle(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, siat));
        CardInstance acubens = d.grave("Constellar Acubens", 0);                 // Niveau 4
        use(d, siat, acubens);
        assertEquals(4, d.e.effectiveLevel(now(d, siat)));
        assertFalse(offered(d, siat), "une fois par tour");

        CardInstance mate = d.monster("Gene-Warped Warwolf", 0);
        CardInstance utopia = extra(d, "Number 39: Utopia", 0);
        assertFalse(tryProcedure(d, 0, utopia, siat, mate), "pas de Matériel pour un Xyz non Constellar");
        CardInstance praesepe = extra(d, "Constellar Praesepe", 0);
        CardInstance algiedi = d.monster("Constellar Algiedi", 0);
        xyz(d, praesepe, siat, algiedi);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, praesepe));
    }

    @Test
    void siatNeedsAnEmptyFieldAndAnOpposingMonster() {
        RealDuel d = d();
        CardInstance siat = d.hand("Constellar Siat", 0);
        assertFalse(d.submit(0, new Action.ProcedureSummon(siat.uid, java.util.List.of(), Action.ANY_ZONE)).accepted());
        d.monster(FILLER, 1);
        d.monster(FILLER, 0);
        assertFalse(d.submit(0, new Action.ProcedureSummon(siat.uid, java.util.List.of(), Action.ANY_ZONE)).accepted());
    }

    @Test
    void rasalhagueTributesItselfForAnotherConstellarInDefense() {
        RealDuel d = d();
        CardInstance ras = d.monster("Constellar Rasalhague", 0), other = d.grave("Constellar Rasalhague", 0);
        assertFalse(offered(d, ras), "jamais un autre Rasalhague");
        CardInstance acubens = d.grave("Constellar Acubens", 0);
        d.activate(0, ras);
        d.passThenPick(acubens);
        assertEquals(ZoneType.GRAVEYARD, zone(d, ras));
        assertEquals(DEF, now(d, acubens).position());
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test
    void leonisAndCastorGiveOneExtraNormalSummonOfTheirArchetype() {
        RealDuel d = d();
        d.monster("Constellar Leonis", 0);
        CardInstance first = d.hand(FILLER, 0), bonus = d.hand("Constellar Algiedi", 0), third = d.hand("Constellar Pollux", 0);
        normal(d, 0, first);
        settle(d);
        assertFalse(tryNormal(d, 0, d.hand(FILLER, 0)), "l'Invocation en plus est réservée aux Constellar");
        normal(d, 0, bonus);
        settle(d);
        assertFalse(tryNormal(d, 0, third), "une seule en plus");

        RealDuel e = d();
        CardInstance castor = e.hand("Evilswarm Castor", 0);
        normal(e, 0, castor);
        settle(e);
        CardInstance wisp = e.hand("Evilswarm Obliviwisp", 0);
        normal(e, 0, wisp);
        settle(e);
        assertEquals(ZoneType.MONSTER_ZONE, zone(e, wisp));
        assertFalse(tryNormal(e, 0, e.hand("Evilswarm Salamandra", 0)));

        RealDuel f = d();                                       // Castor posé au tour précédent : rien
        f.monster("Evilswarm Castor", 0);
        normal(f, 0, f.hand(FILLER, 0));
        settle(f);
        assertFalse(tryNormal(f, 0, f.hand("Evilswarm Obliviwisp", 0)));
    }

    @Test
    void acubensRaisesEveryConstellarYouControl() {
        RealDuel d = d();
        CardInstance algiedi = d.monster("Constellar Algiedi", 0), other = d.monster(FILLER, 0);
        CardInstance acubens = d.hand("Constellar Acubens", 0);
        normal(d, 0, acubens);
        settle(d);
        assertEquals(1300, d.atk(acubens));
        assertEquals(algiedi.data.monster().atk() + 500, d.atk(algiedi));
        assertEquals(1200, d.atk(other));
    }

    @Test
    void alreschaCallsAConstellarInDefense() {
        RealDuel d = d();
        CardInstance alrescha = d.hand("Constellar Alrescha", 0), friend = d.hand("Constellar Algiedi", 0);
        normal(d, 0, alrescha, d.monster(FILLER, 0));
        fire(d, alrescha);
        d.passThenPick(friend);
        assertEquals(DEF, now(d, friend).position());
    }

    @Test
    void antaresTakesBackAConstellarWhenSpecialSummoned() {
        RealDuel d = d();
        CardInstance antares = d.hand("Constellar Antares", 0), lost = d.grave("Constellar Algiedi", 0);
        normal(d, 0, antares, d.monster(FILLER, 0));
        trig(d, antares, lost);
        assertEquals(ZoneType.HAND, zone(d, lost));
    }

    @Test
    void obliviwispNegatesTheEffectMonsterItBattledEvenInTheGraveyard() {
        RealDuel d = d();
        CardInstance wisp = d.monster("Evilswarm Obliviwisp", 0, DEF);
        CardInstance foe = d.monster("Constellar Acubens", 1);                  // 800 ATK < 2050 DEF
        d.advanceTo(4, Phase.MAIN1);
        attack(d, foe, wisp);
        settle(d);
        assertTrue(negated(d, now(d, foe)), "effets annulés tant qu'il est là");
        assertFalse(negated(d, now(d, wisp)));

        RealDuel g = d();
        CardInstance wisp2 = g.monster("Evilswarm Obliviwisp", 0, DEF), dies = g.monster("Sangan", 1);
        g.advanceTo(4, Phase.MAIN1);
        attack(g, dies, wisp2);
        settle(g);
        assertEquals(ZoneType.MONSTER_ZONE, zone(g, dies));
    }

    @Test
    void azzathothShufflesASpecialSummonedMonsterWhenFlipped() {
        RealDuel d = d();
        CardInstance fish = d.hand("Tin Goldfish", 0), four = d.hand(FILLER, 0);
        normal(d, 0, fish);
        fire(d, fish);
        finish(d);
        CardInstance azza = d.monster("Evilswarm Azzathoth", 0, DOWN);
        d.ok(0, new Action.FlipSummon(azza.uid));
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) d.settleOneForTest();
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(java.util.List.of(four.uid), t.trigger().targetCandidates(), "seul le monstre Invoqué Spécialement");
        d.ok(0, new Action.Activate(azza.uid, t.trigger().effectKey(), java.util.List.of(four.uid)));
        d.passAll();
        assertNull(d.onField(0, FILLER));
    }

    @Test
    void thunderbirdWarpsAndComesBackStronger() {
        RealDuel d = d();
        CardInstance bird = d.monster("Evilswarm Thunderbird", 0);
        CardInstance foeSpell = d.setCard("Mystical Space Typhoon", 1);
        assertFalse(offered(d, bird), "rien n'est activé");
        CardInstance mine = d.setCard("Dark Hole", 0);
        d.activate(0, mine);
        d.untilOffered(0, bird);
        d.activate(0, bird);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, bird), "le Trou Noir se résout ensuite : il y échappe");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bird), "revenu à la Standby suivante");
        assertEquals(1950, d.atk(bird));
        assertNotNull(foeSpell);
    }

    @Test
    void salamandraBanishesFromYourGraveTwiceATurn() {
        RealDuel d = d();
        CardInstance sal = d.monster("Evilswarm Salamandra", 0);
        CardInstance a = d.grave(FILLER, 0), b = d.grave(FILLER, 0), c = d.grave(FILLER, 0);
        for (CardInstance g : new CardInstance[]{a, b}) {
            d.activate(0, sal);
            d.passThenPick(g);
        }
        assertFalse(offered(d, sal), "deux fois au plus");
        assertEquals(2450, d.atk(sal));
        assertEquals(ZoneType.BANISHED, zone(d, a));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2450, d.atk(sal), "tient pendant le tour adverse");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(1850, d.atk(sal));
        assertEquals(ZoneType.GRAVEYARD, zone(d, c));
    }

    @Test
    void golemDestroysOnlyLevel5OrMoreNonDark() {
        RealDuel d = d();
        CardInstance golem = d.monster("Evilswarm Golem", 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1), skull = d.monster("Summoned Skull", 1), small = d.monster(FILLER, 1);
        var offer = d.offer(0, golem).orElseThrow();
        assertEquals(java.util.List.of(dragon.uid), offer.targetCandidates());
        use(d, golem, dragon);
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragon));
        assertNotNull(skull);
        assertNotNull(small);
    }

    @Test
    void coppeliaCannotBeSpecialSummonedAndStealsWhenTheOpponentRemovesIt() {
        RealDuel d = d();
        CardInstance cop = d.hand("Evilswarm Coppelia", 0);
        d.grave("Monster Reborn", 0);
        CardInstance copGrave = d.grave("Evilswarm Coppelia", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(a -> a.targetCandidates().contains(copGrave.uid)).orElse(false));
        normal(d, 0, cop, d.monster(FILLER, 0));
        settle(d);
        CardInstance thief = d.monster("Gene-Warped Warwolf", 1);
        CardInstance smash = d.setCard("Smashing Ground", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, smash);
        d.passAll();
        trig(d, cop, thief);
        assertEquals(0, now(d, thief).controller());
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(0, now(d, thief).controller(), "jusqu'à VOTRE prochaine End Phase (tour 5)");
        d.advanceTo(6, Phase.MAIN1);
        assertEquals(1, now(d, thief).controller());
    }

    @Test
    void coppeliaDoesNothingWhenYouRemoveItYourself() {
        RealDuel d = d();
        CardInstance cop = d.monster("Evilswarm Coppelia", 0);
        d.monster("Gene-Warped Warwolf", 1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        settle(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, cop));
        assertTrue(d.events(com.ygocraft.engine.event.DuelEvent.ControlChanged.class).isEmpty());
    }

    @Test
    void coppeliaSeesTheOpposingLavaGolemTribute() {
        RealDuel d = d();
        CardInstance cop = d.monster("Evilswarm Coppelia", 1), other = d.monster(FILLER, 1);
        CardInstance golem = d.hand("Lava Golem", 0);
        d.monster("Gene-Warped Warwolf", 0);
        d.ok(0, new Action.ProcedureSummon(golem.uid, java.util.List.of(cop.uid, other.uid), Action.ANY_ZONE));
        for (int n = 0; n < 6 && d.decision() instanceof PendingDecision.SelectCards q; n++)
            d.ok(q.player(), new Action.Select(q.optionKeys().isEmpty() ? q.candidates().subList(0, q.min()) : java.util.List.of(0)));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cop));
        assertTrue(d.decision() instanceof PendingDecision.PlaceTrigger q && q.player() == 1, "déclencheur proposé : " + d.decision());
    }

    // ------------------------------------------------------------------ Xyz

    @Test
    void tinArchdukeFlipsAnOpposingMonsterWithoutItsFlipEffect() {
        RealDuel d = d();
        CardInstance duke = extra(d, "Tin Archduke", 0);
        xyz(d, duke, d.monster(FILLER, 0), d.monster(FILLER, 0), d.monster(FILLER, 0));
        CardInstance eater = d.monster("Man-Eater Bug", 1, DOWN);
        d.activate(0, duke, eater);
        finish(d);
        assertEquals(ATK, now(d, eater).position());
        assertEquals(2, d.e.state().card(duke.uid).overlayUnits().size(), "coût payé");
    }

    @Test
    void praesepeBoostsTheBattlingConstellarUntilTheEndPhase() {
        RealDuel d = d();
        CardInstance praesepe = extra(d, "Constellar Praesepe", 0);
        xyz(d, praesepe, d.monster("Constellar Algiedi", 0), d.monster("Constellar Acubens", 0));
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1);
        CardInstance algiedi = d.monster("Constellar Algiedi", 0);
        d.toBattle(3);
        assertFalse(offered(d, praesepe), "seulement pendant la Damage Step");
        attack(d, algiedi, foe);
        d.untilOffered(0, praesepe);
        d.activate(0, praesepe);
        d.passAll();
        settle(d);
        assertEquals(algiedi.data.monster().atk() + 1000, d.atk(algiedi));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(algiedi.data.monster().atk(), d.atk(algiedi));
    }

    @Test
    void ptolemyM7FromMaterialsBouncesAFieldOrGraveyardMonster() {
        RealDuel d = d();
        CardInstance m7 = extra(d, "Constellar Ptolemy M7", 0);
        xyz(d, m7, d.monster("Summoned Skull", 0), d.monster("Summoned Skull", 0));
        CardInstance gone = d.grave(FILLER, 1), field = d.monster(FILLER, 1, DOWN);
        var offer = d.offer(0, m7).orElseThrow();
        assertTrue(offer.targetCandidates().contains(gone.uid) && offer.targetCandidates().contains(field.uid));
        use(d, m7, field);
        assertEquals(ZoneType.HAND, zone(d, field));
        assertFalse(offered(d, m7), "une fois par tour");
    }

    @Test
    void ptolemyM7OnAConstellarXyzTakesItsMaterialsAndWaitsATurn() {
        RealDuel d = d();
        CardInstance praesepe = extra(d, "Constellar Praesepe", 0);
        CardInstance a = d.monster("Constellar Algiedi", 0), b = d.monster("Constellar Acubens", 0);
        xyz(d, praesepe, a, b);
        CardInstance m7 = extra(d, "Constellar Ptolemy M7", 0);
        CardInstance utopia = extra(d, "Constellar Ptolemy M7", 0);
        xyz(d, m7, praesepe);
        assertEquals(3, d.e.state().card(m7.uid).overlayUnits().size(), "les Matériels suivent");
        d.grave(FILLER, 1);
        assertFalse(offered(d, m7), "pas le tour de l'Invocation sur un autre Xyz");
        assertFalse(tryProcedure(d, 0, utopia, m7), "jamais sur un autre Ptolemy M7");
        d.advanceTo(5, Phase.MAIN1);
        assertTrue(offered(d, m7));
    }

    @Test
    void thanatosIgnoresOtherMonsterEffectsThisTurn() {
        RealDuel d = d();
        CardInstance than = extra(d, "Evilswarm Thanatos", 0);
        xyz(d, than, d.monster("Feral Imp", 0), d.monster("Feral Imp", 0));
        CardInstance golem = d.monster("Evilswarm Golem", 0);
        d.activate(0, than);
        finish(d);
        assertFalse(d.offer(0, golem).map(o -> o.targetCandidates().contains(than.uid)).orElse(false), "TÉNÈBRES de toute façon");
        CardInstance thunderEnd = d.monster("Thunder End Dragon", 0);
        d.e.state().moveCard(d.grave(FILLER, 0), ZoneType.OVERLAY, 0, thunderEnd.uid);
        use(d, thunderEnd);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, than), "les autres monstres partent, pas lui");
        assertEquals(ZoneType.GRAVEYARD, zone(d, golem));
    }

    @Test
    void ophionBlocksHighLevelSpecialSummonsAndSearchesInfestation() {
        RealDuel d = d();
        CardInstance ophion = extra(d, "Evilswarm Ophion", 0);
        xyz(d, ophion, d.monster("Evilswarm Castor", 0), d.monster("Evilswarm Obliviwisp", 0));
        CardInstance big = d.grave("Blue-Eyes White Dragon", 0), small = d.grave(FILLER, 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        var offer = d.offer(0, reborn).orElseThrow();
        assertFalse(offer.targetCandidates().contains(big.uid));
        assertTrue(offer.targetCandidates().contains(small.uid));
        CardInstance terminus = d.deck("Infestation Terminus", 0), pandemic = d.deck("Infestation Pandemic", 0);
        d.activate(0, ophion);
        var q = (PendingDecision.SelectCards) d.decision();
        d.ok(0, new Action.Select(q.candidates().subList(0, 1)));
        d.passThenPick(pandemic);
        assertEquals(ZoneType.HAND, zone(d, pandemic));
        assertEquals(ZoneType.DECK, zone(d, terminus));
        d.activate(0, d.e.state().card(pandemic.uid));
        d.passAll();
        assertFalse(d.offer(0, reborn).orElseThrow().targetCandidates().contains(big.uid), "tant qu'elle a un Matériel");
        d.e.state().moveCard(d.e.state().card(ophion.uid).overlayUnits().getFirst(), ZoneType.GRAVEYARD, 0, -1);
        assertTrue(d.offer(0, reborn).orElseThrow().targetCandidates().contains(big.uid), "sans Matériel, plus de blocage");
    }

    @Test
    void ouroborosUsesEachOfItsThreeEffectsOnceWhileFaceUp() {
        RealDuel d = d();
        CardInstance ouro = extra(d, "Evilswarm Ouroboros", 0);
        xyz(d, ouro, d.monster(FILLER, 0), d.monster(FILLER, 0), d.monster(FILLER, 0));
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1), dead = d.grave(FILLER, 1);
        d.activate(0, ouro, "ouro#bounce", foe);
        finish(d);
        assertEquals(ZoneType.HAND, zone(d, foe));
        assertFalse(offered(d, ouro), "une fois par tour en tout");
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.offer(0, ouro, "ouro#bounce").isPresent(), "chaque effet une seule fois");
        emptyHand(d, 1);
        CardInstance only = d.hand(FILLER, 1);
        d.activate(0, ouro, "ouro#hand");
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, only), "la seule carte de la main adverse");
        d.advanceTo(7, Phase.MAIN1);
        d.activate(0, ouro, "ouro#banish", dead);
        finish(d);
        assertEquals(ZoneType.BANISHED, zone(d, dead));
    }

    @Test
    void paladynamoSetsAtkToZeroNegatesAndDrawsWhenDestroyedByTheOpponent() {
        RealDuel d = d();
        CardInstance pala = extra(d, "Starliege Paladynamo", 0);
        xyz(d, pala, d.monster("Constellar Algiedi", 0), d.monster("Constellar Acubens", 0));
        CardInstance foe = d.monster("Constellar Algiedi", 1);
        use(d, pala, foe);
        assertEquals(0, d.atk(foe));
        assertTrue(negated(d, now(d, foe)));
        assertEquals(0, d.e.state().card(pala.uid).overlayUnits().size());
        CardInstance wolf = d.monster("Gene-Warped Warwolf", 1);
        d.advanceTo(4, Phase.MAIN1);
        int before = d.handSize(0);
        attack(d, wolf, pala);
        settle(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, pala));
        assertEquals(before + 1, d.handSize(0));
    }

    @Test
    void chidoriBottomsASetCardThenTopsAFaceUpCard() {
        RealDuel d = d();
        CardInstance chidori = extra(d, "Lightning Chidori", 0);
        CardInstance set = d.setCard("Dark Hole", 1), open = d.monster("Gene-Warped Warwolf", 1);
        procedure(d, 0, chidori, d.monster("Harpie Lady", 0), d.monster("Sky Scout", 0));
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) d.settleOneForTest();
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(java.util.List.of(set.uid), t.trigger().targetCandidates(), "seules les cartes posées");
        d.ok(0, new Action.Activate(chidori.uid, t.trigger().effectKey(), java.util.List.of(set.uid)));
        d.passAll();
        assertEquals("Dark Hole", d.e.state().player(1).deck().getLast().data.name());
        use(d, chidori, open);
        assertEquals("Gene-Warped Warwolf", d.e.state().player(1).deck().getFirst().data.name());
    }

    // ------------------------------------------------------------------ Magies et Pièges

    @Test
    void starCradleRecoversTwoConstellarAndForbidsTheBattlePhase() {
        RealDuel d = d();
        CardInstance a = d.grave("Constellar Algiedi", 0), b = d.grave("Constellar Acubens", 0);
        CardInstance cradle = d.hand("Constellar Star Cradle", 0);
        use(d, cradle, a, b);
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertNotEquals(Phase.BATTLE, d.e.state().phase());

        RealDuel e = d();
        e.grave("Constellar Algiedi", 0);
        assertFalse(e.canUse(0, e.hand("Constellar Star Cradle", 0)), "il faut 2 cibles");
    }

    @Test
    void negatedActivationLiftsTheTurnRestriction() {
        RealDuel d = d();
        CardInstance a = d.grave("Constellar Algiedi", 0), b = d.grave("Constellar Acubens", 0);
        CardInstance solemn = d.setCard("Solemn Judgment", 1), cradle = d.hand("Constellar Star Cradle", 0);
        d.activate(0, cradle, a, b);
        d.windowFor(1);
        d.activate(1, solemn);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a), "activation annulée");
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void kickfireCountsAFireToken() {
        RealDuel d = d();
        CardInstance fire = d.setCard("Kickfire", 0);
        d.activate(0, fire);
        d.passAll();
        CardInstance token = d.e.state().createToken(com.ygocraft.engine.card.CardData.monster(23116809L, "Fireball Token",
                new com.ygocraft.engine.card.MonsterData(com.ygocraft.engine.card.MonsterFrame.NORMAL, java.util.Set.of(),
                        com.ygocraft.engine.card.Attribute.FIRE, com.ygocraft.engine.card.MonsterRace.PYRO, 1, 100, 100), ""), 0, 0);
        token.setPosition(com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        assertEquals(1, d.e.viewFor(0).markersOf(fire.uid).stream().filter(m -> m.key().equals("shown_counter")).mapToInt(m -> m.value()).sum());
    }

    @Test
    void pandemicProtectsFaceUpLswarmFromSpellsAndTraps() {
        RealDuel d = d();
        CardInstance castor = d.monster("Evilswarm Castor", 0), other = d.monster(FILLER, 0);
        CardInstance pandemic = d.hand("Infestation Pandemic", 0);
        d.activate(0, pandemic);
        d.passAll();
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, castor));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));

        RealDuel e = d();
        e.monster(FILLER, 0);
        assertFalse(e.canUse(0, e.hand("Infestation Pandemic", 0)), "aucun « lswarm »");
    }

    @Test
    void meteorShufflesTheSurvivingMonsterThatBattledAConstellar() {
        RealDuel d = d();
        CardInstance mine = d.monster("Constellar Algiedi", 0, DEF), foe = d.monster(FILLER, 1);
        CardInstance meteor = d.setCard("Constellar Meteor", 0);
        d.advanceTo(4, Phase.MAIN1);
        d.ok(1, new Action.NextPhase());
        d.untilOffered(0, meteor);
        d.activate(0, meteor);
        d.passAll();
        attack(d, foe, mine);
        settle(d);
        assertNull(d.onField(1, FILLER), "mélangé dans le Deck");
    }

    @Test
    void terminusBanishesYourLswarmAndBouncesTwoCards() {
        RealDuel d = d();
        CardInstance mine = d.monster("Evilswarm Castor", 0), a = d.monster(FILLER, 1), b = d.setCard("Dark Hole", 1);
        CardInstance trap = d.setCard("Infestation Terminus", 0);
        use(d, trap, mine, a, b);
        assertEquals(ZoneType.BANISHED, zone(d, mine));
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));

        RealDuel e = d();
        e.monster("Evilswarm Castor", 0);
        e.monster(FILLER, 1);
        assertFalse(e.canUse(0, e.setCard("Infestation Terminus", 0)), "il faut 2 cartes adverses");
    }

    // ------------------------------------------------------------------ autres

    @Test
    void apeMagicianStealsADefenseMonsterUntilTheEndPhase() {
        RealDuel d = d();
        CardInstance ape = d.monster("Ape Magician", 0), foe = d.monster("Gene-Warped Warwolf", 1, DEF);
        assertFalse(offered(d, ape), "pas de monstre en main");
        CardInstance fodder = d.hand(FILLER, 0);
        d.activate(0, ape, foe);
        d.passThenPick(fodder);
        assertEquals(0, now(d, foe).controller());
        assertFalse(d.submit(0, new Action.ChangePosition(foe.uid)).accepted(), "position figée");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1, now(d, foe).controller());

        RealDuel e = d();
        CardInstance ape2 = e.monster("Ape Magician", 0, DEF);
        e.monster("Gene-Warped Warwolf", 1, DEF);
        e.hand(FILLER, 0);
        assertFalse(e.canUse(0, ape2), "seulement en Attaque");
    }

    @Test
    void kickfireCountsDestroyedFireMonstersAndBurnsInTheStandbyPhase() {
        RealDuel d = d();
        CardInstance kick = d.setCard("Kickfire", 0);
        kick.setFaceUp(true);
        d.monster("Blazing Inpachi", 0);
        d.monster("Fire Kraken", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        settle(d);
        assertTrue(d.e.viewFor(0).markersOf(kick.uid).toString().contains("2"), () -> d.e.viewFor(0).markersOf(kick.uid).toString());
        assertFalse(offered(d, kick), "seulement en Standby Phase");
        d.untilOffered(0, kick);
        assertEquals(Phase.STANDBY, d.e.state().phase());
        d.activate(0, kick);
        d.passAll();
        assertEquals(8000 - 2000, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, kick));
    }

    @Test
    void bullBladerPreventsDamageAndDestroysTheOpposingMonster() {
        RealDuel d = d();
        CardInstance bull = d.monster("Bull Blader", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(bull.uid, foe.uid));
        fire(d, bull);
        settle(d);
        assertEquals(8000, d.lp(0), "aucun dommage");
        assertEquals(ZoneType.GRAVEYARD, zone(d, bull));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "détruit même si Bull Blader est mort");

        RealDuel e = d();
        CardInstance bull2 = e.monster("Bull Blader", 0);
        e.toBattle(3);
        e.ok(0, new Action.DeclareAttack(bull2.uid, Action.DeclareAttack.DIRECT));
        e.settle();
        assertEquals(8000 - 1600, e.lp(1), "attaque directe : pas d'effet");
    }

    @Test
    void finalGestureCallsATwinAndDestroysTheTargetAtTheEndPhase() {
        RealDuel d = d();
        CardInstance ape = d.monster("Ape Magician", 0), twin = d.grave("Mystical Sheep #2", 0);
        CardInstance card = d.hand("Final Gesture", 0);
        assertFalse(offered(d, card), "aucune copie du même nom");
        CardInstance sheep = d.monster("Mystical Sheep #2", 0);
        use(d, card, sheep);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, twin));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, sheep));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, twin));
        assertNotNull(ape);
    }

    @Test
    void zubabaDestroysTheWeakestMonsterAfterBattleDamage() {
        RealDuel d = d();
        CardInstance zubaba = d.monster("Zubaba Buster", 0), prey = d.monster("Sangan", 1), weak = d.monster("Kuriboh", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(zubaba.uid, prey.uid));
        settle(d);
        assertEquals(8000 - 800, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, weak));
        assertEquals(1000, d.atk(zubaba));
    }

    @Test
    void zubabaDestroysItselfWhenItIsTheWeakest() {
        RealDuel d = d();
        CardInstance zubaba = d.monster("Zubaba Buster", 0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(zubaba.uid, Action.DeclareAttack.DIRECT));
        settle(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, zubaba), "la plus faible ATK face recto du Terrain");
    }

    @Test
    void cattleDriveDrawsOnePerTypeAndStopsOtherSpellsAndTraps() {
        RealDuel d = d();
        d.monster(FILLER, 0);                        // Bête-Guerrier
        d.monster("Sky Scout", 0);                  // Bête Ailée
        CardInstance drive = d.hand("The Big Cattle Drive", 0), pot = d.hand("Pot of Greed", 0);
        use(d, drive);
        assertEquals(3, d.handSize(0), "Pot + 2 cartes");
        assertFalse(offered(d, pot), "aucune autre Magie ce tour");

        RealDuel e = d();
        e.monster(FILLER, 0);
        CardInstance pot2 = e.hand("Pot of Greed", 0), drive2 = e.hand("The Big Cattle Drive", 0);
        use(e, pot2);
        assertFalse(offered(e, drive2), "après une autre Magie du tour");
    }

    @Test
    void bonfireColossusNeedsFireAndDestroysTwoOfYourFireMonsters() {
        RealDuel d = d();
        CardInstance colossus = d.hand("Bonfire Colossus", 0);
        assertFalse(d.submit(0, new Action.ProcedureSummon(colossus.uid, java.util.List.of(), Action.ANY_ZONE)).accepted());
        CardInstance fire = d.monster("Blazing Inpachi", 0);
        d.ok(0, new Action.ProcedureSummon(colossus.uid, java.util.List.of(), Action.ANY_ZONE));
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) d.settleOneForTest();
        trig(d, colossus, fire, colossus);
        assertEquals(ZoneType.GRAVEYARD, zone(d, fire));
        assertEquals(ZoneType.GRAVEYARD, zone(d, colossus));
    }

    @Test
    void oneShotWandBoostsASpellcasterAndDrawsAfterItsBattle() {
        RealDuel d = d();
        CardInstance mage = d.monster("Mystical Elf", 0), foe = d.monster("Sangan", 1, DEF);
        CardInstance wand = d.equip("One-Shot Wand", 0, mage);
        assertEquals(800 + 800, d.atk(mage));
        d.toBattle(3);
        int before = d.handSize(0);
        d.ok(0, new Action.DeclareAttack(mage.uid, foe.uid));
        fire(d, wand);
        d.passAll();
        settle(d);
        assertEquals(before + 1, d.handSize(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wand));
    }

    @Test
    void oneShotWandStillDrawsWhenTheSpellcasterDiesInBattle() {
        RealDuel d = d();
        CardInstance mage = d.monster("Mystical Elf", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance wand = d.equip("One-Shot Wand", 0, mage);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(mage.uid, foe.uid));
        int before = d.handSize(0);
        fire(d, wand);
        d.passAll();
        assertEquals(before + 1, d.handSize(0));
    }

    @Test
    void marchOfTheMonarchsProtectsTributeSummonsAndClosesTheExtraDeck() {
        RealDuel d = d();
        CardInstance march = d.hand("March of the Monarchs", 0);
        use(d, march);
        CardInstance alrescha = d.hand("Constellar Alrescha", 0), pawn = d.monster(FILLER, 0);
        normal(d, 0, alrescha, pawn);
        settle(d);
        CardInstance plain = d.monster(FILLER, 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        settle(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, alrescha), "Invoqué par Sacrifice : indestructible par effet");
        assertEquals(ZoneType.GRAVEYARD, zone(d, plain));
        CardInstance utopia = extra(d, "Number 39: Utopia", 0);
        assertFalse(tryProcedure(d, 0, utopia, d.monster(FILLER, 0), d.monster(FILLER, 0)), "rien depuis l'Extra Deck");
    }

    @Test
    void gairudaGainsAtkOnlyWhileAttackingAMonster() {
        RealDuel d = d();
        CardInstance gairuda = d.monster("Phoenix Beast Gairuda", 0), foe = d.monster("Gene-Warped Warwolf", 1);
        assertEquals(2500, d.atk(gairuda));
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(gairuda.uid, foe.uid));
        settle(d);
        assertEquals(8000 - (2800 - 2000), d.lp(1));
        assertEquals(2500, d.atk(gairuda));
    }

    @Test
    void planetPathfinderFetchesAFieldSpell() {
        RealDuel d = d();
        CardInstance path = d.monster("Planet Pathfinder", 0);
        assertFalse(offered(d, path), "aucune Magie de Terrain dans le Deck");
        CardInstance yami = d.deck("Yami", 0);
        d.activate(0, path);
        d.passThenPick(yami);
        assertEquals(ZoneType.HAND, zone(d, yami));
        assertEquals(ZoneType.GRAVEYARD, zone(d, path));
    }

    @Test
    void humbleSentryRevealsTheHandAndShufflesOneCard() {
        RealDuel d = d();
        CardInstance sentry = d.hand("The Humble Sentry", 0);
        assertFalse(offered(d, sentry), "main vide à part elle");
        CardInstance keep = d.hand(FILLER, 0), junk = d.hand("Dark Hole", 0);
        d.activate(0, sentry);
        d.passThenPick(junk);
        assertEquals(ZoneType.HAND, zone(d, keep));
        assertEquals(1, d.handSize(0));
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals("Dark Hole")));
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void coppeliaAlsoRespondsToAnOpposingBounce() {
        RealDuel d = d();
        CardInstance cop = d.monster("Evilswarm Coppelia", 0), thief = d.monster("Gene-Warped Warwolf", 1);
        CardInstance bounce = d.setCard("Compulsory Evacuation Device", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, bounce, cop);
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, cop));
        trig(d, d.e.state().card(cop.uid), thief);
        assertEquals(0, now(d, thief).controller());
    }

    @Test
    void thunderbirdUsedInTheStandbyPhaseWaitsForTheNextOne() {
        RealDuel d = d();
        CardInstance bird = d.monster("Evilswarm Thunderbird", 0);
        CardInstance mst = d.setCard("Mystical Space Typhoon", 1), other = d.setCard("Dark Hole", 0);
        d.advanceTo(3, Phase.MAIN1);
        for (int i = 0; i < 200 && !(d.e.state().turnNumber() == 4 && d.e.state().phase() == Phase.STANDBY); i++) {
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            else d.settleOneForTest();
        }
        assertEquals(Phase.STANDBY, d.e.state().phase());
        d.untilOffered(1, mst);
        d.activate(1, mst, other);
        d.untilOffered(0, bird);
        d.activate(0, bird);
        d.passAll();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, bird), "pas à la Standby Phase en cours");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bird));
    }

    @Test
    void pandemicAlsoStopsTraps() {
        RealDuel d = d();
        CardInstance castor = d.monster("Evilswarm Castor", 0), foe = d.monster(FILLER, 1);
        CardInstance armor = d.setCard("Sakuretsu Armor", 1), pandemic = d.setCard("Infestation Pandemic", 0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(castor.uid, foe.uid));
        d.untilOffered(1, armor);
        d.activate(1, armor, castor);
        d.untilOffered(0, pandemic);
        d.activate(0, pandemic);
        settle(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, castor));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "l'attaque a bien eu lieu");
    }

    @Test
    void cattleDriveAlsoStopsYourSetTraps() {
        RealDuel d = d();
        d.monster(FILLER, 0);
        CardInstance trap = d.setCard("Compulsory Evacuation Device", 0);
        use(d, d.hand("The Big Cattle Drive", 0));
        assertFalse(offered(d, trap));
        d.advanceTo(4, Phase.MAIN1);
        d.untilOffered(0, trap);
    }

    @Test
    void finalGestureTwinIsNegated() {
        RealDuel d = d();
        CardInstance twin = d.grave("Sangan", 0), sangan = d.monster("Sangan", 0);
        use(d, d.hand("Final Gesture", 0), sangan);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, twin));
        assertTrue(negated(d, now(d, twin)));
    }
}
