package com.ygocraft.mod.client.screen;

import com.ygocraft.mod.client.api.Theme;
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
    private static final int TEXT = Theme.TEXT, DIM = Theme.DIM, GOLD = Theme.GOLD, RED = Theme.RED, GREEN = Theme.GREEN, SURPLUS = 0xFFFF9F40;
    private static final int TAB_Y = 6, TAB_H = 14, DECK_ROW_H = 10;
    private static final int COLS = 10, ROWS = 4, BAR_Y = 28, BAR_H = 16, CHIP_H = 11, FIELD_H = 15, MENU_ROW = 12;
    private static final CardKind[] KINDS = CardKind.values();

    /** {@code key} identifie le bouton (tests, vérification de mise en page). */
    private record UiButton(String key, Rect rect, Component label, boolean active, Runnable onClick) {}

    private Message.CollectionPage page;
    private CollectionQuery.Filter filter;
    private EditBox search;
    private Rect searchRect = new Rect(0, 0, 0, 0);
    private boolean filtersOpen;
    private Rect filterPanel;
    private String openMenu = "";                 // liste déroulante ouverte (critère de filtre, ou « Actions » du deck)
    private Rect menuRect;                       // sa place à la dernière image
    private int menuScroll, menuMaxScroll;
    private final Map<String, String> menuOf = new LinkedHashMap<>();   // choix → sa liste, même fermée (tests)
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
    private int sideWidth() { return deckMode ? Math.max(cardColumn() > 0 ? 156 : 190, width * 3 / 10) : Math.max(140, width / 5); }

    /** Éditeur : largeur de la colonne du milieu (carte survolée en grand) ; 0 = fenêtre trop petite, la fiche est une bulle. */
    private int cardColumn() { return deckMode && width >= 470 ? Math.max(112, width / 4) : 0; }

    private Rect sidePanel() {
        int w = sideWidth();
        return new Rect(width - w - 12, 54, w, height - 54 - 34);
    }

    private Rect cardPanel() {
        Rect side = sidePanel();
        return new Rect(side.x() - 12 - cardColumn(), side.y(), cardColumn(), side.h());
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
        search.setHint(Component.literal(font.plainSubstrByWidth(Component.translatable("ygocraft.binder.search").getString(), sw - 8)));
        search.setValue(filter.search());
        search.setResponder(text -> apply(filter.withSearch(text)));
        addRenderableWidget(search);
        if (deckMode) {
            Rect p = sidePanel();
            nameRect = new Rect(p.x() + 23, p.y() + 5, p.w() - 29, 14);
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
        YgoClientNetworking.send(new Message.CollectionRequest(p, filter, pageSize));
    }

    private int pageSize = CollectionQuery.PAGE_SIZE;   // autant que la grille peut en montrer

    private static <E> Set<E> toggle(Set<E> set, E value) {
        Set<E> s = new LinkedHashSet<>(set);
        if (!s.remove(value)) s.add(value);
        return s;
    }

    // =========================================================================== rendu

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        Theme.wall(g, width, height);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        ClientImages.get().tickRenderThread();
        buttons.clear();
        cellRects.clear();
        banIcons.clear();
        menuOf.clear();
        Runnable menu = null;                        // liste déroulante ouverte, dessinée en dernier
        String player = Minecraft.getInstance().getUser() == null ? "" : Minecraft.getInstance().getUser().getName();
        Component heading = Component.translatable("ygocraft.binder.heading", player);
        g.text(font, heading, 12, 9, GOLD, true);
        g.text(font, statsText(heading), 12 + font.width(heading) + 20, 9, TEXT, true);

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
        if (nameBox != null) nameBox.setVisible(!filtersOpen);
        layoutTopBar();

        // grille de cartes
        int detailW = sideWidth();
        int gridX = 12, gridY = 54, gridW = width - detailW - 36 - (cardColumn() > 0 ? cardColumn() + 12 : 0), gridH = height - gridY - 34;
        int cols = COLS, cellW = 0;                   // colonnes : autant qu'il en faut pour les plus grandes cartes possibles
        for (int c = COLS; c >= 5; c--) {
            int w = Math.min(gridW / c, (int) (gridH / ((CollectionQuery.PAGE_SIZE + c - 1) / c) / (86.0 / 59.0)));
            if (w > cellW) { cellW = w; cols = c; }
        }
        int cellH = (int) Math.round(cellW * 86.0 / 59.0);
        int gap = Math.max(2, cellW / 14);
        int cw = cellW - gap, ch = cellH - gap;
        cols = Math.max(cols, gridW / cellW);         // la place en trop à droite sert aussi : pas de trou
        int rows = Math.max(1, gridH / cellH), size = Math.clamp(cols * rows, CollectionQuery.PAGE_SIZE, CollectionQuery.MAX_PAGE_SIZE);
        if (size != pageSize) {                       // fenêtre différente : redemander la page qui contient la 1re carte vue
            int first = page.page() * pageSize;
            pageSize = size;
            request(first / size);
        }
        hovered = -1;
        Theme.inset(g, new Rect(gridX - 5, gridY - 5, gridW + 8, gridH + 9));
        boolean covered = filtersOpen && filterPanel != null && filterPanel.contains(mouseX, mouseY)
                || !openMenu.isEmpty() && menuRect != null && menuRect.contains(mouseX, mouseY);
        for (int i = 0; i < Math.min(page.entries().size(), cols * rows); i++) {
            Rect r = new Rect(gridX + (i % cols) * cellW, gridY + (i / cols) * cellH, cw, ch);
            cellRects.add(r);
            if (!covered && r.contains(mouseX, mouseY)) hovered = i;
        }
        Map<Long, Integer> inDeck = new HashMap<>();
        if (deckMode && decks != null)
            for (List<Long> sec : List.of(decks.main(), decks.extra(), decks.side())) for (long id : sec) inDeck.merge(id, 1, Integer::sum);
        for (int i = 0; i < cellRects.size(); i++) if (i != hovered) drawCell(g, i, cellRects.get(i), false, inDeck);
        if (hovered >= 0) drawCell(g, hovered, cellRects.get(hovered), true, inDeck);
        if (page.entries().isEmpty())
            g.centeredText(font, Component.translatable("ygocraft.binder.empty"), gridX + gridW / 2, gridY + gridH / 2, DIM);

        // pages
        int py = height - 26;
        buttons.add(new UiButton("prev", new Rect(gridX, py, 24, 18), Component.literal("<"), false,
                () -> request(page.page() - 1)));
        boolean compact = deckMode || width < 400;               // place pour les messages, ou pour « Vendre surplus »
        int nav = compact ? 116 : 216;
        g.centeredText(font, compact ? Component.literal((page.page() + 1) + " / " + page.pageCount())
                : Component.translatable("ygocraft.binder.page", page.page() + 1, page.pageCount(), page.matching()), gridX + nav / 2 + 12, py + 5, TEXT);
        buttons.add(new UiButton("next", new Rect(gridX + nav, py, 24, 18), Component.literal(">"), false,
                () -> request(page.page() + 1)));

        if (deckMode) {
            hoveredDeckCard = testDeckRowCard;
            menu = drawDeckPanel(g, sidePanel(), covered ? -1 : mouseX, covered ? -1 : mouseY);
            // bas d'écran : message (couverture à choisir, refus, deck exporté), sinon nom de la carte survolée
            Component line = null;
            int color = GOLD;
            if (coverPick) line = Component.translatable("ygocraft.deck.ui.pick_cover");
            else if (shownError != null && System.currentTimeMillis() < errorUntil) {
                line = Component.translatable(shownError);
                color = shownOk ? GREEN : RED;
            } else if (hoveredDeckCard != 0 && detailMaxScroll > 0) line = Component.translatable("ygocraft.deck.ui.shift_hint");
            else if (hovered >= 0 && info(page.entries().get(hovered).cardId()) != null)
                line = Component.literal(info(page.entries().get(hovered).cardId()).name());
            int bx = gridX + nav + 32;
            if (line != null) Theme.fitted(g, font, line, new Rect(bx, py + 5, width - 12 - bx, 18), color);
        } else {
            Rect detailRect = drawSellBar(g, sidePanel(), py);
            drawDetail(g, detailRect, hovered >= 0 ? page.entries().get(hovered).cardId() : focusCard);
        }
        drawButtons(g, buttons, mouseX, mouseY);
        if (deckMode && (!filtersOpen || cardColumn() > 0)) {      // éditeur de deck : fiche de la carte survolée, au milieu ou en bulle
            // carte survolée dans la grille, sinon dans la liste du deck (nom seul) : fiche complète (effet, niveau, ATK…)
            long pid = hovered >= 0 ? page.entries().get(hovered).cardId() : hoveredDeckCard != 0 ? hoveredDeckCard : testPopupCard;
            if (cardColumn() > 0) drawDetail(g, cardPanel(), pid != 0 ? pid : lastHoveredId);   // la dernière reste affichée
            else if (pid != 0) {
                int pw = Math.min(sideWidth(), hovered >= 0 ? gridW / 2 + 20 : gridW + 3);
                boolean onRight = hovered >= 0 && cellRects.get(hovered).x() + cellRects.get(hovered).w() / 2 > gridX + gridW / 2;
                Rect pr = new Rect(onRight ? gridX : gridX + gridW - pw, gridY, pw, gridH);   // du côté opposé au curseur
                g.nextStratum();
                drawDetail(g, pr, pid);
            }
        }
        if (filtersOpen) { g.nextStratum(); menu = drawFilterPanel(g, mouseX, mouseY); }   // nouvelle couche : recouvre aussi le texte
        super.extractRenderState(g, mouseX, mouseY, partialTick);   // champ de recherche
        Theme.field(g, search);
        if (nameBox != null) Theme.field(g, nameBox);
        menuRect = null;
        if (menu != null) menu.run();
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
        Theme.inset(g, new Rect(side.x(), sy - 1, side.w(), 20));
        int x = side.x() + side.w();
        if (owned > 3) {
            Component label = Component.translatable("ygocraft.binder.sell.one");
            int w = Math.min(side.w(), font.width(label) + 10);
            long id = focusCard;
            buttons.add(new UiButton("sell:one", new Rect(x - w, sy, w, 18), label, false, () -> sell(id, false)));
            x -= w + 4;
        }
        int room = x - side.x() - 8;
        if (status != null && room > 20)
            Theme.fitted(g, font, status, new Rect(side.x() + 4, font.width(status) <= room ? sy + 5 : sy + 1, room, 17),
                    sellStatus != null && status == sellStatus ? (sellStatusError ? RED : GREEN) : DIM);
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
        Component replay = replayLabel();                                          // revoir ses duels
        int wr = font.width(replay) + 12;
        buttons.add(new UiButton("tab:replay", new Rect(x - wd - 3 - wc - 3 - wg - 3 - wr, TAB_Y, wr, TAB_H), replay, false,
                () -> net.minecraft.client.Minecraft.getInstance().gui.setScreen(new com.ygocraft.mod.client.replay.ReplayListScreen(this))));
    }

    private int tabsLeft() { return tabsLeftWithoutReplay() - 3 - (font.width(replayLabel()) + 12); }

    /** « Revoir », réduit à une icône quand la ligne de titre n'a plus la place (très petites fenêtres). */
    private Component replayLabel() {
        Component full = Component.translatable("ygocraft.replay.button");
        String player = net.minecraft.client.Minecraft.getInstance().getUser() == null ? ""
                : net.minecraft.client.Minecraft.getInstance().getUser().getName();
        int heading = 12 + font.width(Component.translatable("ygocraft.binder.heading", player)) + 20;
        return heading <= tabsLeftWithoutReplay() - 3 - (font.width(full) + 12) - 4 ? full : Component.literal("▶");
    }

    private int tabsLeftWithoutReplay() {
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
        x = addRight(x, "filters", fl, filtersOpen || n > 0, () -> { filtersOpen = !filtersOpen; openMenu = ""; });
        List<UiButton> kinds = kindChips();
        kindsInBar = x - kinds.stream().mapToInt(b -> b.rect().w() + 3).sum() > searchRect.x() + searchRect.w() + 6 + font.width("desc") + 8;
        if (kindsInBar) for (UiButton b : kinds.reversed()) x = addRight(x, b.key(), b.label(), b.active(), b.onClick());
    }

    private boolean kindsInBar;                  // Monstres / Magies / Pièges : dans la barre, ou dans les filtres si elle est trop courte

    private List<UiButton> kindChips() {
        List<UiButton> out = new ArrayList<>();
        for (CardKind k : KINDS)
            out.add(chip("kind:" + k.name(), Component.translatable("ygocraft.binder.kind." + k.name().toLowerCase(Locale.ROOT)),
                    filter.kinds().contains(k), () -> apply(filter.withKinds(toggle(filter.kinds(), k)))));
        return out;
    }

    private int addRight(int right, String key, Component label, boolean active, Runnable onClick) {
        int w = font.width(label) + 8;
        buttons.add(new UiButton(key, new Rect(right - w, BAR_Y, w, BAR_H), label, active, onClick));
        return right - w - 3;
    }

    private void drawButtons(GuiGraphicsExtractor g, List<UiButton> list, int mouseX, int mouseY) {
        for (UiButton b : list) {
            Rect r = b.rect();
            // confirmation d'une vente ou d'une suppression : ocre
            Theme.Style style = b.key().equals("deck:rename") ? Theme.Style.MAIN : !b.active() ? Theme.Style.STD : b.key().equals("sell:all") || b.key().equals("deck:delete") ? Theme.Style.DANGER : Theme.Style.ON;
            Theme.button(g, font, r, b.label(), style, true, r.contains(mouseX, mouseY));
        }
    }

    // =========================================================================== panneau de filtres

    /** Un critère = une liste déroulante. {@code any} remet le critère à zéro ; {@code multi} : plusieurs choix possibles. */
    private record Section(String title, List<UiButton> chips, boolean multi, Runnable any) {}

    /**
     * Petit panneau sous le bouton « Filtres » : une liste déroulante par critère, les résultats restent visibles dessous.
     * @return de quoi dessiner la liste ouverte (par-dessus tout le reste), ou {@code null}
     */
    private Runnable drawFilterPanel(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        List<Section> sections = new ArrayList<>();
        if (!kindsInBar) sections.add(new Section("ygocraft.binder.filter.kind", kindChips(), true, () -> apply(filter.withKinds(Set.of()))));
        List<UiButton> attrs = new ArrayList<>();
        for (Attribute a : Attribute.values()) {
            if (!page.availableAttributes().contains(a) && !filter.attributes().contains(a)) continue;
            attrs.add(chip("attr:" + a.name(), Component.translatable("ygocraft.attribute." + a.name().toLowerCase(Locale.ROOT)),
                    filter.attributes().contains(a), () -> apply(filter.withAttributes(toggle(filter.attributes(), a)))));
        }
        sections.add(new Section("ygocraft.binder.filter.attribute", attrs, true, () -> apply(filter.withAttributes(Set.of()))));
        List<UiButton> levels = new ArrayList<>();
        for (int l = 0; l <= CollectionQuery.MAX_LEVEL; l++) {
            int lv = l;
            if (!page.availableLevels().contains(l) && !filter.levels().contains(l)) continue;
            levels.add(chip("level:" + l, Component.literal(String.valueOf(l)), filter.levels().contains(l),
                    () -> apply(filter.withLevels(toggle(filter.levels(), lv)))));
        }
        sections.add(new Section("ygocraft.binder.filter.level", levels, true, () -> apply(filter.withLevels(Set.of()))));
        List<UiButton> races = new ArrayList<>();
        for (MonsterRace r : MonsterRace.values()) {
            if (!page.availableRaces().contains(r) && !filter.races().contains(r)) continue;
            races.add(chip("race:" + r.name(), Component.translatable("ygocraft.race." + r.name().toLowerCase(Locale.ROOT)),
                    filter.races().contains(r), () -> apply(filter.withRaces(toggle(filter.races(), r)))));
        }
        sections.add(new Section("ygocraft.binder.filter.race", races, true, () -> apply(filter.withRaces(Set.of()))));
        List<UiButton> spells = new ArrayList<>();
        for (SpellType t : java.util.Arrays.stream(SpellType.values()).filter(t -> t != SpellType.PENDULUM).toList())
            spells.add(chip("spell:" + t.name(), Component.translatable("ygocraft.spell_type." + t.name().toLowerCase(Locale.ROOT)),
                    filter.spellTypes().contains(t), () -> apply(filter.withSpellTypes(toggle(filter.spellTypes(), t)))));
        sections.add(new Section("ygocraft.binder.filter.spell", spells, true, () -> apply(filter.withSpellTypes(Set.of()))));
        List<UiButton> traps = new ArrayList<>();
        for (TrapType t : TrapType.values())
            traps.add(chip("trap:" + t.name(), Component.translatable("ygocraft.trap_type." + t.name().toLowerCase(Locale.ROOT)),
                    filter.trapTypes().contains(t), () -> apply(filter.withTrapTypes(toggle(filter.trapTypes(), t)))));
        sections.add(new Section("ygocraft.binder.filter.trap", traps, true, () -> apply(filter.withTrapTypes(Set.of()))));

        // ---- critères avancés (proposés même si aucune carte ne les utilise encore)
        CollectionQuery.More more = filter.more();
        int[] stats = {0, 500, 1000, 1500, 2000, 2500, 3000};
        sections.add(new Section("ygocraft.binder.filter.atk_min", boundChips("atkmin", stats, more.atkMin(),
                v -> apply(filter.withMore(more.withAtk(v, more.atkMax())))), false, () -> apply(filter.withMore(more.withAtk(-1, more.atkMax())))));
        sections.add(new Section("ygocraft.binder.filter.atk_max", boundChips("atkmax", stats, more.atkMax(),
                v -> apply(filter.withMore(more.withAtk(more.atkMin(), v)))), false, () -> apply(filter.withMore(more.withAtk(more.atkMin(), -1)))));
        sections.add(new Section("ygocraft.binder.filter.def_min", boundChips("defmin", stats, more.defMin(),
                v -> apply(filter.withMore(more.withDef(v, more.defMax())))), false, () -> apply(filter.withMore(more.withDef(-1, more.defMax())))));
        sections.add(new Section("ygocraft.binder.filter.def_max", boundChips("defmax", stats, more.defMax(),
                v -> apply(filter.withMore(more.withDef(more.defMin(), v)))), false, () -> apply(filter.withMore(more.withDef(more.defMin(), -1)))));
        List<UiButton> frames = new ArrayList<>();
        for (MonsterFrame fr : MonsterFrame.values())
            frames.add(chip("frame:" + fr.name(), Component.translatable("ygocraft.frame." + fr.name().toLowerCase(Locale.ROOT)),
                    more.frames().contains(fr), () -> apply(filter.withMore(more.withFrames(toggle(more.frames(), fr))))));
        sections.add(new Section("ygocraft.binder.filter.frame", frames, true, () -> apply(filter.withMore(more.withFrames(Set.of())))));
        List<UiButton> abilities = new ArrayList<>();
        for (MonsterAbility ab : MonsterAbility.values())
            abilities.add(chip("ability:" + ab.name(), Component.translatable("ygocraft.ability." + ab.name().toLowerCase(Locale.ROOT)),
                    more.abilities().contains(ab), () -> apply(filter.withMore(more.withAbilities(toggle(more.abilities(), ab))))));
        sections.add(new Section("ygocraft.binder.filter.ability", abilities, true, () -> apply(filter.withMore(more.withAbilities(Set.of())))));
        List<UiButton> links = new ArrayList<>();
        for (int l = 1; l <= 8; l++) {
            int lv = l;
            links.add(chip("link:" + l, Component.literal(String.valueOf(l)), more.linkRatings().contains(l),
                    () -> apply(filter.withMore(more.withLinkRatings(toggle(more.linkRatings(), lv))))));
        }
        sections.add(new Section("ygocraft.binder.filter.link", links, true, () -> apply(filter.withMore(more.withLinkRatings(Set.of())))));
        List<UiButton> scales = new ArrayList<>();
        for (int s = 0; s <= 13; s++) {
            int sv = s;
            scales.add(chip("scale:" + s, Component.literal(String.valueOf(s)), more.scales().contains(s),
                    () -> apply(filter.withMore(more.withScales(toggle(more.scales(), sv))))));
        }
        sections.add(new Section("ygocraft.binder.filter.scale", scales, true, () -> apply(filter.withMore(more.withScales(Set.of())))));
        List<UiButton> setChips = new ArrayList<>();
        java.util.TreeSet<String> setCodes = new java.util.TreeSet<>(page.availableSets());
        setCodes.addAll(more.sets());
        for (String code : setCodes)
            setChips.add(chip("set:" + code, Component.literal(code), more.sets().contains(code),
                    () -> apply(filter.withMore(more.withSets(toggle(more.sets(), code))))));
        sections.add(new Section("ygocraft.binder.filter.set", setChips, true, () -> apply(filter.withMore(more.withSets(Set.of())))));
        List<UiButton> rarityChips = new ArrayList<>();
        java.util.TreeSet<String> rarities = new java.util.TreeSet<>(page.availableRarities());
        rarities.addAll(more.rarities());
        for (String r : rarities)
            rarityChips.add(chip("rarity:" + r, Component.translatable("ygocraft.rarity." + r), more.rarities().contains(r),
                    () -> apply(filter.withMore(more.withRarities(toggle(more.rarities(), r))))));
        sections.add(new Section("ygocraft.binder.filter.rarity", rarityChips, true, () -> apply(filter.withMore(more.withRarities(Set.of())))));
        List<UiButton> copies = new ArrayList<>();
        for (int n : new int[]{2, 3})
            copies.add(chip("copies:" + n, Component.translatable("ygocraft.binder.filter.copies_n", n), more.minCopies() == n,
                    () -> apply(filter.withMore(more.withMinCopies(more.minCopies() == n ? 0 : n)))));
        sections.add(new Section("ygocraft.binder.filter.copies", copies, false, () -> apply(filter.withMore(more.withMinCopies(0)))));

        // deux ou trois colonnes de listes, juste sous la barre
        int w = Math.min(width - 24, 480), cols = w >= 380 ? 3 : 2, rows = (sections.size() + cols - 1) / cols;
        Rect p = new Rect(width - 12 - w, 48, w, 21 + rows * (FIELD_H + 3) + 5);
        filterPanel = p;
        buttons.removeIf(b -> overlaps(b.rect(), p));              // recouverts : pas cliquables à travers le panneau
        Theme.panel(g, p, true);
        Theme.sprite(g, "header", p.x() + 4, p.y() + 3, p.w() - 8, 15);
        g.text(font, Component.translatable("ygocraft.binder.filter.active", filter.activeCriteria()), p.x() + 8, p.y() + 7, GOLD, true);
        Component clear = Component.translatable("ygocraft.binder.filter.clear");
        int cw = font.width(clear) + 10, inner = p.w() - 14, fieldW = (inner - 3 * (cols - 1)) / cols;
        UiButton clearButton = new UiButton("clear", new Rect(p.x() + p.w() - 7 - cw, p.y() + 4, cw, CHIP_H + 1), clear, false,
                () -> { openMenu = ""; apply(filter.cleared()); });
        drawButtons(g, List.of(clearButton), mouseX, mouseY);
        buttons.add(clearButton);
        Runnable menu = null;
        for (int i = 0; i < sections.size(); i++) {
            Section s = sections.get(i);
            Rect r = new Rect(p.x() + 7 + i % cols * (fieldW + 3), p.y() + 21 + i / cols * (FIELD_H + 3), fieldW, FIELD_H);
            for (UiButton c : s.chips()) menuOf.put(c.key(), s.title());
            drawField(g, r, s, r.contains(mouseX, mouseY));
            if (s.chips().isEmpty()) continue;
            buttons.add(new UiButton("field:" + s.title(), r, Component.empty(), false, () -> toggleMenu(s.title())));
            if (openMenu.equals(s.title())) menu = () -> drawMenu(g, r, options(s), true, mouseX, mouseY);
        }
        return menu;
    }

    /** Liste déroulante fermée : critère à gauche, choix en cours à droite (en or s'il y en a un). */
    private void drawField(GuiGraphicsExtractor g, Rect r, Section s, boolean hover) {
        String chosen = String.join(", ", s.chips().stream().filter(UiButton::active).map(b -> b.label().getString()).toList());
        boolean on = !chosen.isEmpty(), empty = s.chips().isEmpty();
        Component title = Component.translatable(s.title());
        Theme.inset(g, r);
        g.outline(r.x(), r.y(), r.w(), r.h(), !empty && hover || on || openMenu.equals(s.title()) ? GOLD : 0xFF6B4E22);
        g.text(font, title, r.x() + 4, r.y() + 4, DIM, false);
        String value = on ? chosen : Component.translatable(empty ? "ygocraft.binder.filter.none" : "ygocraft.binder.filter.any").getString();
        int room = r.w() - font.width(title) - 22;
        if (font.width(value) > room) value = font.plainSubstrByWidth(value, room - font.width("…")) + "…";
        g.text(font, value, r.x() + r.w() - 14 - font.width(value), r.y() + 4, on ? GOLD : empty ? 0xFF6E6052 : TEXT, false);
        g.text(font, "\u25BC", r.x() + r.w() - 11, r.y() + 4, empty ? 0xFF6E6052 : GOLD, false);
    }

    /** Choix d'un critère, « Tous » en tête. Un seul choix possible : la liste se referme aussitôt. */
    private List<UiButton> options(Section s) {
        List<UiButton> out = new ArrayList<>();
        out.add(chip("any:" + s.title(), Component.translatable("ygocraft.binder.filter.any"), s.chips().stream().noneMatch(UiButton::active),
                () -> { openMenu = ""; s.any().run(); }));
        for (UiButton c : s.chips())
            out.add(s.multi() ? c : chip(c.key(), c.label(), c.active(), () -> { openMenu = ""; c.onClick().run(); }));
        return out;
    }

    private void toggleMenu(String id) {
        openMenu = openMenu.equals(id) ? "" : id;
        menuScroll = 0;
        confirmDelete = false;
    }

    /** Liste ouverte sous (ou sur) {@code anchor}, en plusieurs colonnes si elle est longue ; molette s'il n'y a pas la place. */
    private void drawMenu(GuiGraphicsExtractor g, Rect anchor, List<UiButton> options, boolean checks, int mouseX, int mouseY) {
        int n = options.size(), pad = checks ? 18 : 8, below = height - 4 - anchor.y() - anchor.h(), above = anchor.y() - 4;
        boolean down = below >= n * MENU_ROW + 10 || below >= above;
        int fit = Math.max(1, ((down ? below : above) - 10) / MENU_ROW);
        int cell = options.stream().mapToInt(b -> font.width(b.label())).max().orElse(0) + pad;
        int cols = Math.clamp((n + fit - 1) / fit, 1, Math.max(1, (width - 24) / cell)), rows = (n + cols - 1) / cols, shown = Math.min(rows, fit);
        if (cols == 1) cell = Math.max(cell, anchor.w() - 10);
        menuMaxScroll = rows - shown;
        menuScroll = Math.clamp(menuScroll, 0, menuMaxScroll);
        int w = cols * cell + 10 + (menuMaxScroll > 0 ? 5 : 0), h = shown * MENU_ROW + 10;
        Rect r = new Rect(Math.clamp(anchor.x(), 4, Math.max(4, width - 4 - w)), down ? anchor.y() + anchor.h() : anchor.y() - h, w, h);
        menuRect = r;
        buttons.removeIf(b -> overlaps(b.rect(), r));
        g.nextStratum();
        Theme.panel(g, r, true);
        for (int i = 0; i < n; i++) {
            int row = i % rows - menuScroll;
            if (row < 0 || row >= shown) continue;
            UiButton o = options.get(i);
            Rect c = new Rect(r.x() + 5 + i / rows * cell, r.y() + 5 + row * MENU_ROW, cell, MENU_ROW);
            boolean hover = c.contains(mouseX, mouseY);
            if (hover) g.fill(c.x(), c.y(), c.x() + c.w(), c.y() + c.h(), 0x40F2C14E);
            if (checks) {
                g.outline(c.x() + 3, c.y() + 2, 8, 8, o.active() || hover ? GOLD : Theme.GOLD_DARK);
                if (o.active()) g.fill(c.x() + 5, c.y() + 4, c.x() + 9, c.y() + 8, GOLD);
            }
            g.text(font, o.label(), c.x() + pad - 4, c.y() + 2, o.active() && !checks ? RED : o.active() || hover ? GOLD : TEXT, false);
            buttons.add(new UiButton(o.key(), c, o.label(), o.active(), o.onClick()));
        }
        Theme.scrollbar(g, r.x() + w - 8, r.y() + 5, shown * MENU_ROW, menuScroll, shown, rows);
    }

    /** Choix d'une borne (ATK/DEF min ou max) : un seul à la fois. */
    private List<UiButton> boundChips(String key, int[] values, int current, java.util.function.IntConsumer set) {
        List<UiButton> out = new ArrayList<>();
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
        Theme.tag(g, font, count, r.x() + r.w() - 2, r.y() + r.h() - 2, r.w() * 3 / 5, e.count() > 3 ? SURPLUS : e.count() == 3 ? GOLD : TEXT, true, 1);
        if (!deckMode && e.cardId() == focusCard) Theme.frame(g, r, GOLD);   // carte cliquée
        int used = inDeck.getOrDefault(e.cardId(), 0);
        if (used > 0) {                                        // exemplaires déjà dans le deck édité
            Theme.tag(g, font, String.valueOf(used), r.x() + 2, r.y() + r.h() - 2, r.w() * 2 / 5, used >= e.count() ? RED : 0xFF8FB4FF, false, 1);
        }
        // liste du serveur, comme dans le vrai jeu : rond barré (interdite), « 1 » (limitée), « 2 » (semi-limitée)
        int ban = BanlistIcon.drawTopRight(g, font, e.cardId(), r.x(), r.y(), r.w(), BanlistIcon.sizeFor(r.w()));
        if (ban >= 0) banIcons.put("cell:" + e.cardId(), ban);
        if (hover) {
            Theme.frame(g, r, 0xFFFFF2C0);
        }
    }

    // =========================================================================== onglet Decks

    /**
     * Galerie de l'onglet Decks : une case par deck (carte de couverture, nom, Main / Extra / Side, validité, deck
     * actif) et une case « + Nouveau deck ». Clic = ouvrir le deck dans l'éditeur.
     */
    private void drawGallery(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        deckRows.clear();
        int ax = 12, ay = 34, aw = width - 24, ah = height - ay - 10;
        g.text(font, Component.translatable("ygocraft.deck.ui.my_decks"), ax, ay, GOLD, true);
        // « Importer » (presse-papiers) en haut à droite de la galerie, et le dernier message
        Component imp = Component.translatable(width < 400 ? "ygocraft.deck.ui.import" : "ygocraft.deck.ui.import_clipboard");
        Rect ib = new Rect(ax + aw - font.width(imp) - 12, ay - 3, font.width(imp) + 12, 13);
        boolean ih = ib.contains(mouseX, mouseY);
        Theme.button(g, font, ib, imp, Theme.Style.STD, true, ih);
        deckRows.add(new UiButton("deck:import", ib, Component.empty(), false, this::importDeck));
        if (shownError != null && System.currentTimeMillis() < errorUntil) {
            Component msg = Component.translatable(shownError);
            int mx = ax + font.width(Component.translatable("ygocraft.deck.ui.my_decks")) + 12;
            int room = Math.max(20, ib.x() - mx - 6);
            Theme.fitted(g, font, msg, new Rect(mx, font.width(msg) <= room ? ay : ay - 4, room, 14), shownOk ? GREEN : RED);
        }
        ay += 12; ah -= 12;
        List<Message.DeckSummary> list = decks == null ? List.of() : decks.decks();
        int tileW = 92, cardW = 44, cardH = (int) Math.round(cardW * 86.0 / 59.0), tileH = cardH + 38, gap = 8;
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
            Theme.panel(g, t, hover || i < list.size() && list.get(i).id().equals(decks.activeDeckId()));
            Rect card = new Rect(t.x() + (tileW - cardW) / 2, t.y() + 5, cardW, cardH);
            if (i == list.size()) {                                      // case « + Nouveau deck »
                Theme.inset(g, card);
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
            ClientImages.CardTexture tex = d.coverCardId() == 0 ? null : ClientImages.small(d.coverCardId());
            if (tex != null) g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, tex.id(), card.x(), card.y(), 0f, 0f,
                    card.w(), card.h(), tex.width(), tex.height(), tex.width(), tex.height());
            else g.fillGradient(card.x(), card.y(), card.x() + card.w(), card.y() + card.h(), 0xFF7A4A22, 0xFF3E200C);
            // bouton « deck actif » en haut à droite de la case : un clic suffit, sans ouvrir le deck
            Rect star = new Rect(t.x() + t.w() - 18, t.y() + 5, 13, 13);
            boolean starHover = star.contains(mouseX, mouseY) && mouseY >= ay && mouseY <= ay + ah;
            Theme.button(g, font, star, Component.literal(active ? "★" : "☆"), active ? Theme.Style.ON : Theme.Style.STD, true, starHover);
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

    /**
     * Éditeur : nom du deck (modifiable), deck actif, menu « Actions », problèmes du {@code DeckValidator}, puis les cartes du
     * deck en images (clic = retirer un exemplaire ; molette pour défiler).
     * @return de quoi dessiner le menu « Actions » ouvert (par-dessus tout le reste), ou {@code null}
     */
    private Runnable drawDeckPanel(GuiGraphicsExtractor g, Rect p, int mouseX, int mouseY) {
        Theme.panel(g, p, false);
        deckRows.clear();
        deckLines.clear();
        deckList = null;
        int left = p.x() + 6, right = p.x() + p.w() - 6;
        Message.DeckSummary sel = decks == null ? null : decks.selected().orElse(null);
        // « < » : retour à la galerie de decks (la case « + Nouveau deck » y est aussi)
        buttons.add(new UiButton("deck:back", new Rect(left, p.y() + 5, 14, 14), Component.literal("<"), false,
                () -> { gallery = true; coverPick = false; openMenu = ""; }));
        int y = p.y() + 23;
        if (sel == null) {
            g.textWithWordWrap(font, Component.translatable("ygocraft.deck.ui.none"), left, y, p.w() - 12, DIM);
            return null;
        }
        String id = sel.id();
        List<UiButton> acts = new ArrayList<>();
        acts.add(deckAction("rename", () -> deckEdit(Message.DeckOp.RENAME, id, nameText, 0, null)));
        acts.add(deckAction("duplicate", () -> deckEdit(Message.DeckOp.DUPLICATE, id, "", 0, null)));
        acts.add(chip("deck:cover", Component.translatable("ygocraft.deck.ui.set_cover"), false, () -> { openMenu = ""; coverPick = !coverPick; }));
        acts.add(deckAction("export", () -> exportDeck(sel)));
        acts.add(deckAction("import", this::importDeck));
        boolean confirming = confirmDelete;                    // le menu reste ouvert pour la confirmation
        acts.add(chip("deck:delete", Component.translatable(confirming ? "ygocraft.deck.ui.confirm_delete" : "ygocraft.deck.ui.delete"),
                confirming, () -> {
                    if (confirming) { openMenu = ""; deckEdit(Message.DeckOp.DELETE, id, "", 0, null); }
                    else confirmDelete = true;
                }));
        for (UiButton a : acts) menuOf.put(a.key(), "deck");
        Component more = Component.translatable("ygocraft.deck.ui.menu");
        int mw = font.width(more) + 10, first = right - mw - 3 - left;
        Rect menuButton = new Rect(right - mw, y, mw, 14);
        buttons.add(new UiButton("deck:menu", menuButton, more, openMenu.equals("deck"), () -> toggleMenu("deck")));
        boolean active = id.equals(decks.activeDeckId());
        if (!nameText.isBlank() && !nameText.equals(sel.name()))   // nom modifié : le bouton propose de l'enregistrer
            buttons.add(new UiButton("deck:rename", new Rect(left, y, first, 14), Component.translatable("ygocraft.deck.ui.rename"), false, acts.getFirst().onClick()));
        else buttons.add(new UiButton("deck:active", new Rect(left, y, first, 14), Component.translatable(active ? "ygocraft.deck.ui.active" : "ygocraft.deck.ui.activate"),
                active, () -> deckEdit(Message.DeckOp.SET_ACTIVE, active ? "" : id, "", 0, null)));
        y += 17;
        // où vont les cartes cliquées dans la collection, et validité du deck
        UiButton section = chip("deck:section", Component.translatable("ygocraft.deck.ui.add_to",
                Component.translatable(addToSide ? "ygocraft.deck.ui.section.side" : "ygocraft.deck.ui.section.main")), addToSide, () -> addToSide = !addToSide);
        buttons.add(new UiButton(section.key(), new Rect(left, y, section.rect().w(), CHIP_H + 1), section.label(), addToSide, section.onClick()));
        List<DeckProblem> problems = decks.problems();
        int sx = left + section.rect().w() + 5;
        Theme.fitted(g, font, problems.isEmpty() ? Component.translatable("ygocraft.deck.ui.valid") : Component.translatable("ygocraft.deck.ui.invalid", problems.size()),
                new Rect(sx, y + 2, right - sx, 9), problems.isEmpty() ? GREEN : RED);
        y += 15;
        Rect area0 = new Rect(p.x() + 5, y, p.w() - 10, 0);
        int cardH = cardHeight((area0.w() - 7) / deckCols(area0) - 2);
        if (!problems.isEmpty()) {
            // problèmes : au plus ~35 % du panneau, et toujours la place d'une rangée de cartes en dessous ; la suite est
            // résumée par « … » et se lit en entier au survol
            int from = y, maxY = Math.min(y + (int) (p.h() * 0.35), p.y() + p.h() - 5 - cardH - 30 - font.lineHeight);
            for (DeckProblem pr : problems) {
                Component text = problemText(pr);
                int lines = font.split(text, p.w() - 18).size();
                if (y + lines * font.lineHeight > maxY) {           // plus de place : début du problème suivant + « … »
                    g.text(font, font.plainSubstrByWidth(text.getString(), p.w() - 18 - font.width("…")) + "…", left + 4, y, 0xFFFFB09A, false);
                    y += font.lineHeight;
                    break;
                }
                g.textWithWordWrap(font, text, left + 4, y, p.w() - 18, 0xFFFFB09A);
                y += lines * font.lineHeight;
            }
            if (mouseX >= left && mouseX < right && mouseY >= from && mouseY < y)
                g.setComponentTooltipForNextFrame(font, problems.stream().map(this::problemText).toList(), mouseX, mouseY);
            y += 3;
        }

        // cartes du deck
        Rect area = new Rect(p.x() + 5, y, p.w() - 10, p.y() + p.h() - 5 - y);
        deckList = area;
        Theme.inset(g, area);
        if (decks.main().isEmpty() && decks.extra().isEmpty() && decks.side().isEmpty()) {
            Theme.fitted(g, font, Component.translatable("ygocraft.deck.ui.empty"), new Rect(area.x() + 4, area.y() + 4, area.w() - 8, area.h() - 8), DIM);
            return actionsMenu(g, menuButton, acts, mouseX, mouseY);
        }
        g.enableScissor(area.x(), area.y() + 1, area.x() + area.w(), area.y() + area.h() - 1);
        int ry = area.y() + 2 - deckScroll;
        ry = drawSection(g, area, ry, "main", DeckEditor.Section.MAIN, decks.main(), mouseX, mouseY);
        ry = drawSection(g, area, ry, "extra", DeckEditor.Section.EXTRA, decks.extra(), mouseX, mouseY);
        ry = drawSection(g, area, ry, "side", DeckEditor.Section.SIDE, decks.side(), mouseX, mouseY);
        g.disableScissor();
        deckMaxScroll = Math.max(0, ry + deckScroll - (area.y() + area.h()));
        Theme.scrollbar(g, area.x() + area.w() - 4, area.y() + 1, area.h() - 2, Math.min(deckScroll, deckMaxScroll), area.h(), area.h() + deckMaxScroll);
        return actionsMenu(g, menuButton, acts, mouseX, mouseY);
    }

    private Runnable actionsMenu(GuiGraphicsExtractor g, Rect anchor, List<UiButton> acts, int mouseX, int mouseY) {
        return !openMenu.equals("deck") ? null : () -> {
            var mc = Minecraft.getInstance();                      // vraie position : la souris est « ailleurs » pour ce que le menu recouvre
            drawMenu(g, anchor, acts, false, (int) mc.mouseHandler.getScaledXPos(mc.getWindow()), (int) mc.mouseHandler.getScaledYPos(mc.getWindow()));
        };
    }

    private UiButton deckAction(String key, Runnable run) {
        return chip("deck:" + key, Component.translatable("ygocraft.deck.ui." + key), false, () -> { openMenu = ""; run.run(); });
    }

    /**
     * Colonnes de cartes de l'éditeur : les plus grandes cartes (22 à 44 de large) qui montrent tout le deck sans défiler.
     * Un Main Deck en cours compte pour 40 cartes, pour que la taille ne change pas à chaque ajout.
     */
    private int deckCols(Rect area) {
        int w = area.w() - 7, cols = Math.max(1, w / 46);
        for (; w / (cols + 1) - 2 >= 22; cols++) {
            int step = cardHeight(w / cols - 2) + 2, h = 4;
            for (int n : new int[]{Math.max(40, decks.main().size()), decks.extra().size(), decks.side().size()})
                if (n > 0) h += DECK_ROW_H + 3 + (n + cols - 1) / cols * step;
            if (h <= area.h()) break;
        }
        return cols;
    }
    private static int cardHeight(int w) { return Math.round(w * 86f / 59f); }

    private int drawSection(GuiGraphicsExtractor g, Rect area, int y, String name, DeckEditor.Section section, List<Long> ids,
                            int mouseX, int mouseY) {
        if (ids.isEmpty() && section != DeckEditor.Section.MAIN) return y;
        g.text(font, Component.translatable("ygocraft.deck.ui.header." + name, ids.size()), area.x() + 3, y, GOLD, false);
        deckLines.add("header:" + section.name() + ":" + ids.size());
        y += DECK_ROW_H + 1;
        // à la suite, dans l'ordre Monstres, Magies, Pièges ; tous les exemplaires sont montrés
        var groups = com.ygocraft.core.deck.DeckListGroups.group(ids, cid -> {
            CardInfo ci = info(cid);
            return ci == null ? null : new com.ygocraft.core.deck.DeckListGroups.Card(
                    com.ygocraft.core.deck.DeckListGroups.groupOf(ci.kind()), ci.level(), ci.name());
        });
        int cols = deckCols(area), cw = (area.w() - 7) / cols - 2, ch = cardHeight(cw), i = 0;
        for (var grp : groups) {
            if (section == DeckEditor.Section.MAIN) deckLines.add("group:" + grp.group().name() + ":" + grp.count());
            for (var row : grp.rows()) {
                long id = row.cardId();
                String key = "row:" + section.name() + ":" + id;
                deckLines.add(key);
                for (int n = 0; n < row.copies(); n++, i++) {
                    Rect r = new Rect(area.x() + 3 + i % cols * (cw + 2), y + i / cols * (ch + 2), cw, ch);
                    int top = Math.max(r.y(), area.y()), bottom = Math.min(r.y() + ch, area.y() + area.h());
                    if (bottom <= top) continue;                   // hors de la liste : ni dessinée ni cliquable
                    Rect seen = new Rect(r.x(), top, cw, bottom - top);
                    com.ygocraft.mod.client.api.YgoClientApi.drawFullCard(g, id, r.x(), r.y(), cw, ch);
                    int ban = BanlistIcon.drawTopRight(g, font, id, r.x(), r.y(), cw, BanlistIcon.sizeFor(cw));
                    if (ban >= 0) banIcons.put(key, ban);
                    if (seen.contains(mouseX, mouseY)) {
                        Theme.frame(g, r, coverPick ? GOLD : 0xFFFFF2C0);
                        hoveredDeckCard = id;
                    }
                    deckRows.add(new UiButton(key, seen, Component.empty(), false, () -> {
                        if (coverPick) { coverPick = false; deckEdit(Message.DeckOp.SET_COVER, selectedId(), "", id, section); }
                        else deckEdit(Message.DeckOp.REMOVE_CARD, selectedId(), "", id, section);
                    }));
                }
            }
        }
        y += (i + cols - 1) / cols * (ch + 2);
        return y + 2;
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
            Theme.panel(g, p, false);
            g.textWithWordWrap(font, Component.translatable("ygocraft.binder.hint"), p.x() + 7, p.y() + 7, p.w() - 14, DIM);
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
        // liste déroulante ouverte : un clic ailleurs la referme, sans rien toucher d'autre
        if (!openMenu.isEmpty() && menuRect != null) {
            boolean inside = menuRect.contains(event.x(), event.y());
            if (!inside && buttons.stream().noneMatch(b -> b.rect().contains(event.x(), event.y())
                    && (b.key().startsWith("field:") || List.of("deck:menu", "filters", "clear").contains(b.key())))) { openMenu = ""; return true; }
            if (inside && buttons.stream().noneMatch(b -> b.rect().contains(event.x(), event.y()))) return true;
        }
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
        if (!openMenu.isEmpty()) {
            menuScroll = Math.clamp(menuScroll + (scrollY < 0 ? 1 : -1), 0, menuMaxScroll);
            return true;
        }
        if (filtersOpen && filterPanel != null && filterPanel.contains(mouseX, mouseY)) return true;
        if (deckMode) {
            if (hoveredDeckCard != 0 && minecraft.hasShiftDown()) {    // Maj + molette : texte de la carte du deck survolée
                double step = scrollY != 0 ? scrollY : scrollX;           // Maj la rend parfois horizontale
                detailScroll = (int) Math.clamp(detailScroll - step * 12, 0, detailMaxScroll);
                return true;
            }
            boolean middle = cardColumn() > 0;                      // trois colonnes : la molette suit la colonne survolée
            if (detailMaxScroll > 0 && (middle ? cardPanel().contains(mouseX, mouseY) : hovered >= 0 && mouseX < width - sideWidth() - 24)) {
                detailScroll = (int) Math.max(0, Math.min(detailMaxScroll, detailScroll - scrollY * 12));
                return true;
            }
            if (deckList != null && deckList.contains(mouseX, mouseY))
                deckScroll = (int) Math.max(0, Math.min(deckMaxScroll, deckScroll - scrollY * 12));
            if (mouseX > (middle ? cardPanel().x() : width - sideWidth() - 12)) return true;
        } else if (detailMaxScroll > 0 && mouseX > width - sideWidth() - 12) {
            detailScroll = (int) Math.max(0, Math.min(detailMaxScroll, detailScroll - scrollY * 12));
            return true;
        }
        // molette sur la grille = page suivante / précédente
        request(page.page() + (scrollY < 0 ? 1 : -1));
        return true;
    }

    /** Échap referme d'abord la liste ouverte, puis les filtres, puis l'écran. */
    @Override
    public void onClose() {
        if (!openMenu.isEmpty()) openMenu = "";
        else if (filtersOpen) filtersOpen = false;
        else super.onClose();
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

    /** Tests client : ouvre la liste déroulante qui contient {@code key} (ou referme celle qui le cache). @return false si inconnu */
    public boolean testRevealFilter(String key) {
        String menu = menuOf.getOrDefault(key, "");
        boolean ok = !menu.isEmpty() || !openMenu.isEmpty();
        openMenu = menu;
        menuScroll = 0;
        return ok;
    }

    /** Tests client : centre du bouton, du choix ou de la carte {@code key}, pour un vrai clic de souris ; {@code null} si absent. */
    public int[] testCenter(String key) {
        List<UiButton> all = new ArrayList<>(deckRows);
        all.addAll(buttons);
        for (int i = 0; i < cellRects.size(); i++) all.add(new UiButton("cell:" + i, cellRects.get(i), Component.empty(), false, null));
        for (UiButton b : all.reversed()) if (b.key().equals(key)) return new int[]{b.rect().x() + b.rect().w() / 2, b.rect().y() + b.rect().h() / 2};
        return null;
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
        deckRows.stream().map(UiButton::key).distinct().forEach(keys::add);
        menuOf.keySet().forEach(k -> { if (!keys.contains(k)) keys.add(k); });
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
