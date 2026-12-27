package com.ygocraft.mod.client.screen;

import com.ygocraft.mod.client.api.Theme;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.Message.CollectionEntry;
import com.ygocraft.core.protocol.Message.TradeOp;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Écran d'échange : à gauche ma collection (clic = offrir un exemplaire de plus), à droite mon offre (clic = retirer un
 * exemplaire) et celle de l'autre joueur, la monnaie offerte, puis la double confirmation « Prêt » → « Confirmer »
 * (possible seulement 3 s après la dernière modification). Le serveur décide de tout.
 */
public final class TradeScreen extends Screen {
    private static final int TEXT = Theme.TEXT, DIM = Theme.DIM, GOLD = Theme.GOLD, RED = Theme.RED, GREEN = Theme.GREEN;
    private static final int CARD_W = 34, CARD_H = 50, SMALL_W = 24, SMALL_H = 35;

    private record UiButton(Rect rect, Component label, boolean enabled, Theme.Style style, Runnable onClick) {
        UiButton(Rect rect, Component label, boolean enabled, Runnable onClick) { this(rect, label, enabled, Theme.Style.STD, onClick); }
    }
    private record CardSlot(Rect rect, long cardId) {}

    private Message.TradeState state;
    private long receivedAt;
    private int page;
    private boolean closedByServer;
    private final List<UiButton> buttons = new ArrayList<>();
    private final List<CardSlot> collectionSlots = new ArrayList<>(), offerSlots = new ArrayList<>();

    public TradeScreen(Message.TradeState state) {
        super(Component.translatable("ygocraft.trade.title", state.partnerName()));
        update(state);
    }

    public void update(Message.TradeState s) {
        this.state = s;
        this.receivedAt = System.currentTimeMillis();
    }

    /** Le serveur a terminé l'échange (fait, annulé, joueur parti). */
    public void closedByServer() {
        closedByServer = true;
        Minecraft.getInstance().gui.setScreen(null);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void removed() {
        if (!closedByServer) YgoClientNetworking.send(new Message.TradeAction(TradeOp.CANCEL, 0, 0));
        super.removed();
    }

    private static void send(TradeOp op, long cardId, long amount) {
        YgoClientNetworking.send(new Message.TradeAction(op, cardId, amount));
    }

    private Map<Long, Integer> myOffer() {
        Map<Long, Integer> m = new HashMap<>();
        for (CollectionEntry e : state.myOffer()) m.put(e.cardId(), e.count());
        return m;
    }

    private long lockLeft() { return Math.max(0, state.lockMs() - (System.currentTimeMillis() - receivedAt)); }

    // =========================================================================== rendu

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        Theme.wall(g, width, height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        ClientImages.get().tickRenderThread();
        buttons.clear();
        collectionSlots.clear();
        offerSlots.clear();
        Component title = Component.translatable("ygocraft.trade.title", state.partnerName());
        Theme.topBar(g, width, 19);
        g.text(font, title, 12, 6, GOLD, true);
        WalletHud.amount(g, font, state.wallet(), 12 + font.width(title) + 20, 5, GOLD);   // pièce + solde
        if (!state.messageKey().isEmpty()) g.text(font, Component.translatable(state.messageKey()), 12, 21, RED, true);

        int split = Math.max(200, width * 11 / 20);
        drawCollection(g, new Rect(8, 32, split - 14, height - 40), mouseX, mouseY);
        int rx = split, rw = width - split - 8;
        int half = (height - 32 - 58) / 2;
        drawOffer(g, new Rect(rx, 32, rw, half), Component.translatable("ygocraft.trade.my_offer"),
                state.myOffer(), state.myCurrency(), state.myStage(), true, mouseX, mouseY);
        drawOffer(g, new Rect(rx, 36 + half, rw, half), Component.translatable("ygocraft.trade.their_offer", state.partnerName()),
                state.theirOffer(), state.theirCurrency(), state.theirStage(), false, mouseX, mouseY);
        drawActions(g, new Rect(rx, height - 50, rw, 46));

        for (UiButton b : buttons) {
            Rect r = b.rect();
            Theme.button(g, font, r, b.label(), b.style(), b.enabled(), r.contains(mouseX, mouseY));
        }
        drawTooltip(g, mouseX, mouseY);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    private void drawCollection(GuiGraphicsExtractor g, Rect p, int mx, int my) {
        Theme.panel(g, p, false);
        Theme.band(g, p);
        Theme.fitted(g, font, Component.translatable("ygocraft.trade.collection"), new Rect(p.x() + 7, p.y() + 5, p.w() - 14, 9), GOLD);
        int cols = Math.max(1, (p.w() - 12) / (CARD_W + 6)), rows = Math.max(1, (p.h() - 44) / (CARD_H + 14));
        int perPage = cols * rows, pages = Math.max(1, (state.myCollection().size() + perPage - 1) / perPage);
        page = Math.min(page, pages - 1);
        Map<Long, Integer> offered = myOffer();
        List<CollectionEntry> all = state.myCollection();
        for (int i = 0; i < perPage && page * perPage + i < all.size(); i++) {
            CollectionEntry e = all.get(page * perPage + i);
            Rect r = new Rect(p.x() + 6 + (i % cols) * (CARD_W + 6), p.y() + 18 + (i / cols) * (CARD_H + 14), CARD_W, CARD_H);
            int left = e.count() - offered.getOrDefault(e.cardId(), 0);
            drawCard(g, e.cardId(), r);
            if (left <= 0) g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), 0xA0000000);
            else if (r.contains(mx, my)) g.outline(r.x() - 1, r.y() - 1, r.w() + 2, r.h() + 2, GOLD);
            g.centeredText(font, Component.literal("x" + left), r.x() + r.w() / 2, r.y() + r.h() + 2, left > 0 ? TEXT : DIM);
            if (left > 0) collectionSlots.add(new CardSlot(r, e.cardId()));
        }
        if (all.isEmpty()) g.centeredText(font, Component.translatable("ygocraft.trade.nothing"), p.x() + p.w() / 2, p.y() + p.h() / 2, DIM);
        int by = p.y() + p.h() - 22;
        buttons.add(new UiButton(new Rect(p.x() + 6, by, 20, 16), Component.literal("<"), page > 0, () -> page--));
        buttons.add(new UiButton(new Rect(p.x() + p.w() - 26, by, 20, 16), Component.literal(">"), page < pages - 1, () -> page++));
        g.centeredText(font, Component.literal((page + 1) + " / " + pages), p.x() + p.w() / 2, by + 4, DIM);
    }

