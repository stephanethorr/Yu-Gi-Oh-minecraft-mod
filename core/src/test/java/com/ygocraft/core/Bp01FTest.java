package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** BP01 lot F : Constellar / Evilswarm de DT07, cartes REDU et deux promos. */
class Bp01FTest {
    static RealDuel main(int turn) {
        RealDuel d = turn(turn);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static CardInstance xyz(RealDuel d, String name, int p, String... units) {
        CardInstance x = d.summonedMonster(name, p);
        for (String u : units) d.e.state().moveCard(d.hand(u, p), ZoneType.OVERLAY, p, x.uid);
        return x;
    }

    /** Active un effet de Xyz : détache le premier Matériel (coût), puis passe la chaîne. */
    private static void detaching(RealDuel d, int p, CardInstance x, CardInstance... targets) {
        d.activate(p, x, targets);
        var q = (PendingDecision.SelectCards) d.decision();
        d.ok(q.player(), new Action.Select(List.of(q.candidates().getFirst())));
    }

    private static int units(RealDuel d, CardInstance x) { return now(d, x).overlayUnits().size(); }

    private static ZoneType z(RealDuel d, CardInstance c) { return zone(d, c); }

    private static int level(RealDuel d, CardInstance c) { return d.e.effectiveLevel(now(d, c)); }

    private static boolean legal(String xyz, String a, String b) {
        return MaterialRules.xyz(RealDuel.card(xyz), List.of(RealDuel.card(a), RealDuel.card(b)));
    }

    /** L'adversaire détruit ces monstres avec Dark Hole (main du joueur 1, pendant le tour 2). */
    private static void darkHole(RealDuel d) {
        d.activate(1, d.hand("Dark Hole", 1));
        d.passAll();
    }

    // ------------------------------------------------------------------ Constellar

    @Test
    void sheratanSearchesAConstellarMonsterWhenNormalSummoned() {
        RealDuel d = main(1);
        CardInstance s = d.hand("Constellar Sheratan", 0);
        CardInstance wanted = d.deck("Constellar Kaus", 0);
        d.deck("Constellar Star Chart", 0);               // pas un monstre
        normal(d, 0, s);
        fire(d, s);
        d.settle();
        assertEquals(ZoneType.HAND, z(d, wanted));
    }

    @Test
    void zubeneschamaliSearchesOnSpecialSummonToo() {
        RealDuel d = main(1);
        CardInstance zub = d.hand("Constellar Zubeneschamali", 0);
        CardInstance wanted = d.deck("Constellar Kaus", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.e.state().moveCard(zub, ZoneType.GRAVEYARD, 0, -1);
        d.activate(0, reborn, now(d, zub));
        d.passAll();
        fire(d, zub);
        d.settle();
        assertEquals(ZoneType.HAND, z(d, wanted));
    }

    @Test
    void aldebaranSummonsALevel3ConstellarFromHand() {
        RealDuel d = main(1);
        CardInstance a = d.hand("Constellar Aldebaran", 0);
        CardInstance three = d.hand("Constellar Sheratan", 0);
        CardInstance four = d.hand("Constellar Algiedi", 0);
        normal(d, 0, a);
        fire(d, a);
        d.settle();                                        // seul Sheratan est de Niveau 3 (puis sa recherche est refusée)
        assertEquals(ZoneType.MONSTER_ZONE, z(d, three));
        assertEquals(ZoneType.HAND, z(d, four));
    }

    @Test
    void algiediSummonsALevel4ConstellarAndVirgoALevel5InDefense() {
        RealDuel d = main(1);
        CardInstance a = d.hand("Constellar Algiedi", 0);
        CardInstance four = d.hand("Constellar Pollux", 0);
        d.hand("Constellar Sheratan", 0);
        normal(d, 0, a);
        fire(d, a);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, four));

        d = main(3);
        CardInstance v = d.hand("Constellar Virgo", 0);
        CardInstance five = d.hand("Constellar Zubeneschamali", 0);
        normal(d, 0, v, d.monster("Beaver Warrior", 0));
        fire(d, v);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, five));
        assertEquals(DEF, now(d, five).position());
    }

    @Test
    void virgoHasNothingToOfferWithoutALevel5() {
        RealDuel d = main(1);
        CardInstance v = d.hand("Constellar Virgo", 0);
        d.hand("Constellar Sheratan", 0);
        normal(d, 0, v, d.monster("Beaver Warrior", 0));
        d.settle();
        assertEquals(1, d.e.state().player(0).monsters().size());
    }

    @Test
    void polluxGivesOneExtraConstellarNormalSummonTheTurnItIsSummoned() {
        RealDuel d = main(1);
        CardInstance pollux = d.hand("Constellar Pollux", 0);
        CardInstance other = d.hand("Beaver Warrior", 0);
        CardInstance twin = d.hand("Constellar Pollux", 0);
        CardInstance third = d.hand("Constellar Kaus", 0);
        normal(d, 0, pollux);
        d.settle();
        assertFalse(tryNormal(d, 0, other), "pas un Constellar");
        assertTrue(tryNormal(d, 0, twin));
        d.settle();
        assertFalse(tryNormal(d, 0, third), "une seule fois par tour");
    }

    @Test
    void polluxAlreadyOnTheFieldGivesNothing() {
        RealDuel d = main(3);
        d.monster("Constellar Pollux", 0);
        CardInstance a = d.hand("Constellar Kaus", 0), b = d.hand("Constellar Sheratan", 0);
        normal(d, 0, a);
        d.settle();
        assertFalse(tryNormal(d, 0, b));
    }

    @Test
    void hyadesTurnsEveryOpposingMonsterToFaceUpDefense() {
        assertTrue(legal("Constellar Hyades", "Constellar Sheratan", "Constellar Aldebaran"));
        assertFalse(legal("Constellar Hyades", "Constellar Sheratan", "Beaver Warrior"));
        RealDuel d = main(1);
        CardInstance h = xyz(d, "Constellar Hyades", 0, "Constellar Sheratan", "Constellar Aldebaran");
        CardInstance foe = d.monster("Beaver Warrior", 1), hidden = d.monster("Beaver Warrior", 1, DOWN);
        detaching(d, 0, h);
        d.settle();
        assertEquals(DEF, now(d, foe).position());
        assertEquals(DEF, now(d, hidden).position());
        assertEquals(1, units(d, h));
        assertFalse(d.canUse(0, h), "une fois par tour, et plus rien à changer");
    }

    @Test
    void pleiadesBouncesACardAlsoDuringTheOpponentsTurn() {
        assertTrue(legal("Constellar Pleiades", "Constellar Virgo", "Constellar Zubeneschamali"));
        RealDuel d = main(2);
        CardInstance p = xyz(d, "Constellar Pleiades", 0, "Constellar Virgo", "Constellar Zubeneschamali");
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.ok(1, new Action.NextPhase());
        d.untilOffered(0, p);
        detaching(d, 0, p, foe);
        d.settle();
        assertEquals(ZoneType.HAND, z(d, foe));
        assertEquals(1, units(d, p));
    }

    @Test
    void starChartDrawsWhenAConstellarXyzIsSpecialSummoned() {
        RealDuel d = main(1);
        field(d, "Constellar Star Chart", 0);
        CardInstance a = d.monster("Constellar Sheratan", 0), b = d.monster("Constellar Aldebaran", 0);
        CardInstance h = extra(d, "Constellar Hyades", 0);
        int before = d.handSize(0);
        d.ok(0, new Action.ProcedureSummon(h.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(List.of(0)));
        fire(d, d.e.state().allCards().stream().filter(c -> c.data.name().equals("Constellar Star Chart")).findFirst().orElseThrow());
        d.settle();
        assertEquals(before + 1, d.handSize(0));
    }

    @Test
    void kausRaisesAndLowersConstellarLevelsTwicePerTurn() {
        RealDuel d = main(1);
        CardInstance kaus = d.monster("Constellar Kaus", 0);
        CardInstance s = d.monster("Constellar Sheratan", 0);
        d.monster("Beaver Warrior", 0);
        d.activate(0, kaus, s);
        option(d, 0);
        d.settle();
        assertEquals(4, level(d, s));
        d.activate(0, kaus, kaus);
        option(d, 1);
        d.settle();
        assertEquals(3, level(d, kaus));
        assertFalse(d.canUse(0, kaus), "deux fois par tour au plus");
        d.advanceTo(3, com.ygocraft.engine.phase.Phase.MAIN1);
        assertEquals(4, level(d, s), "le changement de Niveau reste");
        assertTrue(d.canUse(0, kaus));
    }

    // ------------------------------------------------------------------ Evilswarm

    @Test
    void zahakDestroysASpecialSummonedBigMonsterWhenTheOpponentKillsIt() {
        RealDuel d = main(2);
        CardInstance zahak = d.monster("Evilswarm Zahak", 0);
        darkHole(d);
        d.settle();                                        // aucune cible : rien ne bloque
        assertEquals(ZoneType.GRAVEYARD, z(d, zahak));

        d = main(2);
        zahak = d.monster("Evilswarm Zahak", 0);
        CardInstance big = xyz(d, "Constellar Pleiades", 1);            // Xyz : pas de Niveau
        CardInstance zub = d.monster("Constellar Zubeneschamali", 1);   // Posé normalement : pas Invoqué Spécialement
        CardInstance raigeki = d.setCard("Raigeki Break", 1), fee = d.hand("Beaver Warrior", 1);
        d.activate(1, raigeki, zahak);
        d.passThenPick(fee);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, big));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, zub));
    }

    @Test
    void ketosAndOlanternTributeThemselvesToDestroy() {
        RealDuel d = main(1);
        CardInstance ketos = d.monster("Evilswarm Ketos", 0), lantern = d.monster("Evilswarm O'lantern", 0);
        CardInstance trap = d.setCard("Mirror Force", 1), foe = d.monster("Beaver Warrior", 1);
        d.activate(0, ketos, trap);
        d.passAll();
        d.activate(0, lantern, foe);
        d.passAll();
        for (CardInstance c : List.of(ketos, trap, lantern, foe)) assertEquals(ZoneType.GRAVEYARD, z(d, c));
    }

    @Test
    void mandragoraSummonsItselfOnlyWhenOutnumbered() {
        RealDuel d = main(1);
        CardInstance m = d.hand("Evilswarm Mandragora", 0);
        assertFalse(tryProcedure(d, 0, m));
        d.monster("Beaver Warrior", 1);
        procedure(d, 0, m);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, m));
    }

    @Test
    void hraesvelgFlipReturnsAnOpposingFaceUpCard() {
        RealDuel d = main(3);
        CardInstance h = d.monster("Evilswarm Hraesvelg", 0, DOWN);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.ok(0, new Action.FlipSummon(h.uid));
        fire(d, h, foe);
        d.settle();
        assertEquals(ZoneType.HAND, z(d, foe));
    }

    @Test
    void nightmareFlipsTheOpponentsSpecialSummonFaceDown() {
        RealDuel d = main(2);
        CardInstance n = xyz(d, "Evilswarm Nightmare", 0, "Evilswarm Ketos", "Evilswarm Zahak");
        CardInstance g = d.grave("Beaver Warrior", 1);
        d.activate(1, d.hand("Monster Reborn", 1), g);
        d.passAll();
        fire(d, n);
        d.settle();
        assertEquals(DOWN, now(d, g).position());
        assertEquals(1, units(d, n));
    }

    @Test
    void bahamutNeedsLswarmMaterialsAndStealsForADiscard() {
        assertTrue(legal("Evilswarm Bahamut", "Evilswarm Ketos", "Evilswarm Zahak"));
        assertFalse(legal("Evilswarm Bahamut", "Evilswarm Ketos", "Constellar Kaus"));
        RealDuel d = main(1);
        CardInstance b = xyz(d, "Evilswarm Bahamut", 0, "Evilswarm Ketos", "Evilswarm Zahak");
        CardInstance foe = d.monster("Beaver Warrior", 1);
        assertFalse(d.canUse(0, b), "aucun « lswarm » à défausser");
        CardInstance fodder = d.hand("Evilswarm O'lantern", 0);
        detaching(d, 0, b, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, fodder));
        assertEquals(0, now(d, foe).controller());
    }

    @Test
    void infestationInfectionSwapsAnLswarm() {
        RealDuel d = main(1);
        CardInstance trap = field(d, "Infestation Infection", 0);
        assertFalse(d.canUse(0, trap), "rien à remélanger");
        d.hand("Evilswarm Ketos", 0);
        CardInstance wanted = d.deck("Evilswarm Zahak", 0);
        d.activate(0, trap);
        d.settle();                                        // coût : Ketos ; recherche : le premier « lswarm » proposé
        assertEquals(1, d.e.state().player(0).hand().size());
        assertTrue(d.e.state().player(0).hand().getFirst().data.name().contains("lswarm"));
        assertNotNull(wanted);
        assertFalse(d.canUse(0, trap), "une fois par tour");
    }

    // ------------------------------------------------------------------ cas limites

    /** Le joueur 1 détruit {@code victim} avec Raigeki Break (tour 2). */
    private static void breakIt(RealDuel d, int p, CardInstance victim) {
        CardInstance r = d.setCard("Raigeki Break", p), fee = d.hand("Beaver Warrior", p);
        d.activate(p, r, victim);
        d.passThenPick(fee);
    }

    @Test
    void zahakKillsABigSpecialSummonAfterAnEffectOrABattle() {
        RealDuel d = main(2);
        CardInstance zahak = d.monster("Evilswarm Zahak", 0);
        CardInstance skull = d.grave("Summoned Skull", 1);
        d.activate(1, d.hand("Monster Reborn", 1), skull);
        d.settle();
        breakIt(d, 1, zahak);
        fire(d, zahak, now(d, skull));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, skull));

        d = main(2);
        zahak = d.monster("Evilswarm Zahak", 0);
        skull = d.grave("Summoned Skull", 1);
        d.activate(1, d.hand("Monster Reborn", 1), skull);
        d.settle();
        attack(d, now(d, skull), zahak);
        d.passAll();
        fire(d, zahak, now(d, skull));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, skull));
    }

    @Test
    void zahakStaysQuietWhenItsOwnControllerDestroysIt() {
        RealDuel d = main(1);
        CardInstance zahak = d.monster("Evilswarm Zahak", 0);
        CardInstance skull = d.grave("Summoned Skull", 1);
        d.e.state().moveCard(skull, ZoneType.MONSTER_ZONE, 1, 0);
        breakIt(d, 0, zahak);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, skull));
    }

    @Test
    void imairukaDrawsOnlyWhenTheMilledCardIsAWaterMonster() {
        for (String top : List.of("7 Colored Fish", "Summoned Skull")) {
            RealDuel d = main(2);
            CardInstance i = d.monster("Imairuka", 0);
            for (CardInstance c : List.copyOf(d.e.state().player(0).deck())) d.e.state().moveCard(c, ZoneType.BANISHED, 0, -1);
            CardInstance first = d.deck(top, 0);
            d.deck("Beaver Warrior", 0);
            breakIt(d, 1, i);
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, z(d, first), top);
            assertEquals(top.equals("7 Colored Fish") ? 1 : 0, d.handSize(0), top);
        }
    }

    @Test
    void dustKnightChoosesOnlyEarthMonsters() {
        RealDuel d = main(3);
        CardInstance k = d.monster("Dust Knight", 0, DOWN);
        d.deck("Summoned Skull", 0);
        d.ok(0, new Action.FlipSummon(k.uid));
        var q = untilQuestion(d);
        assertTrue(q.candidates().stream().allMatch(u -> d.e.state().card(u).data.monster().attribute() == com.ygocraft.engine.card.Attribute.EARTH));
    }

    @Test
    void ketosFizzlesIfTheTargetLeaves() {
        RealDuel d = main(1);
        CardInstance ketos = d.monster("Evilswarm Ketos", 0);
        CardInstance trap = d.setCard("Raigeki Break", 1), fee = d.hand("Beaver Warrior", 1);
        d.activate(0, ketos, trap);
        d.activate(1, trap, d.monster("Beaver Warrior", 0));
        d.passThenPick(fee);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, ketos));
        assertEquals(ZoneType.GRAVEYARD, z(d, trap));
    }

    @Test
    void nightmareIgnoresItsOwnControllersSpecialSummons() {
        RealDuel d = main(1);
        CardInstance n = xyz(d, "Evilswarm Nightmare", 0, "Evilswarm Ketos", "Evilswarm Zahak");
        CardInstance g = d.grave("Beaver Warrior", 0);
        d.activate(0, d.hand("Monster Reborn", 0), g);
        d.settle();
        assertEquals(2, units(d, n));
        assertEquals(ATK, now(d, g).position());
    }

    @Test
    void hyadesWithoutMaterialsCannotAct() {
        RealDuel d = main(1);
        CardInstance h = xyz(d, "Constellar Hyades", 0);
        d.monster("Beaver Warrior", 1);
        assertFalse(d.canUse(0, h));
    }

    @Test
    void kausCannotBeASynchroMaterial() {
        RealDuel d = main(1);
        CardInstance kaus = d.monster("Constellar Kaus", 0), tuner = d.monster("Junk Synchron", 0);
        CardInstance s = extra(d, "Stardust Dragon", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(s, kaus, tuner)).accepted());
    }

    // ------------------------------------------------------------------ REDU et promos

    @Test
    void swordBreakerDestroysTheDeclaredType() {
        assertTrue(legal("Sword Breaker", "Summoned Skull", "Summoned Skull"));
        RealDuel d = main(3);
        CardInstance s = xyz(d, "Sword Breaker", 0, "Summoned Skull", "Summoned Skull");
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        detaching(d, 0, s);
        option(d, com.ygocraft.engine.card.MonsterRace.DRAGON.ordinal());
        d.settle();
        attack(d, s, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, s));
        assertEquals(8000, d.lp(0), "détruit avant le calcul des dommages");
    }

    @Test
    void uniflorasSummonsABeastThatCannotAttack() {
        RealDuel d = main(3);
        CardInstance u = d.monster("Uniflora, Mystical Beast of the Forest", 0);
        CardInstance beast = d.grave("Des Koala", 0);
        CardInstance other = d.grave("Summoned Skull", 0);
        assertFalse(d.canUse(0, u), "un monstre qui n'est pas Bête au Cimetière");
        d.e.state().moveCard(now(d, other), ZoneType.BANISHED, 0, -1);
        d.activate(0, u);
        d.passAll();
        d.choose(beast);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, beast));
        assertEquals(ZoneType.GRAVEYARD, z(d, u));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(beast.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void imairukaMillsAndDrawsForAWaterMonster() {
        RealDuel d = main(2);
        CardInstance i = d.monster("Imairuka", 0);
        CardInstance water = onDeck(d, "7 Colored Fish", 0);
        int before = d.handSize(0);
        darkHole(d);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, i));
        assertEquals(before + (d.e.state().card(water.uid).zone() == ZoneType.GRAVEYARD ? 1 : 0), d.handSize(0));
        assertEquals(1, d.graveSize(0) - 1, "Imairuka et la carte du dessus");
    }

    @Test
    void dustKnightSendsAnEarthMonsterWhenFlipped() {
        RealDuel d = main(3);
        CardInstance k = d.monster("Dust Knight", 0, DOWN);
        d.ok(0, new Action.FlipSummon(k.uid));
        d.settle();
        assertEquals(2, d.graveSize(0) + 1, "un monstre TERRE envoyé");
    }

    @Test
    void infernityGeneralRevivesTwoSmallInfernitiesNegated() {
        RealDuel d = main(1);
        CardInstance g = d.grave("Infernity General", 0);
        CardInstance a = d.grave("Infernity Necromancer", 0), b = d.grave("Infernity Beetle", 0);
        CardInstance inHand = d.hand("Beaver Warrior", 0);
        assertFalse(d.canUse(0, g), "main non vide");
        d.e.state().moveCard(inHand, ZoneType.DECK, 0, -1);
        d.activate(0, g, a, b);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, g));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, b));
        d.grave("Infernity Beetle", 0);
        assertFalse(d.canUse(0, now(d, a)), "effets annulés : Necromancer ne ranime rien");
    }

    @Test
    void gustavMaxBurnsFor2000() {
        assertFalse(legal("Superdreadnought Rail Cannon Gustav Max", "Beaver Warrior", "Beaver Warrior"), "Niveau 10 requis");
        RealDuel d = main(1);
        CardInstance g = xyz(d, "Superdreadnought Rail Cannon Gustav Max", 0, "Beaver Warrior", "Beaver Warrior");
        detaching(d, 0, g);
        d.settle();
        assertEquals(6000, d.lp(1));
        assertFalse(d.canUse(0, g));
    }

    @Test
    void infestationInfectionIsAQuickEffect() {
        RealDuel d = main(2);                              // tour de l'adversaire
        CardInstance trap = field(d, "Infestation Infection", 0);
        d.hand("Evilswarm Ketos", 0);
        d.deck("Evilswarm Zahak", 0);
        d.activate(1, d.hand("Pot of Greed", 1));
        d.windowFor(0);
        assertTrue(d.canUse(0, trap), "effet rapide, sur le tour adverse");
        d.activate(0, trap);
        d.settle();
        assertEquals(1, d.e.state().player(0).hand().size());
    }

}
