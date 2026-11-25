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
    }

    private static boolean valid(String url) { return url != null && url.startsWith("https://") && url.contains("{id}"); }

    public static synchronized CardImageCache<CardTexture> get() {
        if (cache == null) {
            cache = CardImageCache.withDefaults(
                    FabricLoader.getInstance().getGameDir().resolve("ygocraft-cache").resolve("images"),
                    urlArt, urlSmall, new Uploader());
        }
        return cache;
    }

    /** @return la texture, ou null si pas encore prête (l'appelant dessine le cadre de repli). */
    public static CardTexture small(long cardId) { return get().getOrRequest(cardId, Size.SMALL, Priority.VISIBLE); }

    public static CardTexture art(long cardId) { return get().getOrRequest(cardId, Size.FULL, Priority.VISIBLE); }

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
    public static CardTexture cardBack() {
        if (back != null) return back;
        DecodedImage pending = backPending;
        if (pending != null) {
            backPending = null;
            back = UPLOADER.upload(pending);
            return back;
        }
        if (!backRequested) {
            backRequested = true;
            java.util.concurrent.CompletableFuture.runAsync(() -> {
                for (String ext : new String[]{"png", "jpg", "jpeg"}) {
                    java.nio.file.Path f = cardBackFile(ext);
                    if (!java.nio.file.Files.isRegularFile(f)) continue;
                    try {
                        java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(f.toFile());
                        if (img == null) continue;
                        int w = img.getWidth(), h = img.getHeight();
                        backPending = new DecodedImage(-1, Size.FULL, w, h, img.getRGB(0, 0, w, h, null, 0, w));
                        return;
                    } catch (Exception e) {
                        com.ygocraft.mod.YgoCraftMod.LOG.warn("Unreadable custom card back {}: {}", f, e.getMessage());
                    }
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
                    "", "", new Uploader("pack"), 8, 32, 2, 4, 2).withUrlResolver(packUrls::get);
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
