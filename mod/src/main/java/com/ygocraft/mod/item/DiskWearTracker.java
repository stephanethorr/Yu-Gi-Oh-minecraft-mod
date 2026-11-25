package com.ygocraft.mod.item;

import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.network.YgoNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Qui porte un Duel Disk ? Un joueur qui en a un dans son inventaire le porte à l'avant-bras gauche (rendu côté client) :
 * chaque seconde, le serveur recalcule la liste (UUID → couleur du premier Duel Disk trouvé) et l'envoie à tous les
 * joueurs si elle a changé ; un joueur qui se connecte reçoit la liste courante.
 */
public final class DiskWearTracker {
    private DiskWearTracker() {}

    /** Couleur du Duel Disk non teint (violet), identique au « default » du modèle. */
    public static final int DEFAULT_RGB = 0x7A5CE0;

    private static Map<String, Integer> last = Map.of();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 != 0) return;
            Map<String, Integer> now = compute(server);
            if (now.equals(last)) return;
            last = now;
            Message.DiskWearers msg = message(now);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) YgoNetworking.send(p, msg);
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                server.execute(() -> YgoNetworking.send(handler.getPlayer(), message(compute(server)))));
    }

    static Map<String, Integer> compute(MinecraftServer server) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator()) continue;
            var inv = p.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (s.getItem() != YgoItems.DUEL_DISK) continue;
                var dyed = s.get(DataComponents.DYED_COLOR);
                out.put(p.getUUID().toString(), dyed == null ? DEFAULT_RGB : dyed.rgb() & 0xFFFFFF);
                break;
            }
        }
        return out;
    }

    private static Message.DiskWearers message(Map<String, Integer> wearers) {
        List<Message.DiskWearer> list = new ArrayList<>();
        wearers.forEach((uuid, rgb) -> list.add(new Message.DiskWearer(uuid, rgb)));
        return new Message.DiskWearers(list);
    }
}
