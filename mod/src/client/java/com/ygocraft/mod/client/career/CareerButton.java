package com.ygocraft.mod.client.career;

import com.ygocraft.mod.client.api.Theme;
import com.ygocraft.mod.client.duel.DuelLayout.Rect;
import com.ygocraft.mod.client.screen.WalletHud;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

/** Bouton « coupe » de l'inventaire de survie, au-dessus du panneau (la place de gauche, x + 0, est au tutoriel) : ouvre la carrière solo. */
public final class CareerButton {
    private CareerButton() {}

    private static final int W = 20, H = 20;

    public static void init() {
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!(screen instanceof InventoryScreen)) return;
            Component name = Component.translatable("ygocraft.career.title");
            Button button = new Button(0, 0, W, H, name,
                    b -> mc.player.connection.sendCommand("ygo career"), s -> s.get()) {
                @Override
                protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
                    Theme.buttonBack(g, new Rect(getX(), getY(), getWidth(), getHeight()), Theme.Style.STD, true, isHoveredOrFocused());
                    Theme.sprite(g, "career", getX() + 2, getY() + 2, 16, 16);
                }
            };
            button.setTooltip(Tooltip.create(name));           // l'image seule : le nom au survol
            place(button, screen);
            Screens.getWidgets(screen).add(button);
            // hors du panneau : un relâchement laissé à l'inventaire y jetterait la pile tenue
            ScreenMouseEvents.allowMouseRelease(screen).register((s, e) -> !button.isMouseOver(e.x(), e.y()));
            // le livre de recettes décale le panneau : le bouton le suit
            ScreenEvents.beforeExtract(screen).register((s, g, mx, my, pt) -> place(button, s));
        });
    }

    private static void place(Button button, net.minecraft.client.gui.screens.Screen screen) {
        int[] p = WalletHud.panel(screen);
        button.setPosition(p[0] + 24, p[1] - 22);
    }
}
