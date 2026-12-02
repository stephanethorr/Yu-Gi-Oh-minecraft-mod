package com.ygocraft.mod.client.screen;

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
    static final int PANEL = 0xF0141A28, BORDER = 0xFF6A4FA0, GOLD = 0xFFFFC83D, DIM = 0xFFA0A8B8, READY = 0xFF7CFC7C, TEAM_A = 0xFF6FB7FF,
            TEAM_B = 0xFFFF8A80;
    static final int W = 300, H = 190;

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

    @Override
    protected void init() {
        int x = (width - W) / 2, y = (height - H) / 2;
        Message.LobbyMember me = me();
        Button one = Button.builder(Component.translatable("ygocraft.lobby.mode_1v1"), b -> act(Message.LobbyOp.MODE, 0))
                .bounds(x + 40, y + 24, 105, 20).build();
        Button two = Button.builder(Component.translatable("ygocraft.lobby.mode_2v2"), b -> act(Message.LobbyOp.MODE, 1))
                .bounds(x + W - 145, y + 24, 105, 20).build();
        one.active = state.tag();
        two.active = !state.tag();
        addRenderableWidget(one);
        addRenderableWidget(two);
        if (state.tag()) {
            for (int team = 0; team < 2; team++) {
                int t = team;
                Button join = Button.builder(Component.translatable("ygocraft.lobby.join_team", team + 1), b -> act(Message.LobbyOp.TEAM, t))
                        .bounds(x + 20 + team * 140, y + 126, 120, 20).build();
                join.active = me != null && me.team() != team;
                addRenderableWidget(join);
            }
        }
        boolean ready = me != null && me.ready();
        Button readyButton = Button.builder(Component.translatable(ready ? "ygocraft.lobby.not_ready" : "ygocraft.lobby.ready"),
                b -> act(Message.LobbyOp.READY, ready ? 0 : 1)).bounds(x + 40, y + H - 30, 105, 20).build();
        readyButton.active = me != null && me.team() >= 0;
        addRenderableWidget(readyButton);
        addRenderableWidget(Button.builder(Component.translatable("ygocraft.lobby.leave"), b -> onClose())
                .bounds(x + W - 145, y + H - 30, 105, 20).build());
    }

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
        int x = (width - W) / 2, y = (height - H) / 2;
        g.fill(x, y, x + W, y + H, PANEL);
        g.outline(x, y, W, H, BORDER);
        g.centeredText(font, Component.translatable(state.tag() ? "ygocraft.lobby.title_2v2" : "ygocraft.lobby.title_1v1"),
                width / 2, y + 8, GOLD);
        List<Message.LobbyMember> members = state.members();
        if (state.tag()) {
            for (int team = 0; team < 2; team++) {
                int cx = x + 80 + team * 140;
                g.centeredText(font, Component.translatable("ygocraft.lobby.team", team + 1), cx, y + 54, team == 0 ? TEAM_A : TEAM_B);
                int row = 0;
                for (Message.LobbyMember m : members) if (m.team() == team) drawMember(g, m, cx, y + 68 + 12 * row++);
            }
            int row = 0;
            for (Message.LobbyMember m : members)
                if (m.team() < 0) g.centeredText(font, Component.translatable("ygocraft.lobby.no_team", m.name()), width / 2, y + 100 + 12 * row++, DIM);
        } else {
            int row = 0;
            for (Message.LobbyMember m : members) drawMember(g, m, width / 2, y + 60 + 14 * row++);
        }
        int places = state.tag() ? 4 : 2;
        g.centeredText(font, Component.translatable("ygocraft.lobby.places", members.size(), places), width / 2, y + H - 46, DIM);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    private void drawMember(GuiGraphicsExtractor g, Message.LobbyMember m, int cx, int yy) {
        boolean you = me() == m;
        Component label = Component.translatable(m.ready() ? "ygocraft.lobby.member_ready" : "ygocraft.lobby.member_waiting",
                you ? Component.translatable("ygocraft.lobby.you", m.name()) : Component.literal(m.name()));
        g.centeredText(font, label, cx, yy, m.ready() ? READY : 0xFFFFFFFF);
    }
}
