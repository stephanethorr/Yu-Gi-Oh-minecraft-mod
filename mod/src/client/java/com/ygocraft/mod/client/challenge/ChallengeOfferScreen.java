package com.ygocraft.mod.client.challenge;

import com.ygocraft.core.protocol.Message;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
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

    @Override
    protected void init() {
        int cx = width / 2, y = height / 2 + 6;
        addRenderableWidget(Button.builder(Component.translatable("ygocraft.challenge.accept"), b -> answer(true))
                .bounds(cx - 104, y, 100, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("ygocraft.challenge.refuse"), b -> answer(false))
                .bounds(cx + 4, y, 100, 20).build());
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
        int w = 250, h = 84, x = (width - w) / 2, y = height / 2 - 48;
        g.fill(x, y, x + w, y + h, ChallengeChoiceScreen.PANEL);
        g.outline(x, y, w, h, ChallengeChoiceScreen.BORDER);
        g.centeredText(font, getTitle(), width / 2, y + 10, ChallengeChoiceScreen.GOLD);
        long left = Math.max(0, (expiresAt - System.currentTimeMillis() + 999) / 1000);
        g.centeredText(font, Component.translatable("ygocraft.challenge.time_left", left), width / 2, y + 26, ChallengeChoiceScreen.DIM);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }
}
