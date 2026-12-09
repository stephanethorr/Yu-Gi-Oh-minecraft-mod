package com.ygocraft.mod.client.image;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Cache d'illustrations de cartes, client uniquement, indépendant de Minecraft (le seul point
 * de contact est {@link TextureUploader}, implémenté avec NativeImage/DynamicTexture).
 *
 * <pre>
 *   T tex = cache.getOrRequest(cardId, Size.SMALL, Priority.VISIBLE);
 *   if (tex == null) drawPlaceholderFrame(card);   // repli immédiat : cadre coloré + nom + texte
 *   else drawTexture(tex);
 *   …
 *   cache.tickRenderThread();                      // 1×/frame : uploads GPU bornés
 * </pre>
 *
 * Niveaux : (1) LRU mémoire de textures GPU bornée → (2) disque permanent → (3) réseau,
 * avec file à priorité, déduplication, limite de débit et backoff en cas d'échec.
 */
public final class CardImageCache<T> implements AutoCloseable {

    public enum Size { SMALL, FULL }

    /** Plus petit = plus urgent. */
    public enum Priority { VISIBLE, PAGE, PREFETCH }

    /** Pont vers le moteur de rendu (thread de rendu uniquement). */
    public interface TextureUploader<T> {
        T upload(DecodedImage image);
        void release(T texture);
    }

    /** Pixels ARGB décodés hors du thread de rendu. */
    public record DecodedImage(long cardId, Size size, int width, int height, int[] argb) {}

    private record Key(long cardId, Size size) {}

