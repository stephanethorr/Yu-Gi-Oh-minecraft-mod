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

    // TODO : URLs envoyées par le serveur au handshake (config images.full / images.small)
    private static final String URL_SMALL = "https://images.ygoprodeck.com/images/cards_small/{id}.jpg";
    private static final String URL_ART = "https://images.ygoprodeck.com/images/cards_cropped/{id}.jpg";

    private static CardImageCache<CardTexture> cache;

    public static CardImageCache<CardTexture> get() {
        if (cache == null) {
            cache = CardImageCache.withDefaults(
                    FabricLoader.getInstance().getGameDir().resolve("ygocraft-cache").resolve("images"),
                    URL_ART, URL_SMALL, new Uploader());
        }
        return cache;
    }

    /** @return la texture, ou null si pas encore prête (l'appelant dessine le cadre de repli). */
    public static CardTexture small(long cardId) { return get().getOrRequest(cardId, Size.SMALL, Priority.VISIBLE); }

    public static CardTexture art(long cardId) { return get().getOrRequest(cardId, Size.FULL, Priority.VISIBLE); }

    private static final class Uploader implements CardImageCache.TextureUploader<CardTexture> {
        @Override
        public CardTexture upload(DecodedImage img) {
            NativeImage ni = new NativeImage(img.width(), img.height(), false);
            int[] argb = img.argb();
            for (int y = 0; y < img.height(); y++)
                for (int x = 0; x < img.width(); x++) ni.setPixel(x, y, argb[y * img.width() + x]);
            Identifier id = Identifier.fromNamespaceAndPath("ygocraft",
                    "card/" + img.size().name().toLowerCase(Locale.ROOT) + "/" + img.cardId());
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
