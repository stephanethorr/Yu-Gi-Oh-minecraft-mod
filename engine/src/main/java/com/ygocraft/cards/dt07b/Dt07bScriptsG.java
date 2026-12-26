package com.ygocraft.cards.dt07b;

import com.ygocraft.cards.lod.LodScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.*;

/** Duel Terminal 7b, lot G. */
final class Dt07bScriptsG {
    private Dt07bScriptsG() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }
    private static void add(CardScriptRegistry r, long id, EffectDefinition... e) { r.register(new SimpleScript(id, List.of(e))); }
    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }
    private static boolean monsterUp(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean gishki(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Gishki"); }
    private static boolean gemFusion(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && c.data.isExtraDeck() && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.FUSION
                && Filters.isArchetype(c, "Gem-Knight") && ctx.levelAtMost(c, 7);
    }

    static void register(CardScriptRegistry r) {
        // Gem-Knight Lazuli
        add(r, 81846636L, on("shimmer", TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                        && ctx.sentToGraveyardBy(ctx.source()) != null)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.isNormalMonster()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build());

        // Gishki Natalia
        add(r, 17241370L, LodScripts.spirit(on("recall", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                        && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP)
                        || e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid
                        && p.from() == BattlePosition.FACE_DOWN_DEFENSE)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && gishki(c)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToDeckTop(ctx.target(0)); }).build()).toArray(EffectDefinition[]::new));

        // Gishki Psychelone : le Type et l'Attribut sont déclarés à l'activation (index combinés)
        add(r, 30334522L, on("gaze", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()) && !ctx.state().player(ctx.opponent()).hand().isEmpty())
                .cost(Cost.declaring(Cost.declaring("ygocraft.select.declare_type", ctx -> raceOptions()),
                        "ygocraft.select.declare_attribute", ctx -> attributeOptions()))
                .resolve(ctx -> {
                    List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                    if (hand.isEmpty()) return;
                    CardInstance seen = hand.get(ctx.randomIndex(hand.size()));
                    int races = MonsterRace.values().length;
                    MonsterRace race = MonsterRace.values()[ctx.costValue() % races];
                    Attribute attribute = Attribute.values()[ctx.costValue() / races];
                    ctx.selectRevealed("ygocraft.select.look_at", List.of(seen), 1, 1);     // « look at » : vous seul la voyez
                    if (seen.data.isMonster() && ctx.race(seen) == race && ctx.hasAttribute(seen, attribute))
                        ctx.shuffleIntoDeckOf(seen, seen.owner);
                }).build());

        // Gishki Zielgigas
        add(r, 66729231L, on("surge", IGNITION).oncePerTurn().drawsCards()
                .condition(ctx -> monsterUp(ctx.source()) && !me(ctx).deck().isEmpty())
                .cost(Cost.payLp(1000))
                .resolve(ctx -> {
                    if (me(ctx).deck().isEmpty()) return;
                    int uid = me(ctx).deck().getFirst().uid;
                    ctx.draw(ctx.controller(), 1);
                    CardInstance drawn = ctx.state().card(uid);
                    if (drawn == null || drawn.zone() != ZoneType.HAND) return;
                    ctx.reveal(drawn);
                    if (!gishki(drawn)) return;
                    ctx.andThen(next -> {
                        List<CardInstance> field = next.state().allCards().stream().filter(c -> c.zone().isOnField()).toList();
                        if (field.isEmpty()) return;
                        CardInstance t = next.select("ygocraft.select.shuffle_into_deck", field, 1, 1).getFirst();
                        next.then();
                        next.shuffleIntoDeckOf(t, t.owner);
                    });
                }).build());

        // Gem-Knight Seraphinite
        add(r, 3113836L, on("extra", CONTINUOUS).restriction(RestrictionKind.EXTRA_NORMAL_SUMMON, (ctx, c) -> c.data.isMonster()).build());

        // Gem-Knight Master Diamond
        add(r, 39512984L,
                on("gem_glow", CONTINUOUS).scalingAura(Filters.self(), ctx -> 100 * (int) me(ctx).graveyard().stream()
                        .filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Gem-")).count(), ctx -> 0).build(),
                on("mimic", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && !ctx.banishableGraveyardMonsters(Dt07bScriptsG::gemFusion).isEmpty())
                        .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> ctx.banishableGraveyardMonsters(Dt07bScriptsG::gemFusion), 1, (ctx, l) -> {
                            ctx.setCostValue(l.getFirst().uid);
                            ctx.banish(l.getFirst());
                        }))
                        .resolve(ctx -> {
                            CardInstance gone = ctx.state().card(ctx.costValue());
                            if (gone == null || !monsterUp(ctx.source())) return;
                            ctx.renameThisTurn(ctx.source(), gone.data.name());
                            ctx.gainEffectsThisTurn(ctx.source(), gone.data.id());
                        }).build());
    }

    private static List<String> raceOptions() {
        return java.util.Arrays.stream(MonsterRace.values()).map(x -> "ygocraft.race." + x.name().toLowerCase(java.util.Locale.ROOT)).toList();
    }

    private static List<String> attributeOptions() {
        return java.util.Arrays.stream(Attribute.values()).map(x -> "ygocraft.attribute." + x.name().toLowerCase(java.util.Locale.ROOT)).toList();
    }
}
