package com.ygocraft.mod.client.fx;

import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.mod.client.duel.DuelLayout;
import com.ygocraft.mod.client.duel.DuelLayout.Rect;
import com.ygocraft.mod.client.screen.ClientFx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;

/**
 * Sons (vanilla) et petites animations du duel : Invocation, attaque, activation, dégâts. Tout vient des événements et
 * de la vue déjà reçus par ce client (une carte cachée reste anonyme : 0 ATK, Niveau 0). Coupé par « Sons et animations ».
 */
public final class DuelFx {
    private enum Kind { SUMMON, BIG_SUMMON, IMPACT, BIG_IMPACT, ACTIVATE, DAMAGE, HEAL }

    private static final class Effect {
        final Kind kind;
        final Rect rect;
        final long start;
        boolean heard;
        Effect(Kind kind, Rect rect, long start) { this.kind = kind; this.rect = rect; this.start = start; }
    }

    private static final int DURATION = 700, BIG_DURATION = 1300;
    private final List<Effect> effects = new ArrayList<>();

    /** Un « gros » monstre : Niveau 7 ou plus, ou 2500 ATK et plus. */
    private static boolean big(CardView c) { return c != null && (c.level() >= 7 || c.atk() >= 2500); }

    /** @param rects cases des cartes affichées ; un événement sur une carte hors écran ne fait rien */
    public void accept(DuelEvent event, IntFunction<CardView> cards, Map<Integer, Rect> rects, DuelLayout layout, int me) {
        if (!ClientFx.on()) return;
        long now = System.currentTimeMillis();
        switch (event) {
            case DuelEvent.Summoned s -> add(big(cards.apply(s.uid())) ? Kind.BIG_SUMMON : Kind.SUMMON, rects.get(s.uid()), now);
            case DuelEvent.AttackDeclared a -> add(big(cards.apply(a.attackerUid())) ? Kind.BIG_IMPACT : Kind.IMPACT,
                    a.targetUid() >= 0 ? rects.get(a.targetUid()) : a.attackerUid() >= 0 && isMine(cards, a.attackerUid(), me) ? layout.oppLp : layout.myLp,
                    now + 220);                                          // au moment où l'attaquant touche sa cible
            case DuelEvent.ChainLinkAdded l -> add(Kind.ACTIVATE, rects.get(l.uid()), now);
            case DuelEvent.LifePointsChanged l -> add(l.newLp() < l.oldLp() ? Kind.DAMAGE : Kind.HEAL,
                    l.player() == me ? layout.myLp : layout.oppLp, now);
            default -> { }
        }
    }

    private static boolean isMine(IntFunction<CardView> cards, int uid, int me) {
        CardView c = cards.apply(uid);
        return c != null && c.controller() == me;
    }

    private void add(Kind kind, Rect rect, long start) {
        if (rect == null) return;
        // écran rouvert après une absence : la file d'événements arrive d'un coup, un seul effet (et un son) par sorte
        effects.removeIf(e -> e.kind == kind && Math.abs(e.start - start) < 50);
        effects.add(new Effect(kind, rect, start));
    }

    public void draw(GuiGraphicsExtractor g) {
        long now = System.currentTimeMillis();
        effects.removeIf(e -> now - e.start > (e.kind == Kind.BIG_SUMMON || e.kind == Kind.BIG_IMPACT ? BIG_DURATION : DURATION));
        for (Effect e : effects) {
            if (now < e.start) continue;
            if (!e.heard) { e.heard = true; sound(e.kind); }
            Rect r = e.rect;
            float cx = r.x() + r.w() / 2f, cy = r.y() + r.h() / 2f;
            boolean big = e.kind == Kind.BIG_SUMMON || e.kind == Kind.BIG_IMPACT;
            float t = (now - e.start) / (float) (big ? BIG_DURATION : DURATION);
            int alpha = (int) (255 * (1 - t));
            switch (e.kind) {
                case SUMMON -> ring(g, r, t, alpha, 0x8FD8FF);
                case ACTIVATE -> {
                    ring(g, r, t, alpha, 0xFFD54F);
                    ClientFx.sparkles(g, r.x(), r.y(), r.w(), r.h(), now, 0xFFF2B0, 10, r.x() * 31 + r.y());
                }
                case BIG_SUMMON -> {
                    ClientFx.rays(g, cx, cy, r.h() * (0.8f + 1.4f * ClientFx.pop(t * 1.6f)), 14, t * 1.8f, (alpha / 3 << 24) | 0xFFD54F);
                    ring(g, r, t, alpha, 0xFFD54F);
                    ring(g, r, Math.max(0, t - 0.25f), alpha, 0xFFFFFF);
                    ClientFx.sparkles(g, r.x(), r.y(), r.w(), r.h(), now, 0xFFE9A0, 24, r.x() * 31 + r.y());
                }
                case IMPACT, BIG_IMPACT -> {
                    ClientFx.rays(g, cx, cy, (big ? r.h() * 1.5f : r.h() * 0.7f) * (0.4f + t), big ? 12 : 8, 0.4f, (alpha * 2 / 3 << 24) | 0xFFF4D0);
                    if (big) ring(g, r, t, alpha, 0xFF7043);
                }
                case DAMAGE, HEAL -> {
                    int rgb = e.kind == Kind.DAMAGE ? 0xE53935 : 0x66BB6A;
                    g.fill(r.x(), r.y(), r.x() + r.w(), r.y() + r.h(), (alpha / 2 << 24) | rgb);
                    ring(g, r, t, alpha, rgb);
                }
            }
        }
    }

    /** Contour épais qui s'agrandit en s'effaçant. */
    private static void ring(GuiGraphicsExtractor g, Rect r, float t, int alpha, int rgb) {
        int grow = Math.round(t * r.h() * 0.4f), color = (alpha << 24) | rgb;
        for (int i = 0; i < 2; i++) g.outline(r.x() - grow - i, r.y() - grow - i, r.w() + 2 * (grow + i), r.h() + 2 * (grow + i), color);
    }

    private static void sound(Kind kind) {
        var sounds = Minecraft.getInstance().getSoundManager();
        switch (kind) {
            case SUMMON -> sounds.play(SimpleSoundInstance.forUI(SoundEvents.ILLUSIONER_CAST_SPELL, 1.3f));
            case BIG_SUMMON -> {
                sounds.play(SimpleSoundInstance.forUI(SoundEvents.LIGHTNING_BOLT_THUNDER, 0.9f));
                sounds.play(SimpleSoundInstance.forUI(SoundEvents.ENDER_DRAGON_GROWL, 1.0f));
            }
            case IMPACT -> sounds.play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_ATTACK_STRONG, 1.0f));
            case BIG_IMPACT -> sounds.play(SimpleSoundInstance.forUI(SoundEvents.GENERIC_EXPLODE, 0.9f));
            case ACTIVATE -> sounds.play(SimpleSoundInstance.forUI(SoundEvents.ENCHANTMENT_TABLE_USE, 1.2f));
            case DAMAGE -> sounds.play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_HURT, 0.9f));
            case HEAL -> sounds.play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f));
        }
    }
}
