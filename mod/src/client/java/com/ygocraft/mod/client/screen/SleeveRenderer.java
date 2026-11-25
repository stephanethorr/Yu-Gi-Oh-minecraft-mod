package com.ygocraft.mod.client.screen;

import com.ygocraft.core.settings.Sleeves;
import com.ygocraft.mod.client.duel.DuelLayout.Rect;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Dessin d'un dos de carte selon la pochette : dos de base (cadre brun, vortex ovale — volontairement pas une copie du
 * dos officiel), le même décliné en couleur, ou un dos uni avec un losange central.
 */
public final class SleeveRenderer {
    private SleeveRenderer() {}

    /** Palette du dos de base : fond haut/bas, bordure, liseré, puis anneaux du vortex (extérieur → cœur). */
    private static final int[] CLASSIC = {0xFF7A4A22, 0xFF3E200C, 0xFF1E0F05, 0xFFB07A3A,
            0xFFC08040, 0xFF2A1406, 0xFFE8842A, 0xFF7A2A08, 0xFF140804};
    private static final float[] RINGS = {1f, 0.86f, 0.7f, 0.5f, 0.32f};

    public static void draw(GuiGraphicsExtractor g, Rect r, String sleeveId) {
        Sleeves.Sleeve s = Sleeves.of(sleeveId);
        if (s.style() == Sleeves.Style.PLAIN) { plain(g, r, s.rgb()); return; }
        int[] c = CLASSIC.clone();
        if (s.style() == Sleeves.Style.CLASSIC_TINTED) for (int i = 0; i < c.length; i++) c[i] = tint(c[i], s.rgb());
        g.fillGradient(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), c[0], c[1]);
        g.outline(r.x(), r.y(), r.w(), r.h(), c[2]);
        g.outline(r.x() + 2, r.y() + 2, r.w() - 4, r.h() - 4, c[3]);
        int cx = r.x() + r.w() / 2, cy = r.y() + r.h() / 2;
        int a = Math.max(4, r.w() / 2 - 5), b = Math.max(6, r.h() / 2 - 8);
        for (int i = 0; i < RINGS.length; i++) ellipse(g, cx, cy, Math.round(a * RINGS[i]), Math.round(b * RINGS[i]), c[4 + i]);
    }

    /** Dos uni : dégradé de la couleur, double liseré, losange central plus clair. */
    private static void plain(GuiGraphicsExtractor g, Rect r, int rgb) {
        int light = 0xFF000000 | shade(rgb, 1.25f), dark = 0xFF000000 | shade(rgb, 0.6f), base = 0xFF000000 | rgb;
        g.fillGradient(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), base, dark);
        g.outline(r.x(), r.y(), r.w(), r.h(), 0xFF000000 | shade(rgb, 0.35f));
        g.outline(r.x() + 2, r.y() + 2, r.w() - 4, r.h() - 4, light);
        int cx = r.x() + r.w() / 2, cy = r.y() + r.h() / 2, half = Math.max(2, Math.min(r.w(), r.h()) / 5);
        for (int dy = -half; dy <= half; dy++) {
            int w = half - Math.abs(dy);
            g.fill(cx - w, cy + dy, cx + w + 1, cy + dy + 1, light);
        }
    }

    /** Recolore une couleur du dos de base : sa luminosité est appliquée à la teinte choisie. */
    static int tint(int argb, int rgb) {
        int r = (argb >> 16) & 0xFF, gr = (argb >> 8) & 0xFF, b = argb & 0xFF;
        float lum = (0.299f * r + 0.587f * gr + 0.114f * b) / 160f;
        return 0xFF000000 | shade(rgb, lum);
    }

    static int shade(int rgb, float k) {
        int r = Math.min(255, Math.round(((rgb >> 16) & 0xFF) * k));
        int g = Math.min(255, Math.round(((rgb >> 8) & 0xFF) * k));
        int b = Math.min(255, Math.round((rgb & 0xFF) * k));
        return (r << 16) | (g << 8) | b;
    }

    private static void ellipse(GuiGraphicsExtractor g, int cx, int cy, int a, int b, int color) {
        if (a < 1 || b < 1) return;
        for (int dy = -b; dy < b; dy += 2) {
            double t = (dy + 1.0) / b;
            int half = (int) Math.round(a * Math.sqrt(Math.max(0, 1 - t * t)));
            if (half > 0) g.fill(cx - half, cy + dy, cx + half, cy + dy + 2, color);
        }
    }
}
