package com.ygocraft.mod.data;

import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.sync.CardFileSync;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.network.YgoNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Envoi des fichiers de cartes aux clients (extensions ajoutées par datapack, que le .jar du client ne contient pas).
 * À la connexion : annonce (identifiant + SHA-256) ; sur demande : fichier compressé, en morceaux (voir CardFileSync).
 */
public final class CardSyncServer {
    private CardSyncServer() {}

    /** Fichiers compressés, par empreinte (calculés une fois). */
    private static final Map<String, byte[]> GZIPPED = new ConcurrentHashMap<>();
    private static final int MAX_FILES_PER_REQUEST = 64;

    public static void init() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> offer(handler.getPlayer()));
    }

    /** Annonce les fichiers de cartes du serveur (aussi rappelée après un /reload des datapacks si besoin). */
    public static void offer(ServerPlayer player) {
        List<CardFileSync.FileRef> refs = new ArrayList<>();
        for (Map.Entry<String, byte[]> f : CardDataReloader.data().cardFiles().entrySet())
            refs.add(new CardFileSync.FileRef(f.getKey(), CardFileSync.sha256(f.getValue()), f.getValue().length));
        YgoNetworking.send(player, new Message.CardFilesOffer(refs));
    }

    public static void onRequest(ServerPlayer player, Message.CardFilesRequest req) {
        Map<String, byte[]> files = CardDataReloader.data().cardFiles();
        int sent = 0;
        for (String id : req.fileIds()) {
            byte[] raw = files.get(id);
            if (raw == null || sent++ >= MAX_FILES_PER_REQUEST) continue;          // inconnu / demande abusive : ignoré
            String hash = CardFileSync.sha256(raw);
            List<byte[]> chunks = CardFileSync.chunks(GZIPPED.computeIfAbsent(hash, h -> CardFileSync.gzip(raw)));
            for (int i = 0; i < chunks.size(); i++)
                YgoNetworking.send(player, new Message.CardFileChunk(id, hash, i, chunks.size(), chunks.get(i)));
            YgoCraftMod.LOG.info("Sent card file {} ({} bytes, {} chunk(s)) to {}", id, raw.length, chunks.size(),
                    player.getName().getString());
        }
    }
}
