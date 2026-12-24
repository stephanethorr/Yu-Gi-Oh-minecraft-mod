package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** RGBT et produits associés, lot F : une carte, au moins un test de comportement. */
class RgbtFTest {
    private static RealDuel main() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        return d;
    }

    private static void emptyHand(RealDuel d, int p) {
        for (CardInstance c : List.copyOf(d.e.state().player(p).hand())) d.e.state().moveCard(c, ZoneType.BANISHED, p, -1);
    }

    private static CardInstance field(RealDuel d, String name, int p) {
        CardInstance c = d.hand(name, p);
        d.e.state().moveCard(c, ZoneType.FIELD_ZONE, p, 0);
        c.setFaceUp(true);
        return c;
    }

    private static CardInstance extra(RealDuel d, String name) { return d.e.state().createCard(RealDuel.card(name), 0, ZoneType.EXTRA_DECK); }

    private static CardInstance now(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }

    private static ZoneType zone(RealDuel d, CardInstance c) { return now(d, c).zone(); }

    private static void attack(RealDuel d, CardInstance a, CardInstance t) {
        d.ok(a.controller(), new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid));
    }

    private static boolean attackRefused(RealDuel d, CardInstance a, CardInstance t) {
        return !d.submit(a.controller(), new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid)).accepted();
    }

    private static boolean normalSummon(RealDuel d, CardInstance c, boolean set, CardInstance... tributes) {
        List<Integer> uids = java.util.Arrays.stream(tributes).map(t -> t.uid).toList();
        return d.submit(c.controller(), set ? new Action.SetMonster(c.uid, uids, Action.ANY_ZONE)
                : new Action.NormalSummon(c.uid, uids, Action.ANY_ZONE)).accepted();
    }

    private static boolean procedure(RealDuel d, CardInstance c, CardInstance... mats) {
        return d.submit(c.controller(), new Action.ProcedureSummon(c.uid, java.util.Arrays.stream(mats).map(m -> m.uid).toList(), Action.ANY_ZONE)).accepted();
    }

    /** Répond aux questions de position / cartes qui suivent. */
    private static void pick(RealDuel d, CardInstance... cards) {
        var q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        d.ok(q.player(), new Action.Select(java.util.Arrays.stream(cards).map(c -> c.uid).toList()));
    }

    // ------------------------------------------------------------------ Infernity

    @Test
    void infernityDwarfPiercesOnlyWithAnEmptyHand() {
        for (boolean empty : new boolean[]{true, false}) {
            RealDuel d = new RealDuel();
            d.monster("Infernity Dwarf", 0);
            CardInstance beaver = d.monster("Beaver Warrior", 0), wall = d.monster("Kuriboh", 1, BattlePosition.FACE_UP_DEFENSE);
            d.toBattle(3);
            if (empty) emptyHand(d, 0);
            attack(d, beaver, wall);
            d.settle();
            assertEquals(empty ? 8000 - 1000 : 8000, d.lp(1));
        }
    }

    @Test
    void infernityGuardianIsIndestructibleOnlyWithAnEmptyHand() {
        for (boolean empty : new boolean[]{true, false}) {
            RealDuel d = main();
            CardInstance g = d.monster("Infernity Guardian", 0);
            CardInstance hole = d.hand("Dark Hole", 0);
            if (empty) { emptyHand(d, 0); hole = d.hand("Dark Hole", 0); }
            d.activate(0, hole);                          // la Magie quitte la main à l'activation
            d.settle();
            assertEquals(empty ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, zone(d, g));
        }
        RealDuel d = new RealDuel();
        CardInstance g = d.monster("Infernity Guardian", 0), big = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        emptyHand(d, 0);
        attack(d, big, g);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        assertEquals(8000 - 1800, d.lp(0));
    }

    /** Le joueur 0 pioche Infernity Archfiend au tour 3, la main vidée juste avant. */
    private static CardInstance drawArchfiend(RealDuel d, int keep) {
        d.advanceTo(2, Phase.MAIN1);
        emptyHand(d, 0);
        for (int i = 0; i < keep; i++) d.hand("Beaver Warrior", 0);
        for (CardInstance c : List.copyOf(d.e.state().player(0).deck())) d.e.state().moveCard(c, ZoneType.BANISHED, 0, -1);
        CardInstance fiend = d.deck("Infernity Archfiend", 0);
        d.deck("Infernity Guardian", 0);
        d.deck("Beaver Warrior", 0);
        return fiend;
    }

    @Test
    void infernityArchfiendSummonsItselfOnDrawThenSearches() {
        RealDuel d = new RealDuel();
        CardInstance fiend = drawArchfiend(d, 0);
        d.toTrigger(fiend);
        PgdBatchDTest.fire(d, fiend, "drawn");
        d.passAll();
        pickOption(d, "ygocraft.option.attack");
        d.toTrigger(fiend);
        PgdBatchDTest.fire(d, fiend, "search");
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fiend));
        assertEquals(1, d.handSize(0));
        assertTrue(d.e.state().player(0).hand().getFirst().data.name().equals("Infernity Guardian"));
    }

    private static void pickOption(RealDuel d, String key) {
        if (d.decision() instanceof PendingDecision.SelectCards q && q.optionKeys().contains(key)) PgdBatchATest.option(d, key);
    }

    @Test
    void infernityArchfiendNeedsAnOtherwiseEmptyHand() {
        RealDuel d = new RealDuel();
        CardInstance fiend = drawArchfiend(d, 1);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, fiend));
        assertEquals(2, d.handSize(0));
    }

    // ------------------------------------------------------------------ Skull Flame

    @Test
    void supersonicSkullFlameOnlyComesFromItsProcedureBurnsAndLeavesSkullFlame() {
        RealDuel d = main();
        CardInstance sonic = d.hand("Supersonic Skull Flame", 0), flame = d.grave("Skull Flame", 0);
        assertFalse(normalSummon(d, sonic, false));
        assertTrue(procedure(d, sonic));
        if (d.decision() instanceof PendingDecision.SelectCards q && q.candidates().contains(flame.uid)) pick(d, flame);
        pickOption(d, "ygocraft.option.attack");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sonic));
        assertEquals(ZoneType.BANISHED, zone(d, flame));
        assertFalse(d.canUse(0, sonic), "aucune Burning Skull Head au Cimetière");
        d.grave("Burning Skull Head", 0);
        d.grave("Burning Skull Head", 0);
        d.activate(0, sonic, "burn");
        d.settle();
        assertEquals(8000 - 800, d.lp(1));
        assertFalse(d.canUse(0, sonic), "une fois par tour");
        CardInstance second = d.grave("Skull Flame", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.toTrigger(sonic);
        PgdBatchDTest.fire(d, sonic, "revive");
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, second));
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.e.state().moveCard(now(d, sonic), ZoneType.GRAVEYARD, 0, -1);
        assertTrue(d.offer(0, reborn).map(o -> !o.targetCandidates().contains(sonic.uid)).orElse(true), "jamais ressuscité");
    }

    @Test
    void skullFlameSummonsTheHeadWhichBurnsAndNoBattlePhase() {
        RealDuel d = new RealDuel();
        CardInstance flame = d.monster("Skull Flame", 0);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance head = d.hand("Burning Skull Head", 0);
        d.activate(0, flame, "head");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, head));
        assertEquals(7000, d.lp(1));
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void skullFlameCannotActivateInMainPhase2() {
        RealDuel d = new RealDuel();
        CardInstance flame = d.monster("Skull Flame", 0);
        d.hand("Burning Skull Head", 0);
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(Phase.MAIN2, d.e.state().phase());
        assertFalse(d.canUse(0, flame));
    }

    @Test
    void skullFlameCanRecallAHeadInsteadOfDrawing() {
        RealDuel d = new RealDuel();
        CardInstance flame = d.monster("Skull Flame", 0), head = d.grave("Burning Skull Head", 0);
        d.advanceTo(2, Phase.MAIN1);
        int before = d.handSize(0);
        d.toTrigger(flame);
        PgdBatchDTest.fire(d, flame, "recall");
        d.passAll();
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, head));
        assertEquals(before + 1, d.handSize(0));
    }

    @Test
    void burningSkullHeadReturnsABanishedSkullFlame() {
        RealDuel d = main();
        CardInstance head = d.monster("Burning Skull Head", 0), flame = d.hand("Skull Flame", 0);
        assertFalse(d.canUse(0, head), "rien de banni");
        d.e.state().moveCard(flame, ZoneType.BANISHED, 0, -1);
        now(d, flame).setFaceUp(true);
        d.activate(0, head, "return", now(d, flame));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, head));
        assertEquals(ZoneType.GRAVEYARD, zone(d, flame));
    }

    // ------------------------------------------------------------------ X-Saber

    @Test
    void airbellumDiscardsOnDirectAttackOnly() {
        RealDuel d = new RealDuel();
        CardInstance a = d.monster("X-Saber Airbellum", 0);
        d.toBattle(3);
        int hand = d.handSize(1);
        attack(d, a, null);
        d.settle();
        assertEquals(hand - 1, d.handSize(1));
        RealDuel e = new RealDuel();
        CardInstance b = e.monster("X-Saber Airbellum", 0), weak = e.monster("Kuriboh", 1);
        e.toBattle(3);
        hand = e.handSize(1);
        attack(e, b, weak);
        e.settle();
        assertEquals(hand, e.handSize(1));
    }

    @Test
    void galahadGainsAttackingLosesAttackedAndCanParry() {
        RealDuel d = new RealDuel();
        CardInstance g = d.monster("X-Saber Galahad", 0), m = d.monster("La Jinn the Mystical Genie of the Lamp", 1);
        d.toBattle(3);
        attack(d, g, m);                                   // 2100 contre 1800
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, m));
        assertEquals(1800, d.atk(g));
        RealDuel e = new RealDuel();
        CardInstance h = e.monster("X-Saber Galahad", 0), foe = e.monster("Summoned Skull", 1);
        CardInstance other = e.monster("X-Saber Airbellum", 0);
        e.toBattle(2);
        attack(e, foe, h);
        e.toTrigger(h);
        PgdBatchDTest.fire(e, h, "parry");
        if (e.decision() instanceof PendingDecision.SelectCards) pick(e, other);
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(e, other));
        assertEquals(ZoneType.MONSTER_ZONE, zone(e, h));
        assertEquals(8000, e.lp(0));
        RealDuel f = new RealDuel();
        CardInstance i = f.monster("X-Saber Galahad", 0), strong = f.monster("Summoned Skull", 1);
        f.toBattle(2);
        attack(f, strong, i);
        f.settle();
        assertEquals(8000 - (2500 - 1300), f.lp(0));
    }

    @Test
    void prideOfTheWeakDrawsTwoWithAnEmptyHandAndAWeakKiller() {
        for (String killer : new String[]{"Infernity Dwarf", "Beaver Warrior"}) {
            RealDuel d = new RealDuel();
            CardInstance pride = d.setCard("Pride of the Weak", 0);
            pride.setFaceUp(true);
            CardInstance k = d.monster(killer, 0), v = d.monster("Kuriboh", 1);
            d.toBattle(3);
            emptyHand(d, 0);
            attack(d, k, v);
            d.settle();
            assertEquals(killer.equals("Infernity Dwarf") ? 2 : 0, d.handSize(0), killer);
        }
    }

    @Test
    void gottomsCallRevivesTwoXSabersFromEitherGraveyard() {
        RealDuel d = main();
        CardInstance call = d.setCard("Gottoms' Emergency Call", 0);
        CardInstance a = d.grave("X-Saber Airbellum", 0), b = d.grave("X-Saber Galahad", 1);
        assertFalse(d.canUse(0, call), "aucun X-Saber face recto");
        d.monster("X-Saber Galahad", 0);
        d.activate(0, call, a, b);
        d.passAll();
        for (int i = 0; i < 2; i++) pickOption(d, "ygocraft.option.attack");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(0, now(d, b).controller());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
    }

    // ------------------------------------------------------------------ Synchro

    @Test
    void roadWarriorNeedsRoadSynchronAndTwoNonTunersThenRecruits() {
        RealDuel d = main();
        CardInstance road = extra(d, "Road Warrior");
        CardInstance sync = d.monster("Road Synchron", 0), a = d.monster("Kuriboh", 0), b = d.monster("Beaver Warrior", 0);
        assertFalse(procedure(d, road, sync, b), "2 non-Syntoniseurs au moins");
        assertFalse(procedure(d, road, sync, a, b), "4 + 1 + 4");
        d.e.state().moveCard(a, ZoneType.GRAVEYARD, 0, -1);
        d.e.state().moveCard(b, ZoneType.GRAVEYARD, 0, -1);
        CardInstance x = d.monster("Infernity Dwarf", 0), y = d.monster("Infernity Dwarf", 0);
        assertTrue(procedure(d, road, sync, x, y), "4 + 2 + 2, sans réduction pour Road Warrior");
        pickOption(d, "ygocraft.option.attack");
        d.settle();
        CardInstance dwarf = d.deck("Infernity Dwarf", 0);
        d.activate(0, road);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards q && q.candidates().contains(dwarf.uid)) pick(d, dwarf);
        pickOption(d, "ygocraft.option.attack");
        d.settle();
        assertNotNull(d.onField(0, "Infernity Dwarf"));
        assertFalse(d.canUse(0, road), "une fois par tour");
    }

    @Test
    void roadSynchronCountsAsLevel2ForOtherSynchrosAndGrowsAfterAttacking() {
        RealDuel d = main();
        CardInstance catastor = extra(d, "Ally of Justice Catastor");       // Niveau 5 : 2 (réduit) + 3
        CardInstance sync = d.monster("Road Synchron", 0), three = d.monster("Tri-Horned Dragon", 0);
        d.e.state().moveCard(three, ZoneType.GRAVEYARD, 0, -1);
        CardInstance b = d.monster("Burning Skull Head", 0);
        assertTrue(procedure(d, catastor, sync, b), "4 - 2 + 3 = 5");

        RealDuel e = new RealDuel();
        CardInstance road = e.monster("Road Synchron", 0);
        e.toBattle(3);
        attack(e, road, null);
        e.settle();
        assertEquals(5, e.e.effectiveLevel(road));
        e.advanceTo(4, Phase.MAIN1);
        assertEquals(4, e.e.effectiveLevel(road));
    }

    @Test
    void poweredTunerGrowsWithEveryTuner() {
        RealDuel d = main();
        CardInstance p = d.monster("Powered Tuner", 0);
        assertEquals(1400, d.atk(p));
        d.monster("Road Synchron", 0);
        d.monster("X-Saber Airbellum", 1);
        d.monster("Road Synchron", 1, BattlePosition.FACE_DOWN_DEFENSE);
        assertEquals(2400, d.atk(p));
    }

    @Test
    void urbellumReturnsARandomCardOnlyWithFourOrMore() {
        for (int keep : new int[]{4, 3}) {
            RealDuel d = new RealDuel();
            CardInstance u = d.monster("X-Saber Urbellum", 0);
            d.toBattle(3);
            emptyHand(d, 1);
            for (int i = 0; i < keep; i++) d.hand("Kuriboh", 1);
            attack(d, u, null);
            for (int i = 0; i < 6 && d.decision() instanceof PendingDecision.RespondWindow w && w.player() == 1; i++) d.ok(1, new Action.Pass());
            d.settle();
            assertEquals(3, d.handSize(1));
            assertEquals(keep == 4 ? "Kuriboh" : "Beaver Warrior", d.e.state().player(1).deck().getFirst().data.name());
        }
    }

    @Test
    void catastorDestroysFaceUpNonDarkOnly() {
        RealDuel d = new RealDuel();
        CardInstance c = d.monster("Ally of Justice Catastor", 0), big = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        attack(d, c, big);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, big));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
        assertEquals(8000, d.lp(0));
        RealDuel e = new RealDuel();
        CardInstance f = e.monster("Ally of Justice Catastor", 0), dark = e.monster("Summoned Skull", 1);
        e.toBattle(3);
        attack(e, f, dark);
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(e, f));
        RealDuel g = new RealDuel();
        CardInstance h = g.monster("Ally of Justice Catastor", 0), attacker = g.monster("Blue-Eyes White Dragon", 1);
        g.toBattle(2);
        attack(g, attacker, h);
        g.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(g, attacker));
    }

    // ------------------------------------------------------------------ Immortels

    @Test
    void earthboundImmortalsNeedAFieldSpellAndAreAlone() {
        RealDuel d = main();
        CardInstance t = d.monster("Kuriboh", 0), u = d.monster("Kuriboh", 0);
        CardInstance aslla = d.hand("Earthbound Immortal Aslla piscu", 0);
        assertTrue(normalSummon(d, aslla, false, t, u));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, aslla), "pas de Magie de Terrain");

        RealDuel e = main();
        field(e, "Yami", 1);
        e.monster("Earthbound Immortal Ccapac Apu", 1);
        CardInstance v = e.monster("Kuriboh", 0), w = e.monster("Kuriboh", 0);
        CardInstance second = e.hand("Earthbound Immortal Aslla piscu", 0);
        assertFalse(normalSummon(e, second, false, v, w), "un seul Immortel sur le Terrain");
    }

    @Test
    void asllaExplodesWhenRemovedButNotByItsOwnEffect() {
        RealDuel d = main();
        CardInstance yami = field(d, "Yami", 0), aslla = d.monster("Earthbound Immortal Aslla piscu", 0);
        CardInstance a = d.monster("Kuriboh", 1), b = d.monster("Beaver Warrior", 1), down = d.monster("Kuriboh", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance bounce = d.hand("Giant Trunade", 0);
        CardInstance penguin = d.hand("Compulsory Evacuation Device", 0);
        d.e.state().moveCard(penguin, ZoneType.SPELL_TRAP_ZONE, 0, 1);
        penguin.setFaceUp(false);
        d.activate(0, penguin, aslla);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, aslla));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, down), "face verso épargné");
        assertEquals(8000 - 1600, d.lp(1));

        RealDuel e = main();
        field(e, "Yami", 0);
        CardInstance second = e.monster("Earthbound Immortal Aslla piscu", 0), foe = e.monster("Kuriboh", 1);
        e.activate(0, e.hand("Heavy Storm", 0));
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(e, second));
        assertEquals(ZoneType.MONSTER_ZONE, zone(e, foe), "détruit par son propre effet");
        assertEquals(8000, e.lp(1));
        assertNotNull(yami);
        assertNotNull(bounce);
    }

    @Test
    void immortalsAttackDirectlyAndCannotBeAttacked() {
        RealDuel d = new RealDuel();
        field(d, "Yami", 0);
        CardInstance apu = d.monster("Earthbound Immortal Ccapac Apu", 0), wall = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        assertTrue(attackRefused(d, wall, apu));
        d.toBattle(3);
        attack(d, apu, null);
        d.settle();
        assertEquals(8000 - d.atk(apu), d.lp(1));
    }

    @Test
    void ccapacApuBurnsTheOriginalAtkOfItsVictim() {
        RealDuel d = new RealDuel();
        field(d, "Yami", 0);
        CardInstance apu = d.monster("Earthbound Immortal Ccapac Apu", 0), v = d.monster("Summoned Skull", 1);
        d.toBattle(3);
        int battle = d.atk(apu) - d.atk(v);
        attack(d, apu, v);
        d.settle();
        assertEquals(8000 - battle - 2500, d.lp(1));
    }

    // ------------------------------------------------------------------ Ojama

    @Test
    void ojamaRedCallsFriendsFromHand() {
        RealDuel d = main();
        emptyHand(d, 0);
        CardInstance red = d.hand("Ojama Red", 0), g = d.hand("Ojama Green", 0), y = d.hand("Ojama Yellow", 0);
        assertTrue(normalSummon(d, red, false));
        d.toTrigger(red);
        PgdBatchDTest.fire(d, red, "rally");
        d.passAll();
        pick(d, g, y);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, y).position());
    }

    @Test
    void ojamaBlueSearchesTwoWhenKilled() {
        RealDuel d = new RealDuel();
        CardInstance blue = d.monster("Ojama Blue", 0), foe = d.monster("Beaver Warrior", 1);
        d.deck("Ojama Green", 0);
        d.deck("Ojama Country", 0);
        d.toBattle(2);
        int hand = d.handSize(0);
        attack(d, foe, blue);
        d.toTrigger(blue);
        PgdBatchDTest.fire(d, blue, "search");
        d.passAll();
        d.settle();
        assertEquals(hand + 2, d.handSize(0));
    }

    @Test
    void ojamaCountrySwapsOriginalStatsAndRevivesOncePerTurn() {
        RealDuel d = main();
        CardInstance country = field(d, "Ojama Country", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 1);
        assertEquals(1200, d.atk(beaver));
        CardInstance green = d.hand("Ojama Green", 0), yellow = d.grave("Ojama Yellow", 0), junk = d.hand("Ojama Black", 0);
        d.activate(0, country, "revive");
        pick(d, green);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards q && q.candidates().contains(yellow.uid)) pick(d, yellow);
        pickOption(d, "ygocraft.option.attack");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, green));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, yellow));
        assertEquals(1500, d.atk(beaver));
        assertEquals(1200, d.e.effectiveDef(beaver));
        assertEquals(1000, d.atk(now(d, yellow)));
        assertFalse(d.canUse(0, country));
        d.e.state().moveCard(now(d, yellow), ZoneType.GRAVEYARD, 0, -1);
        assertEquals(1200, d.atk(beaver));
        assertNotNull(junk);
    }

    // ------------------------------------------------------------------ Autres

    @Test
    void barbarosWithoutTributeIs1900AndCanBeSet() {
        RealDuel d = main();
        CardInstance b = d.hand("Beast King Barbaros", 0);
        assertTrue(normalSummon(d, b, false));
        d.settle();
        assertEquals(1900, d.atk(b));
    }

    @Test
    void barbarosWithThreeTributesWipesTheOpponent() {
        RealDuel d = main();
        CardInstance x = d.monster("Kuriboh", 0), y = d.monster("Kuriboh", 0), z = d.monster("Kuriboh", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1), trap = d.setCard("Jar of Greed", 1), f = field(d, "Yami", 1);
        CardInstance mine = d.setCard("Jar of Greed", 0);
        CardInstance b = d.hand("Beast King Barbaros", 0);
        assertFalse(normalSummon(d, b, true, x, y, z), "pas Posé par 3 Sacrifices");
        assertTrue(normalSummon(d, b, false, x, y, z));
        d.settle();
        assertEquals(3000, d.atk(b));
        for (CardInstance c : new CardInstance[]{foe, trap, f}) assertEquals(ZoneType.GRAVEYARD, zone(d, c), c.toString());
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine));
    }

    @Test
    void wingedKuribohLv9NeedsChainLink3AndBanishesActivatedSpells() {
        RealDuel d = main();
        CardInstance k = d.hand("Winged Kuriboh LV9", 0);
        CardInstance greed = d.setCard("Jar of Greed", 1);
        CardInstance pot = d.hand("Pot of Greed", 0);
        assertFalse(d.canUse(0, k));
        d.activate(0, pot);
        assertFalse(d.canUse(0, k), "serait le maillon 2");
        d.activate(1, greed);
        d.activate(0, k);
        d.passAll();
        pickOption(d, "ygocraft.option.attack");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, k));
        assertEquals(ZoneType.BANISHED, zone(d, pot), "Magie activée : bannie");
        assertEquals(0, d.atk(k));
        d.grave("Dark Hole", 1);
        d.grave("Pot of Greed", 1);
        assertEquals(1000, d.atk(k));
        assertEquals(1000, d.e.effectiveDef(now(d, k)));
    }

    @Test
    void emperorSemReturnsCardsOnTributeSummon() {
        RealDuel d = main();
        d.monster("Emperor Sem", 0);
        CardInstance t = d.monster("Kuriboh", 0), mine = d.grave("Dark Hole", 0), theirs = d.grave("Pot of Greed", 1);
        assertTrue(normalSummon(d, d.hand("Summoned Skull", 0), false, t));
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        pick(d, mine);
        pick(d, theirs);
        d.settle();
        assertEquals("Dark Hole", d.e.state().player(0).deck().getFirst().data.name());
        assertEquals("Pot of Greed", d.e.state().player(1).deck().getFirst().data.name());
    }

    @Test
    void rockstoneWarriorLeavesTwoTokensWhenItsAttackFails() {
        RealDuel d = new RealDuel();
        CardInstance r = d.monster("Rockstone Warrior", 0), big = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        attack(d, r, big);
        d.toTrigger(r);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, r));
        assertEquals(2, d.e.state().player(0).monsters().size());
        d.advanceTo(3, Phase.MAIN2);
        CardInstance skull = d.hand("Summoned Skull", 0);
        assertFalse(normalSummon(d, skull, false, d.e.state().player(0).monsters().getFirst()), "Jeton non sacrifiable");

        RealDuel e = new RealDuel();
        CardInstance s = e.monster("Rockstone Warrior", 0), foe = e.monster("Blue-Eyes White Dragon", 1);
        e.toBattle(2);
        attack(e, foe, s);
        e.settle();
        assertTrue(e.e.state().player(0).monsters().isEmpty(), "attaqué : pas de Jetons");
    }

    @Test
    void levelWarriorIsLevel2WhenSummonedOnAnEmptyFieldOrLevel4ByProcedure() {
        RealDuel d = main();
        CardInstance w = d.hand("Level Warrior", 0);
        assertFalse(procedure(d, w), "l'adversaire n'a aucun monstre");
        assertTrue(normalSummon(d, w, false));
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        PgdBatchATest.option(d, "ygocraft.option.level_2");
        d.settle();
        assertEquals(2, d.e.effectiveLevel(now(d, w)));

        RealDuel e = main();
        e.monster("Kuriboh", 1);
        CardInstance x = e.hand("Level Warrior", 0);
        assertTrue(procedure(e, x));
        pickOption(e, "ygocraft.option.attack");
        e.settle();
        assertEquals(4, e.e.effectiveLevel(now(e, x)));
    }

    @Test
    void strongWindDragonEatsDragonsSurvivesTiesAndPierces() {
        RealDuel d = main();
        CardInstance fodder = d.monster("Blue-Eyes White Dragon", 0), s = d.hand("Strong Wind Dragon", 0);
        assertTrue(normalSummon(d, s, false, fodder));
        d.settle();
        assertEquals(2400 + 1500, d.atk(s));

        RealDuel e = new RealDuel();
        CardInstance wind = e.monster("Strong Wind Dragon", 0), twin = e.monster("Strong Wind Dragon", 1);
        e.toBattle(3);
        attack(e, wind, twin);
        e.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(e, wind));
        assertEquals(ZoneType.MONSTER_ZONE, zone(e, twin));

        RealDuel f = new RealDuel();
        CardInstance p = f.monster("Strong Wind Dragon", 0), wall = f.monster("Kuriboh", 1, BattlePosition.FACE_UP_DEFENSE);
        f.toBattle(3);
        attack(f, p, wall);
        f.settle();
        assertEquals(8000 - 2200, f.lp(1));
    }

    @Test
    void emissaryWithOneTributeIsLevel5AndHalved() {
        RealDuel d = main();
        CardInstance t = d.monster("Kuriboh", 0), m = d.hand("Emissary from Pandemonium", 0);
        assertFalse(normalSummon(d, m, true, t), "pas Posé avec 1 Sacrifice");
        assertTrue(normalSummon(d, m, false, t));
        d.settle();
        assertEquals(1300, d.atk(m));
        assertEquals(900, d.e.effectiveDef(now(d, m)));
        assertEquals(5, d.e.effectiveLevel(now(d, m)));

        RealDuel e = main();
        CardInstance a = e.monster("Kuriboh", 0), b = e.monster("Kuriboh", 0), full = e.hand("Emissary from Pandemonium", 0);
        assertTrue(normalSummon(e, full, false, a, b));
        e.settle();
        assertEquals(2600, e.atk(full));
        assertEquals(7, e.e.effectiveLevel(now(e, full)));
        e.e.state().moveCard(now(e, full), ZoneType.GRAVEYARD, 0, -1);
        CardInstance reborn = e.hand("Monster Reborn", 0);
        assertTrue(e.offer(0, reborn).map(o -> !o.targetCandidates().contains(full.uid)).orElse(true), "pas d'Invocation Spéciale");
    }

    @Test
    void battlestormGrowsAndDestroysWithThreeWingedBeasts() {
        RealDuel d = main();
        CardInstance s = d.monster("Battlestorm", 0), trap = d.setCard("Jar of Greed", 1);
        assertEquals(1800, d.atk(s));
        d.monster("Sonic Bird", 0);
        assertFalse(d.canUse(0, s), "2 Bêtes Ailées");
        d.monster("Sonic Bird", 0);
        assertEquals(2000, d.atk(s));
        d.activate(0, s, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertFalse(d.canUse(0, s));
    }

    @Test
    void onlyOneWingedKuribohLv9() {
        RealDuel d = main();
        d.monster("Winged Kuriboh LV9", 0);
        CardInstance t = d.monster("Kuriboh", 0), u = d.monster("Kuriboh", 0);
        assertFalse(normalSummon(d, d.hand("Winged Kuriboh LV9", 0), false, t, u));
    }

    @Test
    void galahadCannotParryWithoutAnotherSaber() {
        RealDuel d = new RealDuel();
        CardInstance g = d.monster("X-Saber Galahad", 0), foe = d.monster("Summoned Skull", 1);
        d.monster("Beaver Warrior", 0);
        d.toBattle(2);
        attack(d, foe, g);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, g));
    }

    @Test
    void twoOjamaCountriesSwapTwiceAndNoOjamaNoSwap() {
        RealDuel d = main();
        field(d, "Ojama Country", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 1);
        assertEquals(1200, d.atk(beaver));
        d.monster("Ojama Green", 0);
        assertEquals(1500, d.atk(beaver));
        field(d, "Ojama Country", 1);
        d.monster("Ojama Yellow", 1);
        assertEquals(1200, d.atk(beaver));
    }

    @Test
    void levelWarriorSetStaysLevel3AndCanKeepLevel3() {
        RealDuel d = main();
        CardInstance w = d.hand("Level Warrior", 0);
        assertTrue(normalSummon(d, w, false));
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        PgdBatchATest.option(d, "ygocraft.option.level_3");
        d.settle();
        assertEquals(3, d.e.effectiveLevel(now(d, w)));
        RealDuel e = main();
        CardInstance x = e.hand("Level Warrior", 0);
        assertTrue(normalSummon(e, x, true));
        e.settle();
        assertEquals(3, e.e.effectiveLevel(now(e, x)));
    }

    @Test
    void asllaDestroyedByYourOwnCardStillExplodes() {
        RealDuel d = main();
        field(d, "Yami", 0);
        CardInstance aslla = d.monster("Earthbound Immortal Aslla piscu", 0), a = d.monster("Kuriboh", 1);
        CardInstance wheel = d.hand("Raigeki Break", 0);
        d.e.state().moveCard(wheel, ZoneType.SPELL_TRAP_ZONE, 0, 1);
        wheel.setFaceUp(false);
        d.activate(0, wheel, aslla);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, aslla));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(8000 - 800, d.lp(1));
    }

    @Test
    void urbellumNeedsOneTunerAndNonTuners() {
        RealDuel d = main();
        CardInstance u = extra(d, "X-Saber Urbellum");                       // Niveau 7
        CardInstance tuner = d.monster("X-Saber Airbellum", 0), four = d.monster("Beaver Warrior", 0);
        CardInstance other = d.monster("X-Saber Galahad", 0);
        assertFalse(procedure(d, u, four, other), "aucun Syntoniseur");
        assertTrue(procedure(d, u, tuner, four), "3 + 4");
    }

    @Test
    void catastorIgnoresAFaceDownMonster() {
        RealDuel d = new RealDuel();
        CardInstance c = d.monster("Ally of Justice Catastor", 0);
        CardInstance wall = d.monster("Labyrinth Wall", 1, BattlePosition.FACE_DOWN_DEFENSE);   // TERRE, DEF 3000
        d.toBattle(3);
        attack(d, c, wall);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wall));
        assertEquals(8000 - 800, d.lp(0));
    }

    // ------------------------------------------------------------------ fuzz

    private static final String[] CARDS = {"Infernity Dwarf", "Infernity Guardian", "Supersonic Skull Flame", "Skull Flame", "Burning Skull Head",
            "Infernity Archfiend", "X-Saber Airbellum", "X-Saber Galahad", "Pride of the Weak", "Gottoms' Emergency Call",
            "Earthbound Immortal Aslla piscu", "Earthbound Immortal Ccapac Apu", "Ojama Red", "Ojama Blue", "Ojama Country", "Beast King Barbaros",
            "Winged Kuriboh LV9", "Road Synchron", "Powered Tuner", "Battlestorm", "Emperor Sem", "Rockstone Warrior", "Level Warrior",
            "Strong Wind Dragon", "Emissary from Pandemonium", "Ojama Green", "Ojama Yellow", "Yami", "Sonic Bird", "Kuriboh", "Dark Hole", "Pot of Greed"};

    @Test
    void fuzzLotF() {
        FocusFuzzTest.run(250, 940_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.stream.Stream.of("Road Warrior", "X-Saber Urbellum", "Ally of Justice Catastor")
                    .flatMap(n -> java.util.Collections.nCopies(3, RealDuel.card(n).id()).stream()).toList());
        });
    }
}
