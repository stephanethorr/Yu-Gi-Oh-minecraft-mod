package com.ygocraft.mod.profile;

import com.mojang.serialization.Codec;
import com.ygocraft.core.booster.BoosterDefinition;
import com.ygocraft.core.booster.SealedBoosters;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.mod.collection.ShopService;
import com.ygocraft.mod.data.CardDataReloader;
import com.ygocraft.mod.item.SealedBoosterItem;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;

/**
 * Remise des boosters dus par un don ({@code grantOnce}). Le profil garde le total dû ; le total déjà remis est rangé
 * sur le joueur, donc écrit par Minecraft dans le MÊME fichier que son inventaire : un arrêt du serveur ne peut ni
 * perdre ni doubler un booster. Ce qui ne tient pas dans l'inventaire reste dû (réessayé toutes les 5 s).
 */
public final class BoosterDelivery {
    private BoosterDelivery() {}

    private static final AttachmentType<Map<String, Integer>> RECEIVED = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath("ygocraft", "boosters_received"),
            b -> b.persistent(Codec.unboundedMap(Codec.STRING, Codec.INT)).copyOnDeath());

    private static MinecraftServer server;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(s -> {
            server = s;
            if (s.getTickCount() % 100 == 0) s.getPlayerList().getPlayers().forEach(BoosterDelivery::deliver);
        });
    }

    /** Sauvegarde le profil puis, une fois sur le disque, remet les boosters. */
    public static void saveThenDeliver(PlayerProfile profile) {
        MinecraftServer srv = server;
        var saved = ProfileManager.get().save(profile);
        if (srv != null) saved.thenRunAsync(() -> {
            ServerPlayer p = srv.getPlayerList().getPlayer(profile.uuid());
            if (p != null) deliver(p);
        }, srv);
    }

    static void deliver(ServerPlayer player) {
        PlayerProfile profile = ProfileManager.get().online(player.getUUID()).orElse(null);
        if (profile == null || profile.boostersOwed().isEmpty()) return;
        Map<String, Integer> received = new HashMap<>(player.getAttachedOrElse(RECEIVED, Map.of()));
        boolean changed = false;
        for (var owed : Map.copyOf(profile.boostersOwed()).entrySet()) {
            int have = received.getOrDefault(owed.getKey(), 0);
            if (have == owed.getValue()) continue;
            if (have > owed.getValue()) {                         // profil plus ancien que l'inventaire : on se recale
                received.put(owed.getKey(), owed.getValue());
                changed = true;
                continue;
            }
            BoosterDefinition def = definition(owed.getKey());
            if (def == null) continue;                            // datapack retiré : reste dû
            int added = SealedBoosterItem.addToInventory(player, def, owed.getValue() - have);
            if (added > 0) {
                received.put(owed.getKey(), have + added);
                changed = true;
            }
        }
        if (changed) player.setAttached(RECEIVED, Map.copyOf(received));
    }

    /** Un booster verrouillé peut être remis : l'objet attend simplement le déblocage pour s'ouvrir. */
    private static BoosterDefinition definition(String id) {
        var boosters = CardDataReloader.data().boosters();
        if (!SealedBoosters.RANDOM_ID.equals(id)) return boosters.get(id);
        return SealedBoosters.randomBooster(SealedBoosters.available(boosters.values(), ShopService.opener(), java.util.Set.of()))
                .orElse(null);
    }
}
