package com.ygocraft.mod.client.api;

import com.ygocraft.mod.client.duel.DuelLayout.Rect;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Habillage commun de toutes les interfaces : « Tombeau du Pharaon » (mur et table de grès, stèles de basalte cerclées
 * d'or, boutons de calcaire, de lapis et d'ocre). Les textures sont originales, dans {@code textures/gui/sprites/tomb} ;
 * leur découpe (neuf cases, mosaïque) est dans les {@code .mcmeta} : un pack de ressources peut les remplacer. Les add-ons
 * s'en servent aussi pour leurs écrans.
 */
public final class Theme {
    private Theme() {}

    public static final int TEXT = 0xFFF3E3BD, DIM = 0xFFC9B189, GOLD = 0xFFF2C14E, GOLD_DARK = 0xFFB57F24, INK = 0xFF1C1512,
            RED = 0xFFFF7A5C, GREEN = 0xFF7FE08A, TURQUOISE = 0xFF35B8A6, OCHRE = 0xFFB5432A, LAPIS = 0xFF5B8DF0;

    /** Couleur d'un bouton : ordinaire (calcaire), principal (lapis), dangereux (ocre), choix actif (lapis enfoncé). */
    public enum Style { STD, MAIN, DANGER, ON }

    private static final Map<String, Identifier> IDS = new ConcurrentHashMap<>();

    public static void sprite(GuiGraphicsExtractor g, String name, int x, int y, int w, int h) { sprite(g, name, x, y, w, h, -1); }

    /** Même chose, teintée ({@code argb}). */
    public static void sprite(GuiGraphicsExtractor g, String name, int x, int y, int w, int h, int argb) {
        if (w <= 0 || h <= 0) return;
        g.blitSprite(RenderPipelines.GUI_TEXTURED, IDS.computeIfAbsent(name, n -> Identifier.fromNamespaceAndPath("ygocraft", "tomb/" + n)),
                x, y, w, h, argb);
    }

    /** Fond plein écran : mur de grès éclairé par deux torches. */
    public static void wall(GuiGraphicsExtractor g, int width, int height) {
        sprite(g, "wall", 0, 0, width, height);
        for (int x : new int[]{width / 4, width * 3 / 4}) sprite(g, "torch", x - 46, -18, 92, 92);
    }

    /** Stèle de basalte ; {@code active} = or vif (tour en cours, réponse attendue). */
    public static void panel(GuiGraphicsExtractor g, Rect r, boolean active) { panel(g, r, active, false); }

    /** {@code glass} = basalte translucide (fond de duel transparent). */
    public static void panel(GuiGraphicsExtractor g, Rect r, boolean active, boolean glass) {
        if (!glass) g.fill(r.x() + 2, r.y() + 2, r.x() + r.w() + 2, r.y() + r.h() + 2, 0x70000000);
        sprite(g, (active ? "panel_active" : "panel") + (glass ? "_glass" : ""), r.x(), r.y(), r.w(), r.h());
    }

    /** Bandeau de lapis en haut d'une stèle, titre sur autant de lignes qu'il faut. @return y sous le bandeau */
    public static int header(GuiGraphicsExtractor g, Font font, Rect r, Component title) {
        var lines = font.split(title, r.w() - 14);
        int h = lines.size() * font.lineHeight + 4, y = r.y() + 5;
        sprite(g, "header", r.x() + 4, r.y() + 3, r.w() - 8, h);
        for (var line : lines) { g.text(font, line, r.x() + 7, y, GOLD, true); y += font.lineHeight; }
        return r.y() + 3 + h + 3;
    }

    /** Bandeau de lapis en haut d'un écran entier (titre, solde, onglets). */
    public static void topBar(GuiGraphicsExtractor g, int width, int h) { sprite(g, "header", -2, -2, width + 4, h + 2); }

    /** Bandeau d'une ligne en haut d'une stèle (mise en page fixe, titre dessiné par l'appelant en y + 5). */
    public static void band(GuiGraphicsExtractor g, Rect r) { sprite(g, "header", r.x() + 4, r.y() + 3, r.w() - 8, 13); }

    /** Creux sombre : liste, zone de cartes. */
    public static void inset(GuiGraphicsExtractor g, Rect r) { sprite(g, "inset", r.x(), r.y(), r.w(), r.h()); }

