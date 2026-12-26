package com.ygocraft.core;

import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.ygocraft.core.Bp01WireKit.turn;
import static org.junit.jupiter.api.Assertions.*;

/** Lot G joué par le protocole : Atlanteans, Thunder, Ninja, Xyz et cartes diverses. */
class Bp01WireGTest {
    private static void detach(Bp01WireKit k, int n) {
        var p = k.question(0);
        CardInstance[] units = p.activatable().stream().limit(n).map(a -> k.w.engine.state().card(a.uid())).toArray(CardInstance[]::new);
        k.pick(0, units);
    }

    private static void positions(Bp01WireKit k, int p) {
        while (k.pass().kind() == PromptKind.SELECT && k.w.prompt[p].activatable().getFirst().effectKey().startsWith("opt:")) k.option(p, 0);
    }

    @Test
    void shienRaisesAWeakSixSamurai() {
        Bp01WireKit k = turn(1);
        CardInstance shien = k.xyz("Shadow of the Six Samurai - Shien", 0, "The Six Samurai - Irou", "The Six Samurai - Zanji"),
                weak = k.mon("The Six Samurai - Nisashi", 0), strong = k.mon("Legendary Six Samurai - Kizan", 0);
        k.mon("Beaver Warrior", 0);
        k.sync();
        assertTrue(k.highlighted(0, shien).contains(weak.uid));
        assertFalse(k.highlighted(0, shien).contains(shien.uid));
        k.act(0, shien, weak);
        detach(k, 1);
        k.done();
        assertEquals(2000, k.atk(weak));
    }

    @Test
    void attackSquadGainsAtkNextToAFish() {
        Bp01WireKit k = turn(1);
        CardInstance squad = k.mon("Atlantean Attack Squad", 0);
        k.sync();
        assertEquals(1400, k.atk(squad));
        k.mon("7 Colored Fish", 0);
        k.sync();
        assertEquals(2200, k.atk(squad));
        assertFalse(k.offered(0, squad), "effet continu : pas de bouton");
    }

