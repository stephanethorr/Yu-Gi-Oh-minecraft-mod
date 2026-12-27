package com.ygocraft.mod.client.screen;

import com.ygocraft.core.deck.DeckEditor;
import com.ygocraft.core.deck.DeckProblem;
import com.ygocraft.core.profile.CollectionQuery;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.client.data.ClientBanlist;
import com.ygocraft.mod.client.data.ClientCardData;
import com.ygocraft.mod.client.data.ClientCardData.CardInfo;
import com.ygocraft.mod.client.duel.DuelLayout.Rect;
import com.ygocraft.mod.client.image.ClientImages;
import com.ygocraft.mod.client.network.YgoClientNetworking;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardKind;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Classeur : la collection virtuelle du joueur, page par page (40 cartes), avec recherche, filtres cumulables
 * (type de carte, attribut, niveau, type de monstre, sous-type de Magie/Piège) et tri (nom, niveau, ATK, DEF,
 * nombre, type ; croissant ou décroissant). Le filtrage et le tri sont faits par le serveur
 * ({@link CollectionQuery}) ; l'écran ne fait que demander des pages.
 *
 * <p>Onglet « Decks » (même écran, {@code deckMode}) : le panneau de droite devient le gestionnaire de decks
 * (choix du deck, créer / renommer / dupliquer / supprimer, deck actif, liste des cartes, problèmes du
 * {@code DeckValidator}). Un clic sur une carte de la collection l'ajoute au deck, un clic sur une ligne du deck en
 * retire un exemplaire. Tout est fait par le serveur ({@code DeckEdit} → {@code DeckState}).</p>
 */
public final class BinderScreen extends Screen {
    private static final int BG = 0xFF0E1118, PANEL = 0xE0101420, TEXT = 0xFFFFFFFF, DIM = 0xFFA0A8B8, GOLD = 0xFFFFC83D,
            BUTTON = 0xFF2E3B55, BUTTON_HOVER = 0xFF41557D, BUTTON_ON = 0xFF8A6A1E, FILTER_BG = 0xFF141A28,
            RED = 0xFFFF6B6B, GREEN = 0xFF7CE08A, SURPLUS = 0xFFFF9F40;
    private static final int TAB_Y = 6, TAB_H = 14, DECK_ROW_H = 10;
    private static final int COLS = 10, ROWS = 4, BAR_Y = 28, BAR_H = 16, CHIP_H = 11, ROW_STEP = 13;
    private static final CardKind[] KINDS = CardKind.values();

    /** {@code key} identifie le bouton (tests, vérification de mise en page). */
    private record UiButton(String key, Rect rect, Component label, boolean active, Runnable onClick) {}

    private Message.CollectionPage page;
    private CollectionQuery.Filter filter;
    private EditBox search;
    private Rect searchRect = new Rect(0, 0, 0, 0);
    private boolean filtersOpen;
    private Rect filterPanel;
    private int filterScroll, filterMaxScroll;
    private List<UiButton> lastPlacedChips = List.of();     // toutes les pastilles du panneau (même hors écran), pour les tests
    private final List<UiButton> buttons = new ArrayList<>();
    private final List<Rect> cellRects = new ArrayList<>();
    private int hovered = -1;
    private int detailScroll, detailMaxScroll;
    private long lastHoveredId;
    private long testPopupCard;                  // tests : détail affiché sans survol (0 = aucun)
    private long hoveredDeckCard;                // éditeur : carte de la liste du deck survolée (0 = aucune)
    private long testDeckRowCard;                // tests : survol simulé d'une ligne du deck
    private final Map<String, Integer> banIcons = new LinkedHashMap<>();   // icônes dessinées à la dernière image (tests)

    // ---- onglet Decks
    private final boolean deckMode;
    private Message.DeckState decks;
    private EditBox nameBox;
    private Rect nameRect = new Rect(0, 0, 0, 0);
    private String nameText = "";
    private boolean addToSide, confirmDelete;
    private boolean gallery;                     // onglet Decks : galerie de cases (true) ou éditeur du deck choisi
    private boolean coverPick;                   // éditeur : le prochain clic sur une carte du deck choisit la couverture
    private int galleryScroll, galleryMaxScroll;
    private final List<UiButton> deckRows = new ArrayList<>();
    private final List<String> deckLines = new ArrayList<>();   // lignes de la liste du deck, dans l'ordre (tests)
    private Rect deckList;
    private int deckScroll, deckMaxScroll;
    private String shownError;
    private boolean shownOk;                                  // message vert (deck exporté) au lieu d'une erreur
    private long errorUntil;

    // ---- onglet Collection : vente des exemplaires en trop (au-delà de 3)
    private long focusCard;                      // carte cliquée (détail + bouton « Vendre 1 »)
    private boolean confirmSellAll;
    private Component sellStatus;
    private boolean sellStatusError;
    private long sellStatusUntil;

    public BinderScreen(Message.CollectionPage first) {
        this(first, first.filter(), false, null);
    }

    private BinderScreen(Message.CollectionPage page, CollectionQuery.Filter filter, boolean deckMode, Message.DeckState decks) {
        super(Component.translatable("ygocraft.binder.title"));
        this.page = page;
        this.filter = filter;
        this.deckMode = deckMode;
        this.gallery = deckMode;                    // l'onglet Decks s'ouvre sur la galerie
        this.decks = decks;
    }

    /** Nouvelle page reçue du serveur. */
    public void update(Message.CollectionPage p) { this.page = p; }

    /** Réponse du serveur à une vente d'exemplaires en trop : message en bas d'écran et page rafraîchie. */
    public void sold(Message.SurplusSold s) {
        confirmSellAll = false;
        sellStatusError = !s.errorKey().isEmpty();
        sellStatus = sellStatusError ? Component.translatable(s.errorKey())
                : Component.translatable("ygocraft.binder.sell.done", s.sold(), WalletHud.format(s.credited()));
        sellStatusUntil = System.currentTimeMillis() + 4000;
        request(page.page());
    }

    private void sell(long cardId, boolean all) {
        YgoClientNetworking.send(new Message.SellSurplus(cardId, false, all));
    }

    private int ownedOnPage(long id) {
        for (Message.CollectionEntry e : page.entries()) if (e.cardId() == id) return e.count();
        return 0;
    }

    /** Nouvel état des decks reçu du serveur. */
    public void update(Message.DeckState d) {
        String before = decks == null ? null : decks.selectedDeckId();
        String beforeName = decks == null ? null : decks.selected().map(Message.DeckSummary::name).orElse(null);
        decks = d;
        String name = d.selected().map(Message.DeckSummary::name).orElse("");
        if (nameBox != null && (!d.selectedDeckId().equals(before) || !name.equals(beforeName))) nameBox.setValue(name);
        if (!d.selectedDeckId().equals(before)) deckScroll = 0;
        if (d.errorKey() != null) flash(d.errorKey(), false);
    }

    private void flash(String key, boolean ok) {
        shownError = key;
        shownOk = ok;
        errorUntil = System.currentTimeMillis() + 4000;
    }

    /** Exporter : le code de partage du deck affiché va dans le presse-papiers (à coller à un autre joueur). */
    private void exportDeck(Message.DeckSummary sel) {
        String code = com.ygocraft.core.deck.DeckCode.encode(sel.name(), decks.main(), decks.extra(), decks.side());
        net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(code);
        flash("ygocraft.deck.ui.exported", true);
    }

    /** Importer : le code (ou un .ydk) du presse-papiers ; le serveur vérifie que toutes les cartes sont possédées. */
    private void importDeck() {
        String clip = net.minecraft.client.Minecraft.getInstance().keyboardHandler.getClipboard();
        if (com.ygocraft.core.deck.DeckCode.decode(clip).isEmpty()) { flash("ygocraft.deck.error.invalid_code", false); return; }
        gallery = false;
        deckEdit(Message.DeckOp.IMPORT, "", clip, 0, null);
    }

    public boolean deckMode() { return deckMode; }

    public Message.DeckState deckState() { return decks; }

