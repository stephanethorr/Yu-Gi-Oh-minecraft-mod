package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Duelist Alliance, lot G (avec YS14 et AP05) : au moins un comportement par carte. */
class DueaGTest {
    static RealDuel start() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static void darkHole(RealDuel d) {
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
    }

    private static PendingDecision.SelectCards question(RealDuel d) {
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        return assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
    }

    private static boolean offered(RealDuel d, CardInstance c) {
        for (int i = 0; i < 40; i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == c.uid) return true;
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else return false;
        }
        return false;
    }

    // ---- Guerriers Éveillés

    @Test void ventdraAttaqueDirectementEtReprendUnMonstreNormal() {
        RealDuel d = start();
        CardInstance ventdra = d.monster("Ventdra, the Empowered Warrior", 0);
        d.monster("Dark Magician", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(ventdra.uid, Action.DeclareAttack.DIRECT));
        d.passAll();
        assertEquals(6000, d.lp(1));
        CardInstance magician = d.grave("Dark Magician", 0);
        CardInstance effect = d.grave("Kuriboh", 0);
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, d.hand("Dark Hole", 0));
        d.toTrigger(ventdra);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(effect.uid), "un monstre à Effet n'est pas ciblable");
        fire(d, ventdra, magician);
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, magician));
    }

    @Test void ventdraPasDeRappelSiEnvoyeDeLaMain() {
        RealDuel d = start();
        CardInstance ventdra = d.hand("Ventdra, the Empowered Warrior", 0);
        d.grave("Dark Magician", 0);
        d.activate(0, d.hand("Card Destruction", 0));
        assertFalse(offered(d, ventdra));
    }

    @Test void arnisRecruteUnMagicienQuandDetruitParUneAttaque() {
        RealDuel d = start();
        CardInstance attacker = d.monster("Dark Magician", 0);
        CardInstance arnis = d.monster("Arnis, the Empowered Warrior", 1);
        CardInstance recruit = onDeck(d, "Witch of the Black Forest", 1);
        CardInstance big = onDeck(d, "Dark Magician", 1);
        attack(d, attacker, arnis);
        d.toTrigger(arnis);
        fire(d, arnis);
        var q = question(d);
        assertTrue(q.candidates().contains(recruit.uid));
        assertFalse(q.candidates().contains(big.uid), "2500 ATK : trop fort");
        pick(d, recruit);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, recruit));
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, recruit).position());
    }

    @Test void arnisRienSIlAttaqueLuiMeme() {
        RealDuel d = start();
        CardInstance arnis = d.monster("Arnis, the Empowered Warrior", 0);
        CardInstance wall = d.monster("Dark Magician", 1);
        onDeck(d, "Witch of the Black Forest", 0);
        attack(d, arnis, wall);
        assertFalse(offered(d, arnis));
    }

    @Test void terratigerInvoqueUnMonstreNormalEnDefense() {
        RealDuel d = start();
        CardInstance tiger = d.hand("Terratiger, the Empowered Warrior", 0);
        CardInstance normal = d.hand("Beaver Warrior", 0);
        CardInstance effect = d.hand("Kuriboh", 0);
        normal(d, 0, tiger);
        fire(d, tiger);
        var q = question(d);
        assertEquals(List.of(normal.uid), q.candidates());
        assertFalse(q.candidates().contains(effect.uid));
        pick(d, normal);
        d.passAll();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, normal).position());
    }

    @Test void terratigerPasProposeSansMonstreNormalEnMain() {
        RealDuel d = start();
        CardInstance tiger = d.hand("Terratiger, the Empowered Warrior", 0);
        d.hand("Dark Magician", 0);
        normal(d, 0, tiger);
        assertFalse(offered(d, tiger));
    }

    @Test void hydrotortoiseDetruitUneMagieAdverseAuFlip() {
        RealDuel d = start();
        CardInstance turtle = d.monster("Hydrotortoise, the Empowered Warrior", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance mine = d.setCard("Mirror Force", 0);
        CardInstance theirs = d.setCard("Mirror Force", 1);
        d.ok(0, new Action.FlipSummon(turtle.uid));
        d.toTrigger(turtle);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(List.of(theirs.uid), t.trigger().targetCandidates());
        fire(d, turtle, theirs);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine));
    }

    // ---- Potartistes

    @Test void skeeterPasseEnDefenseEtAnnuleLAttaque() {
        RealDuel d = start();
        CardInstance skeeter = d.monster("Performapal Skeeter Skimmer", 1);
        CardInstance attacker = d.monster("Dark Magician", 0);
        attack(d, attacker, skeeter);
        fire(d, skeeter);
        d.passAll();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, skeeter).position());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skeeter));
        assertEquals(8000, d.lp(1));
    }

    @Test void skeeterEnDefenseNeRepondPas() {
        RealDuel d = start();
        CardInstance skeeter = d.monster("Performapal Skeeter Skimmer", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance attacker = d.monster("Dark Magician", 0);
        attack(d, attacker, skeeter);
        assertFalse(offered(d, skeeter));
    }

    @Test void whipSnakeEchangeAtkEtDefJusquaLaFinDuTour() {
        RealDuel d = start();
        CardInstance snake = d.monster("Performapal Whip Snake", 0);
        CardInstance target = d.monster("Dark Magician", 1);
        d.activate(0, snake, target);
        d.passAll();
        assertEquals(2100, d.atk(target));
        assertEquals(2500, d.e.effectiveDef(now(d, target)));
        assertFalse(d.canUse(0, snake), "une fois par tour");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2500, d.atk(target));
    }

    @Test void whipSnakeAussiPendantLeTourAdverseMaisPasEnBattlePhase() {
        RealDuel d = start();
        CardInstance snake = d.monster("Performapal Whip Snake", 1);
        CardInstance target = d.monster("Dark Magician", 0);
        d.ok(0, new Action.NextPhase());                    // Battle Phase
        assertFalse(d.canUse(1, snake));
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, d.hand("Pot of Greed", 0));
        d.windowFor(1);
        assertTrue(d.canUse(1, snake));
        d.activate(1, snake, target);
        d.passAll();
        assertEquals(2100, d.atk(target));
    }

    @Test void swordFishAffaiblitAlArriveeEtAuxInvocationsSpeciales() {
        RealDuel d = start();
        CardInstance foe = d.monster("Dark Magician", 1);
        CardInstance fish = d.hand("Performapal Sword Fish", 0);
        normal(d, 0, fish);
        d.settle();
        assertEquals(1900, d.atk(foe));
        assertEquals(1500, d.e.effectiveDef(now(d, foe)));
        CardInstance reborn = d.hand("Monster Reborn", 0);
        CardInstance rex = d.grave("Two-Headed King Rex", 0);
        d.activate(0, reborn, rex);
        d.settle();
        assertEquals(1300, d.atk(foe), "nouvelle Invocation Spéciale");
    }

    @Test void swordFishInvoqueSpecialementNeSeDeclencheQueUneFois() {
        RealDuel d = start();
        CardInstance foe = d.monster("Dark Magician", 1);
        CardInstance fish = d.grave("Performapal Sword Fish", 0);
        d.activate(0, d.hand("Monster Reborn", 0), fish);
        d.settle();
        assertEquals(1900, d.atk(foe));
    }

    @Test void swordFishInvocationAdverseOuNormaleNeDeclenchePas() {
        RealDuel d = start();
        CardInstance foe = d.monster("Dark Magician", 1);
        d.monster("Performapal Sword Fish", 0);
        CardInstance beaver = d.hand("Beaver Warrior", 0);
        normal(d, 0, beaver);
        d.settle();
        assertEquals(2500, d.atk(foe));
    }

    @Test void hipHippoDonneUneInvocationParSacrificeEnPlus() {
        RealDuel d = start();
        CardInstance hippo = d.hand("Performapal Hip Hippo", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        CardInstance rex = d.monster("Two-Headed King Rex", 0);
        CardInstance magician = d.hand("Dark Magician", 0);
        CardInstance other = d.hand("Kuriboh", 0);
        normal(d, 0, hippo);
        d.passAll();
        assertFalse(tryNormal(d, 0, other), "pas d'Invocation Normale de Niveau 1 en plus");
        assertFalse(d.submit(0, new Action.SetMonster(magician.uid, List.of(beaver.uid, rex.uid))).accepted(), "pas de Pose");
        normal(d, 0, magician, beaver, rex);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, magician));
        assertFalse(tryNormal(d, 0, other), "consommée");
    }

    @Test void hipHippoSansAutreEffetPasDeDeuxiemeInvocationSansLui() {
        RealDuel d = start();
        CardInstance beaver = d.hand("Beaver Warrior", 0);
        normal(d, 0, beaver);
        CardInstance magician = d.hand("Dark Magician", 0);
        CardInstance a = d.monster("Two-Headed King Rex", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(magician.uid, List.of(a.uid, beaver.uid))).accepted());
    }

    // ---- Musiciennes

    @Test void ariaInvoqueeSpecialementProtegeLesMusiciennes() {
        RealDuel d = start();
        CardInstance aria = d.grave("Aria the Melodious Diva", 0);
        CardInstance sonata = d.monster("Sonata the Melodious Diva", 0);
        d.activate(0, d.hand("Monster Reborn", 0), aria);
        d.passAll();
        option(d, 0);
        d.passAll();
        d.ok(0, new Action.NextPhase());
        d.advanceTo(4, Phase.MAIN1);
        CardInstance attacker = d.monster("Dark Magician", 1);
        attack(d, attacker, now(d, sonata));
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sonata), "indestructible au combat");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, aria));
        CardInstance snake = d.monster("Performapal Whip Snake", 1);
        d.advanceTo(4, Phase.MAIN2);
        d.activate(1, d.hand("Pot of Greed", 1));
        d.ok(0, new Action.Pass());
        var a = d.offer(1, snake).orElseThrow();
        assertFalse(a.targetCandidates().contains(now(d, sonata).uid), "non ciblable");
        assertFalse(a.targetCandidates().contains(now(d, aria).uid));
        assertTrue(a.targetCandidates().contains(snake.uid));
    }

    @Test void ariaInvoqueeNormalementNeProtegeRien() {
        RealDuel d = start();
        CardInstance aria = d.hand("Aria the Melodious Diva", 0);
        normal(d, 0, aria);
        d.passAll();
        CardInstance snake = d.monster("Performapal Whip Snake", 0);
        var a = d.offer(0, snake).orElseThrow();
        assertTrue(a.targetCandidates().contains(aria.uid));
    }

    @Test void sonataSInvoqueSeuleAvecUneMusicienneEtRenforceLesElfes() {
        RealDuel d = start();
        CardInstance sonata = d.hand("Sonata the Melodious Diva", 0);
        assertFalse(tryProcedure(d, 0, sonata), "aucune Musicienne");
        CardInstance aria = d.monster("Aria the Melodious Diva", 0);
        procedure(d, 0, sonata);
        d.passAll();
        assertEquals(1700, d.atk(sonata));
        assertEquals(2100, d.atk(aria));
        assertEquals(1500, d.e.effectiveDef(now(d, sonata)));
    }

    @Test void sonataInvoqueeNormalementNeDonneRien() {
        RealDuel d = start();
        CardInstance sonata = d.hand("Sonata the Melodious Diva", 0);
        normal(d, 0, sonata);
        assertEquals(1200, d.atk(sonata));
    }

    @Test void mozartaInvoqueUneElfeLumiereEtVerrouilleLesAutresAttributs() {
        RealDuel d = start();
        CardInstance mozarta = d.monster("Mozarta the Melodious Maestra", 0);
        CardInstance aria = d.hand("Aria the Melodious Diva", 0);
        CardInstance dark = d.grave("Dark Magician", 0);
        d.activate(0, mozarta);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, aria);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, aria));
        assertFalse(d.canUse(0, mozarta), "une fois par tour");
        CardInstance reborn = d.hand("Monster Reborn", 0);
        var a = d.offer(0, reborn);
        assertTrue(a.isEmpty() || !a.get().targetCandidates().contains(dark.uid), "TÉNÈBRES interdit");
    }

    @Test void mozartaPasActivableApresUneInvocationSpecialeNonLumiere() {
        RealDuel d = start();
        CardInstance mozarta = d.monster("Mozarta the Melodious Maestra", 0);
        d.hand("Aria the Melodious Diva", 0);
        CardInstance rex = d.grave("Two-Headed King Rex", 0);
        d.activate(0, d.hand("Monster Reborn", 0), rex);
        d.passAll();
        assertFalse(d.canUse(0, mozarta));
    }

    // ---- Raiza

    private static CardInstance raizaSummoned(RealDuel d, String tributeName) {
        CardInstance tribute = d.summonedMonster(tributeName, 0);
        d.e.state().card(tribute.uid);
        CardInstance raiza = d.hand("Raiza the Mega Monarch", 0);
        CardInstance second = d.monster("Beaver Warrior", 0);
        normal(d, 0, raiza, tribute, second);
        return raiza;
    }

    @Test void raizaPlaceDeuxCartesSurLeDeck() {
        RealDuel d = start();
        CardInstance theirs = d.monster("Dark Magician", 1);
        CardInstance grave = d.grave("Pot of Greed", 1);
        CardInstance raiza = raizaSummoned(d, "Kuriboh");
        fire(d, raiza);
        pick(d, theirs, grave);
        pick(d, theirs);                                    // même propriétaire : laquelle au-dessus
        d.passAll();
        var deck = d.e.state().player(1).deck();
        assertEquals("Dark Magician", deck.getFirst().data.name(), "carte choisie tout au-dessus");
        assertEquals("Pot of Greed", deck.get(1).data.name());
    }

    @Test void raizaAvecUnSacrificeVentRenvoieUneCarteDePlusEnMain() {
        RealDuel d = start();
        CardInstance theirs = d.monster("Dark Magician", 1);
        CardInstance bounce = d.monster("Two-Headed King Rex", 1);
        CardInstance grave = d.grave("Pot of Greed", 1);
        CardInstance raiza = raizaSummoned(d, "Harpie Lady");
        fire(d, raiza);
        var q = question(d);
        assertEquals("ygocraft.select.raiza_extra", q.promptKey());
        pick(d, bounce);
        pick(d, theirs, grave);
        pick(d, theirs);
        d.passAll();
        var deck = d.e.state().player(1).deck();
        assertEquals("Dark Magician", deck.getFirst().data.name());
        assertEquals("Pot of Greed", deck.get(1).data.name());
        assertTrue(d.e.state().player(1).hand().stream().anyMatch(c -> c.data.name().equals("Two-Headed King Rex")));
    }

    @Test void raizaSinvoqueAvecUnSeulMonstreInvoqueParSacrifice() {
        RealDuel d = start();
        CardInstance raiza = d.hand("Raiza the Mega Monarch", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(raiza.uid, List.of(beaver.uid))).accepted(), "pas Invoqué par Sacrifice");
        CardInstance tributed = d.hand("Summoned Skull", 0);
        normal(d, 0, tributed, beaver);
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        normal(d, 0, raiza, now(d, tributed));
        fire(d, raiza);
        CardInstance inGrave = d.e.state().player(0).graveyard().getFirst();
        pick(d, raiza, inGrave);
        pick(d, inGrave);
        d.passAll();
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals("Raiza the Mega Monarch")));
    }

    // ---- The Monarchs Stormforth

    @Test void stormforthSacrifieUnMonstreAdverseUneSeuleFois() {
        RealDuel d = start();
        CardInstance theirs = d.monster("Dark Magician", 1);
        CardInstance theirs2 = d.monster("Two-Headed King Rex", 1);
        CardInstance skull = d.hand("Summoned Skull", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(skull.uid, List.of(theirs.uid))).accepted());
        d.activate(0, d.hand("The Monarchs Stormforth", 0));
        d.passAll();
        assertTrue(d.e.viewFor(0).markersOf(theirs.uid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.STORM_TRIBUTE)));
        CardInstance jinzo = d.hand("Dark Magician", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(jinzo.uid, List.of(theirs.uid, theirs2.uid))).accepted(), "un seul adverse");
        normal(d, 0, skull, theirs);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(1, d.e.state().player(1).monsters().size());
        assertTrue(d.e.viewFor(0).markersOf(theirs2.uid).stream().noneMatch(m -> m.key().equals(DuelView.Marker.STORM_TRIBUTE)));
    }

    @Test void stormforthFinitAvecLeTourEtInterditLExtraDeck() {
        RealDuel d = start();
        CardInstance theirs = d.monster("Dark Magician", 1);
        d.activate(0, d.hand("The Monarchs Stormforth", 0));
        d.passAll();
        CardInstance copy = d.hand("The Monarchs Stormforth", 0);
        assertFalse(d.canUse(0, copy), "1 activation par tour");
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.NormalSummon(d.hand("Summoned Skull", 0).uid, List.of(theirs.uid))).accepted());
    }

    // ---- Artifact Lancea

    @Test void lanceaPoseeEnMagieRevientQuandDetruiteAuTourAdverse() {
        RealDuel d = start();
        CardInstance lancea = d.setCard("Artifact Lancea", 1);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), lancea);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lancea));
    }

    @Test void lanceaSeSacrifieDepuisLaMainEtPlusPersonneNeBannit() {
        RealDuel d = start();
        CardInstance lancea = d.hand("Artifact Lancea", 1);
        d.activate(0, d.hand("Pot of Greed", 0));
        d.windowFor(1);
        d.activate(1, lancea);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, lancea));
        CardInstance victim = d.monster("Dark Magician", 1);
        d.activate(0, d.hand("Soul Release", 0), d.grave("Kuriboh", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().player(1).graveyard().stream().filter(c -> c.data.name().equals("Kuriboh")).findFirst().orElseThrow().zone());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, victim));
    }

    @Test void lanceaPasPendantVotreTour() {
        RealDuel d = start();
        CardInstance lancea = d.hand("Artifact Lancea", 0);
        CardInstance face = d.monster("Artifact Lancea", 0);
        assertFalse(d.canUse(0, lancea));
        assertFalse(d.canUse(0, face));
    }

    // ---- Felis

    @Test void felisEnvoyeeDuDeckParUnEffetDeMonstreEstInvoquee() {
        RealDuel d = start();
        CardInstance felis = d.e.state().moveCard(onDeck(d, "Felis, Lightsworn Archer", 0), ZoneType.DECK, 0, 0);
        CardInstance ryko = d.monster("Ryko, Lightsworn Hunter", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.ok(0, new Action.FlipSummon(ryko.uid));
        d.settle();
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.SelectCards; i++) option(d, 1);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, felis), "envoyée par Ryko");
    }

    @Test void felisEnvoyeeParUneMagieResteAuCimetiere() {
        RealDuel d = start();
        CardInstance felis = onDeck(d, "Felis, Lightsworn Archer", 0);
        d.activate(0, d.hand("Foolish Burial", 0));
        d.passAll();
        pick(d, felis);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, felis));
    }

    @Test void felisSeSacrifieDetruitPuisMeule() {
        RealDuel d = start();
        CardInstance felis = d.monster("Felis, Lightsworn Archer", 0);
        CardInstance target = d.monster("Dark Magician", 1);
        for (int i = 0; i < 5; i++) onDeck(d, "Kuriboh", 0);
        int size = d.e.state().player(0).deck().size();
        d.activate(0, felis, target);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, felis));
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
        assertEquals(size - 3, d.e.state().player(0).deck().size());
        assertFalse(tryNormal(d, 0, d.hand("Felis, Lightsworn Archer", 0)), "ni Invocation Normale");
    }

    // ---- Resonance Insect

    @Test void resonanceAjouteUnInsecteDeNiveau5() {
        RealDuel d = start();
        CardInstance bug = d.monster("Resonance Insect", 0);
        CardInstance big = onDeck(d, "Insect Queen", 0);
        CardInstance small = onDeck(d, "Man-Eater Bug", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        fire(d, bug);
        var q = question(d);
        assertEquals(List.of(big.uid), q.candidates());
        assertFalse(q.candidates().contains(small.uid));
        pick(d, big);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, big));
    }

    @Test void resonanceBannieEnvoieUnAutreInsecte() {
        RealDuel d = start();
        CardInstance bug = d.grave("Resonance Insect", 0);
        CardInstance small = onDeck(d, "Man-Eater Bug", 0);
        CardInstance twin = onDeck(d, "Resonance Insect", 0);
        d.activate(0, d.hand("Soul Release", 0), bug);
        d.toTrigger(bug);
        fire(d, bug);
        var q = question(d);
        assertEquals(List.of(small.uid), q.candidates());
        assertFalse(q.candidates().contains(twin.uid));
        pick(d, small);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, small));
    }

    // ---- That Six

    @Test void leSixChangeLeResultatDUnDe() {
        RealDuel d = start();
        CardInstance six = d.setCard("That Six", 0);
        d.activate(0, six);
        d.passAll();
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        d.activate(0, d.hand("Graceful Dice", 0));
        var q = question(d);
        assertEquals("ygocraft.select.that_six", q.promptKey());
        assertEquals(0, q.player());
        option(d, 1);
        d.settle();
        int boost = d.atk(beaver) - 1200;
        assertTrue(boost == 600 || boost == 100, "6 ou 1 selon le résultat tiré : " + boost);
    }

    // ---- Panzer Dragon / Skelgon

    @Test void panzerDragonDetruitUneCarteApresDestruction() {
        RealDuel d = start();
        CardInstance panzer = d.summonedMonster("Panzer Dragon", 0);
        CardInstance target = d.setCard("Mirror Force", 1);
        d.activate(0, d.hand("Dark Hole", 0));
        fire(d, panzer, target);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
    }

    @Test void panzerEtSkelgonSInvoquentParFusion() {
        RealDuel d = start();
        for (String[] f : new String[][]{{"Panzer Dragon", "Mechanicalchaser", "Blue-Eyes White Dragon"},
                {"Skelgon", "The Snake Hair", "Blackland Fire Dragon"}}) {
            RealDuel x = start();
            CardInstance fusion = extra(x, f[0], 0);
            CardInstance a = x.hand(f[1], 0), b = x.hand(f[2], 0);
            x.activate(0, x.hand("Polymerization", 0));
            x.passAll();
            if (x.decision() instanceof PendingDecision.SelectCards) pick(x, fusion);
            if (x.decision() instanceof PendingDecision.SelectCards) pick(x, a, b);
            x.settle();
            assertEquals(ZoneType.MONSTER_ZONE, zone(x, fusion), f[0]);
        }
        assertNotNull(d);
    }

    // ---- Cas limites

    @Test void stormforthAussiPourUnePoseParSacrifice() {
        RealDuel d = start();
        CardInstance theirs = d.monster("Dark Magician", 1);
        d.activate(0, d.hand("The Monarchs Stormforth", 0));
        d.passAll();
        CardInstance skull = d.hand("Summoned Skull", 0);
        d.ok(0, new Action.SetMonster(skull.uid, List.of(theirs.uid)));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
    }

    @Test void stormforthNeSertPasALAdversaire() {
        RealDuel d = start();
        CardInstance mine = d.monster("Dark Magician", 0);
        d.activate(0, d.hand("The Monarchs Stormforth", 0));
        d.passAll();
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(d.submit(1, new Action.NormalSummon(d.hand("Summoned Skull", 1).uid, List.of(mine.uid))).accepted());
    }

    @Test void hipHippoUneFoisParTourEtNiveau7Minimum() {
        RealDuel d = start();
        CardInstance hippo = d.hand("Performapal Hip Hippo", 0);
        CardInstance skull = d.hand("Summoned Skull", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        normal(d, 0, hippo);
        d.passAll();
        assertFalse(d.submit(0, new Action.NormalSummon(skull.uid, List.of(beaver.uid))).accepted(), "Niveau 6");
    }

    @Test void swordFishJetonsSimultanesUneSeuleFois() {
        RealDuel d = start();
        CardInstance foe = d.monster("Dark Magician", 1);
        d.monster("Performapal Sword Fish", 0);
        d.activate(0, d.hand("Scapegoat", 0));
        d.settle();
        assertEquals(1900, d.atk(foe));
    }

    @Test void whipSnakeCibleRetourneeFaceVersoNEchangeRien() {
        RealDuel d = start();
        CardInstance snake = d.monster("Performapal Whip Snake", 0);
        CardInstance target = d.monster("Dark Magician", 1);
        CardInstance book = d.setCard("Book of Moon", 1);
        d.activate(0, snake, target);
        d.activate(1, book, target);
        d.settle();
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(2500, now(d, target).originalAtk());
        assertFalse(now(d, target).isFaceUp());
    }

    @Test void felisCibleRetireeAvantResolutionNeMeulePas() {
        RealDuel d = start();
        CardInstance felis = d.monster("Felis, Lightsworn Archer", 0);
        CardInstance target = d.monster("Dark Magician", 1);
        CardInstance escape = d.setCard("Compulsory Evacuation Device", 1);
        int size = d.e.state().player(0).deck().size();
        d.activate(0, felis, target);
        d.activate(1, escape, target);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, target));
        assertEquals(size, d.e.state().player(0).deck().size());
    }

    @Test void lanceaUneSeuleFoisParTourEtNeRevientPasDetruiteASonTour() {
        RealDuel d = start();
        CardInstance first = d.hand("Artifact Lancea", 1);
        CardInstance second = d.hand("Artifact Lancea", 1);
        d.activate(0, d.hand("Pot of Greed", 0));
        d.activate(1, first);
        d.settle();
        d.activate(0, d.hand("Pot of Greed", 0));
        assertFalse(d.canUse(1, second));
        d.settle();
        CardInstance own = d.setCard("Artifact Lancea", 0);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), own);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, own));
    }

    @Test void skeeterSousSkillDrainNeChangeRien() {
        RealDuel d = start();
        CardInstance skeeter = d.monster("Performapal Skeeter Skimmer", 1);
        CardInstance attacker = d.monster("Dark Magician", 0);
        TdgsKit.field(d, "Skill Drain", 1);
        attack(d, attacker, skeeter);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, skeeter));
    }

    @Test void panzerCibleParLEnvoiSansDestructionNeSeDeclenchePas() {
        RealDuel d = start();
        CardInstance panzer = d.summonedMonster("Panzer Dragon", 0);
        d.setCard("Mirror Force", 1);
        CardInstance skull = d.hand("Summoned Skull", 0);
        normal(d, 0, skull, panzer);
        assertFalse(offered(d, panzer));
    }

    @Test void ventdraPoseFaceVersoDetruitePeutRappeler() {
        RealDuel d = start();
        CardInstance ventdra = d.monster("Ventdra, the Empowered Warrior", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance magician = d.grave("Dark Magician", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        fire(d, ventdra, magician);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, magician));
    }

    /** Duel où « Graceful Dice » modifie (ou non) le Terrain AVANT de lancer deux dés. */
    private static RealDuel twoDice(boolean mutateFirst) {
        var reg = new com.ygocraft.engine.effect.CardScriptRegistry();
        com.ygocraft.cards.duea.DueaScripts.registerAll(reg);
        com.ygocraft.cards.dcr.DcrScripts.registerAll(reg);
        reg.register(com.ygocraft.engine.effect.SimpleScript.of(RealDuel.card("Graceful Dice").id(),
                com.ygocraft.engine.effect.EffectDefinition.builder("activate", com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION)
                        .resolve(ctx -> {
                            var mine = ctx.state().player(ctx.controller()).monsters();
                            if (mutateFirst) mine.forEach(m -> ctx.modifyStats(m, 1, 0));
                            int a = ctx.rollDie(), b = ctx.rollDie();
                            mine.forEach(m -> ctx.modifyStats(m, a * 100 + b * 10, 0));
                        }).build()));
        com.ygocraft.cards.lod.LodScripts.registerAll(reg);
        reg.register(com.ygocraft.engine.effect.SimpleScript.of(RealDuel.card("Pot of Greed").id(),
                com.ygocraft.engine.effect.EffectDefinition.builder("activate", com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION)
                        .resolve(ctx -> {
                            var mine = ctx.state().player(ctx.controller()).monsters();
                            if (mutateFirst) mine.forEach(m -> ctx.modifyStats(m, 1, 0));
                            boolean heads = ctx.tossCoin();
                            mine.forEach(m -> ctx.modifyStats(m, heads ? 100 : 0, 0));
                        }).build()));
        var e = new com.ygocraft.engine.DuelEngine(RealDuel.catalog(), reg, com.ygocraft.engine.DuelConfig.STANDARD, 7L);
        e.start(RealDuel.fillerDeck(), RealDuel.fillerDeck(), 0);
        RealDuel d = new RealDuel(e);
        d.advanceTo(3, Phase.MAIN1);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static void sixQuestions(boolean mutateFirst) {
        RealDuel d = twoDice(mutateFirst);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        TdgsKit.field(d, "That Six", 0);
        d.activate(0, d.hand("Graceful Dice", 0));
        assertEquals("ygocraft.select.that_six", question(d).promptKey());
        option(d, 0);                                           // garder le 1er dé
        assertEquals("ygocraft.select.that_six", question(d).promptKey());
        option(d, 1);                                           // changer le 2e
        d.settle();
        int boost = d.atk(beaver) - 1200 - (mutateFirst ? 1 : 0);
        assertTrue(boost / 100 >= 1 && boost / 100 <= 6, "1er dé : " + boost);
        assertTrue(boost % 100 == 10 || boost % 100 == 60, "2e dé changé en 1 ou 6, une seule modification : " + boost);
    }

    @Test void leSixDemandeMemeApresUneModificationDuDuel() { sixQuestions(true); }

    @Test void leSixDemandePourChaqueDeAvecRejeu() { sixQuestions(false); }

    @Test void diceReRollDemandeAussiApresUneModificationDuDuel() {
        RealDuel d = twoDice(true);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        d.activate(0, d.setCard("Dice Re-Roll", 0));
        d.passAll();
        d.activate(0, d.hand("Graceful Dice", 0));
        assertEquals("ygocraft.select.dice_reroll", question(d).promptKey());
        option(d, 1);
        d.settle();
        int boost = d.atk(beaver) - 1201;
        assertTrue(boost / 100 >= 1 && boost / 100 <= 6 && boost % 100 >= 10 && boost % 100 <= 60, "modifications non répétées : " + boost);
    }

    @Test void secondCoinTossDemandeAussiApresUneModificationDuDuel() {
        RealDuel d = twoDice(true);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        TdgsKit.field(d, "Second Coin Toss", 0);
        d.activate(0, d.hand("Pot of Greed", 0));
        assertEquals("ygocraft.select.second_coin_toss", question(d).promptKey());
        option(d, 1);
        d.settle();
        int boost = d.atk(beaver) - 1201;
        assertTrue(boost == 0 || boost == 100, "modification non répétée : " + boost);
    }
}
