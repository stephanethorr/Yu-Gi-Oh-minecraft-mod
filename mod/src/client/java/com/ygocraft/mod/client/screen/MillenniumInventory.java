package com.ygocraft.mod.client.screen;

import com.ygocraft.core.millennium.Millennium;
import com.ygocraft.core.millennium.Millennium.Item;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.client.millennium.ClientMillennium;
import com.ygocraft.mod.client.network.YgoClientNetworking;
import com.ygocraft.mod.item.YgoItems;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Inventaire de survie : les 7 emplacements des objets du Millénium (bulles à gauche du panneau, carré vert / gris
 * en haut à droite de chacune = affiché ou non derrière le joueur) et la case « quêtes » dans le coin en haut à
 * gauche de l'écran (liste des quêtes, réclamer un objet débloqué). Le serveur revalide chaque clic.
 */
public final class MillenniumInventory {
    private MillenniumInventory() {}

    static final int BUBBLE_R = 11, BUBBLE_STEP = 23, QUEST_BOX = 22, ROW_H = 31, PANEL_W = 200;
    private static boolean questsOpen;

    private static final int GOLD = 0xFFE2B33C, GOLD_DARK = 0xFF7A5410, GOLD_LIGHT = 0xFFFFE48A, INK = 0xF0151019;

