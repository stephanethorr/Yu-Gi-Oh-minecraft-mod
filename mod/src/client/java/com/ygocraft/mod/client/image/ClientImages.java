package com.ygocraft.mod.client.image;

import com.mojang.blaze3d.platform.NativeImage;
import com.ygocraft.mod.client.image.CardImageCache.DecodedImage;
import com.ygocraft.mod.client.image.CardImageCache.Priority;
import com.ygocraft.mod.client.image.CardImageCache.Size;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.util.Locale;

/**
 * Pont entre {@link CardImageCache} (Java pur) et les textures Minecraft.
 * SMALL = scan complet de la carte (cartes sur le terrain / en main), FULL = illustration recadrée (panneau de détail).
 * Thread de rendu uniquement.
 */
public final class ClientImages {
    private ClientImages() {}

    /** Texture prête à dessiner. */
    public record CardTexture(Identifier id, int width, int height) {}

    // modèles d'URL par défaut ; remplacés par ceux du serveur (config images.full / images.small, reçus au handshake)
    private static volatile String urlSmall = "https://images.ygoprodeck.com/images/cards_small/{id}.jpg";
    private static volatile String urlArt = "https://images.ygoprodeck.com/images/cards_cropped/{id}.jpg";

    private static CardImageCache<CardTexture> cache;

    /**
     * Modèles d'URL du serveur (miroir d'images perso). Seuls des liens https contenant {@code {id}} sont acceptés ;
     * s'ils changent, le cache mémoire est recréé (le cache disque, par ID de carte, reste valable).
     */
    public static synchronized void useServerTemplates(String full, String small) {
        if (!valid(full) || !valid(small)) return;
        if (full.equals(urlArt) && small.equals(urlSmall)) return;
        urlArt = full;
        urlSmall = small;
        cache = null;
        large = null;
    }

    private static boolean valid(String url) { return url != null && url.startsWith("https://") && url.contains("{id}"); }

    public static synchronized CardImageCache<CardTexture> get() {
        if (cache == null) {
            cache = CardImageCache.withDefaults(
                    FabricLoader.getInstance().getGameDir().resolve("ygocraft-cache").resolve("images"),
                    urlArt, urlSmall, new Uploader())
                    .withFallback((id, size) -> ServerImageFallback.request(
                            size == Size.SMALL ? com.ygocraft.core.images.ImageMirror.Kind.SMALL : com.ygocraft.core.images.ImageMirror.Kind.FULL, id, ""));
            pixelArt = com.ygocraft.mod.client.ClientConfig.current().pixelArt();
            if (pixelArt) cache.withTransform(ClientImages::pixelate);
        }
        return cache;
    }

    private static boolean pixelArt;

    /**
     * Réglage « cartes pixellisées » changé : les illustrations déjà affichées sont libérées et rechargées
     * (depuis le cache disque, sans retéléchargement) avec le nouveau rendu. Thread de rendu.
     */
    public static synchronized void applyPixelArtSetting() {
        if (cache != null && pixelArt != com.ygocraft.mod.client.ClientConfig.current().pixelArt()) {
            cache.close();
            cache = null;
        }
    }

    /** Pixellisation « style Minecraft » (hors du thread de rendu) : scan 64 px de large, illustration 96 px. */
    static DecodedImage pixelate(DecodedImage img) {
        int target = img.size() == Size.SMALL ? com.ygocraft.core.image.PixelArt.CARD_WIDTH : com.ygocraft.core.image.PixelArt.ART_WIDTH;
        var px = com.ygocraft.core.image.PixelArt.pixelate(new com.ygocraft.core.image.PixelArt.Image(img.width(), img.height(), img.argb()),
                target, com.ygocraft.core.image.PixelArt.LEVELS);
        return new DecodedImage(img.cardId(), img.size(), px.width(), px.height(), px.argb());
    }

    /** @return la texture, ou null si pas encore prête (l'appelant dessine le cadre de repli). */
    public static CardTexture small(long cardId) { return get().getOrRequest(cardId, Size.SMALL, Priority.VISIBLE); }

    public static CardTexture art(long cardId) { return get().getOrRequest(cardId, Size.FULL, Priority.VISIBLE); }

    // ------------------------------------------------------------------ grand scan (API des add-ons)

    private static CardImageCache<CardTexture> large;

