package com.ygocraft.mod.client.duel;

import com.ygocraft.engine.state.ZoneType;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Calcul (pur) des emplacements de l'écran de duel pour une taille de fenêtre donnée.
 * Tout est proportionnel ; les cartes gardent le ratio officiel 59:86.
 * {@code mine = true} = rangées du joueur affiché en bas.
 */
public final class DuelLayout {
    public static final double CARD_RATIO = 86.0 / 59.0;   // hauteur / largeur

    public record Rect(int x, int y, int w, int h) {
        public boolean contains(double px, double py) { return px >= x && px < x + w && py >= y && py < y + h; }
    }

    /** Emplacement d'une zone ; {@code index} = colonne pour les zones Monstre / Magie-Piège, 0 sinon. */
    public record Slot(boolean mine, ZoneType zone, int index) {}

    private final Map<Slot, Rect> slots = new LinkedHashMap<>();
    public final Rect detailPanel, actionArea, chainPanel, phaseBar, promptBox, myLp, oppLp, myHand, oppHand;
    public final int cardW, cardH, gap;
    /** Zones Monstre Extra : séquences 5 et 6 (vues par leur contrôleur ; la 5 de l'un est la 6 de l'autre). */
    public static final int EMZ_LEFT = 5, EMZ_RIGHT = 6;

    public DuelLayout(int width, int height) {
        int sidePanel = Math.max(72, Math.min(Math.max(90, width / 5), (width - 176) / 2));   // petites fenêtres : les 9 colonnes de 16 px restent libres
        int fieldX = sidePanel + 8;
        int fieldW = width - 2 * sidePanel - 16;
        // Hauteur : main adverse (à moitié visible) + 4 rangées + rangée centrale (zones Monstre Extra + frise des phases)
        // + NOTRE MAIN ENTIÈRE avec marge
        int byHeight = (int) ((height - 60) / 6.4 / CARD_RATIO);
        int byWidth = (fieldW - 8 * 4) / 9;                                 // 5 zones + 2 colonnes de chaque côté (dont Bannies)
        cardW = Math.max(16, Math.min(byHeight, byWidth));
        cardH = (int) Math.round(cardW * CARD_RATIO);
        gap = Math.max(2, cardW / 12);

        int rowStep = cardH + gap;
        int gridW = 9 * cardW + 8 * gap;
        int left = fieldX + (fieldW - gridW) / 2;

        // placement de bas en haut : la main du joueur n'est jamais coupée
        int myHandY = height - cardH - 6;
        int mySt = myHandY - 10 - cardH, myMon = mySt - rowStep;
        int emzY = myMon - rowStep;                                         // rangée centrale partagée
        phaseBar = new Rect(left, emzY, gridW, cardH);
        int oppMon = emzY - rowStep, oppSt = oppMon - rowStep;
        int oppHandY = oppSt - gap - cardH;
        // zones Monstre Extra : colonnes des zones Monstre 2 et 4 ; une même case physique pour les deux joueurs
        int emzA = left + 3 * (cardW + gap), emzB = left + 5 * (cardW + gap);
        put(true, ZoneType.MONSTER_ZONE, EMZ_LEFT, emzA, emzY);
        put(true, ZoneType.MONSTER_ZONE, EMZ_RIGHT, emzB, emzY);
        put(false, ZoneType.MONSTER_ZONE, EMZ_LEFT, emzB, emzY);           // vue en miroir
        put(false, ZoneType.MONSTER_ZONE, EMZ_RIGHT, emzA, emzY);

        for (int i = 0; i < 5; i++) {
            int x = left + (i + 2) * (cardW + gap);
            put(true, ZoneType.MONSTER_ZONE, i, x, myMon);
            put(true, ZoneType.SPELL_TRAP_ZONE, i, x, mySt);
            // l'adversaire est vu « en miroir » : sa colonne 0 est à notre droite
            int ox = left + (6 - i) * (cardW + gap);
            put(false, ZoneType.MONSTER_ZONE, i, ox, oppMon);
            put(false, ZoneType.SPELL_TRAP_ZONE, i, ox, oppSt);
        }
        int col0 = left, leftCol = left + (cardW + gap), rightCol = left + 7 * (cardW + gap), col8 = left + 8 * (cardW + gap);
        // zones Pendule à part (Master Rule 3), aux deux bouts de la rangée Magie / Piège ; séquences 5 (gauche) et 6 (droite)
        put(true, ZoneType.SPELL_TRAP_ZONE, 5, col0, mySt);
        put(true, ZoneType.SPELL_TRAP_ZONE, 6, col8, mySt);
        put(false, ZoneType.SPELL_TRAP_ZONE, 5, col8, oppSt);
        put(false, ZoneType.SPELL_TRAP_ZONE, 6, col0, oppSt);
        put(true, ZoneType.FIELD_ZONE, 0, leftCol, myMon);
        put(true, ZoneType.EXTRA_DECK, 0, leftCol, mySt);
        put(true, ZoneType.GRAVEYARD, 0, rightCol, myMon);
        put(true, ZoneType.DECK, 0, rightCol, mySt);
        put(true, ZoneType.BANISHED, 0, col8, myMon);                    // zone des cartes bannies, à côté du cimetière
        put(false, ZoneType.FIELD_ZONE, 0, rightCol, oppMon);
        put(false, ZoneType.EXTRA_DECK, 0, rightCol, oppSt);
        put(false, ZoneType.GRAVEYARD, 0, leftCol, oppMon);
        put(false, ZoneType.DECK, 0, leftCol, oppSt);
        put(false, ZoneType.BANISHED, 0, col0, oppMon);

        myHand = new Rect(left, myHandY, gridW, cardH);
        oppHand = new Rect(left, oppHandY, gridW, cardH);
        // colonne de gauche : détail de la carte en haut, boutons d'action en dessous, LP tout en bas
        // panneaux de LP (nom, grand compteur, barre de vie) en haut à gauche (adversaire) et en bas à gauche (moi)
        oppLp = new Rect(4, 4, sidePanel, 36);
        myLp = new Rect(4, height - 40, sidePanel, 36);
        actionArea = new Rect(4, myLp.y() - 4 - 4 * 18, sidePanel, 4 * 18);
        detailPanel = new Rect(4, oppLp.y() + oppLp.h() + 4, sidePanel, actionArea.y() - oppLp.h() - 12);
        chainPanel = new Rect(width - sidePanel - 4, 24, sidePanel, height / 2 - 28);
        // invite de réponse dans la colonne de droite : elle ne cache jamais le terrain
        promptBox = new Rect(width - sidePanel - 4, height / 2, sidePanel, height / 2 - 8);
    }

    private void put(boolean mine, ZoneType zone, int index, int x, int y) {
        slots.put(new Slot(mine, zone, index), new Rect(x, y, cardW, cardH));
    }

    public Rect slot(boolean mine, ZoneType zone, int index) { return slots.get(new Slot(mine, zone, index)); }

    public Map<Slot, Rect> slots() { return Map.copyOf(slots); }

    /** Position de la i-ème carte d'une main de n cartes (éventail qui se resserre si la main est grande). */
    public Rect handCard(boolean mine, int i, int n) {
        Rect hand = mine ? myHand : oppHand;
        int step = n <= 1 ? 0 : Math.min(cardW + 4, (hand.w() - cardW) / (n - 1));
        int total = cardW + step * Math.max(0, n - 1);
        return new Rect(hand.x() + (hand.w() - total) / 2 + i * step, hand.y(), cardW, cardH);
    }
}
