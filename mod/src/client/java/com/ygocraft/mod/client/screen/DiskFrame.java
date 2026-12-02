package com.ygocraft.mod.client.screen;

import com.ygocraft.mod.client.duel.DuelLayout.Rect;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Cadre commun des petits écrans de duel (Duel Disk, salon, défis), mi-Minecraft mi-Yu-Gi-Oh : fond violet profond en
 * dégradé, double bordure or, bandeau de titre, ornements en losange aux coins ; boutons Minecraft standard dedans.
 * Fournit aussi la vérification de mise en page utilisée par les tests du vrai client (rien ne se chevauche, rien ne
 * sort de l'écran ni du cadre).
 */
public final class DiskFrame {
    private DiskFrame() {}

    public static final int GOLD = 0xFFFFC83D, GOLD_DARK = 0xFF8A6A1E, DIM = 0xFFB4A8C8, TEXT = 0xFFFFFFFF,
            VIOLET_TOP = 0xF22C1650, VIOLET_BOTTOM = 0xF2120A24, BAND_TOP = 0xFF4E2C86, BAND_BOTTOM = 0xFF2A1650,
            TITLE_H = 20, PAD = 10;

    /** Largeur du cadre : {@code wanted}, ramenée à l'écran (8 px de marge de chaque côté). */
    public static int width(int screenWidth, int wanted) { return Math.max(120, Math.min(wanted, screenWidth - 16)); }

    /** Dessine le cadre (fond, bordures, bandeau, ornements) et son titre. */
    public static void draw(GuiGraphicsExtractor g, Font font, Rect r, Component title) {
        int x = r.x(), y = r.y(), w = r.w(), h = r.h();
        g.fill(x + 3, y + 3, x + w + 3, y + h + 3, 0x70000000);                       // ombre portée
        g.fillGradient(x, y, x + w, y + h, VIOLET_TOP, VIOLET_BOTTOM);
        g.outline(x, y, w, h, GOLD);
        g.outline(x + 2, y + 2, w - 4, h - 4, GOLD_DARK);
        g.fillGradient(x + 3, y + 3, x + w - 3, y + TITLE_H, BAND_TOP, BAND_BOTTOM);   // bandeau de titre
        g.fill(x + 3, y + TITLE_H, x + w - 3, y + TITLE_H + 1, GOLD_DARK);
        diamond(g, x, y);
        diamond(g, x + w - 1, y);
        diamond(g, x, y + h - 1);
        diamond(g, x + w - 1, y + h - 1);
        String t = font.plainSubstrByWidth(title.getString(), w - 24);
        g.centeredText(font, Component.literal(t), x + w / 2, y + 7, GOLD);
    }

    /** Losange or de 7 px centré sur ({@code cx}, {@code cy}). */
    static void diamond(GuiGraphicsExtractor g, int cx, int cy) {
        for (int i = -3; i <= 3; i++) {
            int half = 3 - Math.abs(i);
            g.fill(cx - half, cy + i, cx + half + 1, cy + i + 1, i == 0 ? GOLD : GOLD_DARK);
        }
        g.fill(cx, cy, cx + 1, cy + 1, 0xFFFFF4C0);
    }

    /** Texte centré découpé en lignes de largeur {@code w}. @return y sous le texte */
    public static int centeredWrapped(GuiGraphicsExtractor g, Font font, Component text, int cx, int y, int w, int color) {
        for (var line : font.split(text, w)) {
            g.text(font, line, cx - font.width(line) / 2, y, color, false);
            y += font.lineHeight;
        }
        return y;
    }

    /** Hauteur d'un texte découpé en lignes de largeur {@code w}. */
    public static int wrappedHeight(Font font, Component text, int w) { return font.split(text, w).size() * font.lineHeight; }

    /** Élément nommé de la mise en page (bouton ou bloc de texte, {@code label} = texte d'un bouton), pour les tests. */
    public record Box(String name, Rect rect, Component label) {
        public Box(String name, Rect rect) { this(name, rect, null); }
    }

    /**
     * Défauts de mise en page : élément hors de l'écran ou du cadre, éléments qui se chevauchent, texte de bouton
     * plus large que le bouton.
     */
    public static List<String> problems(Font font, int screenW, int screenH, Rect frame, List<Box> boxes) {
        List<String> out = new ArrayList<>();
        if (frame.x() < 0 || frame.y() < 0 || frame.x() + frame.w() > screenW || frame.y() + frame.h() > screenH)
            out.add("cadre hors de l'écran " + frame + " (" + screenW + "×" + screenH + ")");
        for (int i = 0; i < boxes.size(); i++) {
            Rect a = boxes.get(i).rect();
            if (a.x() < frame.x() || a.y() < frame.y() || a.x() + a.w() > frame.x() + frame.w() || a.y() + a.h() > frame.y() + frame.h())
                out.add(boxes.get(i).name() + " sort du cadre " + a);
            for (int j = i + 1; j < boxes.size(); j++) {
                Rect b = boxes.get(j).rect();
                if (a.x() < b.x() + b.w() && b.x() < a.x() + a.w() && a.y() < b.y() + b.h() && b.y() < a.y() + a.h())
                    out.add(boxes.get(i).name() + " chevauche " + boxes.get(j).name());
            }
        }
        for (Box b : boxes)
            if (b.label() != null && font.width(b.label()) > b.rect().w() - 4) out.add("texte trop large : " + b.label().getString());
        return out;
    }
}