    /** Fond d'un bouton. */
    public static void buttonBack(GuiGraphicsExtractor g, Rect r, Style style, boolean enabled, boolean hovered) {
        if (r.h() < 14) {                                              // pastille : pas la place d'un relief
            boolean lit = enabled && hovered && style != Style.ON;
            g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), style == Style.ON ? GOLD : INK);
            g.fill(r.x() + 1, r.y() + 1, r.x() + r.w() - 1, r.y() + r.h() - 1, !enabled ? 0xFF4A3F36 : switch (style) {
                case STD -> lit ? 0xFFEBD3A0 : 0xFFCDB07A; case DANGER -> lit ? 0xFFD0583C : OCHRE; case MAIN, ON -> lit ? 0xFF4A74E0 : 0xFF2F5FC4; });
            return;
        }
        String base = switch (style) { case STD -> "button"; case MAIN -> "button_main"; case DANGER -> "button_danger"; case ON -> "button_on"; };
        sprite(g, !enabled ? "button_off" : hovered && style != Style.ON ? base + "_hover" : base, r.x(), r.y(), r.w(), r.h());
    }

    public static void button(GuiGraphicsExtractor g, Font font, Rect r, Component label, Style style, boolean enabled, boolean hovered) {
        buttonBack(g, r, style, enabled, hovered);
        label(g, font, label, r, !enabled ? 0xFF9A8B78 : style == Style.STD ? 0xFF3A2712 : 0xFFFFF6DF, enabled && style != Style.STD);
    }

    /** Libellé centré : réduit, sur deux lignes s'il le faut, jamais hors du bouton. */
    public static void label(GuiGraphicsExtractor g, Font font, Component label, Rect r, int color, boolean shadow) {
        int room = r.w() - 4;
        if (font.width(label) <= room) {
            g.text(font, label, r.x() + (r.w() - font.width(label)) / 2, r.y() + (r.h() - (r.h() < 14 ? 7 : 8)) / 2, color, shadow);
            return;
        }
        float s = 0.75f;
        int word = 0;                                                  // mot le plus long : jamais coupé en deux si on peut réduire
        for (String w : label.getString().split(" ")) word = Math.max(word, font.width(w));
        var lines = font.split(label, (int) (room / s));
        while ((lines.size() > 2 || word * s > room) && s > 0.5f) lines = font.split(label, (int) (room / (s -= 0.05f)));
        int shown = Math.min(2, lines.size());
        g.pose().pushMatrix();
        g.pose().translate(r.x() + r.w() / 2f, r.y() + (r.h() - (shown * 9 - 1) * s) / 2f);
        g.pose().scale(s, s);
        for (int i = 0; i < shown; i++) g.text(font, lines.get(i), -font.width(lines.get(i)) / 2, i * 9, color, shadow);
        g.pose().popMatrix();
    }

    /** Bouton Minecraft (clavier, narration, son) habillé par le thème. */
    public static Button widget(Font font, Component label, Runnable press, int x, int y, int w, int h, Style style) {
        return new Button(x, y, w, h, label, b -> press.run(), s -> s.get()) {
            @Override
            protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
                button(g, font, new Rect(getX(), getY(), getWidth(), getHeight()), label, style, active || style == Style.ON, isHoveredOrFocused());
            }
        };
    }

    /** Cadre d'or par-dessus la bordure blanche d'un champ de saisie (à appeler après son dessin). */
    public static void field(GuiGraphicsExtractor g, EditBox box) {
        if (box.visible) g.outline(box.getX(), box.getY(), box.getWidth(), box.getHeight(), box.isFocused() ? GOLD : GOLD_DARK);
    }

    /** Barre de défilement de 3 px : {@code shown} lignes visibles sur {@code total}, {@code first} = première visible. */
    public static void scrollbar(GuiGraphicsExtractor g, int x, int y, int h, int first, int shown, int total) {
        if (total <= shown) return;
        int bar = Math.max(8, h * shown / total), by = y + (h - bar) * first / (total - shown);
        g.fill(x, y, x + 3, y + h, 0xFF120D0A);
        g.fill(x, by, x + 3, by + bar, GOLD);
    }

    /** Contour d'une carte (choix possible, choisie, survolée) : liseré sombre dehors, pour ressortir sur le grès comme sur le ciel. */
    public static void frame(GuiGraphicsExtractor g, Rect r, int color) {
        g.outline(r.x() - 2, r.y() - 2, r.w() + 4, r.h() + 4, 0xC01C1512);
        g.outline(r.x() - 1, r.y() - 1, r.w() + 2, r.h() + 2, color);
    }

    /** Petite étiquette sombre à liseré d'or (compteurs, ATK / DEF) posée sur {@code y}, réduite pour tenir dans {@code room}, agrandie jusqu'à {@code max} fois. */
    public static void tag(GuiGraphicsExtractor g, Font font, String text, int x, int y, int room, int color, boolean right, int max) {
        float s = Math.min(max, (room - 1) / (float) (font.width(text) + 3));
        int w = Math.round((font.width(text) + 3) * s) + 1, h = Math.round(10 * s) + 1, left = right ? x - w : x;
        g.fill(left, y - h, left + w, y, INK);
        g.fill(left, y - h, left + w, y - h + 1, GOLD_DARK);
        g.pose().pushMatrix();
        g.pose().translate(left + 2 * s, y - h + 1 + s);
        g.pose().scale(s, s);
        g.text(font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    /** Texte sur plusieurs lignes, réduit (jusqu'à la moitié) pour tenir dans le rectangle. @return y sous le texte */
    public static int fitted(GuiGraphicsExtractor g, Font font, Component text, Rect r, int color) {
        float s = 1f;
        while (s > 0.5f && font.split(text, (int) (r.w() / s)).size() * font.lineHeight * s > r.h()) s -= 0.125f;
        var lines = font.split(text, (int) (r.w() / s));
        g.pose().pushMatrix();
        g.pose().translate(r.x(), r.y());
        g.pose().scale(s, s);
        for (int i = 0; i < lines.size(); i++) g.text(font, lines.get(i), 0, i * font.lineHeight, color, false);
        g.pose().popMatrix();
        return r.y() + Math.round(lines.size() * font.lineHeight * s);
    }
}
