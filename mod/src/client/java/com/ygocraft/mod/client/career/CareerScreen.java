package com.ygocraft.mod.client.career;

import com.ygocraft.core.career.Career;
import com.ygocraft.core.duelist.DuelistRoster;
import com.ygocraft.mod.client.render.DuelistRenderer;
import com.ygocraft.mod.entity.DuelistEntity;
import com.ygocraft.mod.entity.YgoEntities;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.EntitySpawnReason;

import java.util.SplittableRandom;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.client.ClientConfig;
import com.ygocraft.mod.client.api.Theme;
import com.ygocraft.mod.client.data.ClientCardData;
import com.ygocraft.mod.client.duel.DuelLayout.Rect;
import com.ygocraft.mod.client.image.ClientImages;
import com.ygocraft.mod.client.network.YgoClientNetworking;
import com.ygocraft.mod.client.screen.WalletHud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Carrière solo : une porte par époque en haut ; dessous, le chemin des duellistes qui mène au boss (nœud plus grand) et
 * la fiche du palier choisi avec le bouton Duel. Nœuds et portes sont des boutons (clavier, narration).
 */
public final class CareerScreen extends Screen {
    private Message.CareerState state;
    private int selected;                                       // palier affiché dans la fiche
    private Rect frame, path, detail;
    private DuelistEntity model;                                // l'adversaire montré en 3D (jamais ajouté au monde)

    public CareerScreen(Message.CareerState state) {
        super(Component.translatable("ygocraft.career.title"));
        this.state = state;
        selected = Math.min(state.cleared(), Career.size() - 1);
    }

    public void update(Message.CareerState next) {
        if (next.cleared() != state.cleared()) selected = Math.min(next.cleared(), Career.size() - 1);
        state = next;
        rebuildWidgets();
    }

    private boolean done(int step) { return step < state.cleared(); }
    private boolean open(int step) { return step == state.cleared() && step < state.playable(); }
    private boolean locked(int step) { return !done(step) && !open(step); }

    private void select(int step) {
        selected = step;
        rebuildWidgets();
    }

    @Override
    protected void init() {
        int w = Math.min(width - 8, 460), h = Math.min(height - 8, 250);
        frame = new Rect((width - w) / 2, (height - h) / 2, w, h);
        int top = frame.y() + 57, bottom = frame.y() + h - 6;
        int side = Math.max(120, Math.min(176, w * 2 / 5));
        path = new Rect(frame.x() + 6, top, w - side - 16, bottom - top);
        detail = new Rect(path.x() + path.w() + 4, top, side, bottom - top);

        int gate = (w - 12) / Career.ERAS.size(), x = frame.x() + 6;
        for (Career.Era era : Career.ERAS) {
            addRenderableWidget(gate(era, x + 1, frame.y() + 19, gate - 2, 35));
            x += gate;
        }
        var steps = Career.eraOf(selected).steps();
        for (int i = 0; i < steps.size(); i++) addRenderableWidget(node(steps.get(i), i, steps.size()));
        Career.Step s = Career.step(selected);
        model = preview(s);
        Button duel = Theme.widget(font, Component.translatable(done(selected) ? "ygocraft.career.beaten"
                        : open(selected) ? "ygocraft.career.duel" : "ygocraft.career.closed"), () -> challenge(s.index()),
                detail.x() + 6, detail.y() + detail.h() - 22, detail.w() - 12, 17, Theme.Style.MAIN);
        duel.active = open(selected);
        addRenderableWidget(duel);
        addRenderableWidget(Theme.widget(font, Component.literal("✕"), this::onClose,
                frame.x() + w - 18, frame.y() + 3, 13, 13, Theme.Style.DANGER));
    }

    /** Le PNJ du duelliste, avec sa tenue (tirée de son UUID, donc toujours la même) et son Duel Disk. */
    private DuelistEntity preview(Career.Step s) {
        var level = minecraft.level;
        if (level == null) return null;
        DuelistEntity e = YgoEntities.DUELIST.create(level, EntitySpawnReason.LOAD);
        if (e != null) {
            e.setUUID(DuelistRoster.uuidFor(s.duelist(), new SplittableRandom(s.index())));
            e.setId(-1000 - s.index());                          // exigé par le rendu ; négatif : aucune entité du monde
        }
        DuelistRenderer.armed = e;
        return e;
    }

    @Override
    public void removed() { DuelistRenderer.armed = null; }

