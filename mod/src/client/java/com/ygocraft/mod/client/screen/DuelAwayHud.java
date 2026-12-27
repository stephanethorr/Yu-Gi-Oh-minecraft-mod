package com.ygocraft.mod.client.screen;

import com.ygocraft.mod.client.api.Theme;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.mod.client.image.ClientImages;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * « Retour à la réalité » : pendant un duel, la touche « Défier » (R par défaut) ferme l'écran de duel SANS arrêter ni
 * mettre en pause le duel — le joueur peut se déplacer. Un bandeau discret en haut de l'écran rappelle le duel en
 * cours (et clignote quand c'est à lui d'agir), avec un petit terrain semi-transparent ; la même touche remet le
 * joueur dans le duel, là où il en était. Tant qu'il est « dans la réalité », l'écran ne se rouvre pas tout seul
 * (sauf à la fin du duel, pour le résultat).
 */
public final class DuelAwayHud {
    private DuelAwayHud() {}

    private static boolean away;

    public static void init() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("ygocraft", "duel_away"), DuelAwayHud::render);
        // écran de duel ouvert (surtout avec le fond transparent) : la barre d'objets, les cœurs, la nourriture,
        // l'expérience et le chat de Minecraft ne passent plus par-dessus la main et le terrain
        for (Identifier id : new Identifier[]{VanillaHudElements.CROSSHAIR, VanillaHudElements.HOTBAR, VanillaHudElements.HEALTH_BAR, VanillaHudElements.ARMOR_BAR,
                VanillaHudElements.FOOD_BAR, VanillaHudElements.AIR_BAR, VanillaHudElements.MOUNT_HEALTH, VanillaHudElements.INFO_BAR,
                VanillaHudElements.EXPERIENCE_LEVEL, VanillaHudElements.HELD_ITEM_TOOLTIP, VanillaHudElements.MOB_EFFECTS,
                VanillaHudElements.CHAT, VanillaHudElements.OVERLAY_MESSAGE, VanillaHudElements.BOSS_BAR, VanillaHudElements.SCOREBOARD})
            HudElementRegistry.replaceElement(id, original -> (g, dt) -> {
                if (!(Minecraft.getInstance().gui.screen() instanceof DuelScreen)) original.extractRenderState(g, dt);
            });
    }

    /** Un duel (joueur ou spectateur) est en cours côté client. */
    public static boolean duelActive() {
        var d = com.ygocraft.mod.client.network.YgoClientNetworking.DUEL;
        return d.duelId() != null && d.closed() == null && d.view() != null;
    }

    public static boolean away() { return away; }

    /** L'écran de duel peut-il se rouvrir tout seul (le joueur doit agir) ? Pas s'il est parti « dans la réalité ». */
    public static boolean autoReopen() { return !away; }

    /** Nouveau duel / fin du duel : on revient à l'écran de duel. */
    public static void reset() { away = false; }

    /** Touche pressée dans l'écran de duel : on le ferme, le duel continue. */
    public static void leave(Minecraft mc) {
        away = true;
        mc.gui.setScreen(null);
    }

    /** Touche pressée hors de l'écran pendant un duel : on y retourne. */
    public static void resume(Minecraft mc) {
        away = false;
        mc.gui.setScreen(new DuelScreen());
    }

    private static void render(GuiGraphicsExtractor g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !duelActive() || mc.gui.screen() instanceof DuelScreen) return;
        var duel = com.ygocraft.mod.client.network.YgoClientNetworking.DUEL;
        DuelView v = duel.view();
        int sw = mc.getWindow().getGuiScaledWidth();
        var font = mc.font;
        Message.DuelPrompt p = duel.prompt();
        boolean mustAct = !duel.isSpectator() && p != null && p.kind() != Message.PromptKind.WAIT && p.kind() != Message.PromptKind.OVER;
        Component key = com.ygocraft.mod.client.challenge.ChallengeKeys.challenge.getTranslatedKeyMessage();
        Component bar = Component.translatable(mustAct ? "ygocraft.ui.away.your_turn" : "ygocraft.ui.away.bar", key);
        int bw = font.width(bar) + 12, bx = (sw - bw) / 2, by = 3;
        boolean blink = mustAct && (System.currentTimeMillis() / 400) % 2 == 0;
        g.fill(bx, by, bx + bw, by + 12, 0xC01C1512);
        g.outline(bx, by, bw, 12, blink ? Theme.GOLD : Theme.GOLD_DARK);
        g.text(font, bar, bx + 6, by + 2, mustAct ? Theme.GOLD : Theme.TEXT, true);
        drawMiniField(g, font, v, duel.bottomPlayer(), sw / 2, by + 16);
    }

    /** Petit terrain semi-transparent : Magies/Pièges et monstres adverses, puis les miens, et les LP. */
    private static void drawMiniField(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, DuelView v, int me, int cx, int top) {
        int cw = 11, ch = 16, gap = 2, cols = 5;
        int fw = cols * (cw + gap) - gap, x0 = cx - fw / 2;
        int rowH = ch + gap, fh = 4 * rowH + 4;
        Theme.sprite(g, "table_glass", x0 - 6, top, fw + 12, fh);
        int opp = 1 - me;
        ZoneType[] zones = {ZoneType.SPELL_TRAP_ZONE, ZoneType.MONSTER_ZONE, ZoneType.MONSTER_ZONE, ZoneType.SPELL_TRAP_ZONE};
        int[] owners = {opp, opp, me, me};
        for (int row = 0; row < 4; row++) {
            int y = top + 2 + row * rowH + (row >= 2 ? 2 : 0);
            for (int col = 0; col < cols; col++) {
                int x = x0 + col * (cw + gap);
                // l'adversaire est vu de face : ses zones sont dans l'ordre inverse
                int seq = owners[row] == opp ? cols - 1 - col : col;
                CardView card = find(v, owners[row], zones[row], seq);
                if (card == null) { g.outline(x, y, cw, ch, 0x60F3E3BD); continue; }
                boolean defense = card.position() == BattlePosition.FACE_UP_DEFENSE || card.position() == BattlePosition.FACE_DOWN_DEFENSE;
                int w = defense ? ch : cw, h = defense ? cw : ch;
                int dx = x + (cw - w) / 2, dy = y + (ch - h) / 2;
                var tex = card.hidden() || !card.faceUp() ? null : ClientImages.small(card.cardId());
                if (tex != null && !defense)
                    g.blit(RenderPipelines.GUI_TEXTURED, tex.id(), dx, dy, 0f, 0f, w, h, tex.width(), tex.height(), tex.width(), tex.height());
                else g.fill(dx, dy, dx + w, dy + h, card.faceUp() ? 0xC0C08A3A : 0xC07A4A22);
                g.outline(dx, dy, w, h, owners[row] == me ? 0xA04FC3F7 : 0xA0FF6B6B);
            }
        }
        // LP de chaque camp, à gauche du terrain
        int lpOpp = v.lifePoints().size() > opp ? v.lifePoints().get(opp) : 0, lpMe = v.lifePoints().size() > me ? v.lifePoints().get(me) : 0;
        String a = Integer.toString(lpOpp), b = Integer.toString(lpMe);
        g.text(font, a, x0 - 8 - font.width(a), top + 2 + rowH / 2, 0xFFFF8A80, true);
        g.text(font, b, x0 - 8 - font.width(b), top + 2 + 2 * rowH + 2 + rowH / 2, 0xFF80D8FF, true);
    }

    private static CardView find(DuelView v, int controller, ZoneType zone, int seq) {
        for (CardView c : v.cards()) if (c.controller() == controller && c.zone() == zone && c.sequence() == seq) return c;
        return null;
    }
}
