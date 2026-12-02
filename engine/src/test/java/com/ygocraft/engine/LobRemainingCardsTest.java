package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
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
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Dernières cartes à effet du LOB (étape 10), avec leurs vrais IDs. */
class LobRemainingCardsTest {

    static CardData normal(long id, String name, MonsterRace race, int level, int atk, int def) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.FIRE, race, level, atk, def), "");
    }

    static final CardData POLY = CardData.spell(24094653L, "Polymerization", SpellType.NORMAL, "");
    static final CardData FLAME_MANIPULATOR = normal(34460851L, "Flame Manipulator", MonsterRace.SPELLCASTER, 3, 900, 1000);
    static final CardData MASAKI = normal(44287299L, "Masaki the Legendary Swordsman", MonsterRace.WARRIOR, 4, 1100, 1100);
    static final CardData FLAME_SWORDSMAN = CardData.monster(45231177L, "Flame Swordsman",
            new MonsterData(MonsterFrame.FUSION, Set.of(), Attribute.FIRE, MonsterRace.WARRIOR, 5, 1800, 1600,
                    0, 0, Set.of(), 0, List.of(34460851L, 44287299L), 0), "");
    static final CardData SWORDS = CardData.spell(72302403L, "Swords of Revealing Light", SpellType.NORMAL, "");
    static final CardData JAR = CardData.trap(50045299L, "Dragon Capture Jar", TrapType.CONTINUOUS, "");
    static final CardData TWO_PRONGED = CardData.trap(83887306L, "Two-Pronged Attack", TrapType.NORMAL, "");
    static final CardData BLUE_EYES = normal(89631139L, "Blue-Eyes White Dragon", MonsterRace.DRAGON, 8, 3000, 2500);
    static final CardData EXODIA = CardData.monster(33396948L, "Exodia the Forbidden One",
            new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.DARK, MonsterRace.SPELLCASTER, 3, 1000, 1000), "");
    static final List<CardData> PIECES = List.of(normal(8124921L, "Right Leg", MonsterRace.SPELLCASTER, 1, 200, 300),
            normal(44519536L, "Left Leg", MonsterRace.SPELLCASTER, 1, 200, 300),
            normal(70903634L, "Right Arm", MonsterRace.SPELLCASTER, 1, 200, 300),
            normal(7902349L, "Left Arm", MonsterRace.SPELLCASTER, 1, 200, 300));


    static DuelDeck deck(List<CardData> cards) {
        List<Long> d = new ArrayList<>();
        for (CardData c : cards) d.add(c.id());
        while (d.size() < 40) d.add(BEAVER_WARRIOR.id());
        return new DuelDeck(d, List.of());
    }

    static void ok(SubmitResult r) { assertTrue(r.accepted(), () -> "rejected: " + r.errorKey()); }

    static CardInstance pick(DuelEngine e, int p, CardData d, ZoneType... zones) {
        for (ZoneType z : zones)
            for (CardInstance c : e.state().allCards())
                if (c.owner == p && c.zone() == z && c.data.id() == d.id()) return c;
        return null;
    }

    static CardInstance hand(DuelEngine e, int p, CardData d) {
        CardInstance c = pick(e, p, d, ZoneType.HAND, ZoneType.DECK);
        assertNotNull(c, d.name());
        if (c.zone() != ZoneType.HAND) e.state().moveCard(c, ZoneType.HAND, p, -1);
        return c;
    }

    static CardInstance field(DuelEngine e, int p, CardData d, int seq, BattlePosition pos) {
        CardInstance c = pick(e, p, d, ZoneType.DECK, ZoneType.HAND);
        assertNotNull(c, d.name());
        e.state().moveCard(c, ZoneType.MONSTER_ZONE, p, seq);
        c.setPosition(pos);
        return c;
    }


    /** Passe les fenêtres de réponse et fait les défausses de limite de main, jusqu'à un état ouvert. */
    static void settle(DuelEngine e) {
        for (int i = 0; i < 50; i++) {
            PendingDecision d = e.pendingDecision();
            if (d instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else if (d instanceof PendingDecision.DiscardExcess x)
                ok(e.submit(x.player(), new Action.Discard(x.handUids().subList(0, x.count()))));
            else return;
        }
    }
    static void resolve(DuelEngine e, int activator) {
        ok(e.submit(1 - activator, new Action.Pass()));
        ok(e.submit(activator, new Action.Pass()));
    }

    @Test
    void polymerizationAsksForTheFusionThenItsMaterials() {
        DuelEngine e = new DuelEngineBuilder().p0(POLY, FLAME_MANIPULATOR, MASAKI).extra0(FLAME_SWORDSMAN).build();
        CardInstance poly = hand(e, 0, POLY), fm = hand(e, 0, FLAME_MANIPULATOR);
        CardInstance masaki = field(e, 0, MASAKI, 0, BattlePosition.FACE_UP_ATTACK);    // un matériel en main, un sur le terrain
        CardInstance swordsman = pick(e, 0, FLAME_SWORDSMAN, ZoneType.EXTRA_DECK);
        ok(e.submit(0, new Action.Activate(poly.uid, "activate", List.of())));
        resolve(e, 0);
        PendingDecision.SelectCards q1 = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals(List.of(swordsman.uid), q1.candidates());
        ok(e.submit(0, new Action.Select(List.of(swordsman.uid))));
        PendingDecision.SelectCards q2 = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals(2, q2.min());
        ok(e.submit(0, new Action.Select(List.of(fm.uid, masaki.uid))));
        PendingDecision.SelectCards q3 = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision(), "position au choix");
        assertEquals("ygocraft.select.position", q3.promptKey());
        ok(e.submit(0, new Action.Select(List.of(1))));                    // option 1 = Défense
        assertEquals(ZoneType.MONSTER_ZONE, swordsman.zone(), "Flame Swordsman Invoqué par Fusion");
        assertEquals(BattlePosition.FACE_UP_DEFENSE, swordsman.position(), "en position de Défense, comme choisi");
        assertEquals(ZoneType.GRAVEYARD, fm.zone());
        assertEquals(ZoneType.GRAVEYARD, masaki.zone());
        assertEquals(ZoneType.GRAVEYARD, poly.zone());
    }

    @Test
    void polymerizationCannotBeActivatedWithoutMaterials() {
        DuelEngine e = new DuelEngineBuilder().p0(POLY, FLAME_MANIPULATOR).extra0(FLAME_SWORDSMAN).build();
        CardInstance poly = hand(e, 0, POLY);
        assertTrue(e.activatable(0).stream().noneMatch(a -> a.uid() == poly.uid), "Masaki manque : pas activable");
    }

    @Test
    void swordsStopAttacksForThreeOpponentTurnsThenLeave() {
        DuelEngine e = new DuelEngineBuilder().p0(SWORDS).p1(MYSTIC_HORSEMAN).build();
        CardInstance swords = hand(e, 0, SWORDS);
        CardInstance horseman = field(e, 1, MYSTIC_HORSEMAN, 0, BattlePosition.FACE_DOWN_DEFENSE);
        ok(e.submit(0, new Action.Activate(swords.uid, "activate", List.of())));
        resolve(e, 0);
        assertTrue(horseman.isFaceUp(), "les monstres adverses sont retournés face recto");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, swords.zone(), "la carte reste sur le Terrain");
        assertEquals(List.of(new com.ygocraft.engine.state.DuelView.Marker(swords.uid, com.ygocraft.engine.state.DuelView.Marker.TURNS_LEFT, 3)),
                e.viewFor(1).markersOf(swords.uid), "l'adversaire voit « 3 tours » sur Swords");
        horseman.setPosition(BattlePosition.FACE_UP_ATTACK);
        for (int opponentTurn = 1; opponentTurn <= 3; opponentTurn++) {
            ok(e.submit(0, new Action.NextPhase()));                   // fin de notre tour (tour 1 : Main 1 → fin)
            settle(e);
            if (opponentTurn == 1) {
                ok(e.submit(1, new Action.NextPhase()));               // Battle Phase adverse
                assertEquals(DuelEngine.E_CANNOT_ATTACK,
                        e.submit(1, new Action.DeclareAttack(horseman.uid, Action.DeclareAttack.DIRECT)).errorKey(),
                        "Swords : les monstres adverses ne peuvent pas attaquer");
                ok(e.submit(1, new Action.NextPhase()));
                ok(e.submit(1, new Action.NextPhase()));
            } else {
                for (int i = 0; i < 3; i++) ok(e.submit(1, new Action.NextPhase()));
            }
            settle(e);
            if (opponentTurn < 3) {
                assertEquals(ZoneType.SPELL_TRAP_ZONE, swords.zone(), "toujours là après " + opponentTurn + " tour(s) adverse(s)");
                assertEquals(3 - opponentTurn, e.viewFor(0).markersOf(swords.uid).getFirst().value(), "décompte des tours restants");
                ok(e.submit(0, new Action.NextPhase()));               // notre Main 1 → Battle
                ok(e.submit(0, new Action.NextPhase()));               // → Main 2
            }
        }
        assertEquals(ZoneType.GRAVEYARD, swords.zone(), "détruite à la fin du 3e tour adverse");
        assertTrue(e.viewFor(1).markersOf(swords.uid).isEmpty(), "plus de marqueur une fois au Cimetière");
    }

    @Test
    void dragonCaptureJarForcesDragonsIntoDefense() {
        DuelEngine e = new DuelEngineBuilder().p0(JAR).p1(BLUE_EYES).build();
        CardInstance jar = hand(e, 0, JAR);
        ok(e.submit(0, new Action.SetSpellTrap(jar.uid)));
        ok(e.submit(0, new Action.NextPhase()));                         // → tour 2 (adverse)
        CardInstance bewd = field(e, 1, BLUE_EYES, 0, BattlePosition.FACE_UP_ATTACK);
        bewd.setTurnPlaced(1);
        settle(e);
        PendingDecision.OpenGameState open = assertInstanceOf(PendingDecision.OpenGameState.class, e.pendingDecision());
        assertEquals(1, open.player());
        ok(e.submit(1, new Action.NextPhase()));                         // Battle : fenêtre de début de Battle Phase (Jar activable)
        PendingDecision.RespondWindow w = assertInstanceOf(PendingDecision.RespondWindow.class, e.pendingDecision());
        ok(e.submit(w.player(), new Action.Pass()));
        ok(e.submit(0, new Action.Activate(jar.uid, "activate", List.of())));
        resolve(e, 0);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, bewd.position(), "Dragon passé en défense");
        while (e.pendingDecision() instanceof PendingDecision.RespondWindow rw) ok(e.submit(rw.player(), new Action.Pass()));
        assertEquals(DuelEngine.E_CANNOT_ATTACK, e.submit(1, new Action.DeclareAttack(bewd.uid, Action.DeclareAttack.DIRECT)).errorKey());
        ok(e.submit(1, new Action.NextPhase()));                         // Main 2
        assertEquals(DuelEngine.E_INVALID_CARD, e.submit(1, new Action.ChangePosition(bewd.uid)).errorKey(), "position bloquée");
    }

    @Test
    void twoProngedAttackTargetsTwoOfMineAndOneOfTheirs() {
        DuelEngine e = new DuelEngineBuilder().p0(TWO_PRONGED, BEAVER_WARRIOR).p1(MYSTIC_HORSEMAN).build();
        CardInstance trap = hand(e, 0, TWO_PRONGED);
        CardInstance a = field(e, 0, BEAVER_WARRIOR, 0, BattlePosition.FACE_UP_ATTACK);
        CardInstance b = field(e, 0, BEAVER_WARRIOR, 1, BattlePosition.FACE_UP_ATTACK);
        CardInstance h = field(e, 1, MYSTIC_HORSEMAN, 0, BattlePosition.FACE_UP_ATTACK);
        ok(e.submit(0, new Action.SetSpellTrap(trap.uid)));
        ok(e.submit(0, new Action.NextPhase()));
        // tour adverse : le piège est activable dès la Draw Phase (fenêtre de phase)
        PendingDecision.RespondWindow w = assertInstanceOf(PendingDecision.RespondWindow.class, e.pendingDecision());
        if (w.player() == 1) ok(e.submit(1, new Action.Pass()));
        assertFalse(e.submit(0, new Action.Activate(trap.uid, "activate", List.of(a.uid, h.uid, b.uid == 0 ? a.uid : h.uid))).accepted(),
                "ciblage invalide refusé");
        assertFalse(e.submit(0, new Action.Activate(trap.uid, "activate", List.of(a.uid, h.uid))).accepted(), "il faut 3 cibles");
        ok(e.submit(0, new Action.Activate(trap.uid, "activate", List.of(a.uid, b.uid, h.uid))));     // 2 à moi + 1 adverse
        resolve(e, 0);
        assertEquals(ZoneType.GRAVEYARD, a.zone());
        assertEquals(ZoneType.GRAVEYARD, b.zone());
        assertEquals(ZoneType.GRAVEYARD, h.zone());
    }

    @Test
    void exodiaWinsWhenAllFivePiecesAreInHand() {
        List<CardData> p0 = new ArrayList<>(PIECES);
        p0.add(EXODIA);
        DuelEngine e = new DuelEngineBuilder().p0(p0.toArray(CardData[]::new)).build();
        // main contrôlée : seulement les 4 pièces (le reste retourne au deck)
        java.util.Set<Long> pieceIds = new java.util.HashSet<>();
        for (CardData piece : PIECES) pieceIds.add(piece.id());
        for (CardInstance c : e.state().player(0).hand())
            if (!pieceIds.contains(c.data.id())) e.state().moveCard(c, ZoneType.DECK, 0, -1);
        for (CardData piece : PIECES) hand(e, 0, piece);
        assertFalse(e.state().isOver(), "4 pièces seulement");
        CardInstance head = pick(e, 0, EXODIA, ZoneType.DECK, ZoneType.HAND);
        e.state().moveCard(head, ZoneType.DECK, 0, 0);                    // au-dessus du deck
        ok(e.submit(0, new Action.NextPhase()));                          // fin du tour 1
        settle(e);
        for (int i = 0; i < 3; i++) ok(e.submit(1, new Action.NextPhase()));
        // tour 3 : P0 pioche Exodia (dessus du deck) → victoire immédiate
        assertTrue(e.state().isOver());
        assertEquals(0, e.state().winner());
        assertEquals("exodia", e.state().endReason(), "raison propre à Exodia (animation côté client)");
        assertEquals(Phase.DRAW, e.state().phase());
    }

    /** Petit constructeur de duel pour ces tests (graine fixe). */
    static final class DuelEngineBuilder {
        List<CardData> p0 = List.of(), extra0 = List.of(), p1 = List.of();
        DuelEngineBuilder p0(CardData... c) { p0 = List.of(c); return this; }
        DuelEngineBuilder extra0(CardData... c) { extra0 = List.of(c); return this; }
        DuelEngineBuilder p1(CardData... c) { p1 = List.of(c); return this; }
        DuelEngine build() {
            CardScriptRegistry s = new CardScriptRegistry();
            LobScripts.registerAll(s);
            List<CardData> all = new ArrayList<>(List.of(POLY, FLAME_MANIPULATOR, MASAKI, FLAME_SWORDSMAN, SWORDS, JAR, TWO_PRONGED,
                    BLUE_EYES, EXODIA, BEAVER_WARRIOR, MYSTIC_HORSEMAN));
            all.addAll(PIECES);
            DuelEngine e = new DuelEngine(mapRepo(all.toArray(CardData[]::new)), s, DuelConfig.STANDARD, 11L);
            e.start(new DuelDeck(deck(p0).main(), extra0.stream().map(CardData::id).toList()), deck(p1), 0);
            return e;
        }
    }
}
