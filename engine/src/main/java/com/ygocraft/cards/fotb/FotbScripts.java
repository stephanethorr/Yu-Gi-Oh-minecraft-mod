package com.ygocraft.cards.fotb;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Scripts de FOTB. Écrit par lots ; une carte n'est scriptée que si TOUT son texte
 * (version actuelle, affichée par le mod) est géré.
 */
public final class FotbScripts {
    private FotbScripts() {}

    /** IDs des cartes à effet de FOTB déjà scriptées (suivi des lots, tests). */
    public static final java.util.Set<Long> SCRIPTED = new java.util.LinkedHashSet<>();

    public static void registerAll(CardScriptRegistry r) {
        FotbScriptsA.register(r);
        FotbScriptsB.register(r);
        FotbScriptsC.register(r);
        FotbScriptsD.register(r);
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

    /** Magie Continue face recto (les « Crystal Beast » rangés en sont). */
    public static boolean continuousSpell(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp()
                && (c.data.isMonster() ? c.data.name().contains("Crystal Beast") || c.data.id() == 17601919L : c.data.spellType() == SpellType.CONTINUOUS);
    }

    /** Magie ou Piège Continu face recto. */
    static boolean continuous(EffectContext ctx, CardInstance c) {
        return continuousSpell(ctx, c) || c.zone() == ZoneType.SPELL_TRAP_ZONE && c.isFaceUp() && c.data.trapType() == TrapType.CONTINUOUS;
    }

    static List<CardInstance> deckNamed(EffectContext ctx, String name) {
        return me(ctx).deck().stream().filter(c -> Filters.hasName(c, name)).toList();
    }

    static List<CardInstance> deckOrGrave(EffectContext ctx, Predicate<CardInstance> f) {
        return Stream.concat(me(ctx).deck().stream(), me(ctx).graveyard().stream()).filter(f).toList();
    }

    /** Choisit 1 carte à ajouter à la main (Deck mélangé si elle en vient). */
    static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
        boolean deck = c.zone() == ZoneType.DECK;
        ctx.returnToHand(c);
        if (deck) ctx.shuffleDeck(ctx.controller());
    }

    static void add(CardScriptRegistry r, SimpleScript s) {
        r.register(s);
        SCRIPTED.add(s.cardId());
    }
}
