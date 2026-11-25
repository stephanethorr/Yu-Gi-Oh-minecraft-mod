package com.ygocraft.mod.client.challenge;

import com.ygocraft.core.protocol.Message;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Choix après la touche « Défier » : défier le joueur visé en duel, lui proposer un échange, ou annuler. */
public final class ChallengeChoiceScreen extends Screen {
    static final int PANEL = 0xF0141A28, BORDER = 0xFF6A4FA0, GOLD = 0xFFFFC83D, DIM = 0xFFA0A8B8;
    private final String targetName, targetUuid;

    public ChallengeChoiceScreen(String targetName, String targetUuid) {
        super(Component.translatable("ygocraft.challenge.choice_title", targetName));
        this.targetName = targetName;
        this.targetUuid = targetUuid;
    }

    @Override
    protected void init() {
        int cx = width / 2, y = height / 2 - 4;
        addRenderableWidget(Button.builder(Component.translatable("ygocraft.challenge.duel"), b -> choose(Message.ChallengeKind.DUEL))
                .bounds(cx - 104, y, 100, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("ygocraft.challenge.trade"), b -> choose(Message.ChallengeKind.TRADE))
                .bounds(cx + 4, y, 100, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose()).bounds(cx - 50, y + 26, 100, 20).build());
    }

    /** Envoie le défi (aussi utilisé par les tests). */
    public void choose(Message.ChallengeKind kind) {
        ChallengeKeys.send(new Message.ChallengeRequest(targetUuid, kind));
        onClose();
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int w = 230, h = 92, x = (width - w) / 2, y = height / 2 - 46;
        g.fill(x, y, x + w, y + h, PANEL);
        g.outline(x, y, w, h, BORDER);
        g.centeredText(font, Component.translatable("ygocraft.challenge.choice_title", targetName), width / 2, y + 8, GOLD);
        g.centeredText(font, Component.translatable("ygocraft.challenge.choice_hint"), width / 2, y + 22, DIM);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }
}
