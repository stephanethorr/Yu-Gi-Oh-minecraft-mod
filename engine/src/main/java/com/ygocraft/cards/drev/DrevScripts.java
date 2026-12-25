package com.ygocraft.cards.drev;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Duelist Revolution. Un fichier par lot. */
public final class DrevScripts {
    private DrevScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        DrevScriptsA.register(r);
        DrevScriptsB.register(r);
        DrevScriptsC.register(r);
        DrevScriptsD.register(r);
        DrevScriptsE.register(r);
        DrevScriptsF.register(r);
        DrevScriptsG.register(r);
        DrevScriptsH.register(r);
    }
}
