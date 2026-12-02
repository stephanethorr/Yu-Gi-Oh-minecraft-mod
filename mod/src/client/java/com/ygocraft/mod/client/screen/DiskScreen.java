package com.ygocraft.mod.client.screen;

import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.client.duel.DuelLayout.Rect;
import com.ygocraft.mod.client.network.YgoClientNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Duel Disk : joueurs à portée qui ont un Duel Disk. 1v1 : on en choisit un (défi habituel) ; 2v2 : on en choisit 3,
 * qui reçoivent une invitation dans le salon (équipes et « Prêt », docs/TAG_DUEL.md).
 *
 * <p>Mise en page en flux, recalculée à chaque taille d'interface : titre, 1 vs 1 / 2 vs 2, consigne (sur plusieurs
 * lignes si besoin), liste des joueurs (défilante à la molette si elle ne tient pas), puis Défier / Annuler. Rien ne
 * se chevauche ({@link #testLayoutProblems()}).</p>
 */
public final class DiskScreen extends Screen {
    static final int WANTED_W = 280, ROW = 22, BTN_H = 20;

    private final Message.DiskPlayers players;
    private final Set<String> chosen = new LinkedHashSet<>();
    private boolean tag;
    private int listScroll;                                   // première ligne affichée de la liste
    private final List<DiskFrame.Box> boxes = new ArrayList<>();
    private Rect frame = new Rect(0, 0, 0, 0), listRect = new Rect(0, 0, 0, 0), hintRect = new Rect(0, 0, 0, 0);
    private int visibleRows;

    public DiskScreen(Message.DiskPlayers players) {
        super(Component.translatable("ygocraft.disk.screen_title"));
        this.players = players;
    }

    public Message.DiskPlayers players() { return players; }

    private int needed() { return tag ? 3 : 1; }

    private Component hint() {
        return Component.translatable(tag ? "ygocraft.disk.choose_three" : "ygocraft.disk.choose_one", players.range());
    }

    /** Calcule le cadre et la zone de la liste pour la taille d'écran actuelle. */
    private void layout() {
        int w = DiskFrame.width(width, WANTED_W);
        int inner = w - 2 * DiskFrame.PAD;
        int hintH = DiskFrame.wrappedHeight(font, hint(), inner);
        int n = players.players().size();
        int fixed = DiskFrame.TITLE_H + 6 + BTN_H + 8 + hintH + 6 + 8 + BTN_H + DiskFrame.PAD;   // tout sauf la liste
        int maxRows = Math.max(1, (height - 16 - fixed) / ROW);
        visibleRows = Math.max(1, Math.min(n, maxRows));
        int h = fixed + visibleRows * ROW;
        frame = new Rect((width - w) / 2, Math.max(8, (height - h) / 2), w, h);
        int y = frame.y() + DiskFrame.TITLE_H + 6 + BTN_H + 8;
        hintRect = new Rect(frame.x() + DiskFrame.PAD, y, inner, hintH);
        listRect = new Rect(frame.x() + DiskFrame.PAD, y + hintH + 6, inner, visibleRows * ROW);
        listScroll = Math.clamp(listScroll, 0, Math.max(0, n - visibleRows));
    }

    private Button add(String name, int x, int y, int w, Component label, Runnable press, boolean active) {
        Button b = Button.builder(label, btn -> press.run()).bounds(x, y, w, BTN_H).build();
        b.active = active;
        addRenderableWidget(b);
        boxes.add(new DiskFrame.Box(name, new Rect(x, y, w, BTN_H), label));
        return b;
    }

    @Override
    protected void init() {
        boxes.clear();
        layout();
        int x = frame.x() + DiskFrame.PAD, inner = frame.w() - 2 * DiskFrame.PAD, half = (inner - 8) / 2;
        int y = frame.y() + DiskFrame.TITLE_H + 6;
        add("mode_1v1", x, y, half, Component.translatable("ygocraft.lobby.mode_1v1"), () -> setTag(false), tag);
        add("mode_2v2", x + inner - half, y, half, Component.translatable("ygocraft.lobby.mode_2v2"), () -> setTag(true), !tag);
        boxes.add(new DiskFrame.Box("consigne", hintRect));
        List<Message.DiskPlayer> list = players.players();
        if (list.isEmpty()) boxes.add(new DiskFrame.Box("personne", listRect));
        int rowW = inner - (list.size() > visibleRows ? 8 : 0);           // place pour la barre de défilement
        for (int i = 0; i < visibleRows && listScroll + i < list.size(); i++) {
            Message.DiskPlayer p = list.get(listScroll + i);
            boolean on = chosen.contains(p.playerUuid());
            Component label = Component.translatable(on ? "ygocraft.disk.chosen" : "ygocraft.disk.not_chosen",
                    font.plainSubstrByWidth(p.name(), rowW - 24));
            add("joueur:" + p.name(), x, listRect.y() + i * ROW, rowW, label, () -> toggle(p.playerUuid()), true);
        }
        int by = listRect.y() + listRect.h() + 8;
        add("inviter", x, by, half, Component.translatable(tag ? "ygocraft.disk.invite_three" : "ygocraft.disk.challenge_one"),
                this::invite, chosen.size() == needed());
        add("annuler", x + inner - half, by, half, Component.translatable("gui.cancel"), this::onClose, true);
    }

    private void setTag(boolean t) {
        tag = t;
        chosen.clear();
        rebuildWidgets();
    }

    /** Sélectionne / désélectionne un joueur (aussi utilisé par les tests). */
    public void toggle(String uuid) {
        if (!chosen.remove(uuid)) {
            if (!tag) chosen.clear();                                // 1v1 : un seul adversaire
            if (chosen.size() < needed()) chosen.add(uuid);
        }
        rebuildWidgets();
    }

    /** Pour les tests : choisir le mode. */
    public void testSetTag(boolean t) { setTag(t); }

    /** Envoie l'invitation (aussi utilisé par les tests). */
    public void invite() {
        if (chosen.size() != needed()) return;
        YgoClientNetworking.send(new Message.DiskInvite(tag, new ArrayList<>(chosen)));
        onClose();
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int max = Math.max(0, players.players().size() - visibleRows);
        if (max > 0) {
            int next = Math.clamp(listScroll - (int) Math.signum(scrollY), 0, max);
            if (next != listScroll) { listScroll = next; rebuildWidgets(); }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** Tests client : fait défiler la liste jusqu'à la ligne {@code row}. */
    public void testScrollTo(int row) { listScroll = row; rebuildWidgets(); }

    /** Tests client : défauts de mise en page (chevauchements, débordements). */
    public List<String> testLayoutProblems() { return DiskFrame.problems(font, width, height, frame, boxes); }

    /** Tests client : nombre de joueurs affichés sans défiler. */
    public int testVisibleRows() { return visibleRows; }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        DiskFrame.draw(g, font, frame, Component.translatable("ygocraft.disk.screen_title"));
        DiskFrame.centeredWrapped(g, font, hint(), frame.x() + frame.w() / 2, hintRect.y(), hintRect.w(), DiskFrame.DIM);
        // cadre de la liste des joueurs
        g.fill(listRect.x() - 2, listRect.y() - 2, listRect.x() + listRect.w() + 2, listRect.y() + listRect.h(), 0x60000000);
        if (players.players().isEmpty())
            DiskFrame.centeredWrapped(g, font, Component.translatable("ygocraft.disk.nobody", players.range()),
                    frame.x() + frame.w() / 2, listRect.y() + Math.max(2, (ROW - DiskFrame.wrappedHeight(font,
                            Component.translatable("ygocraft.disk.nobody", players.range()), listRect.w() - 8)) / 2),
                    listRect.w() - 8, DiskFrame.DIM);
        int n = players.players().size();
        if (n > visibleRows) {                                     // barre de défilement
            int bx = listRect.x() + listRect.w() - 5, th = Math.max(8, listRect.h() * visibleRows / n);
            int ty = listRect.y() + (listRect.h() - th) * listScroll / Math.max(1, n - visibleRows);
            g.fill(bx, listRect.y(), bx + 4, listRect.y() + listRect.h(), 0xFF1B1430);
            g.fill(bx, ty, bx + 4, ty + th, DiskFrame.GOLD_DARK);
        }
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }
}
