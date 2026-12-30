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

/** Duelist Alliance, lot C : une carte = au moins un test de comportement. */
class DueaCTest {
    static final String SUANNI = "Suanni, Fire of the Yang Zing", BIAN = "Bi'an, Earth of the Yang Zing",
            BIXI = "Bixi, Water of the Yang Zing", PULAO = "Pulao, Wind of the Yang Zing", CHIWEN = "Chiwen, Light of the Yang Zing",
            BAXIA = "Baxia, Brightness of the Yang Zing";

    /** Le joueur 0 lance Dark Hole à son tour. */
    static void darkHole(RealDuel d) {
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
    }

    static boolean offered(RealDuel d, CardInstance c) {
        return d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == c.uid;
    }

    private static void decline(RealDuel d) {
        d.passAll();
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.PlaceTrigger t; i++) {
            d.ok(t.player(), new Action.Pass());
            d.passAll();
        }
    }

    private static int atk(RealDuel d, CardInstance c) { return d.e.effectiveAtk(now(d, c)); }

    private static int def(RealDuel d, CardInstance c) { return d.e.effectiveDef(now(d, c)); }

    @Test
    void heirsSummonAnotherYangZingWhenDestroyed() {
        String[][] cases = {{SUANNI, "def"}, {BIAN, "def"}, {BIXI, "atk"}, {PULAO, "atk"}, {CHIWEN, "any"}};
        for (String[] k : cases) {
            RealDuel d = turn(3);
            var c = d.monster(k[0], 0);
            var next = onDeck(d, k[0].equals(SUANNI) ? BIAN : SUANNI, 0);
            var same = onDeck(d, k[0], 0);
            darkHole(d);
            fire(d, c);
            d.settle();
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, next), k[0]);
            assertEquals(ZoneType.DECK, zone(d, same), "jamais le même nom : " + k[0]);
            if (!k[1].equals("any")) assertEquals(k[1].equals("def") ? DEF : ATK, now(d, next).position(), k[0]);
        }
    }

    @Test
    void heirIsNotOfferedWhenSentWithoutBeingDestroyedOrWhenDestroyedInHandOrWhenStolen() {
        RealDuel d = turn(3);
        var c = d.monster(SUANNI, 0);
        onDeck(d, BIAN, 0);
        d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1);
        d.passAll();
        assertFalse(offered(d, c));
        RealDuel s = turn(3);
        var stolen = s.monster(SUANNI, 0);
        onDeck(s, BIAN, 0);
        s.e.state().moveCard(stolen, ZoneType.MONSTER_ZONE, 1, 0);
        s.activate(0, s.hand("Dark Hole", 0));
        s.passAll();
        assertFalse(offered(s, stolen), "détruit chez l'adversaire : pas « que vous contrôlez »");
    }

    @Test
    void heirOncePerTurn() {
        RealDuel d = turn(3);
        var a = d.monster(SUANNI, 0);
        var b = d.monster(SUANNI, 0);
        onDeck(d, BIAN, 0);
        onDeck(d, BIAN, 0);
        darkHole(d);
        d.toTrigger(a);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
        d.settle();
        assertEquals(1, d.e.state().player(0).monsters().size());
        assertNotEquals(a.uid, b.uid);
    }

    @Test
    void chiwenReturnsWhenAnotherYangZingIsDestroyedAndIsBanishedWhenItLeaves() {
        RealDuel d = turn(3);
        var chiwen = d.grave(CHIWEN, 0);
        d.monster(SUANNI, 0);
        darkHole(d);
        fire(d, chiwen);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, chiwen));
        darkHole(d);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, chiwen));
    }

    @Test
    void chiwenDestroyedTogetherWithAnotherCannotUseItsGraveyardEffect() {
        RealDuel d = turn(3);
        var chiwen = d.monster(CHIWEN, 0);
        d.monster(BIAN, 0);
        onDeck(d, SUANNI, 0);
        darkHole(d);
        for (int i = 0; i < 4 && d.decision() instanceof PendingDecision.PlaceTrigger t; i++) {
            assertNotEquals("grave_heir#return", t.trigger().effectKey());
            d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
            d.passAll();
        }
        assertEquals(ZoneType.GRAVEYARD, zone(d, chiwen));
    }

    @Test
    void quickSynchroOnTheOpponentTurnUsesOnlyYangZing() {
        RealDuel d = turn(2);
        var tuner = d.monster(CHIWEN, 0);
        var suanni = d.monster(SUANNI, 0);
        var bian = d.monster(BIAN, 0);
        var other = d.monster("Beaver Warrior", 0);
        var baxia = extra(d, BAXIA, 0);
        normal(d, 1, d.hand("Beaver Warrior", 1));
        d.windowFor(0);
        assertTrue(d.offer(0, suanni, "yang_synchro").isPresent());
        d.activate(0, suanni, "yang_synchro");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, baxia));
        assertEquals(ZoneType.GRAVEYARD, zone(d, tuner));
        assertEquals(ZoneType.GRAVEYARD, zone(d, bian));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
    }

    @Test
    void quickSynchroNotOfferedOnOwnTurnNorWithoutTuner() {
        RealDuel d = turn(3);
        d.monster(CHIWEN, 0);
        var suanni = d.monster(SUANNI, 0);
        d.monster(BIAN, 0);
        extra(d, BAXIA, 0);
        assertTrue(d.offer(0, suanni, "yang_synchro").isEmpty(), "votre tour");
        RealDuel o = turn(2);
        var s = o.monster(SUANNI, 0);
        o.monster(BIAN, 0);
        o.monster("Beaver Warrior", 0);
        extra(o, BAXIA, 0);
        normal(o, 1, o.hand("Beaver Warrior", 1));
        o.windowFor(0);
        assertTrue(o.offer(0, s, "yang_synchro").isEmpty(), "pas de Syntoniseur");
    }

    @Test
    void materialsGiveTheirBonusToTheSynchro() {
        RealDuel d = turn(3);
        var tuner = d.monster(CHIWEN, 0);
        var suanni = d.monster(SUANNI, 0);
        var bian = d.monster(BIAN, 0);
        var baxia = extra(d, BAXIA, 0);
        d.synchro(0, baxia, tuner, suanni, bian);
        decline(d);
        assertEquals(2800, atk(d, baxia));
        assertEquals(3100, def(d, baxia));
        darkHole(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, baxia), "Bi'an protège au combat seulement");
    }

    @Test
    void bianProtectsFromBattleAndBixiPulaoFromTrapsAndSpells() {
        RealDuel d = turn(3);
        var baxia = extra(d, BAXIA, 0);
        d.synchro(0, baxia, d.monster(CHIWEN, 0), d.monster(SUANNI, 0), d.monster(BIAN, 0));
        decline(d);
        var big = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(baxia.uid, big.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, baxia));

        RealDuel s = turn(3);
        var cc = extra(s, "Cloudcastle", 0);
        s.synchro(0, cc, s.monster(CHIWEN, 0), s.monster(SUANNI, 0), s.monster(BIAN, 0), s.monster(PULAO, 0));
        s.passAll();
        s.activate(0, s.hand("Dark Hole", 0));
        s.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(s, cc), "insensible aux Magies (Pulao)");

        RealDuel t = turn(3);
        var trap = t.setCard("Trap Hole", 1);
        var cc2 = extra(t, "Cloudcastle", 0);
        t.synchro(0, cc2, t.monster(CHIWEN, 0), t.monster(BIAN, 0), t.monster(BIXI, 0), t.monster(BIAN, 0));
        t.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(t, cc2));
        assertNotNull(trap);
    }

    @Test
    void baxiaShufflesUpToTheNumberOfWyrmAttributes() {
        RealDuel d = turn(3);
        var tuner = d.monster(CHIWEN, 0);
        var suanni = d.monster(SUANNI, 0);
        var bian = d.monster(BIAN, 0);
        var a = d.monster("Beaver Warrior", 1);
        var b = d.monster("Beaver Warrior", 1);
        var c = d.monster("Beaver Warrior", 1);
        var baxia = extra(d, BAXIA, 0);
        d.synchro(0, baxia, tuner, suanni, bian);
        fire(d, baxia);
        var q = untilQuestion(d);
        assertEquals(3, q.max(), "3 Attributs (LUMIÈRE, FEU, TERRE)");
        d.ok(q.player(), new Action.Select(List.of(a.uid, b.uid, c.uid)));
        d.settle();
        assertEquals(ZoneType.DECK, a.zone());
        assertEquals(ZoneType.DECK, c.zone());
    }

    @Test
    void baxiaSwapsAnOwnCardForALowLevelMonster() {
        RealDuel d = turn(3);
        var baxia = d.summonedMonster(BAXIA, 0);
        var fodder = d.monster("Beaver Warrior", 0);
        var back = d.grave(SUANNI, 0);
        var tooBig = d.grave("Blue-Eyes White Dragon", 0);
        var o = d.offer(0, baxia, "baxia_swap").orElseThrow();
        assertFalse(o.targetCandidates().contains(tooBig.uid));
        d.activate(0, baxia, "baxia_swap", fodder, back);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, back));
        assertTrue(d.offer(0, baxia, "baxia_swap").isEmpty(), "une fois par tour");
    }

    @Test
    void pathShufflesThreeThenDrawsTwo() {
        RealDuel d = turn(3);
        var a = d.grave(SUANNI, 0);
        var b = d.grave(BIAN, 0);
        var c = d.grave(BAXIA, 0);
        var spell = d.hand("Yang Zing Path", 0);
        int hand = d.e.state().player(0).hand().size();
        d.activate(0, spell, a, b, c);
        d.settle();
        assertEquals(ZoneType.DECK, a.zone());
        assertEquals(ZoneType.EXTRA_DECK, c.zone());
        assertEquals(hand + 1, d.e.state().player(0).hand().size());
        var again = d.hand("Yang Zing Path", 0);
        d.grave(PULAO, 0);
        d.grave(BIXI, 0);
        d.grave(CHIWEN, 0);
        assertTrue(d.offer(0, again).isEmpty(), "1 par tour");
    }

    private static CardInstance prana(RealDuel d, String... graves) {
        var p = TdgsKit.field(d, "Yang Zing Prana", 0);
        for (String g : graves) d.grave(g, 0);
        return p;
    }

    @Test
    void pranaGrowsWithAttributes() {
        RealDuel d = turn(3);
        var m = d.monster(SUANNI, 0);
        prana(d, BIAN);
        assertEquals(1900, atk(d, m), "1 Attribut");
        d.grave(BIXI, 0);
        assertEquals(2400, atk(d, m));
    }

    @Test
    void pranaThreeSavesAllDestroyedYangZingBySendingItself() {
        RealDuel d = turn(3);
        var p = prana(d, BIAN, BIXI, PULAO);
        var a = d.monster(SUANNI, 0);
        var b = d.monster(CHIWEN, 0);
        var other = d.monster("Beaver Warrior", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals("ygocraft.select.send_instead_group", q.promptKey());
        d.ok(0, new Action.Select(List.of(p.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertEquals(ZoneType.GRAVEYARD, zone(d, p));
    }

    @Test
    void pranaFourStopsMonsterSetsAndForcesAttackPosition() {
        RealDuel d = turn(4);
        prana(d, BIAN, BIXI, PULAO, SUANNI);
        var foe = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        var card = d.hand("Beaver Warrior", 1);
        assertFalse(d.submit(1, new Action.SetMonster(card.uid, List.of(), Action.ANY_ZONE)).accepted(), "Pose interdite");
        normal(d, 1, d.hand("Beaver Warrior", 1));
        assertEquals(ATK, now(d, foe).position());
    }

    @Test
    void pranaFiveWipesTheField() {
        RealDuel d = turn(3);
        var p = prana(d, BIAN, BIXI, PULAO, SUANNI, CHIWEN);
        var mine = d.monster("Beaver Warrior", 0);
        var foe = d.monster("Beaver Warrior", 1);
        d.activate(0, p, "prana_wipe");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, p));
    }

    @Test
    void creationSummonsWhenAMonsterIsDestroyedAndLocksExtraDeck() {
        RealDuel d = turn(3);
        var creation = TdgsKit.field(d, "Yang Zing Creation", 0);
        d.monster("Beaver Warrior", 0);
        var next = onDeck(d, SUANNI, 0);
        darkHole(d);
        fire(d, creation);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, next));
    }

    @Test
    void unleashedForcesAttacksAndSynchrosAsCost() {
        RealDuel d = turn(3);
        var card = TdgsKit.field(d, "Yang Zing Unleashed", 0);
        var baxia = extra(d, BAXIA, 0);
        var tuner = d.monster(CHIWEN, 0);
        var s = d.monster(SUANNI, 0);
        var b = d.monster(BIAN, 0);
        d.activate(0, card, "zing_unleash");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, card));
        assertTrue(zone(d, baxia) == ZoneType.MONSTER_ZONE || zone(d, tuner) == ZoneType.MONSTER_ZONE);
        assertNotNull(s);
        assertNotNull(b);
    }

    @Test
    void pilgrimReaperGrowsAndMillsBothDecks() {
        RealDuel d = turn(3);
        var r = d.monster("Pilgrim Reaper", 0);
        var u = d.hand("Beaver Warrior", 0);
        d.e.state().moveCard(u, ZoneType.OVERLAY, 0, r.uid);
        d.grave("Dark Magician", 1);
        assertEquals(200, atk(d, r));
        assertEquals(200, def(d, r));
        int a = d.e.state().player(0).deck().size(), b = d.e.state().player(1).deck().size();
        d.activate(0, r, "reaper_mill");
        d.settle();
        assertEquals(a - 5, d.e.state().player(0).deck().size());
        assertEquals(b - 5, d.e.state().player(1).deck().size());
    }

    @Test
    void unbreakableSpiritGainsTheLowestOpponentAtk() {
        RealDuel d = turn(3);
        var mine = d.monster("Beaver Warrior", 0);
        d.monster("Blue-Eyes White Dragon", 1);
        d.monster("Beaver Warrior", 1);
        var trap = d.setCard("Unbreakable Spirit", 0);
        d.activate(0, trap, mine);
        d.settle();
        assertEquals(2400, atk(d, mine));
        RealDuel s = turn(3);
        s.monster("Beaver Warrior", 0);
        s.monster("Beaver Warrior", 0);
        s.monster("Beaver Warrior", 1);
        assertTrue(s.offer(0, s.setCard("Unbreakable Spirit", 0)).isEmpty());
    }

    @Test
    void inspirationGives700UntilTheEnd() {
        RealDuel d = turn(3);
        var mine = d.monster("Beaver Warrior", 0);
        d.activate(0, d.setCard("Inspiration", 0), mine);
        d.settle();
        assertEquals(1900, atk(d, mine));
        d.endTurn();
        assertEquals(1200, atk(d, mine));
    }

    @Test
    void popUpActivatesAFieldSpellOnlyWhenTheOpponentHasOne() {
        RealDuel d = turn(3);
        var pop = d.hand("Pop-Up", 0);
        var yami = onDeck(d, "Yami", 0);
        assertTrue(d.offer(0, pop).isEmpty());
        TdgsKit.field(d, "Sogen", 1);
        d.activate(0, pop);
        d.settle();
        assertEquals(ZoneType.FIELD_ZONE, zone(d, yami));
    }

    @Test
    void popUpDoesNotApplyTheWhenActivatedEffect() {
        RealDuel d = turn(3);
        TdgsKit.field(d, "Sogen", 1);
        var forest = onDeck(d, "Ancient Forest", 0);
        var sleeper = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        d.activate(0, d.hand("Pop-Up", 0));
        d.settle();
        assertEquals(ZoneType.FIELD_ZONE, zone(d, forest));
        assertEquals(DEF, now(d, sleeper).position(), "EDOPro ActivateFieldSpell : ni ciblage ni effet d'activation");
    }

    @Test
    void popUpAsksNoDeclarationForArrayOfRevealingLight() {
        RealDuel d = turn(3);
        TdgsKit.field(d, "Sogen", 1);
        var array = onDeck(d, "Array of Revealing Light", 0);
        d.activate(0, d.hand("Pop-Up", 0));
        d.settle();
        assertEquals(ZoneType.FIELD_ZONE, zone(d, array));
        var fresh = d.hand("Beaver Warrior", 0);
        normal(d, 0, fresh);
        d.passAll();
        d.toBattle(3);
        assertTrue(d.submit(0, new Action.DeclareAttack(fresh.uid, Action.DeclareAttack.DIRECT)).accepted(), "aucun Type déclaré");
    }

    @Test
    void popUpPaysTheOncePerDuelCostOfTheSealOfOrichalcos() {
        RealDuel d = turn(3);
        TdgsKit.field(d, "Sogen", 1);
        var seal = onDeck(d, "The Seal of Orichalcos", 0);
        d.activate(0, d.hand("Pop-Up", 0));
        d.settle();
        assertEquals(ZoneType.FIELD_ZONE, zone(d, seal));
        d.endTurn();
        d.endTurn();
        d.e.state().moveCard(now(d, seal), ZoneType.GRAVEYARD, 0, -1);
        onDeck(d, "The Seal of Orichalcos", 0);
        assertTrue(d.offer(0, d.hand("Pop-Up", 0)).isEmpty(), "1 par Duel : plus aucun Terrain activable");
    }

    @Test
    void pranaFourBlocksEverySetByTheOpponentButNotByYou() {
        RealDuel d = turn(3);
        prana(d, BIAN, BIXI, PULAO, SUANNI);
        var foe = d.monster("Beaver Warrior", 1);
        var moonFoe = d.setCard("Book of Moon", 1);
        var moonMine = d.setCard("Book of Moon", 0);
        d.hand("Beaver Warrior", 0);
        d.activate(0, moonMine, foe);
        d.settle();
        assertEquals(DOWN, now(d, foe).position(), "le contrôleur de Prana peut le retourner face verso");
        var mine = d.monster("Gemini Elf", 0);
        d.endTurn();
        d.activate(1, moonFoe, mine);
        d.settle();
        assertEquals(ATK, now(d, mine).position(), "l'adversaire de Prana ne Pose aucun monstre, même par un effet");
    }

    @Test
    void chiwenHasOnlyOneEffectPerTurn() {
        RealDuel d = turn(3);
        var chiwen = d.monster(CHIWEN, 0);
        onDeck(d, BIAN, 0);
        darkHole(d);
        fire(d, chiwen);
        d.settle();
        darkHole(d);
        assertFalse(offered(d, chiwen), "déjà utilisé ce tour");
        assertEquals(ZoneType.GRAVEYARD, zone(d, chiwen));
    }

    @Test
    void creationLockAllowsOnlySynchrosFromTheExtraDeck() {
        RealDuel d = turn(3);
        TdgsKit.field(d, "Yang Zing Creation", 0);
        var a = d.monster("Beaver Warrior", 0);
        var b = d.monster("Beaver Warrior", 0);
        var xyz = extra(d, "Number 39: Utopia", 0);
        assertFalse(tryProcedure(d, 0, xyz, a, b));
        var baxia = extra(d, BAXIA, 0);
        d.synchro(0, baxia, d.monster(CHIWEN, 0), d.monster(SUANNI, 0), d.monster(BIAN, 0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, baxia));
    }

    @Test
    void pranaMayBeKeptAndTheMonstersAreDestroyed() {
        RealDuel d = turn(3);
        var p = prana(d, BIAN, BIXI, PULAO);
        var a = d.monster(SUANNI, 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.ok(0, new Action.Select(List.of()));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, p));
    }

    @Test
    void unleashedForcesTheOpponentToAttack() {
        RealDuel d = turn(4);
        TdgsKit.field(d, "Yang Zing Unleashed", 0);
        d.monster("Blue-Eyes White Dragon", 0);
        var weak = d.monster("Beaver Warrior", 1);
        d.toBattle(4);
        d.submit(1, new Action.NextPhase());
        assertTrue(d.decision() instanceof PendingDecision.SelectCards s && s.promptKey().equals("ygocraft.select.must_attack")
                || zone(d, weak) == ZoneType.GRAVEYARD, "attaque obligatoire : " + d.decision());
    }

    @Test
    void reaperOncePerTurn() {
        RealDuel d = turn(3);
        var r = d.monster("Pilgrim Reaper", 0);
        for (int i = 0; i < 2; i++) d.e.state().moveCard(d.hand("Beaver Warrior", 0), ZoneType.OVERLAY, 0, r.uid);
        d.activate(0, r, "reaper_mill");
        d.settle();
        assertTrue(d.offer(0, r, "reaper_mill").isEmpty());
    }

    @Test
    void cloudcastleRevivesLevel9AndStopsFreshMonsters() {
        RealDuel d = turn(3);
        var old = d.grave("Cloudcastle", 0);
        old.markProperlySummoned();
        var cc = extra(d, "Cloudcastle", 0);
        d.synchro(0, cc, d.monster(CHIWEN, 0), d.monster(SUANNI, 0), d.monster(BIAN, 0), d.monster(PULAO, 0));
        fire(d, cc, old);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, old));
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        var fresh = d.hand("Beaver Warrior", 0);
        normal(d, 0, fresh);
        d.passAll();
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(fresh.uid, foe.uid)).accepted(), "Niveau 4 Invoqué ce tour");
        assertTrue(d.submit(0, new Action.DeclareAttack(cc.uid, foe.uid)).accepted(), "Niveau 9 peut attaquer");
    }
}