    private final Path cacheDir;
    private final String urlFull, urlSmall;
    private final TextureUploader<T> uploader;
    private final int maxSmall, maxFull, uploadsPerFrame;
    private final long minIntervalNanos;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL).build();
    private final ThreadPoolExecutor workers;
    private final Map<Key, Long> inFlight = new ConcurrentHashMap<>();      // clé → priorité courante
    private final Map<Key, Long> failedUntil = new ConcurrentHashMap<>();   // backoff
    private final ConcurrentLinkedQueue<DecodedImage> ready = new ConcurrentLinkedQueue<>();
    private final LinkedHashMap<Key, T> small, full;                         // LRU (thread de rendu)
    private final AtomicLong nextRequestAt = new AtomicLong();
    private final AtomicLong seq = new AtomicLong();
    private volatile java.util.function.LongFunction<String> urlResolver;   // non nul : URL par clé (images de paquets)
    private volatile java.util.function.UnaryOperator<DecodedImage> transform = java.util.function.UnaryOperator.identity();

    /** Traitement appliqué à chaque image décodée, hors du thread de rendu (ex. pixellisation « style Minecraft »). */
    public CardImageCache<T> withTransform(java.util.function.UnaryOperator<DecodedImage> t) {
        this.transform = t;
        return this;
    }

    /** Secours quand le site d'images ne répond pas : l'image est demandée ailleurs (au serveur Minecraft). */
    public interface Fallback {
        java.util.concurrent.CompletableFuture<byte[]> fetch(long key, Size size);
    }

    private volatile Fallback fallback;
    /** Site d'images en panne jusqu'à cet instant : on passe directement par le secours, sans attendre ses délais. */
    private final AtomicLong siteDownUntil = new AtomicLong();
    private static final long SITE_DOWN_MILLIS = 5 * 60_000;

    public CardImageCache<T> withFallback(Fallback f) {
        this.fallback = f;
        return this;
    }

    /** Le site ne répond pas (réseau, 5xx, 429), à distinguer d'une image absente (404). */
    private static final class SiteDown extends IOException {
        SiteDown(String m, Throwable cause) { super(m, cause); }
    }

    /** Utilise une URL propre à chaque clé au lieu des modèles {id} (ex. images de boosters). */
    public CardImageCache<T> withUrlResolver(java.util.function.LongFunction<String> resolver) {
        this.urlResolver = resolver;
        return this;
    }

    public CardImageCache(Path cacheDir, String urlFull, String urlSmall, TextureUploader<T> uploader,
                          int maxSmall, int maxFull, int uploadsPerFrame, int maxRequestsPerSecond, int threads) {
        this.cacheDir = cacheDir;
        this.urlFull = urlFull;
        this.urlSmall = urlSmall;
        this.uploader = uploader;
        this.maxSmall = maxSmall;
        this.maxFull = maxFull;
        this.uploadsPerFrame = uploadsPerFrame;
        this.minIntervalNanos = TimeUnit.SECONDS.toNanos(1) / Math.max(1, maxRequestsPerSecond);
        this.small = new LinkedHashMap<>(maxSmall, 0.75f, true);
        this.full = new LinkedHashMap<>(maxFull, 0.75f, true);
        this.workers = new ThreadPoolExecutor(threads, threads, 30, TimeUnit.SECONDS, new PriorityBlockingQueue<>(),
                r -> { Thread t = new Thread(r, "ygocraft-images"); t.setDaemon(true); t.setPriority(Thread.MIN_PRIORITY); return t; });
        this.workers.allowCoreThreadTimeOut(true);
    }

    /** Valeurs par défaut raisonnables : 256 miniatures, 24 illustrations pleines, 4 uploads/frame, 10 req/s. */
    public static <T> CardImageCache<T> withDefaults(Path dir, String full, String small, TextureUploader<T> up) {
        return new CardImageCache<>(dir, full, small, up, 256, 24, 4, 10, 4);
    }

    // ------------------------------------------------------------------ thread de rendu

    /** @return la texture si prête, sinon {@code null} (et le chargement est demandé). */
    public T getOrRequest(long cardId, Size size, Priority priority) {
        Key key = new Key(cardId, size);
        T tex = lru(size).get(key);
        if (tex != null) return tex;
        for (DecodedImage pending : ready)                   // déjà décodée, en attente d'upload : ne pas relancer
            if (pending.cardId() == cardId && pending.size() == size) return null;
        request(key, priority);
        return null;
    }

    /** Upload GPU d'au plus {@code uploadsPerFrame} images, puis éviction LRU. */
    public void tickRenderThread() {
        for (int i = 0; i < uploadsPerFrame; i++) {
            DecodedImage img = ready.poll();
            if (img == null) break;
            Key key = new Key(img.cardId(), img.size());
            LinkedHashMap<Key, T> lru = lru(img.size());
            // Image déjà présente (double téléchargement concurrent) : on garde l'existante. Ré-uploader
            // puis libérer « l'ancienne » libérerait la nouvelle, qui a le même identifiant de texture.
            if (lru.containsKey(key)) continue;
            lru.put(key, uploader.upload(img));
            int max = img.size() == Size.SMALL ? maxSmall : maxFull;
            var it = lru.entrySet().iterator();
            while (lru.size() > max && it.hasNext()) {
                uploader.release(it.next().getValue());
                it.remove();
            }
        }
    }

    private LinkedHashMap<Key, T> lru(Size s) { return s == Size.SMALL ? small : full; }

    // ------------------------------------------------------------------ arrière-plan

    private void request(Key key, Priority priority) {
        Long until = failedUntil.get(key);
        if (until != null && System.currentTimeMillis() < until) return;
        if (inFlight.putIfAbsent(key, (long) priority.ordinal()) != null) return;   // déjà en cours
        workers.execute(new Task(key, priority.ordinal(), seq.getAndIncrement()));
    }

    private final class Task implements Runnable, Comparable<Task> {
        final Key key; final int priority; final long order;
        Task(Key key, int priority, long order) { this.key = key; this.priority = priority; this.order = order; }

        @Override public int compareTo(Task o) {
            return priority != o.priority ? Integer.compare(priority, o.priority) : Long.compare(o.order, order); // LIFO : la dernière demandée est la plus pertinente
        }

        @Override public void run() {
            try {
                byte[] bytes = readOrDownload(key);
                BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
                if (img == null) throw new IOException("undecodable image " + key);
                int w = img.getWidth(), h = img.getHeight();
                int[] argb = img.getRGB(0, 0, w, h, null, 0, w);
                ready.add(transform.apply(new DecodedImage(key.cardId(), key.size(), w, h, argb)));
                failedUntil.remove(key);
            } catch (Exception e) {
                failedUntil.put(key, System.currentTimeMillis() + 60_000);       // réessai dans 1 min
            } finally {
                inFlight.remove(key);
            }
        }
    }

    private byte[] readOrDownload(Key key) throws IOException, InterruptedException {
        Path file = cacheDir.resolve(key.size().name().toLowerCase(java.util.Locale.ROOT)).resolve(key.cardId() + ".jpg");
        if (Files.isRegularFile(file)) return Files.readAllBytes(file);

        byte[] body;
        Fallback fb = fallback;
        try {
            if (fb != null && System.currentTimeMillis() < siteDownUntil.get()) throw new IOException("image site recently down");
            body = download(key);
        } catch (IOException e) {
            if (fb == null) throw e;
            // seul un vrai échec du site le marque en panne (sinon la panne se prolongerait d'elle-même)
            if (e instanceof SiteDown) siteDownUntil.set(System.currentTimeMillis() + SITE_DOWN_MILLIS);
            try {
                body = fb.fetch(key.cardId(), key.size()).get(90, TimeUnit.SECONDS);
            } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException fe) {
                IOException out = new IOException("image unavailable (site and server) for " + key, fe);
                out.addSuppressed(e);
                throw out;
            }
        }

        Files.createDirectories(file.getParent());
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.write(tmp, body);
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        return body;
    }

    private byte[] download(Key key) throws IOException, InterruptedException {
        throttle();
        String template = key.size() == Size.SMALL ? urlSmall : urlFull;
        java.util.function.LongFunction<String> resolver = urlResolver;
        String url = resolver != null ? resolver.apply(key.cardId()) : template.replace("{id}", Long.toString(key.cardId()));
        if (url == null || !url.startsWith("https://")) throw new IOException("no https image URL for " + key);
        URI uri = URI.create(url);
        HttpResponse<byte[]> resp;
        try {
            resp = http.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(20))
                    .header("User-Agent", "YGOCraft-Minecraft-Mod").GET().build(), HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException e) {
            throw new SiteDown("cannot reach " + uri.getHost(), e);
        }
        int status = resp.statusCode();
        if (status >= 500 || status == 429) throw new SiteDown("HTTP " + status + " for " + uri, null);
        if (status != 200) throw new IOException("HTTP " + status + " for " + uri);
        return resp.body();
    }

    /** Limite globale de débit (respect des API publiques). */
    private void throttle() throws InterruptedException {
        while (true) {
            long now = System.nanoTime(), at = nextRequestAt.get();
            long start = Math.max(now, at);
            if (nextRequestAt.compareAndSet(at, start + minIntervalNanos)) {
                long wait = start - now;
                if (wait > 0) TimeUnit.NANOSECONDS.sleep(wait);
                return;
            }
        }
    }

    /** À appeler à la fermeture du jeu / déconnexion (thread de rendu). */
    @Override public void close() {
        workers.shutdownNow();
        small.values().forEach(uploader::release);
        full.values().forEach(uploader::release);
        small.clear();
        full.clear();
        ready.clear();
    }
}
