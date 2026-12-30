package com.ygocraft.cards.drlg;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;

/** Dragons of Legend, lot C. */
final class DrlgScriptsC {
    private DrlgScriptsC() {}

    private static final String SUN = "shown_rising_sun";

    private static EffectDefinition.Builder on(String key, com.ygocraft.engine.effect.EffectType type) {
        return EffectDefinition.builder(key, type);
    }

    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    static void register(CardScriptRegistry r) {
        // Rising Sun Slash — « compte comme Matériel » : EffectParts.Cost.detachable (texte « as 1 of the Xyz Materials »).
        CardFilter utopia = (ctx, c) -> up(c) && c.data.name().contains("Utopia");
        var equip = com.ygocraft.cards.mrd.MrdScripts.equipActivation(utopia, 0, 0);
        r.register(new SimpleScript(94807487L, List.of(equip,
                com.ygocraft.cards.lob.LobScripts.equipOnlyTo(utopia),
                on("shield", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT,
                        (ctx, c) -> ctx.equippedMonster(ctx.source()) == c).build(),
                on("dawn", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackNegated && up(ctx.source()))
                        ctx.setCardCounter(ctx.source(), SUN, ctx.cardCounter(ctx.source(), SUN) + 1);
                }).build(),
                on("rays", CONTINUOUS).scalingAura((ctx, c) -> Integer.valueOf(c.uid).equals(ctx.source().equippedToUid()),
                        ctx -> 500 * ctx.cardCounter(ctx.source(), SUN), ctx -> 0).build())));

        // Ayers Rock Sunrise
        r.register(new SimpleScript(42502956L, List.of(on("activate", CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && c.data.monster().race() == MonsterRace.BEAST && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || ctx.state().player(ctx.controller()).freeMonsterZone() < 0
                            || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                    int loss = 200 * (int) ctx.state().player(ctx.controller()).graveyard().stream()
                            .filter(c -> c.data.isMonster() && (c.data.monster().race() == MonsterRace.BEAST
                                    || c.data.monster().race() == MonsterRace.PLANT
                                    || c.data.monster().race() == MonsterRace.WINGED_BEAST)).count();
                    if (loss == 0) return;
                    for (CardInstance m : ctx.state().player(ctx.opponent()).monsters())
                        if (m.isFaceUp()) ctx.modifyStatsUntil(m, -loss, 0, EffectContext.Until.END_OF_TURN);
                }).build())));

        // Guarded Treasure
        r.register(new SimpleScript(17052477L, List.of(
                on("activate", CARD_ACTIVATION).drawsCards()
                        .condition(ctx -> ctx.state().player(ctx.controller()).deck().size() >= 2)
                        .cost(Cost.choose("ygocraft.select.discard_five", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                                .filter(c -> c != ctx.source()).toList(), 5, (ctx, chosen) -> chosen.forEach(ctx::discard)))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 2)).build(),
                on("plenty", CONTINUOUS).restriction(RestrictionKind.NORMAL_DRAW_TWO, (ctx, c) -> false).build())));

        // Pair Cycroid — Matériels : MaterialRules (« same name »).
        r.register(new SimpleScript(16114248L, List.of(
                on("direct", CONTINUOUS).restriction(RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()).build())));
    }
}
