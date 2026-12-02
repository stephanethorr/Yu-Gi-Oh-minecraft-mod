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

    private final java.util.List<com.ygocraft.mod.client.screen.DiskFrame.Box> boxes = new java.util.ArrayList<>();
    private com.ygocraft.mod.client.duel.DuelLayout.Rect frame = new com.ygocraft.mod.client.duel.DuelLayout.Rect(0, 0, 0, 0);

    /** Cadre Duel Disk : titre « Défier X », question, Duel / Échange, puis Annuler. */
    @Override
    protected void init() {
        boxes.clear();
        Component title = Component.translatable("ygocraft.challenge.choice_title", targetName);
        int w = com.ygocraft.mod.client.screen.DiskFrame.width(width, Math.max(240, font.width(title) + 40));
        int inner = w - 2 * com.ygocraft.mod.client.screen.DiskFrame.PAD, half = (inner - 8) / 2;
        int h = com.ygocraft.mod.client.screen.DiskFrame.TITLE_H + 8 + 10 + 8 + 20 + 6 + 20 + com.ygocraft.mod.client.screen.DiskFrame.PAD;
        frame = new com.ygocraft.mod.client.duel.DuelLayout.Rect((width - w) / 2, Math.max(8, (height - h) / 2), w, h);
        int x = frame.x() + com.ygocraft.mod.client.screen.DiskFrame.PAD, y = frame.y() + com.ygocraft.mod.client.screen.DiskFrame.TITLE_H + 8;
        boxes.add(new com.ygocraft.mod.client.screen.DiskFrame.Box("question", new com.ygocraft.mod.client.duel.DuelLayout.Rect(x, y, inner, 9)));
        y += 18;
        Component duel = Component.translatable("ygocraft.challenge.duel"), trade = Component.translatable("ygocraft.challenge.trade"),
                cancel = Component.translatable("gui.cancel");
        addRenderableWidget(Button.builder(duel, b -> choose(Message.ChallengeKind.DUEL)).bounds(x, y, half, 20).build());
        addRenderableWidget(Button.builder(trade, b -> choose(Message.ChallengeKind.TRADE)).bounds(x + inner - half, y, half, 20).build());
        boxes.add(new com.ygocraft.mod.client.screen.DiskFrame.Box("duel", new com.ygocraft.mod.client.duel.DuelLayout.Rect(x, y, half, 20), duel));
        boxes.add(new com.ygocraft.mod.client.screen.DiskFrame.Box("echange", new com.ygocraft.mod.client.duel.DuelLayout.Rect(x + inner - half, y, half, 20), trade));
        y += 26;
        int cw = Math.min(inner, 100), cxx = frame.x() + (w - cw) / 2;
        addRenderableWidget(Button.builder(cancel, b -> onClose()).bounds(cxx, y, cw, 20).build());
        boxes.add(new com.ygocraft.mod.client.screen.DiskFrame.Box("annuler", new com.ygocraft.mod.client.duel.DuelLayout.Rect(cxx, y, cw, 20), cancel));
    }

    /** Tests client : défauts de mise en page (chevauchements, débordements). */
    public java.util.List<String> testLayoutProblems() {
        return com.ygocraft.mod.client.screen.DiskFrame.problems(font, width, height, frame, boxes);
    }

    /** Envoie le défi (aussi utilisé par les tests). */
    public void choose(Message.ChallengeKind kind) {
        ChallengeKeys.send(new Message.ChallengeRequest(targetUuid, kind));
        onClose();
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        com.ygocraft.mod.client.screen.DiskFrame.draw(g, font, frame, Component.translatable("ygocraft.challenge.choice_title", targetName));
        g.centeredText(font, Component.literal(font.plainSubstrByWidth(Component.translatable("ygocraft.challenge.choice_hint").getString(),
                        frame.w() - 2 * com.ygocraft.mod.client.screen.DiskFrame.PAD)),
                frame.x() + frame.w() / 2, frame.y() + com.ygocraft.mod.client.screen.DiskFrame.TITLE_H + 8, com.ygocraft.mod.client.screen.DiskFrame.DIM);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }
}