    public static void init() {
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!(screen instanceof InventoryScreen)) return;
            YgoClientNetworking.send(new Message.MillenniumAction(Message.MillenniumOp.REQUEST, 0));
            ScreenEvents.afterExtract(screen).register(MillenniumInventory::draw);
            ScreenMouseEvents.allowMouseClick(screen).register(MillenniumInventory::allowClick);
        });
    }

    /** Pour les tests : ouvre / ferme la liste des quêtes. */
    public static void testSetQuestsOpen(boolean open) { questsOpen = open; }

    // ------------------------------------------------------------------ disposition

    /** Centre de la bulle {@code i}. */
    static int[] bubble(Screen screen, int i) {
        int[] p = WalletHud.panel(screen);
        int cx = p[0] - BUBBLE_R - 6;
        int top = p[1] + (p[3] - (Millennium.COUNT - 1) * BUBBLE_STEP) / 2;
        return new int[]{cx, top + i * BUBBLE_STEP};
    }

    /** Carré « affiché / masqué » de la bulle {@code i} : x, y, côté. */
    static int[] toggle(Screen screen, int i) {
        int[] c = bubble(screen, i);
        return new int[]{c[0] + 5, c[1] - BUBBLE_R, 7};
    }

    static int[] questBox() { return new int[]{4, 4, QUEST_BOX}; }

    static int[] questRow(int i) { return new int[]{4, 4 + QUEST_BOX + 4 + 14 + i * ROW_H, PANEL_W, ROW_H - 2}; }

    private static boolean in(int[] r, double x, double y) { return x >= r[0] && y >= r[1] && x < r[0] + r[2] && y < r[1] + (r.length > 3 ? r[3] : r[2]); }

    private static boolean inBubble(Screen s, int i, double x, double y) {
        int[] c = bubble(s, i);
        double dx = x - c[0], dy = y - c[1];
        return dx * dx + dy * dy <= BUBBLE_R * BUBBLE_R;
    }

    // ------------------------------------------------------------------ clics

    private static boolean allowClick(Screen screen, MouseButtonEvent event) {
        double x = event.x(), y = event.y();
        if (in(questBox(), x, y)) { questsOpen = !questsOpen; ClientFx.click(); return false; }
        if (questsOpen) {
            for (Item item : Item.values()) {
                if (!in(questRow(item.ordinal()), x, y)) continue;
                if (ClientMillennium.claimable(item)) {
                    YgoClientNetworking.send(new Message.MillenniumAction(Message.MillenniumOp.CLAIM, item.ordinal()));
                    ClientFx.click();
                }
                return false;
            }
            int[] r = questRow(Millennium.COUNT - 1);
            if (x < r[0] + r[2] && y < r[1] + r[3]) return false;      // clic dans la liste : rien derrière
        }
        for (Item item : Item.values()) {
            if (in(toggle(screen, item.ordinal()), x, y)) {
                YgoClientNetworking.send(new Message.MillenniumAction(Message.MillenniumOp.TOGGLE_VISIBLE, item.ordinal()));
                ClientFx.click();
                return false;
            }
            if (inBubble(screen, item.ordinal(), x, y)) {
                YgoClientNetworking.send(new Message.MillenniumAction(Message.MillenniumOp.SLOT_CLICK, item.ordinal()));
                return false;                                           // sinon l'objet tenu tomberait hors du panneau
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ dessin

    private static void draw(Screen screen, GuiGraphicsExtractor g, int mx, int my, float pt) {
        if (!ClientMillennium.known()) return;
        Font font = Minecraft.getInstance().font;
        g.nextStratum();
        for (Item item : Item.values()) drawBubble(g, screen, item);
        drawQuestBox(g, font);
        if (questsOpen) drawQuests(g, font, mx, my);
        // infobulle d'une bulle survolée
        for (Item item : Item.values()) {
            if (in(toggle(screen, item.ordinal()), mx, my)) {
                tooltip(g, font, mx, my, List.of(Component.translatable(ClientMillennium.shownBehind(item)
                        ? "ygocraft.millennium.show" : "ygocraft.millennium.hide")));
                return;
            }
            if (inBubble(screen, item.ordinal(), mx, my)) {
                tooltip(g, font, mx, my, describe(item));
                return;
            }
        }
    }

    private static List<Component> describe(Item item) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("item.ygocraft." + item.id).withStyle(s -> s.withColor(0xFFD54F)));
        lines.add(Component.translatable("ygocraft.millennium.effect." + item.effect.name().toLowerCase(Locale.ROOT))
                .withStyle(s -> s.withColor(0x8FE3FF)));
        lines.add(Component.translatable("ygocraft.millennium.stat." + item.stat.name().toLowerCase(Locale.ROOT))
                .append(" : " + progress(item)).withStyle(s -> s.withColor(0xBBBBBB)));
        lines.add(Component.translatable("ygocraft.millennium.slot_hint").withStyle(s -> s.withColor(0x888888)));
        if (ClientMillennium.allEquipped()) lines.add(Component.translatable("ygocraft.millennium.all_seven").withStyle(s -> s.withColor(0x7CFC8A)));
        return lines;
    }

    private static String progress(Item item) {
        return WalletHud.format(Math.min(ClientMillennium.stat(item.stat), item.goal)) + " / " + WalletHud.format(item.goal);
    }

    private static void circle(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int w = (int) Math.round(Math.sqrt(r * r - dy * dy + 0.5 * r));
            g.fill(cx - w, cy + dy, cx + w, cy + dy + 1, color);
        }
    }

    private static void drawBubble(GuiGraphicsExtractor g, Screen screen, Item item) {
        int[] c = bubble(screen, item.ordinal());
        int cx = c[0], cy = c[1];
        boolean eq = ClientMillennium.equipped(item);
        circle(g, cx, cy, BUBBLE_R, eq ? GOLD : 0xFF8C6A2A);                  // anneau doré
        circle(g, cx, cy, BUBBLE_R - 1, eq ? 0xF0281C10 : INK);                // intérieur
        circle(g, cx, cy + 1, BUBBLE_R - 3, eq ? 0x30FFD86A : 0x18FFFFFF);     // lueur
        g.fill(cx - 5, cy - BUBBLE_R + 3, cx - 1, cy - BUBBLE_R + 4, 0x70FFFFFF);   // reflet de bulle
        g.fill(cx - 7, cy - BUBBLE_R + 4, cx - 4, cy - BUBBLE_R + 6, 0x50FFFFFF);
        g.item(new ItemStack(YgoItems.MILLENNIUM[item.ordinal()]), cx - 8, cy - 8);
        if (!eq) {                                                             // emplacement vide : silhouette fantôme
            g.nextStratum();
            circle(g, cx, cy, BUBBLE_R - 2, ClientMillennium.claimed(item) ? 0xA0181420 : 0xD0181420);
        }
        int[] t = toggle(screen, item.ordinal());
        g.nextStratum();
        g.fill(t[0] - 1, t[1] - 1, t[0] + t[2] + 1, t[1] + t[2] + 1, 0xFF101010);
        g.fill(t[0], t[1], t[0] + t[2], t[1] + t[2], ClientMillennium.shownBehind(item) ? 0xFF3FCF55 : 0xFF7A7A7A);
        g.fill(t[0], t[1], t[0] + t[2], t[1] + 1, ClientMillennium.shownBehind(item) ? 0xFF9BF0A8 : 0xFFB0B0B0);
    }

    private static void drawQuestBox(GuiGraphicsExtractor g, Font font) {
        int[] b = questBox();
        g.fill(b[0], b[1], b[0] + b[2], b[1] + b[2], INK);
        g.outline(b[0], b[1], b[2], b[2], questsOpen ? GOLD_LIGHT : GOLD);
        g.outline(b[0] + 1, b[1] + 1, b[2] - 2, b[2] - 2, GOLD_DARK);
        g.item(new ItemStack(YgoItems.MILLENNIUM[Item.PUZZLE.ordinal()]), b[0] + 3, b[1] + 3);
        int n = ClientMillennium.claimableCount();
        if (n > 0) {
            g.nextStratum();
            circle(g, b[0] + b[2] - 2, b[1] + 2, 4, 0xFFD23C3C);
            g.centeredText(font, Integer.toString(n), b[0] + b[2] - 2, b[1] - 2, 0xFFFFFFFF);
        }
    }

    private static void drawQuests(GuiGraphicsExtractor g, Font font, int mx, int my) {
        int[] first = questRow(0), last = questRow(Millennium.COUNT - 1);
        int x = first[0], top = first[1] - 14, bottom = last[1] + last[3] + 3;
        g.nextStratum();
        g.fill(x, top, x + PANEL_W, bottom, 0xF0120E16);
        g.outline(x, top, PANEL_W, bottom - top, GOLD);
        g.text(font, Component.translatable("ygocraft.millennium.quests"), x + 5, top + 3, 0xFFFFD54F, true);
        for (Item item : Item.values()) {
            int[] r = questRow(item.ordinal());
            boolean ready = ClientMillennium.claimable(item), done = ClientMillennium.claimed(item);
            int bg = ready ? (in(r, mx, my) ? 0x6050C060 : 0x4040A050) : 0x30FFFFFF & 0x22FFFFFF;
            g.fill(r[0] + 2, r[1], r[0] + r[2] - 2, r[1] + r[3], bg);
            g.item(new ItemStack(YgoItems.MILLENNIUM[item.ordinal()]), r[0] + 5, r[1] + 6);
            int tx = r[0] + 26, tw = r[2] - 30;
            g.text(font, Component.translatable("item.ygocraft." + item.id), tx, r[1] + 2, done ? 0xFF9A9A9A : 0xFFFFE08A, false);
            small(g, font, Component.translatable("ygocraft.millennium.stat." + item.stat.name().toLowerCase(Locale.ROOT)),
                    tx, r[1] + 12, 0xFFBFBFBF);
            // barre de progression + état
            long have = Math.min(ClientMillennium.stat(item.stat), item.goal);
            int bw = tw - 2, by = r[1] + r[3] - 6;
            g.fill(tx, by, tx + bw, by + 3, 0xFF2A2430);
            g.fill(tx, by, tx + (int) (bw * (double) have / item.goal), by + 3, ready ? 0xFF55D66A : done ? 0xFF8A8A8A : GOLD);
            Component status = done ? Component.translatable("ygocraft.millennium.claimed_short")
                    : ready ? Component.translatable("ygocraft.millennium.quest_ready") : Component.literal(progress(item));
            int sw = (int) (font.width(status) * 0.75f);
            small(g, font, status, tx + tw - sw - 2, r[1] + 19, ready ? 0xFF7CFC8A : 0xFFD9C79A);
        }
    }

    private static void small(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.75f, 0.75f);
        g.text(font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    private static void tooltip(GuiGraphicsExtractor g, Font font, int mx, int my, List<Component> lines) {
        int w = 0;
        for (Component c : lines) w = Math.max(w, font.width(c));
        int h = lines.size() * 10 + 6, x = mx + 12, y = my - 4;
        Screen s = Minecraft.getInstance().screen;
        if (s != null) {
            if (x + w + 8 > s.width) x = Math.max(2, mx - w - 16);
            if (y + h > s.height) y = s.height - h - 2;
        }
        g.nextStratum();
        g.fill(x, y, x + w + 8, y + h, 0xF0100A14);
        g.outline(x, y, w + 8, h, GOLD_DARK);
        for (int i = 0; i < lines.size(); i++) g.text(font, lines.get(i), x + 4, y + 4 + i * 10, 0xFFFFFFFF, true);
    }
}
