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
        rows.add(toggle("ygocraft.settings.effects", s.effects(), () -> update(c -> c.withEffects(!c.effects()))));
        rows.add(toggle("ygocraft.settings.transparent_duel", s.transparentDuel(), () -> update(c -> c.withTransparentDuel(!c.transparentDuel()))));
        rows.add(toggle("ygocraft.settings.pixel_art", s.pixelArt(), () -> {
            update(c -> c.withPixelArt(!c.pixelArt()));
            com.ygocraft.mod.client.image.ClientImages.applyPixelArtSetting();
        }));
        Component lang = ClientSettings.AUTO.equals(s.cardLanguage())
                ? Component.translatable("ygocraft.settings.language.auto", ClientConfig.cardLanguage().toUpperCase(java.util.Locale.ROOT))
                : Component.literal(s.cardLanguage().toUpperCase(java.util.Locale.ROOT));
        rows.add(new Row("ygocraft.settings.card_language", "ygocraft.settings.card_language.hint", lang, BUTTON,
                () -> update(ClientSettings::nextCardLanguage)));
        rows.add(toggle("ygocraft.settings.custom_back", s.customBack(), () -> {
            update(c -> c.withCustomBack(!c.customBack()));
            com.ygocraft.mod.client.image.ClientImages.reloadCardBack();
        }));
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
        int pw = Math.min(360, width - 24), px = (width - pw) / 2, y = 14 - scroll;
        int clipBottom = height - 30;                       // « Terminé » reste fixé en bas ; le reste défile
        g.enableScissor(0, 0, width, clipBottom);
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
        y = drawCustomBack(g, px, y, pw, mouseX, mouseY);
        g.text(font, Component.translatable("ygocraft.settings.file", ClientConfig.file().getFileName().toString()), px, y + 2, DIM, false);
        g.disableScissor();
        maxScroll = Math.max(0, y + 14 + scroll - clipBottom);
        hits.removeIf(h -> h.rect().y() + h.rect().h() > clipBottom || h.rect().y() < 0);   // hors de la zone visible
        urlBox.visible = urlBox.getY() >= 0 && urlBox.getY() + 16 <= clipBottom;
        Rect done = new Rect(width / 2 - 50, height - 24, 100, 18);
        g.fill(done.x(), done.y(), done.x() + done.w(), done.y() + done.h(), done.contains(mouseX, mouseY) ? BUTTON_HOVER : BUTTON);
        g.outline(done.x(), done.y(), done.w(), done.h(), 0xFF6A7FA8);
        g.centeredText(font, Component.translatable("ygocraft.settings.done"), done.x() + done.w() / 2, done.y() + 5, TEXT);
        hits.add(new Hit(done, this::onClose));
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }



    private net.minecraft.client.gui.components.EditBox urlBox;
    private int scroll, maxScroll;

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = (int) Math.max(0, Math.min(maxScroll, scroll - scrollY * 14));
        return true;
    }

    @Override
    protected void init() {
        urlBox = new net.minecraft.client.gui.components.EditBox(font, 0, 0, 200, 16, Component.translatable("ygocraft.settings.custom_back.url"));
        urlBox.setMaxLength(512);
        urlBox.setHint(Component.translatable("ygocraft.settings.custom_back.url"));
        urlBox.setValue(ClientConfig.current().customBackUrl());
        addRenderableWidget(urlBox);
    }

    /**
     * Image de dos perso (visible par soi seul) : état, « Ouvrir le dossier » (où mettre card_back.png), « Recharger »,
     * et une URL https (« Utiliser » ; vide = le fichier du dossier).
     */
    private int drawCustomBack(GuiGraphicsExtractor g, int px, int y, int pw, int mouseX, int mouseY) {
        int h = 64;
        g.fill(px, y, px + pw, y + h, PANEL);
        g.text(font, Component.translatable("ygocraft.settings.custom_back.title"), px + 6, y + 4, TEXT, false);
        var preview = com.ygocraft.mod.client.image.ClientImages.cardBack();     // aperçu (et déclenche le chargement)
        if (preview != null)
            g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, preview.id(), px + pw - 24, y + 3, 0f, 0f, 16, 22,
                    preview.width(), preview.height(), preview.width(), preview.height());
        String status = com.ygocraft.mod.client.image.ClientImages.cardBackStatus();
        g.text(font, Component.translatable("ygocraft.settings.custom_back.status." + status), px + 6, y + 15,
                "failed".equals(status) ? 0xFFFF6B6B : DIM, false);
        int bw = (pw - 18) / 2;
        button(g, new Rect(px + 6, y + 26, bw, 14), Component.translatable("ygocraft.settings.custom_back.open_folder"), mouseX, mouseY,
                SettingsScreen::openFolder);
        button(g, new Rect(px + 12 + bw, y + 26, bw, 14), Component.translatable("ygocraft.settings.custom_back.reload"), mouseX, mouseY,
                com.ygocraft.mod.client.image.ClientImages::reloadCardBack);
        int ux = px + 6, uw = pw - 12 - 70;
        urlBox.setX(ux);
        urlBox.setY(y + 44);
        urlBox.setWidth(uw);
        button(g, new Rect(ux + uw + 4, y + 44, 66, 16), Component.translatable("ygocraft.settings.custom_back.use_url"), mouseX, mouseY,
                () -> useUrl(urlBox.getValue()));
        return y + h + 4;
    }

    private void button(GuiGraphicsExtractor g, Rect b, Component label, int mouseX, int mouseY, Runnable click) {
        g.fill(b.x(), b.y(), b.x() + b.w(), b.y() + b.h(), b.contains(mouseX, mouseY) ? BUTTON_HOVER : BUTTON);
        g.outline(b.x(), b.y(), b.w(), b.h(), 0xFF6A7FA8);
        g.centeredText(font, label, b.x() + b.w() / 2, b.y() + (b.h() - 8) / 2, TEXT);
        hits.add(new Hit(b, click));
    }

    /** Ouvre le dossier config/ygocraft (pour y déposer card_back.png). */
    private static void openFolder() {
        java.nio.file.Path dir = ClientConfig.file().getParent();
        try { java.nio.file.Files.createDirectories(dir); } catch (java.io.IOException ignored) {}
        com.mojang.blaze3d.Blaze3D.openPath(dir);
    }

    private static void useUrl(String url) {
        update(c -> c.withCustomBackUrl(url).withCustomBack(true));
        com.ygocraft.mod.client.image.ClientImages.reloadCardBack();
    }

    /** Pour les tests : utilise cette URL (vide = fichier local). */
    public void testUseUrl(String url) { useUrl(url); }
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

    /** Pour les tests : fait défiler jusqu'en bas. */
    public void testScrollToBottom() { scroll = maxScroll; }

    public void testScrollToTop() { scroll = 0; }
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (Hit h : List.copyOf(hits)) if (h.rect().contains(event.x(), event.y())) { h.onClick().run(); return true; }
        return super.mouseClicked(event, doubleClick);
    }

    /** Pour les tests : clic sur la ligne n (0 = invites de réponse … 3 = langue). */
    public void testClickRow(int n) { if (n < hits.size()) hits.get(n).onClick().run(); }
}
