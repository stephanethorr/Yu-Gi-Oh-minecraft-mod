package com.ygocraft.mod.client.screen;

import com.ygocraft.mod.client.api.Theme;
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

    public static final int DIM = Theme.DIM, TEXT = Theme.TEXT, TITLE_H = 20, PAD = 10;

    /** Largeur du cadre : {@code wanted}, ramenée à l'écran (8 px de marge de chaque côté). */
    public static int width(int screenWidth, int wanted) { return Math.max(120, Math.min(wanted, screenWidth - 16)); }

    /** Dessine la stèle, son bandeau et son titre. */
    public static void draw(GuiGraphicsExtractor g, Font font, Rect r, Component title) {
        Theme.panel(g, r, true);
        Theme.sprite(g, "header", r.x() + 4, r.y() + 3, r.w() - 8, TITLE_H - 3);
        g.text(font, font.plainSubstrByWidth(title.getString(), r.w() - 24), r.x() + PAD, r.y() + 7, Theme.GOLD, true);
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

    /** Tests client : boutons hors de l'écran ou qui se chevauchent (la fin d'un bouton peut toucher le suivant). */
    static java.util.List<String> overlaps(int width, int height, java.util.List<Rect> rects, java.util.List<String> names) {
        var out = new java.util.ArrayList<String>();
        for (int i = 0; i < rects.size(); i++) {
            Rect a = rects.get(i);
            if (a.x() < 0 || a.y() < 0 || a.x() + a.w() > width || a.y() + a.h() > height) out.add(names.get(i) + " hors de l'écran");
            for (int j = i + 1; j < rects.size(); j++) {
                Rect b = rects.get(j);
                if (a.x() < b.x() + b.w() && b.x() < a.x() + a.w() && a.y() < b.y() + b.h() && b.y() < a.y() + a.h()) out.add(names.get(i) + " chevauche " + names.get(j));
            }
        }
        return out;
    }
}
