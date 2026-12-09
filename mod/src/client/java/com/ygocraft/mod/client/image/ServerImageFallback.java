package com.ygocraft.mod.client.image;

import com.ygocraft.core.images.ImageMirror;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.client.network.YgoClientNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Secours des images : si le site d'images ne répond pas, l'image est demandée au serveur Minecraft, qui l'envoie
 * depuis sa copie locale (en morceaux). Appelé depuis les threads de téléchargement ; les morceaux arrivent sur le
 * thread client.
 */
public final class ServerImageFallback {
    private ServerImageFallback() {}

    private static final AtomicInteger NEXT_ID = new AtomicInteger();
    private static final Map<Integer, Pending> PENDING = new ConcurrentHashMap<>();

    private record Pending(CompletableFuture<byte[]> future, ImageMirror.Assembly[] assembly) {}

    public static void init() {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> {
            PENDING.values().forEach(p -> p.future().completeExceptionally(new IOException("disconnected")));
            PENDING.clear();
        });
    }

    public static CompletableFuture<byte[]> request(ImageMirror.Kind kind, long cardId, String packUrl) {
        int id = NEXT_ID.incrementAndGet();
        CompletableFuture<byte[]> f = new CompletableFuture<>();
        PENDING.put(id, new Pending(f, new ImageMirror.Assembly[1]));
        Minecraft.getInstance().execute(() -> YgoClientNetworking.send(new Message.ImageRequest(id, kind, cardId, packUrl)));
        return f.orTimeout(60, TimeUnit.SECONDS).whenComplete((v, e) -> PENDING.remove(id));
    }

    /** Thread client. */
    public static void onChunk(Message.ImageChunk c) {
        Pending p = PENDING.get(c.requestId());
        if (p == null) return;
        try {
            if (c.count() == 0) throw new IOException("image unavailable on the server");
            if (p.assembly()[0] == null) p.assembly()[0] = new ImageMirror.Assembly(c.count());
            byte[] image = p.assembly()[0].add(c.index(), c.count(), c.data());
            if (image != null) {
                ImageMirror.check(image);
                p.future().complete(image);
            }
        } catch (Exception e) {
            p.future().completeExceptionally(e);
        }
    }
}
