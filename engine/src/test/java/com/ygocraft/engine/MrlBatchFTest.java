package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.MrdBatchATest.*;
import static com.ygocraft.engine.MrdBatchBTest.drain;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Spell Ruler (MRL), lot F (vrais IDs). */
class MrlBatchFTest {
    static CardData mon(long id, String name, int atk, int def) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.LIGHT, MonsterRace.THUNDER, 3, atk, def), "");
    }

    static final CardData ELECTRIC_SNAKE = mon(11324436L, "Electric Snake", 800, 900);
    static final CardData AMEBA = mon(95174353L, "Ameba", 300, 350);
    static final CardData BANISHER = mon(61528025L, "Banisher of the Light", 100, 2000);
    static final CardData BELL = mon(20228463L, "Ceremonial Bell", 0, 1850);
    static final CardData JIGEN = mon(90020065L, "Jigen Bakudan", 200, 1000);
    static final CardData CONFISCATION = CardData.spell(17375316L, "Confiscation", SpellType.NORMAL, "");
    static final CardData SNATCH = CardData.spell(45986603L, "Snatch Steal", SpellType.EQUIP, "");
    static final CardData MST = CardData.spell(5318639L, "Mystical Space Typhoon", SpellType.QUICK_PLAY, "");
    static final CardData CIRCLE = CardData.trap(18807108L, "Spellbinding Circle", TrapType.CONTINUOUS, "");
    static final CardData DARK_HOLE = CardData.spell(53129443L, "Dark Hole", SpellType.NORMAL, "");
    static final CardData BIG = CardData.monster(31L, "Big", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.FIRE,
            MonsterRace.WARRIOR, 4, 1800, 1000), "");

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        MrlScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(ELECTRIC_SNAKE, AMEBA, BANISHER, BELL, JIGEN, CONFISCATION, SNATCH, MST, CIRCLE, DARK_HOLE, BIG,
                BEAVER_WARRIOR), s, DuelConfig.STANDARD, 11L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static CardInstance inHand(DuelEngine e, CardData d, int p) { return e.state().createCard(d, p, ZoneType.HAND); }

    static void activate(DuelEngine e, int p, CardInstance c, List<Integer> targets) {
        var r0 = e.submit(p, new Action.Activate(c.uid, "activate", targets));
        assertTrue(r0.accepted(), () -> "activation de " + c.data.name() + " refusée : " + r0.errorKey() + " ; décision " + e.pendingDecision()
                + " ; phase " + e.state().phase() + " ; zone " + c.zone() + " faceUp " + c.isFaceUp() + " placé " + c.turnPlaced() + " tour " + e.state().turnNumber());
        for (int i = 0; i < 40; i++) {
            PendingDecision d = e.pendingDecision();
            if (d instanceof PendingDecision.SelectCards x && x.candidates().stream().anyMatch(u -> e.state().card(u) != null
                    && e.state().card(u).data.id() == ELECTRIC_SNAKE.id()))
                ok(e.submit(x.player(), new Action.Select(x.candidates().stream()
                        .filter(u -> e.state().card(u).data.id() == ELECTRIC_SNAKE.id()).limit(1).toList())));
            else if (d instanceof PendingDecision.SelectCards x) ok(e.submit(x.player(), new Action.Select(x.candidates().subList(0, x.min()))));
            else if (d instanceof PendingDecision.PlaceTrigger t)
                ok(e.submit(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), t.trigger().targetCandidates().subList(0, t.trigger().minTargets()))));
            else if (d instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else break;
        }
    }

    /** Avance jusqu'à {@code phase} du tour {@code turn} (fenêtres passées, déclencheurs activés). */
    static void advanceTo(DuelEngine e, int turn, com.ygocraft.engine.phase.Phase phase) {
        for (int i = 0; i < 200; i++) {
            PendingDecision d = e.pendingDecision();
            boolean there = e.state().turnNumber() == turn && e.state().phase() == phase;
            if (there && (d instanceof PendingDecision.OpenGameState
                    || (d instanceof PendingDecision.RespondWindow w && w.player() == e.state().turnPlayer()))) return;
            if (d instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else if (d instanceof PendingDecision.PlaceTrigger t) ok(e.submit(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), t.trigger().targetCandidates().subList(0, t.trigger().minTargets()))));
            else if (d instanceof PendingDecision.SelectCards x) ok(e.submit(x.player(), new Action.Select(x.candidates().subList(0, x.min()))));
            else if (d instanceof PendingDecision.DiscardExcess x) ok(e.submit(x.player(), new Action.Discard(x.handUids().subList(0, x.count()))));
            else ok(e.submit(e.state().turnPlayer(), new Action.NextPhase()));
        }
        fail("phase " + phase + " du tour " + turn + " jamais atteinte");
    }

    @Test
    void electricSnakeDrawsTwoWhenTheOpponentMakesItBeDiscarded() {
        DuelEngine e = engine();
        CardInstance snake = inHand(e, ELECTRIC_SNAKE, 1);
        int hand = e.state().player(1).hand().size();
        activate(e, 0, inHand(e, CONFISCATION, 0), List.of());
        assertEquals(ZoneType.GRAVEYARD, snake.zone(), "Electric Snake défaussée par Confiscation");
        assertEquals(hand - 1 + 2, e.state().player(1).hand().size(), "puis son propriétaire pioche 2 cartes");
    }

    @Test
    void snatchStealTakesControlAndGivesItBackAmebaHurtsTheNewController() {
        DuelEngine e = engine();
        CardInstance ameba = put(e, AMEBA, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance snatch = inHand(e, SNATCH, 0);
        activate(e, 0, snatch, List.of(ameba.uid));
        assertEquals(0, ameba.controller(), "Snatch Steal : contrôle pris");
        assertEquals(8000 - 2000, e.state().player(0).lifePoints(), "Ameba : 2000 de dommages au nouveau contrôleur");
        activate(e, 0, inHand(e, MST, 0), List.of(snatch.uid));
        assertEquals(ZoneType.GRAVEYARD, snatch.zone());
        assertEquals(1, ameba.controller(), "Snatch Steal détruite : le monstre revient à son propriétaire");
    }

    @Test
    void spellbindingCircleLocksTheMonsterAndBanisherBanishesInsteadOfTheGraveyard() {
        DuelEngine e = engine();
        CardInstance target = put(e, BIG, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance circle = put(e, CIRCLE, 0, ZoneType.SPELL_TRAP_ZONE, 0);
        circle.setFaceUp(false);                                        // Piège posé (face verso)
        activate(e, 0, circle, List.of(target.uid));
        // tour de l'adversaire : ni changement de position ni attaque
        advanceTo(e, 2, com.ygocraft.engine.phase.Phase.MAIN1);
        assertFalse(e.submit(1, new Action.ChangePosition(target.uid)).accepted(), "position figée");
        advanceTo(e, 2, com.ygocraft.engine.phase.Phase.BATTLE);
        assertFalse(e.submit(1, new Action.DeclareAttack(target.uid, Action.DeclareAttack.DIRECT)).accepted(), "ne peut pas attaquer");
        advanceTo(e, 2, com.ygocraft.engine.phase.Phase.MAIN2);
        put(e, BANISHER, 1, ZoneType.MONSTER_ZONE, 1);
        activate(e, 1, inHand(e, DARK_HOLE, 1), List.of());
        assertEquals(ZoneType.BANISHED, target.zone(), "Banisher of the Light : banni au lieu du Cimetière");
        // Banisher, détruit en même temps par Dark Hole, n'est plus là quand Spellbinding Circle est détruite ensuite
        assertEquals(ZoneType.GRAVEYARD, circle.zone(), "Spellbinding Circle détruite avec son monstre");
    }

    @Test
    void ceremonialBellRevealsHandsAndJigenBakudanBlowsUp() {
        DuelEngine e = engine();
        put(e, BELL, 1, ZoneType.MONSTER_ZONE, 0);
        assertTrue(e.viewFor(0).cards().stream().filter(c -> c.zone() == ZoneType.HAND && c.controller() == 1).noneMatch(c -> c.hidden()),
                "Ceremonial Bell : la main adverse est visible");
        DuelEngine f = engine();
        CardInstance jigen = put(f, JIGEN, 0, ZoneType.MONSTER_ZONE, 0);
        jigen.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        put(f, BIG, 0, ZoneType.MONSTER_ZONE, 1);
        put(f, BIG, 0, ZoneType.MONSTER_ZONE, 2);
        ok(f.submit(0, new Action.FlipSummon(jigen.uid)));
        drain(f);
        advanceTo(f, 3, com.ygocraft.engine.phase.Phase.STANDBY);     // la fenêtre de Standby Phase s'ouvre pour Jigen
        assertEquals(com.ygocraft.engine.phase.Phase.STANDBY, f.state().phase(), "le moteur s'arrête en Standby Phase");
        var rb = f.submit(0, new Action.Activate(jigen.uid, "blast", List.of()));
        assertTrue(rb.accepted(), () -> "Jigen : " + rb.errorKey() + " ; " + f.pendingDecision() + " ; flow " + f.state().phase());
        drain(f);
        assertEquals(0, f.state().player(0).monsters().size(), "tous vos monstres détruits");
        assertEquals(8000 - 1800, f.state().player(1).lifePoints(), "moitié des 3600 ATK détruites");
    }
}
