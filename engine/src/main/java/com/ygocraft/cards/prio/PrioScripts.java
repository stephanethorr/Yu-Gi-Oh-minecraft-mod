package com.ygocraft.cards.prio;

import com.ygocraft.engine.effect.CardScriptRegistry;

/** Primal Origin. Un fichier par lot. */
public final class PrioScripts {
    private PrioScripts() {}

    public static void registerAll(CardScriptRegistry r) {
        PrioScriptsA.register(r);
        PrioScriptsB.register(r);
        PrioScriptsC.register(r);
        PrioScriptsD.register(r);
        PrioScriptsE.register(r);
        PrioScriptsF.register(r);
        PrioScriptsG.register(r);
        PrioScriptsH.register(r);
    }
}
