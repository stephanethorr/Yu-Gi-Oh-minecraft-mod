package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.LinkArrow;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelState;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.ExtraDeckZones;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.SummonMechanicsTest.*;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Zones Monstre Extra, placement depuis l'Extra Deck (Master Rule 5 / 2020) et zones Pendule (étape 9b-3). */
class ExtraZonesTest {

    static final CardData LINK_DOWN = mon(72_001L, stats(MonsterFrame.LINK, Set.of(), 0, 0, 1, Set.of(LinkArrow.BOTTOM), 0, List.of(), 1));
    static final CardData LINK_UP = mon(72_002L, stats(MonsterFrame.LINK, Set.of(), 0, 0, 1, Set.of(LinkArrow.TOP), 0, List.of(), 1));
    static final CardData PENDULUM = mon(72_003L, stats(MonsterFrame.PENDULUM, Set.of(), 4, 0, 0, Set.of(), 2, List.of(), 0));
    static final CardData DARK_HOLE = CardData.spell(53129443L, "Dark Hole", com.ygocraft.engine.card.SpellType.NORMAL, "");
    static final CardData FUSION_PEND = mon(72_004L, stats(MonsterFrame.FUSION, Set.of(MonsterAbility.PENDULUM), 7, 0, 0, Set.of(), 5, List.of(), 0));

    static CardInstance place(DuelState s, CardData d, int player, int seq) {
        CardInstance c = s.createCard(d, player, ZoneType.HAND);
        s.moveCard(c, ZoneType.MONSTER_ZONE, player, seq);
        c.setPosition(BattlePosition.FACE_UP_ATTACK);
        return c;
    }

    @Test
    void fusionPrefersMainZonesThenOneExtraMonsterZone() {
        DuelState s = new DuelState(8000);
        assertEquals(List.of(0, 1, 2, 3, 4, 5, 6), ExtraDeckZones.allowed(s, 0, FUSION, false));
        for (int i = 0; i < 5; i++) place(s, BEAVER_WARRIOR, 0, i);
        assertEquals(List.of(5, 6), ExtraDeckZones.allowed(s, 0, FUSION, false), "zones principales pleines : zone Monstre Extra");
        place(s, FUSION, 0, PlayerState.EMZ_LEFT);
        assertTrue(ExtraDeckZones.allowed(s, 0, FUSION, false).isEmpty(), "une seule zone Monstre Extra par joueur");
        // la zone 5 de P0 est la zone 6 de P1 : P1 ne peut prendre que l'autre
        assertFalse(s.emzFree(1, PlayerState.EMZ_RIGHT));
        assertTrue(s.emzFree(1, PlayerState.EMZ_LEFT));
        assertThrows(IllegalStateException.class, () -> place(s, FUSION, 1, PlayerState.EMZ_RIGHT), "case déjà occupée par l'adversaire");
        assertEquals(List.of(0, 1, 2, 3, 4, 5), ExtraDeckZones.allowed(s, 1, FUSION, false));
        assertEquals(6, s.player(0).monsters().size(), "les monstres des zones Extra comptent comme monstres du joueur");
    }

    @Test
    void linkMonstersNeedAnExtraMonsterZoneOrALinkedZone() {
        DuelState s = new DuelState(8000);
        assertEquals(List.of(5, 6), ExtraDeckZones.allowed(s, 0, LINK_DOWN, false), "sans flèche : zones Monstre Extra seulement");
        // Lien en zone Extra gauche (colonne 1) avec flèche vers le bas → pointe notre zone principale 1
        place(s, LINK_DOWN, 0, PlayerState.EMZ_LEFT);
        assertEquals(Set.of(1), ExtraDeckZones.linkedMainZones(s, 0));
        assertEquals(List.of(1), ExtraDeckZones.allowed(s, 0, LINK_DOWN, false), "zone pointée ; plus de zone Extra pour P0");
        // un Lien ADVERSE en zone Extra qui pointe « vers le haut » (vers nous) : il pointe aussi notre zone principale
        DuelState t = new DuelState(8000);
        place(t, LINK_UP, 1, PlayerState.EMZ_LEFT);                     // = notre zone Extra droite (colonne 3)
        assertEquals(Set.of(3), ExtraDeckZones.linkedMainZones(t, 0));
        assertEquals(List.of(3, 5), ExtraDeckZones.allowed(t, 0, LINK_DOWN, false), "la case Extra droite est prise par l'adversaire");
        // Pendule face recto venant de l'Extra Deck : n'importe quelle zone libre (Master Rule 3)
        assertEquals(List.of(0, 1, 2, 3, 4, 5), ExtraDeckZones.allowed(t, 0, FUSION_PEND, true));
        assertEquals(List.of(0, 1, 2, 3, 4, 5), ExtraDeckZones.allowed(t, 0, FUSION_PEND, false));
    }

