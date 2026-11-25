package com.ygocraft.mod.client.screen;

import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.client.data.ClientCardData;
import com.ygocraft.mod.client.duel.DuelLayout.Rect;
import com.ygocraft.mod.client.image.ClientImages;
import com.ygocraft.mod.client.network.YgoClientNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Boutique de boosters classiques : liste des boosters (couverture, prix, probabilités), achat, puis ouverture
 * animée — les cartes sont retournées une à une avec un halo de la couleur de leur rareté.
 * Le serveur décide de tout (solde, déblocage, tirage) ; l'écran ne fait qu'afficher.
 */
public final class ShopScreen extends Screen {
    private static final int BG = 0xFF0E1118, PANEL = 0xF0141A28, TEXT = 0xFFFFFFFF, DIM = 0xFFA0A8B8, GOLD = 0xFFFFC83D,
            RED = 0xFFFF5A5A, BUTTON = 0xFF2E3B55, BUTTON_HOVER = 0xFF41557D, BUTTON_OFF = 0xFF262A33;
    private static final long REVEAL_MS = 320, FLIP_MS = 160;

    private record UiButton(Rect rect, Component label, boolean enabled, Runnable onClick) {}

    private Message.ShopState state;
    private Message.BoosterOpened opening;       // non nul = mode ouverture
    private long openingStart;
    private final List<UiButton> buttons = new ArrayList<>();
    private Message.BoosterContents contents;    // non nul = aperçu du contenu d'un booster
    private int contentsPage;
    private int mouseX, mouseY;
    private record CardHit(Rect rect, long cardId) {}
    private final List<CardHit> cardHits = new ArrayList<>();
    private long focusedCard;                    // carte cliquée (détail affiché tant qu'aucune autre n'est survolée)
    private int detailScroll, detailMaxScroll;
    private long detailShown;

    public ShopScreen(Message.ShopState state) {
        super(Component.translatable("ygocraft.shop.title"));
        this.state = state;
    }

    public void update(Message.ShopState s) { this.state = s; }

    /** Aperçu du contenu reçu du serveur. */
    public void contents(Message.BoosterContents c) { this.contents = c; this.contentsPage = 0; }

    public void opened(Message.BoosterOpened o) {
        this.opening = o;
        this.contents = null;
        this.focusedCard = 0;
        this.openingStart = System.currentTimeMillis();
        this.state = new Message.ShopState(false, o.wallet(), state.items(), "");
    }

    @Override public boolean isPauseScreen() { return false; }

    private void buy(String id) { YgoClientNetworking.send(new Message.BuyBooster(id)); }