    /**
     * Scan complet en grand (421 × 614), même source que {@link #small} en « cards » au lieu de « cards_small ».
     * {@code null} tant qu'il n'est pas prêt, ou avec les cartes pixellisées (l'appelant garde alors {@link #small}).
     * Pas de secours par le serveur : sa copie n'a que le petit format.
     */
    public static synchronized CardTexture large(long cardId) {
        if (com.ygocraft.mod.client.ClientConfig.current().pixelArt()) return null;
        if (large == null)
            large = new CardImageCache<>(FabricLoader.getInstance().getGameDir().resolve("ygocraft-cache").resolve("cards-large"),
                    "", "", new Uploader("large"), 1, 16, 1, 4, 2)
                    .withUrlResolver(id -> urlSmall.replace("/cards_small/", "/cards/").replace("{id}", Long.toString(id)));
        return large.getOrRequest(cardId, Size.FULL, Priority.VISIBLE);
    }

    /** À appeler à chaque image : envoie au GPU les grands scans téléchargés. */
    public static synchronized void tickLarge() { if (large != null) large.tickRenderThread(); }

    // ------------------------------------------------------------------ dos de carte personnalisé (par joueur)

    private static final Uploader UPLOADER = new Uploader();
    private static CardTexture back;
    private static boolean backRequested;
    private static volatile DecodedImage backPending;

    /** Fichier que le joueur peut ajouter pour choisir SON dos de carte (visible uniquement chez lui). */
    public static java.nio.file.Path cardBackFile(String ext) {
        return FabricLoader.getInstance().getConfigDir().resolve("ygocraft").resolve("card_back." + ext);
    }

    /**
     * Dos de carte personnalisé ({@code config/ygocraft/card_back.png} ou {@code .jpg}), ou {@code null}
     * pour utiliser le dos dessiné par le mod. Lu une fois, hors du thread de rendu.
     */
    /** État de l'image perso pour l'écran des Réglages : none, loading, file, url, failed. */
    private static volatile String backStatus = "none";
    public static String cardBackStatus() { return backStatus; }

    /** Oublie l'image perso chargée (réglages modifiés) : elle sera relue au prochain affichage. */
    public static synchronized void reloadCardBack() {
        if (back != null) UPLOADER.release(back);
        back = null;
        backPending = null;
        backRequested = false;
        backStatus = "none";
    }

    public static synchronized CardTexture cardBack() {
        var settings = com.ygocraft.mod.client.ClientConfig.current();
        if (!settings.customBack()) return null;
        if (back != null) return back;
        DecodedImage pending = backPending;
        if (pending != null) {
            backPending = null;
            back = UPLOADER.upload(pending);
            return back;
        }
        if (!backRequested) {
            backRequested = true;
            String url = settings.customBackUrl();
            backStatus = "loading";
            java.util.concurrent.CompletableFuture.runAsync(() -> {
                try {
                    java.awt.image.BufferedImage img = url.isEmpty() ? readLocalBack() : downloadBack(url);
                    if (img == null) { backStatus = url.isEmpty() ? "none" : "failed"; return; }
                    int w = img.getWidth(), h = img.getHeight();
                    backPending = new DecodedImage(-1, Size.FULL, w, h, img.getRGB(0, 0, w, h, null, 0, w));
                    backStatus = url.isEmpty() ? "file" : "url";
                } catch (Exception e) {
                    backStatus = "failed";
                    com.ygocraft.mod.YgoCraftMod.LOG.warn("Custom card back not loaded: {}", e.getMessage());
                }
            });
        }
        return null;
    }


    // ------------------------------------------------------------------ images des boosters (une URL par paquet)

    private static final java.util.Map<Long, String> packUrls = new java.util.concurrent.ConcurrentHashMap<>();
    private static CardImageCache<CardTexture> packs;

    /** Image d'un booster (URL https fournie par le serveur), ou null si pas (encore) disponible. */
    public static synchronized CardTexture pack(String url) {
        if (url == null || !url.startsWith("https://")) return null;
        if (packs == null) {
            packs = new CardImageCache<>(FabricLoader.getInstance().getGameDir().resolve("ygocraft-cache").resolve("packs"),
                    "", "", new Uploader("pack"), 8, 32, 2, 4, 2).withUrlResolver(packUrls::get)
                    .withFallback((key, size) -> {
                        String packUrl = packUrls.get(key);
                        return packUrl == null ? java.util.concurrent.CompletableFuture.failedFuture(new java.io.IOException("unknown pack"))
                                : ServerImageFallback.request(com.ygocraft.core.images.ImageMirror.Kind.PACK, 0, packUrl);
                    });
        }
        long key = packKey(url);
        packUrls.put(key, url);
        return packs.getOrRequest(key, Size.FULL, Priority.VISIBLE);
    }

