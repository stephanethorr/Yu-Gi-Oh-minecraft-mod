package com.ygocraft.mod.client.screen;

import com.ygocraft.core.settings.ClientSettings;
import com.ygocraft.mod.client.ClientConfig;
import com.ygocraft.mod.client.duel.DuelLayout.Rect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * Réglages YGOCraft du joueur (config/ygocraft/client.json) : aides visuelles désactivables et langue des cartes.
 * Chaque clic est enregistré tout de suite ; « Terminé » revient à l'écran précédent (le Classeur).
 */
public final class SettingsScreen extends Screen {
    private static final int BG = 0xFF0E1118, PANEL = 0xF0141A28, TEXT = 0xFFFFFFFF, DIM = 0xFFA0A8B8, GOLD = 0xFFFFC83D,
            ON = 0xFF2E7D4F, OFF = 0xFF5A2E2E, BUTTON = 0xFF2E3B55, BUTTON_HOVER = 0xFF41557D;

    private record Row(String key, String hintKey, Component value, int color, Runnable onClick) {}
    private record Hit(Rect rect, Runnable onClick) {}

    private final Screen parent;
    private final List<Hit> hits = new ArrayList<>();

    public SettingsScreen(Screen parent) {
        super(Component.translatable("ygocraft.settings.title"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void onClose() { Minecraft.getInstance().gui.setScreen(parent); }

    private static void update(UnaryOperator<ClientSettings> change) { ClientConfig.save(change.apply(ClientConfig.current())); }

    private List<Row> rows() {
        ClientSettings s = ClientConfig.current();
        List<Row> rows = new ArrayList<>();
        rows.add(toggle("ygocraft.settings.response_prompts", s.responsePrompts(), () -> update(c -> c.withResponsePrompts(!c.responsePrompts()))));
        rows.add(toggle("ygocraft.settings.highlight_playable", s.highlightPlayable(), () -> update(c -> c.withHighlightPlayable(!c.highlightPlayable()))));
        rows.add(toggle("ygocraft.settings.auto_pass", s.autoPassWhenNone(), () -> update(c -> c.withAutoPassWhenNone(!c.autoPassWhenNone()))));
        Component lang = ClientSettings.AUTO.equals(s.cardLanguage())
                ? Component.translatable("ygocraft.settings.language.auto", ClientConfig.cardLanguage().toUpperCase(java.util.Locale.ROOT))
                : Component.literal(s.cardLanguage().toUpperCase(java.util.Locale.ROOT));
        rows.add(new Row("ygocraft.settings.card_language", "ygocraft.settings.card_language.hint", lang, BUTTON,
                () -> update(ClientSettings::nextCardLanguage)));
        return rows;
    }

    private static Row toggle(String key, boolean on, Runnable click) {
        return new Row(key, key + ".hint", Component.translatable(on ? "ygocraft.settings.on" : "ygocraft.settings.off"), on ? ON : OFF, click);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, BG);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        hits.clear();
        int pw = Math.min(360, width - 24), px = (width - pw) / 2, y = 14;
        g.centeredText(font, Component.translatable("ygocraft.settings.title"), width / 2, y, GOLD);
        y += 16;
        for (Row r : rows()) {
            List<net.minecraft.util.FormattedCharSequence> hint = font.split(Component.translatable(r.hintKey()), pw - 100);
            int rh = Math.max(22, 14 + hint.size() * font.lineHeight);
            g.fill(px, y, px + pw, y + rh, PANEL);
            g.text(font, Component.translatable(r.key()), px + 6, y + 4, TEXT, false);
            int hy = y + 14;
            for (var line : hint) { g.text(font, line, px + 6, hy, DIM, false); hy += font.lineHeight; }
            Rect b = new Rect(px + pw - 86, y + (rh - 16) / 2, 80, 16);
            g.fill(b.x(), b.y(), b.x() + b.w(), b.y() + b.h(), b.contains(mouseX, mouseY) ? BUTTON_HOVER : r.color());
            g.outline(b.x(), b.y(), b.w(), b.h(), 0xFF6A7FA8);
            g.centeredText(font, r.value(), b.x() + b.w() / 2, b.y() + 4, TEXT);
            hits.add(new Hit(b, r.onClick()));
            y += rh + 4;
        }
        y = drawSleeves(g, px, y, pw, mouseX, mouseY);
        Rect done = new Rect(width / 2 - 50, Math.min(height - 24, y + 16), 100, 18);
        if (y + 12 <= done.y())                            // seulement s'il reste de la place au-dessus de « Terminé »
            g.text(font, Component.translatable("ygocraft.settings.file", ClientConfig.file().getFileName().toString()), px, y + 2, DIM, false);
        g.fill(done.x(), done.y(), done.x() + done.w(), done.y() + done.h(), done.contains(mouseX, mouseY) ? BUTTON_HOVER : BUTTON);
        g.outline(done.x(), done.y(), done.w(), done.h(), 0xFF6A7FA8);
        g.centeredText(font, Component.translatable("ygocraft.settings.done"), done.x() + done.w() / 2, done.y() + 5, TEXT);
        hits.add(new Hit(done, this::onClose));
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }


    /** Pochettes : aperçu de chacune, la choisie encadrée en or ; clic = la choisir (envoyée au serveur). */
    private int drawSleeves(GuiGraphicsExtractor g, int px, int y, int pw, int mouseX, int mouseY) {
        var all = com.ygocraft.core.settings.Sleeves.ALL;
        int cw = 16, ch = 23, gap = 4, perRow = Math.max(1, (pw - 12 + gap) / (cw + gap));
        int rows = (all.size() + perRow - 1) / perRow, h = 16 + rows * (ch + gap) + 4;
        g.fill(px, y, px + pw, y + h, PANEL);
        g.text(font, Component.translatable("ygocraft.settings.sleeve"), px + 6, y + 4, TEXT, false);
        String current = ClientConfig.current().sleeve();
        for (int i = 0; i < all.size(); i++) {
            String id = all.get(i).id();
            Rect r = new Rect(px + 6 + (i % perRow) * (cw + gap), y + 16 + (i / perRow) * (ch + gap), cw, ch);
            SleeveRenderer.draw(g, new com.ygocraft.mod.client.duel.DuelLayout.Rect(r.x(), r.y(), r.w(), r.h()), id);
            if (id.equals(current)) g.outline(r.x() - 2, r.y() - 2, r.w() + 4, r.h() + 4, GOLD);
            else if (r.contains(mouseX, mouseY)) g.outline(r.x() - 1, r.y() - 1, r.w() + 2, r.h() + 2, 0xFFB0B8C8);
            hits.add(new Hit(r, () -> chooseSleeve(id)));
        }
        return y + h + 4;
    }

    private static void chooseSleeve(String id) {
        update(c -> c.withSleeve(id));
        com.ygocraft.mod.client.network.YgoClientNetworking.send(new com.ygocraft.core.protocol.Message.SetSleeve(id));
    }

    /** Pour les tests : choisit une pochette. */
    public void testChooseSleeve(String id) { chooseSleeve(id); }

    /** Pour les tests : bouton « Terminé ». */
    public void testDone() { onClose(); }
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (Hit h : List.copyOf(hits)) if (h.rect().contains(event.x(), event.y())) { h.onClick().run(); return true; }
        return super.mouseClicked(event, doubleClick);
    }

    /** Pour les tests : clic sur la ligne n (0 = invites de réponse … 3 = langue). */
    public void testClickRow(int n) { if (n < hits.size()) hits.get(n).onClick().run(); }
}
