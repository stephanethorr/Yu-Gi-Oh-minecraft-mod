package com.ygocraft.cards.stor;

import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import static com.ygocraft.cards.special.SpecialScripts10C.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Storm of Ragnarok, lot C. */
final class StorScriptsC {
    private StorScriptsC() {}

    private static boolean blackwing(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Blackwing"); }

    private static int blackwingsDestroyed(EffectContext ctx) {
        // shortcut: seules celles restées au Cimetière sont comptées (pas un Jeton ni une carte bannie ensuite)
        return (int) ctx.state().allCards().stream()
                .filter(c -> c.zone() == ZoneType.GRAVEYARD && blackwing(c) && ctx.destroyedOnFieldThisTurn(c)
                        && ctx.wasFaceUpWhenItLeftTheField(c) && ctx.controllerWhenItLeftTheField(c) == ctx.controller())
                .count();
    }

    static void register(CardScriptRegistry r) {
        // Blackwing - Boreas the Sharp
        add(r, 16516630L, on("grave_boreas", IGNITION)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().phase() == Phase.MAIN1
                        && ctx.canBanishFromGraveyard())
                .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                        ctx -> ctx.banish(ctx.source())))
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && blackwing(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    int uid = t.uid, incarnation = t.incarnation();
                    ctx.watchEvents(ctx.state().turnNumber(), (c2, e) -> {
                        CardInstance m = c2.state().card(uid);
                        if (!(e instanceof DuelEvent.AttackDeclared a) || a.attackerUid() != uid || m == null
                                || m.incarnation() != incarnation) return false;
                        c2.preventBattleDamage(c2.controller());
                        c2.surviveThisBattle(m);
                        c2.afterThisDamageCalculation(c3 -> {
                            int[] b = c3.lastBattle();
                            CardInstance foe = b == null || b[1] < 0 ? null : c3.state().card(b[1]);
                            if (foe != null && foe.zone() == ZoneType.MONSTER_ZONE && foe.controller() != c3.controller()) c3.destroy(foe);
                        });
                        return false;
                    });
                }));

        // Blackwing - Brisote the Tailwind
        add(r, 52900379L,
                on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty() && blackwingsDestroyed(ctx) >= 2),
                on("gain", TRIGGER)
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO
                                    || ctx.source().zone() != ZoneType.GRAVEYARD) return false;
                            CardInstance m = ctx.state().card(s.uid());
                            return m != null && ctx.synchroMaterialsInGraveyard(m).contains(ctx.source());
                        })
                        .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 600)));

        // Blackwing - Calima the Haze
        CardFilter synchro = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && c.data.monster().frame() == MonsterFrame.SYNCHRO && ctx.canBeSpecialSummoned(c);
        add(r, 88305978L, on("grave_calima", QUICK).specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().turnPlayer() != ctx.controller()
                        && ctx.state().phase() == Phase.BATTLE && me(ctx).monsters().isEmpty() && ctx.canBanishFromGraveyard())
                .cost(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                        ctx -> ctx.banish(ctx.source())))
                .target(Targeting.exactly(1, synchro))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || me(ctx).freeMonsterZone() < 0 || !ctx.canBeSpecialSummoned(t)) return;
                    if (!ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                    int uid = t.uid, incarnation = ctx.state().card(t.uid).incarnation();
                    ctx.atEndOfBattlePhase(c2 -> {
                        CardInstance m = c2.state().card(uid);
                        if (m != null && m.incarnation() == incarnation && m.zone() == ZoneType.MONSTER_ZONE) c2.banish(m);
                    });
                }));

        // Terminal World
        add(r, 54631834L,
                on("activate", CARD_ACTIVATION).condition(ctx -> ctx.state().phase() == Phase.MAIN1),
                on("no_main2", CONTINUOUS).restriction(RestrictionKind.NO_MAIN_PHASE_2, (ctx, c) -> false));

        // Blackboost
        add(r, 53519297L, on("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> me(ctx).deck().size() >= 2)
                .cost(Cost.choose("ygocraft.select.banish_cost", ctx -> me(ctx).monsters().stream()
                                .filter(c -> c.isFaceUp() && blackwing(c) && c.data.monster().isTuner()).toList(), 2,
                        (ctx, chosen) -> chosen.forEach(ctx::banish)))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)));
    }
}