    // =========================================================================== rendu

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, BG);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        ClientImages.get().tickRenderThread();
        ClientImages.tickPacks();
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        buttons.clear();
        cardHits.clear();
        Component title = Component.translatable("ygocraft.shop.title");
        g.text(font, title, 12, 10, GOLD, true);
        g.text(font, Component.translatable("ygocraft.shop.wallet", state.wallet()), 12 + font.width(title) + 20, 10, DIM, true);
        if (opening != null) drawOpening(g);
        else if (contents != null) drawContents(g);
        if (opening != null || contents != null) drawDetailPanel(g);
        else drawCatalog(g);
        for (UiButton b : buttons) {
            Rect r = b.rect();
            int bg = !b.enabled() ? BUTTON_OFF : r.contains(mouseX, mouseY) ? BUTTON_HOVER : BUTTON;
            g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), bg);
            g.outline(r.x(), r.y(), r.w(), r.h(), b.enabled() ? 0xFF6A7FA8 : 0xFF3A3F4A);
            g.centeredText(font, b.label(), r.x() + r.w() / 2, r.y() + (r.h() - 8) / 2, b.enabled() ? TEXT : DIM);
        }
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    private void drawCatalog(GuiGraphicsExtractor g) {
        if (!state.errorKey().isEmpty())
            g.text(font, Component.translatable(state.errorKey()), 12, 26, RED, true);
        if (state.items().isEmpty()) {
            g.centeredText(font, Component.translatable("ygocraft.shop.empty"), width / 2, height / 2, DIM);
            return;
        }
        int tileW = Math.min(300, width - 24), tileH = 120, x = 12, y = 42;
        for (Message.ShopItem item : state.items()) {
            if (x + tileW > width - 12) { x = 12; y += tileH + 10; }
            Rect t = new Rect(x, y, tileW, tileH);
            g.fill(t.x(), t.y(), t.x() + t.w(), t.y() + t.h(), PANEL);
            g.outline(t.x(), t.y(), t.w(), t.h(), 0xFF6A4FA0);
            int coverH = tileH - 12, coverW = (int) (coverH * 59.0 / 86.0);
            drawPack(g, item, new Rect(t.x() + 6, t.y() + 6, coverW, coverH));
            int tx = t.x() + coverW + 14, tw = t.w() - coverW - 20, ty = t.y() + 6;
            ty = wrap(g, Component.literal(item.name()), tx, ty, tw, GOLD) + 2;
            g.text(font, Component.translatable("ygocraft.shop.price", item.price(), item.cardsPerPack()), tx, ty, TEXT, false);
            ty += 12;
            for (Message.RarityOdds o : item.odds()) {
                g.text(font, Component.translatable("ygocraft.rarity." + o.rarity()).append(" : " + (o.permille() / 10.0) + " %"),
                        tx, ty, rarityColor(o.rarity()), false);
                ty += 10;
            }
            boolean affordable = state.wallet() >= item.price();
            buttons.add(new UiButton(new Rect(t.x() + t.w() - 96, t.y() + t.h() - 24, 90, 18),
                    Component.translatable(affordable ? "ygocraft.shop.buy" : "ygocraft.shop.too_expensive"), affordable,
                    () -> buy(item.id())));
            buttons.add(new UiButton(new Rect(t.x() + t.w() - 192, t.y() + t.h() - 24, 90, 18),
                    Component.translatable("ygocraft.shop.contents"), true,
                    () -> YgoClientNetworking.send(new Message.BoosterContentsRequest(item.id()))));
            x += tileW + 10;
        }
    }

    /** Révélation progressive : chaque carte se retourne (aplatissement puis réapparition) toutes les 320 ms. */
    private void drawOpening(GuiGraphicsExtractor g) {
        List<Message.OpenedCard> cards = opening.cards();
        long elapsed = System.currentTimeMillis() - openingStart;
        int cols = Math.min(cards.size(), 9);
        int rows = (cards.size() + cols - 1) / cols;
        int cardW = Math.min((width - 40 - panelW()) / cols - 8, (int) ((height - 110) / rows / (86.0 / 59.0)) - 4);
        int cardH = (int) Math.round(cardW * 86.0 / 59.0);
        int gridW = cols * (cardW + 8) - 8, left = (width - panelW() - 8 - gridW) / 2, top = 40;
        for (int i = 0; i < cards.size(); i++) {
            Message.OpenedCard c = cards.get(i);
            Rect r = new Rect(left + (i % cols) * (cardW + 8), top + (i / cols) * (cardH + 22), cardW, cardH);
            long t = elapsed - (i + 1) * REVEAL_MS;            // < 0 : pas encore retournée
            if (t < 0) { drawBack(g, r); continue; }
            cardHits.add(new CardHit(r, c.cardId()));          // retournée : survol / clic = détail
            if (t < FLIP_MS) {                                 // retournement : la carte s'affine puis s'élargit
                float k = Math.abs(1f - 2f * t / FLIP_MS);
                int w = Math.max(1, Math.round(r.w() * k));
                Rect f = new Rect(r.x() + (r.w() - w) / 2, r.y(), w, r.h());
                if (t < FLIP_MS / 2) drawBack(g, f); else drawCard(g, c.cardId(), f, true);
                continue;
            }
            int glow = rarityColor(c.rarity());
            boolean shiny = !c.rarity().equals("common") && !c.rarity().contains("short_print");
            if (shiny) {
                int pulse = (int) (120 + 100 * Math.sin((System.currentTimeMillis() + i * 90) / 160.0));
                g.fill(r.x() - 4, r.y() - 4, r.x() + r.w() + 4, r.y() + r.h() + 4, (pulse << 24) | (glow & 0xFFFFFF));
            }
            drawCard(g, c.cardId(), r, true);
            Component rar = Component.translatable("ygocraft.rarity." + c.rarity());
            float s = Math.min(1f, (r.w() + 6) / (float) Math.max(1, font.width(rar)));
            g.pose().pushMatrix();
            g.pose().translate(r.x() + r.w() / 2f, r.y() + r.h() + 4);
            g.pose().scale(s, s);
            g.centeredText(font, rar, 0, 0, glow);
            g.pose().popMatrix();
        }
        boolean done = elapsed > (cards.size() + 1) * REVEAL_MS + FLIP_MS;
        if (done) {
            int cx = (width - panelW() - 8) / 2;
            Message.ShopItem item = state.items().stream().filter(it -> it.id().equals(opening.boosterId())).findFirst().orElse(null);
            int by = height - 30;
            if (item != null) {
                boolean affordable = state.wallet() >= item.price();
                buttons.add(new UiButton(new Rect(cx - 134, by, 130, 20),
                        Component.translatable("ygocraft.shop.again", item.price()), affordable, () -> buy(item.id())));
            }
            buttons.add(new UiButton(new Rect(item != null ? cx + 4 : cx - 65, by, 130, 20), Component.translatable("ygocraft.shop.back"), true,
                    () -> { opening = null; YgoClientNetworking.send(new Message.ShopRequest()); }));
        } else {
            g.centeredText(font, Component.translatable("ygocraft.shop.skip"), (width - panelW() - 8) / 2, height - 24, DIM);
        }
    }


    /** Image du paquet (téléchargée), sinon un paquet dessiné : dégradé de la couleur de l'extension, code et nom. */
    private void drawPack(GuiGraphicsExtractor g, Message.ShopItem item, Rect r) {
        ClientImages.CardTexture tex = ClientImages.pack(item.imageUrl());
        if (tex != null) {
            double k = Math.min(r.w() / (double) tex.width(), r.h() / (double) tex.height());
            int w = (int) Math.round(tex.width() * k), h = (int) Math.round(tex.height() * k);
            int x = r.x() + (r.w() - w) / 2, y = r.y() + (r.h() - h) / 2;
            g.blit(RenderPipelines.GUI_TEXTURED, tex.id(), x, y, 0f, 0f, w, h, tex.width(), tex.height(), tex.width(), tex.height());
            return;
        }
        int hue = item.setCode().hashCode();
        int top = 0xFF000000 | (hue & 0x7F7F7F) | 0x303030, bottom = 0xFF000000 | ((hue >> 1) & 0x3F3F3F);
        g.fillGradient(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), top, bottom);
        g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + 6, 0xFFC0C4CC);                 // soudures du sachet
        g.fill(r.x(), r.y() + r.h() - 6, r.x() + r.w(), r.y() + r.h(), 0xFFC0C4CC);
        g.outline(r.x(), r.y(), r.w(), r.h(), 0xFF1A1D24);
        String code = item.setCode().isEmpty() ? "?" : item.setCode();
        g.pose().pushMatrix();
        g.pose().translate(r.x() + r.w() / 2f, r.y() + r.h() / 2f - 8);
        g.pose().scale(2f, 2f);
        g.centeredText(font, Component.literal(code), 0, 0, GOLD);
        g.pose().popMatrix();
        g.centeredText(font, Component.translatable("ygocraft.shop.pack"), r.x() + r.w() / 2, r.y() + r.h() / 2 + 14, TEXT);
    }

    /** Aperçu du contenu : grille paginée des cartes possibles (rareté en couleur, nombre possédé), survol = nom. */
    private void drawContents(GuiGraphicsExtractor g) {
        Message.ShopItem item = state.items().stream().filter(it -> it.id().equals(contents.boosterId())).findFirst().orElse(null);
        Component title = Component.translatable("ygocraft.shop.contents_title", item == null ? contents.boosterId() : item.name(),
                contents.cards().size());
        g.text(font, title, 12, 26, GOLD, true);
        int gridW = width - 24 - panelW() - 8;
        int cols = Math.max(3, gridW / 44), cardW = gridW / cols - 6, cardH = (int) Math.round(cardW * 86.0 / 59.0);
        int rows = Math.max(1, (height - 40 - 60) / (cardH + 12));
        int perPage = cols * rows, pages = Math.max(1, (contents.cards().size() + perPage - 1) / perPage);
        contentsPage = Math.max(0, Math.min(contentsPage, pages - 1));
        Message.ContentCard hovered = null;
        for (int i = 0; i < perPage; i++) {
            int idx = contentsPage * perPage + i;
            if (idx >= contents.cards().size()) break;
            Message.ContentCard c = contents.cards().get(idx);
            Rect r = new Rect(12 + (i % cols) * (cardW + 6), 40 + (i / cols) * (cardH + 12), cardW, cardH);
            int color = rarityColor(c.rarity());
            g.fill(r.x() - 2, r.y() - 2, r.x() + r.w() + 2, r.y() + r.h() + 2, color);
            drawCard(g, c.cardId(), r, false);
            if (c.owned() == 0) g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), 0x90000000);    // pas encore possédée
            else g.text(font, Component.literal("×" + c.owned()), r.x() + 2, r.y() + r.h() + 2, TEXT, true);
            cardHits.add(new CardHit(r, c.cardId()));
            if (r.contains(mouseX, mouseY)) hovered = c;
        }
        if (hovered != null) {
            var info = ClientCardData.get(hovered.cardId(), com.ygocraft.mod.client.ClientConfig.cardLanguage());
            Component line = Component.literal(info == null ? Long.toString(hovered.cardId()) : info.name()).append(" — ")
                    .append(Component.translatable("ygocraft.rarity." + hovered.rarity()))
                    .append(" — ").append(Component.translatable("ygocraft.shop.owned", hovered.owned()));
            g.centeredText(font, line, (width - panelW()) / 2, height - 46, rarityColor(hovered.rarity()));
        }
        int by = height - 30;
        buttons.add(new UiButton(new Rect(12, by, 24, 20), Component.literal("<"), contentsPage > 0, () -> contentsPage--));
        g.centeredText(font, Component.literal((contentsPage + 1) + " / " + pages), 12 + 24 + 22, by + 6, DIM);
        buttons.add(new UiButton(new Rect(12 + 24 + 44, by, 24, 20), Component.literal(">"), contentsPage < pages - 1, () -> contentsPage++));
        if (item != null) {
            boolean affordable = state.wallet() >= item.price();
            buttons.add(new UiButton(new Rect(width - 218, by, 100, 20),
                    Component.translatable(affordable ? "ygocraft.shop.buy" : "ygocraft.shop.too_expensive"), affordable,
                    () -> { contents = null; buy(item.id()); }));
        }
        buttons.add(new UiButton(new Rect(width - 112, by, 100, 20), Component.translatable("ygocraft.shop.back"), true,
                () -> contents = null));
    }

    private int panelW() { return Math.max(130, width / 4); }

    /** Détail de la carte survolée (sinon de la dernière cliquée) à droite de l'ouverture / de l'aperçu du contenu. */
    private void drawDetailPanel(GuiGraphicsExtractor g) {
        Rect p = new Rect(width - panelW() - 8, 40, panelW(), height - 40 - 40);
        long id = focusedCard;
        for (CardHit h : cardHits) if (h.rect().contains(mouseX, mouseY)) id = h.cardId();
        if (id == 0) {
            g.fill(p.x(), p.y(), p.x() + p.w(), p.y() + p.h(), CardDetailPanel.PANEL);
            g.textWithWordWrap(font, Component.translatable("ygocraft.shop.detail_hint"), p.x() + 6, p.y() + 6, p.w() - 12, DIM);
            return;
        }
        if (id != detailShown) { detailShown = id; detailScroll = 0; }
        detailMaxScroll = CardDetailPanel.draw(g, font, p, id, detailScroll, rarityLine(id));
    }

    /** Rareté (et nombre possédé dans l'aperçu du contenu) de la carte affichée. */
    private Component rarityLine(long id) {
        if (contents != null)
            for (Message.ContentCard c : contents.cards())
                if (c.cardId() == id) return Component.translatable("ygocraft.rarity." + c.rarity()).withColor(rarityColor(c.rarity()) & 0xFFFFFF)
                        .append(Component.literal(" — ").append(Component.translatable("ygocraft.shop.owned", c.owned())).withColor(0xFFFFFF));
        if (opening != null)
            for (Message.OpenedCard c : opening.cards())
                if (c.cardId() == id) return Component.translatable("ygocraft.rarity." + c.rarity()).withColor(rarityColor(c.rarity()) & 0xFFFFFF);
        return null;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if ((opening != null || contents != null) && mouseX > width - panelW() - 8 && detailMaxScroll > 0) {
            detailScroll = (int) Math.max(0, Math.min(detailMaxScroll, detailScroll - scrollY * 12));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
    private void drawCard(GuiGraphicsExtractor g, long cardId, Rect r, boolean full) {
        ClientImages.CardTexture tex = ClientImages.small(cardId);
        if (tex != null) {
            g.blit(RenderPipelines.GUI_TEXTURED, tex.id(), r.x(), r.y(), 0f, 0f, r.w(), r.h(), tex.width(), tex.height(), tex.width(), tex.height());
        } else {
            g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), 0xFF6B5A3A);
            var info = ClientCardData.get(cardId, com.ygocraft.mod.client.ClientConfig.cardLanguage());
            if (info != null && r.w() > 20) g.text(font, font.plainSubstrByWidth(info.name(), r.w() - 3), r.x() + 2, r.y() + 2, 0xFF000000, false);
        }
    }

    /** Dos de carte (même style que l'écran de duel ; image perso si le joueur en a mis une). */
    private void drawBack(GuiGraphicsExtractor g, Rect r) {
        ClientImages.CardTexture custom = ClientImages.cardBack();
        if (custom != null) {
            g.blit(RenderPipelines.GUI_TEXTURED, custom.id(), r.x(), r.y(), 0f, 0f, r.w(), r.h(), custom.width(), custom.height(), custom.width(), custom.height());
            return;
        }
        g.fillGradient(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), 0xFF7A4A22, 0xFF3E200C);
        g.outline(r.x(), r.y(), r.w(), r.h(), 0xFF1E0F05);
        int cx = r.x() + r.w() / 2, cy = r.y() + r.h() / 2;
        int[] colors = {0xFFC08040, 0xFF2A1406, 0xFFE8842A, 0xFF140804};
        float[] scale = {0.8f, 0.66f, 0.5f, 0.3f};
        for (int i = 0; i < colors.length; i++) {
            int a = Math.round(r.w() / 2f * scale[i]), b = Math.round(r.h() / 2f * scale[i]);
            for (int dy = -b; dy < b; dy += 2) {
                double tt = (dy + 1.0) / Math.max(1, b);
                int half = (int) Math.round(a * Math.sqrt(Math.max(0, 1 - tt * tt)));
                if (half > 0) g.fill(cx - half, cy + dy, cx + half, cy + dy + 2, colors[i]);
            }
        }
    }

    private static int rarityColor(String rarity) {
        return switch (rarity) {
            case "rare" -> 0xFFD8D8E8;
            case "super_rare" -> 0xFF4FC3F7;
            case "ultra_rare" -> 0xFFFFD54F;
            case "secret_rare" -> 0xFFE1A8FF;
            default -> 0xFFB0B4BC;
        };
    }

    private int wrap(GuiGraphicsExtractor g, Component text, int x, int y, int width, int color) {
        g.textWithWordWrap(font, text, x, y, width, color);
        return y + font.split(text, width).size() * font.lineHeight;
    }

    // =========================================================================== entrées

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (UiButton b : List.copyOf(buttons)) {
            if (b.rect().contains(event.x(), event.y())) { if (b.enabled()) b.onClick().run(); return true; }
        }
        for (CardHit h : List.copyOf(cardHits))
            if (h.rect().contains(event.x(), event.y())) { focusedCard = h.cardId(); return true; }   // clic = détail épinglé
        if (opening != null) openingStart = 0;                 // clic pendant l'ouverture : tout révéler
        return super.mouseClicked(event, doubleClick);
    }

    // =========================================================================== tests client

    public Message.ShopState state() { return state; }

    public Message.BoosterOpened opening() { return opening; }

    public void testBuy(String boosterId) { buy(boosterId); }

    public void testFocusCard(long cardId) { focusedCard = cardId; }

    public Message.BoosterContents contentsShown() { return contents; }

    public void testShowContents(String boosterId) { YgoClientNetworking.send(new Message.BoosterContentsRequest(boosterId)); }
}
