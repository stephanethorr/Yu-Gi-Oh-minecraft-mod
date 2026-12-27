package com.ygocraft.cards.shsp;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Shadow Specters. Un fichier par lot. */
public final class ShspScripts {
    private ShspScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        ShspScriptsA.register(r);
        ShspScriptsB.register(r);
        ShspScriptsC.register(r);
        ShspScriptsD.register(r);
        ShspScriptsE.register(r);
        ShspScriptsF.register(r);
        ShspScriptsG.register(r);
        ShspScriptsH.register(r);
    }
}
