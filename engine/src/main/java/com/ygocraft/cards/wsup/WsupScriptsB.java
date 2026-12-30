package com.ygocraft.cards.wsup;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

/** World Superstars, lot B. */
final class WsupScriptsB {
    private WsupScriptsB() {}

    private static final String RAYPIERCE = "Xyz-Raypierce";

    static void register(CardScriptRegistry r) {
        // Xyz-Raypierce
        add(r, 86559484L,
                on("raypierce_call", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && me(ctx).freeMonsterZone() >= 0 && !copies(ctx).isEmpty())
                        .cost(Cost.chooseSet("ygocraft.select.banish_from_grave", WsupScriptsB::wyrmsAndDragons, 2,
                                ctx -> ctx.canBanishFromGraveyard() && has(wyrmsAndDragons(ctx), ctx, MonsterRace.DRAGON)
                                        && has(wyrmsAndDragons(ctx), ctx, MonsterRace.WYRM),
                                (ctx, l) -> has(l, ctx, MonsterRace.DRAGON) && has(l, ctx, MonsterRace.WYRM),
                                (ctx, l) -> l.forEach(ctx::banish)))
                        .resolve(ctx -> {
                            List<CardInstance> found = copies(ctx);
                            if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }),
                on("raypierce_burn", EffectType.TRIGGER).optional().hardOncePerTurn().inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)));

        // Battlin' Boxer Shadow
        add(r, 35537251L, on("shadow_box", EffectType.IGNITION).hardOncePerTurn().fromHand().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0
                        && !boxers(ctx).isEmpty() && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    List<CardInstance> xyz = boxers(ctx);
                    if (xyz.isEmpty()) return;
                    CardInstance x = ctx.select("ygocraft.select.xyz_monster", xyz, 1, 1).getFirst();
                    List<CardInstance> units = x.overlayUnits();
                    CardInstance unit = ctx.select("ygocraft.select.detach_material", units, 1, 1).getFirst();
                    ctx.detachMaterial(unit);
                    CardInstance self = ctx.source();
                    if (self.zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(self))
                        ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                }));

        // Earthshattering Event
        add(r, 54407825L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("quake", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.DECK && m.to() == ZoneType.GRAVEYARD
                                && ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE || !ctx.source().isFaceUp()) return;
                            if (!ctx.targets().isEmpty() && ctx.isStillValidTarget(ctx.target(0)))
                                ctx.shuffleIntoDeckOf(ctx.target(0), ctx.target(0).owner);
                            ctx.restrictThisTurn(RestrictionKind.NO_DECK_TO_GRAVEYARD, (c2, c) -> true);
                        }));
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static List<CardInstance> copies(EffectContext ctx) {
        List<CardInstance> l = new ArrayList<>(me(ctx).hand());
        l.addAll(me(ctx).deck());
        return l.stream().filter(c -> Filters.hasName(c, RAYPIERCE) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> wyrmsAndDragons(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> c.data.isMonster()
                && (ctx.race(c) == MonsterRace.DRAGON || ctx.race(c) == MonsterRace.WYRM)).toList();
    }

    private static boolean has(List<CardInstance> l, EffectContext ctx, MonsterRace race) {
        return l.stream().anyMatch(c -> ctx.race(c) == race);
    }

    private static List<CardInstance> boxers(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> up(c) && c.data.monster() != null && c.data.monster().isXyz()
                && Filters.isArchetype(c, "Battlin' Boxer") && ctx.overlayCount(c) > 0).toList();
    }
}
