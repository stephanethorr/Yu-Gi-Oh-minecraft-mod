package com.ygocraft.engine.card;

/** Flèches Lien (vues du point de vue du propriétaire du monstre). */
public enum LinkArrow {
    TOP_LEFT(-1, -1), TOP(0, -1), TOP_RIGHT(1, -1), LEFT(-1, 0), RIGHT(1, 0), BOTTOM_LEFT(-1, 1), BOTTOM(0, 1), BOTTOM_RIGHT(1, 1);

    /** Décalage en colonnes (dx) et en rangées (dy, -1 = vers l'adversaire). */
    public final int dx, dy;

    LinkArrow(int dx, int dy) { this.dx = dx; this.dy = dy; }
}
