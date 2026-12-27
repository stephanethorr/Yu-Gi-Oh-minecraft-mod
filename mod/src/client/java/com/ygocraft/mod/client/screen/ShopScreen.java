package com.ygocraft.mod.client.screen;

import com.ygocraft.mod.client.api.Theme;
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
    private static final int TEXT = Theme.TEXT, DIM = Theme.DIM, GOLD = Theme.GOLD, RED = Theme.RED;
    private static final long REVEAL_MS = 320, FLIP_MS = 160;

    private record UiButton(Rect rect, Component label, boolean enabled, Theme.Style style, Runnable onClick) {
        UiButton(Rect rect, Component label, boolean enabled, Runnable onClick) { this(rect, label, enabled, Theme.Style.STD, onClick); }
    }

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
    private int catalogScroll, catalogMaxScroll;            // liste des paquets : molette + barre de défilement
    private Rect catalogArea = new Rect(0, 0, 0, 0);
    private final java.util.Map<String, Rect> tileRects = new java.util.HashMap<>();   // tuiles (position à l'écran), tests
    private boolean draggingBar;
    private boolean specialTab;                            // onglet « Spéciales » (sinon « Extensions »)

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
        this.tearPlayed = false;
        this.soundsPlayed.clear();
        this.state = new Message.ShopState(false, o.wallet(), state.items(), "");
    }

    @Override public boolean isPauseScreen() { return false; }

    /** Nombre demandé au dernier achat (pour « Encore ») ; {@link Message.BuyBooster#MAX} = x Max. */
    private int lastCount = 1;

    private void buy(String id) { buy(id, 1); }

    /** x1 / x5 / x10 / x Max ({@code count} = 0) : le serveur revérifie le solde pour tout le lot. */
    private void buy(String id, int count) {
        lastCount = count;
        YgoClientNetworking.send(new Message.BuyBooster(id, count));
    }

    /** Boutons d'achat x1, x5, x10, x Max, alignés à droite de {@code right}, sur la ligne {@code y}. */
    private void buyButtons(Message.ShopItem item, int right, int y, int h) {
        int max = com.ygocraft.core.booster.BoosterShop.maxAffordable(state.wallet(), item.price());
        int[][] specs = {{1, 30}, {5, 30}, {10, 36}};
        Component maxLabel = Component.translatable("ygocraft.shop.buy_max", max);
        int maxW = Math.max(52, font.width(maxLabel) + 8);
        int x = right - maxW;
        buttons.add(new UiButton(new Rect(x, y, maxW, h), maxLabel, max >= 1, Theme.Style.MAIN, () -> buy(item.id(), Message.BuyBooster.MAX)));
        for (int i = specs.length - 1; i >= 0; i--) {
            int n = specs[i][0], w = specs[i][1];
            x -= w + 4;
            buttons.add(new UiButton(new Rect(x, y, w, h), Component.literal("x" + n), max >= n, Theme.Style.MAIN, () -> buy(item.id(), n)));
        }
    }

    // =========================================================================== rendu

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        Theme.wall(g, width, height);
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
        Theme.topBar(g, width, 20);
        g.text(font, title, 12, 6, GOLD, true);
        WalletHud.amount(g, font, state.wallet(), 12 + font.width(title) + 20, 5, GOLD);   // pièce + solde
        if (opening != null) drawOpening(g);
        else if (contents != null) drawContents(g);
        if (opening != null || contents != null) drawDetailPanel(g);
        else drawCatalog(g);
        for (UiButton b : buttons) {
            Rect r = b.rect();
            Theme.button(g, font, r, b.label(), b.style(), b.enabled(), r.contains(mouseX, mouseY));
        }
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    private void drawCatalog(GuiGraphicsExtractor g) {
        tab(g, 12, "ygocraft.shop.tab.sets", false);
        tab(g, 12 + TAB_W + 4, "ygocraft.shop.tab.special", true);
        boolean error = !state.errorKey().isEmpty();
        if (error) g.text(font, Component.translatable(state.errorKey()), 12, 44, RED, true);
        List<Message.ShopItem> items = state.items().stream().filter(it -> it.special() == specialTab).toList();
        if (items.isEmpty()) {
            catalogMaxScroll = 0;
            tileRects.clear();
            g.centeredText(font, Component.translatable("ygocraft.shop.empty"), width / 2, height / 2, DIM);
            return;
        }
        // zone défilante : toutes les tuiles restent atteignables quelle que soit la taille de l'interface
        int barW = 6, areaTop = error ? 56 : 42, areaBottom = height - 6;
        int tileW = Math.min(300, width - 24 - barW - 4), tileH = 128;
        int perRow = Math.max(1, (width - 24 - barW - 4 + 10) / (tileW + 10));
        int rows = (items.size() + perRow - 1) / perRow;
        catalogArea = new Rect(12, areaTop, width - 24, areaBottom - areaTop);
        catalogMaxScroll = Math.max(0, rows * (tileH + 10) - 10 + 2 - catalogArea.h());
        catalogScroll = Math.clamp(catalogScroll, 0, catalogMaxScroll);
        tileRects.clear();
        g.enableScissor(catalogArea.x(), catalogArea.y(), catalogArea.x() + catalogArea.w(), catalogArea.y() + catalogArea.h());
        for (int idx = 0; idx < items.size(); idx++) {
            Message.ShopItem item = items.get(idx);
            int x = 12 + (idx % perRow) * (tileW + 10), y = areaTop + 2 + (idx / perRow) * (tileH + 10) - catalogScroll;
            Rect t = new Rect(x, y, tileW, tileH);
            tileRects.put(item.id(), t);
            if (y + tileH < areaTop || y > areaBottom) continue;           // hors de la zone visible
            Theme.panel(g, t, false);
            int coverH = tileH - 12, coverW = (int) (coverH * 59.0 / 86.0);
            drawPack(g, item, new Rect(t.x() + 6, t.y() + 6, coverW, coverH));
            int tx = t.x() + coverW + 14, tw = t.w() - coverW - 20, ty = t.y() + 6;
            ty = wrap(g, displayName(item), tx, ty, tw, GOLD) + 2;
            if (com.ygocraft.core.booster.SealedBoosters.RANDOM_ID.equals(item.id()))
                ty = wrap(g, Component.translatable("ygocraft.shop.random.hint"), tx, ty, tw, DIM) + 2;
            g.text(font, Component.translatable("ygocraft.shop.price", item.price(), item.cardsPerPack()), tx, ty, TEXT, false);
            ty += 12;
            // probabilités sur deux colonnes (place pour les deux rangées de boutons en bas)
            int colW = tw / 2, oddsBottom = t.y() + t.h() - 48;
            for (int i = 0; i < item.odds().size(); i++) {
                Message.RarityOdds o = item.odds().get(i);
                int oy = ty + (i / 2) * 10;
                if (oy + 8 > oddsBottom) break;
                Component line = Component.translatable("ygocraft.rarity." + o.rarity()).append(" : " + (o.permille() / 10.0) + " %");
                Theme.fitted(g, font, line, new Rect(tx + (i % 2) * colW, oy, colW - 4, 9), rarityColor(o.rarity()));
            }
            int right = t.x() + t.w() - 6;
            if (item.locked()) {                               // extension pas encore débloquée : grisé + cadenas
                drawLocked(g, t, new Rect(t.x() + 6, t.y() + 6, coverW, coverH), tx);
                continue;
            }
            if (state.wallet() < item.price())
                g.text(font, Component.translatable("ygocraft.shop.too_expensive"), tx, t.y() + t.h() - 41, RED, false);
            // boutons : seulement ceux entièrement visibles (ils sont dessinés hors de la zone découpée)
            int before = buttons.size();
            buttons.add(new UiButton(new Rect(right - 90, t.y() + t.h() - 46, 90, 18),
                    Component.translatable("ygocraft.shop.contents"), true,
                    () -> YgoClientNetworking.send(new Message.BoosterContentsRequest(item.id()))));
            buyButtons(item, right, t.y() + t.h() - 24, 18);
            buttons.subList(before, buttons.size()).removeIf(b -> b.rect().y() < areaTop || b.rect().y() + b.rect().h() > areaBottom);
        }
        g.disableScissor();
        if (catalogMaxScroll > 0) {                            // barre de défilement (glissable)
            Rect bar = scrollBar(), thumb = scrollThumb();
            Theme.inset(g, bar);
            boolean hot = draggingBar || thumb.contains(mouseX, mouseY);
            g.fill(thumb.x(), thumb.y(), thumb.x() + thumb.w(), thumb.y() + thumb.h(), hot ? GOLD : Theme.GOLD_DARK);
        }
    }

    private static final int TAB_W = 76;

    /** Onglet de la boutique ; l'onglet ouvert est enfoncé. */
    private void tab(GuiGraphicsExtractor g, int x, String key, boolean special) {
        buttons.add(new UiButton(new Rect(x, 22, TAB_W, 16), Component.translatable(key), true, specialTab == special ? Theme.Style.ON : Theme.Style.STD,
                () -> { specialTab = special; catalogScroll = 0; }));
    }

    private Rect scrollBar() { return new Rect(width - 12 - 6, catalogArea.y(), 6, catalogArea.h()); }

    private Rect scrollThumb() {
        Rect bar = scrollBar();
        int total = catalogArea.h() + catalogMaxScroll;
        int th = Math.max(16, bar.h() * catalogArea.h() / Math.max(1, total));
        int ty = bar.y() + (catalogMaxScroll == 0 ? 0 : (bar.h() - th) * catalogScroll / catalogMaxScroll);
        return new Rect(bar.x(), ty, bar.w(), th);
    }

    private void dragBarTo(double mouseY) {
        Rect bar = scrollBar(), thumb = scrollThumb();
        double f = (mouseY - bar.y() - thumb.h() / 2.0) / Math.max(1, bar.h() - thumb.h());
        catalogScroll = (int) Math.round(Math.clamp(f, 0.0, 1.0) * catalogMaxScroll);
    }

    /** Nom affiché : le Booster aléatoire est traduit, les autres gardent le nom de leur extension. */
    static Component displayName(Message.ShopItem item) {
        return com.ygocraft.core.booster.SealedBoosters.RANDOM_ID.equals(item.id())
                ? Component.translatable("item.ygocraft.sealed_booster.random") : Component.literal(item.name());
    }

    /**
     * Booster verrouillé : toute la tuile est voilée de gris (textes compris — d'où la nouvelle strate), avec un
     * cadenas dessiné par-dessus la couverture et la mention « Verrouillé ». Aucun bouton d'achat ni d'aperçu.
     */
    private void drawLocked(GuiGraphicsExtractor g, Rect tile, Rect cover, int textX) {
        g.nextStratum();
        g.fill(tile.x(), tile.y(), tile.x() + tile.w(), tile.y() + tile.h(), 0xB01C1512);
        int unit = Math.max(2, Math.min(cover.w(), cover.h()) / 14);     // taille d'un « pixel » du cadenas
        drawPadlock(g, cover.x() + cover.w() / 2, cover.y() + cover.h() / 2, unit);
        g.text(font, Component.translatable("ygocraft.shop.locked"), textX, tile.y() + tile.h() - 36, 0xFFE0E0E0, true);
        g.text(font, font.plainSubstrByWidth(Component.translatable("ygocraft.shop.locked.hint").getString(),
                tile.x() + tile.w() - 8 - textX), textX, tile.y() + tile.h() - 24, DIM, false);
    }

    /** Cadenas en pixel art (anse + corps doré + serrure), centré sur ({@code cx}, {@code cy}). */
    private static void drawPadlock(GuiGraphicsExtractor g, int cx, int cy, int u) {
        int bodyW = 8 * u, bodyH = 6 * u, left = cx - bodyW / 2, top = cy - u;
        int dark = 0xFF3A2A08, gold = 0xFFE0B030, light = 0xFFFFE08A, steel = 0xFFB8BEC8, steelDark = 0xFF5E646E;
        // anse (arc d'acier) : deux montants et le haut
        g.fill(left + u, top - 4 * u, left + 2 * u + u, top, steelDark);
        g.fill(left + bodyW - 3 * u, top - 4 * u, left + bodyW - u, top, steelDark);
        g.fill(left + u, top - 5 * u, left + bodyW - u, top - 3 * u, steelDark);
        g.fill(left + 2 * u, top - 4 * u, left + 3 * u, top, steel);
        g.fill(left + bodyW - 3 * u, top - 4 * u, left + bodyW - 2 * u, top, steel);
        g.fill(left + 2 * u, top - 5 * u, left + bodyW - 2 * u, top - 4 * u, steel);
        // corps
        g.fill(left - u / 2, top - u / 2, left + bodyW + u / 2, top + bodyH + u / 2, dark);
        g.fill(left, top, left + bodyW, top + bodyH, gold);
        g.fill(left, top, left + bodyW, top + u, light);
        // serrure
        g.fill(cx - u, top + 2 * u, cx + u, top + 3 * u + u / 2, dark);
        g.fill(cx - u / 2, top + 3 * u, cx + u / 2, top + 5 * u, dark);
    }

    /** Intro d'un paquet seul (effets activés) : il tremble, puis se déchire par le haut. */
    private static final long INTRO_MS = 750, TEAR_AT = 480;
    private boolean tearPlayed;
    private final java.util.Set<Integer> soundsPlayed = new java.util.HashSet<>();

    /**
     * Révélation progressive : le paquet tremble et se déchire, puis chaque carte se retourne (aplatissement puis
     * réapparition) toutes les 320 ms. Super Rare et au-dessus : un son propre à la rareté ; Ultra / Secret Rare :
     * éclair blanc, rayons de lumière, rebond de la carte et étincelles. Sans le réglage « Sons et animations » :
     * tout est montré d'un coup, sans son.
     */
    private void drawOpening(GuiGraphicsExtractor g) {
        if (opening.packs() > 1 || opening.cards().size() > 18) { drawBulkOpening(g); return; }
        List<Message.OpenedCard> cards = opening.cards();
        boolean fx = ClientFx.on();
        long now = System.currentTimeMillis();
        long elapsed = fx ? now - openingStart : 3_600_000;
        long intro = fx && openingStart != 0 ? INTRO_MS : 0;
        if (elapsed < intro) { drawPackIntro(g, elapsed); return; }
        elapsed -= intro;
        int cols = 1, cardW = 0;                               // le nombre de colonnes qui donne les plus grandes cartes
        for (int c = 1; c <= Math.min(cards.size(), 9); c++) {
            int w = Math.min((width - 40 - panelW()) / c - 8, (int) (((height - 80) / ((cards.size() + c - 1) / c) - 22) * 59.0 / 86.0));
            if (w > cardW) { cardW = w; cols = c; }
        }
        int cardH = (int) Math.round(cardW * 86.0 / 59.0);
        int gridW = cols * (cardW + 8) - 8, left = (width - panelW() - 8 - gridW) / 2, top = 40;
        com.ygocraft.core.booster.RevealTier loudest = com.ygocraft.core.booster.RevealTier.NONE;
        float flash = 0;
        for (int i = 0; i < cards.size(); i++) {
            Message.OpenedCard c = cards.get(i);
            Rect r = new Rect(left + (i % cols) * (cardW + 8), top + (i / cols) * (cardH + 22), cardW, cardH);
            long t = elapsed - (i + 1) * REVEAL_MS;            // < 0 : pas encore retournée
            if (t < 0) { drawBack(g, r); continue; }
            var tier = com.ygocraft.core.booster.RevealTier.of(c.rarity());
            if (t >= FLIP_MS / 2 && soundsPlayed.add(i) && tier.ordinal() > loudest.ordinal()) loudest = tier;
            cardHits.add(new CardHit(r, c.cardId()));          // retournée : survol / clic = détail
            if (t < FLIP_MS) {                                 // retournement : la carte s'affine puis s'élargit
                float k = Math.abs(1f - 2f * t / FLIP_MS);
                int w = Math.max(1, Math.round(r.w() * k));
                Rect f = new Rect(r.x() + (r.w() - w) / 2, r.y(), w, r.h());
                if (t < FLIP_MS / 2) drawBack(g, f); else drawCard(g, c.cardId(), f, true);
                continue;
            }
            int glow = rarityColor(c.rarity());
            long since = t - FLIP_MS;                          // ms depuis que la carte est face visible
            if (fx && tier.veryRare()) {                       // rayons de lumière derrière la carte
                int a = since < 900 ? 0x70 : 0x30;
                ClientFx.rays(g, r.x() + r.w() / 2f, r.y() + r.h() / 2f, r.h() * (since < 900 ? 1.1f : 0.85f),
                        tier == com.ygocraft.core.booster.RevealTier.SECRET ? 16 : 12, now / 1400f + i, (a << 24) | (glow & 0xFFFFFF));
                if (since < 450) flash = Math.max(flash, 1f - since / 450f);
            }
            boolean shiny = !c.rarity().equals("common") && !c.rarity().contains("short_print");
            if (shiny) {
                int pulse = (int) (120 + 100 * Math.sin((now + i * 90) / 160.0));
                g.fill(r.x() - 4, r.y() - 4, r.x() + r.w() + 4, r.y() + r.h() + 4, (pulse << 24) | (glow & 0xFFFFFF));
            }
            Rect shown = r;
            if (fx && tier.veryRare() && since < 500) {        // la carte « saute » vers le joueur
                float s2 = 1f + 0.22f * (float) Math.sin(Math.PI * since / 500.0);
                int w = Math.round(r.w() * s2), h = Math.round(r.h() * s2);
                shown = new Rect(r.x() - (w - r.w()) / 2, r.y() - (h - r.h()) / 2, w, h);
            }
            drawCard(g, c.cardId(), shown, true);
            if (fx && tier != com.ygocraft.core.booster.RevealTier.NONE)
                ClientFx.sparkles(g, r.x(), r.y(), r.w(), r.h(), now, glow, tier.veryRare() ? 22 : 8, (int) c.cardId() + i);
            Component rar = Component.translatable("ygocraft.rarity." + c.rarity());
            float s = Math.min(1f, (r.w() + 6) / (float) Math.max(1, font.width(rar)));
            g.pose().pushMatrix();
            g.pose().translate(r.x() + r.w() / 2f, r.y() + r.h() + 4);
            g.pose().scale(s, s);
            g.centeredText(font, rar, 0, 0, glow);
            g.pose().popMatrix();
        }
        ClientFx.play(loudest);                                // un seul son par image (le plus rare), même si on saute
        if (flash > 0) {                                       // éclair blanc d'une carte très rare
            g.nextStratum();
            g.fill(0, 0, width, height, ((int) (flash * 0xA0) << 24) | 0xFFFFFF);
        }
        boolean done = elapsed > (cards.size() + 1) * REVEAL_MS + FLIP_MS;
        openingFooter(g, done);
    }

    /** Le paquet au centre : il tremble de plus en plus, puis le haut se déchire et s'envole. */
    private void drawPackIntro(GuiGraphicsExtractor g, long t) {
        Message.ShopItem item = state.items().stream().filter(it -> it.id().equals(opening.boosterId())).findFirst().orElse(null);
        int ph = Math.min(height - 80, 200), pw = (int) Math.round(ph * 0.62);
        int cx = (width - panelW() - 8) / 2, x = cx - pw / 2, y = (height - ph) / 2;
        float shake = Math.min(1f, t / (float) TEAR_AT);
        int dx = t < TEAR_AT ? Math.round((float) Math.sin(t / 18.0) * 4 * shake) : 0;
        Rect pack = new Rect(x + dx, y, pw, ph);
        if (t < TEAR_AT) {
            if (item != null) drawPack(g, item, pack); else drawBack(g, pack);
            return;
        }
        if (!tearPlayed) { tearPlayed = true; ClientFx.packTear(); }
        float k = (t - TEAR_AT) / (float) (INTRO_MS - TEAR_AT);       // 0 → 1
        int strip = Math.max(8, ph / 6), lift = Math.round(k * k * (ph * 0.9f));
        g.enableScissor(pack.x(), pack.y() + strip, pack.x() + pack.w(), pack.y() + pack.h());   // bas du paquet
        if (item != null) drawPack(g, item, pack); else drawBack(g, pack);
        g.disableScissor();
        Rect top = new Rect(pack.x() + Math.round(k * 30), pack.y() - lift, pack.w(), pack.h());   // le haut s'envole
        g.enableScissor(top.x(), top.y(), top.x() + top.w(), top.y() + strip);
        if (item != null) drawPack(g, item, top); else drawBack(g, top);
        g.disableScissor();
        int glowA = (int) (0xC0 * (1 - k));                    // lumière qui sort du paquet ouvert
        g.fillGradient(pack.x() + 4, pack.y() + strip - 30, pack.x() + pack.w() - 4, pack.y() + strip + 6,
                0x00FFF3C0, (glowA << 24) | 0xFFF3C0);
    }

    /** Fin d'ouverture : « Encore » (même quantité, si le solde le permet) et « Retour » ; sinon l'aide « cliquer pour tout révéler ». */
    private void openingFooter(GuiGraphicsExtractor g, boolean done) {
        if (!done) {
            g.centeredText(font, Component.translatable("ygocraft.shop.skip"), (width - panelW() - 8) / 2, height - 24, DIM);
            return;
        }
        int cx = (width - panelW() - 8) / 2;
        Message.ShopItem item = state.items().stream().filter(it -> it.id().equals(opening.boosterId())).findFirst().orElse(null);
        int by = height - 30;
        if (item != null) {
            int max = com.ygocraft.core.booster.BoosterShop.maxAffordable(state.wallet(), item.price());
            int n = lastCount == Message.BuyBooster.MAX ? max : lastCount;
            Component label = lastCount == 1 ? Component.translatable("ygocraft.shop.again", item.price())
                    : Component.translatable("ygocraft.shop.again_bulk", n, item.price() * n);
            int w = Math.min(cx - 10, Math.max(130, font.width(label) + 10));
            buttons.add(new UiButton(new Rect(cx - 4 - w, by, w, 20), label, n >= 1 && max >= n, Theme.Style.MAIN,
                    () -> buy(item.id(), lastCount)));
        }
        buttons.add(new UiButton(new Rect(item != null ? cx + 4 : cx - 65, by, item != null ? Math.min(130, cx - 10) : 130, 20), Component.translatable("ygocraft.shop.back"), true,
                () -> { opening = null; YgoClientNetworking.send(new Message.ShopRequest()); }));
    }

    /** Carte obtenue lors d'une ouverture groupée : sa meilleure rareté et le nombre d'exemplaires. */
    record BulkEntry(long cardId, String rarity, int count) {}

    private static int rarityRank(String r) {
        int i = List.of("secret_rare", "ultra_rare", "super_rare", "rare").indexOf(r);
        return i < 0 ? 9 : i;
    }

    /** Cartes identiques regroupées (×N), les plus rares d'abord. */
    static List<BulkEntry> aggregate(List<Message.OpenedCard> cards) {
        java.util.Map<Long, BulkEntry> m = new java.util.LinkedHashMap<>();
        for (Message.OpenedCard c : cards)
            m.merge(c.cardId(), new BulkEntry(c.cardId(), c.rarity(), 1), (a, b) -> new BulkEntry(a.cardId(),
                    rarityRank(b.rarity()) < rarityRank(a.rarity()) ? b.rarity() : a.rarity(), a.count() + b.count()));
        List<BulkEntry> out = new ArrayList<>(m.values());
        out.sort(java.util.Comparator.comparingInt((BulkEntry e) -> rarityRank(e.rarity())).thenComparing(e -> -e.count()));
        return out;
    }

    private static final long BULK_REVEAL_MS = 45;

    /**
     * Ouverture de plusieurs boosters : une grille compacte (taille calculée pour tout faire tenir) des cartes
     * obtenues, regroupées avec leur nombre d'exemplaires, révélées rapidement l'une après l'autre.
     */
    private void drawBulkOpening(GuiGraphicsExtractor g) {
        List<BulkEntry> entries = aggregate(opening.cards());
        long elapsed = ClientFx.on() ? System.currentTimeMillis() - openingStart : 3_600_000;   // sans animations : tout d'un coup
        g.text(font, Component.translatable("ygocraft.shop.bulk_summary", opening.packs(), opening.cards().size(), entries.size()),
                12, 26, TEXT, true);
        int areaW = width - panelW() - 8 - 24, areaH = height - 44 - 40, gap = 4, n = entries.size();
        int bestW = 8, bestCols = Math.max(1, n);
        for (int cols = 1; cols <= n; cols++) {
            int cw = Math.min(64, (areaW - (cols - 1) * gap) / cols);
            if (cw < 8) break;
            int ch = (int) Math.round(cw * 86.0 / 59.0), rows = (n + cols - 1) / cols;
            if (rows * (ch + gap) - gap <= areaH && cw > bestW) { bestW = cw; bestCols = cols; }
        }
        int cw = bestW, ch = (int) Math.round(cw * 86.0 / 59.0), cols = bestCols;
        int gridW = cols * (cw + gap) - gap, left = 12 + Math.max(0, (areaW - gridW) / 2), top = 44;
        List<Rect> badges = new ArrayList<>();
        List<BulkEntry> badgeOf = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            BulkEntry e = entries.get(i);
            Rect r = new Rect(left + (i % cols) * (cw + gap), top + (i / cols) * (ch + gap), cw, ch);
            if (elapsed < (i + 1) * BULK_REVEAL_MS) { drawBack(g, r); continue; }
            cardHits.add(new CardHit(r, e.cardId()));
            var tier = com.ygocraft.core.booster.RevealTier.of(e.rarity());
            if (i == 0 && soundsPlayed.add(0)) ClientFx.play(tier);     // les plus rares d'abord : un seul son, le meilleur
            if (ClientFx.on() && tier.veryRare())
                ClientFx.rays(g, r.x() + r.w() / 2f, r.y() + r.h() / 2f, r.h() * 0.8f, 10, System.currentTimeMillis() / 1400f + i,
                        0x40000000 | (rarityColor(e.rarity()) & 0xFFFFFF));
            if (rarityRank(e.rarity()) < 9) {                          // halo des raretés
                int glow = rarityColor(e.rarity());
                g.fill(r.x() - 2, r.y() - 2, r.x() + r.w() + 2, r.y() + r.h() + 2, 0xA0000000 | (glow & 0xFFFFFF));
            }
            drawCard(g, e.cardId(), r, false);
            if (ClientFx.on() && tier != com.ygocraft.core.booster.RevealTier.NONE)
                ClientFx.sparkles(g, r.x(), r.y(), r.w(), r.h(), System.currentTimeMillis(), rarityColor(e.rarity()), tier.veryRare() ? 10 : 4, (int) e.cardId());
            if (e.count() > 1) { badges.add(r); badgeOf.add(e); }
        }
        g.nextStratum();                                               // les pastilles recouvrent vraiment les cartes
        for (int i = 0; i < badges.size(); i++) {
            Rect r = badges.get(i);
            String t = "×" + badgeOf.get(i).count();
            int bw = font.width(t) + 4;
            g.fill(r.x() + r.w() - bw, r.y(), r.x() + r.w(), r.y() + 10, Theme.INK);
            g.text(font, t, r.x() + r.w() - bw + 2, r.y() + 1, GOLD, false);
        }
        openingFooter(g, elapsed > (n + 1) * BULK_REVEAL_MS);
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
        Component title = Component.translatable("ygocraft.shop.contents_title", item == null ? contents.boosterId() : displayName(item).getString(),
                contents.cards().size());
        g.text(font, title, 12, 25, GOLD, true);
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
        int bw = Math.min(100, (width - 126) / 2);
        if (item != null) {
            boolean affordable = state.wallet() >= item.price();
            buttons.add(new UiButton(new Rect(width - 18 - 2 * bw, by, bw, 20),
                    Component.translatable(affordable ? "ygocraft.shop.buy" : "ygocraft.shop.too_expensive"), affordable, Theme.Style.MAIN,
                    () -> { contents = null; buy(item.id()); }));
        }
        buttons.add(new UiButton(new Rect(width - 12 - bw, by, bw, 20), Component.translatable("ygocraft.shop.back"), true,
                () -> contents = null));
    }

    private int panelW() { return Math.max(130, width / 4); }

    /** Détail de la carte survolée (sinon de la dernière cliquée) à droite de l'ouverture / de l'aperçu du contenu. */
    private void drawDetailPanel(GuiGraphicsExtractor g) {
        Rect p = new Rect(width - panelW() - 8, 40, panelW(), height - 40 - 40);
        long id = focusedCard;
        for (CardHit h : cardHits) if (h.rect().contains(mouseX, mouseY)) id = h.cardId();
        if (id == 0) {
            Theme.panel(g, p, false);
            g.textWithWordWrap(font, Component.translatable("ygocraft.shop.detail_hint"), p.x() + 7, p.y() + 7, p.w() - 14, DIM);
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
        if (opening == null && contents == null && catalogMaxScroll > 0) {   // liste des paquets
            catalogScroll = (int) Math.max(0, Math.min(catalogMaxScroll, catalogScroll - scrollY * 24));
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
        SleeveRenderer.draw(g, r, com.ygocraft.mod.client.ClientConfig.current().sleeve());   // pochette choisie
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
        if (opening == null && contents == null && catalogMaxScroll > 0 && scrollBar().contains(event.x(), event.y())) {
            draggingBar = true;
            dragBarTo(event.y());
            return true;
        }
        for (UiButton b : List.copyOf(buttons)) {
            if (b.rect().contains(event.x(), event.y())) { if (b.enabled()) b.onClick().run(); return true; }
        }
        for (CardHit h : List.copyOf(cardHits))
            if (h.rect().contains(event.x(), event.y())) { focusedCard = h.cardId(); return true; }   // clic = détail épinglé
        if (opening != null) openingStart = 0;                 // clic pendant l'ouverture : tout révéler
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (draggingBar) { dragBarTo(event.y()); return true; }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingBar) { draggingBar = false; return true; }
        return super.mouseReleased(event);
    }

    // =========================================================================== tests client

    public Message.ShopState state() { return state; }

    public Message.BoosterOpened opening() { return opening; }

    public void testBuy(String boosterId) { buy(boosterId); }

    public void testTab(boolean special) { specialTab = special; catalogScroll = 0; }

    /** Tests client : fait défiler la liste des paquets (borné), {@code px} depuis le haut. */
    public void testScrollCatalog(int px) { catalogScroll = Math.max(0, Math.min(catalogMaxScroll, px)); }

    public int testCatalogMaxScroll() { return catalogMaxScroll; }

    /** Tests client : fait défiler la liste pour que la tuile du paquet soit en haut (boutons visibles, donc cliquables). */
    public void testScrollToTile(String boosterId) {
        Rect t = tileRects.get(boosterId);
        if (t != null) catalogScroll = Math.max(0, Math.min(catalogMaxScroll, catalogScroll + t.y() - catalogArea.y() - 2));
    }

    /** Tests client : la tuile du paquet est entièrement dans la zone visible de la liste. */
    public boolean testTileVisible(String boosterId) {
        Rect t = tileRects.get(boosterId);
        return t != null && t.y() >= catalogArea.y() && t.y() + t.h() <= catalogArea.y() + catalogArea.h()
                && t.x() + t.w() <= width;
    }

    public void testBuy(String boosterId, int count) { buy(boosterId, count); }

    /** Nombre de cartes différentes affichées par l'ouverture groupée en cours. */
    public int testBulkEntries() { return opening == null ? 0 : aggregate(opening.cards()).size(); }

    /** Libellés des boutons affichés (tests). */
    public List<String> testButtonLabels() { return buttons.stream().map(b -> b.label().getString() + (b.enabled() ? "" : " (off)")).toList(); }

    public void testFocusCard(long cardId) { focusedCard = cardId; }

    public Message.BoosterContents contentsShown() { return contents; }

    public void testShowContents(String boosterId) { YgoClientNetworking.send(new Message.BoosterContentsRequest(boosterId)); }

    /** Tests client : boutons hors de l'écran ou qui se chevauchent. */
    public List<String> testLayoutProblems() {
        return DiskFrame.overlaps(width, height, buttons.stream().map(UiButton::rect).toList(), buttons.stream().map(b -> b.label().getString()).toList());
    }
}