    /** Clé stable (positive) d'une URL : nom du fichier en cache. */
    static long packKey(String url) {
        try {
            byte[] h = java.security.MessageDigest.getInstance("SHA-256").digest(url.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            long k = 0;
            for (int i = 0; i < 8; i++) k = (k << 8) | (h[i] & 0xFF);
            return k & Long.MAX_VALUE;
        } catch (java.security.NoSuchAlgorithmException e) {
            return url.hashCode() & 0x7FFFFFFFL;
        }
    }

    /** À appeler à chaque image : envoie au GPU les images de paquets téléchargées. */
    public static synchronized void tickPacks() { if (packs != null) packs.tickRenderThread(); }

    private static java.awt.image.BufferedImage readLocalBack() throws java.io.IOException {
        for (String ext : new String[]{"png", "jpg", "jpeg"}) {
            java.nio.file.Path f = cardBackFile(ext);
            if (java.nio.file.Files.isRegularFile(f)) return checked(javax.imageio.ImageIO.read(f.toFile()));
        }
        return null;
    }

    /**
     * Image perso depuis une URL https : 4 Mo au plus, 4096 px de côté au plus ; mise en cache sur le disque
     * ({@code config/ygocraft/card_back_url.img}) tant que l'URL ne change pas.
     */
    private static java.awt.image.BufferedImage downloadBack(String url) throws Exception {
        java.nio.file.Path dir = FabricLoader.getInstance().getConfigDir().resolve("ygocraft");
        java.nio.file.Path cache = dir.resolve("card_back_url.img"), cacheUrl = dir.resolve("card_back_url.txt");
        if (java.nio.file.Files.isRegularFile(cache) && java.nio.file.Files.isRegularFile(cacheUrl)
                && url.equals(java.nio.file.Files.readString(cacheUrl).trim()))
            return checked(javax.imageio.ImageIO.read(cache.toFile()));
        var http = java.net.http.HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(10))
                .followRedirects(java.net.http.HttpClient.Redirect.NORMAL).build();
        var resp = http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(url)).timeout(java.time.Duration.ofSeconds(15))
                .header("User-Agent", "YGOCraft-Minecraft-Mod").GET().build(), java.net.http.HttpResponse.BodyHandlers.ofInputStream());
        if (resp.statusCode() != 200) throw new java.io.IOException("HTTP " + resp.statusCode());
        byte[] data;
        try (var in = resp.body()) { data = in.readNBytes(4 * 1024 * 1024 + 1); }
        if (data.length > 4 * 1024 * 1024) throw new java.io.IOException("image too large");
        java.awt.image.BufferedImage img = checked(javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(data)));
        if (img == null) throw new java.io.IOException("not an image");
        java.nio.file.Files.createDirectories(dir);
        java.nio.file.Files.write(cache, data);
        java.nio.file.Files.writeString(cacheUrl, url);
        return img;
    }

    private static java.awt.image.BufferedImage checked(java.awt.image.BufferedImage img) throws java.io.IOException {
        if (img != null && (img.getWidth() > 4096 || img.getHeight() > 4096)) throw new java.io.IOException("image too big");
        return img;
    }
    private static final class Uploader implements CardImageCache.TextureUploader<CardTexture> {
        private final String prefix;
        Uploader() { this("card"); }
        Uploader(String prefix) { this.prefix = prefix; }

        @Override
        public CardTexture upload(DecodedImage img) {
            NativeImage ni = new NativeImage(img.width(), img.height(), false);
            int[] argb = img.argb();
            for (int y = 0; y < img.height(); y++)
                for (int x = 0; x < img.width(); x++) ni.setPixel(x, y, argb[y * img.width() + x]);
            Identifier id = Identifier.fromNamespaceAndPath("ygocraft",
                    prefix + "/" + img.size().name().toLowerCase(Locale.ROOT) + "/" + img.cardId());
            DynamicTexture tex = new DynamicTexture(() -> "ygocraft card " + img.cardId(), ni);
            Minecraft.getInstance().getTextureManager().register(id, tex);
            return new CardTexture(id, img.width(), img.height());
        }

        @Override
        public void release(CardTexture texture) {
            Minecraft.getInstance().getTextureManager().release(texture.id());
        }
    }
}
