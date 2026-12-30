package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** The New Challengers, lot C : un test par carte et les cas limites. */
class NechCTest {

    private static RealDuel fresh() {
        RealDuel d = turn(3);                    // tour 3 : le joueur 0 peut attaquer
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    /** Passe les fenêtres et répond à chaque question avec les cartes voulues (questions à options : la 1re). */
    private static void resolve(RealDuel d, CardInstance... picks) {
        var wanted = new java.util.ArrayList<>(java.util.Arrays.stream(picks).map(x -> x.uid).toList());
        for (int i = 0; i < 60; i++) {
            var q = d.decision();
            if (q instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else if (q instanceof PendingDecision.SelectCards s) {
                List<Integer> chosen = s.optionKeys().isEmpty() ? wanted.stream().filter(s.candidates()::contains).limit(s.max()).toList() : List.of(0);
                if (s.optionKeys().isEmpty()) {
                    wanted.removeAll(chosen);
                    if (chosen.size() < s.min()) chosen = s.candidates().subList(0, s.min());
                }
                d.ok(s.player(), new Action.Select(chosen));
            } else if (q instanceof PendingDecision.PlaceTrigger t && !t.optional()) {
                d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
            } else break;
        }
        assertTrue(wanted.isEmpty(), () -> "jamais demandé : " + wanted);
    }

    /** Carte posée sur le dessus du Deck du joueur 0 (celle qu'il piochera). */
    private static CardInstance top(RealDuel d, String name) {
        CardInstance c = d.hand(name, 0);
        return d.e.state().moveCard(c, ZoneType.DECK, 0, 0);
    }

    /** Passe (et répond aux questions de l'autre effet) jusqu'à ce que {@code c} soit proposée au joueur 0. */
    private static void until(RealDuel d, CardInstance c) {
        for (int i = 0; i < 30 && !d.canUse(0, c); i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(s.candidates().subList(0, s.min())));
            else break;
        }
        assertTrue(d.canUse(0, c), () -> "jamais proposée : " + c + " ; " + d.decision());
    }

    private static boolean offered(RealDuel d, int p, CardInstance c) { return d.canUse(p, c); }

    // ------------------------------------------------------------------ Edge Imp Sabres

    @Test void sabresComesBackFromTheGraveOncePerTurnPayingACardOnTopOfTheDeck() {
        var d = fresh();
        var sabres = d.grave("Edge Imp Sabres", 0);
        assertFalse(offered(d, 0, sabres), "main vide : coût impayable");
        var card = d.hand("Beaver Warrior", 0);
        d.activate(0, sabres);
        pick(d, card);
        assertEquals("Beaver Warrior", d.e.state().player(0).deck().getFirst().data.name(), "coût : au-dessus du Deck, avant la résolution");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sabres));
        assertEquals(DEF, now(d, sabres).position());
        var second = d.grave("Edge Imp Sabres", 0);
        d.hand("Beaver Warrior", 0);
        assertFalse(offered(d, 0, second), "une fois par tour, tous exemplaires confondus");
    }

    @Test void sabresNeedsAFreeZoneAndOnlyWorksFromTheGrave() {
        var d = fresh();
        var sabres = d.grave("Edge Imp Sabres", 0);
        var inHand = d.hand("Edge Imp Sabres", 0);
        d.hand("Beaver Warrior", 0);
        assertFalse(offered(d, 0, inHand));
        for (int i = 0; i < 5; i++) d.monster("Beaver Warrior", 0);
        assertFalse(offered(d, 0, sabres));
    }

    // ------------------------------------------------------------------ Fluffal Leo

    @Test void leoGains500UntilTheEndOfTheBattlePhaseOnly() {
        var d = fresh();
        var leo = d.monster("Fluffal Leo", 0);
        attack(d, leo, null);
        d.settle();
        assertEquals(2100, d.atk(leo));
        d.settle();
        assertEquals(8000 - 2100, d.lp(1));
        d.advanceTo(d.e.state().turnNumber(), Phase.MAIN2);
        assertEquals(1600, d.atk(leo));
    }

    // ------------------------------------------------------------------ Fluffal Bear / Toy Vendor

    @Test void bearFromHandSetsToyVendorFromTheDeck() {
        var d = fresh();
        var bear = d.hand("Fluffal Bear", 0);
        assertFalse(offered(d, 0, bear), "pas de Vendeur dans le Deck");
        var vendor = d.deck("Toy Vendor", 0);
        d.activate(0, bear);
        assertEquals(ZoneType.GRAVEYARD, zone(d, bear), "envoyée au Cimetière comme coût");
        resolve(d, vendor);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, vendor));
        assertFalse(now(d, vendor).isFaceUp(), "Posée, pas activée");
        // « seulement 1 effet de Fluffal Bear par tour »
        var other = d.monster("Fluffal Bear", 0);
        d.grave("Polymerization", 0);
        assertFalse(offered(d, 0, other));
    }

    @Test void bearOnFieldTributesItselfToRecoverPolymerizationOrSubstitute() {
        var d = fresh();
        var bear = d.monster("Fluffal Bear", 0);
        assertFalse(offered(d, 0, bear), "rien à cibler");
        var substitute = d.grave("Fusion Substitute", 0);          // toujours traitée comme « Polymerization »
        d.activate(0, bear, substitute);
        assertEquals(ZoneType.GRAVEYARD, zone(d, bear), "Sacrifice : coût");
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, substitute));
    }

    // ------------------------------------------------------------------ Fluffal Dog

    @Test void dogSearchesOnSummonFromHandExceptAnotherDog() {
        var d = fresh();
        var dog = d.hand("Fluffal Dog", 0);
        var other = d.deck("Fluffal Dog", 0);
        var sabres = d.deck("Edge Imp Sabres", 0);
        var leo = d.deck("Fluffal Leo", 0);
        normal(d, 0, dog);
        d.toTrigger(dog);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertTrue(t.optional());
        d.ok(0, new Action.Activate(dog.uid, t.trigger().effectKey(), List.of()));
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertTrue(q.candidates().contains(sabres.uid) && q.candidates().contains(leo.uid));
        assertFalse(q.candidates().contains(other.uid), "sauf Fluffal Dog");
        d.ok(0, new Action.Select(List.of(sabres.uid)));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, sabres));
    }

    @Test void dogSummonedFromTheGraveDoesNotSearch() {
        var d = fresh();
        var dog = d.grave("Fluffal Dog", 0);
        d.deck("Edge Imp Sabres", 0);
        var reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, dog);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, () -> "pas depuis la main : " + d.decision());
    }

    // ------------------------------------------------------------------ Fluffal Owl

    @Test void owlSearchesPolymerizationWhenSummonedFromHand() {
        var d = fresh();
        var owl = d.hand("Fluffal Owl", 0);
        var poly = d.deck("Polymerization", 0);
        normal(d, 0, owl);
        fire(d, owl);
        resolve(d, poly);
        assertEquals(ZoneType.HAND, zone(d, poly));
    }

    @Test void owlPays500ToFusionSummonAFrightfurAndSharesItsOncePerTurn() {
        var d = fresh();
        var owl = d.monster("Fluffal Owl", 0);
        var bear = d.monster("Fluffal Bear", 0);
        var sabres = d.hand("Edge Imp Sabres", 0);
        assertFalse(offered(d, 0, owl), "aucune Fusion Frourreur dans l'Extra Deck");
        var frightfur = extra(d, "Frightfur Bear", 0);
        extra(d, "First of the Dragons", 0);
        d.activate(0, owl, "owl#fuse");
        assertEquals(7500, d.lp(0), "coût");
        resolve(d, sabres, bear);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, frightfur));
        assertEquals(ZoneType.GRAVEYARD, zone(d, sabres));
        assertEquals(ZoneType.GRAVEYARD, zone(d, bear));
        // l'autre effet de Fluffal Owl n'est plus proposé ce tour
        var owl2 = d.hand("Fluffal Owl", 0);
        d.deck("Polymerization", 0);
        normal(d, 0, owl2);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, () -> "limite partagée : " + d.decision());
    }

    @Test void owlCannotFuseWithoutLifePoints() {
        var d = fresh();
        var owl = d.monster("Fluffal Owl", 0);
        d.monster("Fluffal Bear", 0);
        d.hand("Edge Imp Sabres", 0);
        extra(d, "Frightfur Bear", 0);
        setLifePoints(d, 0, 400);
        assertFalse(offered(d, 0, owl));
        setLifePoints(d, 0, 500);                        // règle officielle : on peut payer jusqu'à 0 (et perdre)
        assertTrue(offered(d, 0, owl));
        d.activate(0, owl, "owl#fuse");
        d.passAll();
        assertEquals(0, d.lp(0));
        assertEquals(1, d.e.state().winner(), "à 0 LP, le Duel est perdu");
    }

    // ------------------------------------------------------------------ Cat / Rabbit (Matériel Fusion)

    @Test void catRecoversPolymerizationOnlyAsFusionMaterial() {
        var d = fresh();
        var cat = d.monster("Fluffal Cat", 0);
        var sabres = d.monster("Edge Imp Sabres", 0);
        var wolf = extra(d, "Frightfur Wolf", 0);
        var oldPoly = d.grave("Polymerization", 0);
        var poly = d.hand("Polymerization", 0);
        d.activate(0, poly);
        resolve(d, sabres, cat);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wolf));
        fire(d, cat, oldPoly);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, oldPoly));
    }

    @Test void catSentByAnotherWayDoesNothing() {
        var d = fresh();
        var cat = d.deck("Fluffal Cat", 0);
        d.grave("Polymerization", 0);
        var burial = d.hand("Foolish Burial", 0);
        d.activate(0, burial);
        d.passThenPick(cat);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cat));
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, () -> "" + d.decision());
    }

    @Test void rabbitRecoversAnotherFluffalOrSabres() {
        var d = fresh();
        var rabbit = d.monster("Fluffal Rabbit", 0);
        var sabres = d.monster("Edge Imp Sabres", 0);
        var other = d.grave("Fluffal Rabbit", 0);
        var leo = d.grave("Fluffal Leo", 0);
        var wolf = extra(d, "Frightfur Wolf", 0);
        var poly = d.hand("Polymerization", 0);
        d.activate(0, poly);
        resolve(d, sabres, rabbit);
        d.toTrigger(rabbit);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertTrue(t.trigger().targetCandidates().containsAll(List.of(leo.uid, sabres.uid)));
        assertFalse(t.trigger().targetCandidates().contains(other.uid));
        assertFalse(t.trigger().targetCandidates().contains(rabbit.uid));
        d.ok(0, new Action.Activate(rabbit.uid, t.trigger().effectKey(), List.of(leo.uid)));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, leo));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wolf));
    }

    // ------------------------------------------------------------------ Toy Vendor

    private static CardInstance vendor(RealDuel d) { return field(d, "Toy Vendor", 0); }

    @Test void vendorDrawsAFluffalAndMaySpecialSummonFromHand() {
        var d = fresh();
        var v = vendor(d);
        var cost = d.hand("Beaver Warrior", 0);
        var summoned = d.hand("Summoned Skull", 0);
        var drawn = top(d, "Fluffal Leo");
        d.activate(0, v);
        var q = untilQuestion(d);                                  // coût
        d.ok(0, new Action.Select(List.of(cost.uid)));
        resolve(d, summoned);
        assertEquals(ZoneType.HAND, zone(d, drawn));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, summoned));
        assertFalse(offered(d, 0, v), "une fois par tour");
    }

    @Test void vendorDiscardsANonFluffalDraw() {
        var d = fresh();
        var v = vendor(d);
        var cost = d.hand("Beaver Warrior", 0);
        var drawn = top(d, "Summoned Skull");
        d.activate(0, v);
        resolve(d, cost);
        assertEquals(ZoneType.GRAVEYARD, zone(d, drawn));
    }

    @Test void vendorCannotBeUsedWithoutACardToDiscardAndSearchesWhenSentToTheGrave() {
        var d = fresh();
        var v = vendor(d);
        d.deck("Fluffal Leo", 0);
        assertFalse(offered(d, 0, v), "main vide");
        var leo = d.deck("Fluffal Bear", 0);
        var mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, v);
        d.passAll();
        fire(d, v);
        resolve(d, leo);
        assertEquals(ZoneType.HAND, zone(d, leo));
    }

    // ------------------------------------------------------------------ Frightfur Bear

    @Test void frightfurBearEquipsTheDestroyedMonsterAndGains1000() {
        var d = fresh();
        var bear = d.summonedMonster("Frightfur Bear", 0);
        var foe = d.monster("Beaver Warrior", 1);
        attack(d, bear, foe);
        fire(d, bear);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, foe));
        assertEquals(bear.uid, now(d, foe).equippedToUid());
        assertEquals(3200, d.atk(bear));
    }

    @Test void frightfurBearRefusedAndNotOfferedWithoutSpellTrapZone() {
        var d = fresh();
        var bear = d.summonedMonster("Frightfur Bear", 0);
        for (int i = 0; i < 5; i++) d.setCard("Mystical Space Typhoon", 0);
        var foe = d.monster("Beaver Warrior", 1);
        attack(d, bear, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(2200, d.atk(bear));
    }

    // ------------------------------------------------------------------ Frightfur Wolf

    @Test void wolfAttacksOncePerFusionMaterialAndCannotBeRevived() {
        var d = fresh();
        var sabres = d.monster("Edge Imp Sabres", 0);
        var leo = d.monster("Fluffal Leo", 0);
        var cat = d.monster("Fluffal Cat", 0);
        var wolf = extra(d, "Frightfur Wolf", 0);
        var poly = d.hand("Polymerization", 0);
        d.activate(0, poly);
        resolve(d, sabres, leo, cat);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wolf));
        d.toBattle(d.e.state().turnNumber());
        for (int i = 0; i < 3; i++) {
            d.ok(0, new Action.DeclareAttack(wolf.uid, Action.DeclareAttack.DIRECT));
            d.settle();
        }
        assertEquals(8000 - 6000, d.lp(1), "3 matériels = 3 attaques, directes comprises");
        assertFalse(d.submit(0, new Action.DeclareAttack(wolf.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test void wolfNeedsSabresAndAFluffalAndCannotBeRevived() {
        var d = fresh();
        d.monster("Fluffal Leo", 0);
        d.monster("Fluffal Cat", 0);
        extra(d, "Frightfur Wolf", 0);
        var poly = d.hand("Polymerization", 0);
        assertFalse(offered(d, 0, poly), "sans Edge Imp Sabres");
        var dead = d.grave("Frightfur Wolf", 0);
        var reborn = d.hand("Monster Reborn", 0);
        assertFalse(offered(d, 0, reborn), "non Invocable Spécialement autrement : " + dead);
    }

    // ------------------------------------------------------------------ El Shaddoll Grysta

    @Test void grystaNegatesAnOpponentSpecialSummonAndSendsAShaddoll() {
        var d = fresh();
        var grysta = d.summonedMonster("El Shaddoll Grysta", 0);
        var cost = d.hand("Shaddoll Beast", 0);
        d.endTurn();
        emptyHand(d, 1);
        d.e.state().moveCard(now(d, grysta), ZoneType.MONSTER_ZONE, 0, 0);
        var cyber = d.hand("Cyber Dragon", 1);
        procedure(d, 1, cyber);                        // Invocation Spéciale propre : annulable
        until(d, grysta);
        d.activate(0, grysta);
        resolve(d, cost);
        assertEquals(ZoneType.GRAVEYARD, zone(d, cyber));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
    }

    @Test void grystaDoesNotAnswerWithoutAShaddollInHandNorNormalSummons() {
        var d = fresh();
        var grysta = d.summonedMonster("El Shaddoll Grysta", 0);
        d.endTurn();
        emptyHand(d, 0);
        d.hand("Shaddoll Beast", 0);
        var beaver = d.hand("Beaver Warrior", 1);
        normal(d, 1, beaver);
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(offered(d, 0, grysta), "Invocation Normale");
            d.ok(w.player(), new Action.Pass());
        }
    }

    @Test void grystaInTheGraveRecoversAShaddollSpellTrap() {
        var d = fresh();
        var grysta = d.monster("El Shaddoll Grysta", 0);
        var fusion = d.grave("Shaddoll Fusion", 0);
        var mst = d.hand("Dark Hole", 0);
        d.activate(0, mst);
        d.passAll();
        fire(d, grysta, fusion);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, fusion));
    }

    // ------------------------------------------------------------------ El Shaddoll Shekhinaga

    @Test void shekhinagaNegatesASpecialSummonedMonsterEffectOnly() {
        var d = fresh();
        var shekh = d.summonedMonster("El Shaddoll Shekhinaga", 0);
        var cost = d.hand("Shaddoll Beast", 0);
        d.endTurn();
        emptyHand(d, 1);
        var normalOne = d.monster("Fluffal Owl", 1);             // pas Invoqué Spécialement
        d.hand("Beaver Warrior", 1);
        d.hand("Edge Imp Sabres", 1);
        extra(d, "Frightfur Bear", 1);
        d.monster("Fluffal Bear", 1);
        d.activate(1, normalOne, "owl#fuse");
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(offered(d, 0, shekh), "monstre non Invoqué Spécialement");
            d.ok(w.player(), new Action.Pass());
        }
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, cost));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, normalOne));
    }

    @Test void shekhinagaStopsAndDestroysAnEffectOfASpecialSummonedMonster() {
        var d = fresh();
        var shekh = d.summonedMonster("El Shaddoll Shekhinaga", 0);
        var cost = d.hand("Shaddoll Beast", 0);
        d.endTurn();
        emptyHand(d, 1);
        var owl = d.hand("Fluffal Owl", 1);
        d.deck("Polymerization", 1);
        var reborn = d.hand("Monster Reborn", 1);
        d.e.state().moveCard(owl, ZoneType.GRAVEYARD, 1, -1);
        var bear = d.hand("Fluffal Bear", 1);
        d.e.state().moveCard(bear, ZoneType.GRAVEYARD, 1, -1);
        d.activate(1, reborn, bear);
        d.settle();
        d.grave("Polymerization", 1);
        d.activate(1, now(d, bear), "bear#poly", d.where(1, ZoneType.GRAVEYARD, c -> c.data.name().equals("Polymerization")).getFirst());
        // le coût Sacrifie l'Ours : il n'est plus sur le Terrain, l'activation est annulée mais rien n'est détruit
        until(d, shekh);
        d.activate(0, shekh);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, cost), "rien détruit : pas d'envoi");
        assertEquals(0, d.where(1, ZoneType.HAND, c -> c.data.name().equals("Polymerization")).size(), "activation annulée");
    }

    @Test void shekhinagaDestroysAMonsterStillOnFieldThenSendsAShaddoll() {
        var d = fresh();
        var shekh = d.summonedMonster("El Shaddoll Shekhinaga", 0);
        var cost = d.hand("Shaddoll Beast", 0);
        d.endTurn();
        emptyHand(d, 1);
        var owl = d.grave("Fluffal Owl", 1);
        var reborn = d.hand("Monster Reborn", 1);
        var sabres = d.hand("Edge Imp Sabres", 1);
        var bear = d.monster("Fluffal Bear", 1);
        var fusion = extra(d, "Frightfur Bear", 1);
        d.activate(1, reborn, owl);
        d.settle();
        d.activate(1, now(d, owl), "owl#fuse");
        until(d, shekh);
        d.activate(0, shekh);
        resolve(d, cost);
        assertEquals(ZoneType.GRAVEYARD, zone(d, owl), "détruit");
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, fusion), "effet annulé");
        assertEquals(ZoneType.HAND, zone(d, sabres));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bear));
    }

    // ------------------------------------------------------------------ El Shaddoll Fusion

    @Test void elShaddollFusionIsQuickPlayAndOncePerTurn() {
        var d = fresh();
        var falco = d.hand("Shaddoll Beast", 0);
        var fire = d.monster("Inferno", 0);
        var grysta = extra(d, "El Shaddoll Grysta", 0);
        var spell = d.hand("El Shaddoll Fusion", 0);
        d.activate(0, spell);
        resolve(d, falco, fire);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, grysta));
        var spell2 = d.hand("El Shaddoll Fusion", 0);
        d.hand("Shaddoll Beast", 0);
        extra(d, "El Shaddoll Grysta", 0);
        d.monster("Inferno", 0);
        assertFalse(offered(d, 0, spell2), "1 par tour");
    }

    @Test void elShaddollFusionSetCanBeActivatedInTheOpponentTurn() {
        var d = fresh();
        d.monster("Shaddoll Beast", 0);
        d.monster("Inferno", 0);
        extra(d, "El Shaddoll Grysta", 0);
        var spell = d.setCard("El Shaddoll Fusion", 0);
        d.endTurn();
        emptyHand(d, 1);
        var beaver = d.hand("Beaver Warrior", 1);
        normal(d, 1, beaver);
        until(d, spell);
    }

    // ------------------------------------------------------------------ Fusion Reserve

    @Test void fusionReserveAddsANamedMaterialThenOptionallyPolymerization() {
        var d = fresh();
        var reserve = d.setCard("Fusion Reserve", 0);
        assertFalse(offered(d, 0, reserve), "aucune Fusion à matériels nommés");
        var wolf = extra(d, "Frightfur Wolf", 0);
        var sabres = d.deck("Edge Imp Sabres", 0);
        var poly = d.grave("Polymerization", 0);
        d.activate(0, reserve);
        resolve(d, wolf, sabres, poly);
        assertEquals(ZoneType.HAND, zone(d, sabres));
        assertEquals(ZoneType.HAND, zone(d, poly));
    }

    @Test void fusionReserveLetsYouSkipThePolymerization() {
        var d = fresh();
        var reserve = d.setCard("Fusion Reserve", 0);
        extra(d, "Frightfur Bear", 0);
        var sabres = d.deck("Edge Imp Sabres", 0);
        var poly = d.grave("Polymerization", 0);
        d.activate(0, reserve);
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(0, new Action.Select(s.candidates().subList(0, s.min())));
        }
        assertEquals(ZoneType.HAND, zone(d, sabres));
        assertEquals(ZoneType.GRAVEYARD, zone(d, poly));
    }

    // ------------------------------------------------------------------ Fusion Substitute

    @Test void substituteFusionUsesOnlyFieldMonsters() {
        var d = fresh();
        var sabres = d.monster("Edge Imp Sabres", 0);
        d.hand("Fluffal Bear", 0);
        var bearFusion = extra(d, "Frightfur Bear", 0);
        var spell = d.hand("Fusion Substitute", 0);
        assertFalse(offered(d, 0, spell), "l'Ours est en main");
        var bear = d.monster("Fluffal Bear", 0);
        d.activate(0, spell);
        resolve(d, sabres, bear);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bearFusion));
    }

    @Test void substituteInGraveReturnsAFusionAndDraws() {
        var d = fresh();
        var spell = d.grave("Fusion Substitute", 0);
        assertFalse(offered(d, 0, spell), "aucune Fusion au Cimetière");
        var fusion = d.grave("Frightfur Bear", 0);
        int hand = d.handSize(0);
        d.activate(0, spell, fusion);
        assertEquals(ZoneType.BANISHED, zone(d, spell));
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, fusion));
        assertEquals(hand + 1, d.handSize(0));
    }

    // ------------------------------------------------------------------ Shadow Veil

    @Test void veilPumps300AndComesBackAsANormalMonsterOnADirectAttack() {
        var d = fresh();
        var mine = d.monster("Beaver Warrior", 0);
        var veil = d.setCard("The Phantom Knights of Shadow Veil", 0);
        d.activate(0, veil, mine);
        d.settle();
        assertEquals(1500, d.atk(mine));
        d.e.state().moveCard(mine, ZoneType.GRAVEYARD, 0, -1);
        d.endTurn();
        var foe = d.monster("Summoned Skull", 1);
        attack(d, foe, null);
        fire(d, veil);
        d.passAll();
        var knight = now(d, veil);
        assertEquals(ZoneType.MONSTER_ZONE, knight.zone());
        assertEquals(DEF, knight.position());
        assertTrue(knight.isNormalMonster());
        assertFalse(knight.isTrapMonster());
        assertFalse(knight.data.isTrap());
        assertEquals(300, knight.data.monster().def());
        d.settle();
        assertEquals(8000, d.lp(0));
        var hole = d.hand("Dark Hole", 1);
        d.advanceTo(d.e.state().turnNumber(), Phase.MAIN2);
        d.activate(1, hole);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, veil), "bannie quand elle quitte le Terrain");
    }

    @Test void veilDoesNothingWhenTheOpponentAttacksAMonster() {
        var d = fresh();
        var veil = d.grave("The Phantom Knights of Shadow Veil", 0);
        var mine = d.monster("Summoned Skull", 0);
        d.endTurn();
        var foe = d.monster("Beaver Warrior", 1);
        attack(d, foe, mine);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, veil));
    }

    // ------------------------------------------------------------------ First of the Dragons

    @Test void firstOfTheDragonsNeedsTwoNormalMonsters() {
        var d = fresh();
        var one = d.monster("Beaver Warrior", 0);
        var effect = d.monster("Fluffal Leo", 0);
        var first = extra(d, "First of the Dragons", 0);
        var poly = d.hand("Polymerization", 0);
        assertFalse(offered(d, 0, poly), "1 seul Monstre Normal");
        var two = d.hand("Summoned Skull", 0);
        d.activate(0, poly);
        resolve(d, one, two);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, first));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, effect));
        // un seul exemplaire
        d.monster("Beaver Warrior", 0);
        d.monster("Beaver Warrior", 0);
        extra(d, "First of the Dragons", 0);
        var poly2 = d.hand("Polymerization", 0);
        assertFalse(offered(d, 0, poly2), "« Vous ne pouvez contrôler qu'1 »");
    }

    @Test void firstOfTheDragonsSurvivesBattleExceptAgainstNormalMonstersAndIgnoresMonsterEffects() {
        var d = fresh();
        var first = d.summonedMonster("First of the Dragons", 0);
        var dark = d.monster("Fluffal Leo", 1);
        d.e.state().card(dark.uid).setPosition(ATK);
        var big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, first, big);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, first), "battu par un Monstre Normal");
        var d2 = fresh();
        var f2 = d2.summonedMonster("First of the Dragons", 0);
        var cyber = d2.monster("Cyber Dragon", 1);
        d2.e.state().card(f2.uid).setPosition(ATK);
        var strong = d2.monster("Jinzo", 1);
        d2.endTurn();
        var reborn = d2.monster("Ultimate Ancient Gear Golem", 1);
        attack(d2, reborn, f2);
        d2.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d2, f2), "indestructible contre un monstre à Effet");
        assertTrue(d2.lp(0) < 8000, "dommages subis quand même");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d2, cyber));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d2, strong));
    }

    @Test void firstOfTheDragonsIsUnaffectedByMonsterEffects() {
        var d = fresh();
        var first = d.summonedMonster("First of the Dragons", 0);
        d.endTurn();
        var mobius = d.hand("Man-Eater Bug", 1);
        d.e.state().moveCard(mobius, ZoneType.MONSTER_ZONE, 1, 0);
        now(d, mobius).setPosition(DOWN);
        now(d, mobius).setTurnPlaced(0);
        d.ok(1, new Action.FlipSummon(mobius.uid));
        fire(d, mobius, first);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, first));
    }

    // ------------------------------------------------------------------ Oracle of the Herald

    @Test void oracleRitualSummonsWithTwelveLevelsAndCannotBeAnswered() {
        var d = fresh();
        var ultimate = d.hand("Herald of Ultimateness", 0);
        var spell = d.hand("Oracle of the Herald", 0);
        var a = d.hand("Summoned Skull", 0);              // Niveau 6
        assertFalse(offered(d, 0, spell), "6 < 12");
        var b = d.monster("Summoned Skull", 0);
        d.setCard("Book of Moon", 1);
        d.activate(0, spell);
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertTrue(d.e.activatable(1).isEmpty(), "l'adversaire ne peut pas répondre");
            d.ok(w.player(), new Action.Pass());
        }
        resolve(d, a, b);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ultimate));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
    }

    // ------------------------------------------------------------------ Gogogo Goram

    @Test void goramChangesPositionWhenSummonedAndSendsAGogogoWhenDestroyed() {
        var d = fresh();
        var goram = d.hand("Gogogo Goram", 0);
        normal(d, 0, goram);
        d.settle();
        assertEquals(DEF, now(d, goram).position());
        var golem = d.deck("Gogogo Golem", 0);
        var hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        resolve(d, golem);
        assertEquals(ZoneType.GRAVEYARD, zone(d, golem));
    }

    @Test void goramFlipSummonedGoesToDefense() {
        var d = fresh();
        var goram = d.monster("Gogogo Goram", 0, DOWN);
        d.ok(0, new Action.FlipSummon(goram.uid));
        d.settle();
        assertEquals(DEF, now(d, goram).position());
    }

    @Test void goramNotDestroyedFromHandDoesNotSend() {
        var d = fresh();
        var goram = d.hand("Gogogo Goram", 0);
        var golem = d.deck("Gogogo Golem", 0);
        var burial = d.hand("Foolish Burial", 0);
        var other = d.deck("Gogogo Goram", 0);
        d.activate(0, burial);
        d.passThenPick(other);
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, golem));
        assertEquals(ZoneType.HAND, zone(d, goram));
    }

    // ------------------------------------------------------------------ Different Dimension Encounter

    @Test void encounterSummonsOneBanishedMonsterForEachPlayerFaceDown() {
        var d = fresh();
        var trap = d.setCard("Different Dimension Encounter", 0);
        var mine = d.banished("Summoned Skull", 0);
        assertFalse(offered(d, 0, trap), "l'adversaire n'a rien");
        var theirs = d.banished("Beaver Warrior", 1);
        d.activate(0, trap);
        resolve(d, mine, theirs);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(0, now(d, mine).controller());
        assertEquals(DOWN, now(d, mine).position());
        assertEquals(1, now(d, theirs).controller());
        assertEquals(DOWN, now(d, theirs).position());
    }
}
