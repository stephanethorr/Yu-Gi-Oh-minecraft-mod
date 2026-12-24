package com.ygocraft.cards.special;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** Produits spéciaux et booster Duel Terminal de janvier à mai 2010, lot B : Worms, Gravekeeper's Priestess. */
final class SpecialScripts10B {
    private static final String WORM_COUNTER = "shown_counter";     // « Compteurs : N »

    private SpecialScripts10B() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean wormReptile(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && Filters.isArchetype(c, "Worm") && ctx.race(c) == MonsterRace.REPTILE;
    }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static void count(EffectContext ctx) {
        ctx.setCardCounter(ctx.source(), WORM_COUNTER, ctx.cardCounter(ctx.source(), WORM_COUNTER) + 1);
    }

    /** « You can Tribute 1 … » : un monstre Sacrifiable qui passe le filtre. */
    private static Cost tribute(java.util.function.BiPredicate<EffectContext, CardInstance> which) {
        return Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> ctx.canBeTributed(c) && which.test(ctx, c)).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::tribute));
    }

    private static final EffectParts.CardFilter OPPONENTS_CARD = (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent();

    private static boolean opponentHasSpellTrap(EffectContext ctx) {
        return ctx.state().allCards().stream().anyMatch(c -> (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE)
                && c.controller() == ctx.opponent());
    }

    private static void destroyTarget(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        if (ctx.isStillValidTarget(t)) ctx.destroy(t);
    }

    static void register(CardScriptRegistry r) {
        // Worm Falco — FLIP: Change all face-up Reptile "Worm" monsters you control to face-down Defense Position, except this card.
        add(r, 58760121L, on("flip", FLIP).resolve(ctx -> List.copyOf(ctx.state().player(ctx.controller()).monsters()).stream()
                .filter(c -> c.uid != ctx.source().uid && c.isFaceUp() && !c.isToken() && wormReptile(ctx, c))
                .forEach(c -> ctx.changePosition(c, BattlePosition.FACE_DOWN_DEFENSE))));

        // Worm Gulse — Each time a face-down Defense Position monster is flipped face-up: 1 Worm Counter. +300 ATK each.
        add(r, 85754829L,
                on("count", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PositionChanged p && p.from() == BattlePosition.FACE_DOWN_DEFENSE
                            && p.position().isFaceUp() && p.uid() != ctx.source().uid) count(ctx);
                }),
                on("atk", CONTINUOUS).scalingAura(Filters.self(), ctx -> 300 * ctx.cardCounter(ctx.source(), WORM_COUNTER), ctx -> 0));

        // Worm Hope — FLIP: flipped face-up by an opponent's monster's attack: draw 1. Sent from the field to the GY: send 1 card.
        add(r, 11159464L,
                on("flip", FLIP).drawsCards()
                        .condition(ctx -> ctx.attackTarget() != null && ctx.attackTarget().uid == ctx.source().uid)
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)),
                on("lost", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> {
                            List<CardInstance> hand = ctx.state().player(ctx.controller()).hand();
                            if (!hand.isEmpty()) ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_graveyard", hand, 1, 1).getFirst());
                        }));

        // Worm Illidan — Each time a card is Set on your side: 1 Worm Counter. Remove 2 to destroy 1 card your opponent controls.
        add(r, 57543573L,
                on("count", CONTINUOUS).onEvent((ctx, e) -> {
                    int you = ctx.controller();
                    if (e instanceof DuelEvent.MonsterSet m && m.player() == you || e instanceof DuelEvent.SpellTrapSet s && s.player() == you) {
                        count(ctx);
                    } else if (e instanceof DuelEvent.Summoned s && s.player() == you && s.type() != SummonType.SET) {
                        CardInstance c = ctx.state().card(s.uid());          // Invoqué Spécialement face verso : « Posé »
                        if (c != null && c.zone() == ZoneType.MONSTER_ZONE && !c.isFaceUp()) count(ctx);
                    }
                }),
                on("destroy", IGNITION).threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(SpecialScripts10B::opponentHasSpellTrap)
                        .cost(Cost.of(ctx -> ctx.cardCounter(ctx.source(), WORM_COUNTER) >= 2,
                                ctx -> ctx.setCardCounter(ctx.source(), WORM_COUNTER, ctx.cardCounter(ctx.source(), WORM_COUNTER) - 2)))
                        .target(Targeting.exactly(1, OPPONENTS_CARD))
                        .resolve(SpecialScripts10B::destroyTarget));

        // Worm Jetelikpse — FLIP: when this card is destroyed and sent to the GY this turn, Special Summon it face-up in Defense.
        add(r, 84932271L, on("flip", FLIP).specialSummons().resolve(ctx -> {
            CardInstance c = ctx.state().card(ctx.source().uid);
            if (c == null) return;
            if (c.zone() == ZoneType.GRAVEYARD) { revive(ctx, c.uid); return; }          // détruit par le combat qui l'a retourné
            int turn = ctx.state().turnNumber(), uid = c.uid;
            ctx.watchEvents(turn, (w, e) -> {
                if (!(e instanceof DuelEvent.CardDestroyed d) || d.uid() != uid) return false;
                w.applyOutsideChain(x -> revive(x, uid));
                return true;
            });
        }));

        // Worm King — Tribute Summon with 1 Reptile "Worm" ; Tribute 1 Reptile "Worm" to destroy 1 card your opponent controls.
        add(r, 10026986L,
                on("one_tribute", CONTINUOUS).restriction(RestrictionKind.MAY_TRIBUTE_ONE_IF, SpecialScripts10B::wormReptile),
                on("destroy", IGNITION).threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(SpecialScripts10B::opponentHasSpellTrap)
                        .cost(tribute(SpecialScripts10B::wormReptile))
                        .target(Targeting.exactly(1, OPPONENTS_CARD))
                        .resolve(SpecialScripts10B::destroyTarget));

        // Gravekeeper's Priestess — Without a face-up Field Spell, the field is treated as "Necrovalley" (name only);
        // all "Gravekeeper's" monsters on the field gain 200 ATK/DEF.
        add(r, 3381441L,
                on("valley", CONTINUOUS).restriction(RestrictionKind.FIELD_TREATED_AS_NECROVALLEY, (ctx, c) -> false),
                on("boost", CONTINUOUS).aura(new EffectParts.StatAura(
                        (ctx, c) -> monsterUp(c) && Filters.isArchetype(c, "Gravekeeper's"), 200, 200)));
    }

    private static void revive(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        if (c != null && c.zone() == ZoneType.GRAVEYARD && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE))
            ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
    }
}
