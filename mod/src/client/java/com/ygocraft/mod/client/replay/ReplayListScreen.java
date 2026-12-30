package com.ygocraft.mod.client.replay;

import com.ygocraft.core.replay.FavoriteReplay;
import com.ygocraft.mod.client.api.Theme;
import com.ygocraft.mod.client.duel.DuelLayout.Rect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** « Revoir » (bouton du Classeur) : les duels gardés en favori sur ce PC, et l'accès aux derniers duels du serveur. */
public final class ReplayListScreen extends Screen {
    private static final int ROW = 20;
    private final Screen parent;
    private List<FavoriteReplay> favorites;
    private Rect frame = new Rect(0, 0, 0, 0);
    private final List<Rect> labels = new ArrayList<>();
    private int scroll, visible;
    private long deleteAsked = -1;

    public ReplayListScreen(Screen parent) {
        super(Component.translatable("ygocraft.replay.favorites"));
        this.parent = parent;
        reload();
    }

    private void reload() {
        ReplayFiles.list(found -> {
            favorites = found;
            if (Minecraft.getInstance().gui.screen() == this) rebuildWidgets();
        });
    }

    @Override
    protected void init() {
        int w = Math.min(360, width - 8), h = Math.min(230, height - 8), x = (width - w) / 2, y = (height - h) / 2;
        frame = new Rect(x, y, w, h);
        labels.clear();
        int n = favorites == null ? 0 : favorites.size();
        visible = Math.max(1, (h - 52) / ROW);
        scroll = Math.clamp(scroll, 0, Math.max(0, n - visible));
        for (int i = 0; i < visible && scroll + i < n; i++) {
            FavoriteReplay r = favorites.get(scroll + i);
            int ry = y + 22 + i * ROW;
            labels.add(new Rect(x + 8, ry + 1, w - 16 - 92, ROW - 3));
            add(x + w - 92, ry, 58, Component.translatable("ygocraft.replay.open"), () -> ReplayPlayback.start(r), Theme.Style.MAIN);
            add(x + w - 30, ry, 22, Component.literal(deleteAsked == r.savedAt() ? "?" : "✖"), () -> delete(r), Theme.Style.DANGER);
        }
        int half = (w - 20) / 2;
        add(x + 8, y + h - 24, half, Component.translatable("ygocraft.replay.recent"), this::recent, Theme.Style.STD);
        add(x + w - 8 - half, y + h - 24, half, Component.translatable("gui.back"), this::onClose, Theme.Style.STD);
    }

    private void add(int x, int y, int w, Component label, Runnable press, Theme.Style style) {
        addRenderableWidget(Theme.widget(font, label, press, x, y, w, 18, style));
    }

    /** Deux clics : un favori supprimé ne se retrouve pas. */
    private void delete(FavoriteReplay r) {
        if (deleteAsked != r.savedAt()) {
            deleteAsked = r.savedAt();
            rebuildWidgets();
        } else ReplayFiles.delete(r.savedAt(), ok -> reload());
    }

    /** La liste du serveur arrive dans le chat : on l'ouvre pour que les liens [Revoir] soient cliquables. */
    private void recent() {
        var mc = Minecraft.getInstance();
        mc.player.connection.sendCommand("ygo replay");
        mc.gui.setScreen(new ChatScreen("", false));
    }

    @Override public void onClose() { Minecraft.getInstance().gui.setScreen(parent); }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scroll -= (int) Math.signum(dy);
        rebuildWidgets();
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        Theme.panel(g, frame, false);
        int y = Theme.header(g, font, frame, title);
        if (favorites != null && favorites.isEmpty())
            Theme.fitted(g, font, Component.translatable("ygocraft.replay.no_favorite"),
                    new Rect(frame.x() + 8, y + 6, frame.w() - 16, frame.h() - 60), Theme.TEXT);
        var date = DateTimeFormatter.ofPattern("dd/MM HH:mm").withZone(ZoneId.systemDefault());
        for (int i = 0; i < labels.size() && favorites != null && scroll + i < favorites.size(); i++) {
            FavoriteReplay r = favorites.get(scroll + i);
            Theme.fitted(g, font, Component.translatable("ygocraft.replay.row", date.format(Instant.ofEpochMilli(r.savedAt())),
                    String.join(" vs ", r.opened().playerNames()), r.turns()), labels.get(i), Theme.TEXT);
        }
        if (favorites != null)
            Theme.scrollbar(g, frame.x() + frame.w() - 6, frame.y() + 22, visible * ROW, scroll, visible, favorites.size());
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }
}
