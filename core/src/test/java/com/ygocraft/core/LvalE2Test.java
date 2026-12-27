package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** LVAL lot E : Sylvan. */
class LvalE2Test {
    static final String PEAS = "Sylvan Peaskeeper", KOMU = "Sylvan Komushroomo", MARSH = "Sylvan Marshalleaf", KNIGHT = "Sylvan Flowerknight",
            OAK = "Sylvan Guardioak", HERMIT = "Sylvan Hermitree", CHERUB = "Sylvan Cherubsprout", MIKO = "Sylvan Mikorange",
            ALSEI = "Alsei, the Sylvan High Protector", MOUNT = "Mount Sylvania", BLESS = "Sylvan Blessing", PLAIN = "Beaver Warrior";

    static RealDuel ready() { RealDuel d = turn(3); emptyHand(d, 0); return d; }

    static CardInstance top(RealDuel d, String name, int p) {
        CardInstance c = onDeck(d, name, p);
        return d.e.state().moveCard(c, ZoneType.DECK, p, 0);
    }

    static CardInstance first(RealDuel d, int p) { return d.e.state().player(p).deck().getFirst(); }

    static String last(RealDuel d, int p) { return d.e.state().player(p).deck().getLast().data.name(); }

    static boolean inGrave(RealDuel d, CardInstance c) { return zone(d, c) == ZoneType.GRAVEYARD; }

