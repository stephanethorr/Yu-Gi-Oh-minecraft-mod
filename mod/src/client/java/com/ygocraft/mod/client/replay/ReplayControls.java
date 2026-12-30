package com.ygocraft.mod.client.replay;

import com.ygocraft.core.protocol.Message.DuelPrompt;
import com.ygocraft.core.replay.ReplayOp;
import com.ygocraft.mod.client.api.Theme;
import com.ygocraft.mod.client.duel.DuelLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Commandes de relecture, à la place des boutons d'action de l'écran de duel : navigation à droite (avec une barre où
 * cliquer pour aller n'importe où), mains montrées ou cachées à gauche. La position arrive dans l'invite
 * ({@code trigger} = « image/total »).
 */
public final class ReplayControls {
    private static final long STEP_MS = 900;
    private boolean playing;
    private long nextAt;
    private DuelLayout.Rect bar = new DuelLayout.Rect(0, 0, 0, 0);
    private int total;

    public interface Buttons {
        void add(DuelLayout.Rect rect, Component label, Runnable press);
    }

    public void draw(GuiGraphicsExtractor g, Font font, DuelLayout layout, DuelPrompt prompt, boolean glass, Buttons out) {
        DuelLayout.Rect box = layout.promptBox, side = layout.actionArea;
        Theme.panel(g, box, true, glass);
        int y = Theme.header(g, font, box, Component.translatable("ygocraft.replay.title"));
        if (prompt == null || prompt.trigger() == null) return;
        String[] at = prompt.trigger().split("/");
        int index = Integer.parseInt(at[0]);
        total = Integer.parseInt(at[1]);
        boolean end = index == total;
        if (end) playing = false;
        g.text(font, Component.translatable("ygocraft.replay.position", at[0], at[1]), box.x() + 7, y, Theme.TEXT, false);
        bar = new DuelLayout.Rect(box.x() + 7, y + 10, box.w() - 14, 6);
        g.fill(bar.x(), bar.y(), bar.x() + bar.w(), bar.y() + bar.h(), 0xFF120D0A);
        g.fill(bar.x(), bar.y(), bar.x() + (total <= 1 ? bar.w() : bar.w() * (index - 1) / (total - 1)), bar.y() + bar.h(), Theme.GOLD);
        long now = System.currentTimeMillis();
        if (playing && now >= nextAt) {
            nextAt = now + STEP_MS;
            ReplayPlayback.control(ReplayOp.NEXT);
        }
        int rowH = Math.clamp((box.y() + box.h() - 3 - (bar.y() + bar.h() + 2)) / 4, 11, 17);
        int w = (box.w() - 8) / 2, row = box.y() + box.h() - 3 - 4 * rowH, x = box.x() + 3, x2 = x + w + 2, h = rowH - 1;
        button(out, x, row, w, h, "previous", () -> step(ReplayOp.PREVIOUS));
        button(out, x2, row, w, h, "next", () -> step(ReplayOp.NEXT));
        button(out, x, row + rowH, w, h, "back_many", () -> step(ReplayOp.BACK_MANY));
        button(out, x2, row + rowH, w, h, "forward_many", () -> step(ReplayOp.FORWARD_MANY));
        button(out, x, row + 2 * rowH, w, h, playing ? "pause" : "play", () -> { playing = !playing && !end; nextAt = 0; });
        button(out, x2, row + 2 * rowH, w, h, "next_turn", () -> step(ReplayOp.NEXT_TURN));
        button(out, x, row + 3 * rowH, w, h, "start", () -> step(ReplayOp.START));
        button(out, x2, row + 3 * rowH, w, h, "quit", () -> {
            playing = false;
            ReplayPlayback.stop();
            Minecraft.getInstance().gui.setScreen(null);
        });
        // favori : à la place du bouton d'abandon, absent en relecture
        int screen = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        button(out, screen - 90, 4, 86, 14, ReplayPlayback.kept() ? "kept" : "keep", ReplayPlayback::toggleKept);
        var view = com.ygocraft.mod.client.network.YgoClientNetworking.DUEL.view();
        int bottom = side.y() + side.h() - (view != null && view.isTag() ? 18 : 0);     // 2v2 : « main du partenaire » dessous
        button(out, side.x(), bottom - 34, side.w(), 16, ReplayPlayback.showMine() ? "my_hand_on" : "my_hand_off",
                ReplayPlayback::toggleMine);
        button(out, side.x(), bottom - 17, side.w(), 16, ReplayPlayback.showTheirs() ? "opp_hand_on" : "opp_hand_off",
                ReplayPlayback::toggleTheirs);
    }

    /** Clic sur la barre de progression : on va directement à cet endroit. */
    public boolean click(double x, double y) {
        if (x < bar.x() || x > bar.x() + bar.w() || y < bar.y() - 2 || y > bar.y() + bar.h() + 2) return false;
        playing = false;
        ReplayPlayback.seek((int) Math.round((x - bar.x()) / bar.w() * (total - 1)));
        return true;
    }

    private void step(int op) {
        playing = false;
        ReplayPlayback.control(op);
    }

    private static void button(Buttons out, int x, int y, int w, int h, String key, Runnable press) {
        out.add(new DuelLayout.Rect(x, y, w, h), Component.translatable("ygocraft.replay." + key), press);
    }
}
