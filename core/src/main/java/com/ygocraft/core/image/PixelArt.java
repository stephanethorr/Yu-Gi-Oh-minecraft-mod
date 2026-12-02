package com.ygocraft.core.image;

/**
 * Pixellisation « style Minecraft » des illustrations de cartes (réglage client {@code pixel_art}) : l'image est
 * réduite en moyennant chaque bloc de pixels, puis chaque canal est ramené à un nombre limité de niveaux (palette
 * plus « plate », comme les textures du jeu). Affichée agrandie sans lissage, elle donne de gros pixels nets.
 * Calcul pur, hors du thread de rendu (testable sans Minecraft).
 */
public final class PixelArt {
    private PixelArt() {}

    /** Largeur des scans de carte (terrain, main, Classeur) une fois pixellisés. */
    public static final int CARD_WIDTH = 64;
    /** Largeur de l'illustration recadrée (panneau de détail) une fois pixellisée. */
    public static final int ART_WIDTH = 96;
    /** Niveaux par canal de couleur (24 : nuances encore lisibles, aplats visibles). */
    public static final int LEVELS = 24;

    /** Image ARGB (une ligne après l'autre). */
    public record Image(int width, int height, int[] argb) {
        public Image {
            if (width <= 0 || height <= 0 || argb.length != width * height)
                throw new IllegalArgumentException("bad image " + width + "x" + height + " / " + argb.length);
        }
    }

    /**
     * Pixellise {@code src} à {@code targetWidth} pixels de large (hauteur proportionnelle, au moins 1) et
     * {@code levels} niveaux par canal. Une image déjà plus étroite garde sa taille (seules les couleurs changent).
     */
    public static Image pixelate(Image src, int targetWidth, int levels) {
        int w = src.width(), h = src.height();
        int tw = Math.max(1, Math.min(w, targetWidth));
        int th = Math.max(1, (int) Math.round(h * (double) tw / w));
        int[] in = src.argb(), out = new int[tw * th];
        for (int oy = 0; oy < th; oy++) {
            int y0 = (int) ((long) oy * h / th), y1 = Math.max(y0 + 1, (int) ((long) (oy + 1) * h / th));
            for (int ox = 0; ox < tw; ox++) {
                int x0 = (int) ((long) ox * w / tw), x1 = Math.max(x0 + 1, (int) ((long) (ox + 1) * w / tw));
                long a = 0, r = 0, g = 0, b = 0;
                for (int y = y0; y < y1; y++)
                    for (int x = x0; x < x1; x++) {
                        int p = in[y * w + x];
                        a += p >>> 24;
                        r += (p >> 16) & 0xFF;
                        g += (p >> 8) & 0xFF;
                        b += p & 0xFF;
                    }
                long n = (long) (y1 - y0) * (x1 - x0);
                out[oy * tw + ox] = (int) ((a + n / 2) / n) << 24
                        | quantize((int) ((r + n / 2) / n), levels) << 16
                        | quantize((int) ((g + n / 2) / n), levels) << 8
                        | quantize((int) ((b + n / 2) / n), levels);
            }
        }
        return new Image(tw, th, out);
    }

    /** Ramène un canal (0..255) au niveau le plus proche parmi {@code levels} niveaux régulièrement espacés. */
    static int quantize(int c, int levels) {
        if (levels < 2 || levels >= 256) return c;
        int step = (int) Math.round(Math.round(c * (levels - 1) / 255.0) * 255.0 / (levels - 1));
        return Math.max(0, Math.min(255, step));
    }
}
