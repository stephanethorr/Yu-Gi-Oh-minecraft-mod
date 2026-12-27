package com.ygocraft.core;

import com.ygocraft.core.WireDuelTest.Wire;
import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** BP01 lots A-D : les effets que le fuzz « joueur » n'atteint pas, et les boutons hors de la zone Monstre, joués par le réseau. */
class Bp01JWireTest {

    static Wire wire() {
        Wire w = new Wire(false);
        w.advanceTo(3, "MAIN1");
        return w;
    }

    static CardInstance xyz(Wire w, String name, int p, int units) {
        CardInstance x = w.setup.summonedMonster(name, p);
        for (int i = 0; i < units; i++) w.engine.state().moveCard(w.setup.hand("Beaver Warrior", p), ZoneType.OVERLAY, p, x.uid);
        return x;
    }

    static void passResponses(Wire w) {
        for (int i = 0; i < 10 && w.prompt[w.acting()].kind() == PromptKind.RESPOND; i++) w.send(w.acting(), new Action.Pass());
    }

    static boolean procedureShown(Wire w, CardInstance c) {
        return w.view[c.owner].markersOf(c.uid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE));
    }

    /** Régression : un choix de coût refusé annule l'activation, mais le client gardait la question : Duel bloqué. */
    @Test
    void refusedSpellbookOfLifeChoiceGivesTheHandBack() {
        Wire w = wire();
        CardInstance life = w.setup.hand("Spellbook of Life", 0), secrets = w.setup.hand("Spellbook of Secrets", 0);
        CardInstance m1 = w.setup.grave("Dark Magician", 0), m2 = w.setup.grave("Magician's Valkyria", 0);
        w.refresh();
        w.activate(0, life);
        if (w.prompt[0].kind() != PromptKind.SELECT) fail("choix du coût attendu : " + w.prompt[0]);
        var bad = new Action.Select(List.of(m1.uid, m2.uid));            // aucun Livre révélé
        var out = w.session.handle(w.seats[0], new com.ygocraft.core.protocol.Message.DuelActionMsg("wire", w.prompt[0].seq(), bad), w.tick++);
        assertTrue(out.stream().anyMatch(o -> o.message() instanceof com.ygocraft.core.protocol.Message.ActionRejected));
        w.receive(out.stream().filter(o -> !(o.message() instanceof com.ygocraft.core.protocol.Message.ActionRejected)).toList());
        assertEquals(PromptKind.OPEN, w.prompt[0].kind(), "nouvelle invite reçue");
        w.activate(0, life);
        w.send(0, new Action.Select(List.of(secrets.uid, m2.uid)));
        passResponses(w);
        if (w.prompt[0].kind() == PromptKind.SELECT) w.send(0, new Action.Select(List.of(m1.uid)));
        w.settle();
        assertEquals(ZoneType.MONSTER_ZONE, w.seen(1, m1.uid).zone());
    }

    @Test
    void galaxyDestroyerIsOfferedOnlyWithBackrowAndAllowsNoResponse() {
        Wire w = wire();
        CardInstance x = xyz(w, "Superdimensional Robot Galaxy Destroyer", 0, 1);
        w.refresh();
        assertFalse(w.isOffered(0, x.uid), "aucune Magie/Piège adverse");
        CardInstance mst = w.setup.setCard("Mystical Space Typhoon", 1);
        w.refresh();
        w.activate(0, x);
        assertNotEquals(PromptKind.RESPOND, w.prompt[1].kind(), "aucune réponse de Magie/Piège");
        w.settle();
        assertEquals(ZoneType.GRAVEYARD, w.seen(0, mst.uid).zone());
    }

    @Test
    void generationForceNeedsAnXyzAndShowsTheSearch() {
        Wire w = wire();
        CardInstance force = w.setup.hand("Generation Force", 0);
        CardInstance found = w.setup.deck("Xyz Soul", 0);
        w.refresh();
        assertFalse(w.isOffered(0, force.uid));
        xyz(w, "Gem-Knight Pearl", 0, 0);
        w.refresh();
        w.activate(0, force);
        passResponses(w);
        if (w.prompt[0].kind() == PromptKind.SELECT) w.send(0, new Action.Select(List.of(found.uid)));
        w.settle();
        assertEquals(ZoneType.HAND, w.seen(0, found.uid).zone());
    }

    @Test
    void merrowgeistOffersToShuffleTheMonsterItDestroyed() {
        Wire w = wire();
        CardInstance geist = xyz(w, "Evigishki Merrowgeist", 0, 1);
        CardInstance foe = w.setup.monster("Beaver Warrior", 1);
        w.refresh();
        w.advanceTo(3, "BATTLE");
        w.send(0, new Action.DeclareAttack(geist.uid, foe.uid));
        for (int i = 0; i < 20 && w.prompt[w.acting()].kind() == PromptKind.RESPOND; i++) w.send(w.acting(), new Action.Pass());
        var p = w.prompt[0];                                             // « vous pouvez » : déclencheur, puis le Matériel
        assertEquals(PromptKind.TRIGGER, p.kind(), "" + p);
        assertTrue(p.optional());
        w.send(0, new Action.Activate(geist.uid, "shuffle", List.of()));
        var q = w.prompt[0];
        w.send(0, new Action.Select(List.of(q.activatable().getFirst().uid())));
        w.settle();
        assertEquals(ZoneType.DECK, foe.zone());
    }

    @Test
    void lavalvalChainSendsRevivalGolemWhoseOwnerGetsTheChoice() {
        Wire w = wire();
        CardInstance chain = xyz(w, "Lavalval Chain", 0, 1);
        CardInstance golem = w.setup.deck("Revival Golem", 0);
        w.refresh();
        w.activate(0, chain);
        for (int i = 0; i < 20 && w.engine.state().card(golem.uid).zone() == ZoneType.DECK; i++) {
            int s = w.acting();
            var p = w.prompt[s];
            if (p.kind() == PromptKind.SELECT) {
                assertEquals(0, s);
                boolean search = p.activatable().stream().anyMatch(a -> a.uid() == golem.uid);
                w.send(s, new Action.Select(List.of(search ? golem.uid : p.activatable().getFirst().uid())));
            } else w.send(s, new Action.Pass());
        }
        assertEquals(PromptKind.TRIGGER, w.prompt[0].kind(), "Golem propose ses effets : " + w.prompt[0]);
        List<ActivatableEffect> golemEffects = w.prompt[0].activatable().stream().filter(a -> a.uid() == golem.uid).toList();
        assertFalse(golemEffects.isEmpty());
        w.activate(0, golem);
        w.settle();
        ZoneType end = w.engine.state().card(golem.uid).zone();
        assertTrue(end == ZoneType.HAND || end == ZoneType.MONSTER_ZONE, "" + end);
    }

    @Test
    void graveyardButtonsAppearOnlyWhenPayable() {
        Wire w = wire();
        CardInstance head = w.setup.grave("Chronomaly Colossal Head", 0);
        CardInstance destroyer = w.setup.grave("Prophecy Destroyer", 0);
        CardInstance lady = w.setup.grave("Laval Lakeside Lady", 0);
        CardInstance set = w.setup.setCard("Mirror Force", 1);
        w.setup.grave("Spellbook of Secrets", 0);
        w.setup.grave("Spellbook of Power", 0);
        w.setup.grave("Laval Miller", 0);
        w.refresh();
        for (CardInstance c : List.of(head, destroyer, lady)) assertFalse(w.isOffered(0, c.uid), "" + c);
        CardInstance foe = w.setup.monster("Celtic Guardian", 1);       // Niveau 4 : Colossal Head
        w.setup.grave("Spellbook of Life", 0);                          // 3e Livre
        w.setup.grave("Laval Burner", 0);                               // 3e nom Laval
        w.refresh();
        for (CardInstance c : List.of(head, destroyer, lady)) assertTrue(w.isOffered(0, c.uid), "" + c);
        assertEquals(List.of(set.uid), w.offered(0, lady.uid).targetCandidates(), "la carte Posée adverse est surlignée");
        assertTrue(w.seen(0, set.uid).hidden());
        assertTrue(w.offered(0, head.uid).targetCandidates().contains(foe.uid));
    }

    @Test
    void procedureButtonsSummonFromHandWhenTheConditionHolds() {
        for (String[] c : new String[][]{{"Chronomaly Moai", "Chronomaly Golden Jet"}, {"Geargiaccelerator", "Geargiarsenal"}}) {
            Wire w = wire();
            CardInstance card = w.setup.hand(c[0], 0);
            w.refresh();
            assertTrue(procedureShown(w, card), c[0]);
            assertFalse(w.view[1].markersOf(card.uid).stream().findAny().isPresent(), "rien pour l'adversaire");
            w.setup.monster(c[1], 0);
            w.refresh();
            w.send(0, new Action.ProcedureSummon(card.uid, List.of(), Action.ANY_ZONE));
            w.settle();
            assertEquals(ZoneType.MONSTER_ZONE, w.seen(1, card.uid).zone(), c[0]);
        }
    }

    @Test
    void compulsoryEscapeDeviceAsksEachOwnerForTheirOwnMonster() {
        Wire w = wire();
        CardInstance device = w.setup.setCard("Compulsory Escape Device", 0);
        CardInstance a = w.setup.monster("Beaver Warrior", 0), a2 = w.setup.monster("Celtic Guardian", 0);
        CardInstance b = w.setup.monster("Beaver Warrior", 1), b2 = w.setup.monster("Celtic Guardian", 1);
        w.refresh();
        w.activate(0, device);
        passResponses(w);
        for (var pick : new CardInstance[]{a, b}) {
            int s = pick.owner;
            assertEquals(PromptKind.SELECT, w.prompt[s].kind(), "choix du joueur " + s);
            assertEquals(2, w.prompt[s].activatable().size());
            w.send(s, new Action.Select(List.of(pick.uid)));
        }
        w.settle();
        assertEquals(ZoneType.DECK, a.zone());
        assertEquals(ZoneType.DECK, b.zone());
        assertEquals(ZoneType.MONSTER_ZONE, w.seen(0, a2.uid).zone());
        assertEquals(ZoneType.MONSTER_ZONE, w.seen(0, b2.uid).zone());
    }
}
