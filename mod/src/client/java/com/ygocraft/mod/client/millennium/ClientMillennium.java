package com.ygocraft.mod.client.millennium;

import com.ygocraft.core.millennium.Millennium;
import com.ygocraft.core.protocol.Message;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Ce que le client sait des objets du Millénium : sa progression et les objets affichés derrière chaque joueur. */
public final class ClientMillennium {
    private ClientMillennium() {}

    private static volatile long[] stats = new long[Millennium.Stat.values().length];
    private static volatile int claimed, equipped, hidden, charged;
    private static volatile int order = Millennium.DEFAULT_ORDER;
    private static volatile boolean known;
    private static volatile Map<UUID, Integer> shown = Map.of();

    public static void init() {
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> {
            known = false;
            shown = Map.of();
        });
    }

    public static void update(Message.MillenniumState s) {
        long[] a = new long[Millennium.Stat.values().length];
        for (int i = 0; i < a.length && i < s.stats().size(); i++) a[i] = s.stats().get(i);
        stats = a;
        claimed = s.claimed();
        equipped = s.equipped();
        hidden = s.hidden();
        charged = s.charged();
        order = Millennium.checkedOrder(s.order());
        known = true;
    }

    public static void update(Message.MillenniumWearers w) {
        Map<UUID, Integer> m = new HashMap<>();
        for (Message.MillenniumWearer x : w.wearers()) {
            try {
                m.put(UUID.fromString(x.playerUuid()), x.shown() & Millennium.ALL);
            } catch (IllegalArgumentException ignored) {}
        }
        shown = Map.copyOf(m);
    }

    public static boolean known() { return known; }
    public static Millennium.Item itemAt(int slot) { return Millennium.itemAt(order, slot); }
    public static long stat(Millennium.Stat s) { return stats[s.ordinal()]; }
    public static boolean unlocked(Millennium.Item i) { return stat(i.stat) >= i.goal; }
    public static boolean claimed(Millennium.Item i) { return (claimed & i.bit()) != 0; }
    public static boolean equipped(Millennium.Item i) { return (equipped & i.bit()) != 0; }
    public static boolean charged(Millennium.Item i) { return (charged & i.bit()) != 0; }
    public static boolean shownBehind(Millennium.Item i) { return (hidden & i.bit()) == 0; }
    public static boolean claimable(Millennium.Item i) { return unlocked(i) && !claimed(i); }
    public static int claimableCount() {
        int n = 0;
        for (Millennium.Item i : Millennium.Item.values()) if (claimable(i)) n++;
        return n;
    }
    /** Quêtes accomplies (débloquées), dans l'ordre : seules celles-ci sont montrées (les quêtes sont secrètes). */
    public static java.util.List<Millennium.Item> revealed() {
        java.util.List<Millennium.Item> out = new java.util.ArrayList<>();
        for (Millennium.Item i : Millennium.Item.values()) if (unlocked(i)) out.add(i);
        return out;
    }

    public static boolean allActive() { return (equipped & charged & Millennium.ALL) == Millennium.ALL; }

    /** Objets affichés derrière ce joueur (un bit par objet), 0 si aucun. */
    public static int shownFor(UUID player) { return shown.getOrDefault(player, 0); }
}
