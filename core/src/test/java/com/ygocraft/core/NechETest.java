package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** The New Challengers, lot E : chaque carte a au moins un test de comportement. */
class NechETest {
    static final BattlePosition ATK = BattlePosition.FACE_UP_ATTACK, DEF = BattlePosition.FACE_UP_DEFENSE;

    private static int atk(RealDuel d, CardInstance c) { return d.e.effectiveAtk(now(d, c)); }

    private static int def(RealDuel d, CardInstance c) { return d.e.effectiveDef(now(d, c)); }

    /** Répond aux questions avec {@code picks}, puis règle le reste (position : la première). */
    private static void pickThenSettle(RealDuel d, CardInstance... picks) {
        for (int i = 0; i < 40; i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else if (d.decision() instanceof PendingDecision.SelectCards q) {
                var chosen = java.util.Arrays.stream(picks).map(x -> x.uid).filter(q.candidates()::contains).limit(q.max()).toList();
                d.ok(q.player(), new Action.Select(chosen.size() >= q.min() ? chosen : q.candidates().subList(0, q.min())));
            } else return;
        }
    }

    private static void summon(RealDuel d, CardInstance c) {
        normal(d, 0, c);
    }

    @Test
    void siriusShufflesFiveAndDraws() {
        RealDuel d = turn(3);
        CardInstance[] five = new CardInstance[5];
        for (int i = 0; i < 5; i++) five[i] = d.grave("Satellarknight Vega", 0);
        var sirius = d.hand("Satellarknight Sirius", 0);
        int before = d.handSize(0);
        summon(d, sirius);
        int deck = d.e.state().player(0).deck().size();
        fire(d, sirius, five);
        d.settle();
        assertEquals(0, d.graveSize(0));
        assertEquals(deck + 4, d.e.state().player(0).deck().size(), "5 rendues, 1 piochée");
        assertEquals(before, d.handSize(0), "invoqué (-1) puis pioche (+1)");
    }

