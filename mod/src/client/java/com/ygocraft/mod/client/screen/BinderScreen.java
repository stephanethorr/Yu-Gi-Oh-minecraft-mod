package com.ygocraft.mod.client.screen;

import com.ygocraft.core.profile.CollectionQuery;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.client.data.ClientCardData;
import com.ygocraft.mod.client.data.ClientCardData.CardInfo;
import com.ygocraft.mod.client.duel.DuelLayout.Rect;
import com.ygocraft.mod.client.image.ClientImages;
import com.ygocraft.mod.client.network.YgoClientNetworking;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardKind;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Classeur : la collection virtuelle du joueur, page par page (40 cartes), avec recherche, filtres cumulables
 * (type de carte, attribut, niveau, type de monstre, sous-type de Magie/Piège) et tri (nom, niveau, ATK, DEF,
 * nombre, type ; croissant ou décroissant). Le filtrage et le tri sont faits par le serveur
 * ({@link CollectionQuery}) ; l'écran ne fait que demander des pages.
 */
public final class BinderScreen extends Screen {
    private static final int BG = 0xFF0E1118, PANEL = 0xE0101420, TEXT = 0xFFFFFFFF, DIM = 0xFFA0A8B8, GOLD = 0xFFFFC83D,
            BUTTON = 0xFF2E3B55, BUTTON_HOVER = 0xFF41557D, BUTTON_ON = 0xFF8A6A1E, FILTER_BG = 0xF5141A28;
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
    private final List<UiButton> buttons = new ArrayList<>();
    private final List<Rect> cellRects = new ArrayList<>();
    private int hovered = -1;
    private int detailScroll, detailMaxScroll;
    private long lastHoveredId;

    public BinderScreen(Message.CollectionPage first) {
        super(Component.translatable("ygocraft.binder.title"));
        this.page = first;
        this.filter = first.filter();
    }

    /** Nouvelle page reçue du serveur. */
    public void update(Message.CollectionPage p) { this.page = p; }

    public Message.CollectionPage page() { return page; }

    @Override
    protected void init() {
        int sw = Math.clamp(width - 24 - 296, 60, 110);
        searchRect = new Rect(12, BAR_Y, sw, BAR_H);
        search = new EditBox(font, searchRect.x(), searchRect.y(), searchRect.w(), searchRect.h(),
                Component.translatable("ygocraft.binder.search"));
        search.setHint(Component.translatable("ygocraft.binder.search"));
        search.setValue(filter.search());
        search.setResponder(text -> apply(filter.withSearch(text)));
        addRenderableWidget(search);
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
        String player = Minecraft.getInstance().getUser() == null ? "" : Minecraft.getInstance().getUser().getName();
        Component heading = Component.translatable("ygocraft.binder.heading", player);
        g.text(font, heading, 12, 10, GOLD, true);
        g.text(font, Component.translatable("ygocraft.binder.stats", page.totalCards(), page.uniqueCards(), page.wallet()),
                12 + font.width(heading) + 20, 10, DIM, true);

        layoutTopBar();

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
            if (!filtersOpen && r.contains(mouseX, mouseY)) hovered = i;
        }
        for (int i = 0; i < page.entries().size(); i++) if (i != hovered) drawCell(g, i, cellRects.get(i), false);
        if (hovered >= 0) drawCell(g, hovered, cellRects.get(hovered), true);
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