    /** Largeur du panneau de droite (détail de carte, ou gestionnaire de decks). */
    private int sideWidth() { return deckMode ? Math.max(190, width * 3 / 10) : Math.max(140, width / 5); }

    private Rect sidePanel() {
        int w = sideWidth();
        return new Rect(width - w - 12, 54, w, height - 54 - 34);
    }

    private void deckEdit(Message.DeckOp op, String deckId, String name, long cardId, DeckEditor.Section section) {
        confirmDelete = false;
        YgoClientNetworking.send(new Message.DeckEdit(op, deckId, name, cardId, section));
    }

    private String selectedId() { return decks == null ? "" : decks.selectedDeckId(); }

    private void switchTab(boolean toDecks) {
        if (toDecks == deckMode) return;
        Minecraft.getInstance().gui.setScreen(new BinderScreen(page, filter, toDecks, decks));
    }

    public Message.CollectionPage page() { return page; }

    @Override
    protected void init() {
        int sw = Math.clamp(width - 24 - 328, 60, 110);
        searchRect = new Rect(12, BAR_Y, sw, BAR_H);
        search = new EditBox(font, searchRect.x(), searchRect.y(), searchRect.w(), searchRect.h(),
                Component.translatable("ygocraft.binder.search"));
        search.setHint(Component.translatable("ygocraft.binder.search"));
        search.setValue(filter.search());
        search.setResponder(text -> apply(filter.withSearch(text)));
        addRenderableWidget(search);
        if (deckMode) {
            Rect p = sidePanel();
            nameRect = new Rect(p.x() + 20, p.y() + 4, p.w() - 40, 14);
            nameBox = new EditBox(font, nameRect.x(), nameRect.y(), nameRect.w(), nameRect.h(),
                    Component.translatable("ygocraft.deck.ui.name"));
            nameBox.setHint(Component.translatable("ygocraft.deck.ui.name"));
            nameBox.setResponder(text -> nameText = text);
            nameBox.setValue(decks == null ? "" : decks.selected().map(Message.DeckSummary::name).orElse(""));
            addRenderableWidget(nameBox);
            if (decks == null) deckEdit(Message.DeckOp.OPEN, "", "", 0, null);
        }
    }

    @Override public boolean isPauseScreen() { return false; }

    /** Nouveau filtre → retour à la première page. */
    private void apply(CollectionQuery.Filter f) {
        filter = f;
        request(0);
    }

    private void request(int p) {
        YgoClientNetworking.send(new Message.CollectionRequest(p, filter));
    }

    private static <E> Set<E> toggle(Set<E> set, E value) {
        Set<E> s = new LinkedHashSet<>(set);
        if (!s.remove(value)) s.add(value);
        return s;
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
        banIcons.clear();
        String player = Minecraft.getInstance().getUser() == null ? "" : Minecraft.getInstance().getUser().getName();
        Component heading = Component.translatable("ygocraft.binder.heading", player);
        g.text(font, heading, 12, 10, GOLD, true);
        g.text(font, statsText(heading), 12 + font.width(heading) + 20, 10, DIM, true);

        layoutTabs();
        if (deckMode && gallery) {                       // galerie de decks : pas de collection ni de barre de filtres
            search.setVisible(false);
            if (nameBox != null) nameBox.setVisible(false);
            drawGallery(g, mouseX, mouseY);
            drawButtons(g, buttons, mouseX, mouseY);
            super.extractRenderState(g, mouseX, mouseY, partialTick);
            return;
        }
        search.setVisible(true);
        if (nameBox != null) nameBox.setVisible(true);
        layoutTopBar();

        // grille de cartes
        int detailW = sideWidth();
        int gridX = 12, gridY = 54, gridW = width - detailW - 36, gridH = height - gridY - 34;
        int cellW = Math.min(gridW / COLS, (int) (gridH / ROWS / (86.0 / 59.0)));
        int cellH = (int) Math.round(cellW * 86.0 / 59.0);
        int gap = Math.max(2, cellW / 14);
        int cw = cellW - gap, ch = cellH - gap;
        hovered = -1;
        for (int i = 0; i < page.entries().size(); i++) {
            Rect r = new Rect(gridX + (i % COLS) * cellW, gridY + (i / COLS) * cellH, cw, ch);
            cellRects.add(r);
            if (!filtersOpen && r.contains(mouseX, mouseY)) hovered = i;
        }
        Map<Long, Integer> inDeck = new HashMap<>();
        if (deckMode && decks != null)
            for (List<Long> sec : List.of(decks.main(), decks.extra(), decks.side())) for (long id : sec) inDeck.merge(id, 1, Integer::sum);
        for (int i = 0; i < page.entries().size(); i++) if (i != hovered) drawCell(g, i, cellRects.get(i), false, inDeck);
        if (hovered >= 0) drawCell(g, hovered, cellRects.get(hovered), true, inDeck);
        if (page.entries().isEmpty())
            g.centeredText(font, Component.translatable("ygocraft.binder.empty"), gridX + gridW / 2, gridY + gridH / 2, DIM);

        // pages
        int py = height - 26;
        buttons.add(new UiButton("prev", new Rect(gridX, py, 24, 18), Component.literal("<"), false,
                () -> request(page.page() - 1)));
        g.centeredText(font, Component.translatable("ygocraft.binder.page", page.page() + 1, page.pageCount(), page.matching()),
                gridX + 120, py + 5, TEXT);
        buttons.add(new UiButton("next", new Rect(gridX + 216, py, 24, 18), Component.literal(">"), false,
                () -> request(page.page() + 1)));

        if (deckMode) {
            hoveredDeckCard = testDeckRowCard;
            drawDeckPanel(g, sidePanel(), mouseX, mouseY);
            // bas d'écran : refus de la dernière opération, sinon nom de la carte survolée
            int bx = gridX + 250, bw = Math.max(0, gridX + gridW - bx);
            if (coverPick)                                     // mode « Choisir la couverture »
                g.text(font, font.plainSubstrByWidth(Component.translatable("ygocraft.deck.ui.pick_cover").getString(), bw), bx, py + 5, GOLD, false);
            else if (shownError != null && System.currentTimeMillis() < errorUntil)
                g.text(font, font.plainSubstrByWidth(Component.translatable(shownError).getString(), bw), bx, py + 5, shownOk ? GREEN : RED, false);
            else if (hovered >= 0 && info(page.entries().get(hovered).cardId()) != null)
                g.text(font, font.plainSubstrByWidth(info(page.entries().get(hovered).cardId()).name(), bw), bx, py + 5, GOLD, false);
        } else {
            Rect detailRect = drawSellBar(g, sidePanel(), py);
            drawDetail(g, detailRect, hovered >= 0 ? page.entries().get(hovered).cardId() : focusCard);
        }
        drawButtons(g, buttons, mouseX, mouseY);
        if (deckMode && !filtersOpen) {                  // éditeur de deck : bulle de détail de la carte survolée
            // carte survolée dans la grille, sinon dans la liste du deck (nom seul) : fiche complète (effet, niveau, ATK…)
            long pid = hovered >= 0 ? page.entries().get(hovered).cardId() : hoveredDeckCard != 0 ? hoveredDeckCard : testPopupCard;
            if (pid != 0) {
                int pw = Math.min(sideWidth(), gridW / 2 + 20);
                boolean onRight = hovered >= 0 && cellRects.get(hovered).x() + cellRects.get(hovered).w() / 2 > gridX + gridW / 2;
                Rect pr = new Rect(onRight ? gridX : gridX + gridW - pw, gridY, pw, gridH);   // du côté opposé au curseur
                g.nextStratum();
                drawDetail(g, pr, pid);
                g.outline(pr.x(), pr.y(), pr.w(), pr.h(), GOLD);
            }
        }
        if (filtersOpen) { g.nextStratum(); drawFilterPanel(g, mouseX, mouseY); }   // nouvelle couche : recouvre aussi le texte
        super.extractRenderState(g, mouseX, mouseY, partialTick);   // champ de recherche
    }

