package com.ygocraft.cards.stbl;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.effect.EffectType.*;

/** Starstrike Blast, lot B. */
final class StblScriptsB {
    private StblScriptsB() {}

    static void register(CardScriptRegistry r) {
        // Tyrant's Temper
        add(r, 4638410L,
                on("temper", CARD_ACTIVATION).cost(Cost.choose("ygocraft.select.tribute",
                        ctx -> ctx.state().player(ctx.controller()).monsters().stream().toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::tribute))),
                on("temper_ward", CONTINUOUS).restriction(RestrictionKind.UNAFFECTED_BY_TRAPS_AURA,
                        (ctx, c) -> monsterUp(c) && c.owner == ctx.controller()));

        // Darkfall
        add(r, 30127518L, on("darkfall", CARD_ACTIVATION)
                .condition(ctx -> summoned(ctx, ctx.recentEvents()).size() >= 2)
                .cost(Cost.of(ctx -> true, ctx -> {
                    int n = 0;
                    for (CardInstance c : summoned(ctx, ctx.recentEvents())) ctx.setCardCounter(ctx.source(), "fall" + n++, c.uid);
                    ctx.setCostValue(n);
                }))
                .resolve(ctx -> {
                    Set<String> names = new java.util.HashSet<>();
                    for (int i = 0; i < ctx.costValue(); i++) {
                        CardInstance c = ctx.state().card(ctx.cardCounter(ctx.source(), "fall" + i));
                        if (c == null || !monsterUp(c)) continue;
                        String name = c.data.name();
                        ctx.sendToGraveyard(c);
                        if (c.isToken() || c.zone() == ZoneType.GRAVEYARD) names.add(name);
                    }
                    int foe = ctx.opponent();
                    ctx.state().allCards().stream().filter(c -> c.owner == foe && (c.zone() == ZoneType.HAND || c.zone() == ZoneType.DECK)
                            && c.data.isMonster() && names.contains(c.data.name())).toList().forEach(ctx::sendToGraveyard);
                    ctx.shuffleDeck(foe);
                }));

        // Star Siphon
        add(r, 70391588L, on("siphon", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !synchros(ctx).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> synchros(ctx).contains(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !monsterUp(t) || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                    int level = ctx.level(t);
                    CardData token = CardData.monster(70391589L, "Siphon Token",
                            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.DARK, MonsterRace.SPELLCASTER, level, 0, 0),
                            "Special Summoned by a card effect.");
                    if (ctx.specialSummonToken(token, ctx.controller(), ctx.choosePosition(t))) ctx.lowerLevelOnField(t, level - 1);
                }));

        // D2 Shield
        add(r, 71249758L, on("shield", CARD_ACTIVATION).allowedInDamageStep().condition(EffectContext::damageNotYetCalculated)
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.position() == BattlePosition.FACE_UP_DEFENSE
                        && c.controller() == ctx.controller()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.setFinalDef(t, Math.max(0, ctx.originalDef(t)) * 2);
                }));

        // Reed Butterfly
        add(r, 71353388L, on("reed_flight", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty()
                && ctx.state().allCards().stream().anyMatch(c -> synchroUp(c) && c.controller() == ctx.opponent())
                && ctx.state().allCards().stream().noneMatch(c -> synchroUp(c) && c.controller() == ctx.controller())));
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean synchroUp(CardInstance c) {
        return monsterUp(c) && c.data.isMonster() && c.data.monster().frame() == MonsterFrame.SYNCHRO;
    }

    /** Monstres face recto de l'adversaire Invoqués Spécialement dans le même événement. */
    private static List<CardInstance> summoned(EffectContext ctx, List<DuelEvent> events) {
        return events.stream().filter(e -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent() && s.type().isSpecial())
                .map(e -> ctx.state().card(((DuelEvent.Summoned) e).uid())).filter(c -> c != null && monsterUp(c)).distinct().toList();
    }

    /** Monstres Synchro qui viennent d'être Invoqués Spécialement (n'importe quel camp). */
    private static List<CardInstance> synchros(EffectContext ctx) {
        return ctx.recentEvents().stream().filter(e -> e instanceof DuelEvent.Summoned s && s.type().isSpecial())
                .map(e -> ctx.state().card(((DuelEvent.Summoned) e).uid())).filter(c -> c != null && synchroUp(c)).distinct().toList();
    }
}
