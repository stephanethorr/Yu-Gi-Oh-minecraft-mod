package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchCTest.attack;
import static org.junit.jupiter.api.Assertions.*;

/** DT06c, lot E : Vylon, Gishki et Gusto, joués comme un joueur. */
class Dt06cETest {
    private static RealDuel main() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        return d;
    }

    private static CardInstance now(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }
    private static ZoneType zone(RealDuel d, CardInstance c) { return now(d, c).zone(); }
    private static CardInstance extra(RealDuel d, String name) { return d.e.state().createCard(RealDuel.card(name), 0, ZoneType.EXTRA_DECK); }

    private static CardInstance union(RealDuel d, String name, CardInstance holder) {
        CardInstance u = d.monster(name, 0);
        d.activate(0, u, "union_equip", holder);
        d.settle();
        assertEquals(holder.uid, now(d, u).equippedToUid());
        return u;
    }

    @Test
    void pentachloroDestroysACardWhenTheHolderKillsAndProtectsIt() {
        RealDuel d = main();
        CardInstance stigma = d.monster("Vylon Stigma", 0);
        CardInstance penta = union(d, "Vylon Pentachloro", stigma);
        assertTrue(d.offer(0, penta, "union_unequip").isEmpty(), "une seule fois par tour");
        CardInstance foe = d.monster("Beaver Warrior", 1), trap = d.setCard("Mirror Force", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(stigma.uid, foe.uid));
        d.windowFor(1);
        d.ok(1, new Action.Pass());
        PgdBatchDTest.fire(d, penta, "shatter", trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        d.hand("Dark Hole", 0);
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, d.where(0, ZoneType.HAND, c -> c.data.name().equals("Dark Hole")).get(0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, stigma), "l'Union est détruite à sa place");
        assertEquals(ZoneType.GRAVEYARD, zone(d, penta));
    }

    @Test
    void pentachloroCanBeUnequippedTheNextTurn() {
        RealDuel d = main();
        CardInstance stigma = d.monster("Vylon Stigma", 0);
        CardInstance penta = union(d, "Vylon Pentachloro", stigma);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, penta, "union_unequip");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, penta));
    }

    @Test
    void tesseractRevivesALowVylonWhenTheHolderKills() {
        RealDuel d = main();
        CardInstance stigma = d.monster("Vylon Stigma", 0);
        CardInstance tess = union(d, "Vylon Tesseract", stigma);
        CardInstance dead = d.grave("Vylon Pentachloro", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(stigma.uid, foe.uid));
        PgdBatchDTest.fire(d, tess, "relink", dead);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
    }

    @Test
    void stigmaMovesEquipsBetweenAppropriateMonsters() {
        RealDuel d = main();
        CardInstance stigma = d.monster("Vylon Stigma", 0), other = d.monster("Vylon Tesseract", 0), beaver = d.monster("Beaver Warrior", 0);
        CardInstance seg = d.equip("Vylon Segment", 0, stigma);
        var offer = d.offer(0, stigma, "rewire").orElseThrow();
        assertFalse(d.submit(0, new Action.Activate(stigma.uid, "rewire", List.of(seg.uid, beaver.uid))).accepted(), "Beaver n'est pas un Vylon");
        assertTrue(offer.targetCandidates().contains(other.uid));
        d.activate(0, stigma, "rewire", seg, other);
        d.settle();
        assertEquals(other.uid, now(d, seg).equippedToUid());
        assertTrue(d.offer(0, stigma, "rewire").isEmpty(), "une fois par tour");
    }

    @Test
    void stigmaIsAQuickEffectAndMovesAUnion() {
        RealDuel d = main();
        CardInstance stigma = d.monster("Vylon Stigma", 0), other = d.monster("Vylon Stigma", 0);
        CardInstance penta = union(d, "Vylon Pentachloro", stigma);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(d.monster("Beaver Warrior", 1).uid, other.uid));
        d.untilOffered(0, stigma);
        d.activate(0, stigma, "rewire", penta, other);
        d.settle();
        assertEquals(other.uid, now(d, penta).equippedToUid());
    }

    @Test
    void visionIsAWholeWaterTributeAndSearchesByDiscarding() {
        RealDuel d = main();
        CardInstance vision = d.hand("Gishki Vision", 0), lev = d.deck("Evigishki Levianima", 0);
        d.activate(0, vision, "seek");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, vision));
        assertEquals(ZoneType.HAND, zone(d, lev));
        CardInstance v2 = d.hand("Gishki Vision", 0), mirror = d.hand("Gishki Aquamirror", 0);
        d.activate(0, mirror);
        d.choose(now(d, lev));
        d.choose(v2);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lev), "Vision seule suffit pour un Niveau 8 EAU");
        assertEquals(ZoneType.GRAVEYARD, zone(d, v2));
    }

    @Test
    void emiliaNegatesTrapsAndReturnsAtTheEndPhase() {
        RealDuel d = main();
        d.monster("Gishki Avance", 0);
        CardInstance emilia = d.hand("Gishki Emilia", 0);
        CardInstance force = d.setCard("Mirror Force", 1);
        d.ok(0, new Action.NormalSummon(emilia.uid, List.of(), Action.ANY_ZONE));
        d.settle();
        d.endTurn();
        assertEquals(ZoneType.HAND, zone(d, emilia), "elle revient en main");
        d.advanceTo(3, Phase.MAIN1);
        CardInstance e2 = d.hand("Gishki Emilia", 0);
        d.ok(0, new Action.NormalSummon(e2.uid, List.of(), Action.ANY_ZONE));
        d.settle();
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(e2.uid, Action.DeclareAttack.DIRECT));
        d.windowFor(1);
        d.activate(1, force);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, e2), "Mirror Force annulée");
    }

    @Test
    void emiliaAloneDoesNothingAndCannotBeSpecialSummoned() {
        RealDuel d = main();
        CardInstance emilia = d.grave("Gishki Emilia", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(a -> a.targetCandidates().contains(emilia.uid)).orElse(false));
        CardInstance e2 = d.hand("Gishki Emilia", 0);
        CardInstance force = d.setCard("Mirror Force", 1);
        d.ok(0, new Action.NormalSummon(e2.uid, List.of(), Action.ANY_ZONE));
        d.settle();
        d.toBattle(3);
        d.monster("Gishki Avance", 0);
        CardInstance e3 = d.monster("Beaver Warrior", 0);
        d.ok(0, new Action.DeclareAttack(e3.uid, Action.DeclareAttack.DIRECT));
        d.windowFor(1);
        d.activate(1, force);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, e3), "sans autre Gishki à l'Invocation, rien n'était annulé");
    }

    @Test
    void molluskSortsTheTopThreeWhenSentByAnEffectButNotByBattle() {
        RealDuel d = main();
        CardInstance mollusk = d.monster("Gishki Mollusk", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        var where = (PendingDecision.SelectCards) d.decision();
        assertEquals("ygocraft.select.top_or_bottom", where.promptKey());
        int size = d.e.state().player(0).deck().size();
        d.ok(0, new Action.Select(List.of(1)));
        var order = (PendingDecision.SelectCards) d.decision();
        assertEquals(3, order.min());
        List<Integer> three = List.copyOf(order.candidates());
        d.ok(0, new Action.Select(three));
        d.settle();
        assertEquals(size, d.e.state().player(0).deck().size());
        assertEquals("Beaver Warrior", d.e.state().player(0).deck().getLast().data.name());
        assertEquals(ZoneType.GRAVEYARD, zone(d, mollusk));
        d.advanceTo(2, Phase.MAIN1);
        CardInstance m2 = d.monster("Gishki Mollusk", 0, BattlePosition.FACE_UP_ATTACK);
        CardInstance big = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        attack(d, 1, big, m2);
        assertEquals(ZoneType.GRAVEYARD, zone(d, m2));
        assertFalse(d.decision() instanceof PendingDecision.SelectCards, "détruite au combat : rien");
    }

    @Test
    void falcoRecruitsFaceDownExceptByBattle() {
        RealDuel d = main();
        CardInstance falco = d.monster("Gusto Falco", 0), kamui = d.deck("Kamui, Hope of Gusto", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        PgdBatchDTest.fire(d, falco, "nest");
        d.passThenPick(kamui);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kamui));
        assertFalse(now(d, kamui).isFaceUp());

        RealDuel b = main();
        CardInstance f2 = b.monster("Gusto Falco", 0);
        b.deck("Kamui, Hope of Gusto", 0);
        CardInstance big = b.monster("Summoned Skull", 1);
        b.toBattle(2);
        b.ok(1, new Action.DeclareAttack(big.uid, f2.uid));
        PgdBatchDTest.neverOffered(b, f2, "nest");
    }

    @Test
    void kamuiFlipsATunerOut() {
        RealDuel d = main();
        CardInstance kamui = d.monster("Kamui, Hope of Gusto", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance falco = d.deck("Gusto Falco", 0);
        d.ok(0, new Action.FlipSummon(kamui.uid));
        d.choose(falco);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, falco));
    }

    @Test
    void gustkrakenShufflesAHandCardWhenRitualSummoned() {
        RealDuel d = main();
        CardInstance kraken = d.hand("Evigishki Gustkraken", 0), mirror = d.hand("Gishki Aquamirror", 0);
        CardInstance vision = d.monster("Gishki Vision", 0), beaver = d.monster("Beaver Warrior", 0);
        d.hand("Dark Hole", 1);
        int hand = d.handSize(1);
        d.activate(0, mirror);
        d.choose(kraken);
        d.choose(vision, beaver);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kraken));
        assertEquals(hand - 1, d.handSize(1));
    }

    @Test
    void falcosBoostsTheGustosOnTheField() {
        RealDuel d = main();
        CardInstance falcos = extra(d, "Daigusto Falcos");
        CardInstance tuner = d.monster("Gusto Falco", 0), griffin = d.monster("Gusto Griffin", 0), other = d.monster("Kamui, Hope of Gusto", 0);
        d.synchro(0, falcos, tuner, griffin);
        d.settle();
        assertEquals(2000, d.atk(falcos));
        assertEquals(800, d.atk(other));
    }

    @Test
    void disigmaEquipsAMonsterAndKillsThoseOfItsAttribute() {
        RealDuel d = main();
        CardInstance xyz = extra(d, "Vylon Disigma");
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0), c = d.monster("Beaver Warrior", 0);
        d.advanceTo(3, Phase.MAIN1);
        OrcsEKit.summonXyz(d, 0, xyz, a, b, c);
        d.settle();
        CardInstance water = d.monster("Gishki Avance", 1), water2 = d.monster("Gishki Mollusk", 1);
        d.activate(0, xyz, "absorb", water);
        d.settle();
        assertEquals(xyz.uid, now(d, water).equippedToUid());
        assertEquals(2, OrcsEKit.units(d, xyz));
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(xyz.uid, water2.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, water2));
        assertEquals(8000, d.lp(1), "détruit avant le calcul des dommages");
    }

    @Test
    void polytopeSummonsEquippedVylonsAndBanishesThemLater() {
        RealDuel d = main();
        CardInstance stigma = d.monster("Vylon Stigma", 0);
        CardInstance penta = union(d, "Vylon Pentachloro", stigma);
        CardInstance poly = d.hand("Vylon Polytope", 0);
        d.activate(0, poly, penta);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, penta));
        assertFalse(now(d, penta).position().isAttack());
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, penta));
        assertFalse(d.canUse(0, d.hand("Vylon Polytope", 0)), "plus de cible");
    }

    @Test
    void segmentProtectsFromOpponentTrapsAndSearchesWhenSent() {
        RealDuel d = main();
        CardInstance stigma = d.monster("Vylon Stigma", 0), other = d.monster("Vylon Tesseract", 0);
        CardInstance seg = d.equip("Vylon Segment", 0, stigma);
        CardInstance poly = d.deck("Vylon Polytope", 0);
        CardInstance evac = d.setCard("Compulsory Evacuation Device", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(other.uid, Action.DeclareAttack.DIRECT));
        d.windowFor(1);
        var targets = d.offer(1, evac).orElseThrow().targetCandidates();
        assertFalse(targets.contains(stigma.uid));
        assertTrue(targets.contains(other.uid));
        d.settle();
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), seg);
        d.passAll();
        PgdBatchDTest.fire(d, seg, "thread");
        d.passThenPick(poly);
        assertEquals(ZoneType.HAND, zone(d, poly));
    }

    @Test
    void illusionSummonsARitualThatCannotAttackAndReturns() {
        RealDuel d = main();
        CardInstance trap = d.setCard("Aquamirror Illusion", 0), kraken = d.hand("Evigishki Gustkraken", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, trap);
        d.choose(kraken);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kraken));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(kraken.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.endTurn();
        assertEquals(ZoneType.HAND, zone(d, kraken));
    }

    @Test
    void whirlwindRecyclesTwoGustoAndRecruits() {
        RealDuel d = main();
        CardInstance trap = d.setCard("Whirlwind of Gusto", 0);
        CardInstance a = d.grave("Gusto Falco", 0), b = d.grave("Gusto Gulldo", 0), griffin = d.deck("Gusto Griffin", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, trap, a, b);
        d.choose(griffin);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, griffin));
        assertNull(d.onField(0, "Gusto Falco"));
        assertEquals(1, d.graveSize(0), "seul le Piège reste");
        d.monster("Beaver Warrior", 0);
        CardInstance t2 = d.setCard("Whirlwind of Gusto", 0);
        d.grave("Gusto Falco", 0);
        d.grave("Gusto Gulldo", 0);
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.canUse(0, t2), "avec un monstre : impossible");
    }

    @Test
    void emiliaStopsNegatingTrapsAtTheEndPhase() {
        RealDuel d = main();
        CardInstance avance = d.monster("Gishki Avance", 0);
        CardInstance emilia = d.hand("Gishki Emilia", 0);
        CardInstance brk = d.setCard("Raigeki Break", 1), fee = d.hand("Beaver Warrior", 1);
        d.ok(0, new Action.NormalSummon(emilia.uid, List.of(), Action.ANY_ZONE));
        d.settle();
        d.advanceTo(d.e.state().turnNumber(), Phase.END);
        d.windowFor(1);
        d.activate(1, brk, avance);
        d.passThenPick(fee);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, avance), "les Pièges fonctionnent de nouveau à l'End Phase");
    }

}