    /**
     * Vente des exemplaires en trop (onglet Collection), entièrement dans la colonne de droite pour ne jamais recouvrir
     * la grille ni la pagination : bande en bas du panneau de détail (« Vendre 1 » pour la carte cliquée si elle a
     * plus de 3 exemplaires + résultat de la dernière vente), et « Vendre surplus » sous le panneau.
     * @return la zone qui reste pour le panneau de détail
     */
    private Rect drawSellBar(GuiGraphicsExtractor g, Rect side, int py) {
        if (page.surplusCards() > 0) {
            int n = page.surplusCards();
            Component label = confirmSellAll
                    ? Component.translatable("ygocraft.binder.sell.confirm_all", n, WalletHud.format(n))
                    : Component.translatable("ygocraft.binder.sell.all", n);
            int w = Math.min(side.w(), font.width(label) + 10);
            boolean confirming = confirmSellAll;
            buttons.add(new UiButton("sell:all", new Rect(side.x() + side.w() - w, py, w, 18), label, confirming,
                    () -> { if (confirming) sell(0, true); else confirmSellAll = true; }));
        }
        int owned = focusCard == 0 ? 0 : ownedOnPage(focusCard);
        Component status = sellStatus != null && System.currentTimeMillis() < sellStatusUntil ? sellStatus
                : page.surplusCards() > 0 && owned <= 3 ? Component.translatable("ygocraft.binder.sell.hint") : null;
        if (owned <= 3 && status == null) return side;
        int sy = side.y() + side.h() - 18;
        g.fill(side.x(), sy - 2, side.x() + side.w(), side.y() + side.h(), PANEL);
        int x = side.x() + side.w();
        if (owned > 3) {
            Component label = Component.translatable("ygocraft.binder.sell.one");
            int w = Math.min(side.w(), font.width(label) + 10);
            long id = focusCard;
            buttons.add(new UiButton("sell:one", new Rect(x - w, sy, w, 18), label, false, () -> sell(id, false)));
            x -= w + 4;
        }
        if (status != null && x - side.x() > 24)
            g.text(font, font.plainSubstrByWidth(status.getString(), x - side.x() - 6), side.x() + 4, sy + 5,
                    sellStatus != null && status == sellStatus ? (sellStatusError ? RED : GREEN) : DIM, false);
        return new Rect(side.x(), side.y(), side.w(), side.h() - 22);
    }

    /** Statistiques de la ligne de titre, version courte puis tronquée si la place manque (onglets à droite). */
    private String statsText(Component heading) {
        int room = tabsLeft() - 4 - (12 + font.width(heading) + 20);
        String full = Component.translatable("ygocraft.binder.stats", page.totalCards(), page.uniqueCards(), page.wallet()).getString();
        if (font.width(full) <= room) return full;
        String shortText = Component.translatable("ygocraft.binder.stats_short", page.totalCards(), page.wallet()).getString();
        return font.width(shortText) <= room ? shortText : font.plainSubstrByWidth(shortText, Math.max(0, room));
    }

    /** Onglets Collection / Decks, à droite de la ligne de titre. */
    private void layoutTabs() {
        int x = width - 12;
        Component decksLabel = Component.translatable("ygocraft.binder.tab.decks");
        Component collLabel = Component.translatable("ygocraft.binder.tab.collection");
        int wd = font.width(decksLabel) + 12, wc = font.width(collLabel) + 12;
        buttons.add(new UiButton("tab:decks", new Rect(x - wd, TAB_Y, wd, TAB_H), decksLabel, deckMode, () -> switchTab(true)));
        buttons.add(new UiButton("tab:collection", new Rect(x - wd - 3 - wc, TAB_Y, wc, TAB_H), collLabel, !deckMode,
                () -> switchTab(false)));
        // (pas de bouton Boutique : elle ne s'ouvre que par un PNJ marchand ou la Boutique portable)
        Component gear = Component.translatable("ygocraft.binder.settings");      // réglages du joueur
        int wg = font.width(gear) + 12;
        buttons.add(new UiButton("tab:settings", new Rect(x - wd - 3 - wc - 3 - wg, TAB_Y, wg, TAB_H), gear, false,
                () -> net.minecraft.client.Minecraft.getInstance().gui.setScreen(new SettingsScreen(this))));
    }

    private int tabsLeft() {
        return width - 12 - (font.width(Component.translatable("ygocraft.binder.tab.decks")) + 12) - 3
                - (font.width(Component.translatable("ygocraft.binder.tab.collection")) + 12)
                - 3 - (font.width(Component.translatable("ygocraft.binder.settings")) + 12);
    }

    /** Barre du haut, de droite à gauche : sens du tri, clé de tri, Filtres, puis types de carte. */
    private void layoutTopBar() {
        int x = width - 12;
        // « desc » : la recherche regarde aussi le texte des cartes (les noms restent en tête)
        boolean inText = filter.more().inText();
        buttons.add(new UiButton("desc", new Rect(searchRect.x() + searchRect.w() + 3, BAR_Y, font.width("desc") + 8, BAR_H),
                Component.literal("desc"), inText, () -> apply(filter.withMore(filter.more().withInText(!inText)))));
        boolean desc = filter.descending();
        x = addRight(x, "dir", Component.literal(desc ? "\u25BC" : "\u25B2"), false,
                () -> apply(filter.withSort(filter.sort(), !filter.descending())));
        CollectionQuery.SortKey[] keys = CollectionQuery.SortKey.values();
        x = addRight(x, "sort", Component.translatable("ygocraft.binder.sort",
                        Component.translatable("ygocraft.binder.sort." + filter.sort().name().toLowerCase(Locale.ROOT))), false,
                () -> apply(filter.withSort(keys[(filter.sort().ordinal() + 1) % keys.length], filter.descending())));
        int n = filter.activeCriteria() - (filter.kinds().isEmpty() ? 0 : 1);
        Component fl = n > 0 ? Component.translatable("ygocraft.binder.filters_n", n) : Component.translatable("ygocraft.binder.filters");
        x = addRight(x, "filters", fl, filtersOpen || n > 0, () -> { filtersOpen = !filtersOpen; filterScroll = 0; });
        for (int i = KINDS.length - 1; i >= 0; i--) {
            CardKind k = KINDS[i];
            x = addRight(x, "kind:" + k.name(), Component.translatable("ygocraft.binder.kind." + k.name().toLowerCase(Locale.ROOT)),
                    filter.kinds().contains(k), () -> apply(filter.withKinds(toggle(filter.kinds(), k))));
        }
    }

    private int addRight(int right, String key, Component label, boolean active, Runnable onClick) {
        int w = font.width(label) + 8;
        buttons.add(new UiButton(key, new Rect(right - w, BAR_Y, w, BAR_H), label, active, onClick));
        return right - w - 3;
    }

