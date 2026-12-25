package com.ygocraft.cards.orcs;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.cards.special.SpecialScripts10C.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Order of Chaos (et cartes hors extension du lot), lot C. */
final class OrcsScriptsC {
    private OrcsScriptsC() {}

    private static boolean lightOrDarkDragon(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON && ctx.level(c) >= 7
                && (ctx.hasAttribute(c, Attribute.LIGHT) || ctx.hasAttribute(c, Attribute.DARK));
    }

    private static boolean wind(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.hasAttribute(c, Attribute.WIND);
    }

    /** « destroyed and sent to your GY » depuis sa propre zone de contrôle. */
    private static boolean selfDestroyedToGrave(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD
                && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner;
    }

    static void register(CardScriptRegistry r) {
        // Trance Archfiend
        CardFilter banishedDark = (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller() && c.isFaceUp()
                && c.data.isMonster() && ctx.hasAttribute(c, Attribute.DARK);
        add(r, 94283662L,
                on("frenzy", IGNITION).oncePerTurn().makesDiscard()
                        .condition(ctx -> monsterUp(ctx.source()) && !fiends(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> held = fiends(ctx);
                            if (held.isEmpty()) return;
                            ctx.discard(ctx.select("ygocraft.select.discard_cost", held, 1, 1).getFirst());
                            if (monsterUp(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 500, 0, EffectContext.Until.END_OF_TURN);
                        }),
                on("recall", TRIGGER).optional().canMissTiming().allowedInDamageStep()
                        .when((ctx, e) -> selfDestroyedToGrave(ctx, e))
                        .target(Targeting.exactly(1, banishedDark))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // The Supremacy Sun
        add(r, 51402908L,
                on("only_own", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, (ctx, c) -> c == ctx.source()),
                on("dawn", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && p.timing() == null
                                && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.destroyedOnFieldTurn(ctx.source()) == ctx.state().turnNumber() - 1
                                && ctx.wasFaceUpWhenItLeftTheField(ctx.source()))
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0)
                        .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 1, (ctx, l) -> ctx.discard(l.getFirst())))
                        .resolve(ctx -> {
                            CardInstance s = ctx.source();
                            if (s.zone() == ZoneType.GRAVEYARD && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummonProperly(s, ctx.controller(), ctx.choosePosition(s));
                        }));

        // Eclipse Wyvern — le monstre banni est retenu par son uid (et son incarnation) sur la carte.
        add(r, 51858306L,
                on("eclipse", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> {
                            List<CardInstance> found = deck(ctx, OrcsScriptsC::lightOrDarkDragon);
                            if (found.isEmpty() || !ctx.canBanish()) return;
                            CardInstance c = ctx.select("ygocraft.select.banish", found, 1, 1).getFirst();
                            int uid = c.uid;
                            ctx.banish(c);
                            ctx.shuffleDeck(ctx.controller());
                            CardInstance b = ctx.state().card(uid);
                            if (b == null || b.zone() != ZoneType.BANISHED || ctx.source().zone() != ZoneType.GRAVEYARD
                                    && ctx.source().zone() != ZoneType.BANISHED) return;
                            ctx.setCardCounter(ctx.source(), "eclipsed", uid + 1);
                            ctx.setCardCounter(ctx.source(), "eclipsed_life", b.incarnation());
                        }),
                on("recover", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && m.from() == ZoneType.GRAVEYARD && m.to() == ZoneType.BANISHED && eclipsed(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance b = eclipsed(ctx);
                            if (b != null) ctx.returnToHand(b);
                        }));

        // Shrine of Mist Valley
        CardFilter breeze = (ctx, c) -> wind(ctx, c) && ctx.levelAtMost(c, 3);
        add(r, 4215636L,
                on("activate", CARD_ACTIVATION),
                on("gust", TRIGGER).optional().canMissTiming().oncePerTurn().specialSummons()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d) || d.byBattle() || ctx.state().damageTiming() != null
                                    || !ctx.source().isFaceUp()) return false;
                            CardInstance c = ctx.state().card(d.uid());
                            return c != null && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && wind(ctx, c);
                        })
                        .condition(ctx -> ctx.source().isFaceUp() && me(ctx).freeMonsterZone() >= 0 && !breezes(ctx, breeze).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> options = breezes(ctx, breeze);
                            if (!ctx.source().isFaceUp() || options.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            int uid = c.uid;
                            if (ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) ctx.negateEffects(ctx.state().card(uid));
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }));

        // Interplanetarypurplythorny Dragon
        add(r, 25206027L, on("descend", TRIGGER).optional().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> {
                    if (ctx.source().zone() != ZoneType.HAND || !(e instanceof DuelEvent.CardDestroyed d)) return false;
                    CardInstance c = ctx.state().card(d.uid());
                    return c != null && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster()
                            && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                })
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    CardInstance s = ctx.source();
                    if (s.zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(s))
                        ctx.specialSummon(s, ctx.controller(), ctx.choosePosition(s));
                }));

        // Quick-Span Knight
        add(r, 11287364L, on("span", TRIGGER)
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO
                            || ctx.source().zone() != ZoneType.GRAVEYARD) return false;
                    CardInstance m = ctx.state().card(s.uid());
                    return m != null && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source());
                })
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.modifyStats(t, -500, 0);
                }));

        // Divine Dragon Apocralyph
        add(r, 20277376L, on("recall", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 1, (ctx, l) -> ctx.discard(l.getFirst())))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && ctx.race(c) == MonsterRace.DRAGON))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));

        // Numen erat Testudo
        add(r, 83061014L, on("shell", CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMON_BLOCKED,
                (ctx, c) -> ctx.effectiveAtk(c) <= 1800));
    }

    private static List<CardInstance> fiends(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.FIEND).toList();
    }

    private static List<CardInstance> breezes(EffectContext ctx, CardFilter f) {
        return summonable(ctx, Stream.concat(me(ctx).hand().stream(), me(ctx).deck().stream()).toList(), f);
    }

    private static CardInstance eclipsed(EffectContext ctx) {
        int key = ctx.previousCardCounter(ctx.source(), "eclipsed") - 1;
        CardInstance b = key < 0 ? null : ctx.state().card(key);
        return b != null && b.zone() == ZoneType.BANISHED && b.incarnation() == ctx.previousCardCounter(ctx.source(), "eclipsed_life") ? b : null;
    }
}
