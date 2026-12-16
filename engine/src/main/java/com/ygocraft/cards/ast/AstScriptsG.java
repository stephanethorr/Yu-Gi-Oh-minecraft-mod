package com.ygocraft.cards.ast;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.ast.AstScripts.add;
import static com.ygocraft.cards.ast.AstScripts.phaseOf;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/**
 * AST, lot G : la famille « Sarcophagus » (The First / Second / Third Sarcophagus, Spirit of the Pharaoh). Même schéma que
 * Destiny Board + Spirit Message : {@code PLACED_ONLY_BY_EFFECT}, {@code placeFaceUp}, {@code specialSummonProperly}.
 */
public final class AstScriptsG {
    private AstScriptsG() {}

    static final long FIRST = 31076103L, SECOND = 4081094L, THIRD = 78697395L, SPIRIT = 25343280L;

    static void register(CardScriptRegistry r) {
        // The First Sarcophagus — During each of your opponent's End Phases, place 1 card face-up on your side of the field from
        // your hand or Deck in this order: "The Second Sarcophagus", "The Third Sarcophagus". If 1 Sarcophagus card is removed from
        // your side of the field, all of them on your side of the field are sent to the Graveyard. When you have all 3 Sarcophagus
        // cards on your side of the field, send all Sarcophagus cards on your side of the field to the Graveyard to Special Summon
        // 1 "Spirit of the Pharaoh" from your hand or Deck.
        add(r, new SimpleScript(FIRST, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("place", EffectType.TRIGGER)
                        .when((ctx, e) -> phaseOf(ctx, e, Phase.END, ctx.opponent()) && !next(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> options = next(ctx);
                            if (!ctx.source().zone().isOnField() || options.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.sarcophagus", options, 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            if (ctx.placeFaceUp(c) && fromDeck) ctx.shuffleDeck(ctx.controller());
                        }).build(),
                EffectDefinition.builder("collapse", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.SPELL_TRAP_ZONE && m.to() != ZoneType.SPELL_TRAP_ZONE
                                && isSarcophagus(ctx.state().card(m.uid())) && !sarcophagi(ctx).isEmpty() && ctx.state().card(m.uid()).owner == ctx.controller())
                        .resolve(ctx -> sarcophagi(ctx).forEach(ctx::sendToGraveyard)).build(),
                EffectDefinition.builder("summon", EffectType.TRIGGER).specialSummons()
                        .when((ctx, e) -> ctx.source().zone().isOnField() && ctx.source().isFaceUp() && e instanceof DuelEvent.CardMoved m
                                && m.to() == ZoneType.SPELL_TRAP_ZONE && sarcophagi(ctx).size() == 3)
                        .condition(ctx -> !spirits(ctx).isEmpty() && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            List<CardInstance> spirits = spirits(ctx);
                            if (sarcophagi(ctx).size() != 3 || spirits.isEmpty()) return;
                            CardInstance spirit = spirits.getFirst();
                            boolean fromDeck = spirit.zone() == ZoneType.DECK;
                            sarcophagi(ctx).forEach(ctx::sendToGraveyard);
                            ctx.specialSummonProperly(spirit, ctx.controller(), BattlePosition.FACE_UP_ATTACK);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }).build())));

        // The Second / Third Sarcophagus — This card can only be placed on the field by the effect of "The First Sarcophagus".
        for (long id : new long[]{SECOND, THIRD})
            add(r, SimpleScript.of(id, EffectDefinition.builder("placed", EffectType.CONTINUOUS)
                    .restriction(RestrictionKind.PLACED_ONLY_BY_EFFECT, (ctx, c) -> false).build()));

        // Spirit of the Pharaoh — This card cannot be Normal Summoned or Set. This card cannot be Special Summoned except by the
        // effect of "The First Sarcophagus". When this card is Special Summoned, you can Special Summon up to 4 Level 2 or lower
        // Zombie-Type Normal Monsters from your Graveyard.
        add(r, new SimpleScript(SPIRIT, List.of(
                EffectDefinition.builder("procedure", EffectType.CONTINUOUS).cannotNormalSummon().build(),
                EffectDefinition.builder("pharaoh", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .condition(ctx -> !zombies(ctx).isEmpty() && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                        .resolve(ctx -> {
                            List<CardInstance> pool = zombies(ctx);
                            int room = free(ctx);
                            if (pool.isEmpty() || room == 0) return;
                            ctx.select("ygocraft.select.special_summon", pool, 1, Math.min(4, Math.min(room, pool.size())))
                                    .forEach(z -> ctx.specialSummon(z, ctx.controller(), BattlePosition.FACE_UP_ATTACK));
                        }).build())));
    }

    // ------------------------------------------------------------------ aides

    private static boolean isSarcophagus(CardInstance c) {
        return c != null && (c.data.id() == FIRST || c.data.id() == SECOND || c.data.id() == THIRD);
    }

    /** Vos cartes Sarcophagus sur le Terrain (face recto ou non). */
    private static List<CardInstance> sarcophagi(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).spellTraps().stream().filter(AstScriptsG::isSarcophagus).toList();
    }

    private static boolean onField(EffectContext ctx, long id) {
        return sarcophagi(ctx).stream().anyMatch(c -> c.data.id() == id && c.isFaceUp());
    }

    /** La prochaine carte à placer (« The Second Sarcophagus » puis « The Third Sarcophagus »), dans la main ou le Deck. */
    private static List<CardInstance> next(EffectContext ctx) {
        long id = !onField(ctx, SECOND) ? SECOND : !onField(ctx, THIRD) ? THIRD : 0;
        List<CardInstance> out = new ArrayList<>();
        if (id == 0) return out;
        for (CardInstance c : ctx.state().player(ctx.controller()).hand()) if (c.data.id() == id) out.add(c);
        for (CardInstance c : ctx.state().player(ctx.controller()).deck()) if (c.data.id() == id) out.add(c);
        return out;
    }

    private static List<CardInstance> spirits(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (CardInstance c : ctx.state().player(ctx.controller()).hand()) if (c.data.id() == SPIRIT) out.add(c);
        for (CardInstance c : ctx.state().player(ctx.controller()).deck()) if (c.data.id() == SPIRIT) out.add(c);
        return out;
    }

    private static List<CardInstance> zombies(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.isNormalMonster() && ctx.race(c) == MonsterRace.ZOMBIE
                && c.data.monster().level() <= 2 && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static int free(EffectContext ctx) {
        int n = 0;
        for (int i = 0; i < 5; i++) if (ctx.state().player(ctx.controller()).monsterZoneUsable(i)) n++;
        return n;
    }
}
