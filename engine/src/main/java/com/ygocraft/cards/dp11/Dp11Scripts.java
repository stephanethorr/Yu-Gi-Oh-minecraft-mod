package com.ygocraft.cards.dp11;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Duelist Pack: Crow. Un fichier par lot. */
public final class Dp11Scripts {
    private Dp11Scripts() {}

    public static void registerAll(CardScriptRegistry r) {
        Dp11ScriptsA.register(r);
        Dp11ScriptsB.register(r);
        Dp11ScriptsC.register(r);
        Dp11ScriptsD.register(r);
        Dp11ScriptsE.register(r);
        Dp11ScriptsF.register(r);
        Dp11ScriptsG.register(r);
        Dp11ScriptsH.register(r);
    }
}
