package com.ygocraft.cards.lodt;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;

import java.util.List;

/**
 * Scripts de LODT. Écrit par lots ; une carte n'est scriptée que si TOUT son texte
 * (version actuelle, affichée par le mod) est géré.
 */
public final class LodtScripts {
    private LodtScripts() {}

    /** IDs des cartes à effet de LODT déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        LodtScriptsA.register(r);
        LodtScriptsB.register(r);
        LodtScriptsC.register(r);
        LodtScriptsD.register(r);
        LodtScriptsE.register(r);
    }

    static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    static EffectDefinition.Builder act() { return EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION); }

    static EffectDefinition rule(String key, EffectParts.RestrictionKind kind, EffectParts.CardFilter filter) {
        return EffectDefinition.builder(key, EffectType.CONTINUOUS).restriction(kind, filter).build();
    }

    static boolean standbyOf(EffectContext ctx, DuelEvent e, int player) {
        return e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && ctx.state().turnPlayer() == player;
    }

    static List<CardInstance> deckOrGrave(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        return java.util.stream.Stream.concat(me(ctx).deck().stream(), me(ctx).graveyard().stream()).filter(f).toList();
    }

    /** Choisit 1 carte à ajouter à la main (Deck mélangé si elle en vient). */
    static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
        boolean deck = c.zone() == com.ygocraft.engine.state.ZoneType.DECK;
        ctx.returnToHand(c);
        if (deck) ctx.shuffleDeck(ctx.controller());
    }

    private static final String LINK = "linked_to";

    /** « Activate by targeting 1 monster in your GY; Special Summon it » : lie le monstre à ce Piège. */
    public static void reviveLinked(EffectContext ctx, CardInstance t) {
        if (!ctx.isStillValidTarget(t) || me(ctx).freeMonsterZone() < 0) return;
        if (ctx.specialSummon(t, ctx.controller(), com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK))
            ctx.setCardCounter(t, LINK, ctx.source().uid + 1);
    }

    static List<CardInstance> linked(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(c -> ctx.cardCounter(c, LINK) == ctx.source().uid + 1).toList();
    }

    /** « When this card leaves the field, destroy that monster. When that monster leaves the field, destroy this card. » */
    public static EffectDefinition leavesWithMonster() {
        return EffectDefinition.builder("link", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.alsoJustSentToGraveyard(
                EffectParts.EventListener.batch((ctx, events) -> {
                    CardInstance self = ctx.source();
                    for (DuelEvent e : events) {
                        if (!(e instanceof DuelEvent.CardMoved m) || !m.from().isOnField() || m.to().isOnField()) continue;
                        if (m.uid() == self.uid) linked(ctx).forEach(ctx::destroy);
                        else if (self.zone().isOnField() && ctx.state().card(m.uid()) != null
                                && ctx.previousCardCounter(ctx.state().card(m.uid()), LINK) == self.uid + 1) ctx.destroy(self);
                    }
                }))).build();
    }

    static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }

    /** Lancer de pièce d'un « Arcana Force » hors LODT (Light Barrier compris). */
    public static boolean arcanaHeads(com.ygocraft.engine.effect.EffectContext ctx) { return LodtScriptsA.heads(ctx); }
}
