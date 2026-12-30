package com.ygocraft.mod.client.replay;

import com.ygocraft.core.duel.DuelSession;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.replay.FavoriteReplay;
import com.ygocraft.core.replay.ReplayOp;
import com.ygocraft.core.replay.ReplayViews;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.mod.client.network.YgoClientNetworking;
import com.ygocraft.mod.client.screen.DuelScreen;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

/**
 * La relecture en cours, entièrement chez le client : reçue du serveur (derniers duels) ou lue sur le disque (favoris),
 * puis montrée image par image sur l'écran de duel. Thread client uniquement.
 */
public final class ReplayPlayback {
    private ReplayPlayback() {}

    private static FavoriteReplay replay;
    private static List<Integer> turns = List.of();
    private static int index;
    private static boolean kept;
    private static boolean showMine = true, showTheirs = true;           // gardé d'une relecture à l'autre
    private static Message.DuelOpened receiving;
    private static final List<Message.DuelSnapshot> received = new ArrayList<>();

    /** @return true si ce message fait partie d'un envoi de replay (il n'est alors pas appliqué au duel affiché). */
    public static boolean receive(Message.S2C msg) {
        switch (msg) {
            case Message.DuelOpened o -> {
                receiving = o.seat() <= -2 ? o : null;
                received.clear();
                if (receiving == null) replay = null;                  // un vrai duel remplace la relecture
                return receiving != null;
            }
            case Message.DuelSnapshot s when receiving != null && s.duelId().equals(receiving.duelId()) -> {
                received.add(s);
                return true;
            }
            case Message.DuelPrompt p when receiving != null && p.duelId().equals(receiving.duelId()) -> {   // fin de l'envoi
                if (!received.isEmpty()) start(new FavoriteReplay(Long.parseLong(p.trigger()), receiving, received));
                receiving = null;
                received.clear();
                return true;
            }
            default -> { return false; }
        }
    }

    public static void start(FavoriteReplay r) {
        if (com.ygocraft.mod.client.screen.DuelAwayHud.duelActive() && !YgoClientNetworking.DUEL.isReplay()) return;
        replay = r;
        turns = r.frames().stream().map(f -> f.view().turnNumber()).toList();
        index = 0;
        kept = false;
        ReplayFiles.exists(r.savedAt(), found -> { if (replay == r) kept = found; });
        show(true, false);
        var mc = Minecraft.getInstance();
        if (!(mc.gui.screen() instanceof DuelScreen)) mc.gui.setScreen(new DuelScreen());
    }

    public static void control(int op) {
        if (replay == null) return;
        goTo(ReplayOp.target(op, index, turns));
    }

    public static void seek(int target) {
        if (replay != null) goTo(Math.clamp(target, 0, turns.size() - 1));
    }

    public static boolean showMine() { return showMine; }

    public static boolean showTheirs() { return showTheirs; }

    public static void toggleMine() {
        showMine = !showMine;
        if (replay != null) show(false, false);
    }

    public static void toggleTheirs() {
        showTheirs = !showTheirs;
        if (replay != null) show(false, false);
    }

    private static void goTo(int target) {
        if (target == index) return;
        boolean forward = target == index + 1;
        index = target;
        show(!forward, forward);                                       // saut ou retour : l'écran repart de zéro
    }

    private static void show(boolean reopen, boolean animate) {
        var duel = YgoClientNetworking.DUEL;
        var frame = replay.frames().get(index);
        String id = replay.opened().duelId();
        if (reopen) duel.apply(replay.opened());
        DuelView view = ReplayViews.hide(frame.view(), -2 - replay.opened().seat(), showMine, showTheirs);
        duel.apply(new Message.DuelSnapshot(id, index, view, animate ? frame.events() : List.of()));
        duel.apply(new Message.DuelPrompt(id, index, Message.PromptKind.WAIT, -1,
                (index + 1) + "/" + replay.frames().size(), false, List.of(), 0));
    }

    public static boolean kept() { return kept; }

    /** Favori : écrit sur le disque de ce PC (ou retiré s'il y est déjà). */
    public static void toggleKept() {
        var r = replay;
        if (r == null) return;
        if (kept) ReplayFiles.delete(r.savedAt(), ok -> { if (replay == r && ok) kept = false; });
        else ReplayFiles.save(r, ok -> { if (replay == r && ok) kept = true; });
    }

    public static void stop() {
        if (replay == null) return;
        var duel = YgoClientNetworking.DUEL;
        if (duel.isReplay()) duel.apply(new Message.DuelClosed(duel.duelId(), -1, "ygocraft.duel.end." + DuelSession.REASON_CANCELLED));
        replay = null;
    }
}