    @Test
    void blueDragonNinjaCanBeRetriedAfterAWrongPair() {
        Bp01WireKit k = turn(1);
        CardInstance dragon = k.mon("Blue Dragon Ninja", 0), foe = k.mon("Sangan", 1);
        CardInstance ninja = k.hand("Crimson Ninja", 0), other = k.hand("Crimson Ninja", 0);
        k.sync();
        assertFalse(k.offered(0, dragon), "pas de carte Ninjitsu Art");
        CardInstance art = k.hand("Ninjitsu Art of Shadow Sealing", 0);
        k.sync();
        k.act(0, dragon, foe);
        var p = k.question(0);
        k.w.receive(k.w.session.handle(k.w.seats[0], new com.ygocraft.core.protocol.Message.DuelActionMsg("wire", p.seq(),
                new Action.Select(List.of(ninja.uid, other.uid))), 99).stream().filter(o ->
                !(o.message() instanceof com.ygocraft.core.protocol.Message.ActionRejected)).toList());
        assertTrue(k.w.prompt[0].seq() > p.seq(), "le client reçoit une nouvelle invite (pas de blocage)");
        assertEquals(PromptKind.OPEN, k.w.prompt[0].kind(), "activation annulée, rien payé");
        k.act(0, dragon, foe);
        k.pick(0, ninja, art);
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(art));
        assertFalse(k.w.engine.canAttack(1, foe.uid, -1));
        assertFalse(k.offered(0, dragon), "une fois par tour");
    }

    @Test
    void shadowSealingBanishesAndReturnsToTheSameZone() {
        Bp01WireKit k = turn(1);
        CardInstance trap = k.set("Ninjitsu Art of Shadow Sealing", 0), foe = k.mon("Beaver Warrior", 1), mst = k.hand("Mystical Space Typhoon", 1);
        k.sync();
        assertFalse(k.offered(0, trap), "aucun Ninja à Sacrifier");
        CardInstance ninja = k.mon("Crimson Ninja", 0);
        k.sync();
        int zone = foe.sequence();
        k.act(0, trap, foe);
        k.pick(0, ninja);
        k.done();
        assertEquals(ZoneType.BANISHED, k.zone(foe));
        k.send(0, new Action.NextPhase());
        k.w.advanceTo(2, "MAIN1");
        k.act(1, mst, trap);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(foe));
        assertEquals(zone, k.now(foe).sequence());
    }

    private static void hunder(String mine, String partner) {
        Bp01WireKit k = turn(1);
        CardInstance card = k.mon(mine, 0), same = k.hand(mine, 0);
        k.sync();
        assertFalse(k.offered(0, card), "pas son homonyme");
        CardInstance mate = k.hand(partner, 0);
        k.sync();
        k.act(0, card);
        if (k.pass().kind() == PromptKind.SELECT) k.pick(0, mate);
        if (k.pass().kind() == PromptKind.SELECT) k.option(0, 0);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(mate));
        assertEquals(ZoneType.HAND, k.zone(same));
    }

    @Test
    void pahunderChains() { hunder("Pahunder", "Mahunder"); }

    @Test
    void mahunderChains() { hunder("Mahunder", "Pahunder"); }

    @Test
    void sishunderBanishesFromTheGraveyardAndGetsItBack() {
        Bp01WireKit k = turn(1);
        CardInstance s = k.hand("Sishunder", 0), dead = k.grave("Pahunder", 0), bad = k.grave("Sishunder", 0);
        k.sync();
        k.normal(s);
        assertEquals(PromptKind.TRIGGER, k.w.prompt[0].kind());
        assertEquals(List.of(dead.uid), k.highlighted(0, s));
        k.act(0, s, dead);
        k.done();
        assertEquals(ZoneType.BANISHED, k.zone(dead));
        k.w.advanceTo(2, "MAIN1");
        assertEquals(ZoneType.HAND, k.zone(dead));
    }

    @Test
    void thunderSparkHasTwoDistinctButtons() {
        Bp01WireKit k = turn(1);
        CardInstance n = k.xyz("Number 91: Thunder Spark Dragon", 0, "Mahunder", "Pahunder", "Sishunder", "Mahunder", "Pahunder");
        CardInstance foe = k.mon("Beaver Warrior", 1), st = k.set("Mirror Force", 1);
        k.sync();
        Set<String> keys = k.w.prompt[0].activatable().stream().filter(a -> a.uid() == n.uid).map(a -> a.effectKey())
                .collect(java.util.stream.Collectors.toSet());
        assertEquals(Set.of("nova#monsters", "nova#cards"), keys);
        k.act(0, n, "nova#cards");
        detach(k, 5);
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(st));
        assertEquals(ZoneType.GRAVEYARD, k.zone(foe));
        assertFalse(k.offered(0, n));
    }

    @Test
    void poseidraRisesFromHandAndFromGraveyard() {
        for (boolean fromGrave : new boolean[]{false, true}) {
            Bp01WireKit k = turn(1);
            CardInstance p = fromGrave ? k.grave("Poseidra, the Atlantean Dragon", 0) : k.hand("Poseidra, the Atlantean Dragon", 0);
            CardInstance a = k.mon("Atlantean Attack Squad", 0), b = k.mon("Atlantean Attack Squad", 0), st = k.set("Mirror Force", 1);
            k.sync();
            assertFalse(k.offered(0, p), "deux monstres seulement");
            CardInstance c = k.mon("Atlantean Heavy Infantry", 0);
            k.sync();
            k.act(0, p);
            k.pick(0, a, b, c);
            while (k.pass().kind() == PromptKind.SELECT) {
                if (k.w.prompt[0].activatable().getFirst().effectKey().startsWith("opt:")) k.option(0, 0);
                else break;
            }
            k.done();
            assertEquals(ZoneType.MONSTER_ZONE, k.zone(p));
            assertEquals(ZoneType.HAND, k.zone(st));
            assertTrue(k.w.seen(0, st.uid).hidden(), "revenue dans la main adverse");
        }
    }

    @Test
    void dragoonsAttacksDirectlyAndSearchesWhenPaidToWater() {
        Bp01WireKit k = turn(3);
        CardInstance dr = k.mon("Atlantean Dragoons", 0), small = k.mon("Atlantean Marksman", 0), foe = k.mon("Beaver Warrior", 1);
        k.sync();
        k.battle(3);
        assertTrue(k.w.view[0].markersOf(small.uid).stream().anyMatch(m -> m.key().equals("direct_attack")), "attaque directe signalée");
        k.attack(small, null);
        k.done();
        assertEquals(6600, k.lp(1));
    }

    @Test
    void marksmanSummonsAfterDamage() {
        Bp01WireKit k = turn(3);
        CardInstance m = k.mon("Atlantean Marksman", 0), found = k.deck("Atlantean Dragoons", 0), other = k.deck("Atlantean Marksman", 0);
        k.sync();
        k.battle(3);
        k.attack(m, null);
        k.trigger(0, m);
        assertTrue(k.question(0).activatable().stream().noneMatch(a -> a.uid() == other.uid));
        k.pick(0, found);
        positions(k, 0);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(found));
    }

    @Test
    void heavyInfantryAllowsOnlyAnExtraSeaSerpentSummon() {
        Bp01WireKit k = turn(1);
        CardInstance inf = k.hand("Atlantean Heavy Infantry", 0), dr = k.hand("Atlantean Dragoons", 0), beaver = k.hand("Beaver Warrior", 0);
        k.sync();
        k.normal(inf);
        k.done();
        assertFalse(k.w.engine.canNormalSummon(0, k.now(beaver), List.of(), false));
        k.normal(dr);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(dr));
    }

    @Test
    void callOfTheAtlanteansNeedsThreeSmallSerpents() {
        Bp01WireKit k = turn(1);
        CardInstance call = k.hand("Call of the Atlanteans", 0), a = k.grave("Atlantean Marksman", 0), b = k.grave("Atlantean Heavy Infantry", 0);
        k.sync();
        assertFalse(k.offered(0, call));
        CardInstance c = k.grave("Atlantean Marksman", 0);
        k.sync();
        k.act(0, call, a, b, c);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(c));
    }

    @Test
    void digvorzhakDestroysAsManyAsMonstersMilled() {
        Bp01WireKit k = turn(1);
        CardInstance x = k.xyz("Digvorzhak, King of Heavy Industry", 0, "Giga Gagagigo", "Giga Gagagigo", "Giga Gagagigo");
        CardInstance foe = k.mon("Sangan", 1), st = k.set("Mirror Force", 1);
        k.top("Beaver Warrior", 1);
        k.sync();
        k.act(0, x);
        detach(k, 1);
        var p = k.question(0);
        assertTrue(p.activatable().stream().anyMatch(a -> a.uid() == st.uid && a.effectKey().equals("0")), "carte Posée : anonyme au choix");
        k.pick(0, foe, st);
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(st));
    }

    @Test
    void goblinMaraudingSquadSilencesResponses() {
        Bp01WireKit k = turn(3);
        CardInstance squad = k.mon("Goblin Marauding Squad", 0), trap = k.set("Mirror Force", 1);
        k.sync();
        k.battle(3);
        k.attack(squad, null);
        assertFalse(k.offered(1, trap));
        k.done();
        assertEquals(6100, k.lp(1));
    }

    @Test
    void emeralOffersBothEffectsAndAsksDetachThenTargets() {
        Bp01WireKit k = turn(1);
        CardInstance x = k.xyz("Daigusto Emeral", 0, "Mad Dog of Darkness", "Soul Tiger");
        CardInstance a = k.grave("Beaver Warrior", 0), b = k.grave("Sangan", 0), c = k.grave("Sangan", 0);
        k.sync();
        Set<String> keys = k.w.prompt[0].activatable().stream().filter(e -> e.uid() == x.uid).map(e -> e.effectKey())
                .collect(java.util.stream.Collectors.toSet());
        assertEquals(Set.of("gust#draw", "gust#revive"), keys);
        k.act(0, x, "gust#draw");
        detach(k, 1);
        k.pick(0, a, b, c);
        int hand = k.w.engine.state().player(0).hand().size();
        k.done();
        assertEquals(hand + 1, k.w.engine.state().player(0).hand().size());
        assertFalse(k.offered(0, x));
    }

    @Test
    void whereArfThouSearchesAndPunishesIfNotSummoned() {
        Bp01WireKit k = turn(1);
        CardInstance spell = k.hand("Where Arf Thou?", 0);
        k.sync();
        assertFalse(k.offered(0, spell), "pas de Niveau 1 face recto");
        k.mon("Little Trooper", 0);
        CardInstance found = k.deck("Little Trooper", 0);
        k.sync();
        k.act(0, spell);
        k.pick(0, found);
        k.done();
        assertEquals(ZoneType.HAND, k.zone(found));
        k.w.advanceTo(2, "MAIN1");
        assertEquals(6000, k.lp(0));
    }

    @Test
    void phoenixGivesAWindMonsterTwoAttacks() {
        Bp01WireKit k = turn(1);
        CardInstance x = k.xyz("Daigusto Phoenix", 0, "Gusto Squirro", "Gusto Falco"), wind = k.mon("Gusto Griffin", 0);
        k.mon("Beaver Warrior", 0);
        k.sync();
        assertEquals(Set.of(x.uid, wind.uid), Set.copyOf(k.highlighted(0, x)));
        k.act(0, x, wind);
        detach(k, 1);
        k.done();
        assertFalse(k.offered(0, x));
    }

    @Test
    void littleTrooperRecruitsWhenDestroyedByBattle() {
        Bp01WireKit k = turn(2);
        CardInstance t = k.mon("Little Trooper", 0), foe = k.mon("Summoned Skull", 1), next = k.deck("Little Trooper", 0);
        k.sync();
        k.battle(2);
        k.attack(foe, t);
        k.trigger(0, t);
        k.pick(0, next);
        k.done();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, k.now(next).position());
        assertTrue(k.w.seen(1, next.uid).hidden());
    }

    @Test
    void soulDrainCostsLpAndShutsGraveyardEffects() {
        Bp01WireKit k = turn(1);
        CardInstance drain = k.set("Soul Drain", 1), general = k.grave("Infernity General", 0);
        k.grave("Infernity Beetle", 0);
        k.grave("Infernity Necromancer", 0);
        k.sync();
        assertTrue(k.offered(0, general));
        k.send(0, new Action.NextPhase());
        k.w.advanceTo(2, "MAIN1");
        k.act(1, drain);
        k.done();
        assertEquals(7000, k.lp(1));
        k.send(1, new Action.NextPhase());
        k.w.advanceTo(3, "MAIN1");
        k.w.engine.state().player(0).hand().forEach(c -> k.w.engine.state().moveCard(c, ZoneType.BANISHED, 0, -1));
        k.sync();
        assertFalse(k.offered(0, general));
    }

    @Test
    void atlanteansPaidForPoseidraTriggerTheirSendEffects() {
        Bp01WireKit k = turn(1);
        CardInstance p = k.hand("Poseidra, the Atlantean Dragon", 0);
        CardInstance dr = k.mon("Atlantean Attack Squad", 0), mk = k.mon("Atlantean Marksman", 0), inf = k.mon("Atlantean Heavy Infantry", 0);
        CardInstance face = k.mon("Sangan", 1), hidden = k.set("Mirror Force", 1), found = k.deck("Atlantean Marksman", 0);
        k.sync();
        k.act(0, p);
        k.pick(0, dr, mk, inf);
        Set<Integer> used = new java.util.HashSet<>();
        for (int i = 0; i < 40 && k.w.prompt[k.w.acting()].kind() != PromptKind.OPEN; i++) {
            int seat = k.w.acting();
            var q = k.w.prompt[seat];
            if (q.kind() == PromptKind.TRIGGER) {
                var t = q.activatable().getFirst();
                used.add(t.uid());
                if (t.uid() == mk.uid) assertEquals(List.of(hidden.uid), t.targetCandidates(), "carte Posée seulement");
                if (t.uid() == inf.uid) assertTrue(t.targetCandidates().contains(face.uid) && !t.targetCandidates().contains(hidden.uid));
                k.send(seat, new Action.Activate(t.uid(), t.effectKey(), t.targetCandidates().subList(0, t.minTargets())));
            } else if (q.kind() == PromptKind.RESPOND) k.send(seat, new Action.Pass());
            else if (q.activatable().getFirst().effectKey().startsWith("opt:")) k.option(seat, 0);
            else k.pick(seat, k.w.engine.state().card(q.activatable().getFirst().uid()));
        }
        assertTrue(used.containsAll(Set.of(mk.uid, inf.uid)) && !used.contains(dr.uid), used.toString());
        assertEquals(ZoneType.GRAVEYARD, k.zone(hidden));
        assertEquals(ZoneType.GRAVEYARD, k.zone(face));
    }
}
