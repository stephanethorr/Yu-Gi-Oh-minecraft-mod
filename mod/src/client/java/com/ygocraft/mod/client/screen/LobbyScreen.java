package com.ygocraft.mod.client.screen;

import com.ygocraft.mod.client.api.Theme;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.client.network.YgoClientNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Salon d'attente d'un duel (Table de duel, Duel Disk) : 1v1 ou 2v2, choix d'équipe, « Prêt ». Tout l'état vient du
 * serveur ({@link Message.LobbyState}) ; l'écran n'envoie que des intentions ({@link Message.LobbyAction}).
 */
public final class LobbyScreen extends Screen {
    static final int DIM = Theme.DIM, READY = Theme.GREEN, TEAM_A = 0xFF8FB4FF, TEAM_B = 0xFFFF9A80;
    static final int W = 300;

    private Message.LobbyState state;
    private boolean closedByServer;

    public LobbyScreen(Message.LobbyState state) {
        super(Component.translatable("ygocraft.lobby.title"));
        this.state = state;
    }

    public Message.LobbyState state() { return state; }

    /** Nouvel état envoyé par le serveur. */
    public void update(Message.LobbyState s) {
        this.state = s;
        rebuildWidgets();
    }

    /** Le serveur a fermé le salon pour ce joueur (duel lancé, trop loin…) : l'écran se ferme sans rien renvoyer. */
    public void closedByServer() {
        closedByServer = true;
        if (minecraft != null && minecraft.gui.screen() == this) minecraft.gui.setScreen(null);
    }

    private Message.LobbyMember me() { return state.you() >= 0 && state.you() < state.members().size() ? state.members().get(state.you()) : null; }

    private final List<DiskFrame.Box> boxes = new java.util.ArrayList<>();
    private com.ygocraft.mod.client.duel.DuelLayout.Rect frame = new com.ygocraft.mod.client.duel.DuelLayout.Rect(0, 0, 0, 0);
    private int membersY, placesY, freeY;                       // positions calculées par layout()
    private static final int BTN_H = 20, LINE = 12;

    /** Membres sans équipe (2v2). */
    private List<Message.LobbyMember> teamless() {
        return state.members().stream().filter(m -> m.team() < 0).toList();
    }

    /**
     * Mise en page en flux : titre, 1 vs 1 / 2 vs 2, membres (2v2 : deux colonnes d'équipe + joueurs sans équipe),
     * boutons « Rejoindre l'équipe », nombre de joueurs, puis Prêt / Quitter. Tout est calculé à partir du contenu.
     */
    private void layout() {
        int w = DiskFrame.width(width, W);
        int y = DiskFrame.TITLE_H + 6 + BTN_H + 8;
        membersY = y;
        if (state.tag()) {
            y += LINE + 2 * LINE + 4;                                // en-têtes d'équipe + 2 membres par équipe
            freeY = y;
            y += teamless().size() * LINE + (teamless().isEmpty() ? 0 : 4);
            y += BTN_H + 8;                                         // Rejoindre l'équipe 1 / 2
        } else {
            y += Math.max(2, state.members().size()) * 14 + 4;
        }
        placesY = y;
        y += LINE + 4 + BTN_H + DiskFrame.PAD;
        frame = new com.ygocraft.mod.client.duel.DuelLayout.Rect((width - w) / 2, Math.max(8, (height - y) / 2), w, y);
    }

    private void add(String name, int x, int y, int w, Component label, Runnable press, boolean active, Theme.Style style) {
        Button b = Theme.widget(font, label, press, x, y, w, BTN_H, style);
        b.active = active;
        addRenderableWidget(b);
        boxes.add(new DiskFrame.Box(name, new com.ygocraft.mod.client.duel.DuelLayout.Rect(x, y, w, BTN_H), label));
    }

