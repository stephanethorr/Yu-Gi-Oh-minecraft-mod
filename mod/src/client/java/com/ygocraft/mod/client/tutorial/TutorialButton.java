package com.ygocraft.mod.client.tutorial;

import com.ygocraft.mod.client.api.Theme;
import com.ygocraft.mod.client.screen.WalletHud;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

/**
 * Bouton image (sans texte) des duels guidés, au-dessus du coin gauche de l'inventaire de survie : présent tant qu'une
 * leçon reste à réussir ; un clic lance la suivante. Les autres boutons d'inventaire se placent à sa droite (tous les 24 px).
 */
public final class TutorialButton {
    private TutorialButton() {}

    private static final int SIZE = 20;
    private static volatile boolean pending;

    public static void set(boolean value) { pending = value; }

    public static void init() {
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> pending = false);
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!(screen instanceof InventoryScreen) || !pending) return;
            // le libellé n'est pas dessiné (narrateur seulement)
            Button button = new Button.Plain(0, 0, SIZE, SIZE, Component.translatable("ygocraft.tutorial.button"), b -> {
                var player = Minecraft.getInstance().player;
                if (player == null) return;
                player.closeContainer();
                player.connection.sendCommand("ygo tutorial next");
            }, narration -> narration.get()) {
                @Override
                protected void extractContents(net.minecraft.client.gui.GuiGraphicsExtractor g, int mx, int my, float pt) {
                    Theme.buttonBack(g, new com.ygocraft.mod.client.duel.DuelLayout.Rect(getX(), getY(), SIZE, SIZE),
                            Theme.Style.STD, true, isHoveredOrFocused());
                    Theme.sprite(g, "icon_tutorial", getX() + 2, getY() + 2, 16, 16);
                }
            };
            place(button, screen);
            Screens.getWidgets(screen).add(button);
            // le livre de recettes décale le panneau : on suit
            ScreenEvents.beforeExtract(screen).register((s, g, mx, my, pt) -> place(button, s));
            // hors du panneau, un relâchement laissé à l'inventaire jetterait la pile tenue
            ScreenMouseEvents.allowMouseRelease(screen).register((s, e) -> !button.isMouseOver(e.x(), e.y()));
        });
    }

    private static void place(Button button, net.minecraft.client.gui.screens.Screen screen) {
        int[] p = WalletHud.panel(screen);
        button.setPosition(p[0], p[1] - SIZE - 2);
    }
}
