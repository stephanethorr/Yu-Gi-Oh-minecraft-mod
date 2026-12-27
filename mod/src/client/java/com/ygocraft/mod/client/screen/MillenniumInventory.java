package com.ygocraft.mod.client.screen;

import com.ygocraft.mod.client.api.Theme;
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
 * Inventaire de survie : les 7 emplacements des objets du Millénium (colonne au style Minecraft collée à gauche du
 * panneau, petit carré vert / gris en haut à droite de chacun = affiché ou non derrière le joueur) et la case « quêtes » dans le coin en haut à
 * gauche de l'écran (liste des quêtes, réclamer un objet débloqué). Les quêtes sont secrètes : rien n'est montré
 * (ni case, ni objet, ni progression) avant qu'une quête soit accomplie. Le serveur revalide chaque clic.
 */
public final class MillenniumInventory {
    private MillenniumInventory() {}

    static final int SLOT = 18, TAB_W = 26, QUEST_BOX = 22, ROW_H = 25, PANEL_W = 172;
    private static boolean questsOpen;

    private static final int GOLD = 0xFFE2B33C, GOLD_DARK = 0xFF7A5410, GOLD_LIGHT = 0xFFFFE48A, INK = 0xF0151019;

    public static void init() {
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!(screen instanceof InventoryScreen)) return;
            YgoClientNetworking.send(new Message.MillenniumAction(Message.MillenniumOp.REQUEST, 0));
            placeQuestBox(screen);
            ScreenEvents.afterExtract(screen).register(MillenniumInventory::draw);
            ScreenMouseEvents.allowMouseClick(screen).register(MillenniumInventory::allowClick);
            ScreenMouseEvents.allowMouseRelease(screen).register((s, e) -> !ours(s, e.x(), e.y()));
        });
    }

    /** Pour les tests : ouvre / ferme la liste des quêtes. */
    public static void testSetQuestsOpen(boolean open) { questsOpen = open; }

    // ------------------------------------------------------------------ disposition

    // ------------------------------------------------------------------ cohabitation avec d'autres mods
    // Ce que d'autres mods ajoutent autour de l'inventaire (boutons, emplacements hors du panneau : Trinkets,
    // Accessories…) : nos éléments prennent la première position libre parmi plusieurs.

    /** Zones occupées par d'autres : boutons de l'écran et emplacements du menu en dehors du panneau. */
    static List<int[]> occupied(Screen screen) {
        List<int[]> out = new ArrayList<>();
        for (var w : net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(screen))
            if (w.visible) out.add(new int[]{w.getX(), w.getY(), w.getWidth(), w.getHeight()});
        if (screen instanceof InventoryScreen inv) {
            int[] p = WalletHud.panel(screen);
            for (var slot : inv.getMenu().slots) {
                boolean outside = slot.x < 0 || slot.y < 0 || slot.x + 16 > p[2] || slot.y + 16 > p[3];
                if (outside && slot.isActive()) out.add(new int[]{p[0] + slot.x - 1, p[1] + slot.y - 1, 18, 18});
            }
        }
        return out;
    }

    private static boolean free(List<int[]> taken, int[] r) {
        for (int[] o : taken)
            if (r[0] < o[0] + o[2] && o[0] < r[0] + r[2] && r[1] < o[1] + o[3] && o[1] < r[1] + r[3]) return false;
        return true;
    }

    /** Première position libre ; à défaut la première (préférée). */
    private static int[] firstFree(List<int[]> taken, List<int[]> candidates) {
        for (int[] c : candidates) if (free(taken, c)) return c;
        return candidates.getFirst();
    }

    /** Onglet des emplacements, collé au bord gauche du panneau (sinon plus à gauche) : x, y, largeur, hauteur. */
    static int[] tab(Screen screen) {
        int[] p = WalletHud.panel(screen);
        int h = Millennium.COUNT * SLOT + 8, y = p[1] + (p[3] - h) / 2;
        List<int[]> c = new ArrayList<>();
        for (int k = 0; k < 4; k++) c.add(new int[]{p[0] - TAB_W + 1 - k * (TAB_W + 2), y, TAB_W, h});
        return firstFree(occupied(screen), c);
    }

    /** Emplacement {@code i} : x, y, côté (18, comme un emplacement d'armure). */
    static int[] slot(Screen screen, int i) {
        int[] t = tab(screen);
        return new int[]{t[0] + 4, t[1] + 4 + i * SLOT, SLOT};
    }

    /** Carré « affiché / masqué » de l'emplacement {@code i}, dans son coin en haut à droite : x, y, côté. */
    static int[] toggle(Screen screen, int i) {
        int[] c = slot(screen, i);
        return new int[]{c[0] + SLOT - 6, c[1] + 1, 5};
    }

    /** Bouton œil dans un coin libre du cadre du joueur (en haut à droite de préférence) : affiche / masque l'onglet. */
    static int[] eyeButton(Screen screen) {
        int[] p = WalletHud.panel(screen);
        return firstFree(occupied(screen), List.of(new int[]{p[0] + 64, p[1] + 9, 11, 8}, new int[]{p[0] + 27, p[1] + 9, 11, 8},
                new int[]{p[0] + 64, p[1] + 69, 11, 8}, new int[]{p[0] + 27, p[1] + 69, 11, 8}));
    }

    private static boolean tabShown() { return com.ygocraft.mod.client.ClientConfig.current().millenniumTab(); }

    private static int questTop = 4;

    /** Case des quêtes dans le coin en haut à gauche, descendue si un autre mod occupe déjà ce coin. */
    static int[] questBox() { return new int[]{4, questTop, QUEST_BOX}; }

    private static void placeQuestBox(Screen screen) {
        List<int[]> taken = occupied(screen);
        questTop = 4;
        for (int k = 0; k < 6 && !free(taken, new int[]{4, questTop, QUEST_BOX, QUEST_BOX}); k++) questTop += QUEST_BOX + 4;
    }

    static int[] questRow(int i) { return new int[]{4, questTop + QUEST_BOX + 4 + 14 + i * ROW_H, PANEL_W, ROW_H - 2}; }

    private static boolean in(int[] r, double x, double y) { return x >= r[0] && y >= r[1] && x < r[0] + r[2] && y < r[1] + (r.length > 3 ? r[3] : r[2]); }

    private static boolean inSlot(Screen s, int i, double x, double y) { return in(slot(s, i), x, y); }

    // ------------------------------------------------------------------ clics

    /** Nos zones, hors du panneau de Minecraft : un relâchement laissé à l'inventaire y jetterait la pile tenue. */
    private static boolean ours(Screen screen, double x, double y) {
        if (in(eyeButton(screen), x, y) || (tabShown() && in(tab(screen), x, y))) return true;
        List<Item> revealed = ClientMillennium.revealed();
        if (revealed.isEmpty()) return false;
        if (in(questBox(), x, y)) return true;
        if (!questsOpen) return false;
        int[] last = questRow(revealed.size() - 1);
        return x >= last[0] && x < last[0] + last[2] && y >= questBox()[1] && y < last[1] + last[3];
    }

    private static boolean allowClick(Screen screen, MouseButtonEvent event) {
        double x = event.x(), y = event.y();
        if (in(eyeButton(screen), x, y)) {
            var cfg = com.ygocraft.mod.client.ClientConfig.current();
            com.ygocraft.mod.client.ClientConfig.save(cfg.withMillenniumTab(!cfg.millenniumTab()));
            ClientFx.click();
            return false;
        }
        List<Item> revealed = ClientMillennium.revealed();
        if (!revealed.isEmpty() && in(questBox(), x, y)) { questsOpen = !questsOpen; ClientFx.click(); return false; }
        if (questsOpen && !revealed.isEmpty()) {
            for (int row = 0; row < revealed.size(); row++) {
                Item item = revealed.get(row);
                if (!in(questRow(row), x, y)) continue;
                if (ClientMillennium.claimable(item)) {
                    YgoClientNetworking.send(new Message.MillenniumAction(Message.MillenniumOp.CLAIM, item.ordinal()));
                    ClientFx.click();
                }
                return false;
            }
            int[] r = questRow(revealed.size() - 1);
            if (x < r[0] + r[2] && y < r[1] + r[3]) return false;      // clic dans la liste : rien derrière
        }
        for (int slot = 0; tabShown() && slot < Millennium.COUNT; slot++) {
            Item item = ClientMillennium.itemAt(slot);
            boolean secret = !ClientMillennium.unlocked(item) && !ClientMillennium.equipped(item);
            if (!secret && in(toggle(screen, slot), x, y)) {
                YgoClientNetworking.send(new Message.MillenniumAction(Message.MillenniumOp.TOGGLE_VISIBLE, item.ordinal()));
                ClientFx.click();
                return false;
            }
            if (inSlot(screen, slot, x, y)) {
                YgoClientNetworking.send(new Message.MillenniumAction(Message.MillenniumOp.SLOT_CLICK, slot));
                return false;
            }
        }
        return !(tabShown() && in(tab(screen), x, y));              // bord de l'onglet : rien ne tombe non plus
    }

    // ------------------------------------------------------------------ dessin

    private static void draw(Screen screen, GuiGraphicsExtractor g, int mx, int my, float pt) {
        if (!ClientMillennium.known()) return;
        Font font = Minecraft.getInstance().font;
        g.nextStratum();
        drawEye(g, screen, in(eyeButton(screen), mx, my));
        if (tabShown()) {
            drawTab(g, screen);
            for (int slot = 0; slot < Millennium.COUNT; slot++) drawSlot(g, screen, slot);
        }
        List<Item> revealed = ClientMillennium.revealed();
        if (!revealed.isEmpty()) {                                     // quêtes secrètes : rien avant la première réussite
            drawQuestBox(g, font);
            if (questsOpen) drawQuests(g, font, mx, my, revealed);
        }
        // infobulle d'une bulle survolée
        if (in(eyeButton(screen), mx, my)) {
            tooltip(g, screen, font, mx, my, List.of(Component.translatable(tabShown() ? "ygocraft.millennium.tab_hide" : "ygocraft.millennium.tab_show")));
            return;
        }
        for (int slot = 0; tabShown() && slot < Millennium.COUNT; slot++) {
            Item item = ClientMillennium.itemAt(slot);
            boolean secret = !ClientMillennium.unlocked(item) && !ClientMillennium.equipped(item);
            if (!secret && in(toggle(screen, slot), mx, my)) {
                tooltip(g, screen, font, mx, my, List.of(Component.translatable(ClientMillennium.shownBehind(item)
                        ? "ygocraft.millennium.show" : "ygocraft.millennium.hide")));
                return;
            }
            if (inSlot(screen, slot, mx, my)) {
                tooltip(g, screen, font, mx, my, describe(item));
                return;
            }
        }
    }

    private static List<Component> describe(Item item) {
        List<Component> lines = new ArrayList<>();
        if (!ClientMillennium.unlocked(item) && !ClientMillennium.equipped(item)) {   // encore secret
            lines.add(Component.literal("???").withStyle(s -> s.withColor(0x888888)));
            return lines;
        }
        lines.add(Component.translatable("item.ygocraft." + item.id).withStyle(s -> s.withColor(0xFFD54F)));
        lines.add(Component.translatable("ygocraft.millennium.effect." + item.effect.name().toLowerCase(Locale.ROOT))
                .withStyle(s -> s.withColor(0x8FE3FF)));
        lines.add(Component.translatable("ygocraft.millennium.stat." + item.stat.name().toLowerCase(Locale.ROOT))
                .withStyle(s -> s.withColor(0xBBBBBB)));
        if (ClientMillennium.equipped(item))
            lines.add(Component.translatable(ClientMillennium.charged(item) ? "ygocraft.millennium.active" : "ygocraft.millennium.uncharged")
                    .withStyle(s -> s.withColor(ClientMillennium.charged(item) ? 0x7CFC8A : 0xF59BCB)));
        lines.add(Component.translatable("ygocraft.millennium.slot_hint").withStyle(s -> s.withColor(0x888888)));
        if (ClientMillennium.allActive()) lines.add(Component.translatable("ygocraft.millennium.all_seven").withStyle(s -> s.withColor(0x7CFC8A)));
        return lines;
    }


    private static void circle(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int w = (int) Math.round(Math.sqrt(r * r - dy * dy + 0.5 * r));
            g.fill(cx - w, cy + dy, cx + w, cy + dy + 1, color);
        }
    }

    /** Petit œil (amande + pupille), doré si l'onglet est affiché, gris sinon. */
    private static void drawEye(GuiGraphicsExtractor g, Screen screen, boolean hover) {
        int[] e = eyeButton(screen);
        int x = e[0], y = e[1];
        boolean on = tabShown();
        int line = on ? (hover ? GOLD_LIGHT : GOLD) : (hover ? 0xFFB0B0B0 : 0xFF7A7A7A), iris = on ? 0xFF1B1430 : 0xFF3A3A3A;
        g.fill(x + 3, y, x + 8, y + 1, line);                         // paupière haute
        g.fill(x + 1, y + 1, x + 3, y + 2, line);
        g.fill(x + 8, y + 1, x + 10, y + 2, line);
        g.fill(x, y + 2, x + 1, y + 4, line);                          // coins
        g.fill(x + 10, y + 2, x + 11, y + 4, line);
        g.fill(x + 1, y + 4, x + 3, y + 5, line);                      // paupière basse
        g.fill(x + 8, y + 4, x + 10, y + 5, line);
        g.fill(x + 3, y + 5, x + 8, y + 6, line);
        g.fill(x + 1, y + 2, x + 10, y + 4, on ? 0xFFF3E6C4 : 0xFFBDBDBD);   // blanc de l'œil
        g.fill(x + 1, y + 2, x + 3, y + 4, on ? 0xFFF3E6C4 : 0xFFBDBDBD);
        g.fill(x + 4, y + 1, x + 7, y + 5, iris);                      // iris
        g.fill(x + 5, y + 2, x + 6, y + 3, on ? 0xFFFFD54F : 0xFF9A9A9A);    // reflet
        g.fill(x + 5, y + 6, x + 6, y + 8, line);                      // larme de l'oudjat
    }

    /** Onglet au style des panneaux de Minecraft (gris clair, bord noir, biseau clair / sombre). */
    private static void drawTab(GuiGraphicsExtractor g, Screen screen) {
        int[] t = tab(screen);
        int x = t[0], y = t[1], w = t[2], h = t[3];
        g.fill(x + 1, y, x + w - 1, y + h, 0xFF000000);              // bord noir aux coins coupés
        g.fill(x, y + 1, x + w, y + h - 1, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFC6C6C6);      // fond
        g.fill(x + 1, y + 1, x + w - 3, y + 3, 0xFFFFFFFF);          // lumière en haut / à gauche
        g.fill(x + 1, y + 1, x + 3, y + h - 3, 0xFFFFFFFF);
        g.fill(x + 3, y + h - 3, x + w - 1, y + h - 1, 0xFF555555);  // ombre en bas / à droite
        g.fill(x + w - 3, y + 3, x + w - 1, y + h - 1, 0xFF555555);
    }

    private static void drawSlot(GuiGraphicsExtractor g, Screen screen, int slot) {
        Item item = ClientMillennium.itemAt(slot);
        int[] c = slot(screen, slot);
        int x = c[0], y = c[1], n = c[2];
        g.fill(x, y, x + n, y + n, 0xFF8B8B8B);                      // emplacement creusé, comme l'armure
        g.fill(x, y, x + n - 1, y + 1, 0xFF373737);
        g.fill(x, y, x + 1, y + n - 1, 0xFF373737);
        g.fill(x + 1, y + n - 1, x + n, y + n, 0xFFFFFFFF);
        g.fill(x + n - 1, y + 1, x + n, y + n, 0xFFFFFFFF);
        boolean eq = ClientMillennium.equipped(item);
        if (!eq && !ClientMillennium.unlocked(item)) return;          // secret : emplacement vide, sans silhouette ni carré
        g.item(new ItemStack(YgoItems.MILLENNIUM[item.ordinal()]), x + 1, y + 1);
        g.nextStratum();
        if (!eq) g.fill(x + 1, y + 1, x + n - 1, y + n - 1, 0xB08B8B8B);   // vide : silhouette grisée
        else if (!ClientMillennium.charged(item)) {                    // déchargé : terne + point d'Orichalque
            g.fill(x + 1, y + 1, x + n - 1, y + n - 1, 0x608B8B8B);
            g.fill(x + 2, y + n - 5, x + 5, y + n - 2, 0xFFE86EB4);
            g.fill(x + 2, y + n - 5, x + 3, y + n - 4, 0xFFFFF0FA);
        }
        int[] t = toggle(screen, slot);
        g.fill(t[0] - 1, t[1] - 1, t[0] + t[2] + 1, t[1] + t[2] + 1, 0xFF202020);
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

    private static void drawQuests(GuiGraphicsExtractor g, Font font, int mx, int my, List<Item> revealed) {
        int[] first = questRow(0), last = questRow(revealed.size() - 1);
        int x = first[0], top = first[1] - 14, bottom = last[1] + last[3] + 3;
        g.nextStratum();
        Theme.panel(g, new com.ygocraft.mod.client.duel.DuelLayout.Rect(x - 2, top - 3, PANEL_W + 4, bottom - top + 6), true);
        g.text(font, Component.translatable("ygocraft.millennium.quests"), x + 5, top + 3, Theme.GOLD, true);
        for (int row = 0; row < revealed.size(); row++) {
            Item item = revealed.get(row);
            int[] r = questRow(row);
            boolean ready = ClientMillennium.claimable(item), done = ClientMillennium.claimed(item);
            int bg = ready ? (in(r, mx, my) ? 0x6050C060 : 0x4040A050) : 0x22FFFFFF;
            g.fill(r[0] + 2, r[1], r[0] + r[2] - 2, r[1] + r[3], bg);
            g.item(new ItemStack(YgoItems.MILLENNIUM[item.ordinal()]), r[0] + 4, r[1] + 3);
            int tx = r[0] + 23, tw = r[2] - 26;
            g.text(font, Component.translatable("item.ygocraft." + item.id), tx, r[1] + 1, done ? Theme.DIM : Theme.GOLD, false);
            small(g, font, Component.translatable("ygocraft.millennium.stat." + item.stat.name().toLowerCase(Locale.ROOT)),
                    tx, r[1] + 10, Theme.TEXT);
            // état (prêt / réclamé) ; aucune progression : les quêtes sont secrètes
            int bw = tw - 2, by = r[1] + r[3] - 6;
            g.fill(tx, by, tx + bw, by + 6, ready ? 0xFF3FA552 : 0xFF5E5E5E);
            Component status = done ? Component.translatable("ygocraft.millennium.claimed_short")
                    : Component.translatable("ygocraft.millennium.quest_ready");
            int sw = (int) (font.width(status) * 0.75f);
            g.nextStratum();
            small(g, font, status, tx + (bw - sw) / 2, by, 0xFFFFFFFF);
        }
    }

    private static void small(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.75f, 0.75f);
        g.text(font, text, 0, 0, color, true);
        g.pose().popMatrix();
    }

    private static void tooltip(GuiGraphicsExtractor g, Screen s, Font font, int mx, int my, List<Component> lines) {
        int w = 0;
        for (Component c : lines) w = Math.max(w, font.width(c));
        int h = lines.size() * 10 + 6, x = mx + 12, y = my - 4;
        if (x + w + 8 > s.width) x = Math.max(2, mx - w - 16);
        if (y + h > s.height) y = s.height - h - 2;
        g.nextStratum();
        g.fill(x, y, x + w + 8, y + h, INK);
        g.outline(x, y, w + 8, h, GOLD_DARK);
        for (int i = 0; i < lines.size(); i++) g.text(font, lines.get(i), x + 4, y + 4 + i * 10, 0xFFFFFFFF, true);
    }
}
