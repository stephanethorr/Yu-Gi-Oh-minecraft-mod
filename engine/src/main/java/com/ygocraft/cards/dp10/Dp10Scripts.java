package com.ygocraft.cards.dp10;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Duelist Pack: Yusei 3. Un fichier par lot. */
public final class Dp10Scripts {
    private Dp10Scripts() {}

    public static void registerAll(CardScriptRegistry r) {
        Dp10ScriptsA.register(r);
        Dp10ScriptsB.register(r);
        Dp10ScriptsC.register(r);
        Dp10ScriptsD.register(r);
        Dp10ScriptsE.register(r);
        Dp10ScriptsF.register(r);
        Dp10ScriptsG.register(r);
        Dp10ScriptsH.register(r);
    }
}