    private void drawButtons(GuiGraphicsExtractor g, List<UiButton> list, int mouseX, int mouseY) {
        for (UiButton b : list) {
            Rect r = b.rect();
            int bg = b.active() ? BUTTON_ON : r.contains(mouseX, mouseY) ? BUTTON_HOVER : BUTTON;
            g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), bg);
            g.outline(r.x(), r.y(), r.w(), r.h(), b.active() ? GOLD : 0xFF6A7FA8);
            g.centeredText(font, b.label(), r.x() + r.w() / 2, r.y() + (r.h() - 8) / 2 + (r.h() < 14 ? 1 : 0), TEXT);
        }
    }

    // =========================================================================== panneau de filtres

    private record Section(String title, List<UiButton> chips) {}

    /** Panneau par-dessus la grille et le détail : une ligne (ou plus) de pastilles par critère. */
    private void drawFilterPanel(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        Rect p = new Rect(12, 50, width - 24, height - 50 - 32);
        filterPanel = p;
        g.fill(p.x(), p.y(), p.x() + p.w(), p.y() + p.h(), FILTER_BG);
        g.outline(p.x(), p.y(), p.w(), p.h(), 0xFF6A7FA8);

        List<Section> sections = new ArrayList<>();
        List<UiButton> attrs = new ArrayList<>();
        for (Attribute a : Attribute.values()) {
            if (!page.availableAttributes().contains(a) && !filter.attributes().contains(a)) continue;
            attrs.add(chip("attr:" + a.name(), Component.translatable("ygocraft.attribute." + a.name().toLowerCase(Locale.ROOT)),
                    filter.attributes().contains(a), () -> apply(filter.withAttributes(toggle(filter.attributes(), a)))));
        }
        sections.add(new Section("ygocraft.binder.filter.attribute", attrs));
        List<UiButton> levels = new ArrayList<>();
        for (int l = 0; l <= CollectionQuery.MAX_LEVEL; l++) {
            int lv = l;
            if (!page.availableLevels().contains(l) && !filter.levels().contains(l)) continue;
            levels.add(chip("level:" + l, Component.literal(String.valueOf(l)), filter.levels().contains(l),
                    () -> apply(filter.withLevels(toggle(filter.levels(), lv)))));
        }
        sections.add(new Section("ygocraft.binder.filter.level", levels));
        List<UiButton> races = new ArrayList<>();
        for (MonsterRace r : MonsterRace.values()) {
            if (!page.availableRaces().contains(r) && !filter.races().contains(r)) continue;
            races.add(chip("race:" + r.name(), Component.translatable("ygocraft.race." + r.name().toLowerCase(Locale.ROOT)),
                    filter.races().contains(r), () -> apply(filter.withRaces(toggle(filter.races(), r)))));
        }
        sections.add(new Section("ygocraft.binder.filter.race", races));
        List<UiButton> spells = new ArrayList<>();
        for (SpellType t : SpellType.values())
            spells.add(chip("spell:" + t.name(), Component.translatable("ygocraft.spell_type." + t.name().toLowerCase(Locale.ROOT)),
                    filter.spellTypes().contains(t), () -> apply(filter.withSpellTypes(toggle(filter.spellTypes(), t)))));
        sections.add(new Section("ygocraft.binder.filter.spell", spells));
        List<UiButton> traps = new ArrayList<>();
        for (TrapType t : TrapType.values())
            traps.add(chip("trap:" + t.name(), Component.translatable("ygocraft.trap_type." + t.name().toLowerCase(Locale.ROOT)),
                    filter.trapTypes().contains(t), () -> apply(filter.withTrapTypes(toggle(filter.trapTypes(), t)))));
        sections.add(new Section("ygocraft.binder.filter.trap", traps));

        // ---- critères avancés (proposés même si aucune carte ne les utilise encore)
        CollectionQuery.More more = filter.more();
        int[] stats = {0, 500, 1000, 1500, 2000, 2500, 3000};
        sections.add(new Section("ygocraft.binder.filter.atk_min", boundChips("atkmin", stats, more.atkMin(),
                v -> apply(filter.withMore(more.withAtk(v, more.atkMax()))))));
        sections.add(new Section("ygocraft.binder.filter.atk_max", boundChips("atkmax", stats, more.atkMax(),
                v -> apply(filter.withMore(more.withAtk(more.atkMin(), v))))));
        sections.add(new Section("ygocraft.binder.filter.def_min", boundChips("defmin", stats, more.defMin(),
                v -> apply(filter.withMore(more.withDef(v, more.defMax()))))));
        sections.add(new Section("ygocraft.binder.filter.def_max", boundChips("defmax", stats, more.defMax(),
                v -> apply(filter.withMore(more.withDef(more.defMin(), v))))));
        List<UiButton> frames = new ArrayList<>();
        for (MonsterFrame fr : MonsterFrame.values())
            frames.add(chip("frame:" + fr.name(), Component.translatable("ygocraft.frame." + fr.name().toLowerCase(Locale.ROOT)),
                    more.frames().contains(fr), () -> apply(filter.withMore(more.withFrames(toggle(more.frames(), fr))))));
        sections.add(new Section("ygocraft.binder.filter.frame", frames));
        List<UiButton> abilities = new ArrayList<>();
        for (MonsterAbility ab : MonsterAbility.values())
            abilities.add(chip("ability:" + ab.name(), Component.translatable("ygocraft.ability." + ab.name().toLowerCase(Locale.ROOT)),
                    more.abilities().contains(ab), () -> apply(filter.withMore(more.withAbilities(toggle(more.abilities(), ab))))));
        sections.add(new Section("ygocraft.binder.filter.ability", abilities));
        List<UiButton> links = new ArrayList<>();
        for (int l = 1; l <= 8; l++) {
            int lv = l;
            links.add(chip("link:" + l, Component.literal(String.valueOf(l)), more.linkRatings().contains(l),
                    () -> apply(filter.withMore(more.withLinkRatings(toggle(more.linkRatings(), lv))))));
        }
        sections.add(new Section("ygocraft.binder.filter.link", links));
        List<UiButton> scales = new ArrayList<>();
        for (int s = 0; s <= 13; s++) {
            int sv = s;
            scales.add(chip("scale:" + s, Component.literal(String.valueOf(s)), more.scales().contains(s),
                    () -> apply(filter.withMore(more.withScales(toggle(more.scales(), sv))))));
        }
        sections.add(new Section("ygocraft.binder.filter.scale", scales));
        List<UiButton> setChips = new ArrayList<>();
        java.util.TreeSet<String> setCodes = new java.util.TreeSet<>(page.availableSets());
        setCodes.addAll(more.sets());
        for (String code : setCodes)
            setChips.add(chip("set:" + code, Component.literal(code), more.sets().contains(code),
                    () -> apply(filter.withMore(more.withSets(toggle(more.sets(), code))))));
        sections.add(new Section("ygocraft.binder.filter.set", setChips));
        List<UiButton> rarityChips = new ArrayList<>();
        java.util.TreeSet<String> rarities = new java.util.TreeSet<>(page.availableRarities());
        rarities.addAll(more.rarities());
        for (String r : rarities)
            rarityChips.add(chip("rarity:" + r, Component.translatable("ygocraft.rarity." + r), more.rarities().contains(r),
                    () -> apply(filter.withMore(more.withRarities(toggle(more.rarities(), r))))));
        sections.add(new Section("ygocraft.binder.filter.rarity", rarityChips));
        List<UiButton> copies = new ArrayList<>();
        for (int n : new int[]{2, 3})
            copies.add(chip("copies:" + n, Component.translatable("ygocraft.binder.filter.copies_n", n), more.minCopies() == n,
                    () -> apply(filter.withMore(more.withMinCopies(more.minCopies() == n ? 0 : n)))));
        sections.add(new Section("ygocraft.binder.filter.copies", copies));

        // mise en page en flux : titre de section à gauche (colonne fixe), pastilles à la suite, retour à la ligne
        int labelW = 0;
        for (Section s : sections) labelW = Math.max(labelW, font.width(Component.translatable(s.title())));
        int left = p.x() + 6, chipsX = left + labelW + 6, right = p.x() + p.w() - 6;
        int bar = CHIP_H + 8;                               // barre fixe en haut : « Réinitialiser »
        int top = p.y() + bar + 4 - filterScroll, y = top;
        List<UiButton> placed = new ArrayList<>();
        List<int[]> titles = new ArrayList<>();
        for (int si = 0; si < sections.size(); si++) {
            Section s = sections.get(si);
            titles.add(new int[]{si, y});
            int x = chipsX;
            if (s.chips().isEmpty()) { y += ROW_STEP + 3; continue; }
            for (UiButton c : s.chips()) {
                int w = c.rect().w();
                if (x + w > right && x > chipsX) { x = chipsX; y += ROW_STEP; }
                placed.add(new UiButton(c.key(), new Rect(x, y, w, CHIP_H), c.label(), c.active(), c.onClick()));
                x += w + 3;
            }
            y += ROW_STEP + 3;
        }
        Component clear = Component.translatable("ygocraft.binder.filter.clear");
        int cw = font.width(clear) + 10;
        filterMaxScroll = Math.max(0, y + filterScroll - (p.y() + p.h() - 6));

        g.enableScissor(p.x() + 1, p.y() + bar, p.x() + p.w() - 1, p.y() + p.h() - 1);
        for (int[] t : titles)
            g.text(font, Component.translatable(sections.get(t[0]).title()), left, t[1] + 2, GOLD, false);
        if (sections.get(2).chips().isEmpty())
            g.text(font, Component.translatable("ygocraft.binder.filter.none"), chipsX, titles.get(2)[1] + 2, DIM, false);
        // seules les pastilles visibles sont cliquables
        lastPlacedChips = List.copyOf(placed);
        List<UiButton> visible = placed.stream()
                .filter(b -> b.rect().y() >= p.y() + bar && b.rect().y() + b.rect().h() <= p.y() + p.h()).toList();
        drawButtons(g, visible, mouseX, mouseY);
        g.disableScissor();
        buttons.addAll(visible);
        // barre fixe : nombre de critères actifs + « Réinitialiser » (toujours visible, quel que soit le défilement)
        g.fill(p.x() + 1, p.y() + 1, p.x() + p.w() - 1, p.y() + bar - 2, 0xFF1B2233);
        g.text(font, Component.translatable("ygocraft.binder.filter.active", filter.activeCriteria()), left, p.y() + 6, DIM, false);
        UiButton clearButton = new UiButton("clear", new Rect(right - cw, p.y() + 3, cw, CHIP_H + 2), clear, false,
                () -> apply(filter.cleared()));
        drawButtons(g, List.of(clearButton), mouseX, mouseY);
        buttons.add(clearButton);
    }


    /** Pastilles d'une borne (ATK/DEF min ou max) : « — » = sans borne, sinon une valeur ; un seul choix à la fois. */
    private List<UiButton> boundChips(String key, int[] values, int current, java.util.function.IntConsumer set) {
        List<UiButton> out = new ArrayList<>();
        out.add(chip(key + ":any", Component.literal("—"), current < 0, () -> set.accept(-1)));
        for (int v : values) out.add(chip(key + ":" + v, Component.literal(String.valueOf(v)), current == v, () -> set.accept(v)));
        return out;
    }
    private UiButton chip(String key, Component label, boolean active, Runnable onClick) {
        return new UiButton(key, new Rect(0, 0, font.width(label) + 8, CHIP_H), label, active, onClick);
    }

    private void drawCell(GuiGraphicsExtractor g, int i, Rect r, boolean hover, Map<Long, Integer> inDeck) {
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
        g.text(font, count, r.x() + r.w() - bw + 2, r.y() + r.h() - 10, e.count() > 3 ? SURPLUS : e.count() == 3 ? GOLD : TEXT, false);
        if (!deckMode && e.cardId() == focusCard) g.outline(r.x() - 1, r.y() - 1, r.w() + 2, r.h() + 2, GOLD);   // carte cliquée
        int used = inDeck.getOrDefault(e.cardId(), 0);
        if (used > 0) {                                        // exemplaires déjà dans le deck édité
            String u = String.valueOf(used);
            int uw = font.width(u) + 6;
            g.fill(r.x() + 1, r.y() + 1, r.x() + 1 + uw, r.y() + 12, used >= e.count() ? 0xE0803020 : 0xE0206030);
            g.text(font, u, r.x() + 4, r.y() + 3, TEXT, false);
        }
        // liste du serveur, comme dans le vrai jeu : rond barré (interdite), « 1 » (limitée), « 2 » (semi-limitée) ;
        // dessinée après le compteur du deck (en haut à gauche) pour ne jamais être recouverte
        int ban = BanlistIcon.drawTopRight(g, font, e.cardId(), r.x(), r.y(), r.w(), BanlistIcon.sizeFor(r.w()));
        if (ban >= 0) banIcons.put("cell:" + e.cardId(), ban);
        if (hover) {
            g.outline(r.x() - 1, r.y() - 1, r.w() + 2, r.h() + 2, 0xFFFFF2C0);
            g.outline(r.x() - 3, r.y() - 3, r.w() + 6, r.h() + 6, 0x60FFC83D);
        }
    }

    // =========================================================================== onglet Decks

    /**
     * Gestionnaire de decks : choix du deck (◀ nom ▶, le nom est modifiable), actions, compteurs, problèmes du
     * {@code DeckValidator}, puis la liste des cartes du deck (clic = retirer un exemplaire ; molette pour défiler).
     */

    /**
     * Galerie de l'onglet Decks : une case par deck (carte de couverture, nom, Main / Extra / Side, validité, deck
     * actif) et une case « + Nouveau deck ». Clic = ouvrir le deck dans l'éditeur.
     */
    private void drawGallery(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        deckRows.clear();
        int ax = 12, ay = 34, aw = width - 24, ah = height - ay - 10;
        g.text(font, Component.translatable("ygocraft.deck.ui.my_decks"), ax, ay, GOLD, false);
        // « Importer » (presse-papiers) en haut à droite de la galerie, et le dernier message
        Component imp = Component.translatable("ygocraft.deck.ui.import_clipboard");
        Rect ib = new Rect(ax + aw - font.width(imp) - 12, ay - 3, font.width(imp) + 12, 13);
        boolean ih = ib.contains(mouseX, mouseY);
        g.fill(ib.x(), ib.y(), ib.x() + ib.w(), ib.y() + ib.h(), ih ? 0xF0304060 : PANEL);
        g.outline(ib.x(), ib.y(), ib.w(), ib.h(), ih ? GOLD : 0xFF6A7FA8);
        g.text(font, imp, ib.x() + 6, ib.y() + 3, TEXT, false);
        deckRows.add(new UiButton("deck:import", ib, Component.empty(), false, this::importDeck));
        if (shownError != null && System.currentTimeMillis() < errorUntil) {
            Component msg = Component.translatable(shownError);
            int mx = ax + font.width(Component.translatable("ygocraft.deck.ui.my_decks")) + 12;
            g.text(font, font.plainSubstrByWidth(msg.getString(), Math.max(0, ib.x() - mx - 6)), mx, ay, shownOk ? GREEN : RED, false);
        }
        ay += 12; ah -= 12;
        List<Message.DeckSummary> list = decks == null ? List.of() : decks.decks();
        int tileW = 92, cardW = 44, cardH = (int) Math.round(cardW * 86.0 / 59.0), tileH = cardH + 34, gap = 8;
        int cols = Math.max(2, (aw + gap) / (tileW + gap));
        int total = list.size() + 1, rows = (total + cols - 1) / cols;
        galleryMaxScroll = Math.max(0, rows * (tileH + gap) - ah);
        galleryScroll = Math.clamp(galleryScroll, 0, galleryMaxScroll);
        int x0 = ax + (aw - (cols * (tileW + gap) - gap)) / 2;
        g.enableScissor(ax, ay, ax + aw, ay + ah);
        for (int i = 0; i < total; i++) {
            Rect t = new Rect(x0 + (i % cols) * (tileW + gap), ay + (i / cols) * (tileH + gap) - galleryScroll, tileW, tileH);
            if (t.y() + t.h() < ay || t.y() > ay + ah) continue;
            boolean hover = t.contains(mouseX, mouseY) && mouseY >= ay && mouseY <= ay + ah;
            g.fill(t.x(), t.y(), t.x() + t.w(), t.y() + t.h(), hover ? 0xF0242C40 : PANEL);
            Rect card = new Rect(t.x() + (tileW - cardW) / 2, t.y() + 4, cardW, cardH);
            if (i == list.size()) {                                      // case « + Nouveau deck »
                g.outline(t.x(), t.y(), t.w(), t.h(), hover ? GOLD : 0xFF6A7FA8);
                g.fill(card.x(), card.y(), card.x() + card.w(), card.y() + card.h(), 0x40FFFFFF);
                g.centeredText(font, Component.literal("+"), card.x() + card.w() / 2, card.y() + card.h() / 2 - 4, GOLD);
                g.centeredText(font, Component.translatable("ygocraft.deck.ui.new_tile"), t.x() + tileW / 2, card.y() + cardH + 8, TEXT);
                deckRows.add(new UiButton("deck:new", t, Component.empty(), false, () -> {
                    gallery = false;
                    deckEdit(Message.DeckOp.CREATE, "", "", 0, null);
                }));
                continue;
            }
            Message.DeckSummary d = list.get(i);
            boolean active = d.id().equals(decks.activeDeckId());
            g.outline(t.x(), t.y(), t.w(), t.h(), active ? GOLD : hover ? 0xFFB0B8C8 : 0xFF3A4458);
            ClientImages.CardTexture tex = d.coverCardId() == 0 ? null : ClientImages.small(d.coverCardId());
            if (tex != null) g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, tex.id(), card.x(), card.y(), 0f, 0f,
                    card.w(), card.h(), tex.width(), tex.height(), tex.width(), tex.height());
            else g.fillGradient(card.x(), card.y(), card.x() + card.w(), card.y() + card.h(), 0xFF7A4A22, 0xFF3E200C);
            // bouton « deck actif » en haut à droite de la case : un clic suffit, sans ouvrir le deck
            Rect star = new Rect(t.x() + t.w() - 15, t.y() + 2, 13, 13);
            boolean starHover = star.contains(mouseX, mouseY) && mouseY >= ay && mouseY <= ay + ah;
            g.fill(star.x(), star.y(), star.x() + star.w(), star.y() + star.h(), active ? 0xC0403010 : starHover ? 0xF0304060 : 0xA0101420);
            g.outline(star.x(), star.y(), star.w(), star.h(), active || starHover ? GOLD : 0xFF6A7FA8);
            g.text(font, Component.literal(active ? "★" : "☆"), star.x() + 3, star.y() + 3, active || starHover ? GOLD : DIM, false);
            if (starHover && !active)
                g.text(font, Component.translatable("ygocraft.deck.ui.make_active"), t.x() + 3, t.y() - 10, GOLD, true);
            if (!active) deckRows.add(new UiButton("deckactive:" + d.id(), star, Component.empty(), false,
                    () -> deckEdit(Message.DeckOp.SET_ACTIVE, d.id(), "", 0, null)));
            int ty = card.y() + cardH + 3;
            g.centeredText(font, Component.literal(font.plainSubstrByWidth(d.name(), tileW - 6)), t.x() + tileW / 2, ty, TEXT);
            g.centeredText(font, Component.translatable("ygocraft.deck.ui.tile_counts", d.main(), d.extra(), d.side()), t.x() + tileW / 2, ty + 10, DIM);
            g.centeredText(font, Component.literal(d.valid() ? "✔" : "✘"), t.x() + tileW / 2, ty + 20, d.valid() ? GREEN : RED);
            deckRows.add(new UiButton("decktile:" + d.id(), t, Component.empty(), false, () -> {
                gallery = false;
                coverPick = false;
                deckEdit(Message.DeckOp.OPEN, d.id(), "", 0, null);
            }));
        }
        g.disableScissor();
    }
    private void drawDeckPanel(GuiGraphicsExtractor g, Rect p, int mouseX, int mouseY) {
        g.fill(p.x(), p.y(), p.x() + p.w(), p.y() + p.h(), PANEL);
        deckRows.clear();
        deckLines.clear();
        deckList = null;
        int left = p.x() + 4, right = p.x() + p.w() - 4;
        List<Message.DeckSummary> list = decks == null ? List.of() : decks.decks();
        Message.DeckSummary sel = decks == null ? null : decks.selected().orElse(null);
        int n = list.size(), idx = sel == null ? -1 : list.indexOf(sel);
        // « < » : retour à la galerie de decks (la case « + Nouveau deck » y est aussi)
        buttons.add(new UiButton("deck:back", new Rect(left, p.y() + 4, 14, 14), Component.literal("<"), false,
                () -> { gallery = true; coverPick = false; }));
        int y = p.y() + 22;

        // actions (mise en page en flux)
        List<UiButton> acts = new ArrayList<>();
        if (sel != null) {
            String id = sel.id();
            acts.add(chip("deck:rename", Component.translatable("ygocraft.deck.ui.rename"), false,
                    () -> deckEdit(Message.DeckOp.RENAME, id, nameText, 0, null)));
            acts.add(chip("deck:duplicate", Component.translatable("ygocraft.deck.ui.duplicate"), false,
                    () -> deckEdit(Message.DeckOp.DUPLICATE, id, "", 0, null)));
            boolean confirming = confirmDelete;
            acts.add(chip("deck:delete", Component.translatable(confirming ? "ygocraft.deck.ui.confirm_delete" : "ygocraft.deck.ui.delete"),
                    confirming, () -> {
                        if (confirming) deckEdit(Message.DeckOp.DELETE, id, "", 0, null);
                        else confirmDelete = true;
                    }));
            boolean active = id.equals(decks.activeDeckId());
            acts.add(chip("deck:active", Component.translatable(active ? "ygocraft.deck.ui.active" : "ygocraft.deck.ui.activate"),
                    active, () -> deckEdit(Message.DeckOp.SET_ACTIVE, active ? "" : id, "", 0, null)));
            acts.add(chip("deck:cover", Component.translatable("ygocraft.deck.ui.set_cover"), coverPick, () -> coverPick = !coverPick));
            acts.add(chip("deck:export", Component.translatable("ygocraft.deck.ui.export"), false, () -> exportDeck(sel)));
            acts.add(chip("deck:section", Component.translatable("ygocraft.deck.ui.add_to",
                            Component.translatable(addToSide ? "ygocraft.deck.ui.section.side" : "ygocraft.deck.ui.section.main")),
                    addToSide, () -> addToSide = !addToSide));
        }
        acts.add(chip("deck:import", Component.translatable("ygocraft.deck.ui.import"), false, this::importDeck));
        int x = left;
        for (UiButton c : acts) {
            int w = c.rect().w();
            if (x + w > right && x > left) { x = left; y += CHIP_H + 3; }
            buttons.add(new UiButton(c.key(), new Rect(x, y, w, CHIP_H + 1), c.label(), c.active(), c.onClick()));
            x += w + 3;
        }
        y += CHIP_H + 6;

        if (sel == null) {
            g.textWithWordWrap(font, Component.translatable("ygocraft.deck.ui.none"), left, y, p.w() - 8, DIM);
            return;
        }
        g.text(font, Component.translatable("ygocraft.deck.ui.counts", sel.main(), sel.extra(), sel.side()), left, y, TEXT, false);
        y += 11;
        List<DeckProblem> problems = decks.problems();
        if (problems.isEmpty()) {
            g.text(font, Component.translatable("ygocraft.deck.ui.valid"), left, y, GREEN, false);
            y += 12;
        } else {
            g.text(font, Component.translatable("ygocraft.deck.ui.invalid", problems.size()), left, y, RED, false);
            y += 10;
            // problèmes : au plus ~35 % du panneau, et toujours assez de place pour 6 lignes de la liste du deck en
            // dessous ; la suite est résumée par « … »
            int maxY = Math.min(y + (int) (p.h() * 0.35), p.y() + p.h() - 2 - 6 * DECK_ROW_H - font.lineHeight - 3);
            for (DeckProblem pr : problems) {
                Component text = problemText(pr);
                int lines = font.split(text, p.w() - 14).size();
                if (y + lines * font.lineHeight > maxY) {           // plus de place : début du problème suivant + « … »
                    g.text(font, font.plainSubstrByWidth(text.getString(), p.w() - 14 - font.width("…")) + "…", left + 4, y, 0xFFFFA0A0, false);
                    y += font.lineHeight;
                    break;
                }
                g.textWithWordWrap(font, text, left + 4, y, p.w() - 14, 0xFFFFA0A0);
                y += lines * font.lineHeight;
            }
            y += 3;
        }

        // liste des cartes du deck
        Rect area = new Rect(p.x() + 2, y, p.w() - 4, p.y() + p.h() - 2 - y);
        deckList = area;
        g.fill(area.x(), area.y(), area.x() + area.w(), area.y() + area.h(), 0x60000000);
        if (decks.main().isEmpty() && decks.extra().isEmpty() && decks.side().isEmpty()) {
            g.textWithWordWrap(font, Component.translatable("ygocraft.deck.ui.empty"), area.x() + 3, area.y() + 3, area.w() - 6, DIM);
            return;
        }
        g.enableScissor(area.x(), area.y(), area.x() + area.w(), area.y() + area.h());
        int ry = area.y() + 2 - deckScroll;
        ry = drawSection(g, area, ry, "main", DeckEditor.Section.MAIN, decks.main(), mouseX, mouseY);
        ry = drawSection(g, area, ry, "extra", DeckEditor.Section.EXTRA, decks.extra(), mouseX, mouseY);
        ry = drawSection(g, area, ry, "side", DeckEditor.Section.SIDE, decks.side(), mouseX, mouseY);
        g.disableScissor();
        deckMaxScroll = Math.max(0, ry + deckScroll - (area.y() + area.h()));
    }

    private int drawSection(GuiGraphicsExtractor g, Rect area, int y, String name, DeckEditor.Section section, List<Long> ids,
                            int mouseX, int mouseY) {
        if (ids.isEmpty() && section != DeckEditor.Section.MAIN) return y;
        g.text(font, Component.translatable("ygocraft.deck.ui.header." + name, ids.size()), area.x() + 3, y, GOLD, false);
        deckLines.add("header:" + section.name() + ":" + ids.size());
        y += DECK_ROW_H + 1;
        // triée par type : Monstres, Magies, Pièges (en-tête avec le nombre de cartes de chaque groupe dans le Main Deck)
        var groups = com.ygocraft.core.deck.DeckListGroups.group(ids, cid -> {
            CardInfo ci = info(cid);
            return ci == null ? null : new com.ygocraft.core.deck.DeckListGroups.Card(
                    com.ygocraft.core.deck.DeckListGroups.groupOf(ci.kind()), ci.level(), ci.name());
        });
        for (var grp : groups) {
            if (section == DeckEditor.Section.MAIN) {
                g.text(font, Component.translatable("ygocraft.deck.ui.group." + grp.group().name().toLowerCase(Locale.ROOT), grp.count()),
                        area.x() + 6, y, 0xFFB8C4E0, false);
                deckLines.add("group:" + grp.group().name() + ":" + grp.count());
                y += DECK_ROW_H;
            }
            for (var row : grp.rows()) {
                long id = row.cardId();
                Map.Entry<Long, Integer> e = Map.entry(id, row.copies());
                deckLines.add("row:" + section.name() + ":" + id);
                Rect r = new Rect(area.x() + 2, y, area.w() - 4, DECK_ROW_H);
                boolean visible = r.y() >= area.y() && r.y() + r.h() <= area.y() + area.h();
                if (visible) {
                    boolean hover = r.contains(mouseX, mouseY);
                    if (hover) { g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), 0x40FFFFFF); hoveredDeckCard = id; }
                    CardInfo info = info(id);
                    String label = e.getValue() + "× " + (info == null ? Long.toString(id) : info.name());
                    int ban = ClientBanlist.limit(id);
                    int iconRoom = ban >= 0 ? DECK_ROW_H + 2 : 0;         // icône de la liste au bout de la ligne
                    g.text(font, font.plainSubstrByWidth(label, r.w() - 6 - iconRoom), r.x() + 3, r.y() + 1,
                            hover ? GOLD : ban >= 0 && e.getValue() > ban ? RED : TEXT, false);
                    if (ban >= 0) {
                        BanlistIcon.draw(g, font, r.x() + r.w() - DECK_ROW_H, r.y() + 1, DECK_ROW_H - 1, ban);
                        banIcons.put("row:" + section.name() + ":" + id, ban);
                    }
                    deckRows.add(new UiButton("row:" + section.name() + ":" + id, r, Component.literal(label), false,
                            () -> {
                                if (coverPick) { coverPick = false; deckEdit(Message.DeckOp.SET_COVER, selectedId(), "", id, section); }
                                else deckEdit(Message.DeckOp.REMOVE_CARD, selectedId(), "", id, section);
                            }));
                }
                y += DECK_ROW_H;
            }
        }
        return y + 3;
    }

    /** Problème du {@code DeckValidator}, traduit côté client (nom de carte dans la langue du joueur). */
    private Component problemText(DeckProblem pr) {
        if (pr.cardId() == 0) return Component.translatable(pr.code().translationKey(), pr.expected(), pr.actual());
        CardInfo info = info(pr.cardId());
        return Component.translatable(pr.code().translationKey(), info == null ? Long.toString(pr.cardId()) : info.name(),
                pr.code() == DeckProblem.Code.TYPE_BANNED ? Component.translatable(pr.typeKey()) : pr.expected(), pr.actual());
    }

    /** Détail de la carte survolée (Classeur) ou cliquée (éditeur de deck) ; molette pour défiler. */
    private void drawDetail(GuiGraphicsExtractor g, Rect p, long id) {
        if (id == 0) {
            g.fill(p.x(), p.y(), p.x() + p.w(), p.y() + p.h(), PANEL);
            g.textWithWordWrap(font, Component.translatable("ygocraft.binder.hint"), p.x() + 6, p.y() + 6, p.w() - 12, DIM);
            return;
        }
        if (id != lastHoveredId) { lastHoveredId = id; detailScroll = 0; }
        detailMaxScroll = CardDetailPanel.draw(g, font, p, id, detailScroll, countsLine(id));
    }

    /** « Possédées : n · Dans le deck : m » (ce qui est connu côté client). */
    private Component countsLine(long id) {
        int owned = -1;
        for (Message.CollectionEntry e : page.entries()) if (e.cardId() == id) owned = e.count();
        int inDeck = 0;
        if (deckMode && decks != null)
            for (List<Long> sec : List.of(decks.main(), decks.extra(), decks.side())) for (long c : sec) if (c == id) inDeck++;
        Component line = owned >= 0 ? Component.translatable("ygocraft.binder.owned", owned) : Component.empty();
        if (owned > 3) line = line.copy().append(" · ").append(Component.translatable("ygocraft.binder.surplus", owned - 3));
        if (deckMode && decks != null && !selectedId().isEmpty())
            line = line.copy().append(owned >= 0 ? " · " : "").append(Component.translatable("ygocraft.binder.in_deck", inDeck));
        int ban = ClientBanlist.limit(id);                         // statut dans la liste du serveur
        if (ban >= 0) line = line.copy().append(line.getString().isEmpty() ? "" : " · ")
                .append(Component.translatable("ygocraft.binder.banlist." + ban).withStyle(ban == 2 ? net.minecraft.ChatFormatting.GOLD
                        : net.minecraft.ChatFormatting.RED));
        return line;
    }


    private int wrap(GuiGraphicsExtractor g, Component text, int x, int y, int width, int color) {
        g.textWithWordWrap(font, text, x, y, width, color);
        return y + font.split(text, width).size() * font.lineHeight;
    }

    private static CardInfo info(long id) {
        return ClientCardData.get(id, com.ygocraft.mod.client.ClientConfig.cardLanguage());
    }

    // =========================================================================== entrées

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        // les pastilles du panneau (ajoutées en dernier) passent avant les boutons qu'il recouvre
        for (UiButton b : List.copyOf(buttons).reversed()) {
            if (b.rect().contains(event.x(), event.y())) { b.onClick().run(); return true; }
        }
        if (filtersOpen && filterPanel != null && filterPanel.contains(event.x(), event.y())) return true;
        if (deckMode) {
            for (UiButton b : List.copyOf(deckRows)) {
                if (b.rect().contains(event.x(), event.y())) { b.onClick().run(); return true; }
            }
            for (int i = 0; i < cellRects.size() && i < page.entries().size(); i++) {
                if (cellRects.get(i).contains(event.x(), event.y())) {
                    if (!selectedId().isEmpty()) {
                        deckEdit(Message.DeckOp.ADD_CARD, selectedId(), "", page.entries().get(i).cardId(),
                                addToSide ? DeckEditor.Section.SIDE : DeckEditor.Section.MAIN);
                        return true;
                    }
                }
            }
        }
        if (!deckMode) {                                   // Collection : clic = choisir la carte (détail, « Vendre 1 »)
            for (int i = 0; i < cellRects.size() && i < page.entries().size(); i++) {
                if (cellRects.get(i).contains(event.x(), event.y())) {
                    long id = page.entries().get(i).cardId();
                    focusCard = focusCard == id ? 0 : id;
                    confirmSellAll = false;
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (deckMode && gallery) {
            galleryScroll = (int) Math.max(0, Math.min(galleryMaxScroll, galleryScroll - scrollY * 16));
            return true;
        }
        if (filtersOpen && filterPanel != null && filterPanel.contains(mouseX, mouseY)) {
            filterScroll = (int) Math.max(0, Math.min(filterMaxScroll, filterScroll - scrollY * 12));
            return true;
        }
        if (deckMode) {
            if (hovered >= 0 && detailMaxScroll > 0 && mouseX < width - sideWidth() - 24) {   // détail (bulle) de la carte survolée
                detailScroll = (int) Math.max(0, Math.min(detailMaxScroll, detailScroll - scrollY * 12));
                return true;
            }
            if (deckList != null && deckList.contains(mouseX, mouseY))
                deckScroll = (int) Math.max(0, Math.min(deckMaxScroll, deckScroll - scrollY * 12));
            if (mouseX > width - sideWidth() - 12) return true;
        } else if (detailMaxScroll > 0 && mouseX > width - sideWidth() - 12) {
            detailScroll = (int) Math.max(0, Math.min(detailMaxScroll, detailScroll - scrollY * 12));
            return true;
        }
        // molette sur la grille = page suivante / précédente
        request(page.page() + (scrollY < 0 ? 1 : -1));
        return true;
    }

    // =========================================================================== tests client

    /** Tests client : tape une recherche comme le ferait le joueur. */
    public void testSearch(String text) { search.setValue(text); }

    /** Pour les tests : affiche le détail de la première carte de la page (comme un clic dans l'éditeur de deck). */
    public long testFocusFirstCard() { testPopupCard = page.entries().isEmpty() ? 0 : page.entries().getFirst().cardId(); return testPopupCard; }

    public void testClearPopup() { testPopupCard = 0; testDeckRowCard = 0; }

    /** Tests client : simule le survol de la première ligne de la liste du deck. @return la carte, 0 si deck vide */
    public long testHoverFirstDeckRow() {
        testDeckRowCard = decks == null || decks.main().isEmpty() ? 0 : decks.main().getFirst();
        return testDeckRowCard;
    }

    /** Pour les tests : fait défiler le panneau des filtres (borné au maximum utile). */
    public void testScrollFilters(int px) { filterScroll = Math.max(0, Math.min(Math.max(filterMaxScroll, 0), px)); }

    /** Pour les tests : fait défiler le panneau des filtres jusqu'à la pastille {@code key}. @return false si inconnue */
    public boolean testRevealFilter(String key) {
        for (UiButton b : lastPlacedChips) {
            if (!b.key().equals(key) || filterPanel == null) continue;
            int delta = b.rect().y() - (filterPanel.y() + filterPanel.h() / 2);
            filterScroll = Math.max(0, Math.min(filterMaxScroll, filterScroll + delta));
            return true;
        }
        return false;
    }

    /** Tests client : clique sur le bouton ou la pastille {@code key} (ex. "sort", "filters", "attr:DARK"). */
    public boolean testClick(String key) {
        List<UiButton> all = new ArrayList<>(buttons);
        all.addAll(deckRows);
        for (UiButton b : all.reversed()) {
            if (b.key().equals(key)) {
                Rect r = b.rect();
                return mouseClicked(new MouseButtonEvent(r.x() + r.w() / 2.0, r.y() + r.h() / 2.0,
                        new net.minecraft.client.input.MouseButtonInfo(0, 0)), false);
            }
        }
        return false;
    }

    public List<String> testButtonKeys() {
        List<String> keys = new ArrayList<>(buttons.stream().map(UiButton::key).toList());
        deckRows.forEach(b -> keys.add(b.key()));
        return keys;
    }

    /** Tests client : clique sur la i-ème carte de la grille (en mode Decks : l'ajoute au deck). */
    public boolean testClickCell(int i) {
        if (i >= cellRects.size()) return false;
        Rect r = cellRects.get(i);
        return mouseClicked(new MouseButtonEvent(r.x() + r.w() / 2.0, r.y() + r.h() / 2.0,
                new net.minecraft.client.input.MouseButtonInfo(0, 0)), false);
    }

    /** Tests client : tape un nom de deck comme le ferait le joueur. */
    public void testDeckName(String name) { if (nameBox != null) nameBox.setValue(name); }

    public boolean testIsGallery() { return deckMode && gallery; }

    /** Tests client : exemplaires en trop dans toute la collection, et message de la dernière vente. */
    public int testSurplus() { return page.surplusCards(); }

    public String testSellStatus() { return sellStatus == null ? "" : sellStatus.getString(); }

    public long testFocusedCard() { return focusCard; }

    /** Tests client : icônes de la liste dessinées à la dernière image (« cell:id » ou « row:MAIN:id » → 0 / 1 / 2). */
    public Map<String, Integer> testBanIcons() { return Map.copyOf(banIcons); }

    /** Tests client : la liste du deck dans l'ordre (« header:MAIN:40 », « group:MONSTERS:18 », « row:MAIN:id »…). */
    public List<String> testDeckLines() { return List.copyOf(deckLines); }

    /** Tests client : ligne « Possédées · Dans le deck · statut » du détail de la carte. */
    public String testCountsLine(long id) { return countsLine(id).getString(); }

    public CollectionQuery.Filter testFilter() { return filter; }

    /**
     * Tests client : défauts de mise en page détectables sans regarder la capture — bouton hors de l'écran,
     * texte plus large que son bouton, boutons qui se chevauchent, bouton sur le champ de recherche.
     */
    public List<String> testLayoutProblems() {
        List<String> problems = new ArrayList<>();
        Rect screen = new Rect(0, 0, width, height);
        for (int i = 0; i < buttons.size(); i++) {
            UiButton a = buttons.get(i);
            Rect r = a.rect();
            if (r.x() < screen.x() || r.y() < 0 || r.x() + r.w() > width || r.y() + r.h() > height)
                problems.add(a.key() + " hors de l'écran " + r);
            if (font.width(a.label()) > r.w() - 2) problems.add(a.key() + " : texte trop large (" + font.width(a.label()) + " > " + r.w() + ")");
            if (overlaps(r, searchRect)) problems.add(a.key() + " chevauche la recherche");
            if (deckMode && overlaps(r, nameRect)) problems.add(a.key() + " chevauche le nom du deck");
            for (int j = i + 1; j < buttons.size(); j++)
                if (overlaps(r, buttons.get(j).rect())) problems.add(a.key() + " chevauche " + buttons.get(j).key());
        }
        int statsRight = 12 + font.width(Component.translatable("ygocraft.binder.heading",
                Minecraft.getInstance().getUser() == null ? "" : Minecraft.getInstance().getUser().getName())) + 20
                + font.width(statsText(Component.translatable("ygocraft.binder.heading",
                        Minecraft.getInstance().getUser() == null ? "" : Minecraft.getInstance().getUser().getName())));
        if (statsRight > tabsLeft() - 4) problems.add("ligne de titre trop longue (" + statsRight + " > " + (tabsLeft() - 4) + ")");
        if (deckMode && deckList != null && deckList.h() < 3 * DECK_ROW_H)
            problems.add("liste du deck trop petite (" + deckList.h() + " px)");
        return problems;
    }

    private static boolean overlaps(Rect a, Rect b) {
        return a.x() < b.x() + b.w() && b.x() < a.x() + a.w() && a.y() < b.y() + b.h() && b.y() < a.y() + a.h();
    }
}
