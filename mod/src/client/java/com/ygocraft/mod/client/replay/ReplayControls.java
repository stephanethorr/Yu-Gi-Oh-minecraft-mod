package com.ygocraft.mod.client.replay;

import com.ygocraft.core.protocol.Message.DuelPrompt;
import com.ygocraft.core.replay.ReplayOp;
import com.ygocraft.mod.client.api.Theme;
import com.ygocraft.mod.client.duel.DuelLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;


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
            ReplayPlayback.control(ReplayOp.NEXT);
        }
        int w = (box.w() - 8) / 2, row = box.y() + box.h() - 3 * 17 - 3, x = box.x() + 3;
        button(out, x, row, w, "previous", () -> { playing = false; ReplayPlayback.control(ReplayOp.PREVIOUS); });
        button(out, x + w + 2, row, w, "next", () -> { playing = false; ReplayPlayback.control(ReplayOp.NEXT); });
        button(out, x, row + 17, w, playing ? "pause" : "play", () -> { playing = !playing && !end; nextAt = 0; });
        button(out, x + w + 2, row + 17, w, "next_turn", () -> ReplayPlayback.control(ReplayOp.NEXT_TURN));
        button(out, x, row + 34, w, "start", () -> { playing = false; ReplayPlayback.control(ReplayOp.START); });
        button(out, x + w + 2, row + 34, w, "quit", () -> {
            playing = false;
            var mc = net.minecraft.client.Minecraft.getInstance();
            ReplayPlayback.stop();
            mc.gui.setScreen(null);
        });
        // favori : à la place du bouton d'abandon, absent en relecture
        int screen = net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledWidth();
        button(out, screen - 90, 4, 86, ReplayPlayback.kept() ? "kept" : "keep", ReplayPlayback::toggleKept);
    }

    private static void button(Buttons out, int x, int y, int w, String key, Runnable press) {
        out.add(new DuelLayout.Rect(x, y, w, 16), Component.translatable("ygocraft.replay." + key), press);
    }
}
