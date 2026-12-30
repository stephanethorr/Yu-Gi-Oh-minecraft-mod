package com.ygocraft.mod.client.replay;

import com.ygocraft.core.protocol.Message.DuelActionMsg;
import com.ygocraft.core.protocol.Message.DuelPrompt;
import com.ygocraft.core.replay.ReplayOp;
import com.ygocraft.engine.action.Action;
import com.ygocraft.mod.client.api.Theme;
import com.ygocraft.mod.client.duel.DuelLayout;
import com.ygocraft.mod.client.network.YgoClientNetworking;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Commandes de relecture, à la place de la barre d'action de l'écran de duel. La position arrive dans l'invite du
 * serveur ({@code trigger} = « image/total »). La lecture automatique est cadencée ici : le serveur ne fait rien seul.
 */
public final class ReplayControls {
    private static final long STEP_MS = 900;
    private boolean playing;
    private long nextAt;

    public interface Buttons {
        void add(DuelLayout.Rect rect, Component label, Runnable press);
    }

    /** La liste arrive dans le chat : on l'ouvre pour que les liens [Revoir] soient cliquables. */
    public static void openList() {
        var mc = net.minecraft.client.Minecraft.getInstance();
        mc.player.connection.sendCommand("ygo replay");
        mc.gui.setScreen(new net.minecraft.client.gui.screens.ChatScreen("", false));
    }

    public void draw(GuiGraphicsExtractor g, Font font, DuelLayout.Rect box, DuelPrompt prompt, boolean glass, Buttons out) {
        Theme.panel(g, box, true, glass);
        int y = Theme.header(g, font, box, Component.translatable("ygocraft.replay.title"));
        if (prompt == null || prompt.trigger() == null) return;
        String[] at = prompt.trigger().split("/");
        boolean end = at[0].equals(at[1]);
        if (end) playing = false;
        g.text(font, Component.translatable("ygocraft.replay.position", at[0], at[1]), box.x() + 7, y, Theme.TEXT, false);
        long now = System.currentTimeMillis();
        if (playing && now >= nextAt) {
            nextAt = now + STEP_MS;
            send(ReplayOp.NEXT);
        }
        int w = (box.w() - 8) / 2, row = box.y() + box.h() - 3 * 17 - 3, x = box.x() + 3;
        button(out, x, row, w, "previous", () -> { playing = false; send(ReplayOp.PREVIOUS); });
        button(out, x + w + 2, row, w, "next", () -> { playing = false; send(ReplayOp.NEXT); });
        button(out, x, row + 17, w, playing ? "pause" : "play", () -> { playing = !playing && !end; nextAt = 0; });
        button(out, x + w + 2, row + 17, w, "next_turn", () -> send(ReplayOp.NEXT_TURN));
        button(out, x, row + 34, w, "start", () -> { playing = false; send(ReplayOp.START); });
        button(out, x + w + 2, row + 34, w, "quit", () -> {
            playing = false;
            YgoClientNetworking.send(new DuelActionMsg(YgoClientNetworking.DUEL.duelId(), 0, new Action.Surrender()));
        });
    }

    private static void button(Buttons out, int x, int y, int w, String key, Runnable press) {
        out.add(new DuelLayout.Rect(x, y, w, 16), Component.translatable("ygocraft.replay." + key), press);
    }

    private static void send(int op) {
        var duel = YgoClientNetworking.DUEL;
        YgoClientNetworking.send(new DuelActionMsg(duel.duelId(), duel.seq(), new Action.Select(List.of(op))));
    }
}
