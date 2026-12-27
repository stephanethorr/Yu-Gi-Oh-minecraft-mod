package com.ygocraft.mod.client.screen;

import com.ygocraft.mod.client.api.Theme;
import com.ygocraft.mod.client.data.ClientCardData;
import com.ygocraft.mod.client.data.ClientCardData.CardInfo;
import com.ygocraft.mod.client.duel.DuelLayout.Rect;
import com.ygocraft.mod.client.image.ClientImages;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Panneau de détail d'une carte (Classeur, éditeur de deck, boutique) : illustration, nom, ATK/DEF, Niveau, Attribut,
 * Type, texte complet et une ligne d'information libre (rareté, nombre possédé…). Défilable : l'appelant garde le
 * décalage et reçoit la hauteur maximale de défilement.
 */
public final class CardDetailPanel {
    private CardDetailPanel() {}

    static final int TEXT = Theme.TEXT, DIM = Theme.DIM, GOLD = Theme.GOLD;

    /**
     * Dessine le détail de {@code cardId} dans {@code p}, décalé de {@code scroll} pixels.
     * @param extra lignes supplémentaires sous le type (peut être null)
     * @return défilement maximal utile (0 si tout tient)
     */
    public static int draw(GuiGraphicsExtractor g, Font font, Rect p, long cardId, int scroll, Component extra) {
        Theme.panel(g, p, false);
        CardInfo info = ClientCardData.get(cardId, com.ygocraft.mod.client.ClientConfig.cardLanguage());
        if (info == null) return 0;
        g.enableScissor(p.x() + 3, p.y() + 4, p.x() + p.w() - 3, p.y() + p.h() - 4);
        int top = p.y() - scroll;
        int artH = Math.min(p.w() - 16, p.h() / 2);
        ClientImages.CardTexture art = ClientImages.art(cardId);
        if (art != null) {
            int w = Math.min(p.w() - 16, artH * art.width() / Math.max(1, art.height()));
            int ax = p.x() + (p.w() - w) / 2;
            g.fill(ax - 1, top + 6, ax + w + 1, top + 8 + artH, Theme.GOLD_DARK);
            g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, art.id(), ax, top + 7, 0f, 0f,
                    w, artH, art.width(), art.height(), art.width(), art.height());
        }
        int x = p.x() + 6, w = p.w() - 14;
        int y = top + 12 + artH;
        y = wrap(g, font, Component.literal(info.name()), x, y, w, GOLD) + 2;
        if (info.isMonster()) {
            y = wrap(g, font, Component.literal("ATK ").withColor(0xFF7A5C).append(Component.literal(info.atk() + "  ").withColor(Theme.TEXT & 0xFFFFFF))
                    .append(Component.literal("DEF ").withColor(0x6CB8FF)).append(Component.literal(String.valueOf(info.def())).withColor(Theme.TEXT & 0xFFFFFF)),
                    x, y, w, TEXT) + 2;
            y = wrap(g, font, Component.translatable("xyz".equals(info.subtype()) ? "ygocraft.ui.rank" : "ygocraft.ui.level", info.level()).append(" ").append(trait("attribute", info.attribute())).append(" ")
                    .append(trait("race", info.race())).append(" [").append(subtype(info)).append("]").append(info.tuner()
                    ? Component.literal(" ").append(Component.translatable("ygocraft.ability.tuner")) : Component.empty()), x, y, w, DIM) + 2;
        } else {
            y = wrap(g, font, subtype(info), x, y, w, DIM) + 2;
        }
        if (extra != null) y = wrap(g, font, extra, x, y, w, GOLD) + 2;
        y = wrap(g, font, Component.literal(info.text()), x, y + 2, w, TEXT) + 4;
        g.disableScissor();
        int max = Math.max(0, y + scroll - (p.y() + p.h() - 4));
        Theme.scrollbar(g, p.x() + p.w() - 7, p.y() + 5, p.h() - 10, Math.min(scroll, max), p.h(), p.h() + max);
        return max;
    }

    private static int wrap(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int width, int color) {
        g.textWithWordWrap(font, text, x, y, width, color);
        return y + font.split(text, width).size() * font.lineHeight;
    }

    /** Attribut ou Type traduit (jamais « beast_warrior » brut à l'écran). */
    static net.minecraft.network.chat.MutableComponent trait(String kind, String value) {
        return Component.translatable("ygocraft." + kind + "." + value.toLowerCase(java.util.Locale.ROOT));
    }

    /** « Effet » pour un Monstre, « Magie (Équipement) », « Piège (Continu) ». */
    static net.minecraft.network.chat.MutableComponent subtype(ClientCardData.CardInfo info) {
        if (info.isMonster()) return Component.translatable("ygocraft.frame." + info.subtype());
        return Component.translatable("ygocraft.binder.filter." + info.kind()).append(" (")
                .append(Component.translatable("ygocraft." + info.kind() + "_type." + info.subtype())).append(")");
    }
}
