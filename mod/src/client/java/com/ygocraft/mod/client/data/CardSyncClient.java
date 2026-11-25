package com.ygocraft.mod.client.data;

import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.sync.CardFileSync;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.client.network.YgoClientNetworking;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Réception des fichiers de cartes du serveur : ne demande que ceux qu'on n'a ni dans le .jar ni dans le cache
 * disque ({@code config/ygocraft/cache/cards/<sha256>.json.gz}), réassemble les morceaux, vérifie l'empreinte, met en
 * cache (hors du thread de rendu) et ajoute les cartes à {@link ClientCardData}.
 */
public final class CardSyncClient {
    private CardSyncClient() {}

    private static final Map<String, CardFileSync.Assembly> pending = new HashMap<>();
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "YGOCraft-card-cache");
        t.setDaemon(true);
        return t;
    });
    private static volatile int lastRequested = -1;

    /** Nombre de fichiers demandés au dernier offre du serveur (diagnostic / tests). */
    public static int lastRequested() { return lastRequested; }

    static Path cacheDir() { return FabricLoader.getInstance().getConfigDir().resolve("ygocraft").resolve("cache").resolve("cards"); }

    public static void onOffer(Message.CardFilesOffer offer) {
        Set<String> known = new HashSet<>(ClientCardData.knownHashes());
        // fichiers déjà en cache disque : chargés sans les retélécharger
        for (CardFileSync.FileRef f : offer.files()) {
            if (known.contains(f.sha256())) continue;
            Path cached = cacheDir().resolve(f.sha256() + ".json.gz");
            if (!Files.isRegularFile(cached)) continue;
            try {
                byte[] file = CardFileSync.gunzip(Files.readAllBytes(cached));
                if (CardFileSync.sha256(file).equals(f.sha256())) {
                    ClientCardData.merge(file);
                    known.add(f.sha256());
                }
            } catch (Exception e) {
                YgoCraftMod.LOG.warn("Ignoring corrupt card cache {}: {}", cached, e.toString());
            }
        }
        List<String> missing = CardFileSync.missing(offer.files(), known);
        lastRequested = missing.size();
        if (!missing.isEmpty()) YgoClientNetworking.send(new Message.CardFilesRequest(missing));
    }

    public static void onChunk(Message.CardFileChunk c) {
        try {
            CardFileSync.Assembly a = pending.computeIfAbsent(c.fileId() + "|" + c.sha256(), k -> new CardFileSync.Assembly(c.sha256(), c.count()));
            byte[] file = a.add(c.index(), c.data());
            if (file == null) return;
            pending.remove(c.fileId() + "|" + c.sha256());
            ClientCardData.merge(file);
            YgoCraftMod.LOG.info("Received card file {} ({} bytes)", c.fileId(), file.length);
            byte[] gz = CardFileSync.gzip(file);
            IO.execute(() -> {
                try {
                    Files.createDirectories(cacheDir());
                    Path tmp = cacheDir().resolve(c.sha256() + ".tmp");
                    Files.write(tmp, gz);
                    Files.move(tmp, cacheDir().resolve(c.sha256() + ".json.gz"), java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                            java.nio.file.StandardCopyOption.ATOMIC_MOVE);
                } catch (Exception e) {
                    YgoCraftMod.LOG.warn("Could not cache card file {}: {}", c.fileId(), e.toString());
                }
            });
        } catch (RuntimeException e) {
            pending.remove(c.fileId() + "|" + c.sha256());
            YgoCraftMod.LOG.error("Rejected card file {}: {}", c.fileId(), e.getMessage());
        }
    }
}
