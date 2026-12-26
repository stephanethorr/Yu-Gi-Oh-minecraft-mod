package com.ygocraft.cards.numh;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Number Hunters. Un fichier par lot. */
public final class NumhScripts {
    private NumhScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        NumhScriptsA.register(r);
        NumhScriptsB.register(r);
        NumhScriptsC.register(r);
        NumhScriptsD.register(r);
        NumhScriptsE.register(r);
        NumhScriptsF.register(r);
        NumhScriptsG.register(r);
        NumhScriptsH.register(r);
    }
}
