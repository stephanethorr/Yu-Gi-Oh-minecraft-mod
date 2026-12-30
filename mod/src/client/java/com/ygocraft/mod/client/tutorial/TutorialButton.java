package com.ygocraft.mod.client.tutorial;

import com.ygocraft.mod.client.api.Theme;
import com.ygocraft.mod.client.screen.WalletHud;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Bouton image (sans texte) des duels guidés, DANS l'inventaire de survie, à droite du livre de recettes (même taille et
 * même style) : présent tant qu'une leçon reste à réussir ; un clic lance la suivante.
 */
public final class TutorialButton {
    private TutorialButton() {}

    private static final int W = 20, H = 18;                    // comme le bouton du livre de recettes
    private static volatile boolean pending;

    public static void set(boolean value) { pending = value; }

    public static void init() {
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> pending = false);
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!(screen instanceof InventoryScreen) || !pending) return;
            // le libellé n'est pas dessiné (narrateur seulement)
            Button button = new Button.Plain(0, 0, W, H, Component.translatable("ygocraft.tutorial.button"), b -> {
                var player = Minecraft.getInstance().player;
                if (player == null) return;
                player.closeContainer();
                player.connection.sendCommand("ygo tutorial next");
            }, narration -> narration.get()) {
                @Override
                protected void extractContents(net.minecraft.client.gui.GuiGraphicsExtractor g, int mx, int my, float pt) {
                    g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace(
                            isHoveredOrFocused() ? "widget/button_highlighted" : "widget/button"), getX(), getY(), W, H);
                    Theme.sprite(g, "icon_tutorial", getX() + 2, getY() + 1, 16, 16);
                }
            };
            place(button, screen);
            Screens.getWidgets(screen).add(button);
            // le livre de recettes décale le panneau : on suit
            ScreenEvents.beforeExtract(screen).register((s, g, mx, my, pt) -> place(button, s));
        });
    }

    private static void place(Button button, net.minecraft.client.gui.screens.Screen screen) {
        int[] p = WalletHud.panel(screen);
        button.setPosition(p[0] + 148, p[1] + 61);                 // x+126 : la carrière
    }
}
