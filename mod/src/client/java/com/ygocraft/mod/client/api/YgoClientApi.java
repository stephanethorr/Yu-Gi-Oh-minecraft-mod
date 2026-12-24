package com.ygocraft.mod.client.api;

import com.ygocraft.mod.client.ClientConfig;
import com.ygocraft.mod.client.data.ClientBanlist;
import com.ygocraft.mod.client.data.ClientCardData;
import com.ygocraft.mod.client.duel.DuelLayout;
import com.ygocraft.mod.client.image.ClientImages;
import com.ygocraft.mod.client.screen.CardDetailPanel;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

/** API client pour les add-ons. Thread de rendu (dessin d'un écran ou du HUD). */
public final class YgoClientApi {
    private YgoClientApi() {}

    private static long lastUpload;

    /** Dessine l'illustration en cache, ou le cadre de secours pendant le chargement (aucun accès réseau ici). */
    public static void drawCard(GuiGraphicsExtractor g, long cardId, int x, int y, int width, int height) {
        upload();
        draw(g, ClientImages.art(cardId), cardId, x, y, width, height);
    }

    /**
     * Dessine la carte entière (cadre, nom, texte), comme le classeur et la boutique, ou le cadre de secours pendant le
     * chargement. Le rapport largeur / hauteur attendu est 59:86. Au-delà de 168 pixels d'écran de large, le grand scan
     * (421 × 614), jamais pixellisé, est utilisé dès qu'il est prêt. L'image est le scan du site d'images (anglais par défaut), comme sur
     * les écrans de YGOCraft : la langue des cartes du joueur ne vaut que pour le nom du cadre de secours.
     */
    public static void drawFullCard(GuiGraphicsExtractor g, long cardId, int x, int y, int width, int height) {
        upload();
        ClientImages.CardTexture tex = width * Minecraft.getInstance().getWindow().getGuiScale() > 168 ? ClientImages.large(cardId) : null;
        draw(g, tex != null ? tex : ClientImages.small(cardId), cardId, x, y, width, height);
    }

    /**
     * Fiche de la carte, la même que dans le classeur et le constructeur de deck : illustration, nom, ATK/DEF, Niveau,
     * Attribut, Type et texte complet, dans la langue de cartes du joueur. Dessinée par-dessus ce qui est déjà à l'écran
     * (à appeler en dernier). Largeur conseillée : 150 au moins ; hauteur : 200 au moins (unités GUI).
     * @param scroll décalage vertical gardé par l'appelant (molette : 12 par cran), à remettre à 0 quand la carte change
     * @return défilement maximal (0 si tout tient) : borner {@code scroll} entre 0 et cette valeur
     */
    public static int drawCardDetail(GuiGraphicsExtractor g, long cardId, int x, int y, int width, int height, int scroll) {
        upload();
        g.nextStratum();                                             // sinon les textes de l'écran passent devant
        int ban = ClientBanlist.limit(cardId);                       // statut dans la liste du serveur, comme dans le classeur
        var status = ban < 0 ? null : Component.translatable("ygocraft.binder.banlist." + ban)
                .withStyle(ban == 2 ? ChatFormatting.GOLD : ChatFormatting.RED);
        return CardDetailPanel.draw(g, Minecraft.getInstance().font, new DuelLayout.Rect(x, y, width, height), cardId, scroll, status);
    }

    private static void upload() {
        long now = System.nanoTime();
        if (now - lastUpload > 5_000_000) {                      // uploads GPU bornés : environ une fois par image
            lastUpload = now;
            ClientImages.get().tickRenderThread();
            ClientImages.tickLarge();
        }
    }

    private static void draw(GuiGraphicsExtractor g, ClientImages.CardTexture tex, long cardId, int x, int y, int width, int height) {
        if (tex != null) {
            g.blit(RenderPipelines.GUI_TEXTURED, tex.id(), x, y, 0f, 0f, width, height,
                    tex.width(), tex.height(), tex.width(), tex.height());
            return;
        }
        var font = Minecraft.getInstance().font;
        g.fill(x, y, x + width, y + height, 0xFF6B5A3A);
        g.outline(x, y, width, height, 0xFF000000);
        if (width > 8 && height > 10) g.text(font, font.plainSubstrByWidth(cardName(cardId), width - 4), x + 2, y + 2, 0xFFFFFFFF, false);
    }

    /** Nom de la carte dans la langue du joueur ; son identifiant si elle est inconnue. */
    public static String cardName(long cardId) {
        var info = ClientCardData.get(cardId, ClientConfig.cardLanguage());
        return info == null ? Long.toString(cardId) : info.name();
    }
}
