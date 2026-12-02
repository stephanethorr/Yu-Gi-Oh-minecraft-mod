package com.ygocraft.mod.client.screen;

import com.ygocraft.core.protocol.Message;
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
 */
public final class DiskScreen extends Screen {
    static final int W = 260, ROW = 22, MAX_ROWS = 6;

    private final Message.DiskPlayers players;
    private final Set<String> chosen = new LinkedHashSet<>();
    private boolean tag;

    public DiskScreen(Message.DiskPlayers players) {
        super(Component.translatable("ygocraft.disk.screen_title"));
        this.players = players;
    }

    public Message.DiskPlayers players() { return players; }

    private int needed() { return tag ? 3 : 1; }

    private int height0() { return 92 + ROW * Math.max(1, Math.min(MAX_ROWS, players.players().size())); }

    @Override
    protected void init() {
        int x = (width - W) / 2, y = (height - height0()) / 2;
        Button one = Button.builder(Component.translatable("ygocraft.lobby.mode_1v1"), b -> setTag(false)).bounds(x + 20, y + 24, 105, 20).build();
        Button two = Button.builder(Component.translatable("ygocraft.lobby.mode_2v2"), b -> setTag(true)).bounds(x + W - 125, y + 24, 105, 20).build();
        one.active = tag;
        two.active = !tag;
        addRenderableWidget(one);
        addRenderableWidget(two);
        List<Message.DiskPlayer> list = players.players();
        for (int i = 0; i < Math.min(MAX_ROWS, list.size()); i++) {
            Message.DiskPlayer p = list.get(i);
            boolean on = chosen.contains(p.playerUuid());
            addRenderableWidget(Button.builder(Component.translatable(on ? "ygocraft.disk.chosen" : "ygocraft.disk.not_chosen", p.name()),
                    b -> toggle(p.playerUuid())).bounds(x + 30, y + 52 + i * ROW, W - 60, 20).build());
        }
        Button invite = Button.builder(Component.translatable(tag ? "ygocraft.disk.invite_three" : "ygocraft.disk.challenge_one"),
                b -> invite()).bounds(x + 20, y + height0() - 30, 105, 20).build();
        invite.active = chosen.size() == needed();
        addRenderableWidget(invite);
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose()).bounds(x + W - 125, y + height0() - 30, 105, 20).build());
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
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int h = height0(), x = (width - W) / 2, y = (height - h) / 2;
        g.fill(x, y, x + W, y + h, LobbyScreen.PANEL);
        g.outline(x, y, W, h, LobbyScreen.BORDER);
        g.centeredText(font, Component.translatable("ygocraft.disk.screen_title"), width / 2, y + 8, LobbyScreen.GOLD);
        if (players.players().isEmpty())
            g.centeredText(font, Component.translatable("ygocraft.disk.nobody", players.range()), width / 2, y + 58, LobbyScreen.DIM);
        g.centeredText(font, Component.translatable(tag ? "ygocraft.disk.choose_three" : "ygocraft.disk.choose_one", players.range()),
                width / 2, y + h - 44, LobbyScreen.DIM);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }
}
