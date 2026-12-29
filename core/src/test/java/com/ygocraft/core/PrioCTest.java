package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Primal Origin, lot C. */
class PrioCTest {
    private static final String BLUE = "Blue-Eyes White Dragon", SKULL = "Summoned Skull", HIRUME = "Bujin Hirume", YAMATO = "Bujin Yamato",
            AUGUSTUS = "Gladiator Beast Augustus", AMA = "Bujinki Amaterasu", INCIDENT = "Bujincident", SINYOU = "Bujingi Sinyou",
            SUSANOWO = "Bujintei Susanowo", BROTHERS = "Noble Knight Brothers", EACHTAR = "Noble Knight Eachtar",
            TABLE = "Noble Knights of the Round Table", AVALON = "Avalon", SHOGI = "Shogi Knight", SPHERE = "Heliosphere Dragon",
            PRINCESS = "Beautunaful Princess", SCRIPTURE = "Forbidden Scripture", HORROR = "Hundred-Footed Horror",
            NEROKIUS = "Gladiator Beast Nerokius", GAWAYN = "Noble Knight Gawayn", MEDRAUT = "Noble Knight Medraut",
            PEREDUR = "Noble Knight Peredur", DRYSTAN = "Noble Knight Drystan", BORZ = "Noble Knight Borz", ARFE = "Noble Arms - Arfeudutyr",
            CALIBURN = "Noble Arms - Caliburn", ART = "Noble Knight Artorigus", LAUND = "Ignoble Knight of Black Laundsallyn";

    private static CardInstance xyz(RealDuel d, String name, int p, String... units) {
        CardInstance x = d.monster(name, p);
        x.markProperlySummoned();
        for (String u : units) d.e.state().moveCard(d.grave(u, p), ZoneType.OVERLAY, p, x.uid);
        return x;
    }

    private static boolean offersHand(RealDuel d, CardInstance c) { return d.canUse(0, c); }

