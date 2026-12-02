package com.ygocraft.mod.client.screen;

import com.ygocraft.mod.client.data.ClientBanlist;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Icône de la liste de cartes interdites / limitées, comme dans le vrai jeu, dessinée sans texture : rond rouge barré
 * (interdite), rond rouge « 1 » (limitée), rond orange « 2 » (semi-limitée), cerclés de noir pour rester lisibles sur
 * n'importe quelle illustration.
 */
public final class BanlistIcon {
    private BanlistIcon() {}

    static final int FORBIDDEN = 0xFFD81E1E, LIMITED = 0xFFD81E1E, SEMI = 0xFFF08A00, RIM = 0xFF140A0A, WHITE = 0xFFFFFFFF;

    /** Taille conseillée (diamètre) pour une carte de {@code cardWidth} pixels de large. */
    public static int sizeFor(int cardWidth) { return Math.clamp(cardWidth / 4, 9, 13); }

    /**
     * Dessine l'icône de la carte en haut à droite du rectangle donné (rien si la carte n'est pas listée).
     * @return le statut dessiné (0, 1, 2) ou -1
     */
    public static int drawTopRight(GuiGraphicsExtractor g, Font font, long cardId, int x, int y, int w, int size) {
        int limit = ClientBanlist.limit(cardId);
        if (limit >= 0) draw(g, font, x + w - size - 1, y + 1, size, limit);
        return limit;
    }

    /** Icône de diamètre {@code d} dont le coin haut gauche est ({@code x}, {@code y}). */
    public static void draw(GuiGraphicsExtractor g, Font font, int x, int y, int d, int limit) {
        if (limit < 0) return;
        disc(g, x - 1, y - 1, d + 2, RIM);
        if (limit == 0) {
            disc(g, x, y, d, FORBIDDEN);
            int t = Math.max(2, d / 5);
            disc(g, x + t, y + t, d - 2 * t, WHITE);
            // barre de haut à gauche vers bas à droite, à l'intérieur de l'anneau
            for (int i = t - 1; i <= d - t; i++) g.fill(x + i - 1, y + i, x + i + 1, y + i + 1, FORBIDDEN);
            return;
        }
        disc(g, x, y, d, limit == 1 ? LIMITED : SEMI);
        String digit = Integer.toString(limit);
        g.text(font, Component.literal(digit), x + (d - font.width(digit)) / 2 + 1, y + (d - 7) / 2, WHITE, false);
    }

    /** Disque plein de diamètre {@code d}, ligne par ligne. */
    static void disc(GuiGraphicsExtractor g, int x, int y, int d, int color) {
        if (d <= 0) return;
        double r = d / 2.0;
        for (int row = 0; row < d; row++) {
            double dy = row + 0.5 - r;
            double hw = Math.sqrt(Math.max(0, r * r - dy * dy));
            int x0 = (int) Math.round(r - hw), x1 = (int) Math.round(r + hw);
            if (x1 > x0) g.fill(x + x0, y + row, x + x1, y + row + 1, color);
        }
    }
}
