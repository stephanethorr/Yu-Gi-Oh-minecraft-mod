package com.ygocraft.mod.client.screen;

import com.ygocraft.mod.client.api.Theme;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * Solde du joueur (reçu par {@code WalletState}) : pièce + montant, à droite de l'inventaire (survie et créatif),
 * et icône de pièce réutilisée par la boutique, le classeur et l'échange.
 */
public final class WalletHud {
    private WalletHud() {}

    public static final Identifier COIN = Identifier.fromNamespaceAndPath("ygocraft", "textures/gui/currency.png");
    private static volatile long balance = -1;      // -1 : pas encore reçu (serveur sans le mod)

    public static void set(long value) { balance = value; }
    public static long balance() { return balance; }

    public static void init() {
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen)
                ScreenEvents.afterExtract(screen).register(WalletHud::draw);
        });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> balance = -1);
    }

    /** Pièce dessinée en {@code size}×{@code size} px. */
    public static void coin(GuiGraphicsExtractor g, int x, int y, int size) {
        g.blit(RenderPipelines.GUI_TEXTURED, COIN, x, y, 0f, 0f, size, size, 32, 32, 32, 32);
    }

    /** Pièce + montant ; renvoie la largeur dessinée. */
    public static int amount(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, long value, int x, int y, int color) {
        coin(g, x, y, 10);
        String s = format(value);
        g.text(font, s, x + 12, y + 1, color, true);
        return 12 + font.width(s);
    }

    /** 1234567 → « 1 234 567 ». */
    public static String format(long value) {
        String raw = Long.toString(Math.abs(value));
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            if (i > 0 && (raw.length() - i) % 3 == 0) b.append(' ');
            b.append(raw.charAt(i));
        }
        return (value < 0 ? "-" : "") + b;
    }

    private static void draw(Screen screen, GuiGraphicsExtractor g, int mx, int my, float pt) {
        long value = balance;
        if (value < 0) return;
        int[] box = panel(screen);
        var font = Minecraft.getInstance().font;
        String s = format(value);
        int w = 12 + font.width(s) + 6, x = box[0] + box[2] + 3, y = box[1] + 4;
        // écran trop étroit, ou effets actifs affichés à droite du panneau : au-dessus
        boolean effects = Minecraft.getInstance().player != null && !Minecraft.getInstance().player.getActiveEffects().isEmpty();
        if (x + w > screen.width || effects) { x = box[0] + box[2] - w; y = box[1] - 16; }
        g.nextStratum();
        g.fill(x, y, x + w, y + 14, 0xE01C1512);
        g.outline(x, y, w, 14, Theme.GOLD_DARK);
        amount(g, font, value, x + 3, y + 2, Theme.GOLD);
    }

    /** x, y, largeur, hauteur du panneau de l'inventaire (le livre de recettes peut le décaler). */
    public static int[] panel(Screen screen) {
        int iw = screen instanceof CreativeModeInventoryScreen ? 195 : 176;
        int ih = screen instanceof CreativeModeInventoryScreen ? 136 : 166;
        try {
            if (LEFT != null) return new int[]{LEFT.getInt(screen), TOP.getInt(screen), iw, ih};
        } catch (ReflectiveOperationException | RuntimeException ignored) {}
        return new int[]{(screen.width - iw) / 2, (screen.height - ih) / 2, iw, ih};
    }

    private static final java.lang.reflect.Field LEFT, TOP;
    static {
        java.lang.reflect.Field l = null, t = null;
        try {
            l = AbstractContainerScreen.class.getDeclaredField("leftPos");
            t = AbstractContainerScreen.class.getDeclaredField("topPos");
            l.setAccessible(true);
            t.setAccessible(true);
        } catch (ReflectiveOperationException | RuntimeException e) { l = null; t = null; }
        LEFT = l;
        TOP = t;
    }
}
