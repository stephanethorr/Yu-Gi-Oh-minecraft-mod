package com.ygocraft.mod.client.career;

import com.ygocraft.mod.client.api.Theme;
import com.ygocraft.mod.client.duel.DuelLayout.Rect;
import com.ygocraft.mod.client.screen.WalletHud;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

/** Bouton « coupe » de l'inventaire de survie, à côté du livre de recettes : ouvre la carrière solo. */
public final class CareerButton {
    private CareerButton() {}

    private static final int W = 20, H = 18;

    public static void init() {
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!(screen instanceof InventoryScreen)) return;
            Component name = Component.translatable("ygocraft.career.title");
            Button button = new Button(0, 0, W, H, name,
                    b -> mc.player.connection.sendCommand("ygo career"), s -> s.get()) {
                @Override
                protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
                    Theme.buttonBack(g, new Rect(getX(), getY(), getWidth(), getHeight()), Theme.Style.STD, true, isHoveredOrFocused());
                    Theme.sprite(g, "career", getX() + 2, getY() + 1, 16, 16);
                }
            };
            button.setTooltip(Tooltip.create(name));           // l'image seule : le nom au survol
            place(button, screen);
            Screens.getWidgets(screen).add(button);
            // le livre de recettes décale le panneau : le bouton le suit
            ScreenEvents.beforeExtract(screen).register((s, g, mx, my, pt) -> place(button, s));
        });
    }

    private static void place(Button button, net.minecraft.client.gui.screens.Screen screen) {
        int[] p = WalletHud.panel(screen);
        button.setPosition(p[0] + 128, p[1] + 61);
    }
}
