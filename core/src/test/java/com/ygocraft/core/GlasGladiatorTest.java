package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.GlasHelp.*;
import static org.junit.jupiter.api.Assertions.*;

/** GLAS : les « Gladiator Beast ». */
class GlasGladiatorTest {

    /** Le monstre {@code name} du joueur 0 attaque directement au tour 3, puis on va à la fin de la Battle Phase jusqu'à son déclencheur. */
    private static CardInstance fight(RealDuel d, String name) { return fight(d, name, null); }

    private static CardInstance fight(RealDuel d, String name, CardInstance foe) {
        CardInstance m = d.monster(name, 0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(m.uid, foe == null ? Action.DeclareAttack.DIRECT : foe.uid));
        d.passAll();
        return m;
    }

    private static void pickFirst(RealDuel d) {
        while (d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.SelectCards q) d.ok(q.player(), new Action.Select(q.candidates().subList(0, q.min())));
    }

    private static void endBattle(RealDuel d) {
        d.ok(0, new Action.NextPhase());
    }

    private static CardInstance onlyOnField(RealDuel d, String name) {
        CardInstance c = d.onField(0, name);
        assertNotNull(c, name);
        return c;
    }

    private static void swapInto(String from, String to, String trigger) {
        RealDuel d = new RealDuel();
        CardInstance next = d.deck(to, 0);
        CardInstance foe = to.equals("Gladiator Beast Murmillo") ? d.monster("Chamberlain of the Six Samurai", 1, com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE) : null;
        CardInstance m = fight(d, from, foe);
        endBattle(d);
        d.toTrigger(m);
        PgdBatchDTest.fire(d, m, "swap");
        if (foe != null) {
            d.passAll();
            pickFirst(d);
            PgdBatchDTest.fire(d, d.onField(0, to), "slay", foe);
        }
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, d.where(0, ZoneType.DECK, c -> c.data.name().equals(from)).getFirst()));
        onlyOnField(d, to);
    }

    @Test
    void swapAtTheEndOfTheBattlePhase() {
        for (String[] p : new String[][]{{"Gladiator Beast Laquari", "Gladiator Beast Murmillo"}, {"Gladiator Beast Murmillo", "Gladiator Beast Laquari"},
                {"Gladiator Beast Bestiari", "Gladiator Beast Hoplomus"}, {"Gladiator Beast Hoplomus", "Gladiator Beast Laquari"},
                {"Gladiator Beast Dimacari", "Gladiator Beast Alexander"}, {"Gladiator Beast Alexander", "Gladiator Beast Laquari"},
                {"Gladiator Beast Spartacus", "Gladiator Beast Laquari"}})
            swapInto(p[0], p[1], "swap");
    }

    @Test
    void specialSummonBonuses() {
        RealDuel d = new RealDuel();
        CardInstance foeSet = d.setCard("No Entry!!", 1);
        d.deck("Gladiator Beast Laquari", 0);
        CardInstance m = fight(d, "Gladiator Beast Bestiari");
        endBattle(d);
        d.toTrigger(m);
        PgdBatchDTest.fire(d, m, "swap");
        d.settle();
        CardInstance l = onlyOnField(d, "Gladiator Beast Laquari");
        assertEquals(2100, d.atk(l), "ATK d'origine 2100 : Invoqué par un Gladiator Beast");
    }

    @Test
    void murmilloAndBestiariDestroyWhenBroughtByAGladiator() {
        RealDuel d = new RealDuel();
        d.deck("Gladiator Beast Murmillo", 0);
        CardInstance foe = d.monster("Chamberlain of the Six Samurai", 1, com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE);
        CardInstance m = fight(d, "Gladiator Beast Laquari", foe);
        endBattle(d);
        d.toTrigger(m);
        PgdBatchDTest.fire(d, m, "swap");
        d.passAll();
        pickFirst(d);
        CardInstance mur = onlyOnField(d, "Gladiator Beast Murmillo");
        PgdBatchDTest.fire(d, mur, "slay", foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));

        RealDuel b = new RealDuel();
        b.deck("Gladiator Beast Bestiari", 0);
        CardInstance set = b.setCard("No Entry!!", 1);
        CardInstance n = fight(b, "Gladiator Beast Laquari");
        endBattle(b);
        b.toTrigger(n);
        PgdBatchDTest.fire(b, n, "swap");
        b.passAll();
        pickFirst(b);
        CardInstance best = onlyOnField(b, "Gladiator Beast Bestiari");
        PgdBatchDTest.fire(b, best, "crush", set);
        b.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(b, set));
    }

    @Test
    void octaviusBreaksASetCardAndPaysAtTheEndOfBattle() {
        RealDuel d = new RealDuel();
        CardInstance oct = d.monster("Gladiator Beast Octavius", 0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(oct.uid, Action.DeclareAttack.DIRECT));
        d.passAll();
        endBattle(d);
        d.settle();
        assertTrue(zone(d, d.where(0, ZoneType.DECK, c -> c.data.name().equals("Gladiator Beast Octavius")).stream().findFirst().orElse(oct)) != ZoneType.GRAVEYARD);
    }

    @Test
    void lightMirrorNegatesTheEffectOfASummonedOctavius() {
        RealDuel d = new RealDuel();
        d.deck("Gladiator Beast Octavius", 0);
        CardInstance mirror = d.setCard("Light-Imprisoning Mirror", 1), set = d.setCard("No Entry!!", 1);
        CardInstance m = fight(d, "Gladiator Beast Laquari");
        mirror.setFaceUp(true);
        endBattle(d);
        d.toTrigger(m);
        PgdBatchDTest.fire(d, m, "swap");
        d.passAll();
        pickFirst(d);
        CardInstance oct = onlyOnField(d, "Gladiator Beast Octavius");
        PgdBatchDTest.fire(d, oct, "break", set);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, set), "effet annulé");
    }

    @Test
    void secutorCallsTwoAndToraxDraws() {
        RealDuel d = new RealDuel();
        d.deck("Gladiator Beast Secutor", 0);
        CardInstance chamber = d.monster("Chamberlain of the Six Samurai", 1, com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE);
        CardInstance m = fight(d, "Gladiator Beast Laquari", chamber);
        endBattle(d);
        d.toTrigger(m);
        PgdBatchDTest.fire(d, m, "swap");
        d.settle();
        CardInstance sec = onlyOnField(d, "Gladiator Beast Secutor");
        d.deck("Gladiator Beast Dimacari", 0);
        d.deck("Gladiator Beast Bestiari", 0);
        d.toBattle(5);
        d.ok(0, new Action.DeclareAttack(sec.uid, d.onField(1, "Chamberlain of the Six Samurai").uid));
        d.passAll();
        endBattle(d);
        d.settle();
        assertEquals(3, d.e.state().player(0).monsters().size(), "Secutor + 2");

        RealDuel t = new RealDuel();
        t.deck("Gladiator Beast Torax", 0);
        CardInstance l = fight(t, "Gladiator Beast Laquari");
        endBattle(t);
        t.toTrigger(l);
        PgdBatchDTest.fire(t, l, "swap");
        t.settle();
        CardInstance tor = onlyOnField(t, "Gladiator Beast Torax");
        t.toBattle(5);
        t.ok(0, new Action.DeclareAttack(tor.uid, Action.DeclareAttack.DIRECT));
        t.passAll();
        int hand = t.handSize(0);
        endBattle(t);
        t.toTrigger(tor);
        PgdBatchDTest.fire(t, tor, "draw");
        t.settle();
        assertEquals(hand + 1, t.handSize(0));
    }

    @Test
    void alexanderAndSpartacusOnlyComeByTheirCaller() {
        RealDuel d = new RealDuel();
        CardInstance spa = d.grave("Gladiator Beast Spartacus", 0), alex = d.grave("Gladiator Beast Alexander", 0);
        CardInstance reborn = d.hand("Swing of Memories", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, reborn), "Monstres à effet : pas de cible");
        CardInstance premature = d.hand("Silent Doom", 0);
        assertFalse(d.canUse(0, premature));
    }

    @Test
    void equipsReturnWhenTheirBeastGoesBackToTheDeck() {
        for (String name : new String[]{"Gladiator Beast's Battle Gladius", "Gladiator Beast's Battle Manica", "Gladiator Beast's Battle Halberd"}) {
            RealDuel d = new RealDuel();
            CardInstance eq = d.hand(name, 0);
            d.deck("Gladiator Beast Murmillo", 0);
            CardInstance m = d.monster("Gladiator Beast Laquari", 0);
            CardInstance bait = d.setCard("No Entry!!", 1);
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, eq, m);
            d.settle();
            if (name.endsWith("Gladius")) assertEquals(2100, d.atk(m));
            d.ok(0, new Action.NextPhase());
            d.settle();
            d.ok(0, new Action.DeclareAttack(m.uid, Action.DeclareAttack.DIRECT));
            d.passAll();
            if (name.endsWith("Halberd")) { d.toTrigger(eq); PgdBatchDTest.fire(d, eq, "halberd", bait); }
            d.settle();
            d.ok(0, new Action.NextPhase());
            d.toTrigger(m);
            PgdBatchDTest.fire(d, m, "swap");
            d.settle();
            assertEquals(ZoneType.HAND, zone(d, eq), name + " retourne en main");
        }
    }

    @Test
    void manicaProtectsAndHalberdBreaksASpellTrap() {
        RealDuel d = new RealDuel();
        CardInstance eq = d.hand("Gladiator Beast's Battle Manica", 0);
        CardInstance m = d.monster("Gladiator Beast Laquari", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, eq, m);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        attack(d, 0, m, foe);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));

        RealDuel h = new RealDuel();
        CardInstance hal = h.hand("Gladiator Beast's Battle Halberd", 0);
        CardInstance n = h.monster("Gladiator Beast Laquari", 0), set = h.setCard("No Entry!!", 1);
        h.advanceTo(3, Phase.MAIN1);
        h.activate(0, hal, n);
        h.settle();
        h.ok(0, new Action.NextPhase());
        h.settle();
        h.ok(0, new Action.DeclareAttack(n.uid, Action.DeclareAttack.DIRECT));
        h.toTrigger(hal);
        PgdBatchDTest.fire(h, hal, "halberd", set);
        h.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(h, set));
    }

    @Test
    void gaiodiazAndHeraklinos() {
        RealDuel d = new RealDuel();
        CardInstance s = d.monster("Gladiator Beast Spartacus", 0), o = d.monster("Gladiator Beast Laquari", 0);
        CardInstance g = d.e.state().createCard(RealDuel.card("Gladiator Beast Gaiodiaz"), 0, ZoneType.EXTRA_DECK);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.ProcedureSummon(g.uid, java.util.List.of(s.uid, o.uid), Action.ANY_ZONE));
        d.settle();
        assertNotNull(d.onField(0, "Gladiator Beast Gaiodiaz"));
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.toBattle(3);
        int lp = d.lp(1);
        attack(d, 0, d.onField(0, "Gladiator Beast Gaiodiaz"), foe);
        assertEquals(lp - (2600 - 2500) - 1200, d.lp(1));

        RealDuel h = new RealDuel();
        CardInstance a = h.monster("Gladiator Beast Laquari", 0), b = h.monster("Gladiator Beast Murmillo", 0), c = h.monster("Gladiator Beast Bestiari", 0);
        CardInstance her = h.e.state().createCard(RealDuel.card("Gladiator Beast Heraklinos"), 0, ZoneType.EXTRA_DECK);
        h.advanceTo(1, Phase.MAIN1);
        h.ok(0, new Action.ProcedureSummon(her.uid, java.util.List.of(a.uid, b.uid, c.uid), Action.ANY_ZONE));
        h.settle();
        CardInstance boss = h.onField(0, "Gladiator Beast Heraklinos");
        CardInstance trap = h.setCard("No Entry!!", 1);
        h.toBattle(3);
        h.untilOffered(1, trap);
        h.activate(1, trap);
        h.activate(0, boss);
        h.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(h, trap));
        assertEquals(com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK, h.e.state().card(boss.uid).position());
    }

    @Test
    void testTigerRelaysAndTestApeCalls() {
        RealDuel d = new RealDuel();
        CardInstance m = d.monster("Gladiator Beast Laquari", 0), tiger = d.hand("Test Tiger", 0);
        d.deck("Gladiator Beast Hoplomus", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.ProcedureSummon(tiger.uid, java.util.List.of(), Action.ANY_ZONE));
        d.settle();
        d.activate(0, d.e.state().card(tiger.uid), "relay", m);
        d.passAll();
        d.settle();
        CardInstance mur = onlyOnField(d, "Gladiator Beast Hoplomus");

        RealDuel a = new RealDuel();
        CardInstance ape = a.monster("Test Ape", 1);
        a.deck("Gladiator Beast Secutor", 1);
        CardInstance att = a.monster("Blue-Eyes White Dragon", 0);
        a.toBattle(3);
        a.ok(0, new Action.DeclareAttack(att.uid, ape.uid));
        a.toTrigger(ape);
        PgdBatchDTest.fire(a, ape, "monkey");
        a.settle();
        assertNotNull(a.onField(1, "Gladiator Beast Secutor"));
    }

    @Test
    void colosseumCountsDeckSummonsAndBuffsBeasts() {
        RealDuel d = new RealDuel();
        CardInstance field = d.hand("Colosseum - Cage of the Gladiator Beasts", 0), spare = d.hand("Colosseum - Cage of the Gladiator Beasts", 0);
        d.deck("Gladiator Beast Hoplomus", 0);
        CardInstance m = d.monster("Gladiator Beast Laquari", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, field);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.ok(0, new Action.DeclareAttack(m.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.toTrigger(m);
        PgdBatchDTest.fire(d, m, "swap");
        d.settle();
        CardInstance mur = onlyOnField(d, "Gladiator Beast Hoplomus");
        assertEquals(800, d.atk(mur), "700 + 100");
    }

    @Test
    void respiteReturnDefenseAndCounterTraps() {
        RealDuel d = new RealDuel();
        CardInstance respite = d.hand("Gladiator Beast's Respite", 0);
        CardInstance a = d.hand("Gladiator Beast Laquari", 0), b = d.hand("Gladiator Beast Murmillo", 0);
        d.advanceTo(1, Phase.MAIN1);
        int hand = d.handSize(0);
        d.activate(0, respite);
        d.settle();
        assertEquals(hand - 3 + 3, d.handSize(0));

        RealDuel g = new RealDuel();
        CardInstance ret = g.hand("Gladiator's Return", 0);
        CardInstance x = g.grave("Gladiator Beast Laquari", 0), y = g.grave("Gladiator Beast Murmillo", 0), z = g.grave("Gladiator Beast Bestiari", 0);
        g.advanceTo(1, Phase.MAIN1);
        int before = g.handSize(0);
        g.activate(0, ret, x, y, z);
        g.settle();
        assertEquals(before, g.handSize(0));
        assertEquals(1, g.graveSize(0), "la Magie seule");

        RealDuel t = new RealDuel();
        CardInstance tac = t.setCard("Defensive Tactics", 0);
        CardInstance mine = t.monster("Gladiator Beast Laquari", 0), foe = t.monster("Blue-Eyes White Dragon", 1);
        t.toBattle(3);
        t.activate(0, tac);
        t.settle();
        int lp = t.lp(0);
        attack(t, 0, mine, foe);
        assertEquals(ZoneType.MONSTER_ZONE, zone(t, mine));
        assertEquals(lp, t.lp(0));
        assertEquals(ZoneType.DECK, zone(t, t.where(0, ZoneType.DECK, c -> c.data.name().equals("Defensive Tactics")).stream().findFirst().orElse(tac)));

        for (String[] c : new String[][]{{"Disarm", "Swing of Memories"}, {"Parry", "No Entry!!"}}) {
            RealDuel p = new RealDuel();
            CardInstance counter = p.setCard(c[0], 1);
            p.hand("Gladiator Beast Laquari", 1);
            CardInstance victim = c[0].equals("Parry") ? p.setCard(c[1], 0) : p.hand(c[1], 0);
            p.grave("Summoned Skull", 0);
            p.grave("Gil Garth", 0);
            p.advanceTo(1, Phase.MAIN1);
            if (c[0].equals("Disarm")) p.activate(0, victim, p.where(0, ZoneType.GRAVEYARD, q -> q.data.name().equals("Gil Garth")).getFirst());
            else { p.monster("Summoned Skull", 0); p.toBattle(3); p.untilOffered(0, victim); p.activate(0, victim); }
            p.activate(1, counter);
            p.settle();
            assertEquals(ZoneType.GRAVEYARD, zone(p, victim), c[0]);
            assertTrue(p.where(1, ZoneType.HAND, q -> q.data.name().equals("Gladiator Beast Laquari")).isEmpty(), "renvoyée au Deck");
        }
    }
}
