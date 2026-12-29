package com.ygocraft.engine.summon;

import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.LinkArrow;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelState;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Zones où un monstre peut arriver depuis l'Extra Deck (Master Rule 5, révision d'avril 2020 ; Pendules : Master Rule 3) :
 * <ul>
 *   <li>Fusion, Synchro, Xyz et Pendule face recto : n'importe quelle zone Monstre principale libre, ou une zone Monstre Extra ;</li>
 *   <li>Lien : une zone Monstre Extra, ou une zone principale
 *       pointée par un monstre Lien (de l'un ou l'autre joueur) ;</li>
 *   <li>un joueur ne peut occuper qu'UNE zone Monstre Extra (les deux sont partagées).</li>
 * </ul>
 *
 * <p>Géométrie, vue par {@code player} : rangée 1 = ses zones principales (colonnes 0-4), rangée 0 = zones Monstre
 * Extra (colonnes 1 et 3), rangée -1 = zones principales adverses (colonne miroir 4 - s). Les flèches de l'adversaire
 * sont inversées.</p>
 */
public final class ExtraDeckZones {
    private ExtraDeckZones() {}

    /**
     * Zones autorisées (principales 0-4 puis Extra 5/6), dans l'ordre de préférence par défaut.
     * @param faceUpPendulum le monstre est un Pendule face recto de l'Extra Deck (revenu là après avoir quitté le terrain)
     */
    public static List<Integer> allowed(DuelState state, int player, CardData monster, boolean faceUpPendulum) {
        return allowed(state, player, monster, faceUpPendulum, Set.of());
    }

    /**
     * Comme {@link #allowed(DuelState, int, CardData, boolean)}, en considérant que les monstres {@code leaving}
     * (uids : les matériels) ont déjà quitté le terrain — leurs zones sont libres et leurs flèches ne comptent plus.
     */
    public static List<Integer> allowed(DuelState state, int player, CardData monster, boolean faceUpPendulum, Set<Integer> leaving) {
        PlayerState ps = state.player(player), opp = state.player(DuelState.opponentOf(player));
        if (!ps.roomForMonster((int) ps.monsters().stream().filter(m -> leaving.contains(m.uid)).count())) return List.of();   // Kaiser Colosseum
        boolean restricted = monster.monster().isLink();      // Pendule face recto : n'importe quelle zone (Master Rule 3)
        Set<Integer> out = new LinkedHashSet<>();
        Set<Integer> linked = linkedMainZones(state, player, leaving);
        for (int i = 0; i < PlayerState.MONSTER_ZONES; i++) {
            if (occupied(ps.monsterZone(i), leaving) || ps.monsterZoneBlocked(i)) continue;
            if (!restricted || linked.contains(i)) out.add(i);
        }
        boolean usesEmz = occupied(ps.monsterZone(PlayerState.EMZ_LEFT), leaving) || occupied(ps.monsterZone(PlayerState.EMZ_RIGHT), leaving);
        if (!usesEmz) {
            if (!occupied(opp.monsterZone(PlayerState.EMZ_RIGHT), leaving) && !ps.monsterZoneBlocked(PlayerState.EMZ_LEFT)) out.add(PlayerState.EMZ_LEFT);
            if (!occupied(opp.monsterZone(PlayerState.EMZ_LEFT), leaving) && !ps.monsterZoneBlocked(PlayerState.EMZ_RIGHT)) out.add(PlayerState.EMZ_RIGHT);
        }
        return new ArrayList<>(out);
    }

    private static boolean occupied(CardInstance c, Set<Integer> leaving) { return c != null && !leaving.contains(c.uid); }

    /** Zones principales de {@code player} pointées par une flèche Lien (de n'importe quel monstre Lien face recto). */
    public static Set<Integer> linkedMainZones(DuelState state, int player) { return linkedMainZones(state, player, Set.of()); }

    public static Set<Integer> linkedMainZones(DuelState state, int player, Set<Integer> leaving) {
        Set<Integer> out = new LinkedHashSet<>();
        for (CardInstance c : state.allCards()) {
            if (leaving.contains(c.uid)) continue;
            if (c.zone() != ZoneType.MONSTER_ZONE || !c.isFaceUp() || !c.data.isMonster() || !c.data.monster().isLink()) continue;
            int[] pos = position(player, c);
            boolean mine = c.controller() == player;
            for (LinkArrow a : c.data.monster().linkArrows()) {
                int x = pos[0] + (mine ? a.dx : -a.dx), y = pos[1] + (mine ? a.dy : -a.dy);
                if (y == 1 && x >= 0 && x < PlayerState.MONSTER_ZONES) out.add(x);
            }
        }
        return out;
    }

    /** {colonne, rangée} d'un monstre sur le terrain, vu par {@code viewer}. */
    static int[] position(int viewer, CardInstance c) {
        int s = c.sequence();
        boolean mine = c.controller() == viewer;
        if (s >= PlayerState.EMZ_LEFT) {
            boolean left = (s == PlayerState.EMZ_LEFT) == mine;               // la 5 adverse est notre 6
            return new int[]{left ? 1 : 3, 0};
        }
        return mine ? new int[]{s, 1} : new int[]{PlayerState.MONSTER_ZONES - 1 - s, -1};
    }
}
