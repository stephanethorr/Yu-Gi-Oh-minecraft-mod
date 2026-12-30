package com.ygocraft.mod.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/**
 * Petits effets partagés (ouverture de boosters, fin de duel) : rayons, étincelles, confettis, sons d'interface.
 * Tout est coupé par le réglage « Sons et animations » ({@code effects}) du joueur.
 */
public final class ClientFx {
    private ClientFx() {}

    public static boolean on() { return com.ygocraft.mod.client.ClientConfig.current().effects(); }

    // ------------------------------------------------------------------ sons (interface, pas de position)
    static void revealSuper() { if (on()) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.4f)); }

    static void revealUltra() { if (on()) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1.2f)); }

    static void revealSecret() { if (on()) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f)); }

    static void click() { if (on()) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.6f)); }

    static void packTear() { if (on()) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.8f)); }

    static void victory() { if (on()) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f)); }

    static void exodiaWave() { if (on()) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.TOTEM_USE, 0.9f)); }

    static void defeat() { if (on()) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BEACON_DEACTIVATE, 0.7f)); }

    static void play(com.ygocraft.core.booster.RevealTier tier) {
        switch (tier) {
            case SUPER -> revealSuper();
            case ULTRA -> revealUltra();
            case SECRET -> revealSecret();
            case NONE -> { }
        }
    }

    // ------------------------------------------------------------------ dessins
    /** Rayons de lumière tournant autour de ({@code cx}, {@code cy}). */
    public static void rays(GuiGraphicsExtractor g, float cx, float cy, float radius, int count, float angle, int argb) {
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().rotate(angle);
        int len = Math.round(radius), half = Math.max(2, Math.round(radius / 14f));
        for (int i = 0; i < count; i++) {
            g.pose().rotate((float) (2 * Math.PI / count));
            g.fill(0, -half, len, half, argb);
        }
        g.pose().popMatrix();
    }

    /** Étincelles qui scintillent autour d'un rectangle. */
    public static void sparkles(GuiGraphicsExtractor g, int x, int y, int w, int h, long now, int rgb, int count, int seed) {
        java.util.SplittableRandom rng = new java.util.SplittableRandom(seed);
        for (int i = 0; i < count; i++) {
            double a = rng.nextDouble(Math.PI * 2), speed = 0.0007 + rng.nextDouble(0.0012), phase = rng.nextDouble(Math.PI * 2);
            double ang = a + now * speed;
            float rx = w / 2f + 10 + rng.nextInt(12), ry = h / 2f + 10 + rng.nextInt(12);
            int px = Math.round(x + w / 2f + (float) Math.cos(ang) * rx), py = Math.round(y + h / 2f + (float) Math.sin(ang) * ry);
            double tw = Math.sin(now / 120.0 + phase);
            if (tw < 0) continue;
            int alpha = (int) (80 + 175 * tw), s = tw > 0.7 ? 2 : 1;
            int c = (alpha << 24) | (rgb & 0xFFFFFF);
            g.fill(px - s, py, px + s + 1, py + 1, c);                 // petite croix
            g.fill(px, py - s, px + 1, py + s + 1, c);
        }
    }

    /** Confettis qui tombent sur tout l'écran ({@code t} en ms depuis le début). */
    static void confetti(GuiGraphicsExtractor g, int width, int height, long t, int count, int seed) {
        int[] colors = {0xFFFFD54F, 0xFF4FC3F7, 0xFFE57373, 0xFF81C784, 0xFFE1A8FF, 0xFFFFFFFF};
        java.util.SplittableRandom rng = new java.util.SplittableRandom(seed);
        for (int i = 0; i < count; i++) {
            float x0 = rng.nextInt(Math.max(1, width)), delay = rng.nextInt(1500), speed = 0.05f + (float) rng.nextDouble(0.09);
            float sway = 6 + rng.nextInt(14), freq = 0.002f + (float) rng.nextDouble(0.004);
            int c = colors[rng.nextInt(colors.length)], size = 2 + rng.nextInt(3);
            float y = (t - delay) * speed - 10;
            if (y < -10) continue;
            y %= height + 20;
            float x = x0 + (float) Math.sin((t + i * 37) * freq) * sway;
            boolean flat = ((t / 150 + i) & 1) == 0;                    // le confetti « tourne »
            g.fill(Math.round(x), Math.round(y), Math.round(x) + size, Math.round(y) + (flat ? 1 : size), c);
        }
    }

    /** Ressort amorti : 0 → 1 avec un léger dépassement (apparition « pop »). */
    public static float pop(float k) {
        if (k <= 0) return 0;
        if (k >= 1) return 1;
        return (float) (Math.pow(2, -10 * k) * Math.sin((k * 10 - 0.75) * (2 * Math.PI / 3)) + 1);   // « easeOutElastic »
    }
}