        drawDetail(g, new Rect(width - detailW - 12, 54, detailW, height - 54 - 34));
        drawButtons(g, buttons, mouseX, mouseY);
        if (filtersOpen) drawFilterPanel(g, mouseX, mouseY);
        super.extractRenderState(g, mouseX, mouseY, partialTick);   // champ de recherche
    }

    /** Barre du haut, de droite à gauche : sens du tri, clé de tri, Filtres, puis types de carte. */
    private void layoutTopBar() {
        int x = width - 12;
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

        // mise en page en flux : titre de section à gauche (colonne fixe), pastilles à la suite, retour à la ligne
        int labelW = 0;
        for (Section s : sections) labelW = Math.max(labelW, font.width(Component.translatable(s.title())));
        int left = p.x() + 6, chipsX = left + labelW + 6, right = p.x() + p.w() - 6;
        int top = p.y() + 6 - filterScroll, y = top;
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
        placed.add(new UiButton("clear", new Rect(right - cw, y, cw, CHIP_H + 2), clear, false,
                () -> apply(filter.cleared())));
        y += CHIP_H + 2;
        filterMaxScroll = Math.max(0, y + filterScroll - (p.y() + p.h() - 6));

        g.enableScissor(p.x() + 1, p.y() + 1, p.x() + p.w() - 1, p.y() + p.h() - 1);
        for (int[] t : titles)
            g.text(font, Component.translatable(sections.get(t[0]).title()), left, t[1] + 2, GOLD, false);
        if (sections.get(2).chips().isEmpty())
            g.text(font, Component.translatable("ygocraft.binder.filter.none"), chipsX, titles.get(2)[1] + 2, DIM, false);
        // seules les pastilles visibles sont cliquables
        List<UiButton> visible = placed.stream()
                .filter(b -> b.rect().y() >= p.y() && b.rect().y() + b.rect().h() <= p.y() + p.h()).toList();
        drawButtons(g, visible, mouseX, mouseY);
        g.disableScissor();
        buttons.addAll(visible);
    }

    private UiButton chip(String key, Component label, boolean active, Runnable onClick) {
        return new UiButton(key, new Rect(0, 0, font.width(label) + 8, CHIP_H), label, active, onClick);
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
        // les pastilles du panneau (ajoutées en dernier) passent avant les boutons qu'il recouvre
        for (UiButton b : List.copyOf(buttons).reversed()) {
            if (b.rect().contains(event.x(), event.y())) { b.onClick().run(); return true; }
        }
        if (filtersOpen && filterPanel != null && filterPanel.contains(event.x(), event.y())) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (filtersOpen && filterPanel != null && filterPanel.contains(mouseX, mouseY)) {
            filterScroll = (int) Math.max(0, Math.min(filterMaxScroll, filterScroll - scrollY * 12));
            return true;
        }
        if (detailMaxScroll > 0 && mouseX > width - Math.max(140, width / 5) - 12) {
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

    /** Tests client : clique sur le bouton ou la pastille {@code key} (ex. "sort", "filters", "attr:DARK"). */
    public boolean testClick(String key) {
        for (UiButton b : List.copyOf(buttons).reversed()) {
            if (b.key().equals(key)) {
                Rect r = b.rect();
                return mouseClicked(new MouseButtonEvent(r.x() + r.w() / 2.0, r.y() + r.h() / 2.0,
                        new net.minecraft.client.input.MouseButtonInfo(0, 0)), false);
            }
        }
        return false;
    }

    public List<String> testButtonKeys() { return buttons.stream().map(UiButton::key).toList(); }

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
            for (int j = i + 1; j < buttons.size(); j++)
                if (overlaps(r, buttons.get(j).rect())) problems.add(a.key() + " chevauche " + buttons.get(j).key());
        }
        int statsRight = 12 + font.width(Component.translatable("ygocraft.binder.heading",
                Minecraft.getInstance().getUser() == null ? "" : Minecraft.getInstance().getUser().getName())) + 20
                + font.width(Component.translatable("ygocraft.binder.stats", page.totalCards(), page.uniqueCards(), page.wallet()));
        if (statsRight > width) problems.add("ligne de titre trop longue (" + statsRight + " > " + width + ")");
        return problems;
    }

    private static boolean overlaps(Rect a, Rect b) {
        return a.x() < b.x() + b.w() && b.x() < a.x() + a.w() && a.y() < b.y() + b.h() && b.y() < a.y() + a.h();
    }
}