    /** Porte d'une époque : arche de pierre, nom, avancement, cadenas tant qu'on n'y est pas arrivé. */
    private Button gate(Career.Era era, int x, int y, int w, int h) {
        var steps = era.steps();
        int first = steps.getFirst().index(), beaten = Math.max(0, Math.min(steps.size(), state.cleared() - first));
        boolean shown = Career.eraOf(selected) == era, shut = first > state.cleared() || first >= state.playable();
        Component name = Component.translatable(era.nameKey());
        Button b = new Button(x, y, w, h, name, p -> select(Math.max(first, Math.min(state.cleared(), steps.getLast().index()))),
                s -> s.get()) {
            @Override
            protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
                Rect r = new Rect(getX(), getY(), getWidth(), getHeight());
                Theme.panel(g, r, shown);
                if (isHoveredOrFocused() && !shown) g.outline(r.x(), r.y(), r.w(), r.h(), Theme.GOLD_DARK);
                Theme.fitted(g, font, name, new Rect(r.x() + 4, r.y() + 4, r.w() - 8, 18), shut ? 0xFF8C7C66 : shown ? Theme.GOLD : Theme.TEXT);
                int by = r.y() + r.h() - 11;
                if (shut) padlock(g, r.x() + r.w() / 2 - 3, by);
                else {
                    String n = beaten == steps.size() ? "✔ " + beaten + "/" + steps.size() : beaten + "/" + steps.size();
                    g.centeredText(font, n, r.x() + r.w() / 2, by, beaten == steps.size() ? Theme.GREEN : Theme.DIM);
                }
            }
        };
        return b;
    }

    /** Centre du nœud {@code i} : le chemin monte en zigzag de gauche à droite jusqu'au boss. */
    private int[] center(int i, int count) {
        int margin = 22, x = path.x() + margin + (path.w() - 2 * margin) * i / (count - 1);
        int swing = Math.min(34, path.h() / 5);
        int y = path.y() + path.h() / 2 + (i == count - 1 ? -swing / 2 : i % 2 == 0 ? swing : -swing);
        return new int[]{x, y};
    }

    private int nodeSize(Career.Step s) {
        int base = path.w() >= 220 && path.h() >= 170 ? 32 : 24;
        return s.boss() ? base + 10 : base;
    }

    private Button node(Career.Step s, int i, int count) {
        int size = nodeSize(s);
        int[] c = center(i, count);
        return new Button(c[0] - size / 2, c[1] - size / 2, size, size, Component.literal(s.duelist().name()),
                p -> select(s.index()), n -> n.get()) {
            @Override
            protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
                int x = getX(), y = getY(), n = getWidth();
                boolean current = open(s.index()), chosen = selected == s.index();
                int rim = done(s.index()) ? Theme.GOLD : current ? Theme.LAPIS : 0xFF6B5C49;
                if (current && System.currentTimeMillis() / 500 % 2 == 0) rim = 0xFFBFD4FF;       // palier à jouer : il clignote
                if (chosen || isHoveredOrFocused()) g.outline(x - 3, y - 3, n + 6, n + 6, chosen ? Theme.TEXT : Theme.GOLD_DARK);
                g.fill(x - 1, y - 1, x + n + 1, y + n + 1, Theme.INK);
                g.fill(x, y, x + n, y + n, rim);
                g.fill(x + 3, y + 3, x + n - 3, y + n - 3, Theme.INK);
                face(g, s, x + 4, y + 4, n - 8);
                if (locked(s.index())) {
                    g.fill(x + 3, y + 3, x + n - 3, y + n - 3, 0xB0140F0C);
                    padlock(g, x + n / 2 - 3, y + n / 2 - 4);
                }
                if (done(s.index())) {
                    g.fill(x + n - 7, y + n - 8, x + n + 4, y + n + 3, Theme.INK);
                    g.text(font, "✔", x + n - 5, y + n - 6, Theme.GREEN, false);
                }
                if (s.boss()) g.centeredText(font, Component.translatable("ygocraft.career.boss"), x + n / 2, y + n + 5, Theme.RED);
            }
        };
    }

    /** Visage du duelliste, pris sur sa peau (64×64) : visage puis couche des cheveux. */
    private static void face(GuiGraphicsExtractor g, Career.Step s, int x, int y, int size) {
        Identifier skin = Identifier.fromNamespaceAndPath("ygocraft", s.duelist().texturePath());
        g.blit(RenderPipelines.GUI_TEXTURED, skin, x, y, 8f, 8f, size, size, 8, 8, 64, 64);
        g.blit(RenderPipelines.GUI_TEXTURED, skin, x, y, 40f, 8f, size, size, 8, 8, 64, 64);
    }

    private static void padlock(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x + 1, y, x + 6, y + 1, Theme.DIM);
        g.fill(x + 1, y + 1, x + 2, y + 4, Theme.DIM);
        g.fill(x + 5, y + 1, x + 6, y + 4, Theme.DIM);
        g.fill(x, y + 4, x + 7, y + 9, Theme.DIM);
        g.fill(x + 3, y + 5, x + 4, y + 8, Theme.INK);
    }

    private void challenge(int step) {
        YgoClientNetworking.send(new Message.CareerChallenge(step));
        onClose();
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        ClientImages.get().tickRenderThread();                  // envoie au GPU la carte vedette téléchargée
        Theme.wall(g, width, height);
        Theme.panel(g, frame, false);
        Theme.band(g, frame);
        g.centeredText(font, title, frame.x() + frame.w() / 2, frame.y() + 5, Theme.GOLD);
        Theme.inset(g, path);
        var steps = Career.eraOf(selected).steps();
        for (int i = 1; i < steps.size(); i++) {                    // dalles reliant les duellistes : dorées une fois franchies
            int[] a = center(i - 1, steps.size()), b = center(i, steps.size());
            int color = state.cleared() >= steps.get(i).index() ? Theme.GOLD : 0xFF5A4C3D;
            int dots = (int) Math.hypot(b[0] - a[0], b[1] - a[1]) / 6;
            for (int k = 1; k < dots; k++) {
                int x = a[0] + (b[0] - a[0]) * k / dots, y = a[1] + (b[1] - a[1]) * k / dots;
                g.fill(x - 2, y - 2, x + 2, y + 2, Theme.INK);
                g.fill(x - 1, y - 1, x + 1, y + 1, color);
            }
        }
        if (state.cleared() >= Career.size()) {
            Theme.fitted(g, font, Component.translatable("ygocraft.career.complete"),
                    new Rect(path.x() + 6, path.y() + 5, path.w() - 12, 20), Theme.GREEN);
        } else if (Career.eraOf(selected).steps().getFirst().index() >= state.playable()) {
            Theme.fitted(g, font, Component.translatable("ygocraft.career.not_yet"),
                    new Rect(path.x() + 6, path.y() + 5, path.w() - 12, 20), Theme.RED);
        }
        details(g, mouseX, mouseY);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    /** Fiche : nom, difficulté, adversaire en 3D, carte vedette, deck, récompenses. */
    private void details(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        Theme.panel(g, detail, false);
        Career.Step s = Career.step(selected);
        int x = detail.x() + 6, w = detail.w() - 12;
        int y = Theme.fitted(g, font, Component.literal(s.duelist().name()), new Rect(x, detail.y() + 6, w, 10), Theme.GOLD) + 2;
        String stars = "★".repeat(s.level().ordinal() + 1) + "☆".repeat(3 - s.level().ordinal());
        y = Theme.fitted(g, font, Component.literal(stars + " ").append(Component.translatable(s.level().translationKey())),
                new Rect(x, y, w, 10), Theme.TEXT) + 4;

        int rewardTop = detail.y() + detail.h() - 48;              // récompenses au-dessus du bouton
        int high = rewardTop - y - 3, half = w / 2;
        Theme.inset(g, new Rect(x, y, half, high));
        if (model != null) InventoryScreen.extractEntityInInventoryFollowsMouse(g, x + 1, y + 1, x + half - 1, y + high - 1,
                Math.min((int) (high / 2.3f), half * 2 / 3), 0.0625f, mouseX, mouseY, model);

        int cx = x + half + 4, cw = w - half - 4;
        int cardH = Math.min(high - 24, cw * 86 / 59), cardW = cardH * 59 / 86, left = cx + (cw - cardW) / 2;
        var tex = ClientImages.small(s.card());
        if (tex != null) g.blit(RenderPipelines.GUI_TEXTURED, tex.id(), left, y, 0f, 0f, cardW, cardH, tex.width(), tex.height(), tex.width(), tex.height());
        else { g.fill(left, y, left + cardW, y + cardH, 0xFF7A4A22); g.outline(left, y, cardW, cardH, Theme.GOLD_DARK); }
        var info = ClientCardData.get(s.card(), ClientConfig.cardLanguage());
        if (info != null) Theme.fitted(g, font, Component.literal(info.name()), new Rect(cx, y + cardH + 2, cw, 11), Theme.TEXT);
        Theme.fitted(g, font, Component.translatable("ygocraft.career.deck", Component.translatable(Career.eraOf(selected).nameKey())),
                new Rect(cx, y + cardH + 13, cw, high - cardH - 13), Theme.DIM);

        WalletHud.amount(g, font, s.money(), x, rewardTop, done(s.index()) ? Theme.DIM : Theme.GOLD);
        Theme.fitted(g, font, Component.translatable("ygocraft.career.boosters", s.boosters()),
                new Rect(x, rewardTop + 13, w, 10), done(s.index()) ? Theme.DIM : Theme.TEXT);
    }
}
