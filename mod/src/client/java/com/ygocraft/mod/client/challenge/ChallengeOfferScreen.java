package com.ygocraft.mod.client.challenge;

import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.client.api.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Proposition reçue (duel ou échange) : écran avec [Accepter] / [Refuser] et le temps restant ; se ferme à l'expiration. */
public final class ChallengeOfferScreen extends Screen {
    private final Message.ChallengeOffer offer;
    private final long expiresAt;
    private final Screen previous;
    private boolean answered;

    public ChallengeOfferScreen(Message.ChallengeOffer offer, Screen previous) {
        super(Component.translatable(switch (offer.kind()) {
            case DUEL -> "ygocraft.challenge.offer_duel";
            case TAG_DUEL -> "ygocraft.challenge.offer_tag_duel";
            case TRADE -> "ygocraft.challenge.offer_trade";
        }, offer.fromName()));
        this.offer = offer;
        this.previous = previous;
        this.expiresAt = System.currentTimeMillis() + offer.seconds() * 1000L;
    }

    public Message.ChallengeOffer offer() { return offer; }

    private final java.util.List<com.ygocraft.mod.client.screen.DiskFrame.Box> boxes = new java.util.ArrayList<>();
    private com.ygocraft.mod.client.duel.DuelLayout.Rect frame = new com.ygocraft.mod.client.duel.DuelLayout.Rect(0, 0, 0, 0);
    private int textH;

    /** Cadre Duel Disk : titre (nom de l'adversaire) sur plusieurs lignes si besoin, temps restant, Accepter / Refuser. */
    @Override
    protected void init() {
        boxes.clear();
        int w = com.ygocraft.mod.client.screen.DiskFrame.width(width, Math.max(260, font.width(getTitle()) + 40));
        int inner = w - 2 * com.ygocraft.mod.client.screen.DiskFrame.PAD, half = (inner - 8) / 2;
        textH = com.ygocraft.mod.client.screen.DiskFrame.wrappedHeight(font, getTitle(), inner) + 12;
        int h = com.ygocraft.mod.client.screen.DiskFrame.TITLE_H + 8 + textH + 8 + 20 + com.ygocraft.mod.client.screen.DiskFrame.PAD;
        frame = new com.ygocraft.mod.client.duel.DuelLayout.Rect((width - w) / 2, Math.max(8, (height - h) / 2), w, h);
        int x = frame.x() + com.ygocraft.mod.client.screen.DiskFrame.PAD, by = frame.y() + h - com.ygocraft.mod.client.screen.DiskFrame.PAD - 20;
        boxes.add(new com.ygocraft.mod.client.screen.DiskFrame.Box("texte", new com.ygocraft.mod.client.duel.DuelLayout.Rect(x,
                frame.y() + com.ygocraft.mod.client.screen.DiskFrame.TITLE_H + 8, inner, textH)));
        Component yes = Component.translatable("ygocraft.challenge.accept"), no = Component.translatable("ygocraft.challenge.refuse");
        addRenderableWidget(Theme.widget(font, yes, () -> answer(true), x, by, half, 20, Theme.Style.MAIN));
        addRenderableWidget(Theme.widget(font, no, () -> answer(false), x + inner - half, by, half, 20, Theme.Style.DANGER));
        boxes.add(new com.ygocraft.mod.client.screen.DiskFrame.Box("accepter", new com.ygocraft.mod.client.duel.DuelLayout.Rect(x, by, half, 20), yes));
        boxes.add(new com.ygocraft.mod.client.screen.DiskFrame.Box("refuser", new com.ygocraft.mod.client.duel.DuelLayout.Rect(x + inner - half, by, half, 20), no));
    }

    /** Tests client : défauts de mise en page (chevauchements, débordements). */
    public java.util.List<String> testLayoutProblems() {
        return com.ygocraft.mod.client.screen.DiskFrame.problems(font, width, height, frame, boxes);
    }

    /** Accepter / refuser (aussi utilisé par les tests). */
    public void answer(boolean accept) {
        if (answered) return;
        answered = true;
        ChallengeKeys.send(new Message.ChallengeAnswer(offer.kind(), accept));
        if (minecraft != null) minecraft.gui.setScreen(accept ? null : previous);
    }

    @Override
    public void tick() {
        if (!answered && System.currentTimeMillis() > expiresAt && minecraft != null) {
            answered = true;
            minecraft.gui.setScreen(previous);
        }
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void onClose() { answer(false); }                  // Échap = refuser

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        com.ygocraft.mod.client.screen.DiskFrame.draw(g, font, frame, Component.translatable("ygocraft.challenge.offer_heading"));
        int inner = frame.w() - 2 * com.ygocraft.mod.client.screen.DiskFrame.PAD, cx = frame.x() + frame.w() / 2;
        int y = com.ygocraft.mod.client.screen.DiskFrame.centeredWrapped(g, font, getTitle(), cx,
                frame.y() + com.ygocraft.mod.client.screen.DiskFrame.TITLE_H + 8, inner, com.ygocraft.mod.client.screen.DiskFrame.TEXT);
        long left = Math.max(0, (expiresAt - System.currentTimeMillis() + 999) / 1000);
        g.centeredText(font, Component.translatable("ygocraft.challenge.time_left", left), cx, y + 3, com.ygocraft.mod.client.screen.DiskFrame.DIM);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }
}
