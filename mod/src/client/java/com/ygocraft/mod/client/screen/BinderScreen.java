package com.ygocraft.mod.client.screen;

import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.client.data.ClientCardData;
import com.ygocraft.mod.client.data.ClientCardData.CardInfo;
import com.ygocraft.mod.client.duel.DuelLayout.Rect;
import com.ygocraft.mod.client.image.ClientImages;
import com.ygocraft.mod.client.network.YgoClientNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Classeur : la collection virtuelle du joueur, page par page (40 cartes), avec recherche et filtre par type.
 * Toutes les données viennent du serveur ({@link Message.CollectionPage}) ; l'écran ne fait que demander des pages.
 */
public final class BinderScreen extends Screen {
    private static final int BG = 0xFF0E1118, PANEL = 0xE0101420, TEXT = 0xFFFFFFFF, DIM = 0xFFA0A8B8, GOLD = 0xFFFFC83D,
            BUTTON = 0xFF2E3B55, BUTTON_HOVER = 0xFF41557D, BUTTON_ON = 0xFF8A6A1E;
    private static final int COLS = 10, ROWS = 4;
    private static final String[] KINDS = {"all", "monster", "spell", "trap"};

    private record UiButton(Rect rect, Component label, boolean active, Runnable onClick) {}

    private Message.CollectionPage page;
    private EditBox search;
    private final List<UiButton> buttons = new ArrayList<>();
    private final List<Rect> cellRects = new ArrayList<>();
    private int hovered = -1;
    private int detailScroll, detailMaxScroll;
    private long lastHoveredId;

    public BinderScreen(Message.CollectionPage first) {
        super(Component.translatable("ygocraft.binder.title"));
        this.page = first;
    }

    /** Nouvelle page reçue du serveur. */
    public void update(Message.CollectionPage p) { this.page = p; }

    public Message.CollectionPage page() { return page; }

    @Override
    protected void init() {
        search = new EditBox(font, 12, 30, Math.min(200, width / 4), 16, Component.translatable("ygocraft.binder.search"));
        search.setHint(Component.translatable("ygocraft.binder.search"));
        search.setValue(page.search());
        search.setResponder(text -> request(0, text, page.kind()));
        addRenderableWidget(search);
    }

    @Override public boolean isPauseScreen() { return false; }

    private void request(int p, String text, String kind) {
        YgoClientNetworking.send(new Message.CollectionRequest(p, text, kind));
    }