    private void drawOffer(GuiGraphicsExtractor g, Rect p, Component title, List<CollectionEntry> cards, long currency,
                           int stage, boolean mine, int mx, int my) {
        Theme.panel(g, p, stage > 0);
        Theme.band(g, p);
        if (stage == 2) g.outline(p.x(), p.y(), p.w(), p.h(), GREEN);
        Component st = Component.translatable("ygocraft.trade.stage." + stage);
        Theme.fitted(g, font, title, new Rect(p.x() + 7, p.y() + 5, p.w() - font.width(st) - 20, 9), GOLD);
        g.text(font, st, p.x() + p.w() - font.width(st) - 7, p.y() + 5, stage == 2 ? GREEN : stage == 1 ? GOLD : DIM, false);
        // taille des miniatures adaptée à la hauteur du panneau (échelle d'interface élevée = petits panneaux)
        int sh = Math.max(14, Math.min(SMALL_H, p.h() - 18 - 22 - 10)), sw = Math.max(10, sh * 59 / 86);
        int cols = Math.max(1, (p.w() - 12) / (sw + 4));
        int i = 0;
        for (CollectionEntry e : cards) {
            Rect r = new Rect(p.x() + 6 + (i % cols) * (sw + 4), p.y() + 18 + (i / cols) * (sh + 12), sw, sh);
            if (r.y() + r.h() + 10 > p.y() + p.h() - 20) {           // plus de place : « +N » pour le reste
                Theme.tag(g, font, "+" + (cards.size() - i), p.x() + p.w() - 6, p.y() + p.h() - 20, 40, TEXT, true, 1);
                break;
            }
            drawCard(g, e.cardId(), r);
            if (mine && r.contains(mx, my)) g.outline(r.x() - 1, r.y() - 1, r.w() + 2, r.h() + 2, RED);
            g.centeredText(font, Component.literal("x" + e.count()), r.x() + r.w() / 2, r.y() + r.h() + 1, TEXT);
            if (mine) offerSlots.add(new CardSlot(r, e.cardId()));
            else collectionSlots.add(new CardSlot(r, -e.cardId() - 1));   // survol seulement (identifiant négatif = pas cliquable)
            i++;
        }
        int cy = p.y() + p.h() - 18;
        WalletHud.coin(g, p.x() + 6, cy + 2, 10);
        int step = mine ? Math.min(28, (p.w() - 40) / 4) : 0;            // petite fenêtre : boutons plus étroits, montant seul
        Theme.fitted(g, font, mine && step < 28 ? Component.literal(WalletHud.format(currency)) : Component.translatable("ygocraft.trade.currency", WalletHud.format(currency)),
                new Rect(p.x() + 18, cy + 3, p.w() - 23 - 4 * step, 9), GOLD);
        if (mine) {
            int[] deltas = {-100, -10, 10, 100};
            int bx = p.x() + p.w() - 4 * step - 4;
            for (int d : deltas) {
                long target = Math.max(0, Math.min(state.wallet(), currency + d));
                buttons.add(new UiButton(new Rect(bx, cy, step - 1, 14), Component.literal((d > 0 ? "+" : "") + d), target != currency,
                        () -> send(TradeOp.SET_CURRENCY, 0, target)));
                bx += step;
            }
        }
    }