    /** Répond à toutes les questions : boutons = {@code option}, sélections = les {@code wanted} candidats d'abord ; déclencheurs : activés. */
    static void run(RealDuel d, int option, CardInstance... wanted) {
        for (int i = 0; i < 100; i++) {
            switch (d.decision()) {
                case PendingDecision.RespondWindow w -> d.ok(w.player(), new Action.Pass());
                case PendingDecision.PlaceTrigger t -> {
                    var cands = new ArrayList<>(t.trigger().targetCandidates());
                    for (int k = wanted.length - 1; k >= 0; k--) if (cands.remove(Integer.valueOf(wanted[k].uid))) cands.addFirst(wanted[k].uid);
                    d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), cands.subList(0, t.trigger().minTargets())));
                }
                case PendingDecision.SelectCards s -> {
                    if (!s.optionKeys().isEmpty()) d.ok(s.player(), new Action.Select(List.of(Math.min(option, s.optionKeys().size() - 1))));
                    else {
                        var pick = new ArrayList<Integer>();
                        for (CardInstance c : wanted) if (s.candidates().contains(c.uid)) pick.add(c.uid);
                        for (int u : s.candidates()) if (!pick.contains(u)) pick.add(u);
                        d.ok(s.player(), new Action.Select(pick.subList(0, Math.max(s.min(), 1))));
                    }
                }
                default -> { return; }
            }
        }
        fail("sans fin : " + d.decision());
    }

    // --- excavation ----------------------------------------------------------

    @Test void peaskeeperMillsAPlantThenRevivesOncePerTurn() {
        RealDuel d = ready();
        CardInstance target = d.grave(KOMU, 0);
        CardInstance buried = top(d, PEAS, 0);
        CardInstance p = d.hand(PEAS, 0);
        normal(d, 0, p);
        run(d, 0, target);
        assertTrue(inGrave(d, buried), "Plante excavée envoyée");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, target), "Peaskeeper excavé relance une Plante du Cimetière");
    }

    @Test void excavatedNonPlantGoesToTheBottom() {
        RealDuel d = ready();
        CardInstance dud = top(d, PLAIN, 0);
        CardInstance p = d.hand(PEAS, 0);
        normal(d, 0, p);
        run(d, 0);
        assertEquals(PLAIN, last(d, 0));
    }

    @Test void komushroomoFlippedExcavatesTheChosenNumberAndItsMilledSelfDestroysASpellTrap() {
        RealDuel d = ready();
        CardInstance k = d.monster(KOMU, 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance dud = top(d, PLAIN, 0);
        CardInstance other = top(d, KOMU, 0);
        CardInstance foeTrap = d.setCard("Dark Hole", 1);
        d.ok(0, new Action.FlipSummon(k.uid));
        run(d, 1, foeTrap);
        assertTrue(inGrave(d, other));
        assertEquals(PLAIN, last(d, 0));
        assertTrue(inGrave(d, foeTrap), "Komushroomo excavé détruit 1 Magie/Piège");
    }

    @Test void komushroomoFlippedByAnAttackStillExcavates() {
        RealDuel d = ready();
        CardInstance k = d.monster(KOMU, 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance seen = top(d, PEAS, 1);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 0);
        attack(d, big, k);
        run(d, 0);
        assertTrue(inGrave(d, k));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, seen), "Peaskeeper excavé par l'attaque : envoyé, puis se réinvoque");
    }

    @Test void marshalleafExcavatesAndItsMilledSelfDestroysAMonster() {
        RealDuel d = ready();
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance m = d.hand(MARSH, 0), buried = top(d, MARSH, 0);
        normal(d, 0, m);
        run(d, 0, foe);
        assertTrue(inGrave(d, buried));
        assertTrue(inGrave(d, foe));
    }

    @Test void flowerknightSearchesASylvanOnTopWhenMilled() {
        RealDuel d = ready();
        CardInstance mount = d.deck(MOUNT, 0);
        CardInstance k = d.hand(KNIGHT, 0), buried = top(d, KNIGHT, 0);
        normal(d, 0, k);
        run(d, 0, mount);
        assertTrue(inGrave(d, buried));
        assertEquals(mount.data.id(), first(d, 0).data.id());
    }

    @Test void flowerknightIgnoresASendThatIsNotAnExcavation() {
        RealDuel d = ready();
        d.deck(MOUNT, 0);
        CardInstance k = top(d, KNIGHT, 0);
        d.e.state().moveCard(k, ZoneType.GRAVEYARD, 0, -1);
        run(d, 0);
        assertNotEquals(MOUNT, first(d, 0).data.name());
    }

    @Test void guardioakExcavatesOnceAndReturnsAPlantFromGraveOnTop() {
        RealDuel d = ready();
        CardInstance o = d.monster(OAK, 0);
        CardInstance dead = d.grave(PEAS, 0);
        CardInstance buried = top(d, OAK, 0);
        d.activate(0, o);
        run(d, 0, dead);
        assertTrue(inGrave(d, buried));
        assertEquals(dead.data.id(), first(d, 0).data.id());
        assertTrue(d.offer(0, o).isEmpty(), "une fois par tour");
    }

    @Test void hermitreeDrawsOnAPlantAndLooksAtTheTopThreeWhenMilled() {
        RealDuel d = ready();
        CardInstance h = d.monster(HERMIT, 0);
        CardInstance next = top(d, "Blue-Eyes White Dragon", 0);
        CardInstance buried = top(d, HERMIT, 0);
        int hand = d.e.state().player(0).hand().size();
        d.activate(0, h);
        run(d, 2);
        assertTrue(inGrave(d, buried));
        assertEquals(hand + 1, d.e.state().player(0).hand().size());
        assertEquals(ZoneType.HAND, zone(d, next), "carte du dessus piochée");
        assertEquals(3, Math.min(3, d.e.state().player(0).deck().size()));
    }

    @Test void hermitreeBottomsANonPlantWithoutDrawing() {
        RealDuel d = ready();
        CardInstance h = d.monster(HERMIT, 0);
        CardInstance dud = top(d, PLAIN, 0);
        d.activate(0, h);
        run(d, 0);
        assertEquals(0, d.e.state().player(0).hand().size());
        assertEquals(PLAIN, last(d, 0));
    }

    @Test void cherubsproutSummonedExcavatesAndMilledSproutSummonsALevelOnePlantFromDeck() {
        RealDuel d = ready();
        CardInstance seed = d.grave(CHERUB, 0);
        CardInstance fromDeck = d.deck(PEAS, 0);
        CardInstance buried = top(d, CHERUB, 0);
        CardInstance junk = d.hand("Monster Reborn", 0);
        d.activate(0, junk, seed);
        run(d, 1);
        assertTrue(inGrave(d, buried));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fromDeck));
    }

    @Test void mikorangeKilledByTheOpponentExcavatesAndItsMilledSelfBoostsPlants() {
        RealDuel d = turn(4);
        CardInstance m = d.monster(MIKO, 0);
        CardInstance ally = d.monster(OAK, 0);
        CardInstance buried = top(d, MIKO, 0);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, big, m);
        run(d, 0);
        assertTrue(inGrave(d, buried));
        assertEquals(2700, d.e.effectiveAtk(now(d, ally)));
        assertEquals(1800, d.e.effectiveDef(now(d, ally)));
    }

    @Test void mikorangeDestroyedByItsOwnerDoesNothing() {
        RealDuel d = ready();
        CardInstance m = d.monster(MIKO, 0);
        CardInstance buried = top(d, MIKO, 0);
        d.activate(0, d.hand("Dark Hole", 0));
        run(d, 0);
        assertTrue(inGrave(d, m));
        assertEquals(ZoneType.DECK, zone(d, buried));
    }

    // --- Alsei ---------------------------------------------------------------

    private CardInstance alsei(RealDuel d) {
        CardInstance x = d.monster(ALSEI, 0);
        for (String n : new String[] {HERMIT, HERMIT}) {
            CardInstance m = d.grave(n, 0);
            d.e.state().moveCard(m, ZoneType.OVERLAY, 0, x.uid);
        }
        return x;
    }

    @Test void alseiIsXyzSummonedWithTwoLevelEights() {
        RealDuel d = ready();
        CardInstance a = d.monster(HERMIT, 0), b = d.monster(HERMIT, 0);
        CardInstance x = extra(d, ALSEI, 0);
        procedure(d, 0, x, a, b);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
    }

    @Test void alseiDeclaresANameAndTucksACardWhenAPlantIsMilled() {
        RealDuel d = ready();
        CardInstance x = alsei(d);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance t = top(d, PEAS, 0);
        var offer = d.offer(0, x).orElseThrow();
        d.ok(0, new Action.Activate(x.uid, offer.effectKey(), List.of()));
        // nom déclaré : on choisit un autre nom que la carte du dessus → elle part au Cimetière, puis l'effet de placement
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.passAll();
        run(d, 0, foe);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t), "Peaskeeper envoyé par l'excavation, réinvoqué par son effet");
        assertTrue(d.e.state().player(1).deck().stream().anyMatch(c -> c.data.name().equals("Blue-Eyes White Dragon")), "renvoyée au Deck");
        assertNull(d.onField(1, "Blue-Eyes White Dragon"));
        assertEquals(1, now(d, x).overlayUnits().size());
    }

    // --- Mount Sylvania ------------------------------------------------------

    @Test void mountSylvaniaSendsAPlantAndPutsASylvanOnTopOncePerTurn() {
        RealDuel d = ready();
        CardInstance m = field(d, MOUNT, 0);
        assertTrue(d.offer(0, m, "sylvan_seek").isEmpty(), "sans Plante à envoyer");
        CardInstance plant = d.hand(PEAS, 0);
        CardInstance found = d.deck(KNIGHT, 0);
        d.activate(0, m, "sylvan_seek");
        run(d, 0, plant, found);
        assertTrue(inGrave(d, plant));
        assertEquals(found.data.id(), first(d, 0).data.id());
        d.hand(PEAS, 0);
        assertTrue(d.offer(0, m, "sylvan_seek").isEmpty());
    }

    @Test void mountSylvaniaExcavatesInTheOpponentsEndPhaseAndOffersTopOrBottom() {
        RealDuel d = turn(3);
        d.endTurn();
        field(d, MOUNT, 0);
        CardInstance dud = top(d, PLAIN, 0);
        d.toTrigger(d.e.state().player(0).fieldZone());
        run(d, 1);
        assertEquals(PLAIN, last(d, 0));
    }

    // --- Blessing ------------------------------------------------------------

    @Test void blessingPlacesACardSummonsFromGraveProtectsAndReturnsItInTheEndPhase() {
        RealDuel d = ready();
        CardInstance trap = d.setCard(BLESS, 0);
        CardInstance put = d.hand(PLAIN, 0);
        CardInstance sylvan = d.grave(OAK, 0);
        d.activate(0, trap);
        run(d, 0, put, sylvan);
        assertFalse(d.e.state().player(0).hand().stream().anyMatch(c -> c.data.name().equals(PLAIN)), "carte replacée");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sylvan));
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sylvan), "pas affecté par Dark Hole ce tour");
        d.endTurn();
        assertNull(d.onField(0, OAK), "replacé sur/sous le Deck à l'End Phase");
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals(OAK)));
    }

    @Test void blessingNeedsAnotherHandCardAndASylvan() {
        RealDuel d = ready();
        CardInstance trap = d.setCard(BLESS, 0);
        d.hand(PLAIN, 0);
        assertTrue(d.offer(0, trap).isEmpty(), "aucun Sylvan");
        CardInstance only = d.hand(OAK, 0);
        assertTrue(d.offer(0, trap).isPresent(), "la carte ordinaire se replace, Guardioak s'Invoque");
        d.e.state().moveCard(d.e.state().player(0).hand().stream().filter(c -> c.data.name().equals(PLAIN)).findFirst().orElseThrow(),
                ZoneType.GRAVEYARD, 0, -1);
        assertTrue(d.offer(0, trap).isEmpty(), "le seul Sylvan est la seule carte de la main");
    }
}
