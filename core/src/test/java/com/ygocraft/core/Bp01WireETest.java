package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.Bp01WireKit.turn;
import static org.junit.jupiter.api.Assertions.*;

/** Lot E joué par le protocole : Vylon, Gishki, Gusto. */
class Bp01WireETest {
    private static final BattlePosition DEF = BattlePosition.FACE_UP_DEFENSE;

    private static CardInstance union(Bp01WireKit k, String name, CardInstance holder) {
        CardInstance u = k.mon(name, 0);
        k.sync();
        assertFalse(k.offered(0, u, "union_unequip"), "pas encore équipée");
        k.act(0, u, "union_equip", holder);
        k.done();
        return u;
    }

    @Test
    void pentachlorTargetsACardAfterTheHolderKills() {
        Bp01WireKit k = turn(3);
        CardInstance host = k.mon("Vylon Stigma", 0);
        CardInstance penta = union(k, "Vylon Pentachloro", host);
        CardInstance foe = k.mon("Beaver Warrior", 1), trap = k.set("Mirror Force", 1);
        k.sync();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, k.zone(penta));
        k.battle(3);
        k.attack(host, foe);
        k.send(1, new Action.Pass());
        k.trigger(0, penta, trap);
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(trap));
    }

    @Test
    void tesseractRevivesFromTheGraveyardAfterTheHolderKills() {
        Bp01WireKit k = turn(3);
        CardInstance host = k.mon("Vylon Stigma", 0);
        CardInstance tess = union(k, "Vylon Tesseract", host);
        CardInstance dead = k.grave("Vylon Pentachloro", 0), big = k.grave("Vylon Disigma", 0), foe = k.mon("Beaver Warrior", 1);
        k.sync();
        k.battle(3);
        k.attack(host, foe);
        k.trigger(0, tess, dead);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(dead));
        assertEquals(ZoneType.GRAVEYARD, k.zone(big));
    }

    @Test
    void stigmaHighlightsOnlyCardsThatHaveAPartner() {
        Bp01WireKit k = turn(1);
        CardInstance stigma = k.mon("Vylon Stigma", 0), other = k.mon("Vylon Tesseract", 0), beaver = k.mon("Beaver Warrior", 0),
                foe = k.mon("Beaver Warrior", 1);
        CardInstance seg = k.hand("Vylon Segment", 0);
        k.sync();
        assertFalse(k.offered(0, stigma, "rewire"), "aucun Équipement");
        k.act(0, seg, stigma);
        k.done();
        assertEquals(List.of(other.uid, seg.uid).stream().sorted().toList(), k.highlighted(0, stigma).stream().sorted().toList(),
                "ni " + beaver + " ni " + foe + " ne peuvent porter Segment, Stigma le porte déjà");
        k.act(0, stigma, "rewire", seg, other);
        k.done();
        assertEquals(other.uid, k.now(seg).equippedToUid());
        assertFalse(k.offered(0, stigma, "rewire"));
    }

    @Test
    void visionIsOfferedFromTheHandOnlyWithAGishkiRitualInDeck() {
        Bp01WireKit k = turn(1);
        CardInstance vision = k.hand("Gishki Vision", 0), buried = k.grave("Gishki Vision", 0);
        k.sync();
        assertFalse(k.offered(0, vision), "rien à chercher");
        CardInstance lev = k.deck("Evigishki Levianima", 0);
        k.sync();
        assertTrue(k.offered(0, vision));
        assertFalse(k.offered(0, buried), "pas depuis le Cimetière");
        k.act(0, vision);
        k.pick(0, lev);
        k.done();
        assertEquals(ZoneType.HAND, k.zone(lev));
        assertEquals(ZoneType.GRAVEYARD, k.zone(vision));
    }

    @Test
    void emiliaNegatesTrapsAndComesBack() {
        Bp01WireKit k = turn(1);
        k.mon("Gishki Avance", 0);
        CardInstance emilia = k.hand("Gishki Emilia", 0), trap = k.set("Mirror Force", 1);
        k.sync();
        k.normal(emilia);
        k.done();
        assertFalse(k.offered(1, trap));
        k.w.advanceTo(2, "MAIN1");
        assertEquals(ZoneType.HAND, k.zone(emilia));
    }

    @Test
    void molluskAsksTopOrBottomThenTheOrder() {
        Bp01WireKit k = turn(1);
        CardInstance mollusk = k.mon("Gishki Mollusk", 0), typhoon = k.hand("Dark Hole", 0);
        CardInstance a = k.top("Pot of Greed", 0), b = k.top("Mirror Force", 0), c = k.top("Raigeki", 0);
        k.sync();
        k.act(0, typhoon);
        k.option(0, 1);                                     // dessous
        var p = k.question(0);
        assertEquals(3, p.activatable().size());
        k.pick(0, a, b, c);
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(mollusk));
        List<CardInstance> deck = k.w.engine.state().player(0).deck();
        assertFalse(List.of(a.uid, b.uid, c.uid).contains(deck.getFirst().uid), "envoyées sous le Deck");
        assertTrue(k.w.view[1].cards().stream().noneMatch(v -> v.uid() == a.uid && !v.hidden()), "ordre secret");
    }

    @Test
    void falcoSetsAGustoFromTheDeck() {
        Bp01WireKit k = turn(1);
        CardInstance falco = k.mon("Gusto Falco", 0), hole = k.hand("Dark Hole", 0), egul = k.deck("Gusto Egul", 0);
        k.sync();
        k.act(0, hole);
        k.trigger(0, falco);
        k.pick(0, egul);
        k.done();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, k.now(egul).position());
        assertTrue(k.w.seen(1, egul.uid).hidden(), "face verso : caché à l'adversaire");
    }

    @Test
    void kamuiFlipsIntoAGustoTuner() {
        Bp01WireKit k = turn(1);
        CardInstance kamui = k.mon("Kamui, Hope of Gusto", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance egul = k.deck("Gusto Egul", 0), griffin = k.deck("Gusto Griffin", 0);
        k.sync();
        k.send(0, new Action.FlipSummon(kamui.uid));
        var p = k.question(0);
        assertTrue(p.activatable().stream().noneMatch(a -> a.uid() == griffin.uid), "Griffin n'est pas Syntoniseur");
        k.pick(0, egul);
        if (k.w.prompt[0].kind() == com.ygocraft.core.protocol.Message.PromptKind.SELECT) k.option(0, 0);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(egul));
    }

    @Test
    void gustkrakenShowsTwoHiddenCardsOfTheOpponentToTheSummonerOnly() {
        Bp01WireKit k = turn(1);
        CardInstance kraken = k.hand("Evigishki Gustkraken", 0), mirror = k.hand("Gishki Aquamirror", 0),
                fodder = k.hand("Summoned Skull", 0);
        CardInstance x = k.hand("Pot of Greed", 1), y = k.hand("Mirror Force", 1);
        k.sync();
        k.act(0, mirror);
        k.pick(0, kraken);
        k.pick(0, fodder);
        for (int i = 0; i < 3 && k.w.prompt[0].kind() == com.ygocraft.core.protocol.Message.PromptKind.SELECT
                && k.w.prompt[0].activatable().getFirst().effectKey().startsWith("opt:"); i++) k.option(0, 0);
        var p = k.question(0);
        assertEquals(2, p.activatable().size());
        assertTrue(p.activatable().stream().noneMatch(a -> a.effectKey().equals("0")), "les 2 cartes sont montrées");
        k.pick(0, x);
        k.done();
        assertTrue(k.w.engine.state().player(1).hand().stream().noneMatch(c -> c.data == x.data), "mélangée dans son Deck");
        assertTrue(k.w.seen(0, y.uid).hidden(), "l'autre carte redevient cachée");
    }

    @Test
    void daigustoFalcosBoostsGustosWhenSynchroSummoned() {
        Bp01WireKit k = turn(1);
        CardInstance tuner = k.mon("Gusto Falco", 0), body = k.mon("Gusto Griffin", 0), other = k.mon("Kamui, Hope of Gusto", 0),
                falcos = k.extra("Daigusto Falcos", 0);
        k.sync();
        assertEquals(200, k.atk(other));
        k.send(0, new Action.ProcedureSummon(falcos.uid, List.of(tuner.uid, body.uid), Action.ANY_ZONE));
        k.option(0, 0);
        k.done();
        assertEquals(2000, k.atk(falcos));
        assertEquals(800, k.atk(other));
    }

    @Test
    void disigmaDetachesThenEquipsAnAttackPositionEffectMonster() {
        Bp01WireKit k = turn(1);
        CardInstance x = k.xyz("Vylon Disigma", 0, "Vylon Stigma", "Vylon Cube");
        CardInstance eff = k.mon("Sangan", 1), vanilla = k.mon("Beaver Warrior", 1), lying = k.mon("Man-Eater Bug", 1, DEF);
        k.sync();
        assertEquals(List.of(eff.uid), k.highlighted(0, x));
        k.act(0, x, eff);
        var p = k.question(0);
        k.pick(0, k.w.engine.state().card(p.activatable().getFirst().uid()));
        k.done();
        assertEquals(x.uid, k.now(eff).equippedToUid());
        assertFalse(k.offered(0, x));
    }

    @Test
    void polytopeTargetsEquippedVylonCards() {
        Bp01WireKit k = turn(1);
        CardInstance host = k.mon("Vylon Stigma", 0), poly = k.set("Vylon Polytope", 0);
        k.sync();
        assertFalse(k.offered(0, poly), "aucun Vylon équipé");
        CardInstance penta = union(k, "Vylon Pentachloro", host);
        assertEquals(List.of(penta.uid), k.highlighted(0, poly));
        k.act(0, poly, penta);
        k.done();
        assertEquals(DEF, k.now(penta).position());
        assertNull(k.now(penta).equippedToUid(), "redevenu monstre : plus équipé");
        CardInstance hole = k.hand("Mystical Space Typhoon", 0), trap = k.set("Raigeki Break", 0), fee = k.hand("Beaver Warrior", 0);
        k.sync();
        k.act(0, trap, host);                               // l'ancien porteur part : le monstre reste
        k.pick(0, fee);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(penta));
    }

    @Test
    void segmentSearchesAVylonSpellWhenSentFromTheField() {
        Bp01WireKit k = turn(1);
        CardInstance host = k.mon("Vylon Stigma", 0), seg = k.hand("Vylon Segment", 0), mst = k.hand("Mystical Space Typhoon", 0);
        CardInstance found = k.deck("Vylon Polytope", 0);
        k.sync();
        k.act(0, seg, host);
        k.done();
        k.act(0, mst, seg);
        k.trigger(0, seg);
        k.pick(0, found);
        k.done();
        assertEquals(ZoneType.HAND, k.zone(found));
    }

    @Test
    void aquamirrorIllusionPutsARitualOutUntilTheEndPhase() {
        Bp01WireKit k = turn(1);
        CardInstance trap = k.set("Aquamirror Illusion", 0);
        k.sync();
        assertFalse(k.offered(0, trap), "pas de Rituel en main");
        CardInstance lev = k.hand("Evigishki Levianima", 0);
        k.sync();
        k.act(0, trap);
        k.pick(0, lev);
        k.option(0, 0);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(lev));
        k.w.advanceTo(2, "MAIN1");
        assertEquals(ZoneType.HAND, k.zone(lev));
    }

    @Test
    void whirlwindNeedsAnEmptyFieldAndTwoGustosInGraveyard() {
        Bp01WireKit k = turn(1);
        CardInstance trap = k.set("Whirlwind of Gusto", 0), a = k.grave("Gusto Egul", 0);
        k.sync();
        assertFalse(k.offered(0, trap), "une seule cible");
        CardInstance b = k.grave("Gusto Falco", 0), pick = k.deck("Gusto Gulldo", 0);
        k.sync();
        k.act(0, trap, a, b);
        k.pick(0, pick);
        k.option(0, 0);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(pick));
        assertTrue(k.w.engine.state().player(0).graveyard().stream().noneMatch(c -> c.data.name().startsWith("Gusto")), "les 2 cibles sont retournées au Deck");
    }

    @Test
    void avancePutsAGishkiOnTop() {
        Bp01WireKit k = turn(1);
        CardInstance avance = k.mon("Gishki Avance", 0), ariel = k.deck("Gishki Ariel", 0);
        k.sync();
        k.act(0, avance);
        k.pick(0, ariel);
        k.done();
        assertEquals(ariel.uid, k.w.engine.state().player(0).deck().getFirst().uid);
        assertTrue(k.w.view[1].cards().stream().noneMatch(v -> v.uid() == ariel.uid && !v.hidden()));
        assertFalse(k.offered(0, avance));
    }

    @Test
    void griffinTriggersWhenDiscardedFromTheHand() {
        Bp01WireKit k = turn(1);
        CardInstance griffin = k.hand("Gusto Griffin", 0), card = k.hand("Raigeki Break", 0), egul = k.deck("Gusto Egul", 0);
        CardInstance foe = k.mon("Beaver Warrior", 1);
        k.sync();
        k.send(0, new Action.SetSpellTrap(card.uid));
        k.w.advanceTo(2, "MAIN1");
        k.send(1, new Action.NextPhase());
        k.send(1, new Action.Pass());
        k.act(0, card, foe);
        k.pick(0, griffin);
        k.trigger(0, griffin);
        k.pick(0, egul);
        k.option(0, 0);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(egul));
    }

    @Test
    void levianimaRevealsItsDrawAndPeeksWhenItIsAGishki() {
        Bp01WireKit k = turn(3);
        CardInstance lev = k.mon("Evigishki Levianima", 0), drawn = k.top("Gishki Ariel", 0), secret = k.hand("Pot of Greed", 1);
        k.sync();
        k.battle(3);
        k.attack(lev, null);
        var p = k.question(0);
        assertEquals(secret.uid, p.activatable().getFirst().uid());
        k.send(0, new Action.Select(List.of()));
        k.done();
        assertEquals(ZoneType.HAND, k.zone(drawn));
        assertFalse(k.w.seen(0, drawn.uid).hidden());
        assertTrue(k.w.seen(0, secret.uid).hidden());
    }

    @Test
    void photomirrorAsksForTheRitualAndPaysLp() {
        Bp01WireKit k = turn(1);
        CardInstance mirror = k.hand("Gishki Photomirror", 0);
        k.sync();
        assertFalse(k.offered(0, mirror), "aucun Rituel en main");
        CardInstance lev = k.hand("Evigishki Levianima", 0);
        k.sync();
        k.act(0, mirror);
        k.pick(0, lev);
        k.option(0, 0);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(lev));
        assertEquals(4000, k.lp(0));
    }

    @Test
    void dustStormStopsResponsesToAGustoAttack() {
        Bp01WireKit k = turn(3);
        CardInstance storm = k.set("Dust Storm of Gusto", 0), egul = k.mon("Gusto Falco", 0), force = k.set("Mirror Force", 1);
        k.sync();
        k.battle(3);
        k.act(0, storm);
        k.done();
        k.attack(egul, null);
        assertFalse(k.offered(1, force));
        k.done();
        assertEquals(7400, k.lp(1));
    }

    @Test
    void threeOfAKindNeedsThreeNamesakes() {
        Bp01WireKit k = turn(1);
        CardInstance trap = k.set("Three of a Kind", 0);
        k.mon("Beaver Warrior", 0);
        k.mon("Beaver Warrior", 0);
        CardInstance a = k.mon("Sangan", 1), b = k.set("Mirror Force", 1), c = k.set("Pot of Greed", 1);
        k.sync();
        assertFalse(k.offered(0, trap));
        k.mon("Beaver Warrior", 0);
        k.sync();
        k.act(0, trap, a, b, c);
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(c));
    }
}