    @Test
    void pendulumScalesAndPendulumMonstersReturnToTheExtraDeck() {
        CardScriptRegistry scripts = new CardScriptRegistry();
        LobScripts.registerAll(scripts);
        DuelEngine e = new DuelEngine(mapRepo(PENDULUM, BEAVER_WARRIOR, DARK_HOLE), scripts, DuelConfig.STANDARD, 1L);
        List<Long> deck = new java.util.ArrayList<>(java.util.Collections.nCopies(3, PENDULUM.id()));
        deck.add(DARK_HOLE.id());
        while (deck.size() < 40) deck.add(BEAVER_WARRIOR.id());
        e.start(new DuelDeck(deck, List.of()), deckOf(BEAVER_WARRIOR, 40), 0);
        CardInstance p1 = toHand(e, 0, PENDULUM), p2 = toHand(e, 0, PENDULUM);

        assertEquals(DuelEngine.E_NO_ZONE, e.submit(0, new Action.ActivatePendulumScale(p1.uid, 2)).errorKey(), "zones Pendule : à part, 5 et 6");
        assertTrue(e.submit(0, new Action.ActivatePendulumScale(p1.uid, PlayerState.PENDULUM_LEFT)).accepted()); resolveChain(e);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, p1.zone());
        assertTrue(p1.isFaceUp());
        assertEquals(DuelEngine.E_NO_ZONE, e.submit(0, new Action.ActivatePendulumScale(p2.uid, PlayerState.PENDULUM_LEFT)).errorKey());
        assertTrue(e.submit(0, new Action.ActivatePendulumScale(p2.uid, PlayerState.PENDULUM_RIGHT)).accepted()); resolveChain(e);
        assertEquals(2, e.state().player(0).pendulumScales().size());
        assertEquals(DuelEngine.E_INVALID_CARD, e.submit(0, new Action.ActivatePendulumScale(
                e.state().player(0).hand().stream().filter(c -> c.data.id() == BEAVER_WARRIOR.id()).findFirst().orElseThrow().uid,
                PlayerState.PENDULUM_LEFT)).errorKey(), "pas un monstre Pendule");

        // le Pendule détruit (Dark Hole) part face recto dans l'Extra Deck, pas au Cimetière
        CardInstance onField = toHand(e, 0, PENDULUM);
        CardInstance hole = toHand(e, 0, DARK_HOLE);
        assertTrue(e.submit(0, new Action.NormalSummon(onField.uid, List.of())).accepted());
        assertTrue(e.submit(1, new Action.Pass()).accepted());
        onField.setFaceUp(false);                                        // comme Posé : arrive quand même face recto
        assertTrue(e.submit(0, new Action.Activate(hole.uid, "activate", List.of())).accepted(), "Dark Hole");
        assertTrue(e.submit(1, new Action.Pass()).accepted());
        assertTrue(e.submit(0, new Action.Pass()).accepted());
        assertEquals(ZoneType.EXTRA_DECK, onField.zone(), "monstre Pendule détruit → Extra Deck face recto");
        assertTrue(onField.isFaceUp());
        assertEquals(List.of(onField.uid), e.viewFor(1).cards().stream()
                .filter(c -> c.zone() == ZoneType.EXTRA_DECK && c.controller() == 0).map(c -> c.uid()).toList(),
                "l'adversaire ne voit que les Pendules face recto de l'Extra Deck");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, p1.zone(), "les Échelles ne sont pas des monstres : Dark Hole ne les touche pas");
    }

    private static void resolveChain(DuelEngine e) {
        while (!e.state().chain().isEmpty()) e.submit(e.state().priorityPlayer(), new Action.Pass());
    }
}