    @Test void hirumeOnlySummonsByBanishingABujinAndDiscardsWhenTheOpponentDestroysIt() {
        RealDuel d = turn(3);
        emptyHand(d, 0); emptyHand(d, 1);
        CardInstance h = d.hand(HIRUME, 0);
        d.grave(HIRUME, 0);
        assertFalse(tryNormal(d, 0, h));
        assertFalse(tryProcedure(d, 0, h), "Hirume seule au Cimetière : pas un coût");
        CardInstance y = d.grave(YAMATO, 0);
        procedure(d, 0, h, y);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, h));
        assertEquals(ZoneType.BANISHED, zone(d, y));
        d.hand(SKULL, 0); d.hand(BLUE, 1);
        d.endTurn();
        CardInstance rai = d.hand("Raigeki", 1);
        d.activate(1, rai);
        fire(d, h);
        d.settle();
        assertEquals(0, d.handSize(0));
        assertEquals(0, d.handSize(1) - 1, "la pioche du tour puis la défausse");
    }

    @Test void augustusSwapsInByAGladiatorThenCallsFromHandAndShufflesItAtTheEndPhase() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance laquari = d.monster("Gladiator Beast Laquari", 0);
        CardInstance aug = onDeck(d, AUGUSTUS, 0);
        CardInstance other = d.hand("Gladiator Beast Bestiari", 0);
        d.monster("Battle Ox", 1);
        d.toBattle(3);
        attack(d, laquari, d.e.state().player(1).monsters().getFirst());
        toTriggerOf(d, laquari);
        fire(d, laquari);
        pick(d, aug);
        fire(d, aug);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
        assertTrue(now(d, other).position().isDefense());
        d.endTurn();
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(k -> k.data.name().equals("Gladiator Beast Bestiari")), "mélangée à l'End Phase");
    }

    private static void toTriggerOf(RealDuel d, CardInstance c) {
        for (int i = 0; i < 60; i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == c.uid) return;
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(0, new Action.NextPhase()); else d.settleOneForTest();
        }
        fail("pas de déclencheur");
    }

    @Test void nerokiusNeedsThreeGladiatorsSurvivesBattleAndSwapsIntoTwo() {
        RealDuel d = turn(3);
        CardInstance n = extra(d, NEROKIUS, 0);
        CardInstance a = d.monster("Gladiator Beast Laquari", 0), b = d.monster("Gladiator Beast Bestiari", 0);
        assertFalse(tryProcedure(d, 0, n, a, b));
        CardInstance c = d.monster("Gladiator Beast Darius", 0);
        procedure(d, 0, n, a, b, c);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, n));
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(k -> k.data.name().equals("Gladiator Beast Laquari")));
        CardInstance foe = d.monster("Obelisk the Tormentor", 1);
        CardInstance mirror = d.setCard("Mirror Force", 1);
        d.toBattle(3);
        attack(d, n, foe);
        d.windowFor(1);
        assertFalse(d.canUse(1, mirror), "aucune activation pendant son attaque");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, n), "indestructible au combat");
        for (int i = 0; i < 40 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) {
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(0, new Action.NextPhase());
            else d.settleOneForTest();
        }
        fire(d, n);
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, n));
        assertEquals(2, d.e.state().player(0).monsters().size());
    }

    @Test void amaterasuSummonsOnYourTurnAndRecoversOnTheirs() {
        RealDuel d = turn(3);
        CardInstance x = xyz(d, AMA, 0, SKULL, SKULL);
        CardInstance low = d.banished(YAMATO, 0);
        CardInstance high = d.banished(BLUE, 0);
        d.activate(0, x, "sun_summon", low);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, low));
        assertTrue(d.offer(0, x, "sun_hand").isEmpty());
        d.endTurn();
        CardInstance low2 = d.banished(YAMATO, 0);
        for (int i = 0; i < 10 && d.offer(0, x, "sun_hand").isEmpty(); i++)
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(1, new Action.NextPhase()); else d.settleOneForTest();
        d.activate(0, x, "sun_hand", low2);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, low2));
        assertEquals(ZoneType.BANISHED, zone(d, high));
    }

    @Test void bujincidentBouncesLocksSummonsAndReturnsOnTheSecondEndPhase() {
        RealDuel d = turn(3);
        emptyHand(d, 0); emptyHand(d, 1);
        CardInstance x = xyz(d, SUSANOWO, 0, SKULL);
        CardInstance foe = d.monster(BLUE, 1);
        CardInstance t = d.setCard(INCIDENT, 0);
        CardInstance mat = d.grave(YAMATO, 0);
        d.activate(0, t, x);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, x));
        assertEquals(ZoneType.HAND, zone(d, foe));
        CardInstance y = d.hand("Gemini Elf", 0);
        assertFalse(tryNormal(d, 0, y), "aucune Invocation");
        CardInstance theirs = d.hand("Gemini Elf", 1);
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(tryNormal(d, 1, theirs), "même l'adversaire");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, x));
        toReturnTrigger(d, t);
        fire(d, t, mat);
        assertEquals(1, d.e.state().chain().size(), "un vrai maillon de chaîne");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
        assertEquals(ZoneType.OVERLAY, zone(d, mat));
        assertTrue(tryNormal(d, 1, theirs), "restriction terminée");
    }

    private static void toReturnTrigger(RealDuel d, CardInstance trap) {
        for (int i = 0; i < 60; i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == trap.uid) return;
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            else d.settleOneForTest();
        }
        fail("retour jamais proposé ; " + d.decision());
    }

    private static RealDuel bujincidentDone(CardInstance[] out) {
        RealDuel d = turn(3);
        emptyHand(d, 0); emptyHand(d, 1);
        CardInstance x = xyz(d, SUSANOWO, 0, SKULL);
        d.monster(BLUE, 1);
        out[0] = d.setCard(INCIDENT, 0);
        out[1] = x;
        d.activate(0, out[0], x);
        d.settle();
        return d;
    }

    @Test void bujincidentReturnCanBeAnsweredAndTheTargetMayLeaveBeforeResolution() {
        CardInstance[] c = new CardInstance[2];
        RealDuel d = bujincidentDone(c);
        CardInstance mat = d.grave(YAMATO, 0);
        CardInstance crow = d.hand("D.D. Crow", 1);
        d.advanceTo(5, Phase.MAIN1);
        toReturnTrigger(d, c[0]);
        fire(d, c[0], mat);
        d.windowFor(1);
        d.activate(1, crow, mat);                   // en chaîne : la cible est bannie
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, mat));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c[1]), "le monstre revient sans Matériel");
        assertEquals(0, now(d, c[1]).overlayUnits().size());
    }

    @Test void bujincidentReturnsEvenWithoutABujinToTarget() {
        CardInstance[] c = new CardInstance[2];
        RealDuel d = bujincidentDone(c);
        d.advanceTo(5, Phase.MAIN1);
        toReturnTrigger(d, c[0]);
        fire(d, c[0]);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c[1]));
    }

    @Test void sinyouFromGraveyardAddsTheOpponentsAtkAndHalvesTheDamage() {
        RealDuel d = turn(3);
        CardInstance mine = d.monster(YAMATO, 0);
        CardInstance foe = d.monster(BLUE, 1);
        CardInstance s = d.grave(SINYOU, 0);
        d.toBattle(3);
        attack(d, mine, foe);
        for (int i = 0; i < 10 && d.offer(0, s).isEmpty(); i++) d.settleOneForTest();
        d.activate(0, s);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, s));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(8000 - (1800 + 3000 - 3000) / 2, d.lp(1));
        assertEquals(1800, d.atk(mine), "le bonus finit avec la Damage Step");
    }

    @Test void brothersNeedExactlyThreeNobleKnightsToAttackAndSummonTwo() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance b = d.hand(BROTHERS, 0);
        CardInstance g = d.hand(GAWAYN, 0), m = d.hand(MEDRAUT, 0);
        d.monster(SKULL, 1);
        normal(d, 0, b);
        fire(d, b);
        pick(d, g, m);
        d.settle();
        assertEquals(3, d.e.state().player(0).monsters().size());
        CardInstance skull = d.hand(SKULL, 0);
        assertFalse(tryNormal(d, 0, skull), "Invocation Normale déjà faite");
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(b.uid, d.e.state().player(1).monsters().getFirst().uid));
    }

    @Test void brothersCannotAttackWithoutExactlyThreeKnights() {
        RealDuel d = turn(3);
        CardInstance b = d.monster(BROTHERS, 0);
        d.monster(GAWAYN, 0);
        CardInstance foe = d.monster(SKULL, 1);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(b.uid, foe.uid)).accepted());
    }

    @Test void brothersShuffleThreeCardsAndDraw() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance b = d.monster(BROTHERS, 0);
        CardInstance x = d.grave(GAWAYN, 0), y = d.grave(ARFE, 0), z = d.grave(TABLE, 0);
        d.activate(0, b, x, y, z);
        d.settle();
        assertEquals(1, d.handSize(0));
        assertEquals(0, d.graveSize(0));
    }

    @Test void eachtarSummonsFromHandAndGraveyardOncePerTurnBySacrificingKnights() {
        RealDuel d = turn(3);
        CardInstance h = d.hand(EACHTAR, 0), g = d.grave(EACHTAR, 0);
        d.grave(GAWAYN, 0); d.grave(MEDRAUT, 0); d.grave(PEREDUR, 0); d.grave(DRYSTAN, 0);
        assertTrue(d.canUse(0, h));
        assertTrue(d.offer(0, g, "grave_eachtar#grave").isPresent(), "bouton Cimetière");
        d.activate(0, g);
        choose(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        assertFalse(d.canUse(0, h), "1 fois par tour, partagé main/Cimetière");
    }

    private static void choose(RealDuel d) { d.settle(); }

    @Test void eachtarMaterialProtectsANobleKnightXyzSummon() {
        RealDuel d = turn(3);
        CardInstance e = d.monster(EACHTAR, 0);
        CardInstance other = d.monster(EACHTAR, 0);
        CardInstance x = extra(d, "Sacred Noble Knight of King Artorigus", 0);
        CardInstance solemn = d.setCard("Solemn Judgment", 1);
        d.ok(0, SynchroTest.summonOf(x, e, other));
        if (d.decision() instanceof PendingDecision.SelectCards q) d.ok(q.player(), new Action.Select(List.of(0)));
        assertFalse(d.canUse(1, solemn), "rien à la suite de l'Invocation");
    }

    @Test void roundTableUnlocksEffectsByDifferentNames() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance t = d.hand(TABLE, 0);
        d.activate(0, t);
        d.settle();
        d.grave(GAWAYN, 0); d.grave(MEDRAUT, 0);
        CardInstance inDeck = onDeck(d, PEREDUR, 0);
        d.ok(0, new Action.NextPhase());
        d.advanceTo(3, Phase.END);
        assertTrue(d.offer(0, t, "t_send").isPresent(), "3 noms : table comprise");
        assertTrue(d.offer(0, t, "t_draw").isEmpty());
        d.activate(0, t, "t_send");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, inDeck));
        assertTrue(d.offer(0, t, "t_send").isEmpty(), "1 fois par tour");
        assertTrue(d.offer(0, t, "t_call").isEmpty(), "4 noms seulement");
    }

    @Test void roundTableSixNamesCallsAndEquips() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance t = d.hand(TABLE, 0);
        d.activate(0, t);
        d.settle();
        for (String n : List.of(GAWAYN, MEDRAUT, PEREDUR, DRYSTAN, BORZ)) d.grave(n, 0);
        CardInstance m = d.hand(ART, 0), arm = d.hand(ARFE, 0);
        d.advanceTo(3, Phase.END);
        d.activate(0, t, "t_call");
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards q && q.candidates().contains(arm.uid)); i++) d.settleOneForTest();
        pick(d, arm);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
        assertEquals(m.uid, now(d, arm).equippedToUid(), "Armes Nobles équipée depuis la main");
    }

    @Test void avalonNeedsArtorigusAndLaundsallynAndWipesTheField() {
        RealDuel d = turn(3);
        CardInstance a = d.setCard(AVALON, 0);
        CardInstance foe = d.monster(BLUE, 1);
        CardInstance[] g = {d.grave(GAWAYN, 0), d.grave(MEDRAUT, 0), d.grave(PEREDUR, 0), d.grave(ART, 0), d.grave(DRYSTAN, 0)};
        assertFalse(d.canUse(0, a), "pas de Laundsallyn");
        CardInstance l = d.grave(LAUND, 0);
        assertFalse(d.submit(0, new Action.Activate(a.uid, "activate", List.of(g[0].uid, g[1].uid, g[2].uid, g[3].uid, g[4].uid))).accepted());
        d.activate(0, a, g[0], g[1], g[2], g[3], l);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.BANISHED, zone(d, l));
    }

    @Test void shogiKnightDestroysATrapAndSummonsAnEarthLevel3() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance s = d.hand(SHOGI, 0);
        CardInstance trap = d.setCard("Mirror Force", 1);
        CardInstance other = d.hand("Shogi Knight", 0);
        normal(d, 0, s);
        fire(d, s, trap);
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) d.settleOneForTest();
        fire(d, s);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
    }

    @Test void shogiKnightLeavesASetSpellAlone() {
        RealDuel d = turn(3);
        CardInstance s = d.hand(SHOGI, 0);
        CardInstance spell = d.setCard("Raigeki", 1);
        normal(d, 0, s);
        fire(d, s, spell);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, spell));
        assertFalse(now(d, spell).isFaceUp());
    }

    @Test void heliosphereStopsAttacksAndBecomesLevel8() {
        RealDuel d = turn(3);
        CardInstance h = d.monster(SPHERE, 0);
        assertTrue(d.offer(0, h).isEmpty());
        CardInstance drake = d.monster(BLUE, 0);
        d.activate(0, h);
        d.settle();
        assertEquals(8, d.e.effectiveLevel(h));
        d.endTurn();
        assertEquals(4, d.e.effectiveLevel(h));
    }

    @Test void heliosphereAloneForbidsTheAttack() {
        RealDuel d = turn(4);
        emptyHand(d, 1);
        d.monster(SPHERE, 0);
        CardInstance foe = d.monster(BLUE, 1);
        d.toBattle(4);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, d.e.state().player(0).monsters().getFirst().uid)).accepted());
    }

    @Test void princessBanishesItselfToCallAFish() {
        RealDuel d = turn(3);
        CardInstance p = d.hand(PRINCESS, 0);
        CardInstance fish = onDeck(d, "Fishborg Launcher", 0);
        normal(d, 0, p);
        fire(d, p);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, p));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fish));
    }

    @Test void forbiddenScriptureUsesOriginalStatsDuringCalculation() {
        RealDuel d = turn(3);
        CardInstance mine = d.monster(SKULL, 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        d.equip("Axe of Despair", 0, mine);
        CardInstance s = d.setCard(SCRIPTURE, 0);
        assertFalse(d.canUse(0, s));
        d.toBattle(3);
        attack(d, mine, foe);
        for (int i = 0; i < 10 && d.offer(0, s).isEmpty(); i++) d.settleOneForTest();
        d.activate(0, s);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(8000 - (2500 - 1900), d.lp(1), "ATK d'origine : l'équipement est ignoré");
    }

    @Test void hundredFootedHorrorSummonsWithoutTributeAt1300() {
        RealDuel d = turn(3);
        CardInstance h = d.hand(HORROR, 0);
        assertFalse(tryNormal(d, 0, h), "l'adversaire n'a aucun monstre");
        d.monster(BLUE, 1);
        normal(d, 0, h);
        d.settle();
        assertEquals(1300, d.atk(h));
    }
}