    // =========================================================================== rendu

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, BG);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        ClientImages.get().tickRenderThread();
        buttons.clear();
        cellRects.clear();
        String player = Minecraft.getInstance().getUser() == null ? "" : Minecraft.getInstance().getUser().getName();
        Component heading = Component.translatable("ygocraft.binder.heading", player);
        g.text(font, heading, 12, 10, GOLD, true);
        g.text(font, Component.translatable("ygocraft.binder.stats", page.totalCards(), page.uniqueCards(), page.wallet()),
                12 + font.width(heading) + 20, 10, DIM, true);

        // filtres par type
        int fx = width - 4 * 74 - 12;
        for (String kind : KINDS) {
            Rect r = new Rect(fx, 28, 70, 18);
            buttons.add(new UiButton(r, Component.translatable("ygocraft.binder.kind." + kind), kind.equals(page.kind()),
                    () -> request(0, search.getValue(), kind)));
            fx += 74;
        }

        // grille de cartes
        int detailW = Math.max(140, width / 5);
        int gridX = 12, gridY = 54, gridW = width - detailW - 36, gridH = height - gridY - 34;
        int cellW = Math.min(gridW / COLS, (int) (gridH / ROWS / (86.0 / 59.0)));
        int cellH = (int) Math.round(cellW * 86.0 / 59.0);
        int gap = Math.max(2, cellW / 14);
        int cw = cellW - gap, ch = cellH - gap;
        hovered = -1;
        for (int i = 0; i < page.entries().size(); i++) {
            Rect r = new Rect(gridX + (i % COLS) * cellW, gridY + (i / COLS) * cellH, cw, ch);
            cellRects.add(r);
            if (r.contains(mouseX, mouseY)) hovered = i;
        }
        for (int i = 0; i < page.entries().size(); i++) if (i != hovered) drawCell(g, i, cellRects.get(i), false);
        if (hovered >= 0) drawCell(g, hovered, cellRects.get(hovered), true);
        if (page.entries().isEmpty())
            g.centeredText(font, Component.translatable("ygocraft.binder.empty"), gridX + gridW / 2, gridY + gridH / 2, DIM);

        // pages
        int py = height - 26;
        buttons.add(new UiButton(new Rect(gridX, py, 24, 18), Component.literal("<"), false,
                () -> request(page.page() - 1, search.getValue(), page.kind())));
        g.centeredText(font, Component.translatable("ygocraft.binder.page", page.page() + 1, page.pageCount(), page.matching()),
                gridX + 120, py + 5, TEXT);
        buttons.add(new UiButton(new Rect(gridX + 216, py, 24, 18), Component.literal(">"), false,
                () -> request(page.page() + 1, search.getValue(), page.kind())));

        drawDetail(g, new Rect(width - detailW - 12, 54, detailW, height - 54 - 34));
        for (UiButton b : buttons) {
            Rect r = b.rect();
            int bg = b.active() ? BUTTON_ON : r.contains(mouseX, mouseY) ? BUTTON_HOVER : BUTTON;
            g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), bg);
            g.outline(r.x(), r.y(), r.w(), r.h(), b.active() ? GOLD : 0xFF6A7FA8);
            g.centeredText(font, b.label(), r.x() + r.w() / 2, r.y() + (r.h() - 8) / 2, TEXT);
        }
        super.extractRenderState(g, mouseX, mouseY, partialTick);   // champ de recherche
    }

    private void drawCell(GuiGraphicsExtractor g, int i, Rect r, boolean hover) {
        Message.CollectionEntry e = page.entries().get(i);
        if (hover) {
            r = new Rect(r.x() - 3, r.y() - 5, r.w() + 6, r.h() + 6);
            g.fill(r.x() + 3, r.y() + 5, r.x() + r.w() + 3, r.y() + r.h() + 5, 0x70000000);
        }
        ClientImages.CardTexture tex = ClientImages.small(e.cardId());
        if (tex != null) {
            g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, tex.id(), r.x(), r.y(), 0f, 0f, r.w(), r.h(),
                    tex.width(), tex.height(), tex.width(), tex.height());
        } else {
            CardInfo info = info(e.cardId());
            g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), 0xFF6B5A3A);
            if (info != null) g.text(font, font.plainSubstrByWidth(info.name(), r.w() - 3), r.x() + 2, r.y() + 2, 0xFF000000, false);
        }
        String count = "x" + e.count();
        int bw = font.width(count) + 6;
        g.fill(r.x() + r.w() - bw - 1, r.y() + r.h() - 12, r.x() + r.w() - 1, r.y() + r.h() - 1, 0xD0000000);
        g.text(font, count, r.x() + r.w() - bw + 2, r.y() + r.h() - 10, e.count() >= 3 ? GOLD : TEXT, false);
        if (hover) {
            g.outline(r.x() - 1, r.y() - 1, r.w() + 2, r.h() + 2, 0xFFFFF2C0);
            g.outline(r.x() - 3, r.y() - 3, r.w() + 6, r.h() + 6, 0x60FFC83D);
        }
    }

    /** Détail de la carte survolée : illustration, ATK/DEF, nom, type, texte (molette pour défiler). */
    private void drawDetail(GuiGraphicsExtractor g, Rect p) {
        g.fill(p.x(), p.y(), p.x() + p.w(), p.y() + p.h(), PANEL);
        if (hovered < 0) {
            g.textWithWordWrap(font, Component.translatable("ygocraft.binder.hint"), p.x() + 6, p.y() + 6, p.w() - 12, DIM);
            return;
        }
        long id = page.entries().get(hovered).cardId();
        if (id != lastHoveredId) { lastHoveredId = id; detailScroll = 0; }
        CardInfo info = info(id);
        if (info == null) return;
        g.enableScissor(p.x(), p.y(), p.x() + p.w(), p.y() + p.h());
        int top = p.y() - detailScroll;
        int artH = Math.min(p.w() - 8, p.h() / 2);
        ClientImages.CardTexture art = ClientImages.art(id);
        if (art != null) {
            int w = Math.min(p.w() - 8, artH * art.width() / Math.max(1, art.height()));
            g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, art.id(), p.x() + (p.w() - w) / 2, top + 4, 0f, 0f,
                    w, artH, art.width(), art.height(), art.width(), art.height());
        }
        int y = top + 8 + artH;
        y = wrap(g, Component.literal(info.name()), p.x() + 6, y, p.w() - 14, GOLD) + 2;
        if (info.isMonster()) {
            y = wrap(g, Component.literal("ATK ").withColor(0xFF8A5C).append(Component.literal(info.atk() + "  ").withColor(0xFFFFFF))
                    .append(Component.literal("DEF ").withColor(0x6CB8FF)).append(Component.literal(String.valueOf(info.def())).withColor(0xFFFFFF)),
                    p.x() + 6, y, p.w() - 14, TEXT) + 2;
            y = wrap(g, Component.translatable("ygocraft.ui.level", info.level()).append(" " + info.attribute() + " " + info.race()),
                    p.x() + 6, y, p.w() - 14, DIM) + 4;
        } else {
            y = wrap(g, Component.literal(info.kind() + " (" + info.subtype() + ")"), p.x() + 6, y, p.w() - 14, DIM) + 4;
        }
        y = wrap(g, Component.literal(info.text()), p.x() + 6, y, p.w() - 14, TEXT) + 4;
        g.disableScissor();
        detailMaxScroll = Math.max(0, y + detailScroll - (p.y() + p.h()));
    }

    private int wrap(GuiGraphicsExtractor g, Component text, int x, int y, int width, int color) {
        g.textWithWordWrap(font, text, x, y, width, color);
        return y + font.split(text, width).size() * font.lineHeight;
    }

    private static CardInfo info(long id) {
        return ClientCardData.get(id, Minecraft.getInstance().getLanguageManager().getSelected());
    }

    // =========================================================================== entrées

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (UiButton b : List.copyOf(buttons)) {
            if (b.rect().contains(event.x(), event.y())) { b.onClick().run(); return true; }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (detailMaxScroll > 0 && mouseX > width - Math.max(140, width / 5) - 12) {
            detailScroll = (int) Math.max(0, Math.min(detailMaxScroll, detailScroll - scrollY * 12));
            return true;
        }
        // molette sur la grille = page suivante / précédente
        request(page.page() + (scrollY < 0 ? 1 : -1), search.getValue(), page.kind());
        return true;
    }

    /** Tests client : tape une recherche comme le ferait le joueur. */
    public void testSearch(String text) { search.setValue(text); }
}
