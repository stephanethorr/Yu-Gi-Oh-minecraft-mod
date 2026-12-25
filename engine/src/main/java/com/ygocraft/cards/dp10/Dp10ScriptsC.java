package com.ygocraft.cards.dp10;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.state.ZoneType;

import static com.ygocraft.cards.special.SpecialScripts10C.*;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;

/** Duelist Pack: Yusei 3, lot C. */
final class Dp10ScriptsC {
    private Dp10ScriptsC() {}

    static void register(CardScriptRegistry r) {
        // Big One Warrior
        add(r, 89235196L, on("procedure", CONTINUOUS).alsoSendingProcedure((ctx, c) -> c.zone() == ZoneType.HAND
                && c != ctx.source() && c.data.isMonster() && ctx.level(c) == 1));
    }
}