    private void drawActions(GuiGraphicsExtractor g, Rect p) {
        int bw = (p.w() - 8) / 3;
        boolean ready = state.myStage() >= 1;
        boolean bothReady = state.myStage() >= 1 && state.theirStage() >= 1;
        long lock = lockLeft();
        buttons.add(new UiButton(new Rect(p.x(), p.y() + 4, bw, 20),
                Component.translatable(ready ? "ygocraft.trade.unready" : "ygocraft.trade.ready"), true, ready ? Theme.Style.STD : Theme.Style.MAIN,
                () -> send(ready ? TradeOp.UNREADY : TradeOp.READY, 0, 0)));
        Component confirm = lock > 0 && bothReady
                ? Component.translatable("ygocraft.trade.confirm_in", (lock + 999) / 1000)
                : Component.translatable("ygocraft.trade.confirm");
        buttons.add(new UiButton(new Rect(p.x() + bw + 4, p.y() + 4, bw, 20), confirm,
                bothReady && lock == 0 && state.myStage() < 2, Theme.Style.MAIN, () -> send(TradeOp.CONFIRM, 0, 0)));
        buttons.add(new UiButton(new Rect(p.x() + 2 * (bw + 4), p.y() + 4, bw, 20), Component.translatable("ygocraft.trade.cancel"), true, Theme.Style.DANGER,
                this::onClose));
        Theme.inset(g, new Rect(p.x(), p.y() + 27, p.w(), 21));
        Theme.fitted(g, font, Component.translatable("ygocraft.trade.hint"), new Rect(p.x() + 4, p.y() + 29, p.w() - 8, 18), DIM);
    }

    private void drawTooltip(GuiGraphicsExtractor g, int mx, int my) {
        List<CardSlot> all = new ArrayList<>(collectionSlots);
        all.addAll(offerSlots);
        for (CardSlot s : all) {
            if (!s.rect().contains(mx, my)) continue;
            long id = s.cardId() < 0 ? -s.cardId() - 1 : s.cardId();
            var info = ClientCardData.get(id, com.ygocraft.mod.client.ClientConfig.cardLanguage());
            if (info == null) return;
            g.nextStratum();                                   // l'infobulle recouvre les textes derrière elle
            String name = info.name();
            int w = font.width(name) + 8, x = Math.min(mx + 10, width - w - 2), y = Math.max(2, my - 14);
            g.fill(x, y, x + w, y + 14, Theme.INK);
            g.outline(x, y, w, 14, GOLD);
            g.text(font, name, x + 4, y + 3, TEXT, false);
            return;
        }
    }

    private void drawCard(GuiGraphicsExtractor g, long cardId, Rect r) {
        ClientImages.CardTexture tex = ClientImages.small(cardId);
        if (tex != null) {
            g.blit(RenderPipelines.GUI_TEXTURED, tex.id(), r.x(), r.y(), 0f, 0f, r.w(), r.h(), tex.width(), tex.height(), tex.width(), tex.height());
        } else {
            g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), 0xFF6B5A3A);
        }
        BanlistIcon.drawTopRight(g, font, cardId, r.x(), r.y(), r.w(), BanlistIcon.sizeFor(r.w()));   // interdite / limitée
    }

    // =========================================================================== entrées

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (UiButton b : List.copyOf(buttons)) {
            if (b.rect().contains(event.x(), event.y())) { if (b.enabled()) b.onClick().run(); return true; }
        }
        Map<Long, Integer> offered = myOffer();
        for (CardSlot s : List.copyOf(collectionSlots)) {
            if (s.cardId() >= 0 && s.rect().contains(event.x(), event.y())) {
                offer(s.cardId(), offered.getOrDefault(s.cardId(), 0) + 1);
                return true;
            }
        }
        for (CardSlot s : List.copyOf(offerSlots)) {
            if (s.rect().contains(event.x(), event.y())) {
                offer(s.cardId(), offered.getOrDefault(s.cardId(), 0) - 1);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void offer(long cardId, int count) { send(TradeOp.SET_CARD, cardId, Math.max(0, count)); }

    // =========================================================================== tests client

    public Message.TradeState state() { return state; }

    public void testOffer(long cardId, int count) { offer(cardId, count); }

    public void testReady() { send(TradeOp.READY, 0, 0); }

    public void testConfirm() { send(TradeOp.CONFIRM, 0, 0); }

    /** Tests client : boutons hors de l'écran ou qui se chevauchent. */
    public List<String> testLayoutProblems() {
        return DiskFrame.overlaps(width, height, buttons.stream().map(UiButton::rect).toList(), buttons.stream().map(b -> b.label().getString()).toList());
    }
}
