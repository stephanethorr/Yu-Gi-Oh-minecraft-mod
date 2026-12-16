package com.ygocraft.mod.client.screen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Animation de pièce et de dé au centre de l'écran de duel (dessinée en pixel art, voir {@link CoinDiceArt}). */
final class CoinDiceFx {
    private static final long FLIGHT_MS = 1400, HOLD_MS = 900;
    private static final int PX = 5, GOLD = 0xFFFFD75E;

    private record Anim(boolean coin, int value, long start, int spins) {}   // coin : value 1 = Face ; dé : 1..6
    private final List<Anim> anims = new ArrayList<>();

    void coin(boolean heads, long now) {
        int n = (int) anims.stream().filter(a -> now - a.start() < FLIGHT_MS + HOLD_MS).count();
        anims.add(new Anim(true, heads ? 1 : 0, now + 140L * n, 8 + (heads ? 1 : 0)));   // demi-tours : pair = Pile, impair = Face
    }

    void die(int value, long now) {
        int n = (int) anims.stream().filter(a -> now - a.start() < FLIGHT_MS + HOLD_MS).count();
        anims.add(new Anim(false, value, now + 140L * n, 0));
    }

    void draw(GuiGraphicsExtractor g, Font font, int cx, int cy, long now) {
        anims.removeIf(a -> now - a.start() > FLIGHT_MS + HOLD_MS);
        List<Anim> live = anims.stream().filter(a -> now >= a.start()).toList();
        int size = CoinDiceArt.SIZE * PX, gap = 24;
        int x0 = cx - (live.size() * size + (live.size() - 1) * gap) / 2;
        for (int i = 0; i < live.size(); i++) draw(g, font, live.get(i), x0 + i * (size + gap) + size / 2, cy, now);
    }

    private void draw(GuiGraphicsExtractor g, Font font, Anim a, int mx, int cy, long now) {
        long dt = now - a.start();
        float t = Math.min(1f, dt / (float) FLIGHT_MS);
        float lift = 4 * t * (1 - t) * 110;                              // jet en arc, retombe en t = 1
        float ease = 1 - (1 - t) * (1 - t);
        boolean shownCoinHeads = false;
        int dieValue = a.value();
        float sx;
        if (a.coin()) {
            double theta = Math.PI * a.spins() * ease;
            sx = (float) Math.max(0.06, Math.abs(Math.cos(theta)));
            shownCoinHeads = ((int) (theta / Math.PI)) % 2 == 1;
            if (t >= 1f) { sx = 1f; shownCoinHeads = a.value() == 1; }
        } else {
            sx = t >= 1f ? 1f : (float) (0.55 + 0.45 * Math.abs(Math.cos(t * 22)));
            if (t < 0.75f) dieValue = 1 + (int) (dt / 70) % 6;        // le dé défile avant de se poser
        }
        float alpha = dt > FLIGHT_MS + HOLD_MS - 300 ? Math.max(0, (FLIGHT_MS + HOLD_MS - dt) / 300f) : 1f;
        int size = CoinDiceArt.SIZE * PX, top = Math.round(cy - lift);
        g.pose().pushMatrix();
        g.pose().translate(mx, top);
        g.pose().scale(PX * sx, PX);
        g.pose().translate(-CoinDiceArt.SIZE / 2f, 0);
        int fade = Math.round(alpha * 255);
        CoinDiceArt.Painter p = (x, y, w, h, c) -> {
            int al = ((c >>> 24) * fade) / 255;
            g.fill(x, y, x + w, y + h, (al << 24) | (c & 0xFFFFFF));
        };
        if (a.coin()) CoinDiceArt.coin(shownCoinHeads, p); else CoinDiceArt.die(dieValue, p);
        g.pose().popMatrix();
        if (t >= 1f) {                                                    // résultat en toutes lettres
            Component label = a.coin() ? Component.translatable(a.value() == 1 ? "ygocraft.option.heads" : "ygocraft.option.tails")
                    : Component.translatable("ygocraft.ui.dice", a.value());
            g.centeredText(font, label, mx, cy + size + 6, (Math.max(fade, 8) << 24) | (GOLD & 0xFFFFFF));
        }
    }
}