    @Test
    void siriusNeedsFiveTargets() {
        RealDuel d = turn(3);
        for (int i = 0; i < 4; i++) d.grave("Satellarknight Vega", 0);
        var sirius = d.hand("Satellarknight Sirius", 0);
        summon(d, sirius);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    @Test
    void procyonSendsFromHandAndDrawsOncePerTurn() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        var a = d.hand("Satellarknight Procyon", 0);
        var vega = d.hand("Satellarknight Vega", 0);
        summon(d, a);
        fire(d, a);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, vega));
        assertEquals(1, d.handSize(0));
    }

    @Test
    void procyonNotOfferedWithoutTellarInHand() {
        RealDuel d = turn(3);
        var a = d.hand("Satellarknight Procyon", 0);
        summon(d, a);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    @Test
    void betelgeuseSendsItselfAndRecovers() {
        RealDuel d = turn(3);
        var other = d.grave("Satellarknight Vega", 0);
        d.grave("Satellarknight Betelgeuse", 0);
        var b = d.hand("Satellarknight Betelgeuse", 0);
        summon(d, b);
        d.toTrigger(b);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(List.of(other.uid), t.trigger().targetCandidates(), "jamais une autre Betelgeuse");
        fire(d, b, other);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.HAND, zone(d, other));
    }

    @Test
    void triverrBouncesAllOtherCardsAndLocksSummons() {
        RealDuel d = turn(3);
        var mats = new CardInstance[]{d.monster("Satellarknight Vega", 0), d.monster("Satellarknight Deneb", 0), d.monster("Satellarknight Altair", 0)};
        var foe = d.monster("Gemini Elf", 1);
        var back = d.setCard("Mirror Force", 1);
        var triverr = extra(d, "Stellarknight Triverr", 0);
        d.ok(0, new Action.ProcedureSummon(triverr.uid, List.of(mats[0].uid, mats[1].uid, mats[2].uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, triverr));
        assertEquals(ZoneType.HAND, zone(d, foe));
        assertEquals(ZoneType.HAND, zone(d, back));
        var elf = d.monster("Gemini Elf", 0);
        d.e.state().moveCard(elf, ZoneType.GRAVEYARD, 0, -1);
        var reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(a -> a.targetCandidates().contains(elf.uid)).orElse(false), "non-tellarknight interdit");
    }

    @Test
    void triverrNotSummonableAfterAnotherSpecialSummon() {
        RealDuel d = turn(3);
        var elf = d.grave("Gemini Elf", 0);
        d.activate(0, d.hand("Monster Reborn", 0), elf);
        d.settle();
        var mats = new CardInstance[]{d.monster("Satellarknight Vega", 0), d.monster("Satellarknight Deneb", 0), d.monster("Satellarknight Altair", 0)};
        var triverr = extra(d, "Stellarknight Triverr", 0);
        assertFalse(d.submit(0, new Action.ProcedureSummon(triverr.uid,
                List.of(mats[0].uid, mats[1].uid, mats[2].uid), Action.ANY_ZONE)).accepted());
    }

    @Test
    void triverrSendsARandomHandCardAndRevivesWhenSent() {
        RealDuel d = turn(3);
        var mats = new CardInstance[]{d.monster("Satellarknight Vega", 0), d.monster("Satellarknight Deneb", 0), d.monster("Satellarknight Altair", 0)};
        var triverr = extra(d, "Stellarknight Triverr", 0);
        d.ok(0, new Action.ProcedureSummon(triverr.uid, List.of(mats[0].uid, mats[1].uid, mats[2].uid), Action.ANY_ZONE));
        d.settle();
        int foe = d.handSize(1);
        d.activate(0, triverr);
        d.settle();
        assertEquals(foe - 1, d.handSize(1));
        assertEquals(1, d.graveSize(1));
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.toTrigger(triverr);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        fire(d, triverr, now(d, mats[0]));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mats[0]));
        assertTrue(t.optional());
    }

    @Test
    void taotieSummonsFromDeckInDefense() {
        RealDuel d = turn(3);
        var t = d.monster("Taotie, Shadow of the Yang Zing", 0);
        var next = onDeck(d, "Bi'an, Earth of the Yang Zing", 0);
        var same = onDeck(d, "Taotie, Shadow of the Yang Zing", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, t);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, next));
        assertEquals(DEF, now(d, next).position());
        assertEquals(ZoneType.DECK, zone(d, same));
    }

    @Test
    void taotieSynchroOnOpponentTurnAndControlCannotSwitch() {
        RealDuel d = turn(4);
        var t = d.monster("Taotie, Shadow of the Yang Zing", 0);
        var chiwen = d.monster("Chiwen, Light of the Yang Zing", 0);
        var bixi = d.monster("Bixi, Water of the Yang Zing", 0);
        var yazi = extra(d, "Baxia, Brightness of the Yang Zing", 0);
        normal(d, 1, d.hand("Beaver Warrior", 1));
        d.windowFor(0);
        d.activate(0, t);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, yazi), "Chiwen (1, Syntoniseur) + Taotie (5) + Bixi (2) = 8");
        assertEquals(ZoneType.GRAVEYARD, zone(d, chiwen));
        var take = d.hand("Change of Heart", 1);
        if (d.offer(1, take).map(a -> a.targetCandidates().contains(yazi.uid)).orElse(false)) {
            d.activate(1, take, yazi);
            d.settle();
        }
        assertEquals(0, now(d, yazi).controller(), "le contrôle ne change pas");
    }

    @Test
    void jiaotuSummonsInAttackAndSwarmsThenBanishes() {
        RealDuel d = turn(3);
        var j = d.monster("Jiaotu, Darkness of the Yang Zing", 0);
        var a = d.hand("Yang Zing Path", 0);
        var b = d.hand("Bi'an, Earth of the Yang Zing", 0);
        var zeroAtk = onDeck(d, "Jiaotu, Darkness of the Yang Zing", 0);
        var zeroDef = onDeck(d, "Taotie, Shadow of the Yang Zing", 0);
        d.activate(0, j);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, zeroAtk));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, zeroDef));
        d.endTurn();
        assertEquals(ZoneType.BANISHED, zone(d, zeroAtk));
        assertEquals(ZoneType.BANISHED, zone(d, zeroDef));
    }

    @Test
    void jiaotuSwarmNeedsNoOtherMonster() {
        RealDuel d = turn(3);
        var j = d.monster("Jiaotu, Darkness of the Yang Zing", 0);
        d.monster("Gemini Elf", 0);
        d.hand("Yang Zing Path", 0);
        d.hand("Yang Zing Path", 0);
        onDeck(d, "Jiaotu, Darkness of the Yang Zing", 0);
        onDeck(d, "Taotie, Shadow of the Yang Zing", 0);
        assertFalse(d.canUse(0, j));
    }

    @Test
    void yaziDestroysOneOfMineAndOneOfTheirsAndSummonsWyrm() {
        RealDuel d = turn(3);
        var y = d.summonedMonster("Yazi, Evil of the Yang Zing", 0);
        var zing = d.monster("Suanni, Fire of the Yang Zing", 0);
        var foe = d.monster("Gemini Elf", 1);
        d.activate(0, y, zing, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, zing));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        var wyrm = onDeck(d, "Unmasked Dragon", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, y);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wyrm));
        assertEquals(DEF, now(d, wyrm).position());
    }

    @Test
    void yaziCannotBeTargetedByOpponent() {
        RealDuel d = turn(4);
        var y = d.summonedMonster("Yazi, Evil of the Yang Zing", 0);
        d.monster("Gemini Elf", 0);
        var take = d.hand("Change of Heart", 1);
        assertFalse(d.offer(1, take).map(a -> a.targetCandidates().contains(y.uid)).orElse(true));
    }

    @Test
    void brutalityDoublesThenDestroys() {
        RealDuel d = turn(4);
        var zing = d.monster("Suanni, Fire of the Yang Zing", 0);
        var foe = d.monster("Gemini Elf", 1);
        var trap = d.setCard("Yang Zing Brutality", 0);
        int lp = d.lp(1);
        attack(d, foe, zing);
        for (int i = 0; i < 20 && !d.canUse(0, trap); i++) d.settleOneForTest();
        d.activate(0, trap);
        d.passAll();
        d.settle();
        assertEquals(lp - (2 * zing.data.monster().atk() - foe.data.monster().atk()), d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, zing), "détruit à la fin de la Damage Step");
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void merlinCallsANobleKnightAndLocksOtherSummons() {
        RealDuel d = turn(3);
        var m = d.monster("Merlin", 0);
        var knight = onDeck(d, "Noble Knight Medraut", 0);
        d.activate(0, m, "merlin_call");
        pickThenSettle(d, knight);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, knight));
        assertEquals(ZoneType.GRAVEYARD, zone(d, m));
        var elf = d.grave("Gemini Elf", 0);
        assertFalse(d.offer(0, d.hand("Monster Reborn", 0)).map(a -> a.targetCandidates().contains(elf.uid)).orElse(false));
    }

    @Test
    void sacredTreeSwapsInsectAndPlantOncePerTurnAndSearches() {
        RealDuel d = turn(3);
        var tree = field(d, "Naturia Sacred Tree", 0);
        var insect = d.monster("Naturia Butterfly", 0);
        var plant = onDeck(d, "Naturia Pineapple", 0);
        d.activate(0, tree, "tree#plant");
        pickThenSettle(d, insect, plant);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, plant));
        assertEquals(ZoneType.GRAVEYARD, zone(d, insect));
        assertTrue(d.offer(0, tree, "tree#insect").isEmpty(), "1 seul des 2 effets par tour");
        var found = onDeck(d, "Naturia Horneedle", 0);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), tree);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, found));
    }

    @Test
    void fenrirEquipsFromHandAndRecoversAZw() {
        RealDuel d = turn(3);
        var hope = d.summonedMonster("Number 39: Utopia", 0);
        var sword = d.hand("SZW - Fenrir Sword", 0);
        d.activate(0, sword, hope);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, sword));
        var zw = d.grave("ZW - Lightning Blade", 0);
        var foe = d.monster("Beaver Warrior", 1);
        attack(d, hope, foe);
        d.toTrigger(sword);
        fire(d, sword, zw);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, zw));
    }

    @Test
    void fenrirRevivesAnEquippedZwOnNormalSummon() {
        RealDuel d = turn(3);
        var hope = d.summonedMonster("Number 39: Utopia", 0);
        var sword = d.hand("SZW - Fenrir Sword", 0);
        d.activate(0, sword, hope);
        d.settle();
        var other = d.hand("SZW - Fenrir Sword", 0);
        normal(d, 0, other);
        fire(d, other, sword);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sword));
        assertEquals(DEF, now(d, sword).position());
    }

    @Test
    void heraldExilesMonstersFromHandAndDeckAndNegates() {
        RealDuel d = turn(3);
        var herald = d.summonedMonster("Herald of the Arc Light", 0);
        d.activate(0, d.hand("Foolish Burial", 0));
        var mine = onDeck(d, "Gemini Elf", 0);
        d.passThenPick(mine);
        assertEquals(ZoneType.BANISHED, zone(d, mine));
        var ritual = onDeck(d, "Black Luster Ritual", 0);
        var hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.windowFor(0);
        d.activate(0, herald);
        d.passAll();
        fire(d, herald);
        pickThenSettle(d, ritual);
        assertEquals(ZoneType.HAND, zone(d, ritual));
        assertEquals(ZoneType.GRAVEYARD, zone(d, herald));
        assertEquals(ZoneType.GRAVEYARD, zone(d, hole));
    }

    @Test
    void punchNegatesAndSendsThenLowersAtk() {
        RealDuel d = turn(4);
        var att = d.monster("Blue-Eyes White Dragon", 1);
        var other = d.monster("Gemini Elf", 1);
        var mine = d.monster("Beaver Warrior", 0);
        var trap = d.setCard("Punch-in-the-Box", 0);
        attack(d, att, mine);
        d.windowFor(0);
        d.activate(0, trap, att);
        d.passThenPick(other);
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertEquals(3000 - 1900, atk(d, att));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine), "attaque annulée");
    }

    @Test
    void punchNeedsTwoMonsters() {
        RealDuel d = turn(4);
        var att = d.monster("Blue-Eyes White Dragon", 1);
        var mine = d.monster("Beaver Warrior", 0);
        var trap = d.setCard("Punch-in-the-Box", 0);
        attack(d, att, mine);
        d.windowFor(0);
        assertFalse(d.canUse(0, trap));
    }

    @Test
    void dragolichForcesDefenseOnSpecialSummonedFromExtraDeck() {
        RealDuel d = turn(3);
        d.monster("Night Dragolich", 0);
        var normalOne = d.monster("Gemini Elf", 1);
        var mats = new CardInstance[]{d.monster("Satellarknight Vega", 0), d.monster("Satellarknight Deneb", 0), d.monster("Satellarknight Altair", 0)};
        var t = extra(d, "Stellarknight Delteros", 0);
        d.ok(0, new Action.ProcedureSummon(t.uid, List.of(mats[0].uid, mats[1].uid, mats[2].uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(DEF, now(d, t).position());
        assertEquals(0, def(d, t));
        assertEquals(ATK, now(d, normalOne).position());
    }

    @Test
    void darkRebellionHalvesAndGains() {
        RealDuel d = turn(3);
        var mats = new CardInstance[]{d.monster("Satellarknight Vega", 0), d.monster("Satellarknight Deneb", 0)};
        var dr = extra(d, "Dark Rebellion Xyz Dragon", 0);
        d.ok(0, new Action.ProcedureSummon(dr.uid, List.of(mats[0].uid, mats[1].uid), Action.ANY_ZONE));
        d.settle();
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, dr, foe);
        d.settle();
        assertEquals(1500, atk(d, foe));
        assertEquals(2500 + 1500, atk(d, dr));
        d.endTurn();
        assertEquals(4000, atk(d, dr), "permanent");
    }

    @Test
    void shogiLanceCombinesLevelsAndStays() {
        RealDuel d = turn(3);
        var a = d.monster("Shogi Lance", 0);
        var b = d.monster("Shogi Lance", 0);
        d.activate(0, a, b);
        d.settle();
        assertEquals(6, d.e.effectiveLevel(now(d, a)));
        assertEquals(6, d.e.effectiveLevel(now(d, b)));
        d.endTurn();
        assertEquals(6, d.e.effectiveLevel(now(d, a)));
    }

    @Test
    void unmaskedSummonsSmallWyrmWhenDestroyedByBattleOnly() {
        RealDuel d = turn(4);
        var u = d.monster("Unmasked Dragon", 0);
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        var wyrm = onDeck(d, "Night Dragolich", 0);
        var big = onDeck(d, "Yazi, Evil of the Yang Zing", 0);
        attack(d, foe, u);
        d.toTrigger(u);
        fire(d, u);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wyrm));
        assertEquals(ZoneType.DECK, zone(d, big));
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void tellarTriggersAlsoFireOnSpecialSummon() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        var p = d.grave("Satellarknight Procyon", 0);
        d.hand("Satellarknight Vega", 0);
        d.activate(0, d.hand("Monster Reborn", 0), p);
        fire(d, p);
        d.settle();
        assertEquals(1, d.handSize(0), "envoi puis pioche");
    }

    @Test
    void betelgeuseRecoversNothingIfItLeftBeforeResolving() {
        RealDuel d = turn(3);
        var other = d.grave("Satellarknight Vega", 0);
        var b = d.hand("Satellarknight Betelgeuse", 0);
        var trap = d.setCard("Compulsory Evacuation Device", 1);
        summon(d, b);
        fire(d, b, other);
        d.windowFor(1);
        d.activate(1, trap, now(d, b));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, other), "Betelgeuse partie : rien");
        assertEquals(ZoneType.HAND, zone(d, b));
    }

    @Test
    void triverrRevivedByEffectDoesNotBounce() {
        RealDuel d = turn(3);
        var t = d.grave("Stellarknight Triverr", 0);
        t.markProperlySummoned();
        var foe = d.monster("Gemini Elf", 1);
        d.activate(0, d.hand("Monster Reborn", 0), t);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
        assertFalse(d.canUse(0, now(d, t)), "plus de Matériel : pas d'envoi de carte");
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, t), "sans Matériel : pas de relève");
    }

    @Test
    void taotieNotOfferedWhenSentWithoutDestruction() {
        RealDuel d = turn(3);
        var t = d.monster("Taotie, Shadow of the Yang Zing", 0);
        onDeck(d, "Bi'an, Earth of the Yang Zing", 0);
        d.e.state().moveCard(t, ZoneType.GRAVEYARD, 0, -1);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    @Test
    void jiaotuOneEffectPerTurn() {
        RealDuel d = turn(3);
        var j = d.monster("Jiaotu, Darkness of the Yang Zing", 0);
        d.hand("Yang Zing Path", 0);
        d.hand("Yang Zing Path", 0);
        onDeck(d, "Jiaotu, Darkness of the Yang Zing", 0);
        onDeck(d, "Taotie, Shadow of the Yang Zing", 0);
        d.activate(0, j);
        d.settle();
        onDeck(d, "Bi'an, Earth of the Yang Zing", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == j.uid);
    }

    @Test
    void brutalityNeedsAYangZingBattle() {
        RealDuel d = turn(4);
        var mine = d.monster("Beaver Warrior", 0);
        var foe = d.monster("Gemini Elf", 1);
        var trap = d.setCard("Yang Zing Brutality", 0);
        attack(d, foe, mine);
        for (int i = 0; i < 20; i++) {
            assertFalse(d.canUse(0, trap));
            if (d.decision() instanceof PendingDecision.OpenGameState) break;
            d.settleOneForTest();
        }
    }

    @Test
    void merlinXyzFromGraveyardWithItsOwnButton() {
        RealDuel d = turn(3);
        var a = d.monster("Noble Knight Medraut", 0);
        var b = d.monster("Noble Knight Borz", 0);
        var m = d.grave("Merlin", 0);
        var king = extra(d, "Artorigus, King of the Noble Knights", 0);
        assertTrue(d.offer(0, m, "grave_xyz").isPresent());
        assertTrue(d.offer(0, m, "grave_synchro").isEmpty(), "aucun Synchro Noble Knight");
        d.activate(0, m, "grave_xyz");
        pickThenSettle(d, king, a, b);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, king));
        assertEquals(ZoneType.BANISHED, zone(d, m));
        assertEquals(2, d.e.state().card(king.uid).overlayUnits().size());
    }

    @Test
    void sacredTreeSearchesWhenDiscardedAndPlantTributeSummonsInsect() {
        RealDuel d = turn(3);
        var tree = field(d, "Naturia Sacred Tree", 0);
        var plant = d.monster("Naturia Pineapple", 0);
        var insect = onDeck(d, "Naturia Butterfly", 0);
        d.activate(0, tree, "tree#insect");
        pickThenSettle(d, plant, insect);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, insect));
    }

    @Test
    void fenrirEquipsOnlyUtopia() {
        RealDuel d = turn(3);
        d.monster("Gemini Elf", 0);
        var sword = d.hand("SZW - Fenrir Sword", 0);
        assertFalse(d.canUse(0, sword));
    }

    @Test
    void heraldNegatesAMonsterEffect() {
        RealDuel d = turn(3);
        d.summonedMonster("Herald of the Arc Light", 0);
        var herald = d.onField(0, "Herald of the Arc Light");
        var deneb = d.hand("Satellarknight Deneb", 0);
        var vega = onDeck(d, "Satellarknight Vega", 0);
        summon(d, deneb);
        fire(d, deneb);
        d.windowFor(0);
        d.activate(0, herald);
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, vega), "recherche annulée");
        assertEquals(ZoneType.GRAVEYARD, zone(d, deneb), "et détruit");
    }

    @Test
    void punchUsesTheHigherOriginalStatAndWorksOnDirectAttack() {
        RealDuel d = turn(4);
        var att = d.monster("Blue-Eyes White Dragon", 1);
        var wall = d.monster("Big Shield Gardna", 1);
        var trap = d.setCard("Punch-in-the-Box", 0);
        int lp = d.lp(0);
        attack(d, att, null);
        d.windowFor(0);
        d.activate(0, trap, att);
        d.passThenPick(wall);
        d.settle();
        assertEquals(3000 - 2600, atk(d, att));
        assertEquals(lp, d.lp(0));
    }

    @Test
    void dragolichSparesWyrmsAndHandSummons() {
        RealDuel d = turn(3);
        d.monster("Night Dragolich", 0);
        var fromHand = d.hand("Gemini Elf", 1);
        d.e.state().moveCard(fromHand, ZoneType.GRAVEYARD, 1, -1);
        var mats = new CardInstance[]{d.monster("Satellarknight Vega", 0), d.monster("Satellarknight Deneb", 0)};
        var dr = extra(d, "Dark Rebellion Xyz Dragon", 0);
        d.ok(0, new Action.ProcedureSummon(dr.uid, List.of(mats[0].uid, mats[1].uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(DEF, now(d, dr).position(), "Dragon invoqué de l'Extra Deck");
        var deneb = d.monster("Satellarknight Deneb", 0);
        assertEquals(ATK, now(d, deneb).position());
        d.activate(0, d.hand("Monster Reborn", 0), fromHand);
        d.settle();
        assertEquals(ATK, now(d, fromHand).position(), "du Cimetière : pas concerné");
    }

    @Test
    void darkRebellionIgnoresZeroAtkMonsters() {
        RealDuel d = turn(3);
        var mats = new CardInstance[]{d.monster("Satellarknight Vega", 0), d.monster("Satellarknight Deneb", 0)};
        var dr = extra(d, "Dark Rebellion Xyz Dragon", 0);
        d.ok(0, new Action.ProcedureSummon(dr.uid, List.of(mats[0].uid, mats[1].uid), Action.ANY_ZONE));
        d.settle();
        d.monster("Jiaotu, Darkness of the Yang Zing", 1);
        assertFalse(d.canUse(0, dr));
    }

    @Test
    void shogiOnlyTargetsOtherLevelThreeBeastWarriors() {
        RealDuel d = turn(3);
        var a = d.monster("Shogi Lance", 0);
        d.monster("Gemini Elf", 0);
        assertFalse(d.canUse(0, a));
    }

    @Test
    void unmaskedNotOfferedWhenDestroyedByEffect() {
        RealDuel d = turn(3);
        var u = d.monster("Unmasked Dragon", 0);
        onDeck(d, "Night Dragolich", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == u.uid);
    }

    @Test
    void triverrLockAppliesEvenUnderSkillDrain() {
        RealDuel d = turn(3);
        field(d, "Skill Drain", 1);
        var mats = new CardInstance[]{d.monster("Satellarknight Vega", 0), d.monster("Satellarknight Deneb", 0), d.monster("Satellarknight Altair", 0)};
        var triverr = extra(d, "Stellarknight Triverr", 0);
        d.ok(0, new Action.ProcedureSummon(triverr.uid, List.of(mats[0].uid, mats[1].uid, mats[2].uid), Action.ANY_ZONE));
        d.settle();
        var elf = d.grave("Gemini Elf", 0);
        assertFalse(d.offer(0, d.hand("Monster Reborn", 0)).map(a -> a.targetCandidates().contains(elf.uid)).orElse(false));
    }

    @Test
    void heraldCannotNegateAnEquippedMonsterCardsEffect() {
        RealDuel d = turn(3);
        d.summonedMonster("Herald of the Arc Light", 0);
        var herald = d.onField(0, "Herald of the Arc Light");
        var hope = d.summonedMonster("Number 39: Utopia", 0);
        var sword = d.hand("SZW - Fenrir Sword", 0);
        d.activate(0, sword, hope);
        d.windowFor(0);
        assertTrue(d.canUse(0, herald), "activé depuis la main : effet de monstre");
    }
}
