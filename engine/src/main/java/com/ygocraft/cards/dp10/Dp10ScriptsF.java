package com.ygocraft.cards.dp10;

import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;

import java.util.Set;

import static com.ygocraft.cards.special.SpecialScripts10C.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Duelist Pack: Yusei 3, lot F. */
final class Dp10ScriptsF {
    private Dp10ScriptsF() {}

    static final long WALTZ_TOKEN = 15629802L;

    static void register(CardScriptRegistry r) {
        // Battle Waltz
        add(r, 15629801L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller()
                        && c.data.monster().frame() == MonsterFrame.SYNCHRO))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !monsterUp(t) || me(ctx).freeMonsterZone() < 0) return;
                    CardData token = CardData.monster(WALTZ_TOKEN, "Waltz Token", new MonsterData(MonsterFrame.NORMAL, Set.of(),
                            ctx.attribute(t), ctx.race(t), ctx.level(t), ctx.effectiveAtk(t), ctx.effectiveDef(t)), "");
                    BattlePosition pos = ctx.chooseOption(ctx.controller(), "ygocraft.select.position",
                            java.util.List.of("ygocraft.option.attack", "ygocraft.option.defense")) == 1
                            ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK;
                    ctx.specialSummonToken(token, ctx.controller(), pos);
                }));
        add(r, WALTZ_TOKEN,
                on("mine", CONTINUOUS).restriction(RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES, Filters.self()),
                on("theirs", CONTINUOUS).restriction(RestrictionKind.OPPONENT_TAKES_NO_DAMAGE_FROM, Filters.self()));

        // Justice Bringer
        add(r, 26842483L, on("stop", QUICK).oncePerTurn().allowedInDamageStep()
                .condition(ctx -> monsterUp(ctx.source()) && ctx.respondingTo() != null
                        && ctx.respondingTo().controller() == ctx.opponent() && ctx.respondingTo().effect().type() != CARD_ACTIVATION
                        && monsterUp(ctx.respondingTo().source()) && ctx.wasSpecialSummoned(ctx.respondingTo().source()))
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivationOnly(ctx.respondingTo()); }));
    }
}
