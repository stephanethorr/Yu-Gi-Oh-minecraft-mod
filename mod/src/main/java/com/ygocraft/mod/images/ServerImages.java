package com.ygocraft.mod.images;

import com.ygocraft.core.booster.BoosterDefinition;
import com.ygocraft.core.config.ServerConfig;
import com.ygocraft.core.images.ImageMirror;
import com.ygocraft.core.images.ImageMirror.Kind;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.config.ServerConfigLoader;
import com.ygocraft.mod.data.CardDataReloader;
import com.ygocraft.mod.network.YgoNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Images de secours : le serveur garde une copie des images (dossier {@code ygocraft-images} du serveur) et l'envoie
 * à un joueur dont le propre téléchargement a échoué (site d'images en panne ou bloqué chez lui).
 * Disque et réseau sur un exécuteur dédié ; le thread serveur ne fait qu'aiguiller et envoyer.
 */
public final class ServerImages {
    private ServerImages() {}

    /** Demandes en cours au plus par joueur : au-delà, refus immédiat (le client réessaie plus tard). */
    private static final int MAX_PENDING_PER_PLAYER = 16;

    private static final ExecutorService EXEC = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "ygocraft-server-images");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL).build();
    private static final Map<UUID, AtomicInteger> PENDING = new ConcurrentHashMap<>();
    private static final AtomicBoolean PREFETCHING = new AtomicBoolean();
    private static volatile ImageMirror mirror;
    private static volatile int mirrorRate;

    public static void init() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> PENDING.remove(handler.getPlayer().getUUID()));
    }

    private static ImageMirror mirror() {
        int rate = ServerConfigLoader.get().images().maxRequestsPerSecond();
        ImageMirror m = mirror;
        if (m == null || mirrorRate != rate) {
            m = new ImageMirror(FabricLoader.getInstance().getGameDir().resolve("ygocraft-images"), ServerImages::fetch, rate);
            mirror = m;
            mirrorRate = rate;
        }
        return m;
    }

    private static byte[] fetch(String url) throws IOException, InterruptedException {
        HttpResponse<byte[]> resp = HTTP.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20))
                .header("User-Agent", "YGOCraft-Minecraft-Mod").GET().build(), HttpResponse.BodyHandlers.ofByteArray());
        if (resp.statusCode() != 200) throw new IOException("HTTP " + resp.statusCode() + " for " + url);
        return resp.body();
    }

    /** URL d'origine d'une image, ou {@code null} si la demande n'est pas acceptable. */
    private static String sourceUrl(Kind kind, long cardId, String packUrl) {
        ServerConfig.Images cfg = ServerConfigLoader.get().images();
        return switch (kind) {
            case SMALL -> cardId > 0 ? cfg.small().replace("{id}", Long.toString(cardId)) : null;
            case FULL -> cardId > 0 ? cfg.full().replace("{id}", Long.toString(cardId)) : null;
            // seulement l'image d'un booster connu : le serveur ne télécharge jamais une URL choisie par un client
            case PACK -> knownPackUrls().contains(packUrl) ? packUrl : null;
        };
    }

    private static List<String> knownPackUrls() {
        List<String> out = new ArrayList<>();
        if (CardDataReloader.data() == null) return out;
        for (BoosterDefinition b : CardDataReloader.data().boosters().values())
            if (!b.imageUrl().isEmpty() && !out.contains(b.imageUrl())) out.add(b.imageUrl());
        return out;
    }

    /** Thread serveur. */
    public static void onRequest(ServerPlayer player, Message.ImageRequest req) {
        String url = ServerConfigLoader.get().images().serverFallback() ? sourceUrl(req.kind(), req.cardId(), req.packUrl()) : null;
        AtomicInteger pending = PENDING.computeIfAbsent(player.getUUID(), u -> new AtomicInteger());
        if (url == null || pending.incrementAndGet() > MAX_PENDING_PER_PLAYER) {
            if (url != null) pending.decrementAndGet();
            fail(player, req.requestId());
            return;
        }
        MinecraftServer server = player.level().getServer();
        UUID uuid = player.getUUID();
        String key = ImageMirror.key(req.kind(), req.cardId(), req.packUrl());
        EXEC.execute(() -> {
            byte[] data = null;
            try {
                data = mirror().get(req.kind(), key, url);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                YgoCraftMod.LOG.debug("Fallback image {} {} unavailable: {}", req.kind(), key, e.toString());
            } finally {
                pending.decrementAndGet();
            }
            byte[] image = data;
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayer(uuid);
                if (p == null) return;
                if (image == null) { fail(p, req.requestId()); return; }
                List<byte[]> chunks = ImageMirror.chunks(image);
                for (int i = 0; i < chunks.size(); i++)
                    YgoNetworking.send(p, new Message.ImageChunk(req.requestId(), i, chunks.size(), chunks.get(i)));
            });
        });
    }

    private static void fail(ServerPlayer player, int requestId) {
        YgoNetworking.send(player, new Message.ImageChunk(requestId, 0, 0, new byte[0]));
    }

    private record Job(Kind kind, long cardId, String packUrl) {}

    /**
     * {@code /ygo admin images download} : copie à l'avance toutes les images (cartes en deux tailles, boosters).
     * Les images déjà présentes sont sautées. Une seule copie à la fois.
     */
    public static String startPrefetch(CommandSourceStack src) {
        if (!PREFETCHING.compareAndSet(false, true)) return "ygocraft.admin.error.images_running";
        MinecraftServer server = src.getServer();
        List<Job> jobs = new ArrayList<>();
        for (long id : com.ygocraft.core.profile.AdminGrants.cards(CardDataReloader.catalog(), null)) {
            jobs.add(new Job(Kind.SMALL, id, ""));
            jobs.add(new Job(Kind.FULL, id, ""));
        }
        for (String p : knownPackUrls()) jobs.add(new Job(Kind.PACK, 0, p));
        int total = jobs.size();
        src.sendSuccess(() -> Component.translatable("ygocraft.admin.images.started", total), true);
        EXEC.execute(() -> {
            int done = 0, failed = 0, copied = 0;
            try {
                ImageMirror m = mirror();
                for (Job j : jobs) {
                    String key = ImageMirror.key(j.kind(), j.cardId(), j.packUrl());
                    try {
                        if (!m.has(j.kind(), key)) {
                            m.get(j.kind(), key, sourceUrl(j.kind(), j.cardId(), j.packUrl()));
                            copied++;
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    } catch (Exception e) {
                        failed++;
                    }
                    if (++done % 250 == 0) {
                        int d = done, f = failed;
                        server.execute(() -> src.sendSuccess(() -> Component.translatable("ygocraft.admin.images.progress", d, total, f), false));
                    }
                }
            } finally {
                PREFETCHING.set(false);
                int c = copied, f = failed;
                YgoCraftMod.LOG.info("Image prefetch finished: {} copied, {} failed, {} total", c, f, total);
                server.execute(() -> src.sendSuccess(() -> Component.translatable("ygocraft.admin.images.done", c, f, total), true));
            }
        });
        return null;
    }
}