    @Override
    protected void init() {
        boxes.clear();
        layout();
        int x = frame.x() + DiskFrame.PAD, inner = frame.w() - 2 * DiskFrame.PAD, half = (inner - 8) / 2, top = frame.y();
        Message.LobbyMember me = me();
        add("mode_1v1", x, top + DiskFrame.TITLE_H + 6, half, Component.translatable("ygocraft.lobby.mode_1v1"),
                () -> act(Message.LobbyOp.MODE, 0), state.tag(), state.tag() ? Theme.Style.STD : Theme.Style.ON);
        add("mode_2v2", x + inner - half, top + DiskFrame.TITLE_H + 6, half, Component.translatable("ygocraft.lobby.mode_2v2"),
                () -> act(Message.LobbyOp.MODE, 1), !state.tag(), state.tag() ? Theme.Style.ON : Theme.Style.STD);
        if (state.tag()) {
            boxes.add(new DiskFrame.Box("equipes", new com.ygocraft.mod.client.duel.DuelLayout.Rect(x, top + membersY, inner, 3 * LINE)));
            if (!teamless().isEmpty())
                boxes.add(new DiskFrame.Box("sans_equipe", new com.ygocraft.mod.client.duel.DuelLayout.Rect(x, top + freeY, inner, teamless().size() * LINE)));
            int jy = top + placesY - BTN_H - 8;
            for (int team = 0; team < 2; team++) {
                int t = team;
                add("rejoindre_" + (team + 1), team == 0 ? x : x + inner - half, jy, half,
                        Component.translatable("ygocraft.lobby.join_team", team + 1), () -> act(Message.LobbyOp.TEAM, t),
                        me != null && me.team() != team, me != null && me.team() == team ? Theme.Style.ON : Theme.Style.STD);
            }
        } else {
            boxes.add(new DiskFrame.Box("membres", new com.ygocraft.mod.client.duel.DuelLayout.Rect(x, top + membersY, inner,
                    Math.max(2, state.members().size()) * 14)));
        }
        boxes.add(new DiskFrame.Box("places", new com.ygocraft.mod.client.duel.DuelLayout.Rect(x, top + placesY, inner, LINE - 3)));
        boolean ready = me != null && me.ready();
        int by = top + placesY + LINE + 4;
        add("pret", x, by, half, Component.translatable(ready ? "ygocraft.lobby.not_ready" : "ygocraft.lobby.ready"),
                () -> act(Message.LobbyOp.READY, ready ? 0 : 1), me != null && me.team() >= 0,
                ready ? Theme.Style.STD : Theme.Style.MAIN);
        add("quitter", x + inner - half, by, half, Component.translatable("ygocraft.lobby.leave"), this::onClose, true, Theme.Style.DANGER);
    }

    /** Tests client : défauts de mise en page (chevauchements, débordements). */
    public List<String> testLayoutProblems() { return DiskFrame.problems(font, width, height, frame, boxes); }

    private void act(Message.LobbyOp op, int value) { YgoClientNetworking.send(new Message.LobbyAction(op, value)); }

    /** Pour les tests : comme un clic sur le bouton correspondant. */
    public void testAct(Message.LobbyOp op, int value) { act(op, value); }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void onClose() {
        if (!closedByServer) act(Message.LobbyOp.LEAVE, 0);       // Échap / Quitter : on quitte le salon
        closedByServer = true;
        if (minecraft != null) minecraft.gui.setScreen(null);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        DiskFrame.draw(g, font, frame, Component.translatable(state.tag() ? "ygocraft.lobby.title_2v2" : "ygocraft.lobby.title_1v1"));
        int x = frame.x(), top = frame.y(), cx = x + frame.w() / 2;
        List<Message.LobbyMember> members = state.members();
        if (state.tag()) {
            int colW = (frame.w() - 2 * DiskFrame.PAD) / 2;
            for (int team = 0; team < 2; team++) {
                int tx = x + DiskFrame.PAD + team * colW + colW / 2;
                Theme.inset(g, new com.ygocraft.mod.client.duel.DuelLayout.Rect(tx - colW / 2 + (team == 0 ? 0 : 2), top + membersY - 3, colW - 2, 3 * LINE + 3));
                g.centeredText(font, Component.translatable("ygocraft.lobby.team", team + 1), tx, top + membersY, team == 0 ? TEAM_A : TEAM_B);
                int row = 0;
                for (Message.LobbyMember m : members) if (m.team() == team && row < 2) drawMember(g, m, tx, top + membersY + LINE * ++row, colW - 6);
            }
            int row = 0;
            for (Message.LobbyMember m : teamless())
                g.centeredText(font, Component.literal(font.plainSubstrByWidth(Component.translatable("ygocraft.lobby.no_team", m.name()).getString(),
                        frame.w() - 2 * DiskFrame.PAD)), cx, top + freeY + LINE * row++, DIM);
        } else {
            Theme.inset(g, new com.ygocraft.mod.client.duel.DuelLayout.Rect(x + DiskFrame.PAD, top + membersY - 4, frame.w() - 2 * DiskFrame.PAD, Math.max(2, members.size()) * 14 + 3));
            int row = 0;
            for (Message.LobbyMember m : members) drawMember(g, m, cx, top + membersY + 14 * row++, frame.w() - 2 * DiskFrame.PAD);
        }
        int places = state.tag() ? 4 : 2;
        g.centeredText(font, Component.translatable("ygocraft.lobby.places", members.size(), places), cx, top + placesY, DIM);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    private void drawMember(GuiGraphicsExtractor g, Message.LobbyMember m, int cx, int yy, int maxW) {
        boolean you = me() == m;
        Component label = Component.translatable(m.ready() ? "ygocraft.lobby.member_ready" : "ygocraft.lobby.member_waiting",
                you ? Component.translatable("ygocraft.lobby.you", m.name()) : Component.literal(m.name()));
        g.centeredText(font, Component.literal(font.plainSubstrByWidth(label.getString(), maxW)), cx, yy, m.ready() ? READY : Theme.TEXT);
    }
}
